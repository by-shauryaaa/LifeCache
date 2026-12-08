package com.lifecache.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lifecache.app.data.repo.AppTheme
import com.lifecache.app.designsystem.LifeCacheTheme
import com.lifecache.app.ui.navigation.AppNavHost
import com.lifecache.app.widget.LifeCacheWidget
import com.lifecache.app.widget.WidgetDestination
import com.lifecache.app.widget.parseWidgetDestination
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private var pendingDestination by mutableStateOf<WidgetDestination?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) {
            pendingDestination = destinationFrom(intent)
        }
        // Android 16 (targetSdk 36) always draws edge-to-edge; screens handle insets via LcScreen.
        enableEdgeToEdge()
        val container = (application as LifeCacheApp).container
        setContent {
            val appTheme by container.settings.appTheme.collectAsStateWithLifecycle()
            val darkTheme = when (appTheme) {
                AppTheme.SYSTEM -> isSystemInDarkTheme()
                AppTheme.LIGHT -> false
                AppTheme.DARK -> true
            }
            LifeCacheTheme(darkTheme = darkTheme) {
                AppNavHost(
                    destination = pendingDestination,
                    onDestinationHandled = { pendingDestination = null },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        pendingDestination = destinationFrom(intent)
    }

    override fun onResume() {
        super.onResume()
        // GUIDE D2.6: sync REAL data whenever the app comes back. Incremental, so it's cheap.
        val container = (application as LifeCacheApp).container
        container.appScope.launch {
            container.syncOrchestrator.syncNow()
            LifeCacheWidget.refresh(applicationContext)
        }
        // The demo's "today" moves on with the clock too.
        container.appScope.launch {
            runCatching { container.seedIngestor.ensureSeeded() }
            LifeCacheWidget.refresh(applicationContext)
        }
    }

    override fun onStop() {
        super.onStop()
        LifeCacheWidget.refresh(applicationContext)
    }

    private fun destinationFrom(intent: Intent?): WidgetDestination? {
        if (intent == null) return null
        // Reopened from recent apps: this is an old widget tap, not a new one.
        if (intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0) return null
        return parseWidgetDestination(
            target = intent.getStringExtra(LifeCacheWidget.EXTRA_WIDGET_TARGET),
            dayKey = intent.getStringExtra(LifeCacheWidget.EXTRA_WIDGET_DAY_KEY),
        )
    }
}
