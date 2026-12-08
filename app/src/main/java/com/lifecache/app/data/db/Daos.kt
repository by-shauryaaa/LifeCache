package com.lifecache.app.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

/** Count of observations per source, for the Sources screen. */
data class SourceCount(val source: Source, val count: Int)

/** One day that has data, for the Home screen. */
data class DaySummary(val dayKey: String, val count: Int)

@Dao
interface ObservationDao {
    @Upsert
    suspend fun upsertAll(items: List<ObservationEntity>)

    @Query("SELECT * FROM observation WHERE dataset = :dataset AND dayKey = :dayKey ORDER BY startTime")
    fun observeDay(dataset: Dataset, dayKey: String): Flow<List<ObservationEntity>>

    @Query("SELECT * FROM observation WHERE dataset = :dataset AND dayKey = :dayKey ORDER BY startTime")
    suspend fun day(dataset: Dataset, dayKey: String): List<ObservationEntity>

    @Query("SELECT DISTINCT dayKey FROM observation WHERE dataset = :dataset ORDER BY dayKey DESC")
    fun observeDayKeys(dataset: Dataset): Flow<List<String>>

    @Query("SELECT source, COUNT(*) AS count FROM observation WHERE dataset = :dataset GROUP BY source")
    fun observeCounts(dataset: Dataset): Flow<List<SourceCount>>

    @Query("SELECT * FROM observation WHERE id = :id")
    suspend fun byId(id: String): ObservationEntity?

    @Query("SELECT * FROM observation WHERE id IN (:ids)")
    suspend fun byIds(ids: List<String>): List<ObservationEntity>

    @Query("SELECT dayKey, COUNT(*) AS count FROM observation WHERE dataset = :dataset GROUP BY dayKey ORDER BY dayKey DESC")
    fun observeDaySummaries(dataset: Dataset): Flow<List<DaySummary>>

    /** The latest place in the data. */
    @Query("SELECT * FROM observation WHERE dataset = :dataset AND source = 'LOCATION' ORDER BY startTime DESC LIMIT 1")
    fun observeLastStay(dataset: Dataset): Flow<ObservationEntity?>

    /** Every picture of a date range, oldest first. The month view picks its stamps from these. */
    @Query("SELECT * FROM observation WHERE dataset = :dataset AND source IN ('PHOTO', 'SCREENSHOT') AND dayKey BETWEEN :from AND :to ORDER BY startTime")
    fun observeImages(dataset: Dataset, from: String, to: String): Flow<List<ObservationEntity>>

    @Query("DELETE FROM observation WHERE dataset = :dataset")
    suspend fun deleteDataset(dataset: Dataset)

    @Query("SELECT COUNT(*) FROM observation WHERE dataset = :dataset")
    suspend fun count(dataset: Dataset): Int

    /** IDs of one source's rows in a time range, e.g. stay points about to be recomputed. */
    @Query("SELECT id FROM observation WHERE dataset = :dataset AND source = :source AND startTime >= :from AND startTime < :to")
    suspend fun idsInRange(dataset: Dataset, source: Source, from: Long, to: Long): List<String>

    /** Stay points not inside any named place yet, newest first ("Name this place"). */
    @Query("SELECT * FROM observation WHERE dataset = 'REAL' AND source = 'LOCATION' AND placeId IS NULL ORDER BY startTime DESC LIMIT :limit")
    fun observeUnnamedStays(limit: Int): Flow<List<ObservationEntity>>

    @Query("DELETE FROM observation WHERE id IN (:ids)")
    suspend fun deleteByIds(ids: List<String>)

    /** Every app session, for re-categorising saved rows when the app map changes (GUIDE §22.3). */
    @Query("SELECT * FROM observation WHERE source = 'APP_USAGE'")
    suspend fun appUsage(): List<ObservationEntity>

    @Query("UPDATE observation SET appCategory = :category WHERE id IN (:ids)")
    suspend fun setAppCategory(ids: List<String>, category: AppCategory)

    @Query("SELECT DISTINCT dayKey FROM observation WHERE dataset = :dataset")
    suspend fun dayKeys(dataset: Dataset): List<String>

    @Query("SELECT DISTINCT dayKey FROM observation WHERE id IN (:ids) ORDER BY dayKey DESC")
    suspend fun dayKeysOf(ids: List<String>): List<String>

    /** Days that one source has rows on in a time range: the days a re-read will make dirty. */
    @Query("SELECT DISTINCT dayKey FROM observation WHERE dataset = :dataset AND source = :source AND startTime >= :from AND startTime < :to")
    suspend fun daysInRange(dataset: Dataset, source: Source, from: Long, to: Long): List<String>
}

@Dao
interface ObservationFtsDao {
    @Insert
    suspend fun insertAll(items: List<ObservationFtsEntity>)

    @Query("DELETE FROM observation_fts WHERE dataset = :dataset")
    suspend fun deleteDataset(dataset: String)

    @Query("DELETE FROM observation_fts WHERE obsId IN (:ids)")
    suspend fun deleteByObsIds(ids: List<String>)

    /** Always filtered by dataset, so demo mode can never surface real data. */
    @Query("SELECT obsId FROM observation_fts WHERE observation_fts MATCH :query AND dataset = :dataset")
    suspend fun search(dataset: String, query: String): List<String>
}

@Dao
interface KnownPlaceDao {
    @Upsert
    suspend fun upsertAll(items: List<KnownPlaceEntity>)

    @Query("SELECT * FROM known_place WHERE dataset = :dataset ORDER BY label")
    fun observeAll(dataset: Dataset): Flow<List<KnownPlaceEntity>>

    @Query("SELECT * FROM known_place WHERE dataset = :dataset")
    suspend fun all(dataset: Dataset): List<KnownPlaceEntity>

    @Query("DELETE FROM known_place WHERE dataset = :dataset")
    suspend fun deleteDataset(dataset: Dataset)
}

/** Everything the engine generates for one day. Rebuilt as a unit (GUIDE §10.6). */
@Dao
interface GraphDao {
    /** Days with an event whose title contains [word]. */
    @Query("SELECT DISTINCT dayKey FROM event WHERE dataset = :dataset AND title LIKE '%' || :word || '%'")
    suspend fun dayKeysTitled(dataset: Dataset, word: String): List<String>

    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertEvents(items: List<EventEntity>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertInferences(items: List<InferenceEntity>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertContradictions(items: List<ContradictionEntity>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertEdges(items: List<EdgeEntity>)

    @Query("DELETE FROM event WHERE dataset = :dataset AND dayKey = :dayKey") suspend fun deleteEvents(dataset: Dataset, dayKey: String)
    @Query("DELETE FROM inference WHERE dataset = :dataset AND dayKey = :dayKey") suspend fun deleteInferences(dataset: Dataset, dayKey: String)
    @Query("DELETE FROM contradiction WHERE dataset = :dataset AND dayKey = :dayKey") suspend fun deleteContradictions(dataset: Dataset, dayKey: String)
    @Query("DELETE FROM edge WHERE dataset = :dataset AND dayKey = :dayKey") suspend fun deleteEdges(dataset: Dataset, dayKey: String)

    @Transaction
    suspend fun deleteDay(dataset: Dataset, dayKey: String) {
        deleteEvents(dataset, dayKey)
        deleteInferences(dataset, dayKey)
        deleteContradictions(dataset, dayKey)
        deleteEdges(dataset, dayKey)
    }

    @Query("DELETE FROM event WHERE dataset = :dataset") suspend fun deleteAllEvents(dataset: Dataset)
    @Query("DELETE FROM inference WHERE dataset = :dataset") suspend fun deleteAllInferences(dataset: Dataset)
    @Query("DELETE FROM contradiction WHERE dataset = :dataset") suspend fun deleteAllContradictions(dataset: Dataset)
    @Query("DELETE FROM edge WHERE dataset = :dataset") suspend fun deleteAllEdges(dataset: Dataset)

    @Transaction
    suspend fun deleteDataset(dataset: Dataset) {
        deleteAllEvents(dataset)
        deleteAllInferences(dataset)
        deleteAllContradictions(dataset)
        deleteAllEdges(dataset)
    }

    @Query("SELECT * FROM event WHERE dataset = :dataset AND dayKey = :dayKey ORDER BY start")
    fun observeEvents(dataset: Dataset, dayKey: String): Flow<List<EventEntity>>

    @Query("SELECT * FROM inference WHERE dataset = :dataset AND dayKey = :dayKey ORDER BY start")
    fun observeInferences(dataset: Dataset, dayKey: String): Flow<List<InferenceEntity>>

    @Query("SELECT * FROM contradiction WHERE dataset = :dataset AND dayKey = :dayKey")
    fun observeContradictions(dataset: Dataset, dayKey: String): Flow<List<ContradictionEntity>>

    @Query("SELECT * FROM edge WHERE dataset = :dataset AND dayKey = :dayKey")
    suspend fun edges(dataset: Dataset, dayKey: String): List<EdgeEntity>

    @Query("SELECT * FROM edge WHERE dataset = :dataset AND dayKey = :dayKey")
    fun observeEdges(dataset: Dataset, dayKey: String): Flow<List<EdgeEntity>>

    @Query("SELECT * FROM event WHERE dataset = :dataset AND dayKey = :dayKey ORDER BY start")
    suspend fun events(dataset: Dataset, dayKey: String): List<EventEntity>

    @Query("SELECT * FROM inference WHERE dataset = :dataset AND dayKey = :dayKey ORDER BY start")
    suspend fun inferences(dataset: Dataset, dayKey: String): List<InferenceEntity>

    @Query("SELECT * FROM contradiction WHERE dataset = :dataset AND dayKey = :dayKey")
    suspend fun contradictions(dataset: Dataset, dayKey: String): List<ContradictionEntity>

    @Query("SELECT * FROM inference WHERE id = :id")
    suspend fun inference(id: String): InferenceEntity?

    /** Conflicts the user hasn't settled yet, newest first. */
    @Query(
        "SELECT * FROM contradiction WHERE dataset = :dataset AND dayKey <= :today AND NOT EXISTS " +
            "(SELECT 1 FROM contradiction_resolution r WHERE r.dataset = contradiction.dataset AND r.`key` = contradiction.`key`) ORDER BY dayKey DESC"
    )
    fun observeUnresolved(dataset: Dataset, today: String): Flow<List<ContradictionEntity>>

    @Query("SELECT * FROM contradiction WHERE id = :id")
    suspend fun contradiction(id: String): ContradictionEntity?

    /** Every edge touching one node, for the provenance chain in "Why?". */
    @Query("SELECT * FROM edge WHERE fromId = :id OR toId = :id")
    suspend fun edgesOf(id: String): List<EdgeEntity>

    @Query("SELECT * FROM event WHERE id IN (:ids)")
    suspend fun eventsByIds(ids: List<String>): List<EventEntity>

    @Query("SELECT * FROM inference WHERE id IN (:ids)")
    suspend fun inferencesByIds(ids: List<String>): List<InferenceEntity>

    @Query("SELECT * FROM event WHERE id = :id")
    fun observeEvent(id: String): Flow<EventEntity?>

    @Query("SELECT * FROM event WHERE dataset = :dataset ORDER BY start DESC LIMIT :limit")
    fun observeRecentEvents(dataset: Dataset, limit: Int): Flow<List<EventEntity>>

    /** Swap one day's generated rows for a fresh build, atomically (GUIDE §10.6). */
    @Transaction
    suspend fun replaceDay(
        dataset: Dataset,
        dayKey: String,
        events: List<EventEntity>,
        inferences: List<InferenceEntity>,
        contradictions: List<ContradictionEntity>,
        edges: List<EdgeEntity>,
    ) {
        deleteDay(dataset, dayKey)
        insertEvents(events)
        insertInferences(inferences)
        insertContradictions(contradictions)
        insertEdges(edges)
    }
}

@Dao
interface ResolutionDao {
    @Upsert
    suspend fun upsert(item: ContradictionResolutionEntity)

    @Query("SELECT * FROM contradiction_resolution WHERE dataset = :dataset")
    suspend fun all(dataset: Dataset): List<ContradictionResolutionEntity>

    @Query("SELECT * FROM contradiction_resolution WHERE dataset = :dataset")
    fun observeAll(dataset: Dataset): Flow<List<ContradictionResolutionEntity>>

    @Query("DELETE FROM contradiction_resolution WHERE dataset = :dataset")
    suspend fun deleteDataset(dataset: Dataset)
}

@Dao
interface SyncStateDao {
    @Upsert
    suspend fun upsert(item: SyncStateEntity)

    @Query("SELECT * FROM sync_state WHERE source = :source")
    suspend fun get(source: Source): SyncStateEntity?

    @Query("SELECT * FROM sync_state")
    fun observeAll(): Flow<List<SyncStateEntity>>
}

@Dao
interface LocationSampleDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: LocationSampleEntity)

    @Query("SELECT * FROM location_sample WHERE time >= :from AND time < :to ORDER BY time")
    suspend fun between(from: Long, to: Long): List<LocationSampleEntity>

    @Query("SELECT COUNT(*) FROM location_sample")
    fun observeCount(): Flow<Int>

    @Query("SELECT MAX(time) FROM location_sample")
    fun observeLatest(): Flow<Long?>
}
