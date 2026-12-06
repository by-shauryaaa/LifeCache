package com.lifecache.app.ingest

import android.content.ContentUris
import android.content.Context
import android.provider.CalendarContract
import android.util.Log
import com.lifecache.app.data.db.Dataset
import com.lifecache.app.data.db.DayKey
import com.lifecache.app.data.db.KnownPlaceEntity
import com.lifecache.app.data.db.ObservationEntity
import com.lifecache.app.data.db.Source
import com.lifecache.app.engine.Calendars
import java.time.ZoneId

/**
 * Calendar events (D2.3). Uses the Instances table so repeating events expand correctly.
 * Events get edited, so the sync replaces a whole time window instead of using a watermark.
 */
class CalendarIngestor(private val context: Context) {

    fun window(from: Long, to: Long, places: List<KnownPlaceEntity>, zone: ZoneId = ZoneId.systemDefault()): List<ObservationEntity> {
        if (!Permissions.calendar(context)) return emptyList()
        val uri = CalendarContract.Instances.CONTENT_URI.buildUpon().also {
            ContentUris.appendId(it, from)
            ContentUris.appendId(it, to)
        }.build()
        val projection = arrayOf(
            CalendarContract.Instances.EVENT_ID,
            CalendarContract.Instances.BEGIN,
            CalendarContract.Instances.END,
            CalendarContract.Instances.TITLE,
            CalendarContract.Instances.EVENT_LOCATION,
            CalendarContract.Instances.ALL_DAY,
            CalendarContract.Instances.CALENDAR_DISPLAY_NAME,
        )
        val out = mutableListOf<ObservationEntity>()
        context.contentResolver.query(uri, projection, null, null, "${CalendarContract.Instances.BEGIN} ASC")?.use { c ->
            while (c.moveToNext()) {
                runCatching {
                    if (c.getInt(5) == 1) return@runCatching // all-day events say nothing about a time
                    val eventId = c.getLong(0)
                    val begin = c.getLong(1) // millis
                    val end = c.getLong(2)
                    val location = c.getString(4)?.trim()?.takeIf { it.isNotEmpty() }
                    out += ObservationEntity(
                        id = "REAL:CALENDAR:$eventId:$begin",
                        dataset = Dataset.REAL,
                        source = Source.CALENDAR,
                        startTime = begin,
                        endTime = end.takeIf { it >= begin },
                        dayKey = DayKey.of(begin, zone),
                        timeUncertaintySec = 0,
                        lat = null, lng = null, accuracyM = null,
                        placeId = location?.let { matchPlace(it, places)?.id },
                        title = c.getString(3)?.takeIf { it.isNotBlank() } ?: "Calendar event",
                        // Which calendar it's from ("Classes") rides along as a second line (GUIDE §22).
                        text = Calendars.text(location, c.getString(6)),
                        appCategory = null,
                        sourceUri = ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, eventId).toString(),
                        reliability = 0.50, // GUIDE §10.3: a plan, not proof
                    )
                }.onFailure { Log.w("LifeCache", "Skipped one calendar event", it) }
            }
        }
        return out
    }

    companion object {
        /** Calendar location text vs. KnownPlace labels (no Geocoder, GUIDE §6). Longest label wins. */
        fun matchPlace(location: String, places: List<KnownPlaceEntity>): KnownPlaceEntity? =
            places.filter { location.contains(it.label, ignoreCase = true) || it.label.contains(location, ignoreCase = true) }
                .maxByOrNull { it.label.length }
    }
}
