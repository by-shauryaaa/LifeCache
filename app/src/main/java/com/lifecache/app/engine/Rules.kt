package com.lifecache.app.engine

import com.lifecache.app.data.db.AppCategory
import com.lifecache.app.data.db.KnownPlaceEntity
import com.lifecache.app.data.db.ObservationEntity
import com.lifecache.app.data.db.Source
import com.lifecache.app.engine.Clusterer.Cluster
import com.lifecache.app.engine.Clusterer.Kind
import com.lifecache.app.engine.EngineConfig as C

/** Everything a rule may look at for one day. */
class DayFacts(
    observations: List<ObservationEntity>,
    val clusters: List<Cluster>,
    val places: Map<String, KnownPlaceEntity>,
    val clock: Clock,
) {
    val obs = Aligner.normalize(observations)
    val visits = Clusterer.visits(obs)
    fun apps(vararg cats: AppCategory) = obs.filter { it.source == Source.APP_USAGE && it.appCategory in cats }
    fun calendarClusters() = clusters.filter { it.kind == Kind.CALENDAR }
    fun anchorOf(c: Cluster) = obs.first { it.id == c.anchorId }
}

/** An inference before it gets an id and edges. */
data class InferenceDraft(
    val kind: String,
    val ruleId: String,
    val start: Long,
    val end: Long,
    val confidence: Double,
    val explanation: String,
    /** Observations it was derived from (DERIVED_FROM edges). */
    val sourceIds: List<String>,
    /** The event it belongs to, when there is one (cluster key). */
    val clusterKey: String?,
)

/**
 * D3.5 Inference rules (GUIDE §10.4). Each one is a plain function of the day's facts.
 * Inferences are never stored as evidence (principle #1): they keep their rule id and sources.
 */
object InferenceRules {
    const val PRESENCE = "PRESENCE"
    const val ATTENDANCE = "ATTENDANCE"
    const val PRESENTING = "PRESENTING"
    const val SHARED_DOCUMENT = "SHARED_DOCUMENT"
    const val TRAVEL = "TRAVEL"

    private val TALK = Regex("present|talk|seminar|pitch|demo|viva|lecture|speech|defen[cs]e", RegexOption.IGNORE_CASE)

    fun all(f: DayFacts): List<InferenceDraft> =
        presenceFill(f) + attendance(f) + presenting(f) + sharedDocument(f) + travel(f)

    /** R1: no fixes for a while, but the same place before and after → likely still there. */
    fun presenceFill(f: DayFacts): List<InferenceDraft> {
        val stays = f.obs.filter { it.source == Source.LOCATION }
        return stays.zipWithNext().mapNotNull { (a, b) ->
            val gap = Span(Aligner.end(a), b.startTime)
            if (gap.length !in C.PRESENCE_MIN_GAP_MS..C.PRESENCE_MAX_GAP_MS || !Clusterer.samePlace(a, b)) return@mapNotNull null
            val place = a.placeId?.let(f.places::get)
            val inGap = f.obs.filter { Facts.isLocated(it) && it.source != Source.LOCATION && Facts.span(it).overlaps(gap) }
            if (place != null && inGap.any { !Facts.agreesWith(it, place, f.places) }) {
                return@mapNotNull null // a photo puts you somewhere else in the gap
            }
            var conf = when {
                gap.length <= C.HOUR -> 0.75
                gap.length <= 4 * C.HOUR -> 0.60
                else -> 0.45
            }
            if (inGap.isNotEmpty()) conf = minOf(0.9, conf + 0.1)
            val label = Facts.placeLabel(a.placeId, f.places) ?: "the same place"
            val extra = if (inGap.isNotEmpty()) " A photo taken in between fits too." else ""
            InferenceDraft(
                kind = PRESENCE, ruleId = "R1_PRESENCE_FILL", start = gap.start, end = gap.end, confidence = conf,
                explanation = "Likely still at $label: no location fixes ${f.clock.range(gap.start, gap.end)}, " +
                    "but you were there just before and just after.$extra",
                sourceIds = listOf(a.id, b.id) + inGap.map { it.id },
                clusterKey = bestCluster(f, gap)?.key,
            )
        }
    }

    /** R2: a calendar slot plus evidence of being at that place around then → likely attended. */
    fun attendance(f: DayFacts): List<InferenceDraft> = f.calendarClusters().mapNotNull { c ->
        val cal = f.anchorOf(c)
        val target = cal.placeId?.let(f.places::get) ?: return@mapNotNull null
        val around = Span(c.start - C.ATTEND_TOLERANCE_MS, c.end + C.ATTEND_TOLERANCE_MS)
        val there = f.obs.filter { Facts.isLocated(it) && Facts.span(it).overlaps(around) && Facts.agreesWith(it, target, f.places) }
        if (there.isEmpty()) return@mapNotNull null
        val conf = Scorer.score(listOf(cal) + there).confidence
        val where = there.firstNotNullOfOrNull { Facts.placeLabel(it.placeId, f.places) } ?: target.label
        InferenceDraft(
            kind = ATTENDANCE, ruleId = "R2_ATTENDANCE", start = c.start, end = c.end, confidence = conf,
            explanation = "Likely attended ${cal.title}: calendar slot ${f.clock.range(c.start, c.end)}, " +
                "and ${there.size} location ${if (there.size == 1) "record puts" else "records put"} you at $where around then.",
            sourceIds = listOf(cal.id) + there.map { it.id },
            clusterKey = c.key,
        )
    }

    /**
     * R3: likely presenting. Either a slides app was open and audio was recorded during the slot,
     * or (presenting from a laptop) a long recording during a slot whose title sounds like a talk.
     */
    fun presenting(f: DayFacts): List<InferenceDraft> = f.calendarClusters().mapNotNull { c ->
        val cal = f.anchorOf(c)
        val slides = f.apps(AppCategory.SLIDES).filter { Facts.span(it).overlaps(c.span) }
        val audio = f.obs.filter { it.source == Source.AUDIO && Facts.span(it).overlaps(c.span) }
        if (audio.isEmpty()) return@mapNotNull null
        val longAudio = audio.filter { Aligner.end(it) - it.startTime >= C.PRESENTING_MIN_AUDIO_MS }
        val (conf, why, used) = when {
            slides.isNotEmpty() -> Triple(
                C.PRESENTING_SLIDES_CONFIDENCE,
                "${slides.first().title} was open ${f.clock.range(slides.first().startTime, Aligner.end(slides.first()))} " +
                    "and a ${f.clock.minutes(Aligner.end(audio.first()) - audio.first().startTime)} recording started at ${f.clock.t(audio.first().startTime)}",
                slides + audio,
            )
            longAudio.isNotEmpty() && TALK.containsMatchIn(cal.title) -> Triple(
                C.PRESENTING_AUDIO_CONFIDENCE,
                "a ${f.clock.minutes(Aligner.end(longAudio.first()) - longAudio.first().startTime)} recording during \"${cal.title}\" " +
                    "(slides may have been on a laptop)",
                longAudio,
            )
            else -> return@mapNotNull null
        }
        InferenceDraft(
            kind = PRESENTING, ruleId = "R3_PRESENTING", start = c.start, end = c.end, confidence = conf,
            explanation = "Likely presenting: $why.",
            sourceIds = listOf(cal.id) + used.map { it.id },
            clusterKey = c.key,
        )
    }

    /** R4: a chat/mail app opened ≤ 5 min after a slides/docs app closed, at an anchored event → likely shared it. */
    fun sharedDocument(f: DayFacts): List<InferenceDraft> {
        val docs = f.apps(AppCategory.SLIDES, AppCategory.DOCS)
        val chats = f.apps(AppCategory.MESSAGING, AppCategory.MAIL)
        return docs.mapNotNull { d ->
            val closed = Aligner.end(d)
            val chat = chats.firstOrNull { it.startTime in (closed - C.MIN)..(closed + C.SHARE_WINDOW_MS) } ?: return@mapNotNull null
            val anchored = f.clusters.filter { it.kind == Kind.CALENDAR || it.kind == Kind.STAY || it.kind == Kind.PHOTOS }
            // The event the document app itself belongs to; else one it was open during or just after.
            val event = anchored.firstOrNull { c -> c.members.any { it.id == d.id } }
                ?: anchored.filter { closed in it.start..(it.end + C.SHARE_AFTER_EVENT_MS) }.maxByOrNull { if (it.kind == Kind.CALENDAR) 1 else 0 }
                ?: return@mapNotNull null
            val gapMin = maxOf(0L, chat.startTime - closed)
            InferenceDraft(
                kind = SHARED_DOCUMENT, ruleId = "R4_SHARED_DOCUMENT", start = closed, end = Aligner.end(chat),
                confidence = C.SHARE_CONFIDENCE,
                explanation = "Likely shared a document: ${chat.title} opened ${f.clock.minutes(gapMin)} after " +
                    "${d.title} closed at ${f.clock.t(closed)}, during ${event.title}. Only the app switch is known, not the file.",
                sourceIds = listOf(d.id, chat.id),
                clusterKey = event.key,
            )
        }
    }

    /** R5: consecutive visits at different places → a travel segment in between. */
    fun travel(f: DayFacts): List<InferenceDraft> = f.visits.zipWithNext().mapNotNull { (a, b) ->
        val gap = Span(a.end, b.start)
        if (gap.length <= 0 || gap.length > C.TRAVEL_MAX_GAP_MS) return@mapNotNull null
        val la = a.lat ?: return@mapNotNull null
        val lb = b.lat ?: return@mapNotNull null
        val d = Geo.distanceM(la, a.lng!!, lb, b.lng!!)
        if (d < C.TRAVEL_MIN_M) return@mapNotNull null
        val from = Facts.placeLabel(a.placeId, f.places) ?: "an unnamed place"
        val to = Facts.placeLabel(b.placeId, f.places) ?: "an unnamed place"
        InferenceDraft(
            kind = TRAVEL, ruleId = "R5_TRAVEL", start = gap.start, end = gap.end, confidence = C.TRAVEL_CONFIDENCE,
            explanation = "Travelled from $from to $to (about ${metres(d)} apart, ${f.clock.minutes(gap.length)}).",
            sourceIds = listOf(a.stays.last().id, b.stays.first().id),
            clusterKey = null,
        )
    }

    private fun bestCluster(f: DayFacts, s: Span): Cluster? =
        f.clusters.filter { it.span.overlaps(s) }.maxWithOrNull(
            compareBy<Cluster> { it.span.overlap(s) }.thenBy { if (it.kind == Kind.CALENDAR) 1 else 0 },
        )
}

/** A contradiction before it gets an id and edges. */
data class ContradictionDraft(
    val kind: String,
    val explanation: String,
    /** Sorted. The deterministic key is built from kind + these ids (GUIDE §8). */
    val observationIds: List<String>,
    val clusterKeys: List<String>,
) {
    val key: String get() = Facts.shortHash(kind + "|" + observationIds.sorted().joinToString(","))
}

/**
 * D3.6 Contradiction rules (GUIDE §10.5). Shown, never silently resolved: the user picks which
 * source is right, and that choice is stored by [ContradictionDraft.key] so it survives rebuilds.
 */
object ContradictionRules {
    const val VENUE_MISMATCH = "VENUE_MISMATCH"
    const val GHOST_EVENT = "GHOST_EVENT"
    const val IMPOSSIBLE_OVERLAP = "IMPOSSIBLE_OVERLAP"
    const val CLOCK_MISMATCH = "CLOCK_MISMATCH"

    private val CLOCK = Regex("""clock differs by (\d+) min""")

    fun all(f: DayFacts): List<ContradictionDraft> = calendarPlace(f) + impossibleOverlap(f) + clockMismatch(f)

    /** Venue mismatch, or a ghost event when you were elsewhere doing something unrelated. */
    fun calendarPlace(f: DayFacts): List<ContradictionDraft> = f.calendarClusters().mapNotNull { c ->
        val cal = f.anchorOf(c)
        val target = cal.placeId?.let(f.places::get) ?: return@mapNotNull null
        val located = f.obs.filter { Facts.isLocated(it) && Facts.span(it).overlaps(c.span) }
        val against = located.filter { !Facts.agreesWith(it, target, f.places) }
        if (against.isEmpty()) return@mapNotNull null
        val agrees = located.any { Facts.agreesWith(it, target, f.places) }
        val unrelated = f.obs.filter { it.source == Source.APP_USAGE && it.appCategory in Clusterer.UNRELATED && Facts.span(it).overlaps(c.span) }
        val awayStays = against.filter { it.source == Source.LOCATION }
        val owners = listOf(c.key) + clustersOf(f, against.map { it.id }).filter { it != c.key }

        if (!agrees && awayStays.isNotEmpty() && unrelated.isNotEmpty()) {
            val where = awayStays.firstNotNullOfOrNull { Facts.placeLabel(it.placeId, f.places) } ?: "somewhere else"
            val apps = unrelated.map { it.title }.distinct().joinToString(" and ")
            ContradictionDraft(
                kind = GHOST_EVENT,
                explanation = "Calendar says ${cal.title} at ${target.label}, ${f.clock.range(c.start, c.end)}, " +
                    "but you were at $where and $apps ${if (unrelated.size == 1) "was" else "were"} open.",
                observationIds = (listOf(cal.id) + awayStays.map { it.id } + unrelated.map { it.id }).sorted(),
                clusterKeys = owners,
            )
        } else {
            // The strongest single piece of evidence against the calendar: an own photo beats a stay.
            val other = against.sortedWith(compareByDescending<ObservationEntity> { it.source == Source.PHOTO }.thenByDescending { it.reliability }).first()
            val otherWhere = Facts.placeLabel(other.placeId, f.places) ?: "an unnamed place"
            val d = Facts.distanceToPlace(other, target, f.places)?.let { " (about ${metres(it)} away)" }.orEmpty()
            val what = if (other.source == Source.PHOTO) "${other.title} was taken at $otherWhere" else "your location was $otherWhere"
            ContradictionDraft(
                kind = VENUE_MISMATCH,
                explanation = "Calendar says ${target.label}, but $what$d at ${f.clock.t(other.startTime)}.",
                observationIds = listOf(cal.id, other.id).sorted(),
                clusterKeys = owners,
            )
        }
    }

    /** Two places too far apart at the same time. */
    fun impossibleOverlap(f: DayFacts): List<ContradictionDraft> {
        val located = f.obs.filter(Facts::isLocated)
        val out = mutableListOf<ContradictionDraft>()
        for (i in located.indices) for (j in i + 1 until located.size) {
            val a = located[i]
            val b = located[j]
            if (a.source == Source.LOCATION && b.source == Source.LOCATION) continue // stays never overlap by construction
            if (!Aligner.window(a).overlaps(Aligner.window(b))) continue
            val d = Geo.distanceM(a.lat!!, a.lng!!, b.lat!!, b.lng!!)
            val slack = (a.accuracyM?.toDouble() ?: C.DEFAULT_ACCURACY_M) + (b.accuracyM?.toDouble() ?: C.DEFAULT_ACCURACY_M)
            if (d <= maxOf(C.IMPOSSIBLE_M, slack + C.VENUE_SLACK_M)) continue
            val wa = Facts.placeLabel(a.placeId, f.places) ?: "one place"
            val wb = Facts.placeLabel(b.placeId, f.places) ?: "another place"
            out += ContradictionDraft(
                kind = IMPOSSIBLE_OVERLAP,
                explanation = "${a.title} puts you at $wa and ${b.title} at $wb at the same time, about ${metres(d)} apart.",
                observationIds = listOf(a.id, b.id).sorted(),
                clusterKeys = clustersOf(f, listOf(a.id, b.id)),
            )
        }
        return out
    }

    /** Photo EXIF time vs the time the phone filed it. Screenshots never have EXIF, so they're exempt. */
    fun clockMismatch(f: DayFacts): List<ContradictionDraft> = f.obs.mapNotNull { o ->
        if (o.source != Source.PHOTO) return@mapNotNull null
        val minutes = o.text?.let { CLOCK.find(it) }?.groupValues?.get(1)?.toIntOrNull() ?: return@mapNotNull null
        if (minutes < C.CLOCK_MISMATCH_MIN) return@mapNotNull null
        ContradictionDraft(
            kind = CLOCK_MISMATCH,
            explanation = "${o.title}: the camera's time and the phone's file time differ by $minutes min. The camera clock or time zone may be off.",
            observationIds = listOf(o.id),
            clusterKeys = clustersOf(f, listOf(o.id)),
        )
    }

    private fun clustersOf(f: DayFacts, ids: List<String>): List<String> =
        f.clusters.filter { c -> c.members.any { it.id in ids } }.map { it.key }.distinct()
}
