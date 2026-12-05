package com.lifecache.app.di

import android.content.Context
import com.lifecache.app.data.db.LifeCacheDatabase
import com.lifecache.app.data.repo.AppSettings
import com.lifecache.app.data.repo.AskRepository
import com.lifecache.app.data.repo.GraphRebuilder
import com.lifecache.app.data.repo.TimelineRepository
import com.lifecache.app.ingest.SyncOrchestrator
import com.lifecache.app.ingest.location.LocationIngestor
import com.lifecache.app.ingest.seed.SeedIngestor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/**
 * Hand-wired dependencies (no Hilt, GUIDE §6 #14). One instance lives in [com.lifecache.app.LifeCacheApp].
 * Add new long-lived objects here.
 */
class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    /** Background work that should outlive a single screen. */
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val database: LifeCacheDatabase by lazy { LifeCacheDatabase.create(appContext) }
    val settings: AppSettings by lazy { AppSettings(appContext) }
    val graphRebuilder: GraphRebuilder by lazy { GraphRebuilder(database, appContext) }
    val seedIngestor: SeedIngestor by lazy { SeedIngestor(appContext, database, graphRebuilder) }
    val timelineRepository: TimelineRepository by lazy { TimelineRepository(database, settings) }
    val askRepository: AskRepository by lazy { AskRepository(database, settings) }
    val locationIngestor: LocationIngestor by lazy { LocationIngestor(database, graphRebuilder) }
    val syncOrchestrator: SyncOrchestrator by lazy {
        SyncOrchestrator(appContext, database, locationIngestor, settings, graphRebuilder)
    }
}
