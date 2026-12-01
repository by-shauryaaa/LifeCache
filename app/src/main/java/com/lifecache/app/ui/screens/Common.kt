package com.lifecache.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.lifecache.app.LifeCacheApp
import com.lifecache.app.designsystem.LcTheme
import com.lifecache.app.di.AppContainer

/** The app's dependency container, reachable from any screen. */
@Composable
fun appContainer(): AppContainer = (LocalContext.current.applicationContext as LifeCacheApp).container

/**
 * Standard screen frame. Scaffold + top bar handle the system-bar insets that
 * Android 16 edge-to-edge requires (GUIDE §12.1). Always pass `padding` to content.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LcScreen(
    title: String,
    onBack: (() -> Unit)? = null,
    actions: @Composable () -> Unit = {},
    content: @Composable (PaddingValues) -> Unit,
) {
    Scaffold(
        containerColor = LcTheme.colors.background,
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text(title, style = LcTheme.type.title, color = LcTheme.colors.text) },
                navigationIcon = {
                    if (onBack != null) TextButton(onClick = onBack) { Text("← Back") }
                },
                actions = { actions() },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = LcTheme.colors.background),
            )
        },
        content = content,
    )
}

/** Simple centered message for screens that are still placeholders. */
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
