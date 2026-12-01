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
    fun anchorThursday_isMostRecentThursdayStrictlyBeforeToday() {
        // Week of the hackathon: Thu Dec 3, 2026.
        assertEquals(LocalDate.of(2026, 11, 26), SeedParser.anchorThursday(LocalDate.of(2026, 12, 1))) // Tue
        assertEquals(LocalDate.of(2026, 11, 26), SeedParser.anchorThursday(LocalDate.of(2026, 12, 3))) // Thu -> week before
        assertEquals(LocalDate.of(2026, 12, 3), SeedParser.anchorThursday(LocalDate.of(2026, 12, 4)))  // Fri
        assertEquals(LocalDate.of(2026, 12, 3), SeedParser.anchorThursday(LocalDate.of(2026, 12, 6)))  // Sun (demo day)
    }

    @Test
    fun demoThursday_landsOnAnchorAndIsDemoData() {
        val anchor = LocalDate.of(2026, 12, 3)
        val obs = SeedParser.parseDay(resource("seed/demo_thursday.json"), anchor, zone)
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
        val obs = SeedParser.parseDay(resource("seed/ghost_wednesday.json"), LocalDate.of(2026, 12, 3), zone)
        assertTrue(obs.all { it.dayKey == "2026-12-02" })
    }

    @Test
    fun seedIds_areUniqueAndDeterministic() {
        val anchor = LocalDate.of(2026, 12, 3)
        val all = listOf("seed/demo_thursday.json", "seed/ghost_wednesday.json")
            .flatMap { SeedParser.parseDay(resource(it), anchor, zone) }
        assertEquals(all.size, all.map { it.id }.toSet().size)
        // Re-seeding for a different week keeps the same IDs (GUIDE §6 #18-19).
        val nextWeek = listOf("seed/demo_thursday.json", "seed/ghost_wednesday.json")
            .flatMap { SeedParser.parseDay(resource(it), anchor.plusWeeks(1), zone) }
        assertEquals(all.map { it.id }, nextWeek.map { it.id })
    }

    @Test
    fun observationPlaces_existInPlacesFile() {
        val placeIds = SeedParser.parsePlaces(resource("seed/places.json")).map { it.id }.toSet()
        val anchor = LocalDate.of(2026, 12, 3)
        val used = listOf("seed/demo_thursday.json", "seed/ghost_wednesday.json")
            .flatMap { SeedParser.parseDay(resource(it), anchor, zone) }
            .mapNotNull { it.placeId }
        assertTrue("Unknown place ids: ${used - placeIds}", placeIds.containsAll(used))
    }
}
