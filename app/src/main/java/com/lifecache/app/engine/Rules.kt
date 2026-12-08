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
    const val PAID = "PAID"
    const val RIDE = "RIDE"
    const val ALARMS = "ALARMS"
    const val CALL = "CALL"
    const val JOINED_ONLINE = "JOINED_ONLINE"
    const val UP_LATE = "UP_LATE"

    private val TALK = Regex("present|talk|seminar|pitch|demo|viva|lecture|speech|defen[cs]e", RegexOption.IGNORE_CASE)

    fun all(f: DayFacts): List<InferenceDraft> =
        presenceFill(f) + attendance(f) + presenting(f) + sharedDocument(f) + travel(f) +
            paidFor(f) + ride(f) + alarms(f) + call(f) + joinedOnline(f) + upLate(f)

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
        val slides = f.apps(AppCategory.SLIDES).filter { Facts.span(it).overlaps(c.span) && Aligner.end(it) - it.startTime >= C.PRESENTING_SLIDES_MIN_MS }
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

    /**
     * R4: likely shared a document. Only when the docs/slides app was really used (≥ 2 min), a
     * chat/mail app opened ≤ 3 min after it closed, it happened in a calendar slot or a located
     * visit, and the chat app wasn't already open just before the document (that's app-hopping).
     */
    fun sharedDocument(f: DayFacts): List<InferenceDraft> {
        val docs = f.apps(AppCategory.SLIDES, AppCategory.DOCS).filter { Aligner.end(it) - it.startTime >= C.SHARE_DOC_MIN_MS }
        val chats = f.apps(AppCategory.MESSAGING, AppCategory.MAIL)
        return docs.mapNotNull { d ->
            val closed = Aligner.end(d)
            val chat = chats.firstOrNull { it.startTime in (closed - C.MIN)..(closed + C.SHARE_WINDOW_MS) } ?: return@mapNotNull null
            val hopping = chats.any { it.title == chat.title && it.id != chat.id && Aligner.end(it) in (d.startTime - C.SHARE_HOPPING_MS)..d.startTime }
            if (hopping) return@mapNotNull null
            val anchored = f.clusters.filter { it.kind == Kind.CALENDAR || (it.kind == Kind.STAY || it.kind == Kind.PHOTOS) && it.locationBacked }
            // The event the document app itself belongs to; else a slot or visit it closed during.
            val event = anchored.firstOrNull { c -> c.members.any { it.id == d.id } }
                ?: anchored.filter { closed in it.start..it.end }.maxByOrNull { if (it.kind == Kind.CALENDAR) 1 else 0 }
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
        // R12: a navigation or ride app open on the way supports it.
        val onTheWay = f.apps(AppCategory.NAVIGATION, AppCategory.RIDE).filter { Facts.span(it).overlaps(gap) }
        val apps = onTheWay.map { it.title }.distinct()
        InferenceDraft(
            kind = TRAVEL, ruleId = "R5_TRAVEL", start = gap.start, end = gap.end,
            confidence = if (onTheWay.isEmpty()) C.TRAVEL_CONFIDENCE else minOf(0.85, C.TRAVEL_CONFIDENCE + 0.1),
            explanation = "Travelled from $from to $to (about ${metres(d)} apart, ${f.clock.minutes(gap.length)})." +
                (if (apps.isEmpty()) "" else " ${apps.joinToString(" and ")} ${if (apps.size == 1) "was" else "were"} open on the way."),
            sourceIds = listOf(a.stays.last().id, b.stays.first().id) + onTheWay.map { it.id },
            clusterKey = null,
        )
    }

    /** [back]: the same errand app again seconds after the payment, when there is one. */
    private data class Paid(val errand: ObservationEntity, val payment: ObservationEntity, val back: ObservationEntity?)

    /**
     * The errand app and the payment app after it (a straight there-and-back first), if the payment came within 15 min. Skipped when
     * a different errand app opens right after the payment: it could have paid for either.
     */
    private fun paidPair(f: DayFacts, c: Cluster, errands: Set<AppCategory>): Paid? {
        var found: Paid? = null
        val items = c.members.filter { it.source == Source.APP_USAGE }
        for (p in items.filter { it.appCategory == AppCategory.PAYMENT }) {
            val e = items.filter { it.appCategory in errands && it.startTime <= p.startTime && p.startTime - Aligner.end(it) <= C.PAID_WINDOW_MS }
                .maxByOrNull { it.startTime } ?: continue
            val ambiguous = f.obs.any { o ->
                o.source == Source.APP_USAGE && o.title != e.title && o.title != p.title && (
                    // another errand right after the payment: it could have paid for that instead
                    (o.appCategory in AppPurposes.ERRANDS && o.startTime in p.startTime..(Aligner.end(p) + C.PAID_AMBIGUOUS_MS)) ||
                        // something else purposeful in between: the payment is no longer "right after"
                        (o.appCategory !in AppPurposes.BACKGROUND && o.startTime in Aligner.end(e)..p.startTime)
                    )
            }
            if (ambiguous) continue
            val back = items.filter { it.title == e.title && it.startTime in Aligner.end(p)..(Aligner.end(p) + C.HANDOFF_MS) }
                .minByOrNull { it.startTime }?.takeIf { p.startTime - Aligner.end(e) <= C.HANDOFF_MS }
            if (back != null) return Paid(e, p, back)
            if (found == null) found = Paid(e, p, null)
        }
        return found
    }

    /** R6: a laundry/vending/food/shopping/ticket app, then a payment app within 15 min → likely paid for it. */
    fun paidFor(f: DayFacts): List<InferenceDraft> = f.clusters.filter { it.kind == Kind.PURPOSE && it.purpose in PAYABLE }.mapNotNull { c ->
        val (e, p, back) = paidPair(f, c, PAYABLE) ?: return@mapNotNull null
        val words = (e.title + " " + e.sourceUri).lowercase()
        val what = when (e.appCategory) {
            AppCategory.SERVICE -> when {
                "laundry" in words || "wash" in words -> "paid for laundry (${e.title})"
                "vend" in words -> "paid at a vending machine (${e.title})"
                else -> "paid for ${e.title}"
            }
            AppCategory.FOOD -> "ordered food on ${e.title}"
            AppCategory.TICKET -> "paid for a ${if ("district" in words) "ticket or booking" else "ticket"} on ${e.title}"
            else -> "bought something on ${e.title}"
        }
        val after = maxOf(0L, p.startTime - Aligner.end(e))
        InferenceDraft(
            kind = PAID, ruleId = "R6_PAID_FOR", start = e.startTime, end = Aligner.end(p),
            confidence = if (back != null) C.PAID_HANDOFF_CONFIDENCE else C.PAID_CONFIDENCE,
            explanation = "Likely $what via ${p.title}: " + (
                if (back != null) "you went from ${e.title} to ${p.title} at ${f.clock.t(p.startTime)} and straight back, as in a UPI checkout. "
                else "${p.title} opened ${f.clock.minutes(after)} after ${e.title}, at ${f.clock.t(p.startTime)}. "
                ) + "Only the app switch is known, not the amount or whether it went through.",
            sourceIds = listOfNotNull(e.id, p.id, back?.id),
            clusterKey = c.key,
        )
    }

    /** R7: a ride app plus a payment after it, or a change of place soon after → likely took a ride. */
    fun ride(f: DayFacts): List<InferenceDraft> = f.clusters.filter { it.kind == Kind.PURPOSE && it.purpose == AppCategory.RIDE }.mapNotNull { c ->
        val rideApps = c.members.filter { it.appCategory == AppCategory.RIDE }
        val app = rideApps.first()
        val paid = paidPair(f, c, setOf(AppCategory.RIDE))
        val window = Span(c.start, c.end + C.RIDE_MOVE_WINDOW_MS)
        val moved = f.visits.zipWithNext().firstOrNull { (a, b) ->
            Span(a.end, b.start).overlaps(window) && !Clusterer.samePlace(a.stays.last(), b.stays.first())
        }
        val conf = when {
            paid != null && moved != null -> C.RIDE_BOTH_CONFIDENCE
            moved != null -> C.RIDE_MOVED_CONFIDENCE
            paid != null -> C.RIDE_PAID_CONFIDENCE
            else -> return@mapNotNull null // opening the app alone may just be checking prices
        }
        val why = buildList {
            add("${app.title} open ${f.clock.range(app.startTime, Aligner.end(rideApps.last()))}")
            paid?.let { add("${it.payment.title} opened at ${f.clock.t(it.payment.startTime)}") }
            moved?.let { (a, b) ->
                val to = Facts.placeLabel(b.placeId, f.places)
                add("you left ${Facts.placeLabel(a.placeId, f.places) ?: "where you were"} at ${f.clock.t(a.end)}" + (to?.let { " and reached $it" } ?: ""))
            }
        }
        InferenceDraft(
            kind = RIDE, ruleId = "R7_RIDE", start = c.start, end = c.end, confidence = conf,
            explanation = "Likely took ${if (app.title.first().uppercaseChar() in "AEIOU") "an" else "a"} ${app.title} ride: ${why.joinToString(", ")}.",
            sourceIds = rideApps.map { it.id } + listOfNotNull(paid?.payment?.id) +
                listOfNotNull(moved?.first?.stays?.last()?.id, moved?.second?.stays?.first()?.id),
            clusterKey = c.key,
        )
    }

    /** R8: two or more Clock opens in the morning (snoozes up to an hour apart) → alarms, likely up by the last one. */
    fun alarms(f: DayFacts): List<InferenceDraft> = f.clusters.filter { it.kind == Kind.PURPOSE && it.purpose == AppCategory.ALARM }.mapNotNull { c ->
        val opens = c.members.filter { it.appCategory == AppCategory.ALARM }
        if (opens.size < 2) return@mapNotNull null
        InferenceDraft(
            kind = ALARMS, ruleId = "R8_ALARMS", start = c.start, end = c.end, confidence = C.ALARM_CONFIDENCE,
            explanation = "Alarms ${f.clock.range(c.start, c.end)}, likely up around ${f.clock.t(c.end)}: " +
                "${opens.first().title} was opened ${opens.size} times that morning.",
            sourceIds = opens.map { it.id },
            clusterKey = c.key,
        )
    }

    /** R9: the dialer in front for a minute or more → likely on a call. */
    fun call(f: DayFacts): List<InferenceDraft> = f.clusters.filter { it.kind == Kind.PURPOSE && it.purpose == AppCategory.CALLS }.map { c ->
        val minutes = c.members.sumOf { Aligner.end(it) - it.startTime }
        InferenceDraft(
            kind = CALL, ruleId = "R9_CALL", start = c.start, end = c.end, confidence = C.CALL_CONFIDENCE,
            explanation = "Likely on a call for about ${f.clock.minutes(minutes)}: ${c.members.first().title} was open ${f.clock.range(c.start, c.end)}. " +
                "Who you spoke to is not recorded.",
            sourceIds = c.members.map { it.id },
            clusterKey = c.key,
        )
    }

    /** R10: a meeting app open during a calendar slot → likely joined it online. */
    fun joinedOnline(f: DayFacts): List<InferenceDraft> = f.calendarClusters().mapNotNull { c ->
        val meet = c.members.filter { it.appCategory == AppCategory.MEETING }
        if (meet.isEmpty()) return@mapNotNull null
        val cal = f.anchorOf(c)
        InferenceDraft(
            kind = JOINED_ONLINE, ruleId = "R10_JOINED_ONLINE", start = c.start, end = c.end, confidence = C.MEETING_CONFIDENCE,
            explanation = "Likely joined ${cal.title} online: ${meet.first().title} was open ${f.clock.range(meet.first().startTime, Aligner.end(meet.last()))} during the slot.",
            sourceIds = listOf(cal.id) + meet.map { it.id },
            clusterKey = c.key,
        )
    }

    /** R11: 20+ min of phone use between 00:30 and 05:00 → up late on the phone. */
    fun upLate(f: DayFacts): List<InferenceDraft> {
        val late = f.obs.filter { o ->
            if (o.source != Source.APP_USAGE) return@filter false
            val t = java.time.Instant.ofEpochMilli(o.startTime).atZone(f.clock.zone)
            val min = t.hour * 60 + t.minute
            min >= C.LATE_FROM_MIN && t.hour < C.LATE_TO_H
        }
        val total = late.sumOf { Aligner.end(it) - it.startTime }
        if (total < C.LATE_MIN_MS) return emptyList()
        val last = late.maxOf { Aligner.end(it) }
        val top = late.groupBy { it.title }.mapValues { (_, v) -> v.sumOf { Aligner.end(it) - it.startTime } }
            .entries.sortedByDescending { it.value }.take(2).map { it.key }
        return listOf(
            InferenceDraft(
                kind = UP_LATE, ruleId = "R11_UP_LATE", start = late.first().startTime, end = last, confidence = C.LATE_CONFIDENCE,
                explanation = "Up late on the phone until ${f.clock.t(last)}: ${f.clock.minutes(total)} of use after 00:30, mostly ${top.joinToString(" and ")}.",
                sourceIds = late.map { it.id },
                clusterKey = null,
            ),
        )
    }

    private val PAYABLE = setOf(AppCategory.SERVICE, AppCategory.FOOD, AppCategory.SHOPPING, AppCategory.TICKET)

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

    fun all(f: DayFacts): List<ContradictionDraft> = calendarPlace(f) + classAtHome(f) + impossibleOverlap(f) + clockMismatch(f)

    /**
     * A class from a class calendar ("Classes", "Timetable"...) with no location, while you were at
     * home/hostel for most of it: the calendar says class, your location says you weren't there.
     * Shown as a ghost event, so you can confirm either side.
     */
    fun classAtHome(f: DayFacts): List<ContradictionDraft> = f.calendarClusters().mapNotNull { c ->
        val cal = f.anchorOf(c)
        if (Calendars.kindOf(cal) != Calendars.Kind.CLASS || cal.placeId != null) return@mapNotNull null
        val home = f.obs.filter { o ->
            o.source == Source.LOCATION && Facts.span(o).overlaps(c.span) && Calendars.isHome(Facts.placeLabel(o.placeId, f.places))
        }
        if (home.isEmpty()) return@mapNotNull null
        val covered = home.sumOf { Facts.span(it).overlap(c.span) }
        if (covered * 2 < c.end - c.start) return@mapNotNull null
        val where = Facts.placeLabel(home.first().placeId, f.places)
        ContradictionDraft(
            kind = GHOST_EVENT,
            explanation = "${Calendars.calendar(cal)} calendar says ${cal.title}, ${f.clock.range(c.start, c.end)}, " +
                "but you were at $where for ${f.clock.minutes(covered)} of it.",
            observationIds = (listOf(cal.id) + home.map { it.id }).sorted(),
            clusterKeys = listOf(c.key) + clustersOf(f, home.map { it.id }).filter { it != c.key },
        )
    }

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
