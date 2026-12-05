package com.lifecache.app.data.repo

import android.content.Context
import android.util.Log
import com.lifecache.app.data.db.ContradictionResolutionEntity
import com.lifecache.app.data.db.Dataset
import com.lifecache.app.data.db.LifeCacheDatabase
import com.lifecache.app.engine.Reconstructor
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.ZoneId

/**
 * Runs the engine over stored observations and saves what it builds (D3.7, GUIDE §10.6).
 *
 * Only "dirty" days are rebuilt: the ingestors pass the dayKeys they touched. Each day's
 * generated rows are swapped in one transaction, and the user's contradiction choices
 * (a separate table) are re-applied on every build.
 */
class GraphRebuilder(private val db: LifeCacheDatabase, context: Context) {
    private val prefs = context.getSharedPreferences("engine", Context.MODE_PRIVATE)
    private val mutex = Mutex()

    suspend fun rebuildDays(dataset: Dataset, dayKeys: Collection<String>, zone: ZoneId = ZoneId.systemDefault()) {
        if (dayKeys.isEmpty()) return
        mutex.withLock { buildLocked(dataset, dayKeys.distinct().sorted(), zone) }
    }

    /** Every day of one dataset, after clearing what's there (days with no data left disappear). */
    suspend fun rebuildAll(dataset: Dataset, zone: ZoneId = ZoneId.systemDefault()) = mutex.withLock {
        db.graphDao().deleteDataset(dataset)
        buildLocked(dataset, db.observationDao().dayKeys(dataset).sorted(), zone)
    }

    /** On app start: rebuild everything once whenever the engine itself changed. */
    suspend fun ensureCurrent() {
        if (prefs.getInt(KEY_VERSION, 0) == Reconstructor.VERSION) return
        rebuildAll(Dataset.DEMO)
        rebuildAll(Dataset.REAL)
        prefs.edit().putInt(KEY_VERSION, Reconstructor.VERSION).apply()
    }

    /** The user picked which source is right. Saved by the conflict's stable key, then the day is rebuilt. */
    suspend fun resolve(dataset: Dataset, dayKey: String, key: String, trustedObservationId: String) {
        db.resolutionDao().upsert(ContradictionResolutionEntity(dataset, key, trustedObservationId, System.currentTimeMillis()))
        rebuildDays(dataset, listOf(dayKey))
    }

    private suspend fun buildLocked(dataset: Dataset, days: List<String>, zone: ZoneId) {
        if (days.isEmpty()) return
        val t0 = System.nanoTime()
        val places = db.knownPlaceDao().all(dataset)
        val resolutions = db.resolutionDao().all(dataset)
        for (day in days) {
            val g = Reconstructor.buildDay(dataset, day, db.observationDao().day(dataset, day), places, resolutions, zone)
            db.graphDao().replaceDay(dataset, day, g.events, g.inferences, g.contradictions, g.edges)
        }
        Log.i(TAG, "Rebuilt ${days.size} ${dataset.name} day(s) in ${(System.nanoTime() - t0) / 1_000_000} ms")
    }

    private companion object {
        const val TAG = "LifeCache"
        const val KEY_VERSION = "engine_version"
    }
}
