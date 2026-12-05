package com.lifecache.app.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.lifecache.app.data.db.ObservationEntity
import com.lifecache.app.data.repo.WhyItem
import com.lifecache.app.designsystem.LcTheme
import com.lifecache.app.designsystem.components.ConfidenceBadge
import com.lifecache.app.designsystem.components.SourceChip
import com.lifecache.app.designsystem.components.Tag
import com.lifecache.app.ui.Fmt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * D4.5 "Why?" (GUIDE §12.3 #5): for evidence, what the phone recorded and what it was used in;
 * for an inference, the rule, its confidence and every signal it came from; for a conflict, both
 * sides. Each step of the provenance chain can be opened.
 */
@Composable
fun WhyScreen(itemId: String, onBack: () -> Unit, onOpenWhy: (String) -> Unit, onOpenEvent: (String) -> Unit) {
    val repo = appContainer().askRepository
    var item by remember { mutableStateOf<WhyItem?>(null) }
    var missing by remember { mutableStateOf(false) }
    LaunchedEffect(itemId) {
        item = withContext(Dispatchers.IO) { repo.why(itemId) }
        missing = item == null
    }

    LcScreen(title = "Why?", onBack = onBack) { padding ->
        val w = item
        if (w == null) {
            PlaceholderBody(padding, listOf(if (missing) "This item is gone (the day was rebuilt)." else "Loading…"))
            return@LcScreen
        }
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(LcTheme.spacing.lg),
            verticalArrangement = Arrangement.spacedBy(LcTheme.spacing.md),
        ) {
            when (w) {
                is WhyItem.Evidence -> EvidenceWhy(w, onOpenWhy, onOpenEvent)
                is WhyItem.Inferred -> InferredWhy(w, onOpenWhy, onOpenEvent)
                is WhyItem.Conflict -> ConflictWhy(w, onOpenWhy)
            }
        }
    }
}

@Composable
private fun ColumnScope.EvidenceWhy(w: WhyItem.Evidence, onOpenWhy: (String) -> Unit, onOpenEvent: (String) -> Unit) {
    val o = w.obs
    val c = LcTheme.colors
    SourceChip(o.source)
    Text(o.title, style = LcTheme.type.display, color = c.text)
    Text("Direct evidence: recorded by the phone, not inferred.", style = LcTheme.type.body, color = c.evidence)
    HorizontalDivider(color = c.outline)
    Bar("Reliability", o.reliability, "How much this kind of record is trusted on its own")
    Fact("When", Fmt.range(o.startTime, o.endTime))
    Fact("Time accuracy", Fmt.uncertainty(o.timeUncertaintySec) + uncertaintyNote(o))
    o.placeId?.let { w.placeLabels[it] }?.let { Fact("Place", it) }
    if (o.lat != null && o.lng != null) Fact("GPS", "%.4f, %.4f".format(o.lat, o.lng) + (o.accuracyM?.let { " (± ${it.toInt()} m)" } ?: ""))
    o.text?.let { Fact("Details", it) }
    o.appCategory?.let { Fact("App category", it.name.lowercase()) }
    Fact("Original item", o.sourceUri)
    Fact("Dataset", if (o.dataset.name == "DEMO") "Demo (synthetic)" else "This phone")

    Section("Provenance")
    Chain(listOf("Original item on the phone", "This evidence") + w.usedInEvents.map { "Event: ${it.title}" })
    if (w.usedInEvents.isNotEmpty()) {
        Section("Supports")
        w.usedInEvents.forEach { e -> Link("${e.title} · ${Fmt.range(e.start, e.end)}") { onOpenEvent(e.id) } }
    }
    if (w.usedInInferences.isNotEmpty()) {
        Section("Used by inferences")
        w.usedInInferences.forEach { i -> Link("${inferenceTitle(i.kind)} (${"%.0f".format(i.confidence * 100)}%)") { onOpenWhy(i.id) } }
    }
    if (w.conflicts.isNotEmpty()) {
        Section("Involved in conflicts")
        w.conflicts.forEach { k -> Link(k.explanation) { onOpenWhy(k.id) } }
    }
}

@Composable
private fun ColumnScope.InferredWhy(w: WhyItem.Inferred, onOpenWhy: (String) -> Unit, onOpenEvent: (String) -> Unit) {
    val i = w.inference
    val c = LcTheme.colors
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(LcTheme.spacing.sm)) {
        Tag("Inferred")
        ConfidenceBadge(i.confidence)
    }
    Text(inferenceTitle(i.kind), style = LcTheme.type.display, color = c.text)
    Text("Worked out by a fixed rule from the signals below. Not recorded directly.", style = LcTheme.type.body, color = c.inference)
    HorizontalDivider(color = c.outline)
    Fact("When", Fmt.range(i.start, i.end))
    Fact("Rule", i.ruleId)
    Fact("Why", i.explanation)
    Bar("Confidence", i.confidence, "Set by the rule and the signals' reliability")

    Section("Derived from ${w.sources.size} signal${if (w.sources.size == 1) "" else "s"}")
    w.sources.forEach { o -> SourceRow(o, w.placeLabels) { onOpenWhy(o.id) } }

    Section("Provenance")
    Chain(listOf("${w.sources.size} original items", "${w.sources.size} pieces of evidence", "Rule ${i.ruleId}", "This inference") + listOfNotNull(w.event?.let { "Event: ${it.title}" }))
    w.event?.let { e -> Link("Open ${e.title}") { onOpenEvent(e.id) } }
}

@Composable
private fun ColumnScope.ConflictWhy(w: WhyItem.Conflict, onOpenWhy: (String) -> Unit) {
    val c = LcTheme.colors
    Text("⚠ Sources disagree", style = LcTheme.type.label, color = c.conflict)
    Text(w.contradiction.kind.replace('_', ' ').lowercase().replaceFirstChar { it.uppercase() }, style = LcTheme.type.display, color = c.text)
    Text(w.contradiction.explanation, style = LcTheme.type.body, color = c.text)
    Text("Shown, never silently resolved. Pick which is right on the event screen.", style = LcTheme.type.bodyMuted, color = c.textMuted)
    Section("The sources")
    w.sides.forEach { o -> SourceRow(o, w.placeLabels) { onOpenWhy(o.id) } }
}

@Composable
private fun SourceRow(o: ObservationEntity, places: Map<String, String>, onClick: () -> Unit) {
    val c = LcTheme.colors
    Column(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(LcTheme.spacing.sm)) {
            SourceChip(o.source)
            Text(o.title, style = LcTheme.type.body, color = c.text, modifier = Modifier.weight(1f))
            Text("›", style = LcTheme.type.title, color = c.textMuted)
        }
        Text(
            listOfNotNull(Fmt.range(o.startTime, o.endTime), o.placeId?.let { places[it] }, Fmt.uncertainty(o.timeUncertaintySec)).joinToString(" · "),
            style = LcTheme.type.mono, color = c.textMuted,
        )
        LinearProgressIndicator(progress = { o.reliability.toFloat() }, modifier = Modifier.fillMaxWidth(), color = c.evidence, trackColor = c.surfaceMuted)
    }
}

/** "A → B → C", the chain from the phone's original item to what was built from it. */
@Composable
private fun Chain(steps: List<String>) {
    Text(steps.joinToString("  →  "), style = LcTheme.type.bodyMuted, color = LcTheme.colors.text)
}

@Composable
private fun Bar(label: String, value: Double, hint: String) {
    val c = LcTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(Modifier.fillMaxWidth()) {
            Text(label, style = LcTheme.type.label, color = c.textMuted, modifier = Modifier.weight(1f))
            Text("%.2f".format(value), style = LcTheme.type.mono, color = c.text)
        }
        LinearProgressIndicator(progress = { value.toFloat() }, modifier = Modifier.fillMaxWidth(), color = c.evidence, trackColor = c.surfaceMuted)
        Text(hint, style = LcTheme.type.bodyMuted, color = c.textMuted)
    }
}

@Composable
private fun Section(text: String) {
    Text(text, style = LcTheme.type.label, color = LcTheme.colors.textMuted, modifier = Modifier.padding(top = LcTheme.spacing.sm))
}

@Composable
private fun Link(text: String, onClick: () -> Unit) {
    Text("$text  ›", style = LcTheme.type.body, color = LcTheme.colors.accent, modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 4.dp))
}

@Composable
private fun Fact(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(LcTheme.spacing.md)) {
        Text(label, style = LcTheme.type.label, color = LcTheme.colors.textMuted, modifier = Modifier.weight(0.35f))
        Text(value, style = LcTheme.type.body, color = LcTheme.colors.text, modifier = Modifier.weight(0.65f))
    }
}

private fun uncertaintyNote(o: ObservationEntity): String = when {
    o.timeUncertaintySec <= 2 -> " (camera/app clock)"
    o.timeUncertaintySec <= 60 -> " (gallery time)"
    o.timeUncertaintySec <= 300 && o.source.name == "LOCATION" -> " (stay point edges)"
    else -> " (file time only)"
}
