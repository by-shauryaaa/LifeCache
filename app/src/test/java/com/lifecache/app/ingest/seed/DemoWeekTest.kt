package com.lifecache.app.ingest.seed

import com.lifecache.app.data.db.Dataset
import com.lifecache.app.data.repo.AskRepository
import com.lifecache.app.engine.Clusterer
import com.lifecache.app.engine.ContradictionRules
import com.lifecache.app.engine.InferenceRules
import com.lifecache.app.engine.Reconstructor
import com.lifecache.app.query.DayData
import com.lifecache.app.query.QueryEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.temporal.TemporalAdjusters

/** The whole demo week through the engine and Ask, as it looks on any day it might be shown. */
class DemoWeekTest {
    private val zone = ZoneId.of("Asia/Kolkata")
    private fun resource(path: String) = javaClass.classLoader!!.getResource(path)!!.readText()
    private val places = SeedParser.parsePlaces(resource("seed/places.json"))
    private val labels = places.associate { it.id to it.label }
    private fun at(date: LocalDate, hour: Int, min: Int = 0): ZonedDateTime = date.atTime(hour, min).atZone(zone)
    private val tuesday = LocalDate.of(2026, 12, 8)

    private fun week(now: ZonedDateTime): List<DayData> {
        val obs = SeedParser.parseWeek(::resource, now)
        return obs.map { it.dayKey }.distinct().sortedDescending().map { key ->
            val g = Reconstructor.buildDay(Dataset.DEMO, key, obs, places, emptyList(), zone)
            DayData(key, g.events, g.inferences, g.contradictions, g.edges, obs.filter { it.dayKey == key }, labels)
        }
    }

    @Test
    fun coversTheSevenDaysBeforeTodayOnEveryWeekday() {
        for (i in 0L until 7) {
            val today = tuesday.plusDays(i)
            val keys = week(at(today, 22)).map { it.dayKey }
            assertEquals((0L..7).map { today.minusDays(it).toString() }, keys)
        }
    }

    @Test
    fun todayOnlyHoldsWhatHasHappened() {
        for (hour in 0..23) {
            val now = at(tuesday, hour, 20)
            val ms = now.toInstant().toEpochMilli()
            val rows = SeedParser.today(::resource, now)
            assertTrue(rows.all { it.startTime <= ms && it.dayKey == tuesday.toString() })
            assertTrue(rows.filter { it.source.name == "LOCATION" }.all { it.endTime!! <= ms })
        }
        assertTrue(SeedParser.today(::resource, at(tuesday, 3)).isEmpty())
    }

    @Test
    fun onlyTheTwoPlannedConflicts() {
        for (hour in listOf(1, 9, 13, 18, 23)) {
            val conflicts = week(at(tuesday, hour)).flatMap { it.contradictions }.map { it.kind }
            assertEquals(listOf(ContradictionRules.VENUE_MISMATCH, ContradictionRules.GHOST_EVENT), conflicts)
        }
    }

    @Test
    fun showsEveryKindOfInference() {
        val kinds = week(at(tuesday, 23)).flatMap { it.inferences }.map { it.kind }.toSet()
        assertEquals(
            setOf(
                InferenceRules.PRESENCE, InferenceRules.ATTENDANCE, InferenceRules.PRESENTING, InferenceRules.SHARED_DOCUMENT, InferenceRules.TRAVEL,
                InferenceRules.PAID, InferenceRules.RIDE, InferenceRules.ALARMS, InferenceRules.CALL, InferenceRules.JOINED_ONLINE, InferenceRules.UP_LATE,
            ),
            kinds,
        )
    }

    @Test
    fun everyPastDayHasAPictureAndAFewEvents() {
        for (d in week(at(tuesday, 1))) {
            assertTrue(d.dayKey, d.observations.any { it.source.name == "PHOTO" })
            assertTrue(d.dayKey, d.events.count { !Clusterer.isPhoneUse(it.id) } >= 5)
        }
    }

    /** Each suggested question, on each weekday it might be asked. */
    @Test
    fun suggestedQuestionsFindTheRightThing() {
        val expected = listOf("College presentation", "Lab session", "Tickets", null, "Birthday dinner", "Laundry · WashMate, Google Pay")
        for (i in 0L until 7) {
            val today = tuesday.plusDays(i)
            val days = week(at(today, 20))
            AskRepository.DEMO_QUESTIONS.zip(expected).forEach { (q, title) ->
                val a = QueryEngine.answer(q, today, days, zone)
                assertNotNull("$q on $today", a.narrative)
                if (title != null) assertTrue("$q on $today", a.events.first().title.startsWith(title))
                else assertEquals(listOf(today.with(TemporalAdjusters.previous(DayOfWeek.SATURDAY)).toString()), a.dayKeys)
            }
        }
    }
}
