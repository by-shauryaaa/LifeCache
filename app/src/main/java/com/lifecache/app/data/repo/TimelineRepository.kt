package com.lifecache.app.data.repo

import com.lifecache.app.data.db.Dataset
import com.lifecache.app.data.db.DaySummary
import com.lifecache.app.data.db.KnownPlaceEntity
import com.lifecache.app.data.db.LifeCacheDatabase
import com.lifecache.app.data.db.ObservationEntity
import com.lifecache.app.data.db.SourceCount
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flatMapLatest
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

    fun observationsForDay(dayKey: String): Flow<List<ObservationEntity>> =
        activeDataset.flatMapLatest { db.observationDao().observeDay(it, dayKey) }
}
