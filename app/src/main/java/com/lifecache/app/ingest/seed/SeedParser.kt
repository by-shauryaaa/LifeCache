package com.lifecache.app.ingest.seed

import com.lifecache.app.data.db.AppCategory
import com.lifecache.app.data.db.Dataset
import com.lifecache.app.data.db.DayKey
import com.lifecache.app.data.db.KnownPlaceEntity
import com.lifecache.app.data.db.ObservationEntity
import com.lifecache.app.data.db.Source
import kotlinx.serialization.json.Json
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.temporal.TemporalAdjusters

/**
 * Pure Kotlin (no Android imports) so it can be unit-tested on the PC.
 * Turns the seed JSON into DEMO rows: the seven days before today, and today so far.
 */
object SeedParser {

    private val json = Json { ignoreUnknownKeys = true }

    /** One file per weekday. "Strictly before today" is also what the query DateParser means by "last Thursday". */
    val WEEK = listOf("monday", "tuesday", "ghost_wednesday", "demo_thursday", "friday", "saturday", "sunday").map { "seed/$it.json" }
    const val TODAY = "seed/today.json"

    fun parsePlaces(text: String): List<KnownPlaceEntity> =
        json.decodeFromString<SeedPlaces>(text).places.map {
            KnownPlaceEntity(
                id = it.id, dataset = Dataset.DEMO, label = it.label,
                lat = it.lat, lng = it.lng, radiusM = it.radiusM,
            )
        }

    /** Every demo day, as it stands at [now]: the week before, plus what has already happened today. */
    fun parseWeek(read: (String) -> String, now: ZonedDateTime): List<ObservationEntity> {
        val past = WEEK.flatMap { parseDay(read(it), now.toLocalDate(), now.zone) }
        return past + today(read, now)
    }

    /** Today up to [now]: later items aren't there yet, and one still going on ends now. */
    fun today(read: (String) -> String, now: ZonedDateTime): List<ObservationEntity> {
        val ms = now.toInstant().toEpochMilli()
        return parseDay(read(TODAY), now.toLocalDate(), now.zone).filter { it.startTime <= ms }.map { o ->
            // A calendar slot's end is known in advance; nothing else's is.
            if (o.source != Source.CALENDAR && (o.endTime ?: ms) > ms) o.copy(endTime = ms) else o
        }
    }

    /** One demo day, on its most recent date strictly before [today] (or on [today] itself, for today's file). */
    fun parseDay(text: String, today: LocalDate, zone: ZoneId): List<ObservationEntity> {
        val day = json.decodeFromString<SeedDay>(text)
        val date = day.weekday?.let { today.with(TemporalAdjusters.previous(DayOfWeek.valueOf(it))) } ?: today
        return day.observations.map { o ->
            val start = toMillis(date, o.start, zone)
            ObservationEntity(
                id = o.id,
                dataset = Dataset.DEMO,
                source = Source.valueOf(o.source),
                startTime = start,
                endTime = o.end?.let { toMillis(date, it, zone) },
                dayKey = DayKey.of(start, zone),
                timeUncertaintySec = o.uncertaintySec,
                lat = o.lat,
                lng = o.lng,
                accuracyM = o.accuracyM,
                placeId = o.place,
                title = o.title,
                text = o.text,
                appCategory = o.appCategory?.let { AppCategory.valueOf(it) },
                sourceUri = o.uri ?: "seed:${o.id}",
                reliability = o.reliability,
            )
        }
    }

    private fun toMillis(date: LocalDate, hhmm: String, zone: ZoneId): Long =
        date.atTime(LocalTime.parse(hhmm)).atZone(zone).toInstant().toEpochMilli()
}
