package com.lifecache.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lifecache.app.ai.LlmModel
import com.lifecache.app.ai.LlmSmokeTest
import com.lifecache.app.data.db.Source
import com.lifecache.app.data.repo.AppSettings
import com.lifecache.app.designsystem.LcTheme
import com.lifecache.app.designsystem.components.label
import com.lifecache.app.ingest.Permissions
import com.lifecache.app.ingest.location.LocationTrackerService
import com.lifecache.app.ui.Fmt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Sources: Demo mode, location tracking, counts per source, known places. */
@Composable
fun SourcesScreen(onBack: () -> Unit) {
    val container = appContainer()
    val demo by container.settings.demoMode.collectAsStateWithLifecycle()
    val enabledSources by container.settings.enabledSources.collectAsStateWithLifecycle()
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

            SyncSection()
            HorizontalDivider(color = c.outline)
            TrackingSection(onStatus = { status = it })
            UnnamedPlacesSection(onStatus = { status = it })
            HorizontalDivider(color = c.outline)

            Text("Evidence by source", style = LcTheme.type.label, color = c.textMuted)
            val bySource = counts.associate { it.source to it.count }
            Source.entries.forEach { src ->
                val toggleable = src in AppSettings.TOGGLEABLE_SOURCES
                val enabled = src in enabledSources
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(s.sm),
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            src.label(),
                            style = LcTheme.type.body,
                            color = if (!toggleable || enabled) c.text else c.textMuted,
                        )
                        if (!toggleable) {
                            Text("Synthetic demo only", style = LcTheme.type.bodyMuted, color = c.textMuted)
                        } else if (!enabled) {
                            Text("Sync paused", style = LcTheme.type.bodyMuted, color = c.textMuted)
                        }
                    }
                    Text("${bySource[src] ?: 0}", style = LcTheme.type.mono, color = c.textMuted)
                    if (toggleable) {
                        Switch(
                            checked = enabled,
                            onCheckedChange = { on ->
                                container.settings.setSourceEnabled(src, on)
                                status = "${src.label()} sync ${if (on) "enabled" else "paused"}."
                            },
                        )
                    }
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
            AiModelSection()
            status?.let { Text(it, style = LcTheme.type.bodyMuted, color = c.evidence) }
        }
    }
}

/** Start/stop the location tracker (D2.5). Shows fix count and last fix so you can see it works. */
@Composable
private fun TrackingSection(onStatus: (String) -> Unit) {
    val container = appContainer()
    val context = LocalContext.current
    val running by LocationTrackerService.running.collectAsStateWithLifecycle()
    val fixes by container.database.locationSampleDao().observeCount().collectAsStateWithLifecycle(0)
    val latest by container.database.locationSampleDao().observeLatest().collectAsStateWithLifecycle(null)
    val scope = rememberCoroutineScope()
    val c = LcTheme.colors

    Text("Location tracking", style = LcTheme.type.title, color = c.text)
    Text(
        if (running) "Tracking now. Stop it when you're done for the day."
        else "Start just before you leave. Uses GPS outdoors and the phone's own network location indoors.",
        style = LcTheme.type.bodyMuted, color = c.textMuted,
    )
    Text(
        "$fixes location fixes saved" + (latest?.let { " · last at ${Fmt.time(it)}" } ?: ""),
        style = LcTheme.type.mono, color = if (running) c.evidence else c.textMuted,
    )
    Row(horizontalArrangement = Arrangement.spacedBy(LcTheme.spacing.sm)) {
        if (running) {
            Button(onClick = { LocationTrackerService.stop(context); onStatus("Tracking stopped. Stay points saved.") }) {
                Text("Stop tracking")
            }
        } else {
            Button(onClick = {
                when {
                    !container.settings.isSourceEnabled(Source.LOCATION) ->
                        onStatus("Location source is paused. Turn it on below first.")
                    Permissions.location(context) == Permissions.Access.DENIED ->
                        onStatus("Allow location on the Permissions screen first.")
                    else -> {
                        LocationTrackerService.start(context)
                        onStatus("Tracking started. Look for the LifeCache notification.")
                    }
                }
            }) { Text("Start tracking") }
        }
        OutlinedButton(onClick = {
            scope.launch {
                val n = withContext(Dispatchers.IO) {
                    val now = System.currentTimeMillis()
                    container.locationIngestor.rebuild(from = now - 2 * 24 * 3_600_000L, to = now + 1)
                }
                onStatus("$n stay points in the last 2 days. Turn Demo mode off to see them on the timeline.")
            }
        }) { Text("Build stay points") }
    }
}

/** "Sync now" + when it last ran and what it found (D2.6, D2.7). */
@Composable
private fun SyncSection() {
    val container = appContainer()
    val st by container.syncOrchestrator.status.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val c = LcTheme.colors
    Text("This phone's data", style = LcTheme.type.title, color = c.text)
    Text(
        when {
            st.running -> "Syncing…"
            st.lastSync != null -> "Last sync ${Fmt.time(st.lastSync!!)} · ${st.summary.orEmpty()}"
            else -> "Not synced yet. Allow permissions first, then sync."
        },
        style = LcTheme.type.bodyMuted, color = c.textMuted,
    )
    Button(enabled = !st.running, onClick = {
        scope.launch { withContext(Dispatchers.IO) { container.syncOrchestrator.syncNow() } }
    }) { Text("Sync now") }
}

/** "Name this place": unnamed stay points, newest first. Naming one re-labels all stays inside it. */
@Composable
private fun UnnamedPlacesSection(onStatus: (String) -> Unit) {
    val container = appContainer()
    val unnamed by container.database.observationDao().observeUnnamedStays(5).collectAsStateWithLifecycle(emptyList())
    if (unnamed.isEmpty()) return
    val scope = rememberCoroutineScope()
    val c = LcTheme.colors
    Text("Name these places", style = LcTheme.type.label, color = c.textMuted)
    Text(
        "Use the exact name your calendar events use (e.g. the room or building), so they can be matched.",
        style = LcTheme.type.bodyMuted, color = c.textMuted,
    )
    unnamed.forEach { stay ->
        var name by remember(stay.id) { mutableStateOf("") }
        Text(
            "${Fmt.day(stay.dayKey)} · ${Fmt.range(stay.startTime, stay.endTime)}",
            style = LcTheme.type.body, color = c.text,
        )
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(LcTheme.spacing.sm)) {
            OutlinedTextField(
                value = name, onValueChange = { name = it }, singleLine = true,
                placeholder = { Text("e.g. Hostel") }, modifier = Modifier.weight(1f),
            )
            OutlinedButton(enabled = name.isNotBlank() && stay.lat != null, onClick = {
                val label = name
                scope.launch {
                    withContext(Dispatchers.IO) { container.locationIngestor.namePlace(label, stay.lat!!, stay.lng!!) }
                    onStatus("Saved \"$label\".")
                }
            }) { Text("Save") }
        }
    }
}

/** D2.9: the on-device model check. Shows whether a model was copied in and runs the go/no-go test. */
@Composable
private fun AiModelSection() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val c = LcTheme.colors
    val s = LcTheme.spacing
    val model = remember { LlmModel.find(context) }
    var running by remember { mutableStateOf<LlmSmokeTest.Backend?>(null) }
    var report by remember { mutableStateOf<String?>(null) }

    Text("AI model", style = LcTheme.type.label, color = c.textMuted)
    if (model == null) {
        Text(
            "No model yet. Copy the Gemma .task file into the app over adb. The app works fully without it.",
            style = LcTheme.type.bodyMuted, color = c.textMuted,
        )
        return
    }
    Text("${model.name} · ${model.length() / 1_048_576} MB", style = LcTheme.type.body, color = c.text)
    Row(horizontalArrangement = Arrangement.spacedBy(s.sm)) {
        LlmSmokeTest.Backend.entries.forEach { backend ->
            OutlinedButton(
                enabled = running == null,
                onClick = {
                    running = backend
                    report = "Testing ${backend.name}: 3 cold runs, this can take a minute…"
                    scope.launch {
                        report = LlmSmokeTest.run(context, backend).report()
                        running = null
                    }
                },
            ) { Text("Test ${backend.name}") }
        }
    }
    report?.let { Text(it, style = LcTheme.type.mono, color = c.text) }
}
