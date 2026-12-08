package com.lifecache.app.engine

import com.lifecache.app.data.db.AppCategory
import com.lifecache.app.data.db.Dataset
import com.lifecache.app.data.db.EdgeType
import com.lifecache.app.data.db.ObservationEntity
import com.lifecache.app.data.db.Source
import com.lifecache.app.ingest.seed.SeedParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/** GUIDE §22.3 D6.A–C: app purposes, everyday rules (positive and negative cases), purpose grouping. Synthetic data only. */
class EverydayRulesTest {
    private val zone = ZoneId.of("Asia/Kolkata")
    private val dayKey = "2026-12-03"
    private val date = LocalDate.parse(dayKey)

    private fun at(hhmm: String) = date.atTime(LocalTime.parse(hhmm)).atZone(zone).toInstant().toEpochMilli()

    /** An app session as the ingestor stores it (category left OTHER so the resolver has to work it out). */
    private fun app(pkg: String, title: String, from: String, to: String, stored: AppCategory? = AppCategory.OTHER) = ObservationEntity(
        "REAL:APP_USAGE:$pkg:${at(from)}", Dataset.REAL, Source.APP_USAGE, at(from), at(to), dayKey, 1,
        null, null, null, null, title, null, stored, "package:$pkg", 0.7,
    )

    private fun calendar(id: String, title: String, from: String, to: String) = ObservationEntity(
        id, Dataset.REAL, Source.CALENDAR, at(from), at(to), dayKey, 0, null, null, null, null, title, null, null, "cal:$id", 0.5,
    )

    private fun build(vararg obs: ObservationEntity) = Reconstructor.buildDay(Dataset.REAL, dayKey, obs.toList(), emptyList(), emptyList(), zone)

    private val laundry = "com.lge.laundrymanager"
    private val slice = "indwin.c3.shareapp"

    // ---- D6.A app purposes ----

    @Test fun resolver_usesPackageThenStoredThenKeywords() {
        assertEquals(AppCategory.PAYMENT, AppPurposes.categoryOf("package:$slice", "slice", AppCategory.OTHER))
        assertEquals(AppCategory.SERVICE, AppPurposes.categoryOf("package:$laundry", "Laundry Crew", null))
        // Unknown package: a stored category (e.g. Android's own) wins, and is never downgraded to OTHER.
        assertEquals(AppCategory.MUSIC, AppPurposes.categoryOf("package:com.example.tunes", "Tunes", AppCategory.MUSIC))
        // Unknown package, nothing stored: keywords in the package or title.
        assertEquals(AppCategory.SERVICE, AppPurposes.categoryOf("package:com.campus.washers", "Hostel Laundry", AppCategory.OTHER))
        assertEquals(AppCategory.OTHER, AppPurposes.categoryOf("package:com.example", "Example", null))
        // Demo seed rows have no package: their stored category stays.
        assertEquals(AppCategory.SLIDES, AppPurposes.categoryOf("seed:demo:thu:app:ppt", "PowerPoint", AppCategory.SLIDES))
    }

    @Test fun systemScreensAreDropped() {
        val g = build(app("com.google.android.captiveportallogin", "Captive portal login", "10:00", "10:01"))
        assertTrue(g.events.isEmpty())
    }

    // ---- R6 paid for ----

    @Test fun r6_laundryThenPayment_isOneEventWithAPayment() {
        val g = build(app(laundry, "Laundry Crew", "12:54", "12:56"), app(slice, "slice", "12:57", "12:58"))
        val e = g.events.single()
        assertEquals("Laundry · Laundry Crew, slice", e.title)
        val paid = g.inferences.single { it.kind == InferenceRules.PAID }
        assertTrue(paid.explanation.startsWith("Likely paid for laundry (Laundry Crew) via slice"))
        assertTrue(g.edges.any { it.fromId == paid.id && it.toId == e.id && it.type == EdgeType.DURING })
    }

    @Test fun r6_paymentAlone_isNotAPurchase() {
        val g = build(app(slice, "slice", "16:20", "16:21"))
        assertEquals("Payment · slice", g.events.single().title)
        assertTrue(g.inferences.isEmpty())
    }

    @Test fun r6_somethingElseInBetween_isAmbiguous() {
        val g = build(
            app("com.flipkart.android", "Flipkart", "11:05", "11:08"),
            app("com.healthifyme.basic", "HealthifyMe", "11:08", "11:11"),
            app("com.phonepe.app", "PhonePe", "11:12", "11:13"),
        )
        assertFalse(g.inferences.any { it.kind == InferenceRules.PAID })
    }

    // ---- R6 tickets ----

    private val redBus = "in.redbus.android"

    /** A session with seconds: checkout switches are far shorter than a minute. */
    private fun appS(pkg: String, title: String, from: String, to: String) = app(pkg, title, "00:00", "00:00").copy(
        id = "REAL:APP_USAGE:$pkg:$from", startTime = at(from), endTime = at(to),
    )

    @Test fun ticketApps_areKnown() {
        listOf(redBus, "com.application.zomato.district", "com.confirmtkt.lite", "com.bt.bms").forEach {
            assertEquals(it, AppCategory.TICKET, AppPurposes.categoryOf("package:$it", "", AppCategory.OTHER))
        }
        // District's package starts like Zomato's, which stays a food app.
        assertEquals(AppCategory.FOOD, AppPurposes.categoryOf("package:com.application.zomato", "Zomato", null))
    }

    @Test fun r6_checkoutThereAndBack_isALikelierTicketPayment() {
        val g = build(
            appS(slice, "slice", "10:00:00", "10:00:36"),
            appS("com.whatsapp", "WhatsApp", "10:00:36", "10:03:20"),
            appS(redBus, "redBus", "10:03:30", "10:07:30"),
            appS(slice, "slice", "10:07:35", "10:07:55"),
            appS(redBus, "redBus", "10:07:55", "10:08:50"),
        )
        // Opening the payment app first doesn't make it the headline.
        val e = g.events.single { it.title.startsWith("Tickets") }
        assertEquals("Tickets · redBus, slice", e.title)
        val paid = g.inferences.single { it.kind == InferenceRules.PAID }
        assertEquals(EngineConfig.PAID_HANDOFF_CONFIDENCE, paid.confidence, 1e-9)
        assertTrue(paid.explanation, paid.explanation.startsWith("Likely paid for a ticket on redBus via slice: you went from redBus to slice at 10:07 and straight back"))
        assertEquals(3, g.edges.count { it.fromId == paid.id && it.type == EdgeType.DERIVED_FROM })
    }

    @Test fun r6_paymentWithoutGoingBack_keepsTheLowerConfidence() {
        val g = build(app(redBus, "redBus", "10:00", "10:05"), app(slice, "slice", "10:08", "10:09"))
        assertEquals(EngineConfig.PAID_CONFIDENCE, g.inferences.single { it.kind == InferenceRules.PAID }.confidence, 1e-9)
    }

    @Test fun r6_browsingTicketsAlone_isNotAPurchase() {
        val g = build(app(redBus, "redBus", "10:00", "10:05"))
        assertEquals("Tickets · redBus", g.events.single().title)
        assertTrue(g.inferences.isEmpty())
    }

    // ---- R7 ride ----

    @Test fun r7_rideAppAndPayment_isARide() {
        val g = build(app("com.rapido.passenger", "Rapido", "17:10", "17:14"), app(slice, "slice", "17:15", "17:16"))
        val ride = g.inferences.single { it.kind == InferenceRules.RIDE }
        assertEquals(EngineConfig.RIDE_PAID_CONFIDENCE, ride.confidence, 1e-9)
        assertTrue(ride.explanation.startsWith("Likely took a Rapido ride"))
        assertTrue(g.inferences.none { it.kind == InferenceRules.PAID })
    }

    @Test fun r7_openingTheRideAppAlone_isNotARide() {
        val g = build(app("com.rapido.passenger", "Rapido", "17:10", "17:12"))
        assertEquals("Ride · Rapido", g.events.single().title)
        assertTrue(g.inferences.none { it.kind == InferenceRules.RIDE })
    }

    // ---- R8 alarms ----

    @Test fun r8_morningClockOpens_areAlarms() {
        val clock = "com.google.android.deskclock"
        val g = build(app(clock, "Clock", "06:45", "06:46"), app(clock, "Clock", "07:05", "07:06"), app(clock, "Clock", "07:25", "07:26"))
        val e = g.events.single()
        assertTrue(e.title.startsWith("Morning alarms"))
        val alarms = g.inferences.single { it.kind == InferenceRules.ALARMS }
        assertTrue(alarms.explanation.contains("likely up around 07:26"))
    }

    @Test fun r8_clockInTheAfternoon_isJustPhoneUse() {
        val clock = "com.google.android.deskclock"
        val g = build(app(clock, "Clock", "15:00", "15:01"), app(clock, "Clock", "15:10", "15:11"))
        assertTrue(g.events.single().title.startsWith("Phone use"))
        assertTrue(g.inferences.isEmpty())
    }

    // ---- R9 call ----

    @Test fun r9_dialerForMinutes_isACall() {
        val g = build(app("com.google.android.dialer", "Phone", "19:10", "19:17"))
        assertEquals("Phone call · Phone", g.events.single().title)
        assertTrue(g.inferences.single().explanation.startsWith("Likely on a call for about 7 min"))
    }

    @Test fun r9_dialerForSeconds_isNotACall() {
        val dialer = app("com.google.android.dialer", "Phone", "19:10", "19:10")
        val g = build(dialer.copy(endTime = dialer.startTime + 20_000))
        assertTrue(g.inferences.isEmpty())
    }

    // ---- R10 joined online ----

    @Test fun r10_meetDuringASlot_joinedOnlineAndCounts() {
        val cal = calendar("c1", "Project sync", "16:00", "16:30")
        val meet = app("com.google.android.apps.tachyon", "Meet", "16:01", "16:28")
        val g = build(cal, meet)
        val joined = g.inferences.single { it.kind == InferenceRules.JOINED_ONLINE }
        assertTrue(joined.explanation.startsWith("Likely joined Project sync online"))
        val slot = g.events.single { it.title == "Project sync" }
        assertTrue(slot.confidence > 0.5) // the meeting app counts toward the slot
    }

    @Test fun r10_meetWithoutASlot_isAVideoCallOnly() {
        val g = build(app("com.google.android.apps.tachyon", "Meet", "21:00", "21:20"))
        assertEquals("Video call · Meet", g.events.single().title)
        assertTrue(g.inferences.none { it.kind == InferenceRules.JOINED_ONLINE })
    }

    // ---- R11 up late ----

    @Test fun r11_lateNightUse_isUpLate() {
        val g = build(app("com.instagram.android", "Instagram", "01:00", "01:25"))
        val late = g.inferences.single { it.kind == InferenceRules.UP_LATE }
        assertTrue(late.explanation.startsWith("Up late on the phone until 01:25"))
    }

    @Test fun r11_aFewMinutes_isNotUpLate() {
        val g = build(app("com.instagram.android", "Instagram", "01:00", "01:10"))
        assertTrue(g.inferences.none { it.kind == InferenceRules.UP_LATE })
    }

    // ---- R4 tightened ----

    @Test fun r4_aGlanceAtDrive_isNotSharing() {
        val cal = calendar("c2", "Team review", "09:30", "10:45")
        val drive = app("com.google.android.apps.docs", "Drive", "09:50", "09:50")
        val g = build(cal, drive.copy(endTime = drive.startTime + 30_000), app("com.whatsapp", "WhatsApp", "09:51", "09:53"))
        assertTrue(g.inferences.none { it.kind == InferenceRules.SHARED_DOCUMENT })
    }

    @Test fun r4_appHopping_isNotSharing() {
        val cal = calendar("c3", "Study group", "10:00", "11:00")
        val g = build(
            cal,
            app("com.whatsapp", "WhatsApp", "10:10", "10:12"),
            app("com.google.android.apps.docs.editors.docs", "Docs", "10:12", "10:20"),
            app("com.whatsapp", "WhatsApp", "10:21", "10:23"),
        )
        assertTrue(g.inferences.none { it.kind == InferenceRules.SHARED_DOCUMENT })
    }

    // ---- R12 navigation on the way ----

    @Test fun r12_mapsDuringTravel_supportsIt() {
        val anchor = LocalDate.of(2026, 12, 3)
        val res = { p: String -> javaClass.classLoader!!.getResource(p)!!.readText() }
        val places = SeedParser.parsePlaces(res("seed/places.json"))
        val obs = SeedParser.parseDay(res("seed/demo_thursday.json"), anchor.plusDays(1), zone).filter { it.dayKey == dayKey }
        val stays = obs.filter { it.source == Source.LOCATION }.sortedBy { it.startTime }
        val gapStart = stays.first().endTime!!
        val maps = ObservationEntity(
            "maps", Dataset.DEMO, Source.APP_USAGE, gapStart + 60_000, gapStart + 300_000, dayKey, 1,
            null, null, null, null, "Maps", null, null, "package:com.google.android.apps.maps", 0.7,
        )
        val g = Reconstructor.buildDay(Dataset.DEMO, dayKey, obs + maps, places, emptyList(), zone)
        val travel = g.inferences.first { it.kind == InferenceRules.TRAVEL }
        assertTrue(travel.explanation.contains("Maps was open on the way"))
        assertTrue(g.edges.any { it.fromId == travel.id && it.toId == "maps" && it.type == EdgeType.DERIVED_FROM })
    }

    // ---- Calendar names ----

    private val hostel = com.lifecache.app.data.db.KnownPlaceEntity("p:hostel", Dataset.REAL, "Maple Hostel", 28.61, 77.20, 150.0)

    private fun stay(from: String, to: String) = ObservationEntity(
        "stay:$from", Dataset.REAL, Source.LOCATION, at(from), at(to), dayKey, 0, 28.61, 77.20, 20f, hostel.id,
        "Stay", null, null, "loc:$from", 0.8,
    )

    private fun calendarIn(name: String, title: String, from: String, to: String) =
        calendar("cal:$title", title, from, to).copy(text = Calendars.text(null, name))

    private fun buildAt(vararg obs: ObservationEntity) =
        Reconstructor.buildDay(Dataset.REAL, dayKey, obs.toList(), listOf(hostel), emptyList(), zone)

    @Test fun classAtTheHostel_isAGhostEvent_andTheStayDoesNotSupportIt() {
        val g = buildAt(calendarIn("Classes", "PHYSICS LAB", "14:00", "15:30"), stay("13:00", "17:00"))
        val lab = g.events.single { it.title == "Class · PHYSICS LAB" }
        val ghost = g.contradictions.single()
        assertEquals(ContradictionRules.GHOST_EVENT, ghost.kind)
        assertTrue(ghost.explanation.startsWith("Classes calendar says PHYSICS LAB, 14:00–15:30, but you were at Maple Hostel"))
        assertEquals(0.25, lab.confidence, 1e-9) // calendar alone (0.50) minus the unresolved conflict
        assertTrue(g.edges.none { it.toId == lab.id && it.type == EdgeType.SUPPORTS && it.fromId.startsWith("stay:") })
        assertTrue(g.events.any { it.title == "At Maple Hostel" && it.start == at("13:00") && it.end == at("17:00") })
    }

    @Test fun nonClassCalendarWithoutAPlace_isNotRaisedByWhereYouWere() {
        val g = buildAt(calendarIn("Personal", "Call mom", "14:15", "15:00"), stay("13:00", "17:00"))
        assertEquals(0.5, g.events.single { it.title == "Call mom" }.confidence, 1e-9)
        assertTrue(g.contradictions.isEmpty())
    }

    @Test fun birthdaysAndHolidays_areNotEvents() {
        val g = buildAt(calendarIn("Birthdays", "Riya's birthday", "10:00", "11:00"), calendarIn("Holidays in India", "Guru Nanak Jayanti", "09:00", "10:00"))
        assertTrue(g.events.isEmpty())
    }

    @Test fun calendarText_keepsLocationAndCalendarApart() {
        val o = calendar("x", "Maths", "09:00", "09:50").copy(text = Calendars.text("Room 204", "Classes"))
        assertEquals("Room 204", Calendars.location(o))
        assertEquals("Classes", Calendars.calendar(o))
        assertEquals(Calendars.Kind.CLASS, Calendars.kindOf(o))
    }

    // ---- D6.C grouping ----

    @Test fun backgroundApps_foldIntoPhoneUse_notActivityEvents() {
        val g = build(
            app("com.instagram.android", "Instagram", "14:00", "14:40"),
            app("com.whatsapp", "WhatsApp", "14:41", "14:50"),
            app("com.twitter.android", "X", "16:00", "16:05"),
        )
        assertEquals(listOf("Phone use · Instagram, WhatsApp", "Phone use · X"), g.events.map { it.title })
        assertTrue(g.events.all { it.id.startsWith("EV:phone:") })
        assertNull(g.events.firstOrNull { Scorer.kindOf(it.id, it.title, it.start, emptyList()) == Clusterer.Kind.ACTIVITY })
    }

    @Test fun errandsInsideAVisit_areTheirOwnEvent_backgroundStaysAsEvidence() {
        val cal = calendar("c4", "Lecture", "12:30", "13:20")
        val insta = app("com.instagram.android", "Instagram", "12:40", "12:45")
        val g = build(cal, insta, app(laundry, "Laundry Crew", "12:54", "12:56"), app(slice, "slice", "12:57", "12:58"))
        val lecture = g.events.single { it.title == "Lecture" }
        assertTrue(g.edges.any { it.fromId == insta.id && it.toId == lecture.id && it.type == EdgeType.SUPPORTS })
        assertTrue(g.events.any { it.title.startsWith("Laundry") })
        assertEquals(0.5, lecture.confidence, 1e-9) // phone use doesn't raise a slot
    }
}
