package com.lifecache.app.query

import com.lifecache.app.data.db.AppCategory
import com.lifecache.app.data.db.EventEntity
import com.lifecache.app.data.db.InferenceEntity
import com.lifecache.app.data.db.ObservationEntity
import com.lifecache.app.data.db.Source
import com.lifecache.app.engine.AppPurposes
import com.lifecache.app.engine.Calendars
import com.lifecache.app.engine.Clusterer
import com.lifecache.app.engine.InferenceRules
import com.lifecache.app.engine.Scorer
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** What a narrative line is: recorded, inferred, a conflict note, or a whole event (day view). */
enum class LineKind { EVIDENCE, INFERENCE, CONFLICT, EVENT }

/** One sentence of the answer. [refs] are the ids it is built from: tap to see them (principle #2). */
data class Line(
    val time: Long,
    val text: String,
    val kind: LineKind,
    val refs: List<String>,
    val confidence: Double? = null,
    val end: Long? = null,
    /** For a photo/screenshot line: its URI and file name, so the answer can show it. */
    val image: String? = null,
    val imageTitle: String? = null,
)

data class Narrative(
    val headline: String,
    val summary: String,
    /** Conflicts, shown before the timeline. */
    val notes: List<Line>,
    val lines: List<Line>,
    /** The event this tells, or null for a whole-day answer. */
    val eventId: String?,
)

/**
 * D4.3 TemplateNarrator (GUIDE §11): the primary answer, built from the graph in code, instantly.
 * Recorded facts and inferences stay separate lines, each pointing at what it came from.
 */
object TemplateNarrator {
    private val dayFmt = DateTimeFormatter.ofPattern("EEEE, d MMM", Locale.ENGLISH)
    private val timeFmt = DateTimeFormatter.ofPattern("HH:mm")
    private const val CONTEXT_GAP_MS = 5 * 60_000L

    /** One event, with the time at the same place just before and after it ("arrived", "left"). */
    fun event(day: DayData, event: EventEntity, zone: ZoneId): Narrative {
        val t = { m: Long -> timeFmt.format(Instant.ofEpochMilli(m).atZone(zone)) }
        val ordered = day.events.sortedBy { it.start }
        val i = ordered.indexOfFirst { it.id == event.id }
        val before = ordered.getOrNull(i - 1)?.takeIf { isStay(it) && event.start - it.end in 0..CONTEXT_GAP_MS }
        val after = ordered.getOrNull(i + 1)?.takeIf { isStay(it) && it.start - event.end in 0..CONTEXT_GAP_MS }
        val scope = listOfNotNull(before, event, after)

        // Same app purposes as the engine, even for rows saved before the purpose map existed.
        val evidence = scope.flatMap { day.evidenceOf(it.id) }.distinctBy { it.id }.map(AppPurposes::resolve).sortedBy { it.startTime }
        val inferenceIds = scope.flatMap { day.during(it.id) }.toSet()
        val inferences = day.inferences.filter { it.id in inferenceIds }
        val conflicts = day.contradictions.filter { it.id in day.during(event.id) }
        // Chat sessions that explain a "shared a document" inference are told inside that line.
        val toldByInference = inferences.filter { it.kind == InferenceRules.SHARED_DOCUMENT }
            .flatMap { inf -> day.sourcesOf(inf.id).filter { it.source == Source.APP_USAGE && it.appCategory in CHAT } }
            .map { it.id }.toSet()

        val lines = mutableListOf<Line>()
        lines += stayLines(evidence.filter { it.source == Source.LOCATION }, day, t)
        val rest = evidence.filter { it.source != Source.LOCATION && it.id !in toldByInference }
        val (purposefulApps, told) = rest.filterNot { isEveryday(it, zone) }
            .partition { it.source == Source.APP_USAGE && it.appCategory != AppCategory.SLIDES && it.appCategory != AppCategory.DOCS }
        told.forEach { o ->
            val picture = o.source == Source.PHOTO || o.source == Source.SCREENSHOT
            lines += Line(
                o.startTime, describe(o, day, t), LineKind.EVIDENCE, listOf(o.id), end = o.endTime,
                image = o.sourceUri.takeIf { picture }, imageTitle = o.title.takeIf { picture },
            )
        }
        // An app opened several times in one errand is one line: "Opened slice (payments), 3 times until 13:03".
        purposefulApps.groupBy { it.title }.values.forEach { same ->
            val first = same.first()
            val last = same.maxOf { it.endTime ?: it.startTime }
            val text = describe(first, day, t) + if (same.size > 1) ", ${same.size} times until ${t(last)}" else ""
            lines += Line(first.startTime, text, LineKind.EVIDENCE, same.map { it.id }, end = last)
        }
        lines += phoneUse(rest.filter { isEveryday(it, zone) })
        inferences.forEach { inf ->
            val at = if (inf.kind == InferenceRules.SHARED_DOCUMENT) day.sourcesOf(inf.id).maxOfOrNull { it.startTime } ?: inf.start else inf.start
            lines += Line(at, firstSentence(inf.explanation), LineKind.INFERENCE, listOf(inf.id), inf.confidence, inf.end)
        }
        val notes = conflicts.map { Line(event.start, it.explanation, LineKind.CONFLICT, listOf(it.id)) }

        val place = event.placeId?.let { day.placeLabels[it] }
        val summary = buildString {
            append("${Scorer.label(event.confidence)} confidence (${"%.2f".format(event.confidence)})")
            if (place != null) append(" · $place")
            append(" · ${evidence.size} ${if (evidence.size == 1) "piece" else "pieces"} of evidence, ${inferences.size} inferred")
            if (conflicts.isNotEmpty()) append(" · ${conflicts.size} conflict${if (conflicts.size > 1) "s" else ""}")
        }
        return Narrative(
            headline = "${event.title} · ${dayFmt.format(LocalDate.parse(day.dayKey))}, ${t(event.start)}–${t(event.end)}",
            summary = summary,
            notes = notes,
            lines = lines.sortedWith(compareBy<Line> { it.time }.thenBy { it.kind.ordinal }),
            eventId = event.id,
        )
    }

    /**
     * A whole day (or part of it): its events, plus inferences that stand on their own (travel,
     * up late) and the everyday ones (paid, ride, alarms...). Phone-use rows only when long enough
     * to matter, and without a confidence: they are a summary of app use, not a claim.
     */
    fun day(day: DayData, events: List<EventEntity>, part: DayPart?, zone: ZoneId): Narrative {
        val t = { m: Long -> timeFmt.format(Instant.ofEpochMilli(m).atZone(zone)) }
        val shown = events.filter { !Clusterer.isPhoneUse(it.id) || it.end - it.start >= DAY_PHONE_MIN_MS }
        val lines = shown.sortedBy { it.start }.map { e ->
            val where = e.placeId?.let { day.placeLabels[it] }?.takeIf { !e.title.contains(it) }
            val phone = Clusterer.isPhoneUse(e.id)
            Line(e.start, e.title + (where?.let { " · $it" } ?: ""), LineKind.EVENT, listOf(e.id), if (phone) null else e.confidence, e.end)
        } + day.inferences
            .filter { it.kind in DAY_INFERENCES && events.any { e -> it.start < e.end + CONTEXT_GAP_MS && it.end > e.start - CONTEXT_GAP_MS } }
            .map { Line(it.start, firstSentence(it.explanation), LineKind.INFERENCE, listOf(it.id), it.confidence, it.end) }
        val counted = events.filter { !Clusterer.isPhoneUse(it.id) }
        val conflicts = day.contradictions.filter { c -> counted.any { c.id in day.during(it.id) } }
        val first = counted.minOfOrNull { it.start }
        val last = counted.maxOfOrNull { it.end }
        return Narrative(
            headline = dayFmt.format(LocalDate.parse(day.dayKey)) + (part?.let { " · ${it.label}" } ?: ""),
            summary = "${counted.size} event${if (counted.size == 1) "" else "s"}" +
                (if (first != null && last != null) " · ${t(first)}–${t(last)}" else "") +
                (if (conflicts.isNotEmpty()) " · ${conflicts.size} conflict${if (conflicts.size > 1) "s" else ""}" else ""),
            notes = conflicts.map { Line(it.let { c -> counted.first { e -> c.id in day.during(e.id) }.start }, it.explanation, LineKind.CONFLICT, listOf(it.id)) },
            // In a day, an event comes before what was inferred about it.
            lines = lines.sortedWith(compareBy<Line> { it.time }.thenBy { if (it.kind == LineKind.EVENT) 0 else 1 }),
            eventId = null,
        )
    }

    private val CHAT = setOf(AppCategory.MESSAGING, AppCategory.MAIL)

    /** Inferences worth a line in a whole-day answer. */
    private val DAY_INFERENCES = setOf(
        InferenceRules.TRAVEL, InferenceRules.PAID, InferenceRules.RIDE, InferenceRules.ALARMS, InferenceRules.UP_LATE,
    )
    private const val DAY_PHONE_MIN_MS = 15 * 60_000L

    private fun isStay(e: EventEntity) = e.id.startsWith("EV:stay:")

    /** Background app use (not slides/docs, payments, calls...): told as runs, not one line per app switch. */
    private fun isEveryday(o: ObservationEntity, zone: ZoneId) =
        o.source == Source.APP_USAGE && Clusterer.purposeOf(o, zone) == null

    /** "Phone use: WhatsApp, Amazon, Google (18 min)" for each run with gaps under 5 minutes. */
    private fun phoneUse(apps: List<ObservationEntity>): List<Line> {
        val runs = mutableListOf<MutableList<ObservationEntity>>()
        for (o in apps.sortedBy { it.startTime }) {
            val last = runs.lastOrNull()
            if (last != null && o.startTime - (last.maxOf { it.endTime ?: it.startTime }) <= CONTEXT_GAP_MS) last += o else runs += mutableListOf(o)
        }
        return runs.map { run ->
            val end = run.maxOf { it.endTime ?: it.startTime }
            val names = run.groupBy { it.title }.mapValues { (_, v) -> v.sumOf { (it.endTime ?: it.startTime) - it.startTime } }
                .entries.sortedByDescending { it.value }.map { it.key }
            val minutes = ((end - run.first().startTime) / 60_000).coerceAtLeast(1)
            val text = if (run.size == 1) "Used ${names.first()} for $minutes min"
                else "Phone use: ${names.take(3).joinToString(", ")}${if (names.size > 3) " +${names.size - 3}" else ""} ($minutes min)"
            Line(run.first().startTime, text, LineKind.EVIDENCE, run.map { it.id }, end = end)
        }
    }

    /** "Arrived at Campus" at the start of a visit, "Left Campus" at its end; gaps are told by inferences. */
    private fun stayLines(stays: List<ObservationEntity>, day: DayData, t: (Long) -> String): List<Line> {
        val visits = Clusterer.visits(stays)
        return visits.flatMap { v ->
            val where = v.placeId?.let { day.placeLabels[it] } ?: "an unnamed place"
            listOf(
                Line(v.start, "Arrived at $where", LineKind.EVIDENCE, listOf(v.stays.first().id)),
                Line(v.end, "Left $where", LineKind.EVIDENCE, listOf(v.stays.last().id)),
            )
        }
    }

    private fun describe(o: ObservationEntity, day: DayData, t: (Long) -> String): String {
        val place = o.placeId?.let { day.placeLabels[it] }
        val minutes = o.endTime?.let { ((it - o.startTime) / 60_000).coerceAtLeast(1) }
        return when (o.source) {
            Source.CALENDAR -> "Calendar: ${o.title}" + (o.endTime?.let { ", ${t(o.startTime)}–${t(it)}" } ?: "") +
                ((place ?: Calendars.location(o))?.let { " at $it" } ?: "") +
                (Calendars.calendar(o)?.let { " ($it)" } ?: "")
            Source.APP_USAGE -> when (o.appCategory) {
                AppCategory.SLIDES -> "Opened ${o.title} (slides)" + (o.endTime?.let { ", open until ${t(it)}" } ?: "")
                AppCategory.DOCS -> "Opened ${o.title} (documents)" + (o.endTime?.let { ", open until ${t(it)}" } ?: "")
                AppCategory.MESSAGING, AppCategory.MAIL -> "Opened ${o.title}" + (minutes?.let { " for $it min" } ?: "")
                AppCategory.PAYMENT -> "Opened ${o.title} (payments)"
                AppCategory.ALARM -> "Opened ${o.title} (alarm)"
                AppCategory.CALLS -> "Phone app open" + (minutes?.let { " for $it min" } ?: "")
                AppCategory.SERVICE, AppCategory.FOOD, AppCategory.SHOPPING, AppCategory.RIDE, AppCategory.TICKET -> "Opened ${o.title}"
                else -> "Used ${o.title}" + (minutes?.let { " for $it min" } ?: "")
            }
            Source.AUDIO -> "Recorded audio" + (minutes?.let { ", $it min" } ?: "")
            Source.PHOTO -> when {
                o.text?.contains("sent image", ignoreCase = true) == true -> "Sent an image in a chat"
                o.text?.contains("received image", ignoreCase = true) == true -> "Received an image in a chat"
                else -> "Took a photo (${o.title})" + (place?.let { " at $it" } ?: "")
            }
            Source.SCREENSHOT -> "Took a screenshot"
            Source.MESSAGE -> "Message: ${o.title}"
            Source.LOCATION -> "At ${place ?: "an unnamed place"}"
        }
    }

    private fun firstSentence(s: String): String = s.substringBefore(". ").trimEnd('.')
}
