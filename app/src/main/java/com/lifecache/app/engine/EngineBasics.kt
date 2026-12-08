package com.lifecache.app.engine

import com.lifecache.app.data.db.KnownPlaceEntity
import com.lifecache.app.data.db.ObservationEntity
import com.lifecache.app.data.db.Source
import java.security.MessageDigest
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

// PURE KOTLIN (GUIDE §7.1): nothing in engine/ may import android.*. Unit-tested on the JVM.

/** Every tunable number of the engine in one place (GUIDE §10.3: "kept in one config object"). */
object EngineConfig {
    // Scoring (§10.3)
    const val MODALITY_CAP = 0.95
    const val REPEAT_FACTOR = 0.9
    const val REPEAT_MAX = 5
    const val CONTRADICTION_PENALTY = 0.25
    const val MIN_CONFIDENCE = 0.05
    const val MAX_CONFIDENCE = 0.99

    // Clustering (§10.2)
    const val MIN = 60_000L
    const val HOUR = 60 * MIN
    /** Two stays at the same place this close together are one visit. */
    const val STAY_MERGE_GAP_MS = 60 * MIN
    const val SAME_PLACE_M = 150.0
    /** A piece of a stay left over after cutting out a calendar slot is kept if at least this long. */
    const val MIN_SEGMENT_MS = 10 * MIN
    /** Calendar entries this long are all-day/multi-day markers, not anchors. */
    const val ALL_DAY_MS = 12 * HOUR
    const val DEFAULT_CALENDAR_MS = 30 * MIN
    /** Leftover observations further apart than this start a new group. */
    const val LEFTOVER_GAP_MS = 30 * MIN

    // Purpose grouping (GUIDE §22.3 D6.C)
    /** Background app use with a longer pause than this starts a new "Phone use" row. */
    const val PHONE_GAP_MS = 10 * MIN
    /** Purposeful app sessions this close together are one episode (an errand and its payment). */
    const val EPISODE_GAP_MS = 15 * MIN
    /** Morning Clock opens this close together are one "Morning alarms" (snoozes spread out). */
    const val ALARM_GAP_MS = 60 * MIN
    /** Leftover docs/slides use at least this long is "Working on documents". */
    const val DOCS_MIN_MS = 10 * MIN
    /** The dialer open at least this long is likely a call; shorter is dialling or a missed call. */
    const val CALL_MIN_MS = 1 * MIN
    /** Clock opens in this window are alarms (local hours, end exclusive). */
    const val MORNING_FROM_H = 4
    const val MORNING_TO_H = 11

    // Rules (§10.4, §10.5)
    /** Slack on top of both radii/accuracies before two places count as different. */
    const val VENUE_SLACK_M = 100.0
    const val DEFAULT_ACCURACY_M = 30.0
    const val ATTEND_TOLERANCE_MS = 15 * MIN
    const val PRESENCE_MIN_GAP_MS = 10 * MIN
    const val PRESENCE_MAX_GAP_MS = 12 * HOUR
    // R4, tightened (GUIDE §22.3): the document was really worked on, the chat came right after,
    // and the chat app wasn't already in use just before (that's app-hopping, not sharing).
    const val SHARE_WINDOW_MS = 3 * MIN
    const val SHARE_DOC_MIN_MS = 2 * MIN
    const val SHARE_HOPPING_MS = 2 * MIN
    const val SHARE_CONFIDENCE = 0.50
    const val PRESENTING_SLIDES_MIN_MS = 2 * MIN
    const val PRESENTING_SLIDES_CONFIDENCE = 0.70
    const val PRESENTING_AUDIO_CONFIDENCE = 0.55
    const val PRESENTING_MIN_AUDIO_MS = 5 * MIN
    const val TRAVEL_MIN_M = 200.0
    const val TRAVEL_MAX_GAP_MS = 3 * HOUR
    const val TRAVEL_CONFIDENCE = 0.70
    const val IMPOSSIBLE_M = 1_000.0

    // Everyday rules (GUIDE §22.3 D6.B)
    /** R6/R7: a payment app this soon after an errand app paid for it. */
    const val PAID_WINDOW_MS = 15 * MIN
    /** R6/R7: another errand app this soon after the payment makes it ambiguous: no inference. */
    const val PAID_AMBIGUOUS_MS = 10 * MIN
    const val PAID_CONFIDENCE = 0.65
    /** R6: errand app → payment app → back to the errand app, each within this: how a UPI checkout looks. */
    const val HANDOFF_MS = 30_000L
    const val PAID_HANDOFF_CONFIDENCE = 0.80
    const val RIDE_PAID_CONFIDENCE = 0.65
    const val RIDE_MOVED_CONFIDENCE = 0.70
    const val RIDE_BOTH_CONFIDENCE = 0.80
    /** R7: a change of place this soon after the ride app counts as the ride. */
    const val RIDE_MOVE_WINDOW_MS = 60 * MIN
    const val ALARM_CONFIDENCE = 0.60
    const val CALL_CONFIDENCE = 0.60
    const val MEETING_CONFIDENCE = 0.70
    /** R11: phone use after 00:30 (and before 05:00) adding up to this much. */
    const val LATE_FROM_MIN = 30
    const val LATE_TO_H = 5
    const val LATE_MIN_MS = 20 * MIN
    const val LATE_CONFIDENCE = 0.80
    const val CLOCK_MISMATCH_MIN = 5
}

/** Great-circle distance. No Geocoder anywhere (GUIDE §6 #7): places are only our own table. */
object Geo {
    private const val EARTH_M = 6_371_000.0

    fun distanceM(lat1: Double, lng1: Double, lat2: Double, lng2: Double): Double {
        val dLat = Math.toRadians(lat2 - lat1)
        val dLng = Math.toRadians(lng2 - lng1)
        val a = sin(dLat / 2).pow(2) + cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLng / 2).pow(2)
        return 2 * EARTH_M * asin(sqrt(a))
    }

    fun distanceM(a: KnownPlaceEntity, b: KnownPlaceEntity): Double = distanceM(a.lat, a.lng, b.lat, b.lng)
}

/**
 * D3.2 Align (GUIDE §10.1). Ingestors call [pickTimestamp] so every source follows one priority
 * order; the engine calls [normalize] and [window] so times are compared the same way everywhere.
 * All times are epoch millis UTC; `dayKey` is the local date (set by the ingestor with [com.lifecache.app.data.db.DayKey]).
 */
object Aligner {
    data class Timestamp(val millis: Long, val uncertaintySec: Int)

    /**
     * Photo/screenshot capture time: EXIF DateTimeOriginal, then MediaStore DATE_TAKEN (ms),
     * then DATE_MODIFIED (already converted from seconds). EXIF without an offset was read in the
     * device zone, so it gets a little more uncertainty than EXIF with one.
     */
    fun pickTimestamp(exifMillis: Long?, exifHasOffset: Boolean, takenMillis: Long?, modifiedMillis: Long): Timestamp = when {
        exifMillis != null -> Timestamp(exifMillis, if (exifHasOffset) 0 else 2)
        takenMillis != null -> Timestamp(takenMillis, 30)
        else -> Timestamp(modifiedMillis, 300)
    }

    /** Minutes between the EXIF time and DATE_TAKEN, when both exist (for the clock-mismatch rule). */
    fun clockSkewMin(exifMillis: Long?, takenMillis: Long?): Int? =
        if (exifMillis == null || takenMillis == null) null else (kotlin.math.abs(exifMillis - takenMillis) / 60_000L).toInt()

    /** End never before start; sorted by time then id, so every run sees the same order. */
    fun normalize(obs: List<ObservationEntity>): List<ObservationEntity> =
        obs.map { o -> if (o.endTime != null && o.endTime < o.startTime) o.copy(endTime = null) else o }
            .sortedWith(compareBy({ it.startTime }, { it.id }))

    fun end(o: ObservationEntity): Long = o.endTime ?: o.startTime

    /** The time an item could have happened in, widened by its uncertainty. */
    fun window(o: ObservationEntity): Span {
        val pad = o.timeUncertaintySec * 1000L
        return Span(o.startTime - pad, end(o) + pad)
    }
}

/** A closed time interval in epoch millis. */
data class Span(val start: Long, val end: Long) {
    val length: Long get() = end - start

    /** Overlap in ms. An instant inside the span counts as 1 ms so it still "overlaps". */
    fun overlap(other: Span): Long {
        val s = maxOf(start, other.start)
        val e = minOf(end, other.end)
        return when {
            e > s -> e - s
            e == s && (other.length == 0L || length == 0L) -> 1
            else -> 0
        }
    }

    fun overlaps(other: Span): Boolean = overlap(other) > 0
}

/** Helpers shared by the rules. */
internal object Facts {
    private val received = Regex("received image", RegexOption.IGNORE_CASE)

    private val canceled = Regex("""^\s*(cancel+ed|declined)\b""", RegexOption.IGNORE_CASE)

    /** A calendar entry the organiser cancelled: not even intent any more, so the engine ignores it. */
    fun isCanceled(o: ObservationEntity): Boolean = o.source == Source.CALENDAR && canceled.containsMatchIn(o.title)

    /** An image that came in a chat says nothing about where the user was. */
    fun isReceived(o: ObservationEntity): Boolean = o.text?.let { received.containsMatchIn(it) } == true

    /** Evidence of where the user physically was: stay points and own photos with GPS. */
    fun isLocated(o: ObservationEntity): Boolean =
        o.lat != null && o.lng != null && !isReceived(o) && (o.source == Source.LOCATION || o.source == Source.PHOTO)

    fun span(o: ObservationEntity) = Span(o.startTime, Aligner.end(o))

    /**
     * Does this located evidence agree with being at [target]? True when it is the same place, a
     * place that contains it (Campus ⊃ Room 204) or inside it, or close enough given the radius
     * and GPS accuracy. Evidence without coordinates can't disagree.
     */
    fun agreesWith(o: ObservationEntity, target: KnownPlaceEntity, places: Map<String, KnownPlaceEntity>): Boolean {
        if (o.placeId == target.id) return true
        val own = o.placeId?.let(places::get)
        if (own != null) {
            val d = Geo.distanceM(own, target)
            if (d <= own.radiusM || d <= target.radiusM) return true
        }
        val lat = o.lat ?: return true
        val lng = o.lng ?: return true
        val d = Geo.distanceM(lat, lng, target.lat, target.lng)
        return d <= target.radiusM + (o.accuracyM?.toDouble() ?: EngineConfig.DEFAULT_ACCURACY_M) + EngineConfig.VENUE_SLACK_M
    }

    fun placeLabel(id: String?, places: Map<String, KnownPlaceEntity>): String? = id?.let { places[it]?.label }

    fun distanceToPlace(o: ObservationEntity, target: KnownPlaceEntity, places: Map<String, KnownPlaceEntity>): Double? {
        val lat = o.lat ?: o.placeId?.let(places::get)?.lat ?: return null
        val lng = o.lng ?: o.placeId?.let(places::get)?.lng ?: return null
        return Geo.distanceM(lat, lng, target.lat, target.lng)
    }

    fun shortHash(text: String): String =
        MessageDigest.getInstance("SHA-1").digest(text.toByteArray()).take(8).joinToString("") { "%02x".format(it) }
}

/** Times inside explanations, in the device zone ("10:03"). */
class Clock(val zone: ZoneId) {
    private val fmt = DateTimeFormatter.ofPattern("HH:mm")
    fun t(millis: Long): String = fmt.format(Instant.ofEpochMilli(millis).atZone(zone))
    fun range(start: Long, end: Long): String = if (end <= start) t(start) else "${t(start)}–${t(end)}"
    fun minutes(ms: Long): String = "${(ms + 30_000) / 60_000} min"
}

/** About 400 m, 1.3 km. */
internal fun metres(d: Double): String = if (d < 1000) "${(d / 10).toInt() * 10} m" else "%.1f km".format(d / 1000)
