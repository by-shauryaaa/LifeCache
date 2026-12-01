package com.lifecache.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lifecache.app.data.db.Source
import com.lifecache.app.designsystem.LcTheme
import com.lifecache.app.designsystem.components.label
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Sources: counts per source, Demo mode, known places. Sync/tracking controls arrive on Day 2. */
@Composable
fun SourcesScreen(onBack: () -> Unit) {
    val container = appContainer()
    val demo by container.settings.demoMode.collectAsStateWithLifecycle()
    val counts by container.timelineRepository.sourceCounts.collectAsStateWithLifecycle(emptyList())
    val places by container.timelineRepository.places.collectAsStateWithLifecycle(emptyList())
    val scope = rememberCoroutineScope()
    var status by remember { mutableStateOf<String?>(null) }
    val c = LcTheme.colors
    val s = LcTheme.spacing

    LcScreen(title = "Sources", onBack = onBack) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(s.lg),
            verticalArrangement = Arrangement.spacedBy(s.md),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Demo mode", style = LcTheme.type.title, color = c.text)
                    Text(
                        "Show the synthetic demo days instead of this phone's data.",
                        style = LcTheme.type.bodyMuted, color = c.textMuted,
                    )
                }
                Switch(checked = demo, onCheckedChange = { container.settings.setDemoMode(it) })
            }
            HorizontalDivider(color = c.outline)

            Text("Evidence by source", style = LcTheme.type.label, color = c.textMuted)
            val bySource = counts.associate { it.source to it.count }
            Source.entries.forEach { src ->
                Row(Modifier.fillMaxWidth()) {
                    Text(src.label(), style = LcTheme.type.body, color = c.text, modifier = Modifier.weight(1f))
                    Text("${bySource[src] ?: 0}", style = LcTheme.type.mono, color = c.textMuted)
                }
            }
            HorizontalDivider(color = c.outline)

            Text("Known places", style = LcTheme.type.label, color = c.textMuted)
            if (places.isEmpty()) Text("None yet.", style = LcTheme.type.bodyMuted, color = c.textMuted)
            places.forEach { p ->
                Text("${p.label}  ·  ${p.radiusM.toInt()} m radius", style = LcTheme.type.body, color = c.text)
            }
            HorizontalDivider(color = c.outline)

            if (demo) {
                OutlinedButton(onClick = {
                    scope.launch {
                        withContext(Dispatchers.IO) { container.seedIngestor.ensureSeeded(force = true) }
                        status = "Demo data reloaded."
                    }
                }) { Text("Reload demo data") }
            }
            Text(
                "Sync now, Start tracking and Import AI model arrive on Days 2–5.",
                style = LcTheme.type.bodyMuted, color = c.textMuted,
            )
            status?.let { Text(it, style = LcTheme.type.bodyMuted, color = c.evidence) }
        }
    }
}
