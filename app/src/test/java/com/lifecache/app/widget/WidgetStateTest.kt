package com.lifecache.app.widget

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

class WidgetStateTest {
    private val zone = ZoneId.of("Asia/Kolkata")
    private val today = LocalDate.of(2026, 12, 8)
    private val yesterday = today.minusDays(1)
    private val nowMs = ms(today, 15, 0)

    private fun ms(date: LocalDate, hour: Int, minute: Int): Long =
        date.atTime(LocalTime.of(hour, minute)).atZone(zone).toInstant().toEpochMilli()

    private fun sampleMoments(date: LocalDate = today) = listOf(
        WidgetMomentInput("Lunch at the canteen", ms(date, 12, 40), ms(date, 13, 20), MomentKind.RECORDED),
        WidgetMomentInput("College presentation", ms(date, 10, 0), ms(date, 11, 15), MomentKind.RECORDED),
        WidgetMomentInput("Coffee on campus", ms(date, 9, 15), ms(date, 9, 40), MomentKind.RECORDED),
        WidgetMomentInput("Arrived on campus", ms(date, 8, 50), ms(date, 9, 5), MomentKind.RECORDED),
    )

    @Test
    fun state1_hiddenOverridesEverythingAndContainsNoRealData() {
        val state = resolveWidgetState(
            WidgetInput(
                hideWidget = true,
                demoMode = false,
                currentPlace = WidgetCurrentPlace("Secret Library", ms(today, 14, 5)),
                newestDay = today,
                moments = sampleMoments(),
                today = today,
                nowMillis = nowMs,
                zone = zone,
            ),
        )
        assertEquals(WidgetKind.HIDDEN, state.kind)
        assertEquals("Private", state.pill)
        assertEquals(PillIcon.LOCK, state.pillIcon)
        assertEquals("Your day is hidden", state.title)
        assertEquals("Tap to open", state.subtitle)
        assertTrue(state.rows.isEmpty())
        assertTrue(state.showSkeletonRows)
        assertTrue(state.showAsk)
        assertFalse(state.showAllowAccess)
        assertEquals(WidgetDestination.Home, state.tapDestination)
        assertNull(state.dateForStamp)

        val serialized = listOf(state.pill, state.title, state.subtitle).joinToString(" ")
        assertFalse(serialized.contains("Library"))
        assertFalse(serialized.contains("Lunch"))
        assertFalse(serialized.contains("presentation"))
    }

    @Test
    fun state2_nowTakesPrecedenceOverDaysAndFormatsUnnamedOrNamed() {
        val named = resolveWidgetState(
            WidgetInput(
                hideWidget = false,
                demoMode = false,
                currentPlace = WidgetCurrentPlace("the library", ms(today, 14, 5)),
                newestDay = today,
                moments = sampleMoments(),
                today = today,
                nowMillis = nowMs,
                zone = zone,
            ),
        )
        assertEquals(WidgetKind.NOW, named.kind)
        assertEquals("Now", named.pill)
        assertEquals(PillIcon.DOT, named.pillIcon)
        assertTrue(named.livePill)
        assertEquals("At the library", named.title)
        assertEquals("Since 14:05", named.subtitle)
        assertEquals(WidgetDestination.Day(today.toString()), named.tapDestination)
        // None of the moments were used as title, so all top 3 appear in the 4x4 list.
        assertEquals(listOf("12:40" to "Lunch at the canteen", "10:00" to "College presentation", "09:15" to "Coffee on campus"), named.rows.map { it.time to it.title })

        val unnamed = resolveWidgetState(
            WidgetInput(
                hideWidget = false,
                demoMode = true,
                currentPlace = WidgetCurrentPlace(null, ms(today, 14, 5)),
                newestDay = null, // Now wins even if newestDay is null
                moments = emptyList(),
                today = today,
                nowMillis = nowMs,
                zone = zone,
            ),
        )
        assertEquals(WidgetKind.NOW, unnamed.kind)
        assertEquals("Now, demo", unnamed.pill)
        assertEquals("At an unnamed place", unnamed.title)
    }

    @Test
    fun state3_nothingYetVsDemoLoading() {
        val realEmpty = resolveWidgetState(
            WidgetInput(
                hideWidget = false,
                demoMode = false,
                currentPlace = null,
                newestDay = null,
                moments = emptyList(),
                today = today,
                nowMillis = nowMs,
                zone = zone,
            ),
        )
        assertEquals(WidgetKind.EMPTY, realEmpty.kind)
        assertEquals("Welcome", realEmpty.pill)
        assertEquals("Start your first day", realEmpty.title)
        assertEquals("Tap to allow access", realEmpty.subtitle)
        assertEquals(WidgetDestination.Sources, realEmpty.tapDestination)
        assertTrue(realEmpty.showAllowAccess)
        assertFalse(realEmpty.showAsk)

        val demoLoading = resolveWidgetState(
            WidgetInput(
                hideWidget = false,
                demoMode = true,
                currentPlace = null,
                newestDay = null,
                moments = emptyList(),
                today = today,
                nowMillis = nowMs,
                zone = zone,
            ),
        )
        assertEquals(WidgetKind.LOADING, demoLoading.kind)
        assertEquals("Loading", demoLoading.title)
        assertEquals(WidgetDestination.Home, demoLoading.tapDestination)
        assertFalse(demoLoading.showAllowAccess)
    }

    @Test
    fun state4_notUpdatedTodaySkipsTitleMomentAndFallsBackToRelativeDay() {
        val stale = resolveWidgetState(
            WidgetInput(
                hideWidget = false,
                demoMode = false,
                currentPlace = null,
                newestDay = yesterday,
                moments = sampleMoments(yesterday),
                today = today,
                nowMillis = nowMs,
                zone = zone,
            ),
        )
        assertEquals(WidgetKind.STALE, stale.kind)
        assertEquals("Yesterday", stale.pill)
        assertEquals(PillIcon.SYNC, stale.pillIcon)
        assertEquals("Lunch at the canteen", stale.title)
        assertEquals("Tap to catch up", stale.subtitle)
        assertEquals(WidgetDestination.Home, stale.tapDestination)
        assertEquals(listOf("College presentation", "Coffee on campus", "Arrived on campus"), stale.rows.map { it.title })

        val staleNoMoment = resolveWidgetState(
            WidgetInput(
                hideWidget = false,
                demoMode = true,
                currentPlace = null,
                newestDay = today.minusDays(3),
                moments = emptyList(),
                today = today,
                nowMillis = nowMs,
                zone = zone,
            ),
        )
        assertEquals("Saturday, demo", staleNoMoment.pill)
        assertEquals("Saturday", staleNoMoment.title)
        assertEquals("Tap to catch up", staleNoMoment.subtitle)
    }

    @Test
    fun state5_latestShowsNewestMomentAndSkipsItInRows() {
        val latest = resolveWidgetState(
            WidgetInput(
                hideWidget = false,
                demoMode = false,
                currentPlace = null,
                newestDay = today,
                moments = sampleMoments(today),
                today = today,
                nowMillis = nowMs,
                zone = zone,
            ),
        )
        assertEquals(WidgetKind.LATEST, latest.kind)
        assertEquals("Latest", latest.pill)
        assertEquals("Lunch at the canteen", latest.title)
        assertEquals("12:40 to 13:20", latest.subtitle)
        assertEquals(WidgetDestination.Day(today.toString()), latest.tapDestination)
        assertEquals(listOf("College presentation", "Coffee on campus", "Arrived on campus"), latest.rows.map { it.title })

        val latestNoMoment = resolveWidgetState(
            WidgetInput(
                hideWidget = false,
                demoMode = true,
                currentPlace = null,
                newestDay = today,
                moments = emptyList(),
                today = today,
                nowMillis = nowMs,
                zone = zone,
            ),
        )
        assertEquals("Latest, demo", latestNoMoment.pill)
        assertEquals("Today", latestNoMoment.title)
        assertEquals("Tuesday, 8 December", latestNoMoment.subtitle)
        assertTrue(latestNoMoment.rows.isEmpty())
    }

    @Test
    fun guessesConflictsAndFutureEventsAreLeftOut() {
        val mixed = listOf(
            WidgetMomentInput("Future meeting", ms(today, 16, 0), ms(today, 17, 0), MomentKind.RECORDED),
            WidgetMomentInput("Venue conflict", ms(today, 14, 0), ms(today, 14, 45), MomentKind.CONFLICT),
            WidgetMomentInput("Likely shared a document", ms(today, 13, 30), ms(today, 13, 45), MomentKind.INFERRED),
            WidgetMomentInput("Coffee on campus", ms(today, 9, 15), ms(today, 9, 40), MomentKind.RECORDED),
        )
        val state = resolveWidgetState(
            WidgetInput(
                hideWidget = false,
                demoMode = false,
                currentPlace = null,
                newestDay = today,
                moments = mixed,
                today = today,
                nowMillis = nowMs,
                zone = zone,
            ),
        )
        assertEquals("Coffee on campus", state.title)
        assertEquals("09:15 to 09:40", state.subtitle)
        assertTrue(state.rows.isEmpty())
    }

    @Test
    fun sizeChoiceMatchesThresholds() {
        assertEquals(WidgetSize.SMALL, chooseWidgetSize(168f, 168f))
        assertEquals(WidgetSize.SMALL, chooseWidgetSize(279.9f, 352f))
        assertEquals(WidgetSize.WIDE, chooseWidgetSize(280f, 168f))
        assertEquals(WidgetSize.WIDE, chooseWidgetSize(352f, 279.9f))
        assertEquals(WidgetSize.LARGE, chooseWidgetSize(280f, 280f))
        assertEquals(WidgetSize.LARGE, chooseWidgetSize(352f, 352f))
    }

    @Test
    fun destinationAllowlistRejectsArbitraryRoutes() {
        assertEquals(WidgetDestination.Home, parseWidgetDestination(TARGET_HOME, null))
        assertEquals(WidgetDestination.Ask, parseWidgetDestination(TARGET_ASK, null))
        assertEquals(WidgetDestination.Sources, parseWidgetDestination(TARGET_SOURCES, null))
        assertEquals(WidgetDestination.Day("2026-12-08"), parseWidgetDestination(TARGET_DAY, "2026-12-08"))
        assertNull(parseWidgetDestination(TARGET_DAY, "not-a-date"))
        assertNull(parseWidgetDestination(TARGET_DAY, null))
        assertNull(parseWidgetDestination("why/secret", null))
        assertNull(parseWidgetDestination(null, null))
    }

    private fun at(place: WidgetCurrentPlace?, newestDay: LocalDate, moments: List<WidgetMomentInput>) = resolveWidgetState(
        WidgetInput(false, false, place, newestDay, moments, today, nowMs, zone),
    )

    @Test
    fun nowNeverShowsAnEarlierDaysMomentsAsTodays() {
        val state = at(WidgetCurrentPlace("home", ms(today, 7, 0)), yesterday, sampleMoments(yesterday))
        assertEquals(WidgetKind.NOW, state.kind)
        assertTrue(state.rows.isEmpty())
        assertEquals(today, state.dateForStamp)
    }

    @Test
    fun aMomentWithNoLengthShowsOneTime() {
        val photo = WidgetMomentInput("Photo", ms(today, 12, 40), ms(today, 12, 40), MomentKind.RECORDED)
        assertEquals("12:40", at(null, today, listOf(photo)).subtitle)
    }

    @Test
    fun largeShowsOnlyTheRowsThatFit() {
        assertEquals(1, largeRowsThatFit(280f))
        assertEquals(2, largeRowsThatFit(300f))
        assertEquals(3, largeRowsThatFit(352f))
        assertEquals(3, largeRowsThatFit(600f))
    }
}
