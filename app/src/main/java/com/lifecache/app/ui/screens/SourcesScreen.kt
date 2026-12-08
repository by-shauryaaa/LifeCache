package com.lifecache.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lifecache.app.data.db.Source
import com.lifecache.app.data.repo.AppSettings
import com.lifecache.app.designsystem.LcTheme
import com.lifecache.app.designsystem.components.HeroBannerCard
import com.lifecache.app.designsystem.components.IconTile
import com.lifecache.app.designsystem.components.LcCard
import com.lifecache.app.designsystem.components.LcIcons
import com.lifecache.app.designsystem.components.LcSwitch
import com.lifecache.app.designsystem.components.SectionLabel
import com.lifecache.app.designsystem.components.StatusPill
import com.lifecache.app.designsystem.components.label
import com.lifecache.app.designsystem.components.sourceIcon
import com.lifecache.app.ingest.Permissions
import com.lifecache.app.ingest.location.LocationTrackerService
import com.lifecache.app.ui.Fmt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.NumberFormat
import java.util.Locale

/** Sources (`Sources.dc.html`): dark sync card, Demo toggle, source switches, tracking, places. */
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
    val numFmt = remember { NumberFormat.getIntegerInstance(Locale.US) }

    LcScreen(title = "Sources", onBack = onBack) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            SyncHeroCard(demo = demo)

            LcCard(radius = 20.dp) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        IconTile(LcIcons.Science, tint = c.inference, background = c.inferenceContainer)
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("Demo mode", style = LcTheme.type.title.copy(fontSize = 15.sp), color = c.text)
                            Text(
                                "Show the synthetic demo days instead of this phone's data.",
                                style = LcTheme.type.label.copy(lineHeight = 17.sp, fontWeight = FontWeight.Medium),
                                color = c.textMuted,
                            )
                        }
                        LcSwitch(checked = demo, onCheckedChange = { container.settings.setDemoMode(it) }, large = true)
                    }
                    if (demo) {
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .height(40.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .border(1.dp, c.outline, RoundedCornerShape(12.dp))
                                .clickable {
                                    scope.launch {
                                        withContext(Dispatchers.IO) { container.seedIngestor.ensureSeeded(force = true) }
                                        status = "Demo data reloaded."
                                    }
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text("Reload demo data", style = LcTheme.type.bodyMuted.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold), color = c.text)
                        }
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SectionLabel("Evidence by source")
                val bySource = counts.associate { it.source to it.count }
                val visibleSources = AppSettings.TOGGLEABLE_SOURCES.let { base ->
                    val list = listOf(Source.PHOTO, Source.SCREENSHOT, Source.CALENDAR, Source.APP_USAGE, Source.LOCATION, Source.AUDIO)
                    if ((bySource[Source.MESSAGE] ?: 0) > 0) list + Source.MESSAGE else list
                }
                LcCard(radius = 20.dp) {
                    visibleSources.forEachIndexed { idx, src ->
                        if (idx > 0) HorizontalDivider(color = c.divider)
                        val toggleable = src in AppSettings.TOGGLEABLE_SOURCES
                        val enabled = src in enabledSources
                        val count = bySource[src] ?: 0
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Icon(
                                sourceIcon(src),
                                contentDescription = null,
                                tint = if (!toggleable || enabled) c.evidence else c.textSubtle,
                                modifier = Modifier.size(20.dp),
                            )
                            Text(
                                src.label() + if (src == Source.AUDIO) " notes" else if (src == Source.PHOTO || src == Source.SCREENSHOT) "s" else "",
                                style = LcTheme.type.bodyMuted.copy(fontSize = 14.sp, fontWeight = FontWeight.Bold),
                                color = if (!toggleable || enabled) c.text else c.textMuted,
                                modifier = Modifier.weight(1f),
                            )
                            if (toggleable && !enabled) {
                                Text("Sync paused", style = LcTheme.type.label.copy(fontWeight = FontWeight.SemiBold), color = c.textMuted)
                            } else {
                                Text(numFmt.format(count), style = LcTheme.type.mono.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold), color = c.textMuted)
                            }
                            if (toggleable) {
                                LcSwitch(
                                    checked = enabled,
                                    onCheckedChange = { on ->
                                        container.settings.setSourceEnabled(src, on)
                                        status = "${src.label()} sync ${if (on) "enabled" else "paused"}."
                                    },
                                )
                            }
                        }
                    }
                }
            }

            TrackingCard(onStatus = { status = it })

            PlacesSection(places = places, onStatus = { status = it })

            status?.let {
                Text(it, style = LcTheme.type.bodyMuted.copy(fontWeight = FontWeight.SemiBold), color = c.evidence, modifier = Modifier.padding(horizontal = 4.dp))
            }
        }
    }
}

@Composable
private fun SyncHeroCard(demo: Boolean) {
    val container = appContainer()
    val st by container.syncOrchestrator.status.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val c = LcTheme.colors
    HeroBannerCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(LcIcons.Sync, null, tint = c.heroHighlight, modifier = Modifier.size(20.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    if (demo) "Demo data active" else "This phone's data",
                    style = LcTheme.type.title.copy(fontSize = 16.sp, fontWeight = FontWeight.ExtraBold),
                    color = c.heroText,
                )
                Text(
                    when {
                        st.running -> "Syncing…"
                        st.lastSync != null -> "Last sync ${Fmt.time(st.lastSync!!)} · ${st.summary.orEmpty()}"
                        else -> "Not synced yet. Allow permissions first, then sync."
                    },
                    style = LcTheme.type.mono.copy(fontWeight = FontWeight.SemiBold),
                    color = c.heroMuted,
                )
            }
        }
        Row(
            Modifier
                .fillMaxWidth()
                .padding(top = 4.dp)
                .height(48.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(if (st.running) c.heroMuted else c.heroText)
                .clickable(enabled = !st.running) {
                    scope.launch { withContext(Dispatchers.IO) { container.syncOrchestrator.syncNow() } }
                },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Icon(LcIcons.Refresh, null, tint = c.heroSurface, modifier = Modifier.size(18.dp))
            Text(
                if (st.running) "  Syncing…" else "  Sync now",
                style = LcTheme.type.bodyMuted.copy(fontSize = 14.sp, fontWeight = FontWeight.ExtraBold),
                color = c.heroSurface,
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(LcIcons.WifiOff, null, tint = c.heroMuted, modifier = Modifier.size(15.dp))
            Text("No internet permission. Nothing leaves this phone.", style = LcTheme.type.label.copy(fontWeight = FontWeight.SemiBold), color = c.heroMuted)
        }
    }
}

@Composable
private fun TrackingCard(onStatus: (String) -> Unit) {
    val container = appContainer()
    val context = LocalContext.current
    val running by LocationTrackerService.running.collectAsStateWithLifecycle()
    val fixes by container.database.locationSampleDao().observeCount().collectAsStateWithLifecycle(0)
    val latest by container.database.locationSampleDao().observeLatest().collectAsStateWithLifecycle(null)
    val scope = rememberCoroutineScope()
    val c = LcTheme.colors
    val numFmt = remember { NumberFormat.getIntegerInstance(Locale.US) }

    LcCard(radius = 20.dp) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(LcIcons.MyLocation, null, tint = if (running) c.evidence else c.textMuted, modifier = Modifier.size(20.dp))
                Text("Location tracking", style = LcTheme.type.title.copy(fontSize = 15.sp), color = c.text, modifier = Modifier.weight(1f))
                StatusPill(
                    text = if (running) "On" else "Off",
                    color = if (running) c.evidence else c.textMuted,
                    background = if (running) c.evidenceContainer else c.surfaceMuted,
                    dot = true,
                )
            }
            Text(
                if (running) "Tracking now. Stop it when you're done for the day."
                else "Start just before you leave. Uses GPS outdoors and network location indoors.",
                style = LcTheme.type.bodyMuted.copy(fontWeight = FontWeight.Medium),
                color = c.textSecondary,
            )
            Text(
                "${numFmt.format(fixes)} location fixes saved" + (latest?.let { " · last at ${Fmt.time(it)}" } ?: ""),
                style = LcTheme.type.mono,
                color = c.textMuted,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    Modifier
                        .weight(1f)
                        .height(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(c.heroSurface)
                        .clickable {
                            if (running) {
                                LocationTrackerService.stop(context)
                                onStatus("Tracking stopped. Stay points saved.")
                            } else {
                                when {
                                    !container.settings.isSourceEnabled(Source.LOCATION) ->
                                        onStatus("Location source is paused. Turn it on above first.")
                                    Permissions.location(context) == Permissions.Access.DENIED ->
                                        onStatus("Allow location on the Permissions screen first.")
                                    else -> {
                                        LocationTrackerService.start(context)
                                        onStatus("Tracking started. Look for the LifeCache notification.")
                                    }
                                }
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        if (running) "Stop tracking" else "Start tracking",
                        style = LcTheme.type.bodyMuted.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold),
                        color = c.heroText,
                    )
                }
                Box(
                    Modifier
                        .weight(1f)
                        .height(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(c.surface)
                        .border(1.dp, c.outline, RoundedCornerShape(12.dp))
                        .clickable {
                            scope.launch {
                                val n = withContext(Dispatchers.IO) {
                                    val now = System.currentTimeMillis()
                                    container.locationIngestor.rebuild(from = now - 2 * 24 * 3_600_000L, to = now + 1)
                                }
                                onStatus("$n stay points in the last 2 days.")
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        "Build stay points",
                        style = LcTheme.type.bodyMuted.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold),
                        color = c.text,
                    )
                }
            }
        }
    }
}

@Composable
private fun PlacesSection(
    places: List<com.lifecache.app.data.db.KnownPlaceEntity>,
    onStatus: (String) -> Unit,
) {
    val container = appContainer()
    val unnamed by container.database.observationDao().observeUnnamedStays(5).collectAsStateWithLifecycle(emptyList())
    val scope = rememberCoroutineScope()
    val c = LcTheme.colors
    if (unnamed.isEmpty() && places.isEmpty()) return

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionLabel("Name these places")
        Text(
            "Use the name your calendar uses (room or building), so events can be matched.",
            style = LcTheme.type.label.copy(lineHeight = 17.sp, fontWeight = FontWeight.Medium),
            color = c.textMuted,
        )
        unnamed.forEach { stay ->
            var name by remember(stay.id) { mutableStateOf("") }
            LcCard(radius = 20.dp) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "${Fmt.day(stay.dayKey)} · ${Fmt.range(stay.startTime, stay.endTime)}",
                        style = LcTheme.type.mono.copy(fontWeight = FontWeight.Bold),
                        color = c.textMuted,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier
                                .weight(1f)
                                .height(44.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .border(1.dp, c.outline, RoundedCornerShape(12.dp))
                                .padding(horizontal = 12.dp),
                            contentAlignment = Alignment.CenterStart,
                        ) {
                            BasicTextField(
                                value = name,
                                onValueChange = { name = it },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                                textStyle = LcTheme.type.bodyMuted.copy(fontSize = 14.sp, color = c.text),
                                cursorBrush = SolidColor(c.accent),
                                decorationBox = { inner ->
                                    if (name.isEmpty()) Text("e.g. Hostel", style = LcTheme.type.bodyMuted.copy(fontSize = 14.sp), color = c.textMuted)
                                    inner()
                                },
                            )
                        }
                        val canSave = name.isNotBlank() && stay.lat != null
                        Box(
                            Modifier
                                .height(44.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (canSave) c.accent else c.surfaceMuted)
                                .clickable(enabled = canSave) {
                                    val label = name.trim()
                                    scope.launch {
                                        withContext(Dispatchers.IO) { container.locationIngestor.namePlace(label, stay.lat!!, stay.lng!!) }
                                        onStatus("Saved \"$label\".")
                                    }
                                }
                                .padding(horizontal = 16.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                "Save",
                                style = LcTheme.type.bodyMuted.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold),
                                color = if (canSave) Color.White else c.textMuted,
                            )
                        }
                    }
                }
            }
        }
        if (places.isNotEmpty()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.padding(top = 2.dp),
            ) {
                places.forEach { p ->
                    Text(
                        "${p.label} · ${p.radiusM.toInt()} m",
                        style = LcTheme.type.label,
                        color = c.text,
                        modifier = Modifier
                            .background(c.pill, RoundedCornerShape(999.dp))
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                    )
                }
            }
        }
    }
}
