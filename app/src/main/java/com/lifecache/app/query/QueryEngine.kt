package com.lifecache.app.query

import com.lifecache.app.data.db.ContradictionEntity
import com.lifecache.app.data.db.EdgeEntity
import com.lifecache.app.data.db.EdgeType
import com.lifecache.app.data.db.EventEntity
import com.lifecache.app.data.db.InferenceEntity
import com.lifecache.app.data.db.ObservationEntity
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** One day of the engine's output, as the query layer reads it. */
data class DayData(
    val dayKey: String,
    val events: List<EventEntity>,
    val inferences: List<InferenceEntity>,
    val contradictions: List<ContradictionEntity>,
    val edges: List<EdgeEntity>,
    val observations: List<ObservationEntity>,
    val placeLabels: Map<String, String>,
) {
    private val byId = observations.associateBy { it.id }
    fun evidenceOf(eventId: String): List<ObservationEntity> =
        edges.filter { it.toId == eventId && it.type == EdgeType.SUPPORTS }.mapNotNull { byId[it.fromId] }
    fun during(eventId: String): Set<String> =
        edges.filter { it.toId == eventId && it.type == EdgeType.DURING }.map { it.fromId }.toSet()
    fun sourcesOf(id: String): List<ObservationEntity> =
        edges.filter { it.fromId == id && (it.type == EdgeType.DERIVED_FROM || it.type == EdgeType.CONTRADICTS) }.mapNotNull { byId[it.toId] }
}

/** What the question was understood as. */
data class Interpretation(val dates: DateQuery?, val keywords: List<String>)

data class Answer(
    val question: String,
    val interpretation: Interpretation,
    /** Best match first. Empty when nothing fits. */
    val events: List<EventEntity>,
    /** The day(s) searched, newest first. */
    val dayKeys: List<String>,
    val narrative: Narrative?,
) {
    val found: Boolean get() = narrative != null
}

/**
 * D4.4 Ask: question → dates (DateParser) + keywords → engine events → template narrative.
 * Pure: the repository loads the candidate days (by date, or by an FTS keyword search when the
 * question has no date) and passes them in.
 */
object QueryEngine {
    private val STOP = setOf(
        "what", "whats", "happened", "happen", "did", "do", "does", "i", "me", "my", "mine", "was", "were", "am", "is", "are",
        "a", "an", "the", "at", "on", "in", "of", "to", "for", "during", "when", "where", "who", "how", "long", "much",
        "show", "tell", "about", "with", "and", "or", "there", "go", "went", "it", "that", "this", "any", "all", "day",
        "time", "you", "your", "we", "our", "can", "could", "please", "from", "after", "before", "around", "get", "got",
        "have", "had", "been", "be", "spend", "spent", "really", "actually", "attend", "attended", "doing", "today",
        "yesterday", "last", "week",
    )

    fun interpret(question: String, today: LocalDate): Interpretation {
        val dates = DateParser.parse(question, today)
        val consumed = dates?.consumed.orEmpty()
        val keywords = DateParser.tokens(question)
            .filter { it !in consumed && it !in STOP && it.length >= 3 && it.toIntOrNull() == null }
            .distinct()
        return Interpretation(dates, keywords)
    }

    fun answer(question: String, today: LocalDate, days: List<DayData>, zone: ZoneId): Answer {
        val interp = interpret(question, today)
        val wanted = interp.dates?.days?.map { it.toString() }?.toSet()
        val candidates = days.filter { wanted == null || it.dayKey in wanted }.sortedByDescending { it.dayKey }
        val dayKeys = candidates.map { it.dayKey }

        fun inPart(d: DayData, e: EventEntity): Boolean {
            val part = interp.dates?.part ?: return true
            val date = LocalDate.parse(d.dayKey)
            val from = date.atTime(part.from).atZone(zone).toInstant().toEpochMilli()
            val to = if (part == DayPart.NIGHT) date.plusDays(1).atTime(5, 0).atZone(zone).toInstant().toEpochMilli()
            else date.atTime(part.to).atZone(zone).toInstant().toEpochMilli()
            return e.end > from && e.start < to
        }

        // Keyword matches, scored per event.
        val scored = candidates.flatMap { d ->
            d.events.filter { inPart(d, it) }.map { e -> Triple(d, e, score(d, e, interp.keywords)) }
        }.filter { it.third > 0 }
            .sortedWith(compareByDescending<Triple<DayData, EventEntity, Int>> { it.third }.thenByDescending { it.second.confidence }.thenByDescending { it.second.start })

        if (scored.isNotEmpty()) {
            val (day, best, _) = scored.first()
            return Answer(question, interp, scored.map { it.second }, dayKeys, TemplateNarrator.event(day, best, zone))
        }
        // A date but no keyword match: tell the whole day (or part of it).
        if (interp.dates != null) {
            val day = candidates.firstOrNull { d -> d.events.any { inPart(d, it) } }
            if (day != null) {
                val events = day.events.filter { inPart(day, it) }
                return Answer(question, interp, events, dayKeys, TemplateNarrator.day(day, events, interp.dates.part, zone))
            }
        }
        return Answer(question, interp, emptyList(), dayKeys, null)
    }

    /**
     * Title words count most, then the place and the evidence's own words. Prefix match so
     * "present" finds "presentation" and "record" finds "Recording".
     */
    fun score(d: DayData, e: EventEntity, keywords: List<String>): Int {
        if (keywords.isEmpty()) return 0
        val title = DateParser.tokens(e.title)
        val place = e.placeId?.let { d.placeLabels[it] }?.let(DateParser::tokens).orEmpty()
        val ev = d.evidenceOf(e.id)
        val evidence = ev.flatMap { o ->
            DateParser.tokens(listOfNotNull(o.title, o.text, o.appCategory?.name, o.placeId?.let { d.placeLabels[it] }).joinToString(" "))
        }
        return keywords.sumOf { k ->
            val points: Int = when {
                title.any { matches(it, k) } -> 3
                place.any { matches(it, k) } -> 2
                evidence.any { matches(it, k) } -> 1
                else -> 0
            }
            points
        }
    }

    /** Same word, one a prefix of the other ("record"/"recording"), or the same 6-letter stem ("presenting"/"presentation"). */
    fun matches(word: String, key: String): Boolean {
        if (word == key) return true
        if (minOf(word.length, key.length) >= 4 && (word.startsWith(key) || key.startsWith(word))) return true
        return word.commonPrefixWith(key).length >= 6
    }

    fun localDate(millis: Long, zone: ZoneId): LocalDate = Instant.ofEpochMilli(millis).atZone(zone).toLocalDate()
}
