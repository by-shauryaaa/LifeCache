package com.lifecache.app

import android.app.Application
import android.util.Log
import com.lifecache.app.di.AppContainer
import kotlinx.coroutines.launch

class LifeCacheApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        // Keep the demo days on "last Thursday" (GUIDE §6 #18).
        container.appScope.launch {
            runCatching { container.seedIngestor.ensureSeeded() }
                .onSuccess { seeded -> if (seeded) Log.i(TAG, "Demo data seeded") }
                .onFailure { Log.e(TAG, "Seeding demo data failed", it) }
            // Build the timeline graph for stored days whenever the engine changed (D3.7).
            runCatching { container.graphRebuilder.ensureCurrent() }
                .onFailure { Log.e(TAG, "Rebuilding the timeline failed", it) }
        }
    }

    private companion object {
        const val TAG = "LifeCache"
    }
}
