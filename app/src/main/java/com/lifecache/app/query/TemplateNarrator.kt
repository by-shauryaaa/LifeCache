package com.lifecache.app.query

import com.lifecache.app.data.db.AppCategory
import com.lifecache.app.data.db.EventEntity
import com.lifecache.app.data.db.InferenceEntity
import com.lifecache.app.data.db.ObservationEntity
import com.lifecache.app.data.db.Source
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

        val evidence = scope.flatMap { day.evidenceOf(it.id) }.distinctBy { it.id }.sortedBy { it.startTime }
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
        rest.filterNot(::isEveryday).forEach { o ->
            lines += Line(o.startTime, describe(o, day, t), LineKind.EVIDENCE, listOf(o.id), end = o.endTime)
        }
        lines += phoneUse(rest.filter(::isEveryday))
        inferences.forEach { inf ->
            val at = if (inf.kind == InferenceRules.SHARED_DOCUMENT) day.sourcesOf(inf.id).maxOfOrNull { it.startTime } ?: inf.start else inf.start
            lines += Line(at, firstSentence(inf.explanation), LineKind.INFERENCE, listOf(inf.id), inf.confidence, inf.end)
        }
        val notes = conflicts.map { Line(event.start, it.explanation, LineKind.CONFLICT, listOf(it.id)) }

        val place = event.placeId?.let { day.placeLabels[it] }
        val summary = buildString {
            append("${Scorer.label(event.confidence)} confidence (${"%.2f".format(event.confidence)})")
            if (place != null) append(" · $place")
            append(" · ${evidence.size} pieces of evidence, ${inferences.size} inferred")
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

    /** A whole day (or part of it): its events, plus travel between them. */
    fun day(day: DayData, events: List<EventEntity>, part: DayPart?, zone: ZoneId): Narrative {
        val t = { m: Long -> timeFmt.format(Instant.ofEpochMilli(m).atZone(zone)) }
        val lines = events.sortedBy { it.start }.map { e ->
            val where = e.placeId?.let { day.placeLabels[it] }?.takeIf { !e.title.contains(it) }
            Line(e.start, e.title + (where?.let { " · $it" } ?: ""), LineKind.EVENT, listOf(e.id), e.confidence, e.end)
        } + day.inferences
            .filter { it.kind == InferenceRules.TRAVEL && events.any { e -> it.start < e.end + CONTEXT_GAP_MS && it.end > e.start - CONTEXT_GAP_MS } }
            .map { Line(it.start, firstSentence(it.explanation), LineKind.INFERENCE, listOf(it.id), it.confidence, it.end) }
        val conflicts = day.contradictions.filter { c -> events.any { c.id in day.during(it.id) } }
        val first = events.minOfOrNull { it.start }
        val last = events.maxOfOrNull { it.end }
        return Narrative(
            headline = dayFmt.format(LocalDate.parse(day.dayKey)) + (part?.let { " · ${it.label}" } ?: ""),
            summary = "${events.size} event${if (events.size == 1) "" else "s"}" +
                (if (first != null && last != null) " · ${t(first)}–${t(last)}" else "") +
                (if (conflicts.isNotEmpty()) " · ${conflicts.size} conflict${if (conflicts.size > 1) "s" else ""}" else ""),
            notes = conflicts.map { Line(it.let { c -> events.first { e -> c.id in day.during(e.id) }.start }, it.explanation, LineKind.CONFLICT, listOf(it.id)) },
            lines = lines.sortedWith(compareBy<Line> { it.time }.thenBy { it.kind.ordinal }),
            eventId = null,
        )
    }

    private val CHAT = setOf(AppCategory.MESSAGING, AppCategory.MAIL)

    private fun isStay(e: EventEntity) = e.id.startsWith("EV:stay:")

    /** App use that is not slides/documents: told as runs, not one line per app switch. */
    private fun isEveryday(o: ObservationEntity) =
        o.source == Source.APP_USAGE && o.appCategory != AppCategory.SLIDES && o.appCategory != AppCategory.DOCS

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
                ((place ?: o.text)?.let { " at $it" } ?: "")
            Source.APP_USAGE -> when (o.appCategory) {
                AppCategory.SLIDES -> "Opened ${o.title} (slides)" + (o.endTime?.let { ", open until ${t(it)}" } ?: "")
                AppCategory.DOCS -> "Opened ${o.title} (documents)" + (o.endTime?.let { ", open until ${t(it)}" } ?: "")
                AppCategory.MESSAGING, AppCategory.MAIL -> "Opened ${o.title}" + (minutes?.let { " for $it min" } ?: "")
                else -> "Used ${o.title}" + (minutes?.let { " for $it min" } ?: "")
            }
            Source.AUDIO -> "Recorded audio" + (minutes?.let { ", $it min" } ?: "")
            Source.PHOTO -> if (o.text?.contains("received image", ignoreCase = true) == true) "Received an image in a chat"
                else "Took a photo (${o.title})" + (place?.let { " at $it" } ?: "")
            Source.SCREENSHOT -> "Took a screenshot"
            Source.MESSAGE -> "Message: ${o.title}"
            Source.LOCATION -> "At ${place ?: "an unnamed place"}"
        }
    }

    private fun firstSentence(s: String): String = s.substringBefore(". ").trimEnd('.')
}
