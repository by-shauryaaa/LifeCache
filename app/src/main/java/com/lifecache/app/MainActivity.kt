package com.lifecache.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.lifecache.app.designsystem.LifeCacheTheme
import com.lifecache.app.ui.navigation.AppNavHost
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Android 16 (targetSdk 36) always draws edge-to-edge; screens handle insets via LcScreen.
        enableEdgeToEdge()
        setContent {
            LifeCacheTheme {
                AppNavHost()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // GUIDE D2.6: sync REAL data whenever the app comes back. Incremental, so it's cheap.
        val container = (application as LifeCacheApp).container
        container.appScope.launch { container.syncOrchestrator.syncNow() }
        // The demo's "today" moves on with the clock too.
        container.appScope.launch { runCatching { container.seedIngestor.ensureSeeded() } }
    }
}
