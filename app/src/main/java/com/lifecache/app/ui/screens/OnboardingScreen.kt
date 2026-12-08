package com.lifecache.app.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.lifecache.app.designsystem.LcTheme
import com.lifecache.app.designsystem.components.IconTile
import com.lifecache.app.designsystem.components.LcCard
import com.lifecache.app.designsystem.components.LcIcons
import com.lifecache.app.designsystem.components.PrimaryButton
import com.lifecache.app.designsystem.components.SecondaryButton
import com.lifecache.app.ingest.Permissions
import com.lifecache.app.ingest.Permissions.Access

/**
 * Onboarding & permissions (`Onboarding.dc.html`): hero + privacy banner, "Allow all at once" CTA,
 * one unified permissions ListCard, and App settings fallback.
 */
@Composable
fun OnboardingScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    var refresh by remember { mutableIntStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { refresh++ }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { refresh++ }
    fun ask(vararg perms: Array<String>) {
        val all = perms.flatMap { it.toList() }.toTypedArray()
        if (all.isNotEmpty()) launcher.launch(all)
    }

    val c = LcTheme.colors
    LcScreen(title = "Permissions", onBack = onBack, quietTitle = true) { padding ->
        key(refresh) {
            val photos = Permissions.photos(context)
            val location = Permissions.location(context)
            Column(
                Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .verticalScroll(rememberScrollState())
                    .padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Column(Modifier.padding(horizontal = 4.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Let LifeCache read\nyour day.",
                        style = LcTheme.type.display.copy(fontSize = 28.sp, lineHeight = 34.sp, letterSpacing = (-0.7).sp),
                        color = c.text,
                    )
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(c.evidenceContainer)
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Icon(LcIcons.WifiOff, null, tint = c.evidence, modifier = Modifier.size(18.dp))
                        Text(
                            "LifeCache has no internet permission. Nothing you allow here can leave this phone.",
                            style = LcTheme.type.bodyMuted.copy(lineHeight = 18.sp, fontWeight = FontWeight.SemiBold),
                            color = c.evidenceText,
                        )
                    }
                }

                PrimaryButton(
                    text = "Allow all at once",
                    onClick = {
                        ask(
                            Permissions.LOCATION, Permissions.NOTIFICATIONS, Permissions.PHOTOS,
                            Permissions.MEDIA_LOCATION, Permissions.AUDIO, Permissions.CALENDAR,
                        )
                    },
                )

                val items = listOf(
                    PermSpec(
                        icon = LcIcons.LocationOn,
                        title = "Location (precise)",
                        why = "Records where you stayed while tracking is on.",
                        state = location,
                        partialNote = "Only approximate location: switch to Precise so rooms and buildings can be told apart.",
                        onClick = { ask(Permissions.LOCATION) },
                    ),
                    PermSpec(
                        icon = LcIcons.PhotoLibrary,
                        title = "Photos (Allow all)",
                        why = "Reads when and where photos and screenshots were taken, and shows them as stamps.",
                        state = photos,
                        partialNote = "Only selected photos are shared. Tap and choose “Allow all”.",
                        onClick = { ask(Permissions.PHOTOS) },
                    ),
                    PermSpec(
                        icon = LcIcons.Place,
                        title = "Photo location",
                        why = "Lets LifeCache read the GPS stored inside photos.",
                        state = Permissions.mediaLocation(context).toAccess(),
                        onClick = { ask(Permissions.MEDIA_LOCATION) },
                    ),
                    PermSpec(
                        icon = LcIcons.Mic,
                        title = "Audio recordings",
                        why = "Reads when voice notes were recorded and how long they are. Not the audio.",
                        state = Permissions.audio(context).toAccess(),
                        onClick = { ask(Permissions.AUDIO) },
                    ),
                    PermSpec(
                        icon = LcIcons.CalendarMonth,
                        title = "Calendar",
                        why = "Reads event titles, times, locations and which calendar they're in.",
                        state = Permissions.calendar(context).toAccess(),
                        onClick = { ask(Permissions.CALENDAR) },
                    ),
                    PermSpec(
                        icon = LcIcons.Apps,
                        title = "Usage access",
                        why = "Shows which apps were open and when. Turn on LifeCache in the list that opens.",
                        state = Permissions.usageAccess(context).toAccess(),
                        buttonText = "Open settings",
                        onClick = { context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) },
                    ),
                    PermSpec(
                        icon = LcIcons.Notifications,
                        title = "Notifications",
                        why = "Shows that tracking is still running.",
                        state = Permissions.notifications(context).toAccess(),
                        onClick = { ask(Permissions.NOTIFICATIONS) },
                    ),
                )

                LcCard(radius = 20.dp) {
                    items.forEachIndexed { idx, item ->
                        if (idx > 0) HorizontalDivider(color = c.divider)
                        PermissionItemRow(item)
                    }
                }

                Text(
                    "If a button does nothing, Android has stopped asking. Use App settings → Permissions instead.",
                    style = LcTheme.type.label.copy(lineHeight = 17.sp, fontWeight = FontWeight.Medium),
                    color = c.textMuted,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )

                SecondaryButton(
                    text = "App settings",
                    onClick = { openAppSettings(context) },
                    modifier = Modifier.fillMaxWidth(),
                    height = 46.dp,
                )
            }
        }
    }
}

private data class PermSpec(
    val icon: ImageVector,
    val title: String,
    val why: String,
    val state: Access,
    val partialNote: String? = null,
    val buttonText: String = "Allow",
    val onClick: () -> Unit,
)

@Composable
private fun PermissionItemRow(item: PermSpec) {
    val c = LcTheme.colors
    val (tint, bg, statusLabel) = when (item.state) {
        Access.GRANTED -> Triple(c.evidence, c.evidenceContainer, "Allowed")
        Access.PARTIAL -> Triple(c.inference, c.inferenceContainer, "Partly allowed")
        Access.DENIED -> Triple(c.textMuted, c.surfaceMuted, "Not allowed")
    }
    Row(
        Modifier.fillMaxWidth().padding(14.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.Top,
    ) {
        IconTile(item.icon, tint = tint, background = bg)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(item.title, style = LcTheme.type.bodyMuted.copy(fontSize = 14.sp, fontWeight = FontWeight.Bold), color = c.text, modifier = Modifier.weight(1f))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    if (item.state == Access.GRANTED) Icon(LcIcons.CheckCircle, null, tint = tint, modifier = Modifier.size(15.dp))
                    Text(statusLabel, style = LcTheme.type.label.copy(fontSize = 11.sp), color = tint)
                }
            }
            Text(item.why, style = LcTheme.type.label.copy(lineHeight = 17.sp, fontWeight = FontWeight.Medium), color = c.textMuted)
            if (item.state == Access.PARTIAL && item.partialNote != null) {
                Text(item.partialNote, style = LcTheme.type.label.copy(lineHeight = 17.sp, fontWeight = FontWeight.SemiBold), color = c.inference)
            }
            if (item.state != Access.GRANTED) {
                Box(
                    Modifier
                        .padding(top = 2.dp)
                        .height(36.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(c.surface)
                        .border(1.dp, c.outline, RoundedCornerShape(10.dp))
                        .clickable(onClick = item.onClick)
                        .padding(horizontal = 14.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(item.buttonText, style = LcTheme.type.label, color = c.text)
                }
            }
        }
    }
}

private fun Boolean.toAccess() = if (this) Access.GRANTED else Access.DENIED

private fun openAppSettings(context: Context) {
    context.startActivity(
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
    )
}
