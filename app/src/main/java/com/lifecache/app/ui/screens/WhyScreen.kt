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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.lifecache.app.data.db.ObservationEntity
import com.lifecache.app.designsystem.LcTheme
import com.lifecache.app.designsystem.components.SourceChip
import com.lifecache.app.ui.Fmt

/**
 * "Why?" view. Day 1: the raw facts behind one observation.
 * Day 4 (D4.5) turns this into the full drawer: reliability bars, rule, provenance chain.
 */
@Composable
fun WhyScreen(itemId: String, onBack: () -> Unit) {
    val repo = appContainer().timelineRepository
    var obs by remember { mutableStateOf<ObservationEntity?>(null) }
    LaunchedEffect(itemId) { obs = repo.observation(itemId) }

    LcScreen(title = "Why?", onBack = onBack) { padding ->
        val o = obs
        if (o == null) {
            PlaceholderBody(padding, listOf("Loading…"))
            return@LcScreen
        }
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(LcTheme.spacing.lg),
            verticalArrangement = Arrangement.spacedBy(LcTheme.spacing.md),
        ) {
            SourceChip(o.source)
            Text(o.title, style = LcTheme.type.display, color = LcTheme.colors.text)
            Text("Direct evidence: recorded by the phone, not inferred.", style = LcTheme.type.body, color = LcTheme.colors.evidence)
            HorizontalDivider(color = LcTheme.colors.outline)
            Fact("When", Fmt.range(o.startTime, o.endTime))
            Fact("Time accuracy", Fmt.uncertainty(o.timeUncertaintySec))
            Fact("Reliability", "%.2f".format(o.reliability))
            if (o.lat != null && o.lng != null) Fact("GPS", "%.4f, %.4f".format(o.lat, o.lng))
            o.text?.let { Fact("Details", it) }
            o.appCategory?.let { Fact("App category", it.name.lowercase()) }
            Fact("Original item", o.sourceUri)
            Fact("Dataset", o.dataset.name)
        }
    }
}

@Composable
private fun Fact(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(LcTheme.spacing.md)) {
        Text(label, style = LcTheme.type.label, color = LcTheme.colors.textMuted, modifier = Modifier.weight(0.35f))
        Text(value, style = LcTheme.type.body, color = LcTheme.colors.text, modifier = Modifier.weight(0.65f))
    }
}
