package com.lifecache.app.ingest

import android.content.Context
import android.util.Log
import androidx.room.withTransaction
import com.lifecache.app.data.db.Dataset
import com.lifecache.app.data.db.LifeCacheDatabase
import com.lifecache.app.data.db.ObservationEntity
import com.lifecache.app.data.db.Source
import com.lifecache.app.data.db.SyncStateEntity
import com.lifecache.app.data.repo.AppSettings
import com.lifecache.app.data.repo.GraphRebuilder
import com.lifecache.app.ingest.location.LocationIngestor
import com.lifecache.app.ingest.seed.toFts
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Runs every REAL-data ingestor (D2.6). Triggered by "Sync now" and on app resume.
 *
 * - Photos/audio: incremental, by DATE_MODIFIED watermark (never a full rescan, GUIDE §15).
 * - Calendar, app usage, stay points: the recent window is re-read and replaced, because
 *   events get edited and an app session can still be open at sync time.
 * The watermark per source (sync_state) is the end of the last successful sync.
 */
class SyncOrchestrator(
    private val context: Context,
    private val db: LifeCacheDatabase,
    private val location: LocationIngestor,
    private val settings: AppSettings,
    private val graph: GraphRebuilder,
) {
    private val media = MediaStoreIngestor(context)
    private val calendar = CalendarIngestor(context)
    private val usage = UsageIngestor(context)
    private val mutex = Mutex()
    private val prefs = context.getSharedPreferences("sync", Context.MODE_PRIVATE)
    /** Days touched during the current sync; their timelines are rebuilt at the end (GUIDE §10.6). */
    private val dirty = mutableSetOf<String>()

    data class Status(val running: Boolean = false, val lastSync: Long? = null, val summary: String? = null)

    private val _status = MutableStateFlow(Status())
    val status: StateFlow<Status> = _status.asStateFlow()

    /** Skips if a sync is already running. */
    suspend fun syncNow(): Status {
        if (!mutex.tryLock()) return _status.value
        try {
            _status.value = _status.value.copy(running = true)
            dirty.clear()
            val now = System.currentTimeMillis()
            val counts = linkedMapOf<String, Int>()
            val places = db.knownPlaceDao().all(Dataset.REAL)

            val photosEnabled = settings.isSourceEnabled(Source.PHOTO)
            val screenshotsEnabled = settings.isSourceEnabled(Source.SCREENSHOT)
            val photosAllowed = Permissions.photos(context) != Permissions.Access.DENIED
            when {
                !photosEnabled && !screenshotsEnabled -> {
                    counts["Photos"] = DISABLED
                    counts["Screenshots"] = DISABLED
                }
                !photosAllowed -> {
                    counts["Photos"] = if (photosEnabled) NOT_ALLOWED else DISABLED
                    counts["Screenshots"] = if (screenshotsEnabled) NOT_ALLOWED else DISABLED
                }
                else -> runCatching {
                    // When photo parsing changes, re-read the lookback once (same IDs, so rows are replaced).
                    val rescan = photosEnabled && prefs.getInt(KEY_MEDIA_VERSION, 0) < MEDIA_INGEST_VERSION
                    val sincePhotos = (if (rescan) null else watermark(Source.PHOTO)) ?: (now - FIRST_SYNC_LOOKBACK_MS)
                    val sinceScreenshots = watermark(Source.SCREENSHOT) ?: (now - FIRST_SYNC_LOOKBACK_MS)
                    val items = media.images(
                        sincePhotos = sincePhotos,
                        places = places,
                        includePhotos = photosEnabled,
                        includeScreenshots = screenshotsEnabled,
                        sinceScreenshots = sinceScreenshots,
                    )
                    upsert(items)
                    if (photosEnabled) {
                        setWatermark(Source.PHOTO, now)
                        prefs.edit().putInt(KEY_MEDIA_VERSION, MEDIA_INGEST_VERSION).apply()
                        counts["Photos"] = items.count { it.source == Source.PHOTO }
                    } else {
                        counts["Photos"] = DISABLED
                    }
                    if (screenshotsEnabled) {
                        setWatermark(Source.SCREENSHOT, now)
                        counts["Screenshots"] = items.count { it.source == Source.SCREENSHOT }
                    } else {
                        counts["Screenshots"] = DISABLED
                    }
                }.onFailure {
                    Log.e(TAG, "Photos/Screenshots sync failed", it)
                    counts["Photos"] = if (photosEnabled) FAILED else DISABLED
                    counts["Screenshots"] = if (screenshotsEnabled) FAILED else DISABLED
                }
            }

            step(counts, "Recordings", settings.isSourceEnabled(Source.AUDIO), Permissions.audio(context)) {
                val since = watermark(Source.AUDIO) ?: (now - FIRST_SYNC_LOOKBACK_MS)
                val items = media.audio(since)
                upsert(items)
                setWatermark(Source.AUDIO, now)
                items.size
            }
            step(counts, "Calendar", settings.isSourceEnabled(Source.CALENDAR), Permissions.calendar(context)) {
                val from = now - FIRST_SYNC_LOOKBACK_MS
                val to = now + CALENDAR_AHEAD_MS
                replaceWindow(Source.CALENDAR, from, to, calendar.window(from, to, places))
                    .also { setWatermark(Source.CALENDAR, now) }
            }
            step(counts, "App usage", settings.isSourceEnabled(Source.APP_USAGE), Permissions.usageAccess(context)) {
                // Re-read from a bit before the last sync, so sessions open at that moment get completed.
                val from = maxOf(now - USAGE_MAX_LOOKBACK_MS, (watermark(Source.APP_USAGE) ?: 0L) - USAGE_OVERLAP_MS)
                replaceWindow(Source.APP_USAGE, from, now, usage.window(from, now))
                    .also { setWatermark(Source.APP_USAGE, now) }
            }
            step(counts, "Stay points", settings.isSourceEnabled(Source.LOCATION), true) {
                location.rebuild(from = now - STAY_REBUILD_MS, to = now + 1)
                    .also { setWatermark(Source.LOCATION, now) }
            }

            // Stay points rebuild their own days inside LocationIngestor; this covers the other sources.
            runCatching { graph.rebuildDays(Dataset.REAL, dirty.toList()) }
                .onFailure { Log.e(TAG, "Timeline rebuild failed", it) }

            val summary = counts.entries.joinToString(" · ") { (k, v) ->
                when (v) {
                    FAILED -> "$k: failed"
                    NOT_ALLOWED -> "$k: not allowed"
                    DISABLED -> "$k: off"
                    else -> "$k: $v"
                }
            }
            _status.value = Status(running = false, lastSync = now, summary = summary)
            Log.i(TAG, "Sync done: $summary")
        } finally {
            _status.value = _status.value.copy(running = false)
            mutex.unlock()
        }
        return _status.value
    }

    /**
     * One failing source must not stop the others. When disabled or without permission the step
     * is skipped and its watermark is NOT moved, so re-enabling/granting later still reads the
     * full lookback.
     */
    private suspend fun step(
        counts: MutableMap<String, Int>,
        name: String,
        enabled: Boolean,
        allowed: Boolean,
        block: suspend () -> Int,
    ) {
        counts[name] = when {
            !enabled -> DISABLED
            !allowed -> NOT_ALLOWED
            else -> runCatching { block() }.getOrElse { Log.e(TAG, "$name sync failed", it); FAILED }
        }
    }

    private suspend fun upsert(items: List<ObservationEntity>) {
        if (items.isEmpty()) return
        dirty += items.map { it.dayKey }
        val labels = db.knownPlaceDao().all(Dataset.REAL).associate { it.id to it.label }
        db.withTransaction {
            db.observationFtsDao().deleteByObsIds(items.map { it.id })
            db.observationDao().upsertAll(items)
            db.observationFtsDao().insertAll(items.map { it.toFts(labels) })
        }
    }

    private suspend fun replaceWindow(source: Source, from: Long, to: Long, items: List<ObservationEntity>): Int {
        val labels = db.knownPlaceDao().all(Dataset.REAL).associate { it.id to it.label }
        dirty += db.observationDao().daysInRange(Dataset.REAL, source, from, to)
        dirty += items.map { it.dayKey }
        db.withTransaction {
            val old = db.observationDao().idsInRange(Dataset.REAL, source, from, to)
            if (old.isNotEmpty()) {
                db.observationFtsDao().deleteByObsIds(old)
                db.observationDao().deleteByIds(old)
            }
            db.observationDao().upsertAll(items)
            db.observationFtsDao().insertAll(items.map { it.toFts(labels) })
        }
        return items.size
    }

    private suspend fun watermark(source: Source): Long? = db.syncStateDao().get(source)?.watermark
    private suspend fun setWatermark(source: Source, value: Long) = db.syncStateDao().upsert(SyncStateEntity(source, value))

    private companion object {
        const val TAG = "LifeCache"
        const val KEY_MEDIA_VERSION = "media_ingest_version"
        /** Bump when MediaStoreIngestor's output changes. 2 = received chat images marked, 3 = clock skew noted, 4 = sent vs received chat images. */
        const val MEDIA_INGEST_VERSION = 4
        const val FAILED = -1
        const val NOT_ALLOWED = -2
        const val DISABLED = -3
        const val DAY_MS = 24 * 3_600_000L
        const val FIRST_SYNC_LOOKBACK_MS = 14 * DAY_MS
        const val CALENDAR_AHEAD_MS = 7 * DAY_MS
        const val USAGE_MAX_LOOKBACK_MS = 7 * DAY_MS
        const val USAGE_OVERLAP_MS = 2 * 3_600_000L
        const val STAY_REBUILD_MS = 3 * DAY_MS
    }
}
