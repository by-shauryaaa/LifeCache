package com.lifecache.app.engine

import com.lifecache.app.data.db.ContradictionResolutionEntity
import com.lifecache.app.data.db.Dataset
import com.lifecache.app.data.db.EdgeType
import com.lifecache.app.data.db.ObservationEntity
import com.lifecache.app.data.db.Source
import com.lifecache.app.ingest.seed.SeedParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

/** D3.8: the engine on both seeded demo days (GUIDE §9.3). */
class ReconstructorTest {
    private val zone = ZoneId.of("Asia/Kolkata")
    private val today = LocalDate.of(2026, 12, 8)
    private val thu = "2026-12-03"
    private val wed = "2026-12-02"

    private fun resource(path: String) = javaClass.classLoader!!.getResource(path)!!.readText()
    private val places = SeedParser.parsePlaces(resource("seed/places.json"))
    private val obs = SeedParser.parseDay(resource("seed/demo_thursday.json"), today, zone) +
        SeedParser.parseDay(resource("seed/ghost_wednesday.json"), today, zone)

    private fun build(day: String, resolutions: List<ContradictionResolutionEntity> = emptyList()) =
        Reconstructor.buildDay(Dataset.DEMO, day, obs, places, resolutions, zone)

    private val presentation = Reconstructor.eventId("demo:thu:cal:presentation")
    private val lab = Reconstructor.eventId("demo:wed:cal:lab")

    // ---- Thursday: the example scenario ----

    @Test
    fun thursday_eventsInOrder() {
        val g = build(thu)
        assertEquals(
            listOf(
                "At Hostel", "Morning alarms · Clock", "At Campus", "College presentation", "At Campus", "At Hostel",
                "At Corner Café", "Payment · Google Pay", "At Hostel", "Phone call · Phone",
            ),
            g.events.map { it.title },
        )
        val p = g.events.first { it.id == presentation }
        assertEquals("demo:place:room204", p.placeId)
        assertEquals(60, ((p.end - p.start) / 60_000).toInt())
    }

    @Test
    fun thursday_evidenceAttachesToThePresentation() {
        val g = build(thu)
        val supports = g.edges.filter { it.toId == presentation && it.type == EdgeType.SUPPORTS }.map { it.fromId }.toSet()
        assertTrue(
            supports.containsAll(
                setOf(
                    "demo:thu:cal:presentation", "demo:thu:app:ppt", "demo:thu:audio:1",
                    "demo:thu:photo:2041", "demo:thu:app:whatsapp", "demo:thu:loc:campus-2",
                ),
            ),
        )
        // The 09:35 screenshot belongs to the time on campus before the slot.
        val shot = g.edges.single { it.fromId == "demo:thu:shot:1" && it.type == EdgeType.SUPPORTS }
        assertEquals("At Campus", g.events.first { it.id == shot.toId }.title)
    }

    @Test
    fun thursday_presentationInferences() {
        val g = build(thu)
        val kinds = g.inferences.groupBy { it.kind }
        assertEquals(1, kinds[InferenceRules.PRESENCE]?.size)
        assertEquals(1, kinds[InferenceRules.ATTENDANCE]?.size)
        assertEquals(1, kinds[InferenceRules.PRESENTING]?.size)
        assertEquals(1, kinds[InferenceRules.SHARED_DOCUMENT]?.size)
        assertEquals(4, kinds[InferenceRules.TRAVEL]?.size) // campus and the café, there and back

        val presence = kinds.getValue(InferenceRules.PRESENCE).single()
        assertTrue(presence.explanation.contains("Campus"))
        assertTrue(presence.explanation.contains("10:00–10:40"))

        val share = kinds.getValue(InferenceRules.SHARED_DOCUMENT).single()
        assertEquals(0.50, share.confidence, 1e-9) // lowered in GUIDE §22.3 (R4 tightened)
        assertTrue(share.explanation.contains("WhatsApp opened 2 min after PowerPoint"))

        // Inferences point back at their sources and their event.
        val derived = g.edges.filter { it.fromId == share.id && it.type == EdgeType.DERIVED_FROM }.map { it.toId }.toSet()
        assertEquals(setOf("demo:thu:app:ppt", "demo:thu:app:whatsapp"), derived)
        assertTrue(g.edges.any { it.fromId == share.id && it.toId == presentation && it.type == EdgeType.DURING })
    }

    @Test
    fun thursday_venueMismatchLowersConfidence() {
        val g = build(thu)
        val c = g.contradictions.single()
        assertEquals(ContradictionRules.VENUE_MISMATCH, c.kind)
        assertTrue(c.explanation.contains("Room 204"))
        assertTrue(c.explanation.contains("Seminar Hall"))
        val p = g.events.first { it.id == presentation }
        val members = obs.filter { o -> g.edges.any { it.fromId == o.id && it.toId == presentation && it.type == EdgeType.SUPPORTS } }
        val unpenalised = Scorer.scoreEvent(Clusterer.Kind.CALENDAR, members).confidence
        assertEquals(unpenalised - EngineConfig.CONTRADICTION_PENALTY, p.confidence, 1e-9)
    }

    @Test
    fun thursday_trustingThePhotoMovesTheEventAndRemovesThePenalty() {
        val key = build(thu).contradictions.single().key
        val g = build(thu, listOf(ContradictionResolutionEntity(Dataset.DEMO, key, "demo:thu:photo:2041", 1)))
        val p = g.events.first { it.id == presentation }
        assertEquals("demo:place:seminar", p.placeId)
        assertTrue(p.confidence > 0.9)
        // The conflict is still listed (never silently dropped), just resolved.
        assertEquals(key, g.contradictions.single().key)
    }

    @Test
    fun rebuild_isDeterministic() {
        assertEquals(build(thu), build(thu))
        assertEquals(build(wed), build(wed))
    }

    // ---- Wednesday: the ghost event ----

    @Test
    fun wednesday_ghostEvent() {
        val g = build(wed)
        val c = g.contradictions.single()
        assertEquals(ContradictionRules.GHOST_EVENT, c.kind)
        assertTrue(c.explanation.contains("Hostel"))
        assertTrue(c.explanation.contains("YouTube"))
        // The hostel visit stays whole and keeps the phone use; the lab session is weak.
        val hostel = g.events.single { e -> e.title == "At Hostel" && g.edges.any { it.fromId == "demo:wed:loc:hostel" && it.toId == e.id } }
        val labEvent = g.events.single { it.id == lab }
        assertTrue(g.edges.any { it.fromId == "demo:wed:app:youtube" && it.toId == hostel.id && it.type == EdgeType.SUPPORTS })
        assertTrue(labEvent.confidence <= 0.25 + 1e-9)
        assertTrue(hostel.confidence >= 0.79)
        // Watching YouTube there doesn't make the visit more certain: only the stay point counts.
        assertEquals(0.80, hostel.confidence, 1e-9)
        assertFalse(g.inferences.any { i -> i.kind == InferenceRules.ATTENDANCE && g.edges.any { it.fromId == i.id && it.toId == lab } })
    }

    @Test
    fun wednesday_markingNotAttendedDropsTheEvent() {
        val key = build(wed).contradictions.single().key
        val g = build(wed, listOf(ContradictionResolutionEntity(Dataset.DEMO, key, "demo:wed:loc:hostel", 1)))
        assertEquals(EngineConfig.MIN_CONFIDENCE, g.events.single { it.id == lab }.confidence, 1e-9)
    }

    // ---- Pieces ----

    @Test
    fun scorer_matchesGuideFormula() {
        fun o(id: String, s: Source, r: Double) = ObservationEntity(id, Dataset.DEMO, s, 0, null, thu, 0, null, null, null, null, id, null, null, id, r)
        // Two app sessions at 0.70: 1 - 0.3 * 0.9 = 0.73. With a 0.50 calendar slot: 1 - 0.27 * 0.5 = 0.865.
        val items = listOf(o("a", Source.APP_USAGE, 0.7), o("b", Source.APP_USAGE, 0.7), o("c", Source.CALENDAR, 0.5))
        val s = Scorer.score(items)
        assertEquals(0.73, s.modalities.first { it.source == Source.APP_USAGE }.score, 1e-9)
        assertEquals(0.865, s.confidence, 1e-9)
        // One unresolved contradiction: minus 0.25.
        assertEquals(0.615, Scorer.score(items, 1).confidence, 1e-9)
    }

    @Test
    fun aligner_timestampPriority() {
        assertEquals(Aligner.Timestamp(1_000, 2), Aligner.pickTimestamp(1_000, false, 2_000, 3_000))
        assertEquals(Aligner.Timestamp(2_000, 30), Aligner.pickTimestamp(null, false, 2_000, 3_000))
        assertEquals(Aligner.Timestamp(3_000, 300), Aligner.pickTimestamp(null, false, null, 3_000))
        assertEquals(47, Aligner.clockSkewMin(0, 47 * 60_000L))
    }

    @Test
    fun clockMismatch_flagsOnlyPhotosWithSkew() {
        val base = obs.first { it.id == "demo:thu:photo:2041" }
        val skewed = base.copy(id = "x", text = "Photo with location · clock differs by 47 min")
        val g = Reconstructor.buildDay(Dataset.DEMO, thu, obs + skewed, places, emptyList(), zone)
        val clock = g.contradictions.filter { it.kind == ContradictionRules.CLOCK_MISMATCH }
        assertEquals(1, clock.size)
        assertNotNull(g.edges.firstOrNull { it.fromId == clock.single().id && it.toId == "x" })
    }

    @Test
    fun impossibleOverlap_twoPlacesAtOnce() {
        val far = obs.first { it.id == "demo:thu:photo:2041" }.copy(id = "far", startTime = obs.first { it.id == "demo:thu:loc:hostel-am" }.startTime + 600_000, lat = 28.70, lng = 77.30, placeId = null)
        val g = Reconstructor.buildDay(Dataset.DEMO, thu, obs + far, places, emptyList(), zone)
        assertTrue(g.contradictions.any { it.kind == ContradictionRules.IMPOSSIBLE_OVERLAP })
    }

    @Test
    fun canceledCalendarEntriesAreIgnored() {
        val cal = obs.first { it.id == "demo:thu:cal:presentation" }
        val canceled = cal.copy(id = "cx", title = "Canceled: Project Sync", placeId = null, text = null)
        val g = Reconstructor.buildDay(Dataset.DEMO, thu, obs + canceled, places, emptyList(), zone)
        assertFalse(g.events.any { it.title.startsWith("Canceled") })
        assertFalse(g.edges.any { it.fromId == "cx" })
    }

    @Test
    fun receivedImagesAloneAreTitledAsSuch() {
        val evening = obs.first { it.id == "demo:thu:loc:hostel-night" }.endTime!! + 1_800_000L
        val received = ObservationEntity(
            "rx", Dataset.DEMO, Source.PHOTO, evening, null, thu, 30, null, null, null, null,
            "IMG-20261203-WA0001.jpg", "Received image (chat)", null, "rx", 0.30,
        )
        val g = Reconstructor.buildDay(Dataset.DEMO, thu, obs + received, places, emptyList(), zone)
        assertEquals("Received images", g.events.last().title)
    }

    @Test
    fun phoneUseDoesNotRaiseACalendarSlot() {
        val cal = obs.first { it.id == "demo:wed:cal:lab" }
        val apps = (0 until 6).map { i ->
            obs.first { it.id == "demo:wed:app:youtube" }.copy(id = "app$i", title = "Amazon", appCategory = com.lifecache.app.data.db.AppCategory.OTHER)
        }
        assertEquals(0.5, Scorer.scoreEvent(Clusterer.Kind.CALENDAR, listOf(cal) + apps).confidence, 1e-9)
        assertTrue(Scorer.scoreEvent(Clusterer.Kind.ACTIVITY, apps).confidence > 0.5)
    }
}
