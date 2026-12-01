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

/**
 * Pure Kotlin (no Android imports) so it can be unit-tested on the PC.
 * Turns the seed JSON into DEMO rows placed relative to "last Thursday".
 */
object SeedParser {

    private val json = Json { ignoreUnknownKeys = true }

    /**
     * The demo's "last Thursday": the most recent Thursday strictly before [today].
     * Fri..Wed -> the Thursday just gone; on a Thursday -> the Thursday a week earlier.
     * The query DateParser (Day 4) must use the same meaning of "last Thursday".
     */
    fun anchorThursday(today: LocalDate): LocalDate {
        var d = today.minusDays(1)
        while (d.dayOfWeek != DayOfWeek.THURSDAY) d = d.minusDays(1)
        return d
    }

    fun parsePlaces(text: String): List<KnownPlaceEntity> =
        json.decodeFromString<SeedPlaces>(text).places.map {
            KnownPlaceEntity(
                id = it.id, dataset = Dataset.DEMO, label = it.label,
                lat = it.lat, lng = it.lng, radiusM = it.radiusM,
            )
        }

    fun parseDay(text: String, anchor: LocalDate, zone: ZoneId): List<ObservationEntity> {
        val day = json.decodeFromString<SeedDay>(text)
        val date = anchor.plusDays(day.dayOffset.toLong())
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
