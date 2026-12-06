package com.lifecache.app.engine

import com.lifecache.app.data.db.AppCategory
import com.lifecache.app.data.db.ContradictionEntity
import com.lifecache.app.data.db.ContradictionResolutionEntity
import com.lifecache.app.data.db.Dataset
import com.lifecache.app.data.db.EdgeEntity
import com.lifecache.app.data.db.EdgeType
import com.lifecache.app.data.db.EventEntity
import com.lifecache.app.data.db.InferenceEntity
import com.lifecache.app.data.db.KnownPlaceEntity
import com.lifecache.app.data.db.ObservationEntity
import com.lifecache.app.data.db.Source
import java.time.ZoneId

/** Everything the engine generates for one (dataset, dayKey). Replaced as a unit on rebuild. */
data class DayGraph(
    val events: List<EventEntity>,
    val inferences: List<InferenceEntity>,
    val contradictions: List<ContradictionEntity>,
    val edges: List<EdgeEntity>,
)

/**
 * Runs the whole engine for one day: align → cluster → infer → contradictions → score → graph.
 * Deterministic: the same observations, places and resolutions always give the same rows and ids.
 */
object Reconstructor {
    /** Bump when the engine's output changes, so the app rebuilds every stored day once. */
    const val VERSION = 5

    fun eventId(clusterKey: String) = "EV:$clusterKey"

    fun buildDay(
        dataset: Dataset,
        dayKey: String,
        observations: List<ObservationEntity>,
        places: List<KnownPlaceEntity>,
        resolutions: List<ContradictionResolutionEntity>,
        zone: ZoneId,
    ): DayGraph {
        // Every app gets its purpose from the shared resolver (rows saved before the map existed
        // included), and system screens are dropped: they aren't something the user was doing.
        val obs = observations.filter { it.dataset == dataset && it.dayKey == dayKey && !Facts.isCanceled(it) && !Calendars.isNotAnEvent(it) }
            .map(AppPurposes::resolve)
            .filter { it.appCategory != AppCategory.SYSTEM }
        if (obs.isEmpty()) return DayGraph(emptyList(), emptyList(), emptyList(), emptyList())
        val placeMap = places.filter { it.dataset == dataset }.associateBy { it.id }
        val clusters = Clusterer.cluster(obs, placeMap, zone)
        val facts = DayFacts(obs, clusters, placeMap, Clock(zone))
        val inferences = InferenceRules.all(facts)
        val contradictions = ContradictionRules.all(facts)
        val trusted = resolutions.filter { it.dataset == dataset }.associate { it.key to it.trustedObservationId }
        return GraphBuilder.build(dataset, dayKey, clusters, inferences, contradictions, trusted, obs.associateBy { it.id })
    }
}

/** D3.7: turns clusters and rule output into stored rows and typed edges (GUIDE §8). */
object GraphBuilder {
    fun build(
        dataset: Dataset,
        dayKey: String,
        clusters: List<Clusterer.Cluster>,
        inferences: List<InferenceDraft>,
        contradictions: List<ContradictionDraft>,
        trusted: Map<String, String>,
        byId: Map<String, ObservationEntity>,
    ): DayGraph {
        val edges = mutableListOf<EdgeEntity>()
        fun edge(from: String, to: String, type: EdgeType) { edges += EdgeEntity(dataset, dayKey, from, to, type) }

        val events = clusters.map { c ->
            val id = Reconstructor.eventId(c.key)
            val mine = contradictions.filter { penalised(it).contains(c.key) }
            val unresolved = mine.count { it.key !in trusted }
            var placeId = c.placeId
            var confidence = Scorer.scoreEvent(c.kind, c.members, unresolved).confidence
            for (k in mine) {
                val pick = trusted[k.key]?.let(byId::get) ?: continue
                if (pick.source == Source.CALENDAR) continue
                when (k.kind) {
                    // You said the photo/stay is right: the event happened there instead.
                    ContradictionRules.VENUE_MISMATCH -> pick.placeId?.let { placeId = it }
                    // You said you were elsewhere: the calendar event didn't happen.
                    ContradictionRules.GHOST_EVENT -> confidence = EngineConfig.MIN_CONFIDENCE
                }
            }
            c.members.forEach { edge(it.id, id, EdgeType.SUPPORTS) }
            EventEntity(id, dataset, dayKey, c.title, c.start, c.end, placeId, confidence)
        }
        events.zipWithNext().forEach { (a, b) -> edge(a.id, b.id, EdgeType.FOLLOWED_BY) }

        val inferenceRows = inferences.map { d ->
            val id = "INF:${d.ruleId}:" + Facts.shortHash(d.sourceIds.sorted().joinToString(",") + "@" + d.start)
            d.sourceIds.forEach { edge(id, it, EdgeType.DERIVED_FROM) }
            d.clusterKey?.let { edge(id, Reconstructor.eventId(it), EdgeType.DURING) }
            InferenceEntity(id, dataset, dayKey, d.kind, d.start, d.end, d.ruleId, d.explanation, d.confidence)
        }

        val contradictionRows = contradictions.distinctBy { it.key }.map { d ->
            val id = "CON:${d.key}"
            d.observationIds.forEach { edge(id, it, EdgeType.CONTRADICTS) }
            d.clusterKeys.forEach { edge(id, Reconstructor.eventId(it), EdgeType.DURING) }
            ContradictionEntity(id, dataset, dayKey, d.key, d.kind, d.explanation)
        }

        return DayGraph(events, inferenceRows, contradictionRows, edges.distinct())
    }

    /**
     * Which events lose confidence. A calendar-place conflict counts against the calendar event
     * only; the stay that disagrees is still solid evidence of its own visit.
     */
    fun penalised(d: ContradictionDraft): List<String> = when (d.kind) {
        ContradictionRules.VENUE_MISMATCH, ContradictionRules.GHOST_EVENT -> d.clusterKeys.take(1)
        else -> d.clusterKeys
    }
}
