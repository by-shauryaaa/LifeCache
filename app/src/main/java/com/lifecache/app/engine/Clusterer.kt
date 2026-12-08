package com.lifecache.app.engine

import com.lifecache.app.data.db.AppCategory
import com.lifecache.app.data.db.KnownPlaceEntity
import com.lifecache.app.data.db.ObservationEntity
import com.lifecache.app.data.db.Source
import com.lifecache.app.engine.EngineConfig as C
import java.time.Instant
import java.time.ZoneId

/**
 * D3.3 Cluster (GUIDE §10.2), two passes:
 *  1. Anchors: stay points (consecutive stays at one place merged into a visit) and calendar slots.
 *     A calendar slot cuts a hole in a stay only when the stay agrees with the slot's place, so a
 *     "Lab session" while you sat in the hostel doesn't swallow the hostel visit (ghost event).
 *  2. Attach: everything without its own anchor joins the anchor it overlaps most, preferring
 *     anchors backed by location. Own photos with GPS that fit no anchor become their own visit.
 *  3. Purpose (GUIDE §22.3 D6.C): apps used to get something done (laundry, a ride, a payment,
 *     morning alarms, a call) become their own events even inside a visit. Leftover background
 *     apps (chat, social, video...) become "Phone use" rows, never events of their own; inside a
 *     calendar slot or a visit they stay attached there as evidence (the ghost-event rule needs them).
 */
object Clusterer {
    enum class Kind { STAY, CALENDAR, PHOTOS, ACTIVITY, PURPOSE, PHONE }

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
        /** For PURPOSE events: what it was for (SERVICE, RIDE, ALARM...). */
        val purpose: AppCategory? = null,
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

    fun cluster(
        observations: List<ObservationEntity>,
        places: Map<String, KnownPlaceEntity>,
        zone: ZoneId = ZoneId.of("UTC"),
    ): List<Cluster> {
        val obs = Aligner.normalize(observations)
        val visits = visits(obs)
        val calendars = obs.filter(::isAnchorCalendar)

        // Pass 1a: calendar anchors, with the stays that agree with their place.
        val agreeing = mutableMapOf<String, List<Visit>>() // calendar id -> visits that support it
        val calendarClusters = calendars.map { cal ->
            val slot = calendarSpan(cal)
            val target = cal.placeId?.let(places::get)
            // Only a stay at the slot's own place supports it. A slot with no place (most class
            // timetables) gets nothing from wherever you happened to be: that proves nothing.
            val support = if (target == null) emptyList() else visits.filter { v ->
                v.span.overlaps(slot) && v.stays.any { Facts.agreesWith(it, target, places) }
            }
            agreeing[cal.id] = support
            val stayMembers = support.flatMap { v -> v.stays.filter { Facts.span(it).overlaps(slot) } }
            Cluster(
                key = cal.id,
                kind = Kind.CALENDAR,
                title = if (Calendars.kindOf(cal) == Calendars.Kind.CLASS) "Class · ${cal.title}" else cal.title,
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
        val purposeful = mutableListOf<ObservationEntity>()

        // Pass 2: attach the rest to the best overlapping anchor.
        for (o in obs) {
            if (o.source == Source.LOCATION || isAnchorCalendar(o)) continue
            val w = Aligner.window(o)
            // Meeting apps during a slot are evidence of joining it; outside one they're a video call.
            val inSlot = o.appCategory == AppCategory.MEETING && calendarClusters.any { it.span.overlaps(w) }
            val p = purposeOf(o, zone)
            // Docs/slides stay with the slot or visit they were used in (presenting, sharing).
            if (!inSlot && p != null && p != AppCategory.SLIDES && p != AppCategory.DOCS) { purposeful += o; continue }
            val best = anchors
                // A meeting joined from your room belongs to the meeting, not to the room.
                .filter { (c, _) -> c.span.overlaps(w) && (!inSlot || c.kind == Kind.CALENDAR) }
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

        // Pass 3: leftover documents work long enough to mean something joins the purposeful apps.
        val (docs, rest) = leftovers.partition { it.appCategory == AppCategory.SLIDES || it.appCategory == AppCategory.DOCS }
        val docRuns = runs(docs, C.PHONE_GAP_MS)
        val longDocs = docRuns.filter { r -> r.sumOf { Aligner.end(it) - it.startTime } >= C.DOCS_MIN_MS }.flatten()
        val remaining = rest + (docs - longDocs.toSet())
        val (apps, media) = remaining.partition { it.source == Source.APP_USAGE }
        return (attached + purposeEvents(purposeful + longDocs, zone) + phoneUse(apps) + groupLeftovers(media, places))
            .sortedWith(compareBy({ it.start }, { it.key }))
    }

    /**
     * What an app session was for, when it makes an event of its own: errands and payments,
     * morning alarms, calls of a minute or more, navigation, fitness, video calls. Null for
     * background use (chat, social, video, browser, music...), which is folded into "Phone use".
     */
    fun purposeOf(o: ObservationEntity, zone: ZoneId): AppCategory? {
        if (o.source != Source.APP_USAGE) return null
        return when (val c = o.appCategory) {
            in AppPurposes.ERRANDS, AppCategory.PAYMENT, AppCategory.NAVIGATION, AppCategory.FITNESS, AppCategory.MEETING -> c
            AppCategory.ALARM -> c.takeIf { hourOf(o.startTime, zone) in C.MORNING_FROM_H until C.MORNING_TO_H }
            AppCategory.CALLS -> c.takeIf { Aligner.end(o) - o.startTime >= C.CALL_MIN_MS }
            AppCategory.SLIDES, AppCategory.DOCS -> c
            else -> null
        }
    }

    /** A "Phone use" row: shown compact, with no confidence (GUIDE §22.3 D6.C). */
    fun isPhoneUse(eventId: String): Boolean = eventId.startsWith("EV:phone:")

    fun hourOf(millis: Long, zone: ZoneId): Int = Instant.ofEpochMilli(millis).atZone(zone).hour

    /** Errands with their payment, alarms, calls...: one event per episode. */
    private fun purposeEvents(items: List<ObservationEntity>, zone: ZoneId): List<Cluster> {
        val episodes = mutableListOf<Pair<AppCategory, MutableList<ObservationEntity>>>()
        fun joins(main: AppCategory, p: AppCategory) = when {
            p == main -> true
            // A payment, or the map on the way, belongs to the errand it follows.
            main in AppPurposes.ERRANDS -> p == AppCategory.PAYMENT || p == AppCategory.NAVIGATION
            main == AppCategory.SLIDES || main == AppCategory.DOCS -> p == AppCategory.SLIDES || p == AppCategory.DOCS
            else -> false
        }
        for (o in items.sortedWith(compareBy({ it.startTime }, { it.id }))) {
            val p = purposeOf(o, zone) ?: continue
            // The latest recent episode this fits, even if a short call came in between.
            val recent = episodes.indices.reversed().take(3)
                .filter { i ->
                    val gap = if (p == AppCategory.ALARM) C.ALARM_GAP_MS else C.EPISODE_GAP_MS
                    o.startTime - episodes[i].second.maxOf { Aligner.end(it) } <= gap
                }
            val target = recent.firstOrNull { joins(episodes[it].first, p) }
            // A payment followed by the errand it paid for: the errand names the episode.
            val paidFirst = recent.firstOrNull().takeIf { p in AppPurposes.ERRANDS }
                ?.takeIf { episodes[it].first == AppCategory.PAYMENT }
            when {
                target != null -> episodes[target].second += o
                paidFirst != null -> episodes[paidFirst] = p to episodes[paidFirst].second.apply { add(o) }
                else -> episodes += p to mutableListOf(o)
            }
        }
        return episodes.map { (purpose, members) ->
            Cluster(
                key = "purpose:${members.first().id}",
                kind = Kind.PURPOSE,
                title = purposeTitle(purpose, members),
                start = members.minOf { it.startTime },
                end = members.maxOf { Aligner.end(it) },
                placeId = null,
                anchorId = members.first().id,
                members = members,
                purpose = purpose,
            )
        }
    }

    /** "Laundry · Laundry Crew, slice", "Ride · Rapido, slice", "Morning alarms · Clock". */
    fun purposeTitle(purpose: AppCategory, members: List<ObservationEntity>): String {
        // The errand's own app first, even when the payment app was opened before it.
        val apps = (if (purpose in AppPurposes.ERRANDS) members.sortedByDescending { it.appCategory == purpose } else members).map { it.title }.distinct()
        val words = members.joinToString(" ") { (it.title + " " + it.sourceUri).lowercase() }
        val what = when (purpose) {
            AppCategory.SERVICE -> when {
                "laundry" in words || "wash" in words -> "Laundry"
                "vend" in words -> "Vending machine"
                else -> "Service"
            }
            AppCategory.FOOD -> "Food order"
            AppCategory.SHOPPING -> "Shopping"
            AppCategory.RIDE -> "Ride"
            AppCategory.TICKET -> "Tickets"
            AppCategory.PAYMENT -> "Payment"
            AppCategory.NAVIGATION -> "Directions"
            AppCategory.ALARM -> if (members.size > 1) "Morning alarms" else "Alarm"
            AppCategory.CALLS -> "Phone call"
            AppCategory.FITNESS -> "Fitness"
            AppCategory.MEETING -> "Video call"
            AppCategory.SLIDES, AppCategory.DOCS -> "Working on documents"
            else -> "Activity"
        }
        return "$what · ${apps.take(3).joinToString(", ")}${if (apps.size > 3) " +${apps.size - 3}" else ""}"
    }

    /** Background app use, as "Phone use" rows split where the phone was put down for a while. */
    private fun phoneUse(apps: List<ObservationEntity>): List<Cluster> = runs(apps, C.PHONE_GAP_MS).map { run ->
        Cluster(
            key = "phone:${run.first().id}",
            kind = Kind.PHONE,
            title = phoneTitle(run),
            start = run.minOf { it.startTime },
            end = run.maxOf { Aligner.end(it) },
            placeId = null,
            anchorId = run.first().id,
            members = run,
        )
    }

    /** "Phone use · Instagram, WhatsApp +3": the apps that took the most time first. */
    fun phoneTitle(run: List<ObservationEntity>): String {
        val names = run.groupBy { it.title }.mapValues { (_, v) -> v.sumOf { Aligner.end(it) - it.startTime } }
            .entries.sortedWith(compareByDescending<Map.Entry<String, Long>> { it.value }.thenBy { it.key }).map { it.key }
        return "Phone use · ${names.take(2).joinToString(", ")}${if (names.size > 2) " +${names.size - 2}" else ""}"
    }

    /** Items split wherever the gap after the previous one is longer than [gap]. */
    private fun runs(items: List<ObservationEntity>, gap: Long): List<List<ObservationEntity>> {
        val out = mutableListOf<MutableList<ObservationEntity>>()
        for (o in items.sortedWith(compareBy({ it.startTime }, { it.id }))) {
            val last = out.lastOrNull()
            if (last != null && o.startTime - last.maxOf { Aligner.end(it) } <= gap) last += o else out += mutableListOf(o)
        }
        return out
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
     * and for a calendar slot only slides/documents/meeting apps do. For a stretch of phone use, it all counts.
     */
    fun counts(kind: Clusterer.Kind, o: ObservationEntity): Boolean = when {
        o.source != Source.APP_USAGE -> true
        kind == Clusterer.Kind.ACTIVITY || kind == Clusterer.Kind.PURPOSE || kind == Clusterer.Kind.PHONE -> true
        kind == Clusterer.Kind.CALENDAR -> o.appCategory in SLOT_APPS
        else -> false
    }

    /** Apps that are evidence of taking part in a calendar slot: presenting, notes, joining online. */
    private val SLOT_APPS = setOf(AppCategory.SLIDES, AppCategory.DOCS, AppCategory.MEETING)

    /** The kind of a stored event, recovered from its id and evidence (the UI scores with the same rule). */
    fun kindOf(eventId: String, title: String, start: Long, evidence: List<ObservationEntity>): Clusterer.Kind = when {
        eventId.startsWith("EV:stay:") -> Clusterer.Kind.STAY
        eventId.startsWith("EV:purpose:") -> Clusterer.Kind.PURPOSE
        eventId.startsWith("EV:phone:") -> Clusterer.Kind.PHONE
        evidence.any { it.source == Source.CALENDAR && it.startTime == start && title.endsWith(it.title) } -> Clusterer.Kind.CALENDAR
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
