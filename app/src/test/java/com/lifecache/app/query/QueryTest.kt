package com.lifecache.app.query

import com.lifecache.app.data.db.Dataset
import com.lifecache.app.engine.ContradictionRules
import com.lifecache.app.engine.Reconstructor
import com.lifecache.app.ingest.seed.SeedParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

class DateParserTest {
    private val sat = LocalDate.of(2026, 12, 5) // the day before submission
    private val thu = LocalDate.of(2026, 12, 3)

    private fun day(q: String, today: LocalDate = sat) = DateParser.parse(q, today)?.let { it.from to it.to }

    @Test fun lastWeekday_isStrictlyBeforeToday() {
        assertEquals(thu to thu, day("What happened during my college presentation last Thursday?"))
        // On a Thursday, "last Thursday" is a week ago (same rule as the demo seed).
        assertEquals(LocalDate.of(2026, 11, 26).let { it to it }, day("last thursday", thu))
    }

    @Test fun relativeDays() {
        assertEquals(sat to sat, day("what did I do today"))
        assertEquals(LocalDate.of(2026, 12, 4).let { it to it }, day("yesterday morning"))
        assertEquals(thu to thu, day("the day before yesterday"))
        assertEquals(thu to thu, day("2 days ago"))
        assertEquals(thu to thu, day("two days ago"))
        assertEquals(LocalDate.of(2026, 12, 2).let { it to it }, day("on Wednesday"))
    }

    @Test fun weeks() {
        assertEquals(LocalDate.of(2026, 11, 23) to LocalDate.of(2026, 11, 29), day("last week"))
        assertEquals(LocalDate.of(2026, 11, 30) to sat, day("this week"))
    }

    @Test fun plainDates() {
        assertEquals(thu to thu, day("3 Dec"))
        assertEquals(thu to thu, day("Dec 3"))
        assertEquals(thu to thu, day("3rd of December"))
        assertEquals(thu to thu, day("2026-12-03"))
        assertEquals(thu to thu, day("3/12"))
        // A date later this year means last year's.
        assertEquals(LocalDate.of(2025, 12, 25).let { it to it }, day("25 Dec"))
    }

    @Test fun partsOfDay() {
        val q = DateParser.parse("Where was I on Thursday morning?", sat)!!
        assertEquals(DayPart.MORNING, q.part)
        assertEquals(DayPart.EVENING, DateParser.parse("this evening", sat)!!.part)
    }

    @Test fun noDate() {
        assertNull(DateParser.parse("did I attend the lab session", sat))
        assertNull(DateParser.parse("photos at the seminar hall", sat))
    }
}

/** D4.10: ten questions with known answers on the seeded days (GUIDE §11). */
class EvaluationTest {
    private val zone = ZoneId.of("Asia/Kolkata")
    private val today = LocalDate.of(2026, 12, 5)
    private fun resource(path: String) = javaClass.classLoader!!.getResource(path)!!.readText()
    private val places = SeedParser.parsePlaces(resource("seed/places.json"))
    private val obs = SeedParser.parseDay(resource("seed/demo_thursday.json"), today, zone) +
        SeedParser.parseDay(resource("seed/ghost_wednesday.json"), today, zone)
    private val labels = places.associate { it.id to it.label }
    private val days = listOf("2026-12-03", "2026-12-02").map { key ->
        val g = Reconstructor.buildDay(Dataset.DEMO, key, obs, places, emptyList(), zone)
        DayData(key, g.events, g.inferences, g.contradictions, g.edges, obs.filter { it.dayKey == key }, labels)
    }
    private val presentation = Reconstructor.eventId("demo:thu:cal:presentation")
    private val lab = Reconstructor.eventId("demo:wed:cal:lab")
    private fun ask(q: String) = QueryEngine.answer(q, today, days, zone)
    private fun hhmm(m: Long) = DateTimeFormatter.ofPattern("HH:mm").format(Instant.ofEpochMilli(m).atZone(zone))

    @Test fun q1_exampleQuestion_matchesTheBriefsReconstruction() {
        val a = ask("What happened during my college presentation last Thursday?")
        assertEquals(presentation, a.events.first().id)
        val n = a.narrative!!
        assertEquals(presentation, n.eventId)
        val byTime = n.lines.groupBy { hhmm(it.time) }
        // The six rows of the brief's expected table (GUIDE §2).
        assertTrue(byTime.getValue("09:12").any { it.text == "Arrived at Campus" && it.kind == LineKind.EVIDENCE })
        assertTrue(byTime.getValue("09:40").any { it.text.startsWith("Opened PowerPoint") })
        assertTrue(byTime.getValue("10:03").any { it.text.startsWith("Recorded audio") })
        assertTrue(byTime.getValue("10:21").any { it.text.startsWith("Took a photo") })
        assertTrue(byTime.getValue("10:45").any { it.text.startsWith("Likely shared a document") && it.kind == LineKind.INFERENCE })
        assertTrue(byTime.getValue("11:15").any { it.text == "Left Campus" })
        // Evidence and inference are never mixed, and every line points somewhere.
        assertTrue(n.lines.all { it.refs.isNotEmpty() })
        assertTrue(n.lines.filter { it.kind == LineKind.INFERENCE }.all { it.refs.single().startsWith("INF:") })
        assertTrue(n.lines.filter { it.kind == LineKind.EVIDENCE }.none { l -> l.refs.any { it.startsWith("INF:") } })
        assertEquals(1, n.notes.size) // venue mismatch
    }

    @Test fun q2_wholeDay() {
        val a = ask("What did I do on Wednesday?")
        assertNull(a.narrative!!.eventId)
        assertEquals(listOf("2026-12-02"), a.dayKeys)
        assertTrue(a.events.any { it.id == lab })
    }

    @Test fun q3_noDate_findsTheGhostEvent() {
        val a = ask("Did I attend the lab session?")
        assertEquals(lab, a.events.first().id)
        assertTrue(a.narrative!!.notes.single().refs.single().startsWith("CON:"))
        assertTrue(a.events.first().confidence <= 0.25 + 1e-9)
    }

    @Test fun q4_sharing() {
        val a = ask("When did I share the presentation?")
        assertEquals(presentation, a.events.first().id)
        assertTrue(a.narrative!!.lines.any { it.text.contains("WhatsApp opened 2 min after PowerPoint") })
    }

    @Test fun q5_partOfDay() {
        val a = ask("Where was I on Thursday morning?")
        val titles = a.events.map { it.title }
        assertEquals(listOf("At Hostel", "Morning alarms · Clock", "At Campus", "College presentation", "At Campus", "At Hostel"), titles)
        assertTrue(a.narrative!!.lines.any { it.kind == LineKind.INFERENCE && it.text.startsWith("Travelled from Hostel to Campus") })
    }

    @Test fun q6_recordingKeyword() {
        assertEquals(presentation, ask("What did I record last Thursday?").events.first().id)
    }

    @Test fun q7_plainDate() {
        val a = ask("Show me 3 Dec")
        assertEquals(listOf("2026-12-03"), a.dayKeys)
        assertNull(a.narrative!!.eventId)
        assertEquals(listOf("2026-12-03"), a.events.map { it.dayKey }.distinct())
        assertEquals(days.first().events.size, a.events.size)
    }

    @Test fun q8_placeAndAfternoon() {
        val a = ask("Was I at the hostel on Wednesday afternoon?")
        assertEquals("At Hostel", a.events.first().title)
        assertEquals("2026-12-02", a.dayKeys.single())
    }

    @Test fun q9_placeOfAPhoto() {
        val a = ask("photo at the seminar hall")
        assertEquals(presentation, a.events.first().id)
        assertTrue(a.narrative!!.lines.any { it.text == "Took a photo (IMG_2041) at Seminar Hall" })
    }

    @Test fun q10_noData_saysSo() {
        val a = ask("What happened last Friday?")
        assertFalse(a.found)
        assertEquals("2026-12-04", a.interpretation.dates!!.from.toString()) // yesterday: no demo data that day
    }

    @Test fun narrative_conflictNoteExplainsVenue() {
        val note = ask("college presentation").narrative!!.notes.single()
        assertTrue(note.text.contains("Room 204") && note.text.contains("Seminar Hall"))
        assertNotNull(days.first().contradictions.firstOrNull { it.kind == ContradictionRules.VENUE_MISMATCH })
    }
}
