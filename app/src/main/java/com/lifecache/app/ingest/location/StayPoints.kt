package com.lifecache.app.ingest.location

import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

// PURE KOTLIN (no android.*), unit-tested on the JVM.
// Compresses raw location fixes into a few "I was here from A to B" intervals (GUIDE §9.1, §15).

/** A raw fix, decoupled from Room so this file stays testable. */
data class Fix(val time: Long, val lat: Double, val lng: Double, val accuracyM: Float?)

data class StayPoint(
    val start: Long,
    val end: Long,
    val lat: Double,
    val lng: Double,
    /** Median accuracy of the fixes in the stay, metres. */
    val accuracyM: Float?,
    val fixCount: Int,
)

object StayPoints {
    /** Fixes worse than this are noise (cell-tower guesses can be km off). */
    const val MAX_ACCURACY_M = 250f
    /** Fixes within this distance of the stay's centre belong to it. */
    const val RADIUS_M = 150.0
    /** Shortest interval that counts as a stay. */
    const val MIN_DURATION_MS = 8 * 60_000L
    /** A silence longer than this splits a stay (we can't claim presence across it). */
    const val MAX_GAP_MS = 45 * 60_000L

    fun detect(fixes: List<Fix>): List<StayPoint> {
        val pts = fixes
            .filter { it.accuracyM == null || it.accuracyM <= MAX_ACCURACY_M }
            .sortedBy { it.time }
        val out = mutableListOf<StayPoint>()
        var i = 0
        while (i < pts.size) {
            var sumLat = pts[i].lat
            var sumLng = pts[i].lng
            var j = i + 1
            while (j < pts.size) {
                val n = j - i
                val cLat = sumLat / n
                val cLng = sumLng / n
                if (pts[j].time - pts[j - 1].time > MAX_GAP_MS) break
                if (distanceM(cLat, cLng, pts[j].lat, pts[j].lng) > RADIUS_M) break
                sumLat += pts[j].lat
                sumLng += pts[j].lng
                j++
            }
            val group = pts.subList(i, j)
            if (group.last().time - group.first().time >= MIN_DURATION_MS) {
                val acc = group.mapNotNull { it.accuracyM }.sorted()
                out += StayPoint(
                    start = group.first().time,
                    end = group.last().time,
                    lat = sumLat / group.size,
                    lng = sumLng / group.size,
                    accuracyM = if (acc.isEmpty()) null else acc[acc.size / 2],
                    fixCount = group.size,
                )
                i = j
            } else {
                i++
            }
        }
        return out
    }

    /** Great-circle distance in metres (haversine). */
    fun distanceM(lat1: Double, lng1: Double, lat2: Double, lng2: Double): Double {
        val r = 6_371_000.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLng = Math.toRadians(lng2 - lng1)
        val a = sin(dLat / 2).pow(2) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLng / 2).pow(2)
        return 2 * r * asin(sqrt(a))
    }
}
