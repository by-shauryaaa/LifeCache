package com.lifecache.app.data.repo

import com.lifecache.app.data.db.ContradictionEntity
import com.lifecache.app.data.db.Dataset
import com.lifecache.app.data.db.DaySummary
import com.lifecache.app.data.db.EdgeEntity
import com.lifecache.app.data.db.EdgeType
import com.lifecache.app.data.db.EventEntity
import com.lifecache.app.data.db.InferenceEntity
import com.lifecache.app.data.db.KnownPlaceEntity
import com.lifecache.app.data.db.LifeCacheDatabase
import com.lifecache.app.data.db.ObservationEntity
import com.lifecache.app.data.db.SourceCount
import com.lifecache.app.engine.Scorer
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

/** What the screens read. Everything follows the active dataset (Demo mode on/off). */
@OptIn(ExperimentalCoroutinesApi::class)
class TimelineRepository(
    private val db: LifeCacheDatabase,
    private val settings: AppSettings,
) {
    val activeDataset: Flow<Dataset> = settings.demoMode.map { settings.datasetFor(it) }

    val days: Flow<List<DaySummary>> =
        activeDataset.flatMapLatest { db.observationDao().observeDaySummaries(it) }

    suspend fun observation(id: String): ObservationEntity? = db.observationDao().byId(id)

    val sourceCounts: Flow<List<SourceCount>> =
        activeDataset.flatMapLatest { db.observationDao().observeCounts(it) }

    val places: Flow<List<KnownPlaceEntity>> =
        activeDataset.flatMapLatest { db.knownPlaceDao().observeAll(it) }

    /** Month view: up to [limit] photos of the range, newest first. */
    fun photos(from: String, to: String, limit: Int = 8): Flow<List<ObservationEntity>> =
        activeDataset.flatMapLatest { db.observationDao().observePhotos(it, from, to, limit) }

    /** Month view: each day's first photo, by day key. */
    fun firstPhotos(from: String, to: String): Flow<Map<String, ObservationEntity>> =
        activeDataset.flatMapLatest { ds -> db.observationDao().observeFirstPhotos(ds, from, to).map { l -> l.associateBy { it.dayKey } } }

    fun observationsForDay(dayKey: String): Flow<List<ObservationEntity>> =
        activeDataset.flatMapLatest { db.observationDao().observeDay(it, dayKey) }

    /** Everything the engine built for one day of the active dataset. */
    fun dayGraph(dayKey: String): Flow<DayView> = activeDataset.flatMapLatest { ds -> dayView(ds, dayKey) }

    /** One event with its evidence, inferences, conflicts and score breakdown. Null if it's gone. */
    fun eventDetail(eventId: String): Flow<EventDetail?> =
        db.graphDao().observeEvent(eventId).flatMapLatest { ev ->
            if (ev == null) flowOf(null)
            else combine(
                dayView(ev.dataset, ev.dayKey),
                db.resolutionDao().observeAll(ev.dataset),
                db.knownPlaceDao().observeAll(ev.dataset),
            ) { day, resolutions, places ->
                val event = day.events.firstOrNull { it.id == eventId } ?: ev
                val trusted = resolutions.associate { it.key to it.trustedObservationId }
                val byId = day.observations.associateBy { it.id }
                val evidence = day.supportsOf(eventId).mapNotNull(byId::get).sortedBy { it.startTime }
                val conflicts = day.contradictionsOf(eventId).map { c ->
                    ConflictView(c, day.edges.filter { it.fromId == c.id && it.type == EdgeType.CONTRADICTS }.mapNotNull { byId[it.toId] }, trusted[c.key])
                }
                val inferences = day.inferencesOf(eventId).map { i -> i to day.edges.count { it.fromId == i.id && it.type == EdgeType.DERIVED_FROM } }
                EventDetail(
                    event = event,
                    place = event.placeId?.let { id -> places.firstOrNull { it.id == id }?.label },
                    evidence = evidence,
                    inferences = inferences,
                    conflicts = conflicts,
                    score = Scorer.scoreEvent(Scorer.kindOf(event.id, event.title, event.start, evidence), evidence),
                    placeLabels = places.associate { it.id to it.label },
                    inferenceSources = inferences.associate { (i, _) ->
                        i.id to day.edges.filter { it.fromId == i.id && it.type == EdgeType.DERIVED_FROM }.map { it.toId }
                    },
                )
            }
        }

    private fun dayView(ds: Dataset, dayKey: String): Flow<DayView> = combine(
        db.graphDao().observeEvents(ds, dayKey),
        db.graphDao().observeInferences(ds, dayKey),
        db.graphDao().observeContradictions(ds, dayKey),
        db.graphDao().observeEdges(ds, dayKey),
        db.observationDao().observeDay(ds, dayKey),
    ) { events, inferences, contradictions, edges, observations ->
        DayView(ds, events, inferences, contradictions, edges, observations)
    }
}

/** One day's graph as the screens need it. */
data class DayView(
    val dataset: Dataset,
    val events: List<EventEntity>,
    val inferences: List<InferenceEntity>,
    val contradictions: List<ContradictionEntity>,
    val edges: List<EdgeEntity>,
    val observations: List<ObservationEntity>,
) {
    fun supportsOf(eventId: String) = edges.filter { it.toId == eventId && it.type == EdgeType.SUPPORTS }.map { it.fromId }
    private fun during(eventId: String) = edges.filter { it.toId == eventId && it.type == EdgeType.DURING }.map { it.fromId }.toSet()
    fun inferencesOf(eventId: String) = during(eventId).let { ids -> inferences.filter { it.id in ids } }
    fun contradictionsOf(eventId: String) = during(eventId).let { ids -> contradictions.filter { it.id in ids } }
    /** Inferences not inside any event, e.g. travel between two places. */
    val looseInferences: List<InferenceEntity>
        get() = inferences.filter { i -> edges.none { it.fromId == i.id && it.type == EdgeType.DURING } }
}

data class ConflictView(val contradiction: ContradictionEntity, val sides: List<ObservationEntity>, val trustedId: String?)

data class EventDetail(
    val event: EventEntity,
    val place: String?,
    val evidence: List<ObservationEntity>,
    /** Each inference with how many signals it was derived from. */
    val inferences: List<Pair<InferenceEntity, Int>>,
    val conflicts: List<ConflictView>,
    val score: Scorer.Score,
    val placeLabels: Map<String, String>,
    /** Inference id → the observation ids it was derived from (for the mini-graph). */
    val inferenceSources: Map<String, List<String>>,
)
