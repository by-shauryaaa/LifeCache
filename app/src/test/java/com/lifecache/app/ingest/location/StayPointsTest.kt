package com.lifecache.app.ingest.location

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StayPointsTest {
    private val min = 60_000L
    // ~0.001° latitude ≈ 111 m.
    private fun fix(t: Long, lat: Double, lng: Double = 77.0, acc: Float? = 20f) = Fix(t * min, lat, lng, acc)

    @Test
    fun homeThenWalkThenCampus_givesTwoStays() {
        val fixes = (0L..20L).map { fix(it, 28.0000 + (it % 2) * 0.0002) } +        // home, jitter ~20 m
            (21L..30L).map { fix(it, 28.0000 + (it - 20) * 0.002) } +                // walking away
            (31L..60L).map { fix(it, 28.0300) }                                       // campus
        val stays = StayPoints.detect(fixes)
        assertEquals(2, stays.size)
        assertEquals(0L, stays[0].start)
        assertEquals(31 * min, stays[1].start)
        assertEquals(60 * min, stays[1].end)
    }

    @Test
    fun shortStopsAndBadFixes_areIgnored() {
        val fixes = (0L..4L).map { fix(it, 28.0) } +                           // 4 min: too short
            (5L..30L).map { fix(it, 28.0 + it * 0.003, acc = 900f) }            // all inaccurate
        assertTrue(StayPoints.detect(fixes).isEmpty())
    }

    @Test
    fun longSilence_splitsTheStay() {
        val fixes = (0L..10L).map { fix(it, 28.0) } + (70L..80L).map { fix(it, 28.0) }
        val stays = StayPoints.detect(fixes)
        assertEquals(2, stays.size)
        assertEquals(10 * min, stays[0].end)
    }

    @Test
    fun distance_isAbout111mPerMilliDegreeLatitude() {
        assertTrue(StayPoints.distanceM(28.0, 77.0, 28.001, 77.0) in 105.0..117.0)
    }
}
