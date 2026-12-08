package com.lifecache.app.ingest.seed

import android.content.Context
import androidx.room.withTransaction
import com.lifecache.app.data.db.Dataset
import com.lifecache.app.data.db.LifeCacheDatabase
import com.lifecache.app.data.db.ObservationEntity
import com.lifecache.app.data.db.ObservationFtsEntity
import com.lifecache.app.data.repo.GraphRebuilder
import java.time.ZonedDateTime
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Loads the synthetic demo week into dataset = DEMO (GUIDE §9.3).
 *
 * The week ends today, so the first time the app is opened on a new day the whole DEMO dataset is
 * wiped and laid out again. Later the same day, only what has happened since is added, and the
 * conflicts the user settled stay settled. REAL data is never touched here.
 */
class SeedIngestor(
    private val context: Context,
    private val db: LifeCacheDatabase,
    private val graph: GraphRebuilder,
) {
    private val prefs = context.getSharedPreferences("seed", Context.MODE_PRIVATE)
    private val mutex = Mutex()
    private var toppedUpAt = 0L

    /** Brings the demo up to [now]; [force] starts it over. Returns true if it seeded the whole week. */
    suspend fun ensureSeeded(now: ZonedDateTime = ZonedDateTime.now(), force: Boolean = false): Boolean = mutex.withLock {
        val key = "$VERSION:${now.toLocalDate()}"
        val ms = now.toInstant().toEpochMilli()
        // Also re-seed if the demo rows are gone (e.g. a destructive schema upgrade wiped them).
        val current = prefs.getString(KEY, null) == key && db.observationDao().count(Dataset.DEMO) > 0
        if (current && !force) {
            if (ms - toppedUpAt >= TOP_UP_MS) {
                toppedUpAt = ms
                topUp(now)
            }
            return@withLock false
        }

        val places = SeedParser.parsePlaces(readAsset("seed/places.json"))
        val labels = places.associate { it.id to it.label }
        val observations = SeedParser.parseWeek(::readAsset, now)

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
        graph.rebuildAll(Dataset.DEMO)
        prefs.edit().putString(KEY, key).apply()
        toppedUpAt = ms
        true
    }

    private suspend fun topUp(now: ZonedDateTime) {
        val rows = SeedParser.today(::readAsset, now)
        if (rows.isEmpty()) return
        val labels = db.knownPlaceDao().all(Dataset.DEMO).associate { it.id to it.label }
        db.withTransaction {
            db.observationDao().upsertAll(rows)
            db.observationFtsDao().deleteByObsIds(rows.map { it.id })
            db.observationFtsDao().insertAll(rows.map { it.toFts(labels) })
        }
        graph.rebuildDays(Dataset.DEMO, rows.map { it.dayKey })
    }

    private fun readAsset(path: String): String =
        context.assets.open(path).bufferedReader().use { it.readText() }

    private companion object {
        const val KEY = "seeded_for"
        /** Bump when the demo files change, so phones that already have the old ones reload. */
        const val VERSION = 2
        const val TOP_UP_MS = 5 * 60_000L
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
