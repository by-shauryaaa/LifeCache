package com.lifecache.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lifecache.app.data.db.InferenceEntity
import com.lifecache.app.data.db.ObservationEntity
import com.lifecache.app.data.db.Source
import com.lifecache.app.data.repo.WhyItem
import com.lifecache.app.designsystem.LcTheme
import com.lifecache.app.designsystem.components.Chevron
import com.lifecache.app.designsystem.components.DashedCard
import com.lifecache.app.designsystem.components.FactRow
import com.lifecache.app.designsystem.components.LcCard
import com.lifecache.app.designsystem.components.LcIcons
import com.lifecache.app.designsystem.components.ListCard
import com.lifecache.app.designsystem.components.ListRow
import com.lifecache.app.designsystem.components.SectionLabel
import com.lifecache.app.designsystem.components.StatusPill
import com.lifecache.app.designsystem.components.Thumbnail
import com.lifecache.app.designsystem.components.dashedBorder
import com.lifecache.app.designsystem.components.eventIcon
import com.lifecache.app.designsystem.components.inferenceIcon
import com.lifecache.app.designsystem.components.label
import com.lifecache.app.designsystem.components.mediaOf
import com.lifecache.app.designsystem.components.observationIcon
import com.lifecache.app.designsystem.components.sourceIcon
import com.lifecache.app.engine.InferenceRules
import com.lifecache.app.ui.Fmt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * "Why?" (`WhyEvidence.dc.html`, `WhyInference.dc.html`, plus Conflict variant in the same style):
 * full provenance for any recorded observation, inferred claim, or contradiction.
 */
@Composable
fun WhyScreen(itemId: String, onBack: () -> Unit, onOpenWhy: (String) -> Unit, onOpenEvent: (String) -> Unit) {
    val repo = appContainer().askRepository
    var item by remember(itemId) { mutableStateOf<WhyItem?>(null) }
    var missing by remember(itemId) { mutableStateOf(false) }
    LaunchedEffect(itemId) {
        item = withContext(Dispatchers.IO) { repo.why(itemId) }
        missing = item == null
    }

    LcScreen(title = "Why?", onBack = onBack, quietTitle = true) { padding ->
        val w = item
        if (w == null) {
            PlaceholderBody(padding, listOf(if (missing) "This item is gone (the day was rebuilt)." else "Loading…"))
            return@LcScreen
        }
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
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
    val media = mediaOf(o)
    if (media != null) {
        Box(Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 6.dp), contentAlignment = Alignment.Center) {
            Thumbnail(
                media = media,
                size = 220.dp,
                height = 250.dp,
                edge = 9.dp,
                hole = 3.dp,
                step = 10.dp,
                rotation = -2f,
                badge = o.title,
            )
        }
    }

    Column(Modifier.padding(horizontal = 4.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        StatusPill(
            text = "${o.source.label()} · recorded",
            color = c.evidence,
            background = c.evidenceContainer,
            icon = sourceIcon(o.source),
        )
        Text(
            o.text?.takeIf { o.source == Source.PHOTO || o.source == Source.SCREENSHOT } ?: o.title,
            style = LcTheme.type.display.copy(fontSize = 24.sp, lineHeight = 30.sp, letterSpacing = (-0.5).sp),
            color = c.text,
        )
        Text(
            "Direct evidence: recorded by the phone, not inferred.",
            style = LcTheme.type.body.copy(fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium),
            color = c.textSecondary,
        )
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionLabel("Provenance")
        val facts = buildList {
            add("Taken" to "${Fmt.day(o.dayKey)}, ${Fmt.range(o.startTime, o.endTime)}")
            val where = listOfNotNull(
                o.placeId?.let { w.placeLabels[it] },
                if (o.lat != null && o.lng != null) "%.4f, %.4f".format(o.lat, o.lng) else null,
            ).joinToString(" · ")
            if (where.isNotEmpty()) add("Where" to where)
            add("Time accuracy" to (Fmt.uncertainty(o.timeUncertaintySec) + uncertaintyNote(o)))
            add("Reliability" to "%.2f".format(o.reliability))
            o.appCategory?.let { add("Category" to it.name.lowercase()) }
            o.text?.takeIf { o.source != Source.PHOTO && o.source != Source.SCREENSHOT }?.let { add("Details" to it) }
            add("Source" to sourceLabel(o))
        }
        LcCard(radius = 18.dp) {
            Column(Modifier.padding(horizontal = 14.dp, vertical = 4.dp)) {
                facts.forEachIndexed { idx, (label, value) ->
                    if (idx > 0) HorizontalDivider(color = c.divider)
                    FactRow(label, value)
                }
            }
        }
    }

    if (w.usedInEvents.isNotEmpty()) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SectionLabel("Supports")
            w.usedInEvents.forEach { e ->
                LcCard(radius = 18.dp, onClick = { onOpenEvent(e.id) }) {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(eventIcon(e.title), null, tint = c.evidence, modifier = Modifier.size(18.dp))
                        Text(e.title, style = LcTheme.type.bodyMuted.copy(fontSize = 14.sp, fontWeight = FontWeight.Bold), color = c.text, modifier = Modifier.weight(1f))
                        Chevron()
                    }
                }
            }
        }
    }

    if (w.usedInInferences.isNotEmpty()) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SectionLabel("Used by inferences")
            w.usedInInferences.forEach { inf ->
                DashedCard(radius = 18.dp, onClick = { onOpenWhy(inf.id) }) {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(inferenceIcon(inf.kind), null, tint = c.inference, modifier = Modifier.size(18.dp))
                        Text(inferenceTitle(inf.kind), style = LcTheme.type.bodyMuted.copy(fontSize = 14.sp, fontWeight = FontWeight.Bold), color = c.text, modifier = Modifier.weight(1f))
                        Chevron()
                    }
                }
            }
        }
    }

    if (w.conflicts.isNotEmpty()) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SectionLabel("Involved in conflicts")
            w.conflicts.forEach { k ->
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = c.conflictContainer,
                    border = BorderStroke(1.dp, c.conflictBorder),
                    onClick = { onOpenWhy(k.id) },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(LcIcons.Warning, null, tint = c.conflict, modifier = Modifier.size(18.dp))
                        Text(k.explanation, style = LcTheme.type.bodyMuted.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold), color = c.text, modifier = Modifier.weight(1f))
                        Chevron()
                    }
                }
            }
        }
    }
}

@Composable
private fun ColumnScope.InferredWhy(w: WhyItem.Inferred, onOpenWhy: (String) -> Unit, onOpenEvent: (String) -> Unit) {
    val i = w.inference
    val c = LcTheme.colors

    DashedCard(radius = 22.dp) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatusPill(
                    text = "Inferred · rule ${shortRuleCode(i.ruleId)}",
                    color = c.inference,
                    background = c.inferenceContainer,
                    icon = LcIcons.AutoAwesome,
                )
                Spacer(Modifier.weight(1f))
                Text("%.2f".format(i.confidence), style = LcTheme.type.mono.copy(fontWeight = FontWeight.ExtraBold), color = c.inference)
            }
            Text(
                inferenceTitle(i.kind),
                style = LcTheme.type.display.copy(fontSize = 24.sp, lineHeight = 30.sp, letterSpacing = (-0.5).sp),
                color = c.text,
            )
            Text(
                "${i.explanation} Worked out by a fixed rule, not recorded directly.",
                style = LcTheme.type.body.copy(fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium),
                color = c.textSecondary,
            )
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionLabel("How it was worked out")
        val steps = ruleFlowSteps(i, w.sources)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            steps.forEach { step ->
                Text(
                    step,
                    style = LcTheme.type.label,
                    color = c.text,
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(c.surface)
                        .border(1.dp, c.outline, RoundedCornerShape(10.dp))
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                )
                Icon(LcIcons.ArrowForward, null, tint = c.textSubtle, modifier = Modifier.size(16.dp))
            }
            Text(
                inferenceTitle(i.kind).removePrefix("Likely ").replaceFirstChar { it.uppercase() },
                style = LcTheme.type.label,
                color = c.inference,
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(c.inferenceContainer)
                    .dashedBorder(c.inferenceBorder, 10.dp)
                    .padding(horizontal = 10.dp, vertical = 8.dp),
            )
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionLabel("Derived from ${w.sources.size} signal${if (w.sources.size == 1) "" else "s"}")
        ListCard(
            radius = 18.dp,
            rows = w.sources.map { o ->
                {
                    ListRow(
                        title = o.title,
                        subtitle = "${o.source.label()} · ${Fmt.range(o.startTime, o.endTime)}",
                        icon = observationIcon(o),
                        iconTint = c.evidence,
                        iconBackground = c.evidenceContainer,
                        onClick = { onOpenWhy(o.id) },
                    )
                }
            },
        )
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionLabel("Confidence")
        LcCard(radius = 18.dp) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Rule base", style = LcTheme.type.bodyMuted.copy(fontWeight = FontWeight.SemiBold), color = c.textMuted, modifier = Modifier.weight(1f))
                    Text("%.2f".format(i.confidence), style = LcTheme.type.mono.copy(fontSize = 13.sp, fontWeight = FontWeight.ExtraBold), color = c.text)
                }
                Box(Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)).background(c.surfaceMuted)) {
                    Box(Modifier.fillMaxWidth(i.confidence.toFloat().coerceIn(0f, 1f)).fillMaxHeight().clip(RoundedCornerShape(3.dp)).background(c.inferenceBorder))
                }
                Text(
                    ruleNote(i.ruleId),
                    style = LcTheme.type.label.copy(lineHeight = 17.sp, fontWeight = FontWeight.Medium),
                    color = c.textMuted,
                )
            }
        }
    }

    w.event?.let { e ->
        Row(
            Modifier.clickable { onOpenEvent(e.id) }.padding(4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text("Open the event", style = LcTheme.type.bodyMuted.copy(fontSize = 14.sp, fontWeight = FontWeight.Bold), color = c.accent)
            Icon(LcIcons.ArrowForward, null, tint = c.accent, modifier = Modifier.size(18.dp))
        }
    }
}

/** Conflict variant in the exact same style as WhyInference, using conflict red instead of amber. */
@Composable
private fun ColumnScope.ConflictWhy(w: WhyItem.Conflict, onOpenWhy: (String) -> Unit) {
    val c = LcTheme.colors
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = c.conflictContainer,
        border = BorderStroke(1.5.dp, c.conflict),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            StatusPill(
                text = "Conflict · sources disagree",
                color = c.conflict,
                background = c.surface,
                icon = LcIcons.Warning,
            )
            Text(
                w.contradiction.kind.replace('_', ' ').lowercase().replaceFirstChar { it.uppercase() },
                style = LcTheme.type.display.copy(fontSize = 24.sp, lineHeight = 30.sp, letterSpacing = (-0.5).sp),
                color = c.text,
            )
            Text(
                "${w.contradiction.explanation} Shown, never silently resolved. Pick which is right on the event screen.",
                style = LcTheme.type.body.copy(fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium),
                color = c.textSecondary,
            )
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionLabel("The sources (${w.sides.size})")
        ListCard(
            radius = 18.dp,
            rows = w.sides.map { o ->
                {
                    ListRow(
                        title = o.title,
                        subtitle = listOfNotNull(o.source.label(), Fmt.range(o.startTime, o.endTime), o.placeId?.let { w.placeLabels[it] }).joinToString(" · "),
                        icon = observationIcon(o),
                        iconTint = c.conflict,
                        iconBackground = c.conflictContainer,
                        onClick = { onOpenWhy(o.id) },
                    )
                }
            },
        )
    }
}

private fun shortRuleCode(ruleId: String): String = ruleId.substringBefore('_')

private fun ruleFlowSteps(i: InferenceEntity, sources: List<ObservationEntity>): List<String> = when (i.kind) {
    InferenceRules.PAID -> if (sources.size >= 2) listOfNotNull(sources[0].title, "${sources[1].title} within 15 min", sources.getOrNull(2)?.let { "back in ${it.title}" }) else sources.map { it.title }
    InferenceRules.RIDE -> sources.map { it.title }.distinct().take(2)
    InferenceRules.ALARMS -> listOf("${sources.firstOrNull()?.title ?: "Clock"} ×${sources.size}", "04:00 – 11:00")
    InferenceRules.SHARED_DOCUMENT -> if (sources.size >= 2) listOf("${sources[0].title} ≥ 2 min", "${sources[1].title} ≤ 3 min") else sources.map { it.title }
    InferenceRules.PRESENTING -> sources.map { it.source.label() }.distinct().take(3)
    InferenceRules.TRAVEL -> listOf("Stay A", "Stay B").let { base ->
        val nav = sources.firstOrNull { it.source == Source.APP_USAGE }?.title
        if (nav != null) base + nav else base
    }
    else -> sources.map { it.title }.distinct().take(3)
}

private fun ruleNote(ruleId: String): String = when {
    ruleId.startsWith("R6") -> "Skipped when another errand app opens within 10 min of the payment, so the payment can't be pinned on the wrong one."
    ruleId.startsWith("R4") -> "Only fires when a docs/slides app is open ≥ 2 min, a chat/mail app opens ≤ 3 min after inside a slot or visit, and you aren't app-hopping."
    ruleId.startsWith("R7") -> "Opening a ride app alone doesn't trigger this: it requires a payment after it or a real change of place."
    ruleId.startsWith("R8") -> "Requires at least 2 morning Clock opens within 90 min between 04:00 and 11:00."
    else -> "Set deterministically by rule $ruleId and the reliability of its supporting signals."
}

private fun sourceLabel(o: ObservationEntity): String = when {
    o.dataset.name == "DEMO" -> "Demo (synthetic)"
    o.source == Source.PHOTO || o.source == Source.SCREENSHOT || o.source == Source.AUDIO -> "MediaStore · ${o.sourceUri.take(36)}"
    o.source == Source.APP_USAGE -> "UsageStats · ${o.sourceUri.removePrefix("package:")}"
    else -> o.sourceUri
}

private fun uncertaintyNote(o: ObservationEntity): String = when {
    o.timeUncertaintySec <= 2 -> " (camera/app clock)"
    o.timeUncertaintySec <= 60 -> " (gallery time)"
    o.timeUncertaintySec <= 300 && o.source.name == "LOCATION" -> " (stay point edges)"
    else -> " (file time only)"
}
