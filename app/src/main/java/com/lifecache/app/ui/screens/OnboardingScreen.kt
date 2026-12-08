package com.lifecache.app.ui.screens

import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.lifecache.app.R
import com.lifecache.app.data.db.Source
import com.lifecache.app.designsystem.LcTheme
import com.lifecache.app.designsystem.components.DashedCard
import com.lifecache.app.designsystem.components.IconTile
import com.lifecache.app.designsystem.components.LcCard
import com.lifecache.app.designsystem.components.LcIcons
import com.lifecache.app.designsystem.components.PrimaryButton
import com.lifecache.app.designsystem.components.SecondaryButton
import com.lifecache.app.designsystem.components.Stamp
import com.lifecache.app.designsystem.components.StatusPill
import com.lifecache.app.designsystem.components.label
import com.lifecache.app.designsystem.components.sourceIcon
import com.lifecache.app.ingest.Permissions
import com.lifecache.app.ingest.Permissions.Access
import com.lifecache.app.widget.LifeCacheWidget
import kotlinx.coroutines.launch

private const val PAGE_COUNT = 4

/**
 * 4-step UX-friendly onboarding flow:
 * 1. Welcome & on-device promise
 * 2. How LifeCache separates direct evidence from inferences & conflicts
 * 3. Non-blocking sources & permissions setup
 * 4. Choose Demo Week vs Phone Data (never deletes any tracked data)
 */
@Composable
fun OnboardingScreen(
    onSkip: () -> Unit,
    onComplete: () -> Unit,
) {
    val container = appContainer()
    val context = LocalContext.current
    val c = LcTheme.colors
    val scope = rememberCoroutineScope()
    val pager = rememberPagerState(initialPage = 0) { PAGE_COUNT }

    var refresh by remember { mutableIntStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { refresh++ }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { refresh++ }
    val ask: (Array<String>) -> Unit = { if (it.isNotEmpty()) launcher.launch(it) }
    val access = remember(refresh) { accessOf(context) }
    val notifications = remember(refresh) { Permissions.notifications(context) }
    val missing = remember(refresh) { missingPermissions(context) }

    // Default to whatever mode the user already has so replaying in Settings never flips their data silently.
    var selectedDemo by remember { mutableStateOf(container.settings.demoMode.value) }

    Column(
        Modifier
            .fillMaxSize()
            .background(c.background)
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        // Top progress pills + Skip
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f)) {
                repeat(PAGE_COUNT) { idx ->
                    val active = idx == pager.currentPage
                    val passed = idx < pager.currentPage
                    val width by animateDpAsState(if (active) 26.dp else 8.dp, tween(200), label = "dotW")
                    val color by animateColorAsState(
                        when {
                            active -> c.evidence
                            passed -> c.evidence.copy(alpha = 0.45f)
                            else -> c.outline
                        },
                        tween(200),
                        label = "dotColor",
                    )
                    Box(
                        Modifier
                            .height(8.dp)
                            .width(width)
                            .clip(CircleShape)
                            .background(color)
                            .clickable { scope.launch { pager.animateScrollToPage(idx) } },
                    )
                }
            }
            Text(
                "Skip",
                style = LcTheme.type.bodyMuted.copy(fontSize = 14.sp, fontWeight = FontWeight.Bold),
                color = c.textMuted,
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable {
                        container.settings.setOnboardingDone(true)
                        onSkip()
                    }
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            )
        }

        HorizontalPager(
            state = pager,
            modifier = Modifier.weight(1f).fillMaxWidth(),
        ) { page ->
            when (page) {
                0 -> WelcomePage()
                1 -> EvidenceVsGuessPage()
                2 -> PermissionsPage(
                    access = access,
                    notifications = notifications,
                    missing = missing,
                    onAskAll = {
                        if (missing == 1 && access[Source.APP_USAGE] != Access.GRANTED) {
                            context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
                        } else {
                            ask(Permissions.ALL)
                        }
                    },
                    onAllowSource = { src ->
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
                    onAllowNotifications = { ask(Permissions.NOTIFICATIONS) },
                )
                else -> ChooseModePage(
                    selectedDemo = selectedDemo,
                    grantedCount = access.count { (src, a) -> src != Source.SCREENSHOT && a == Access.GRANTED },
                    onSelectDemo = { selectedDemo = it },
                )
            }
        }

        // Bottom CTA row
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (pager.currentPage > 0) {
                SecondaryButton(
                    text = "Back",
                    onClick = { scope.launch { pager.animateScrollToPage(pager.currentPage - 1) } },
                    height = 52.dp,
                )
            }
            val isLast = pager.currentPage == PAGE_COUNT - 1
            PrimaryButton(
                text = when {
                    !isLast -> "Continue"
                    selectedDemo -> "Explore Demo Week"
                    else -> "Sync & Start"
                },
                icon = LcIcons.ArrowForward,
                modifier = Modifier.weight(1f),
                onClick = {
                    if (!isLast) {
                        scope.launch { pager.animateScrollToPage(pager.currentPage + 1) }
                    } else {
                        container.settings.setDemoMode(selectedDemo)
                        container.settings.setOnboardingDone(true)
                        if (!selectedDemo) {
                            container.appScope.launch {
                                container.syncOrchestrator.syncNow()
                                LifeCacheWidget.refresh(context)
                            }
                        } else {
                            LifeCacheWidget.refresh(context)
                        }
                        onComplete()
                    }
                },
            )
        }
    }
}

@Composable
private fun WelcomePage() {
    val c = LcTheme.colors
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        // Mini LifeCache Sky + Stamps preview
        Box(
            Modifier
                .fillMaxWidth()
                .height(190.dp)
                .clip(RoundedCornerShape(26.dp))
                .background(
                    Brush.verticalGradient(
                        0f to Sky.AFTERNOON.top,
                        0.52f to Sky.AFTERNOON.middle,
                        0.68f to Sky.AFTERNOON.near,
                        1f to Sky.AFTERNOON.hill,
                    ),
                ),
        ) {
            // Two tilted perforated stamps on the right
            Stamp(
                Modifier.align(Alignment.BottomEnd).padding(end = 68.dp, bottom = 22.dp).size(74.dp, 88.dp),
                edge = 5.dp, hole = 2.dp, step = 8.dp, rotation = -8f,
            ) {
                Image(painterResource(R.drawable.demo_campus), contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            }
            Stamp(
                Modifier.align(Alignment.BottomEnd).padding(end = 18.dp, bottom = 14.dp).size(78.dp, 92.dp),
                edge = 5.dp, hole = 2.dp, step = 8.dp, rotation = 7f,
            ) {
                Image(painterResource(R.drawable.demo_slides), contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            }

            Column(Modifier.align(Alignment.TopStart).padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                MintPill("On-device", dot = true)
            }
            Column(Modifier.align(Alignment.BottomStart).padding(start = 18.dp, end = 154.dp, bottom = 18.dp)) {
                Text(
                    "LifeCache",
                    style = LcTheme.type.display.copy(fontSize = 26.sp, lineHeight = 30.sp, letterSpacing = (-0.6).sp),
                    color = Color.White,
                )
                Text(
                    "Your personal experience graph",
                    style = LcTheme.type.bodyMuted.copy(fontWeight = FontWeight.SemiBold),
                    color = Color(0xFFB9DDD4),
                )
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                "Your day, rebuilt on your phone.",
                style = LcTheme.type.display.copy(fontSize = 28.sp, lineHeight = 34.sp, letterSpacing = (-0.7).sp),
                color = c.text,
            )
            Text(
                "Photos, calendar slots, voice notes, app sessions, and places—stitched into one explainable timeline.",
                style = LcTheme.type.body.copy(lineHeight = 22.sp),
                color = c.textSecondary,
            )
        }

        LcCard(radius = 20.dp) {
            HighlightRow(
                icon = LcIcons.WifiOff,
                tint = c.evidence,
                bg = c.evidenceContainer,
                title = "Zero internet permission",
                subtitle = "Everything stays locally on this device.",
            )
            HorizontalDivider(color = c.divider)
            HighlightRow(
                icon = LcIcons.AutoAwesome,
                tint = c.accent,
                bg = c.accentContainer,
                title = "Ask in plain language",
                subtitle = "Query any day, place, or event and inspect citations.",
            )
            HorizontalDivider(color = c.divider)
            HighlightRow(
                icon = LcIcons.History,
                tint = c.inference,
                bg = c.inferenceContainer,
                title = "Ready to try right away",
                subtitle = "Includes an 8-day Demo Week with zero permissions.",
            )
        }
    }
}

@Composable
private fun HighlightRow(icon: ImageVector, tint: Color, bg: Color, title: String, subtitle: String) {
    val c = LcTheme.colors
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        IconTile(icon, tint = tint, background = bg, size = 20.dp)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = LcTheme.type.title.copy(fontSize = 15.sp), color = c.text)
            Text(subtitle, style = LcTheme.type.bodyMuted, color = c.textMuted)
        }
    }
}

@Composable
private fun EvidenceVsGuessPage() {
    val c = LcTheme.colors
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                "Facts and guesses never mix.",
                style = LcTheme.type.display.copy(fontSize = 28.sp, lineHeight = 34.sp, letterSpacing = (-0.7).sp),
                color = c.text,
            )
            Text(
                "Every claim is visually coded so you always know what happened versus what was worked out.",
                style = LcTheme.type.body.copy(lineHeight = 22.sp),
                color = c.textSecondary,
            )
        }

        // 1. Solid Evidence preview
        LcCard(radius = 20.dp) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                StatusPill("Direct evidence · solid", color = c.evidence, background = c.evidenceContainer, icon = LcIcons.PhotoCamera)
                Text("Photo at Seminar Hall · 10:21", style = LcTheme.type.title, color = c.text)
                Text("Recorded directly by your phone sensor—never guessed.", style = LcTheme.type.bodyMuted, color = c.textMuted)
            }
        }

        // 2. Dashed Inference preview
        DashedCard(radius = 20.dp) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                StatusPill("Inferred · dashed · 0.70", color = c.inference, background = c.inferenceContainer, icon = LcIcons.AutoAwesome)
                Text("Likely presenting", style = LcTheme.type.title, color = c.text)
                Text("Derived from PowerPoint + voice recording during the slot.", style = LcTheme.type.bodyMuted, color = c.textSecondary)
            }
        }

        // 3. Conflict preview
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = c.conflictContainer,
            border = BorderStroke(1.dp, c.conflictBorder),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                StatusPill("Conflict · you decide", color = c.conflict, background = c.surface, icon = LcIcons.Warning)
                Text("Calendar vs. Photo GPS", style = LcTheme.type.title, color = c.text)
                Text("Disagreements are surfaced openly so you pick which source is right.", style = LcTheme.type.bodyMuted, color = c.textSecondary)
            }
        }

        Text(
            "Tap any item later to open its Why? provenance card.",
            style = LcTheme.type.bodyMuted.copy(fontWeight = FontWeight.SemiBold),
            color = c.textMuted,
            modifier = Modifier.padding(horizontal = 4.dp),
        )
    }
}

@Composable
private fun PermissionsPage(
    access: Map<Source, Access>,
    notifications: Boolean,
    missing: Int,
    onAskAll: () -> Unit,
    onAllowSource: (Source) -> Unit,
    onAllowNotifications: () -> Unit,
) {
    val c = LcTheme.colors
    val onAccent = if (c.isDark) c.background else Color.White
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                "Choose what LifeCache reads.",
                style = LcTheme.type.display.copy(fontSize = 28.sp, lineHeight = 34.sp, letterSpacing = (-0.7).sp),
                color = c.text,
            )
            Text(
                "You can allow sources now, or skip and toggle them anytime in Settings.",
                style = LcTheme.type.body.copy(lineHeight = 22.sp),
                color = c.textSecondary,
            )
        }

        if (missing > 0) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .background(c.accentContainer, RoundedCornerShape(20.dp))
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Icon(LcIcons.VerifiedUser, null, tint = c.accent, modifier = Modifier.size(20.dp))
                Text(
                    "$missing permission${if (missing == 1) "" else "s"} optional",
                    style = LcTheme.type.title.copy(fontSize = 14.sp),
                    color = c.text,
                    modifier = Modifier.weight(1f),
                )
                Box(
                    Modifier
                        .height(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(c.accent)
                        .clickable(onClick = onAskAll)
                        .padding(horizontal = 14.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("Allow all", style = LcTheme.type.bodyMuted.copy(fontWeight = FontWeight.ExtraBold), color = onAccent)
                }
            }
        } else {
            Row(
                Modifier
                    .fillMaxWidth()
                    .background(c.evidenceContainer, RoundedCornerShape(20.dp))
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(LcIcons.CheckCircle, null, tint = c.evidence, modifier = Modifier.size(20.dp))
                Text("All sources granted", style = LcTheme.type.title.copy(fontSize = 14.sp), color = c.evidenceText)
            }
        }

        LcCard(radius = 20.dp) {
            READ_SOURCES.forEachIndexed { idx, src ->
                if (idx > 0) HorizontalDivider(color = c.divider)
                val state = access.getValue(src)
                val title = when (src) {
                    Source.AUDIO -> "Voice notes"
                    Source.PHOTO, Source.SCREENSHOT -> src.label() + "s"
                    else -> src.label()
                }
                val subtitle = when (src) {
                    Source.PHOTO -> "Capture times & photo GPS"
                    Source.SCREENSHOT -> "When screenshots were taken"
                    Source.CALENDAR -> "Event titles, times & places"
                    Source.APP_USAGE -> "Which apps were open & when"
                    Source.LOCATION -> "Where you stayed while tracking"
                    else -> "Recording times, never audio contents"
                }
                PermissionRow(
                    icon = sourceIcon(src),
                    title = title,
                    subtitle = subtitle,
                    state = state,
                    onAllow = { onAllowSource(src) },
                )
            }
            if (!notifications) {
                HorizontalDivider(color = c.divider)
                PermissionRow(
                    icon = LcIcons.Notifications,
                    title = "Notifications",
                    subtitle = "Shows when live tracking is active",
                    state = Access.DENIED,
                    onAllow = onAllowNotifications,
                )
            }
        }
    }
}

@Composable
private fun PermissionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    state: Access,
    onAllow: () -> Unit,
) {
    val c = LcTheme.colors
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        IconTile(
            icon = icon,
            tint = when (state) {
                Access.GRANTED -> c.evidence
                Access.PARTIAL -> c.inference
                Access.DENIED -> c.textMuted
            },
            background = when (state) {
                Access.GRANTED -> c.evidenceContainer
                Access.PARTIAL -> c.inferenceContainer
                Access.DENIED -> c.surfaceMuted
            },
        )
        Column(Modifier.weight(1f)) {
            Text(title, style = LcTheme.type.title.copy(fontSize = 14.sp), color = c.text)
            Text(subtitle, style = LcTheme.type.bodyMuted.copy(fontSize = 12.sp), color = c.textMuted)
        }
        when (state) {
            Access.GRANTED -> StatusPill("Ready", color = c.evidence, background = c.evidenceContainer, icon = LcIcons.CheckCircle)
            Access.PARTIAL -> Box(
                Modifier
                    .height(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(c.inferenceContainer)
                    .clickable(onClick = onAllow)
                    .padding(horizontal = 12.dp),
                contentAlignment = Alignment.Center,
            ) { Text("Fix", style = LcTheme.type.label, color = c.inference) }
            Access.DENIED -> Box(
                Modifier
                    .height(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(c.accentContainer)
                    .clickable(onClick = onAllow)
                    .padding(horizontal = 12.dp),
                contentAlignment = Alignment.Center,
            ) { Text("Allow", style = LcTheme.type.label, color = c.accent) }
        }
    }
}

@Composable
private fun ChooseModePage(
    selectedDemo: Boolean,
    grantedCount: Int,
    onSelectDemo: (Boolean) -> Unit,
) {
    val c = LcTheme.colors
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                "Pick how you'd like to start.",
                style = LcTheme.type.display.copy(fontSize = 28.sp, lineHeight = 34.sp, letterSpacing = (-0.7).sp),
                color = c.text,
            )
            Text(
                "You can switch modes anytime in Settings—your tracked phone data is never deleted.",
                style = LcTheme.type.body.copy(lineHeight = 22.sp),
                color = c.textSecondary,
            )
        }

        ModeOptionCard(
            selected = selectedDemo,
            icon = LcIcons.Science,
            iconTint = c.inference,
            iconBg = c.inferenceContainer,
            title = "Explore Demo Week",
            badge = "8 synthetic days",
            description = "Walk through realistic events, inferences, and conflicts immediately with no permissions required.",
            onClick = { onSelectDemo(true) },
        )

        ModeOptionCard(
            selected = !selectedDemo,
            icon = LcIcons.Smartphone,
            iconTint = c.evidence,
            iconBg = c.evidenceContainer,
            title = "Use This Phone's Data",
            badge = "$grantedCount of 5 permission groups ready",
            description = "Sync your real photos, calendar, app usage, recordings, and tracked stays privately on-device.",
            onClick = { onSelectDemo(false) },
        )

        Row(
            Modifier
                .fillMaxWidth()
                .background(c.surfaceMuted, RoundedCornerShape(16.dp))
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(LcIcons.Lock, null, tint = c.evidence, modifier = Modifier.size(18.dp))
            Text(
                "Any existing tracked data, named places, and conflict choices stay safely preserved.",
                style = LcTheme.type.bodyMuted.copy(lineHeight = 18.sp),
                color = c.textSecondary,
            )
        }
    }
}

@Composable
private fun ModeOptionCard(
    selected: Boolean,
    icon: ImageVector,
    iconTint: Color,
    iconBg: Color,
    title: String,
    badge: String,
    description: String,
    onClick: () -> Unit,
) {
    val c = LcTheme.colors
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(22.dp),
        color = if (selected) c.surface else c.surfaceMuted.copy(alpha = 0.6f),
        border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) c.accent else c.outline),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                IconTile(icon, tint = iconTint, background = iconBg, size = 20.dp)
                Column(Modifier.weight(1f)) {
                    Text(title, style = LcTheme.type.title.copy(fontSize = 16.sp), color = c.text)
                    Text(badge, style = LcTheme.type.mono, color = if (selected) c.accent else c.textMuted)
                }
                Box(
                    Modifier
                        .size(22.dp)
                        .border(2.dp, if (selected) c.accent else c.outline, CircleShape)
                        .padding(4.dp),
                ) {
                    if (selected) Box(Modifier.fillMaxSize().background(c.accent, CircleShape))
                }
            }
            Text(description, style = LcTheme.type.bodyMuted.copy(lineHeight = 19.sp), color = c.textSecondary)
        }
    }
}
