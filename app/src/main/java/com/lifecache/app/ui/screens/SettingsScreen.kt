package com.lifecache.app.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lifecache.app.data.db.KnownPlaceEntity
import com.lifecache.app.data.db.Source
import com.lifecache.app.data.repo.AppTheme
import com.lifecache.app.designsystem.LcTheme
import com.lifecache.app.designsystem.components.Chevron
import com.lifecache.app.designsystem.components.HeroBannerCard
import com.lifecache.app.designsystem.components.LcCard
import com.lifecache.app.designsystem.components.LcIcons
import com.lifecache.app.designsystem.components.LcSwitch
import com.lifecache.app.designsystem.components.ListRow
import com.lifecache.app.designsystem.components.SectionLabel
import com.lifecache.app.designsystem.components.StatusPill
import com.lifecache.app.designsystem.components.label
import com.lifecache.app.designsystem.components.sourceIcon
import com.lifecache.app.ingest.Permissions
import com.lifecache.app.ingest.Permissions.Access
import com.lifecache.app.ingest.location.LocationTrackerService
import com.lifecache.app.ui.Fmt
import com.lifecache.app.widget.LifeCacheWidget
import java.text.NumberFormat
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Settings screen organized by mental model:
 * 1. Data & Sync (sync banner + demo mode switch)
 * 2. Appearance (app theme selector + timeline layout)
 * 3. Sources & permissions (missing permissions banner + source toggles/permissions)
 * 4. Location & places (live tracking + stay points + place naming)
 * 5. Privacy & system (widget lock, on-device guarantee, Android app settings, version)
 */
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onStartOnboarding: () -> Unit = {},
) {
    val container = appContainer()
    val context = LocalContext.current
    val demo by container.settings.demoMode.collectAsStateWithLifecycle()
    val appTheme by container.settings.appTheme.collectAsStateWithLifecycle()
    val simpleDay by container.settings.simpleDay.collectAsStateWithLifecycle()
    val hideWidget by container.settings.hideWidget.collectAsStateWithLifecycle()
    val enabledSources by container.settings.enabledSources.collectAsStateWithLifecycle()
    val counts by container.timelineRepository.sourceCounts.collectAsStateWithLifecycle(emptyList())
    val places by container.timelineRepository.places.collectAsStateWithLifecycle(emptyList())
    val scope = rememberCoroutineScope()
    var status by remember { mutableStateOf<String?>(null) }
    val c = LcTheme.colors

    LaunchedEffect(status) {
        if (status != null) {
            delay(3200)
            status = null
        }
    }

    // Re-read permissions after a dialog, and when coming back from Android's settings.
    var refresh by remember { mutableIntStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { refresh++ }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { refresh++ }
    val ask: (Array<String>) -> Unit = { if (it.isNotEmpty()) launcher.launch(it) }
    val access = remember(refresh) { accessOf(context) }
    val notifications = remember(refresh) { Permissions.notifications(context) }
    val missing = remember(refresh) { missingPermissions(context) }

    val versionName = remember(context) {
        runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull() ?: "1.0"
    }

    LcScreen(title = "Settings", onBack = onBack) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            Column(
                Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 36.dp),
                verticalArrangement = Arrangement.spacedBy(22.dp),
            ) {
                // 1. Data & Sync
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SyncHeroCard(demo = demo)
                    LcCard(radius = 20.dp) {
                        PlainRow(
                            icon = LcIcons.Science,
                            tint = c.inference,
                            box = c.inferenceContainer,
                            title = "Demo mode",
                            subtitle = "Synthetic days instead of this phone's data",
                        ) {
                            LcSwitch(
                                checked = demo,
                                onCheckedChange = {
                                    container.settings.setDemoMode(it)
                                    LifeCacheWidget.refresh(context)
                                    status = if (it) "Switched to demo data." else "Switched to this phone's data."
                                },
                                large = true,
                            )
                        }
                        if (demo) {
                            HorizontalDivider(color = c.divider)
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        scope.launch {
                                            withContext(Dispatchers.IO) { container.seedIngestor.ensureSeeded(force = true) }
                                            LifeCacheWidget.refresh(context)
                                            status = "Demo data reloaded."
                                        }
                                    }
                                    .padding(horizontal = 14.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Icon(LcIcons.Refresh, null, tint = c.accent, modifier = Modifier.size(18.dp))
                                Text(
                                    "Reload demo data",
                                    style = LcTheme.type.bodyMuted.copy(fontSize = 14.sp, fontWeight = FontWeight.Bold),
                                    color = c.accent,
                                    modifier = Modifier.weight(1f),
                                )
                                Chevron()
                            }
                        }
                    }
                }

                // 2. Appearance
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionLabel("Appearance")
                    LcCard(radius = 20.dp) {
                        Column(
                            Modifier.fillMaxWidth().padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Box(
                                    Modifier.size(40.dp).background(c.accentContainer, RoundedCornerShape(12.dp)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(LcIcons.Contrast, null, tint = c.accent, modifier = Modifier.size(20.dp))
                                }
                                Column(Modifier.weight(1f)) {
                                    Text("App theme", style = LcTheme.type.title.copy(fontSize = 15.sp), color = c.text)
                                    Text(
                                        when (appTheme) {
                                            AppTheme.SYSTEM -> "Matches your phone's theme"
                                            AppTheme.LIGHT -> "Always use light colors"
                                            AppTheme.DARK -> "Always use dark colors"
                                        },
                                        style = LcTheme.type.bodyMuted.copy(lineHeight = 17.sp),
                                        color = c.textMuted,
                                    )
                                }
                            }
                            ThemeSelector(
                                selected = appTheme,
                                onSelect = { container.settings.setAppTheme(it) },
                            )
                        }
                        HorizontalDivider(color = c.divider)
                        PlainRow(
                            icon = LcIcons.ViewAgenda,
                            tint = c.textMuted,
                            box = c.surfaceMuted,
                            title = "Simple day timeline",
                            subtitle = "Show a plain list instead of the trail",
                        ) {
                            LcSwitch(
                                checked = simpleDay,
                                onCheckedChange = { container.settings.setSimpleDay(it) },
                                large = true,
                            )
                        }
                    }
                }

                // 3. Sources & Permissions
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionLabel("Sources & permissions")
                    if (missing > 0) {
                        AllowAllCard(missing, onClick = {
                            // Usage access has no dialog: once it is the only one left, go to its settings page.
                            if (missing == 1 && access[Source.APP_USAGE] != Access.GRANTED) {
                                context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
                            } else {
                                ask(Permissions.ALL)
                            }
                        })
                    }
                    val bySource = counts.associate { it.source to it.count }
                    LcCard(radius = 20.dp) {
                        READ_SOURCES.forEachIndexed { idx, src ->
                            if (idx > 0) HorizontalDivider(color = c.divider)
                            SourceRow(
                                source = src,
                                access = access.getValue(src),
                                enabled = src in enabledSources,
                                count = bySource[src] ?: 0,
                                onToggle = { on ->
                                    container.settings.setSourceEnabled(src, on)
                                    status = "${src.label()} sync ${if (on) "enabled" else "paused"}."
                                },
                                onAllow = {
                                    when (src) {
                                        Source.PHOTO -> ask(
                                            if (Permissions.photos(context) == Access.GRANTED) Permissions.MEDIA_LOCATION
                                            else Permissions.PHOTOS + Permissions.MEDIA_LOCATION,
                                        )
                                        Source.SCREENSHOT -> ask(Permissions.PHOTOS)
                                        Source.CALENDAR -> ask(Permissions.CALENDAR)
                                        Source.LOCATION -> ask(Permissions.LOCATION)
                                        Source.AUDIO -> ask(Permissions.AUDIO)
                                        else -> context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
                                    }
                                },
                            )
                        }
                        if (!notifications) {
                            HorizontalDivider(color = c.divider)
                            PlainRow(
                                icon = LcIcons.Notifications,
                                tint = c.textMuted,
                                box = c.surfaceMuted,
                                title = "Notifications",
                                subtitle = "Shows that tracking is still running",
                            ) { AllowButton("Allow") { ask(Permissions.NOTIFICATIONS) } }
                        }
                    }
                    if (missing > 0) {
                        Text(
                            "If a button does nothing, Android has stopped asking. Allow it in Android app settings below.",
                            style = LcTheme.type.label.copy(lineHeight = 17.sp, fontWeight = FontWeight.Medium),
                            color = c.textMuted,
                            modifier = Modifier.padding(horizontal = 4.dp),
                        )
                    }
                }

                // 4. Location & Places
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionLabel("Location & places")
                    TrackingCard(onStatus = { status = it })
                    PlacesSection(places = places, onStatus = { status = it })
                }

                // 5. Privacy & System
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionLabel("Privacy & system")
                    LcCard(radius = 20.dp) {
                        PlainRow(
                            icon = LcIcons.Lock,
                            tint = c.textMuted,
                            box = c.surfaceMuted,
                            title = "Hide widget details",
                            subtitle = "Covers your day on the home screen",
                        ) {
                            LcSwitch(
                                checked = hideWidget,
                                onCheckedChange = {
                                    container.settings.setHideWidget(it)
                                    LifeCacheWidget.refresh(context)
                                },
                                large = true,
                            )
                        }
                        HorizontalDivider(color = c.divider)
                        PlainRow(
                            icon = LcIcons.WifiOff,
                            tint = c.evidence,
                            box = c.evidenceContainer,
                            title = "On-device only",
                            subtitle = "No internet permission · everything stays here",
                        ) {}
                        HorizontalDivider(color = c.divider)
                        ListRow(
                            title = "Start onboarding",
                            subtitle = "Replay welcome tour without losing tracked data",
                            icon = LcIcons.AutoAwesome,
                            iconTint = c.accent,
                            iconBackground = c.accentContainer,
                            onClick = onStartOnboarding,
                        )
                        HorizontalDivider(color = c.divider)
                        ListRow(
                            title = "Android app settings",
                            subtitle = "Permissions, battery & notifications",
                            icon = LcIcons.Settings,
                            iconTint = c.textMuted,
                            iconBackground = c.surfaceMuted,
                            onClick = {
                                context.startActivity(
                                    Intent(
                                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                        Uri.fromParts("package", context.packageName, null),
                                    ),
                                )
                            },
                        )
                    }
                    Text(
                        "LifeCache · v$versionName",
                        style = LcTheme.type.mono,
                        color = c.textSubtle,
                        modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 4.dp),
                    )
                }
            }

            AnimatedVisibility(
                visible = status != null,
                modifier = Modifier.align(Alignment.BottomCenter).padding(horizontal = 16.dp, vertical = 14.dp),
                enter = fadeIn() + slideInVertically { it / 2 },
                exit = fadeOut() + slideOutVertically { it / 2 },
            ) {
                Surface(
                    shape = CircleShape,
                    color = c.heroSurface,
                    border = if (c.isDark) BorderStroke(1.dp, c.outline) else null,
                    shadowElevation = 8.dp,
                ) {
                    Text(
                        text = status.orEmpty(),
                        style = LcTheme.type.bodyMuted.copy(fontWeight = FontWeight.Bold),
                        color = c.heroText,
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 11.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun ThemeSelector(selected: AppTheme, onSelect: (AppTheme) -> Unit) {
    val c = LcTheme.colors
    val onAccent = if (c.isDark) c.background else Color.White
    Row(
        Modifier
            .fillMaxWidth()
            .background(c.surfaceMuted, CircleShape)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        AppTheme.entries.forEach { option ->
            val on = option == selected
            val icon = when (option) {
                AppTheme.SYSTEM -> LcIcons.Contrast
                AppTheme.LIGHT -> LcIcons.WbSunny
                AppTheme.DARK -> LcIcons.Bedtime
            }
            Row(
                Modifier
                    .weight(1f)
                    .height(40.dp)
                    .clip(CircleShape)
                    .background(if (on) c.accent else Color.Transparent)
                    .selectable(selected = on, role = Role.RadioButton) { onSelect(option) },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
            ) {
                Icon(icon, contentDescription = null, tint = if (on) onAccent else c.textMuted, modifier = Modifier.size(16.dp))
                Text(
                    option.label,
                    style = LcTheme.type.bodyMuted.copy(fontSize = 13.sp, fontWeight = if (on) FontWeight.ExtraBold else FontWeight.Bold),
                    color = if (on) onAccent else c.textMuted,
                    maxLines = 1,
                )
            }
        }
    }
}

internal val READ_SOURCES = listOf(Source.PHOTO, Source.SCREENSHOT, Source.CALENDAR, Source.LOCATION, Source.APP_USAGE, Source.AUDIO)

private fun Boolean.toAccess() = if (this) Access.GRANTED else Access.DENIED

/** Whether each source may be read. A photo library without photo locations counts as partial. */
internal fun accessOf(context: Context): Map<Source, Access> {
    val photos = Permissions.photos(context)
    return mapOf(
        Source.PHOTO to if (photos == Access.GRANTED && !Permissions.mediaLocation(context)) Access.PARTIAL else photos,
        Source.SCREENSHOT to photos,
        Source.CALENDAR to Permissions.calendar(context).toAccess(),
        Source.APP_USAGE to Permissions.usageAccess(context).toAccess(),
        Source.LOCATION to Permissions.location(context),
        Source.AUDIO to Permissions.audio(context).toAccess(),
    )
}

/** How many permissions still need the user. Photos and screenshots share one. */
internal fun missingPermissions(context: Context): Int =
    accessOf(context).count { (src, a) -> src != Source.SCREENSHOT && a != Access.GRANTED } + if (Permissions.notifications(context)) 0 else 1

@Composable
private fun AllowAllCard(missing: Int, onClick: () -> Unit) {
    val c = LcTheme.colors
    val onAccent = if (c.isDark) c.background else Color.White
    Row(
        Modifier.fillMaxWidth().background(c.accentContainer, RoundedCornerShape(20.dp)).padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(LcIcons.VerifiedUser, null, tint = c.accent, modifier = Modifier.size(20.dp))
        Text(
            "$missing permission${if (missing == 1) "" else "s"} needed",
            style = LcTheme.type.title.copy(fontSize = 14.sp),
            color = c.text,
            modifier = Modifier.weight(1f),
        )
        Box(
            Modifier.height(42.dp).clip(RoundedCornerShape(14.dp)).background(c.accent).clickable(onClick = onClick).padding(horizontal = 16.dp),
            contentAlignment = Alignment.Center,
        ) { Text("Allow all", style = LcTheme.type.bodyMuted.copy(fontSize = 14.sp, fontWeight = FontWeight.ExtraBold), color = onAccent) }
    }
}

@Composable
private fun SourceRow(source: Source, access: Access, enabled: Boolean, count: Int, onToggle: (Boolean) -> Unit, onAllow: () -> Unit) {
    val c = LcTheme.colors
    val on = access == Access.GRANTED && enabled
    val items = "${NumberFormat.getIntegerInstance(Locale.US).format(count)} item${if (count == 1) "" else "s"}"
    PlainRow(
        icon = sourceIcon(source),
        tint = when { access == Access.PARTIAL -> c.inference; on -> c.evidence; else -> c.textMuted },
        box = when { access == Access.PARTIAL -> c.inferenceContainer; on -> c.evidenceContainer; else -> c.surfaceMuted },
        title = when (source) {
            Source.AUDIO -> "Voice notes"
            Source.PHOTO, Source.SCREENSHOT -> source.label() + "s"
            else -> source.label()
        },
        subtitle = when (access) {
            Access.GRANTED -> if (enabled) items else "Paused, $items"
            Access.PARTIAL -> when (source) {
                Source.LOCATION -> "Only approximate. Switch to precise."
                Source.PHOTO, Source.SCREENSHOT -> "Only some photos, or no photo locations. Allow all."
                else -> "Partly allowed"
            }
            Access.DENIED -> when (source) {
                Source.PHOTO -> "When and where photos were taken"
                Source.SCREENSHOT -> "When screenshots were taken"
                Source.CALENDAR -> "Event titles, times and places"
                Source.APP_USAGE -> "Which apps were open, and when"
                Source.LOCATION -> "Where you stayed while tracking is on"
                else -> "When you recorded, not the audio"
            }
        },
        subtitleColor = if (access == Access.PARTIAL) c.inference else c.textMuted,
    ) {
        if (access == Access.GRANTED) LcSwitch(checked = enabled, onCheckedChange = onToggle, modifier = Modifier.semantics { contentDescription = source.label() })
        else AllowButton(if (access == Access.PARTIAL) "Fix" else "Allow", onAllow)
    }
}

@Composable
private fun AllowButton(text: String, onClick: () -> Unit) {
    val c = LcTheme.colors
    Box(
        Modifier.height(40.dp).clip(RoundedCornerShape(12.dp)).background(c.accentContainer).clickable(onClick = onClick).padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center,
    ) { Text(text, style = LcTheme.type.bodyMuted.copy(fontWeight = FontWeight.ExtraBold), color = c.accent) }
}

@Composable
private fun PlainRow(
    icon: ImageVector,
    tint: Color,
    box: Color,
    title: String,
    subtitle: String,
    subtitleColor: Color = LcTheme.colors.textMuted,
    trailing: @Composable () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(Modifier.size(40.dp).background(box, RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = tint, modifier = Modifier.size(20.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = LcTheme.type.title.copy(fontSize = 15.sp), color = LcTheme.colors.text)
            Text(subtitle, style = LcTheme.type.bodyMuted.copy(lineHeight = 17.sp), color = subtitleColor)
        }
        trailing()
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
                                    Permissions.location(context) == Access.DENIED ->
                                        onStatus("Allow location above first.")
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
    places: List<KnownPlaceEntity>,
    onStatus: (String) -> Unit,
) {
    val container = appContainer()
    val unnamed by container.database.observationDao().observeUnnamedStays(5).collectAsStateWithLifecycle(emptyList())
    val scope = rememberCoroutineScope()
    val c = LcTheme.colors
    if (unnamed.isEmpty() && places.isEmpty()) return

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            "Name these places using the same name your calendar uses so events can be matched.",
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
                                color = if (canSave) (if (c.isDark) c.background else Color.White) else c.textMuted,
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
