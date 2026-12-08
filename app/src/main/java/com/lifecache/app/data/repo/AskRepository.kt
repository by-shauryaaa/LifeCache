package com.lifecache.app.data.repo

import com.lifecache.app.data.db.ContradictionEntity
import com.lifecache.app.data.db.Dataset
import com.lifecache.app.data.db.EdgeType
import com.lifecache.app.data.db.EventEntity
import com.lifecache.app.data.db.InferenceEntity
import com.lifecache.app.data.db.LifeCacheDatabase
import com.lifecache.app.data.db.ObservationEntity
import com.lifecache.app.query.Answer
import com.lifecache.app.query.DayData
import com.lifecache.app.query.QueryEngine
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.Locale

/**
 * Ask (D4.2, D4.4) and "Why?" (D4.5). Everything reads the active dataset only, so demo mode
 * can never surface real data (GUIDE §6 #16).
 */
class AskRepository(private val db: LifeCacheDatabase, private val settings: AppSettings) {
    private val dataset get() = settings.datasetFor(settings.demoMode.value)

    /**
     * A question with a date loads those days. Without one, Room FTS4 finds the days whose
     * evidence matches the keywords (newest first). The engine's output for those days then
     * goes to [QueryEngine].
     */
    suspend fun ask(question: String, today: LocalDate = LocalDate.now(), zone: ZoneId = ZoneId.systemDefault()): Answer {
        val ds = dataset
        val interp = QueryEngine.interpret(question, today)
        val dayKeys = when {
            interp.dates != null -> interp.dates.days.map { it.toString() }
            interp.keywords.isNotEmpty() -> {
                val terms = interp.keywords.map { k -> k.filter(Char::isLetterOrDigit) }.filter { it.length >= 3 }
                if (terms.isEmpty()) emptyList()
                else {
                    val ids = db.observationFtsDao().search(ds.name, terms.joinToString(" OR ") { "$it*" })
                    // The engine's own names ("Tickets", "Ride") aren't words in the evidence, so look in events too.
                    val named = terms.flatMap { db.graphDao().dayKeysTitled(ds, it.removeSuffix("s")) }
                    (ids.chunked(500).flatMap { db.observationDao().dayKeysOf(it) } + named)
                        .distinct().filter { it <= today.toString() }.sortedDescending().take(MAX_SEARCH_DAYS)
                }
            }
            else -> emptyList()
        }
        val labels = db.knownPlaceDao().all(ds).associate { it.id to it.label }
        val days = dayKeys.filter { it <= today.toString() }.map { day(ds, it, labels) }
        return QueryEngine.answer(question, today, days, zone)
    }

    /** Four questions that this data can answer. */
    suspend fun suggestions(today: LocalDate = LocalDate.now()): List<String> {
        val ds = dataset
        if (ds == Dataset.DEMO) return DEMO_QUESTIONS
        val known = db.observationDao().dayKeys(ds).filter { it in today.minusDays(7).toString()..today.minusDays(1).toString() }
        val days = known.sortedDescending().map { LocalDate.parse(it) }.map { d ->
            if (d == today.minusDays(1)) "What did I do yesterday?"
            else "What did I do last ${d.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.ENGLISH)}?"
        }
        val things = THINGS.filter { (word, _) -> db.graphDao().dayKeysTitled(ds, word).any { it <= today.toString() } }.map { it.second }
        // One about a day, then one about a thing, and so on.
        return (0..3).flatMap { listOfNotNull(days.getOrNull(it), things.getOrNull(it)) }.take(4)
    }

    private suspend fun day(ds: Dataset, key: String, labels: Map<String, String>) = DayData(
        dayKey = key,
        // Upcoming calendar entries haven't happened, so they can't be an answer.
        events = db.graphDao().events(ds, key).filter { it.start <= System.currentTimeMillis() },
        inferences = db.graphDao().inferences(ds, key),
        contradictions = db.graphDao().contradictions(ds, key),
        edges = db.graphDao().edges(ds, key),
        observations = db.observationDao().day(ds, key),
        placeLabels = labels,
    )

    /** What one item is and where it came from or went into: the provenance chain. */
    suspend fun why(id: String): WhyItem? {
        val edges = db.graphDao().edgesOf(id)
        val outgoing = edges.filter { it.fromId == id }
        val incoming = edges.filter { it.toId == id }
        db.graphDao().inference(id)?.let { inf ->
            val labels = db.knownPlaceDao().all(inf.dataset).associate { it.id to it.label }
            val sources = db.observationDao().byIds(outgoing.filter { it.type == EdgeType.DERIVED_FROM }.map { it.toId })
            val event = outgoing.firstOrNull { it.type == EdgeType.DURING }?.let { db.graphDao().eventsByIds(listOf(it.toId)).firstOrNull() }
            return WhyItem.Inferred(inf, sources.sortedBy { it.startTime }, event, labels)
        }
        db.graphDao().contradiction(id)?.let { con ->
            val labels = db.knownPlaceDao().all(con.dataset).associate { it.id to it.label }
            val sides = db.observationDao().byIds(outgoing.filter { it.type == EdgeType.CONTRADICTS }.map { it.toId })
            return WhyItem.Conflict(con, sides, labels)
        }
        val obs = db.observationDao().byId(id) ?: return null
        val labels = db.knownPlaceDao().all(obs.dataset).associate { it.id to it.label }
        val events = db.graphDao().eventsByIds(outgoing.filter { it.type == EdgeType.SUPPORTS }.map { it.toId })
        val inferences = db.graphDao().inferencesByIds(incoming.filter { it.type == EdgeType.DERIVED_FROM }.map { it.fromId })
        val conflicts = incoming.filter { it.type == EdgeType.CONTRADICTS }.mapNotNull { db.graphDao().contradiction(it.fromId) }
        return WhyItem.Evidence(obs, events, inferences, conflicts, labels)
    }

    internal companion object {
        /** A keyword search looks at most this many matching days. */
        const val MAX_SEARCH_DAYS = 14

        val DEMO_QUESTIONS = listOf(
            "What happened in my presentation last Thursday?",
            "Did I attend the lab session?",
            "When did I buy a ticket?",
            "What did I do last Saturday?",
            "When was the birthday dinner?",
            "When did I do laundry?",
        )

        /** A word in an event's name, and the question it answers. */
        val THINGS = listOf(
            "ticket" to "When did I buy a ticket?",
            "laundry" to "When did I do laundry?",
            "class" to "When was my last class?",
            "food" to "When did I order food?",
            "ride" to "When did I take a ride?",
            "shopping" to "When did I go shopping?",
        )
    }
}

sealed interface WhyItem {
    val placeLabels: Map<String, String>

    data class Evidence(
        val obs: ObservationEntity,
        val usedInEvents: List<EventEntity>,
        val usedInInferences: List<InferenceEntity>,
        val conflicts: List<ContradictionEntity>,
        override val placeLabels: Map<String, String>,
    ) : WhyItem

    data class Inferred(
        val inference: InferenceEntity,
        val sources: List<ObservationEntity>,
        val event: EventEntity?,
        override val placeLabels: Map<String, String>,
    ) : WhyItem

    data class Conflict(
        val contradiction: ContradictionEntity,
        val sides: List<ObservationEntity>,
        override val placeLabels: Map<String, String>,
    ) : WhyItem
}
