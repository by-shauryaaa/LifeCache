package com.lifecache.app.ingest

import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import com.lifecache.app.data.db.AppCategory
import com.lifecache.app.engine.AppPurposes
import com.lifecache.app.data.db.Dataset
import com.lifecache.app.data.db.DayKey
import com.lifecache.app.data.db.ObservationEntity
import com.lifecache.app.data.db.Source
import java.time.ZoneId

/**
 * App sessions from UsageStatsManager.queryEvents() (D2.4). Android keeps this history only a
 * few days, so it must be synced the same day (GUIDE §9.1).
 */
class UsageIngestor(private val context: Context) {

    /** Sessions that START inside [from, to). Sessions already open at [from] are skipped. */
    fun window(from: Long, to: Long, zone: ZoneId = ZoneId.systemDefault()): List<ObservationEntity> {
        if (!Permissions.usageAccess(context)) return emptyList()
        val usm = context.getSystemService(UsageStatsManager::class.java)
        val events = mutableListOf<UsageEvt>()
        val raw = usm.queryEvents(from, to)
        val e = UsageEvents.Event()
        while (raw.hasNextEvent()) {
            raw.getNextEvent(e)
            val kind = when (e.eventType) {
                UsageEvents.Event.ACTIVITY_RESUMED -> UsageEvt.Kind.RESUMED
                UsageEvents.Event.ACTIVITY_PAUSED -> UsageEvt.Kind.PAUSED
                UsageEvents.Event.SCREEN_NON_INTERACTIVE, UsageEvents.Event.KEYGUARD_SHOWN -> UsageEvt.Kind.SCREEN_OFF
                else -> null
            } ?: continue
            events += UsageEvt(e.timeStamp, e.packageName, kind)
        }

        val ignored = ignoredPackages()
        val pm = context.packageManager
        return UsageSessions.build(events, windowEnd = to)
            .filter { it.pkg !in ignored }
            .map { s ->
                ObservationEntity(
                    id = "REAL:APP_USAGE:${s.pkg}:${s.start}",
                    dataset = Dataset.REAL,
                    source = Source.APP_USAGE,
                    startTime = s.start,
                    endTime = s.end,
                    dayKey = DayKey.of(s.start, zone),
                    timeUncertaintySec = 1,
                    lat = null, lng = null, accuracyM = null, placeId = null,
                    title = label(pm, s.pkg),
                    text = null,
                    appCategory = UsageSessions.category(s.pkg, AppPurposes.categoryOf("package:${s.pkg}", label(pm, s.pkg), androidCategory(pm, s.pkg))),
                    sourceUri = "package:${s.pkg}",
                    reliability = 0.70, // GUIDE §10.3
                )
            }
    }

    /** Our own app, the home screen and the system UI aren't "doing something". */
    private fun ignoredPackages(): Set<String> {
        val home = context.packageManager.resolveActivity(
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), PackageManager.MATCH_DEFAULT_ONLY,
        )?.activityInfo?.packageName
        return setOfNotNull(context.packageName, home, "com.android.systemui", "android")
    }

    /** Android's own app category, only used when our map doesn't know the package. */
    private fun androidCategory(pm: PackageManager, pkg: String): AppCategory? = runCatching {
        when (pm.getApplicationInfo(pkg, 0).category) {
            ApplicationInfo.CATEGORY_AUDIO -> AppCategory.MUSIC
            ApplicationInfo.CATEGORY_VIDEO -> AppCategory.VIDEO
            ApplicationInfo.CATEGORY_SOCIAL -> AppCategory.SOCIAL
            ApplicationInfo.CATEGORY_MAPS -> AppCategory.NAVIGATION
            ApplicationInfo.CATEGORY_IMAGE -> AppCategory.CAMERA
            else -> null
        }
    }.getOrNull()

    private fun label(pm: PackageManager, pkg: String): String = runCatching {
        pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
    }.getOrDefault(pkg)
}
