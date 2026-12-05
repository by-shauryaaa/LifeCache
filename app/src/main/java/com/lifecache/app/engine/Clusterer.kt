package com.lifecache.app.engine

import com.lifecache.app.data.db.AppCategory
import com.lifecache.app.data.db.KnownPlaceEntity
import com.lifecache.app.data.db.ObservationEntity
import com.lifecache.app.data.db.Source
import com.lifecache.app.engine.EngineConfig as C

/**
 * D3.3 Cluster (GUIDE §10.2), two passes:
 *  1. Anchors: stay points (consecutive stays at one place merged into a visit) and calendar slots.
 *     A calendar slot cuts a hole in a stay only when the stay agrees with the slot's place, so a
 *     "Lab session" while you sat in the hostel doesn't swallow the hostel visit (ghost event).
 *  2. Attach: everything without its own anchor joins the anchor it overlaps most, preferring
 *     anchors backed by location. Own photos with GPS that fit no anchor become their own visit;
 *     the rest is grouped by time gap alone.
 */
object Clusterer {
    enum class Kind { STAY, CALENDAR, PHOTOS, ACTIVITY }

    data class Cluster(
        /** Deterministic key, used to build the event id. */
        val key: String,
        val kind: Kind,
        val title: String,
        val start: Long,
        val end: Long,
        val placeId: String?,
        /** The anchor observation (calendar entry, first stay...), always also in [members]. */
        val anchorId: String,
        val members: List<ObservationEntity>,
    ) {
        val span get() = Span(start, end)
        /** True when we know where the user was during it, not just what the calendar said. */
        val locationBacked: Boolean get() = kind == Kind.STAY || kind == Kind.PHOTOS ||
            members.any { it.source == Source.LOCATION || (it.source == Source.PHOTO && Facts.isLocated(it)) }
    }

    /** A run of stay points at one place. */
    data class Visit(val stays: List<ObservationEntity>) {
        val start get() = stays.first().startTime
        val end get() = stays.maxOf { Aligner.end(it) }
        val placeId get() = stays.first().placeId
        val lat get() = stays.first().lat
        val lng get() = stays.first().lng
        val span get() = Span(start, end)
    }

    fun visits(observations: List<ObservationEntity>): List<Visit> {
        val stays = observations.filter { it.source == Source.LOCATION }.sortedBy { it.startTime }
        val out = mutableListOf<MutableList<ObservationEntity>>()
        for (s in stays) {
            val last = out.lastOrNull()?.last()
            if (last != null && s.startTime - Aligner.end(last) <= C.STAY_MERGE_GAP_MS && samePlace(last, s)) {
                out.last() += s
            } else {
                out += mutableListOf(s)
            }
        }
        return out.map { Visit(it) }
    }

    fun samePlace(a: ObservationEntity, b: ObservationEntity): Boolean {
        if (a.placeId != null || b.placeId != null) return a.placeId == b.placeId
        val la = a.lat ?: return false
        val lb = b.lat ?: return false
        return Geo.distanceM(la, a.lng ?: return false, lb, b.lng ?: return false) <= C.SAME_PLACE_M
    }

    fun calendarSpan(o: ObservationEntity): Span = Span(o.startTime, o.endTime ?: (o.startTime + C.DEFAULT_CALENDAR_MS))

    fun isAnchorCalendar(o: ObservationEntity): Boolean =
        o.source == Source.CALENDAR && calendarSpan(o).length in 1 until C.ALL_DAY_MS

    fun cluster(observations: List<ObservationEntity>, places: Map<String, KnownPlaceEntity>): List<Cluster> {
        val obs = Aligner.normalize(observations)
        val visits = visits(obs)
        val calendars = obs.filter(::isAnchorCalendar)

        // Pass 1a: calendar anchors, with the stays that agree with their place.
        val agreeing = mutableMapOf<String, List<Visit>>() // calendar id -> visits that support it
        val calendarClusters = calendars.map { cal ->
            val slot = calendarSpan(cal)
            val target = cal.placeId?.let(places::get)
            val support = visits.filter { v ->
                v.span.overlaps(slot) && (target == null || v.stays.any { Facts.agreesWith(it, target, places) })
            }
            agreeing[cal.id] = support
            val stayMembers = support.flatMap { v -> v.stays.filter { Facts.span(it).overlaps(slot) } }
            Cluster(
                key = cal.id,
                kind = Kind.CALENDAR,
                title = cal.title,
                start = slot.start,
                end = slot.end,
                placeId = cal.placeId ?: stayMembers.firstOrNull()?.placeId,
                anchorId = cal.id,
                members = listOf(cal) + stayMembers,
            )
        }

        // Pass 1b: stay anchors, minus the calendar slots they support.
        val stayClusters = visits.flatMap { v ->
            val holes = calendars.filter { cal -> agreeing[cal.id].orEmpty().contains(v) }.map(::calendarSpan)
            val pieces = subtract(v.span, holes)
            val cut = holes.isNotEmpty()
            pieces.filter { !cut || it.length >= C.MIN_SEGMENT_MS }.mapNotNull { piece ->
                val members = v.stays.filter { Facts.span(it).overlaps(piece) }
                if (members.isEmpty()) return@mapNotNull null
                Cluster(
                    key = "stay:${members.first().id}:${piece.start}",
                    kind = Kind.STAY,
                    title = Facts.placeLabel(v.placeId, places)?.let { "At $it" } ?: "Unnamed place",
                    start = piece.start,
                    end = piece.end,
                    placeId = v.placeId,
                    anchorId = members.first().id,
                    members = members,
                )
            }
        }

        val anchors = (calendarClusters + stayClusters).map { it to it.members.toMutableList() }
        val leftovers = mutableListOf<ObservationEntity>()

        // Pass 2: attach the rest to the best overlapping anchor.
        for (o in obs) {
            if (o.source == Source.LOCATION || isAnchorCalendar(o)) continue
            val w = Aligner.window(o)
            val best = anchors
                .filter { (c, _) -> c.span.overlaps(w) }
                .sortedWith(
                    compareByDescending<Pair<Cluster, MutableList<ObservationEntity>>> { it.first.locationBacked }
                        .thenByDescending { it.first.span.overlap(w) }
                        .thenBy { if (it.first.kind == Kind.CALENDAR) 0 else 1 }
                        .thenBy { it.first.start },
                )
                .firstOrNull()
            if (best != null) best.second += o else leftovers += o
        }

        val attached = anchors.map { (c, m) -> c.copy(members = m.sortedWith(compareBy({ it.startTime }, { it.id }))) }
        return (attached + groupLeftovers(leftovers, places)).sortedWith(compareBy({ it.start }, { it.key }))
    }

    /** Own GPS photos close in time and space become a visit; the rest is grouped by time gap. */
    private fun groupLeftovers(left: List<ObservationEntity>, places: Map<String, KnownPlaceEntity>): List<Cluster> {
        val groups = mutableListOf<MutableList<ObservationEntity>>()
        for (o in left.sortedBy { it.startTime }) {
            val g = groups.lastOrNull()
            val gEnd = g?.maxOf { Aligner.end(it) }
            if (g != null && gEnd != null && o.startTime - gEnd <= C.LEFTOVER_GAP_MS && compatible(g, o)) g += o else groups += mutableListOf(o)
        }
        return groups.map { g ->
            val located = g.filter(Facts::isLocated)
            val placeId = located.firstNotNullOfOrNull { it.placeId }
            val kind = if (located.isNotEmpty()) Kind.PHOTOS else Kind.ACTIVITY
            Cluster(
                key = "group:${g.first().id}",
                kind = kind,
                title = titleFor(g, placeId, places),
                start = g.minOf { it.startTime },
                end = g.maxOf { Aligner.end(it) },
                placeId = placeId,
                anchorId = (located.firstOrNull() ?: g.first()).id,
                members = g,
            )
        }
    }

    /** Photos taken far apart are different visits even when close in time. */
    private fun compatible(g: List<ObservationEntity>, o: ObservationEntity): Boolean {
        if (!Facts.isLocated(o)) return true
        val ref = g.lastOrNull(Facts::isLocated) ?: return true
        return Geo.distanceM(ref.lat!!, ref.lng!!, o.lat!!, o.lng!!) <= 2 * C.SAME_PLACE_M
    }

    /** "Photos · Instagram", "Voice recording · WhatsApp", "Received images": what the group mostly was. */
    private fun titleFor(g: List<ObservationEntity>, placeId: String?, places: Map<String, KnownPlaceEntity>): String {
        Facts.placeLabel(placeId, places)?.let { return "At $it" }
        val apps = g.filter { it.source == Source.APP_USAGE }
            .groupBy { it.title }
            .mapValues { (_, v) -> v.sumOf { Aligner.end(it) - it.startTime } }
            .entries.sortedByDescending { it.value }.map { it.key }
        val parts = buildList {
            when {
                g.any(Facts::isLocated) -> add("Photos at an unnamed place")
                g.any { it.source == Source.AUDIO } -> add("Voice recording")
                g.any { it.source == Source.PHOTO && !Facts.isReceived(it) } -> add("Photos")
            }
            addAll(apps)
            if (isEmpty() && g.any { it.source == Source.SCREENSHOT }) add("Screenshots")
            if (isEmpty() && g.any(Facts::isReceived)) add("Received images")
        }
        return parts.take(2).joinToString(" · ").ifEmpty { g.first().title }
    }

    /** [whole] minus [holes], as ordered pieces. */
    fun subtract(whole: Span, holes: List<Span>): List<Span> {
        var pieces = listOf(whole)
        for (h in holes.sortedBy { it.start }) {
            pieces = pieces.flatMap { p ->
                if (h.end <= p.start || h.start >= p.end) listOf(p)
                else listOfNotNull(
                    Span(p.start, h.start).takeIf { it.length > 0 },
                    Span(h.end, p.end).takeIf { it.length > 0 },
                )
            }
        }
        return pieces
    }

    internal val UNRELATED = setOf(AppCategory.VIDEO, AppCategory.SOCIAL)
}

/**
 * D3.4 Score (GUIDE §10.3): per-source noisy-OR, then across sources, minus a penalty for every
 * contradiction the user hasn't resolved. Returns the breakdown too, for the "Why?" drawer.
 */
object Scorer {
    data class Modality(val source: Source, val count: Int, val best: Double, val score: Double)
    data class Score(val modalities: List<Modality>, val combined: Double, val unresolved: Int, val confidence: Double)

    /**
     * Which of an event's evidence counts toward its confidence. Using the phone proves the phone
     * was in use, not that you were at a place or in a meeting: so for a visit no app use counts,
     * and for a calendar slot only slides/documents apps do. For a stretch of phone use, it all counts.
     */
    fun counts(kind: Clusterer.Kind, o: ObservationEntity): Boolean = when {
        o.source != Source.APP_USAGE -> true
        kind == Clusterer.Kind.ACTIVITY -> true
        kind == Clusterer.Kind.CALENDAR -> o.appCategory == AppCategory.SLIDES || o.appCategory == AppCategory.DOCS
        else -> false
    }

    /** The kind of a stored event, recovered from its id and evidence (the UI scores with the same rule). */
    fun kindOf(eventId: String, title: String, start: Long, evidence: List<ObservationEntity>): Clusterer.Kind = when {
        eventId.startsWith("EV:stay:") -> Clusterer.Kind.STAY
        evidence.any { it.source == Source.CALENDAR && it.startTime == start && it.title == title } -> Clusterer.Kind.CALENDAR
        evidence.any(Facts::isLocated) -> Clusterer.Kind.PHOTOS
        else -> Clusterer.Kind.ACTIVITY
    }

    fun scoreEvent(kind: Clusterer.Kind, members: List<ObservationEntity>, unresolvedContradictions: Int = 0): Score =
        score(members.filter { counts(kind, it) }.ifEmpty { members }, unresolvedContradictions)

    fun score(members: List<ObservationEntity>, unresolvedContradictions: Int = 0): Score {
        val modalities = members.groupBy { it.source }.map { (source, items) ->
            val best = items.maxOf { it.reliability }
            val n = minOf(items.size, C.REPEAT_MAX)
            val r = minOf(C.MODALITY_CAP, 1 - (1 - best) * Math.pow(C.REPEAT_FACTOR, (n - 1).toDouble()))
            Modality(source, items.size, best, r)
        }.sortedByDescending { it.score }
        val combined = 1 - modalities.fold(1.0) { acc, m -> acc * (1 - m.score) }
        val penalised = minOf(combined, C.MAX_CONFIDENCE) - C.CONTRADICTION_PENALTY * unresolvedContradictions
        return Score(modalities, combined, unresolvedContradictions, penalised.coerceIn(C.MIN_CONFIDENCE, C.MAX_CONFIDENCE))
    }

    /** Words used next to a confidence number in the UI. */
    fun label(confidence: Double): String = when {
        confidence >= 0.75 -> "High"
        confidence >= 0.5 -> "Medium"
        else -> "Low"
    }
}
