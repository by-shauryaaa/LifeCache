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
import com.lifecache.app.data.db.Source
import com.lifecache.app.data.db.SourceCount
import com.lifecache.app.engine.Scorer
import com.lifecache.app.ingest.MediaStoreIngestor
import com.lifecache.app.ingest.location.Fix
import com.lifecache.app.ingest.location.LocationIngestor
import com.lifecache.app.ingest.location.StayPoints
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map

/** What the screens read. Everything follows the active dataset (Demo mode on/off). */
@OptIn(ExperimentalCoroutinesApi::class)
class TimelineRepository(
    private val db: LifeCacheDatabase,
    private val settings: AppSettings,
) {
    val activeDataset: Flow<Dataset> = settings.demoMode.map { settings.datasetFor(it) }

    /**
     * Days up to today. The calendar is read a week ahead so edits are caught, but something
     * that hasn't happened yet is not evidence and never shows as a day.
     */
    val days: Flow<List<DaySummary>> =
        activeDataset.flatMapLatest { db.observationDao().observeDaySummaries(it) }
            .map { l -> LocalDate.now().toString().let { today -> l.filter { it.dayKey <= today } } }

    suspend fun observation(id: String): ObservationEntity? = db.observationDao().byId(id)

    val sourceCounts: Flow<List<SourceCount>> =
        activeDataset.flatMapLatest { db.observationDao().observeCounts(it) }

    val places: Flow<List<KnownPlaceEntity>> =
        activeDataset.flatMapLatest { db.knownPlaceDao().observeAll(it) }

    /** Pictures for a range, best first ([bestImages]): the month view's collage. */
    fun photos(from: String, to: String, limit: Int = 8): Flow<List<ObservationEntity>> =
        images(from, to).map { bestImages(it).take(limit) }

    /** The one picture that stands for each day, by day key. A day with any picture has one. */
    fun firstPhotos(from: String, to: String): Flow<Map<String, ObservationEntity>> =
        images(from, to).map { all -> all.groupBy { it.dayKey }.mapValues { (_, day) -> bestImages(day).first() } }

    private fun images(from: String, to: String): Flow<List<ObservationEntity>> =
        activeDataset.flatMapLatest { db.observationDao().observeImages(it, from, to) }

    /** The conflicts the user can still settle (two sources, one event), newest first. */
    val openConflicts: Flow<List<OpenConflict>> = activeDataset.flatMapLatest { ds ->
        db.graphDao().observeUnresolved(ds, LocalDate.now().toString()).map { all -> all.mapNotNull { open(it) } }
    }

    private suspend fun open(c: ContradictionEntity): OpenConflict? {
        val edges = db.graphDao().edgesOf(c.id).filter { it.fromId == c.id }
        val event = edges.firstOrNull { it.type == EdgeType.DURING }?.let { db.graphDao().eventsByIds(listOf(it.toId)).firstOrNull() } ?: return null
        val sides = db.observationDao().byIds(edges.filter { it.type == EdgeType.CONTRADICTS }.map { it.toId })
        val calendar = sides.firstOrNull { it.source == Source.CALENDAR }
        val others = sides.filter { it.source != Source.CALENDAR }
        val other = others.firstOrNull { it.source == Source.PHOTO } ?: others.firstOrNull { it.source == Source.LOCATION } ?: others.firstOrNull()
        val picks = if (calendar != null) listOfNotNull(calendar, other) else sides.take(2)
        return if (picks.size == 2) OpenConflict(c, event, picks) else null
    }

    /** Where you are right now: from the tracker's raw fixes, or the demo's latest place. Null when that's too old. */
    val currentPlace: Flow<CurrentPlace?> = settings.demoMode.flatMapLatest { demo -> if (demo) demoPlace else trackedPlace }

    private val demoPlace: Flow<CurrentPlace?> get() = combine(db.observationDao().observeLastStay(Dataset.DEMO), places) { stay, known ->
        if (stay == null || System.currentTimeMillis() - (stay.endTime ?: stay.startTime) > DEMO_FRESH_MS) return@combine null
        CurrentPlace(known.firstOrNull { it.id == stay.placeId }?.label, stay.startTime)
    }

    private val trackedPlace: Flow<CurrentPlace?> get() = combine(db.locationSampleDao().observeLatest(), places) { latest, known ->
        val now = System.currentTimeMillis()
        if (latest == null || now - latest > FRESH_MS) return@combine null
        val fixes = db.locationSampleDao().between(now - CURRENT_LOOKBACK_MS, now + 1).map { Fix(it.time, it.lat, it.lng, it.accuracyM) }
        // A stay that ended a few fixes ago means the phone has moved on since.
        val stay = StayPoints.detect(fixes).lastOrNull()?.takeIf { latest - it.end <= MOVED_ON_MS } ?: return@combine null
        CurrentPlace(LocationIngestor.snap(stay.lat, stay.lng, known)?.label, stay.start)
    }.flowOn(Dispatchers.Default)

    private companion object {
        const val FRESH_MS = 30 * 60_000L
        const val DEMO_FRESH_MS = 60 * 60_000L
        const val MOVED_ON_MS = 10 * 60_000L
        const val CURRENT_LOOKBACK_MS = 24 * 3_600_000L
    }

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
        val now = System.currentTimeMillis()
        DayView(ds, events.filter { it.start <= now }, inferences.filter { it.start <= now }, contradictions, edges, observations.filter { it.startTime <= now })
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

/** A conflict still to settle, with the two observations that disagree. */
data class OpenConflict(val contradiction: ContradictionEntity, val event: EventEntity, val sides: List<ObservationEntity>)

/** Where you are now. [label] is null at a place you haven't named. */
data class CurrentPlace(val label: String?, val since: Long)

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

/** Pictures best first: your own photos, then images sent in chats, then received images, then screenshots; newest first within each. */
fun bestImages(observations: List<ObservationEntity>): List<ObservationEntity> = observations
    .filter { it.source == Source.PHOTO || it.source == Source.SCREENSHOT }
    .sortedWith(
        compareBy<ObservationEntity> {
            when {
                it.source == Source.SCREENSHOT -> 3
                it.text == MediaStoreIngestor.RECEIVED_TEXT -> 2
                it.text == MediaStoreIngestor.SENT_TEXT -> 1
                else -> 0
            }
        }.thenByDescending { it.startTime },
    )
