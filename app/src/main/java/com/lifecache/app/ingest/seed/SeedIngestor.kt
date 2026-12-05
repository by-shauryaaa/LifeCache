package com.lifecache.app.ingest.seed

import android.content.Context
import androidx.room.withTransaction
import com.lifecache.app.data.db.Dataset
import com.lifecache.app.data.db.LifeCacheDatabase
import com.lifecache.app.data.db.ObservationEntity
import com.lifecache.app.data.db.ObservationFtsEntity
import com.lifecache.app.data.repo.GraphRebuilder
import java.time.LocalDate
import java.time.ZoneId

/**
 * Loads the synthetic demo days into dataset = DEMO (GUIDE §9.3).
 *
 * "Last Thursday" moves during the week, so on every app start we check whether the
 * anchor Thursday changed and, if so, wipe and re-seed the whole DEMO dataset.
 * REAL data is never touched here.
 */
class SeedIngestor(
    private val context: Context,
    private val db: LifeCacheDatabase,
    private val graph: GraphRebuilder,
) {
    private val prefs = context.getSharedPreferences("seed", Context.MODE_PRIVATE)

    /** Re-seeds only if the anchor changed (or [force]). Returns true if it seeded. */
    suspend fun ensureSeeded(
        today: LocalDate = LocalDate.now(),
        zone: ZoneId = ZoneId.systemDefault(),
        force: Boolean = false,
    ): Boolean {
        val anchor = SeedParser.anchorThursday(today)
        val seededFor = prefs.getString(KEY_ANCHOR, null)
        // Also re-seed if the demo rows are gone (e.g. a destructive schema upgrade wiped them).
        val present = db.observationDao().count(Dataset.DEMO) > 0
        if (!force && present && seededFor == anchor.toString()) return false

        val places = SeedParser.parsePlaces(readAsset("seed/places.json"))
        val labels = places.associate { it.id to it.label }
        val observations = DAY_FILES.flatMap { SeedParser.parseDay(readAsset(it), anchor, zone) }

        db.withTransaction {
            db.observationDao().deleteDataset(Dataset.DEMO)
            db.observationFtsDao().deleteDataset(Dataset.DEMO.name)
            db.knownPlaceDao().deleteDataset(Dataset.DEMO)
            db.graphDao().deleteDataset(Dataset.DEMO)
            db.resolutionDao().deleteDataset(Dataset.DEMO)

            db.knownPlaceDao().upsertAll(places)
            db.observationDao().upsertAll(observations)
            db.observationFtsDao().insertAll(observations.map { it.toFts(labels) })
        }
        prefs.edit().putString(KEY_ANCHOR, anchor.toString()).apply()
        graph.rebuildAll(Dataset.DEMO)
        return true
    }

    private fun readAsset(path: String): String =
        context.assets.open(path).bufferedReader().use { it.readText() }

    companion object {
        private const val KEY_ANCHOR = "anchor_thursday"
        private val DAY_FILES = listOf("seed/demo_thursday.json", "seed/ghost_wednesday.json")
    }
}

/** Search text for an observation: its text, app category and place label. */
fun ObservationEntity.toFts(placeLabels: Map<String, String>): ObservationFtsEntity =
    ObservationFtsEntity(
        obsId = id,
        dataset = dataset.name,
        title = title,
        body = listOfNotNull(text, appCategory?.name, placeId?.let { placeLabels[it] }).joinToString(" "),
    )
