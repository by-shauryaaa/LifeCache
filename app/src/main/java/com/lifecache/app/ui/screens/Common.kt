package com.lifecache.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.lifecache.app.LifeCacheApp
import com.lifecache.app.designsystem.LcTheme
import com.lifecache.app.designsystem.components.LcTopBar
import com.lifecache.app.di.AppContainer

/** The app's dependency container, reachable from any screen. */
@Composable
fun appContainer(): AppContainer = (LocalContext.current.applicationContext as LifeCacheApp).container

/**
 * Standard screen frame matching the v2 frames (`12.dp` top padding, `16.dp` horizontal padding,
 * `52.dp` top bar). Handles Android 16 edge-to-edge safeDrawing insets.
 */
@Composable
fun LcScreen(
    title: String,
    onBack: (() -> Unit)? = null,
    subtitle: String? = null,
    quietTitle: Boolean = false,
    bottomBar: @Composable () -> Unit = {},
    content: @Composable (PaddingValues) -> Unit,
) {
    Scaffold(
        containerColor = LcTheme.colors.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            // Scaffold doesn't inset its top bar: without this the title sits under the status bar.
            Column(
                Modifier
                    .background(LcTheme.colors.background)
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
                    .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 4.dp),
            ) {
                LcTopBar(title = title, onBack = onBack, subtitle = subtitle, quietTitle = quietTitle)
            }
        },
        bottomBar = bottomBar,
        content = content,
    )
}

/** Simple centered message for loading/empty states. */
@Composable
fun PlaceholderBody(padding: PaddingValues, lines: List<String>) {
    Column(
        Modifier.fillMaxSize().padding(padding).padding(LcTheme.spacing.xl),
        verticalArrangement = Arrangement.spacedBy(LcTheme.spacing.md),
    ) {
        lines.forEachIndexed { i, line ->
            Text(
                line,
                style = if (i == 0) LcTheme.type.title else LcTheme.type.body,
                color = if (i == 0) LcTheme.colors.text else LcTheme.colors.textMuted,
            )
        }
    }
}
