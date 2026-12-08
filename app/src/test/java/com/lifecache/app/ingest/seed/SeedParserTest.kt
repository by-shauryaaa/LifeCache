package com.lifecache.app.ingest.seed

import com.lifecache.app.data.db.Dataset
import com.lifecache.app.data.db.Source
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class SeedParserTest {

    private val zone = ZoneId.of("Asia/Kolkata")

    private fun resource(path: String): String =
        javaClass.classLoader!!.getResource(path)!!.readText()

    @Test
    fun demoThursday_isMostRecentThursdayStrictlyBeforeToday() {
        fun thursday(today: LocalDate) = SeedParser.parseDay(resource("seed/demo_thursday.json"), today, zone).map { it.dayKey }.distinct().single()
        // Week of the hackathon: Thu Dec 3, 2026.
        assertEquals("2026-11-26", thursday(LocalDate.of(2026, 12, 1))) // Tue
        assertEquals("2026-11-26", thursday(LocalDate.of(2026, 12, 3))) // Thu -> week before
        assertEquals("2026-12-03", thursday(LocalDate.of(2026, 12, 4))) // Fri
        assertEquals("2026-12-03", thursday(LocalDate.of(2026, 12, 6))) // Sun
    }

    @Test
    fun demoThursday_landsOnAnchorAndIsDemoData() {
        val today = LocalDate.of(2026, 12, 8)
        val obs = SeedParser.parseDay(resource("seed/demo_thursday.json"), today, zone)
        assertTrue(obs.isNotEmpty())
        assertTrue(obs.all { it.dataset == Dataset.DEMO })
        assertTrue(obs.all { it.dayKey == "2026-12-03" })
        assertTrue(obs.all { it.reliability in 0.0..1.0 })
        assertTrue(obs.all { it.endTime == null || it.endTime!! >= it.startTime })
        // The example scenario needs these sources.
        val sources = obs.map { it.source }.toSet()
        assertTrue(sources.containsAll(setOf(Source.LOCATION, Source.CALENDAR, Source.APP_USAGE, Source.AUDIO, Source.PHOTO)))
    }

    @Test
    fun ghostWednesday_landsOnTheDayBefore() {
        val obs = SeedParser.parseDay(resource("seed/ghost_wednesday.json"), LocalDate.of(2026, 12, 8), zone)
        assertTrue(obs.all { it.dayKey == "2026-12-02" })
    }

    @Test
    fun seedIds_areUniqueAndDeterministic() {
        val now = LocalDate.of(2026, 12, 8).atTime(23, 59).atZone(zone)
        val all = SeedParser.parseWeek(::resource, now)
        assertEquals(all.size, all.map { it.id }.toSet().size)
        // Re-seeding for a different week keeps the same IDs (GUIDE §6 #18-19).
        val nextWeek = SeedParser.parseWeek(::resource, now.plusWeeks(1))
        assertEquals(all.map { it.id }, nextWeek.map { it.id })
    }

    @Test
    fun observationPlaces_existInPlacesFile() {
        val placeIds = SeedParser.parsePlaces(resource("seed/places.json")).map { it.id }.toSet()
        val used = SeedParser.parseWeek(::resource, LocalDate.of(2026, 12, 8).atTime(23, 59).atZone(zone))
            .mapNotNull { it.placeId }
        assertTrue("Unknown place ids: ${used - placeIds}", placeIds.containsAll(used))
    }
}
