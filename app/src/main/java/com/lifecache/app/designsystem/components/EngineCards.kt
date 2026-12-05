package com.lifecache.app.designsystem.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.lifecache.app.designsystem.LcTheme
import com.lifecache.app.engine.Scorer

/** "High · 0.91": how sure the engine is (GUIDE §12.2). Low confidence reads as a warning. */
@Composable
fun ConfidenceBadge(confidence: Double, modifier: Modifier = Modifier) {
    val c = LcTheme.colors
    val (fg, bg) = when {
        confidence >= 0.75 -> c.evidence to c.evidenceContainer
        confidence >= 0.5 -> c.inference to c.inferenceContainer
        else -> c.conflict to c.conflictContainer
    }
    Text(
        "${Scorer.label(confidence)} · ${"%.2f".format(confidence)}",
        style = LcTheme.type.label,
        color = fg,
        modifier = modifier
            .background(bg, RoundedCornerShape(LcTheme.shapes.chip))
            .padding(horizontal = LcTheme.spacing.sm, vertical = 3.dp),
    )
}

/** A small rounded tag. */
@Composable
fun Tag(text: String, modifier: Modifier = Modifier) {
    val c = LcTheme.colors
    Text(
        text,
        style = LcTheme.type.label,
        color = c.textMuted,
        modifier = modifier
            .background(c.surfaceMuted, RoundedCornerShape(LcTheme.shapes.chip))
            .padding(horizontal = LcTheme.spacing.sm, vertical = 3.dp),
    )
}

/**
 * One event on the timeline: what the engine grouped from evidence. Solid border (it is built
 * from evidence), with its confidence and a conflict tag when sources disagree.
 */
@Composable
fun EventCard(
    title: String,
    timeRange: String,
    confidence: Double,
    evidenceCount: Int,
    modifier: Modifier = Modifier,
    place: String? = null,
    conflicts: Int = 0,
    inferences: Int = 0,
    media: List<Media> = emptyList(),
    onClick: (() -> Unit)? = null,
) {
    val c = LcTheme.colors
    val s = LcTheme.spacing
    Surface(
        modifier = modifier.fillMaxWidth().then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        shape = RoundedCornerShape(LcTheme.shapes.card),
        color = c.surface,
        border = BorderStroke(1.dp, if (conflicts > 0) c.conflict.copy(alpha = 0.7f) else c.evidence.copy(alpha = 0.55f)),
    ) {
        Column(Modifier.padding(s.md), verticalArrangement = Arrangement.spacedBy(s.xs)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(title, style = LcTheme.type.title, color = c.text, modifier = Modifier.weight(1f))
                ConfidenceBadge(confidence)
            }
            Text(timeRange, style = LcTheme.type.mono, color = c.textMuted)
            if (place != null) Text(place, style = LcTheme.type.bodyMuted, color = c.textMuted)
            ThumbnailStrip(media)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(s.xs), verticalArrangement = Arrangement.spacedBy(s.xs)) {
                Tag("$evidenceCount evidence")
                if (inferences > 0) Tag("$inferences inferred")
                if (conflicts > 0) {
                    Text(
                        if (conflicts == 1) "Sources disagree" else "$conflicts conflicts",
                        style = LcTheme.type.label,
                        color = c.conflict,
                        modifier = Modifier
                            .background(c.conflictContainer, RoundedCornerShape(LcTheme.shapes.chip))
                            .padding(horizontal = s.sm, vertical = 3.dp),
                    )
                }
            }
        }
    }
}

/**
 * A "Phone use" row (GUIDE §22.3 D6.C): background app use, one quiet line with no confidence,
 * so a day reads as what you did rather than every app you opened.
 */
@Composable
fun PhoneUseRow(title: String, timeRange: String, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null) {
    val c = LcTheme.colors
    val s = LcTheme.spacing
    Row(
        modifier.fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = s.sm, vertical = s.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, style = LcTheme.type.bodyMuted, color = c.textMuted, modifier = Modifier.weight(1f))
        Text(timeRange, style = LcTheme.type.mono, color = c.textMuted)
    }
}

/**
 * An INFERENCE (GUIDE §12.2): dashed, tinted border, "Derived from N signals", confidence.
 * Never used for evidence, and EvidenceCard is never used for this.
 */
@Composable
fun InferenceCard(
    title: String,
    explanation: String,
    confidence: Double,
    signals: Int,
    modifier: Modifier = Modifier,
    timeRange: String? = null,
    ruleId: String? = null,
    onClick: (() -> Unit)? = null,
) {
    val c = LcTheme.colors
    val s = LcTheme.spacing
    val radius = LcTheme.shapes.card
    Column(
        modifier
            .fillMaxWidth()
            .background(c.inferenceContainer.copy(alpha = 0.55f), RoundedCornerShape(radius))
            .drawBehind {
                drawRoundRect(
                    color = c.inference,
                    cornerRadius = CornerRadius(radius.toPx()),
                    style = Stroke(width = 1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 7f))),
                )
            }
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(s.md),
        verticalArrangement = Arrangement.spacedBy(s.xs),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Inferred", style = LcTheme.type.label, color = c.inference, modifier = Modifier.weight(1f))
            ConfidenceBadge(confidence)
        }
        Text(title, style = LcTheme.type.title, color = c.text)
        if (timeRange != null) Text(timeRange, style = LcTheme.type.mono, color = c.textMuted)
        Text(explanation, style = LcTheme.type.bodyMuted, color = c.text)
        Row(horizontalArrangement = Arrangement.spacedBy(s.xs)) {
            Tag("Derived from $signals ${if (signals == 1) "signal" else "signals"}")
            if (ruleId != null) Tag(ruleId)
        }
    }
}

/** One side of a conflict, for [ContradictionBanner]. */
data class ConflictSide(val label: String, val detail: String, val chosen: Boolean, val onPick: () -> Unit)

/**
 * A CONTRADICTION (GUIDE §12.2): warning banner, the sources side by side, "Pick which is right".
 * Shown, never silently resolved.
 */
@Composable
fun ContradictionBanner(
    title: String,
    explanation: String,
    sides: List<ConflictSide>,
    modifier: Modifier = Modifier,
) {
    val c = LcTheme.colors
    val s = LcTheme.spacing
    val resolved = sides.any { it.chosen }
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(LcTheme.shapes.card),
        color = c.conflictContainer,
        border = BorderStroke(1.dp, c.conflict.copy(alpha = if (resolved) 0.35f else 0.8f)),
    ) {
        Column(Modifier.padding(s.md), verticalArrangement = Arrangement.spacedBy(s.sm)) {
            Text(if (resolved) "$title · resolved" else "⚠ $title", style = LcTheme.type.label, color = c.conflict)
            Text(explanation, style = LcTheme.type.body, color = c.text)
            Text(if (resolved) "You picked the source marked ✓. Tap the other to change it." else "Pick which is right:",
                style = LcTheme.type.bodyMuted, color = c.textMuted)
            Row(horizontalArrangement = Arrangement.spacedBy(s.sm)) {
                sides.forEach { side ->
                    OutlinedButton(onClick = side.onPick, modifier = Modifier.weight(1f)) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text((if (side.chosen) "✓ " else "") + side.label, style = LcTheme.type.label, color = c.text)
                            Text(side.detail, style = LcTheme.type.bodyMuted, color = c.textMuted, maxLines = 2)
                        }
                    }
                }
            }
        }
    }
}

/**
 * The Ask bar (GUIDE §12.1): one line of text, sent with the keyboard's search key or the button.
 */
@Composable
fun AskBar(
    value: String,
    onValueChange: (String) -> Unit,
    onAsk: () -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "Ask about your day…",
) {
    val c = LcTheme.colors
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(LcTheme.spacing.sm)) {
        androidx.compose.material3.OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier.weight(1f),
            placeholder = { Text(placeholder, color = c.textMuted) },
            singleLine = true,
            shape = RoundedCornerShape(LcTheme.shapes.card),
            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Search),
            keyboardActions = androidx.compose.foundation.text.KeyboardActions(onSearch = { if (value.isNotBlank()) onAsk() }),
        )
        androidx.compose.material3.Button(onClick = onAsk, enabled = value.isNotBlank()) { Text("Ask") }
    }
}

/**
 * One line of an answer. Evidence is solid, inference dashed with its confidence, a whole
 * event shows its confidence badge. Tap to see where it came from.
 */
@Composable
fun AnswerLine(
    text: String,
    kind: AnswerKind,
    modifier: Modifier = Modifier,
    timeRange: String? = null,
    confidence: Double? = null,
    media: Media? = null,
    onClick: (() -> Unit)? = null,
) {
    val c = LcTheme.colors
    val s = LcTheme.spacing
    val radius = LcTheme.shapes.card
    val base = modifier.fillMaxWidth()
    val framed = when (kind) {
        AnswerKind.INFERENCE -> base
            .background(c.inferenceContainer.copy(alpha = 0.55f), RoundedCornerShape(radius))
            .drawBehind {
                drawRoundRect(
                    color = c.inference, cornerRadius = CornerRadius(radius.toPx()),
                    style = Stroke(width = 1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 7f))),
                )
            }
        AnswerKind.EVIDENCE, AnswerKind.EVENT -> base
            .background(c.surface, RoundedCornerShape(radius))
            .border(1.dp, c.evidence.copy(alpha = 0.55f), RoundedCornerShape(radius))
    }
    Column(
        framed.then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier).padding(horizontal = s.md, vertical = s.sm),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                when (kind) { AnswerKind.EVIDENCE -> "Recorded"; AnswerKind.INFERENCE -> "Inferred"; AnswerKind.EVENT -> "Event" },
                style = LcTheme.type.label,
                color = if (kind == AnswerKind.INFERENCE) c.inference else c.evidence,
                modifier = Modifier.weight(1f),
            )
            if (confidence != null) ConfidenceBadge(confidence)
        }
        Text(text, style = LcTheme.type.body, color = c.text)
        if (timeRange != null) Text(timeRange, style = LcTheme.type.mono, color = c.textMuted)
        if (media != null) Thumbnail(media, 120.dp)
    }
}

enum class AnswerKind { EVIDENCE, INFERENCE, EVENT }
