package com.lifecache.app.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.lifecache.app.designsystem.LcTheme
import com.lifecache.app.ingest.Permissions
import com.lifecache.app.ingest.Permissions.Access

/** Onboarding & permissions (D2.1). Every permission says why before it's requested. */
@Composable
fun OnboardingScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    // Bumped on resume and after every request, so statuses re-read from the system.
    var refresh by remember { mutableIntStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { refresh++ }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { refresh++ }
    fun ask(vararg perms: Array<String>) {
        val all = perms.flatMap { it.toList() }.toTypedArray()
        if (all.isNotEmpty()) launcher.launch(all)
    }

    val s = LcTheme.spacing
    val c = LcTheme.colors

    LcScreen(title = "Permissions", onBack = onBack) { padding ->
      // key(refresh): re-read every status from the system after a resume or a request.
      key(refresh) {
        val photos = Permissions.photos(context)
        val location = Permissions.location(context)
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(s.lg),
            verticalArrangement = Arrangement.spacedBy(s.md),
        ) {
            Text(
                "LifeCache has no internet permission. Nothing you allow here can leave this phone.",
                style = LcTheme.type.body, color = c.text,
            )
            Button(onClick = {
                ask(Permissions.LOCATION, Permissions.NOTIFICATIONS, Permissions.PHOTOS, Permissions.MEDIA_LOCATION,
                    Permissions.AUDIO, Permissions.CALENDAR)
            }) { Text("Allow all at once") }

            PermissionRow(
                title = "Location (precise)",
                why = "Records where you stayed while tracking is on. Choose \"Precise\" and \"While using the app\".",
                state = location,
                partialNote = "Only approximate location: rooms and buildings can't be told apart. Switch to Precise.",
            ) { ask(Permissions.LOCATION) }
            PermissionRow(
                title = "Notifications",
                why = "Shows the tracking notification, so you can see tracking is still running.",
                state = Permissions.notifications(context).toAccess(),
            ) { ask(Permissions.NOTIFICATIONS) }
            PermissionRow(
                title = "Photos (Allow all)",
                why = "Reads when and where photos and screenshots were taken. Never the picture itself.",
                state = photos,
                partialNote = "Only selected photos are shared. Tap and choose \"Allow all\".",
            ) { ask(Permissions.PHOTOS) }
            PermissionRow(
                title = "Photo location",
                why = "Lets LifeCache read the GPS stored inside photos.",
                state = Permissions.mediaLocation(context).toAccess(),
            ) { ask(Permissions.MEDIA_LOCATION) }
            PermissionRow(
                title = "Audio recordings",
                why = "Reads when voice notes were recorded and how long they are. Not the audio.",
                state = Permissions.audio(context).toAccess(),
            ) { ask(Permissions.AUDIO) }
            PermissionRow(
                title = "Calendar",
                why = "Reads event titles, times and locations.",
                state = Permissions.calendar(context).toAccess(),
            ) { ask(Permissions.CALENDAR) }
            PermissionRow(
                title = "Usage access",
                why = "Shows which apps were open and when (e.g. slides, then WhatsApp). Turn on LifeCache in the list that opens.",
                state = Permissions.usageAccess(context).toAccess(),
                buttonText = "Open settings",
            ) { context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) }

            Text(
                "If a button does nothing, Android has stopped asking. Use App settings → Permissions instead.",
                style = LcTheme.type.bodyMuted, color = c.textMuted,
            )
            OutlinedButton(onClick = { openAppSettings(context) }) { Text("App settings") }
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

@Composable
private fun PermissionRow(
    title: String,
    why: String,
    state: Access,
    partialNote: String? = null,
    buttonText: String = "Allow",
    onRequest: () -> Unit,
) {
    val c = LcTheme.colors
    val s = LcTheme.spacing
    val (statusText, statusColor) = when (state) {
        Access.GRANTED -> "Allowed" to c.evidence
        Access.PARTIAL -> "Partly allowed" to c.inference
        Access.DENIED -> "Not allowed" to c.textMuted
    }
    Column(
        Modifier.fillMaxWidth()
            .border(1.dp, if (state == Access.GRANTED) c.evidence else c.outline, RoundedCornerShape(LcTheme.shapes.card))
            .padding(s.md),
        verticalArrangement = Arrangement.spacedBy(s.xs),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(title, style = LcTheme.type.title, color = c.text, modifier = Modifier.weight(1f))
            Text(statusText, style = LcTheme.type.label, color = statusColor)
        }
        Text(why, style = LcTheme.type.bodyMuted, color = c.textMuted)
        if (state == Access.PARTIAL && partialNote != null) {
            Text(partialNote, style = LcTheme.type.bodyMuted, color = c.inference)
        }
        if (state != Access.GRANTED) {
            OutlinedButton(onClick = onRequest) { Text(buttonText) }
        }
    }
}
