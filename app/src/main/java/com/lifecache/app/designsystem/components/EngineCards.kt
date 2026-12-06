package com.lifecache.app.designsystem.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lifecache.app.designsystem.LcTheme
import com.lifecache.app.engine.Scorer

/** "High · 0.91": how sure the engine is (GUIDE §12.2). Low confidence reads as a warning. */
@Composable
fun ConfidenceBadge(confidence: Double, modifier: Modifier = Modifier, short: Boolean = false) {
    val c = LcTheme.colors
    val (fg, bg) = when {
        confidence >= 0.75 -> c.evidence to c.evidenceContainer
        confidence >= 0.5 -> c.inference to c.inferenceContainer
        else -> c.conflict to c.conflictContainer
    }
    Text(
        if (short) "%.2f".format(confidence) else "${Scorer.label(confidence)} · ${"%.2f".format(confidence)}",
        style = LcTheme.type.label.copy(fontSize = 11.sp),
        color = fg,
        modifier = modifier
            .background(bg, RoundedCornerShape(6.dp))
            .padding(horizontal = 8.dp, vertical = 3.dp),
    )
}

/** A small rounded tag; pass colors for a tinted one. */
@Composable
fun Tag(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = LcTheme.colors.textMuted,
    background: Color = LcTheme.colors.surfaceMuted,
    icon: ImageVector? = null,
) {
    Row(
        modifier.background(background, RoundedCornerShape(6.dp)).padding(horizontal = 8.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (icon != null) Icon(icon, null, tint = color, modifier = Modifier.size(14.dp))
        Text(text, style = LcTheme.type.label.copy(fontSize = 11.sp), color = color)
    }
}

/** A pill you can tap: example questions, "understood as" parts. */
@Composable
fun Pill(text: String, modifier: Modifier = Modifier, icon: ImageVector? = null, onClick: (() -> Unit)? = null) {
    val c = LcTheme.colors
    Row(
        modifier
            .clip(RoundedCornerShape(999.dp))
            .background(c.surface)
            .border(1.dp, c.outline, RoundedCornerShape(999.dp))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .heightIn(min = 40.dp)
            .padding(horizontal = 13.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (icon != null) Icon(icon, null, tint = c.accent, modifier = Modifier.size(16.dp))
        Text(text, style = LcTheme.type.bodyMuted.copy(fontWeight = FontWeight.SemiBold), color = c.text)
    }
}

/** Upper-case section label ("EVIDENCE (17)"). */
@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text.uppercase(), style = LcTheme.type.label.copy(letterSpacing = 0.6.sp), color = LcTheme.colors.textMuted,
        modifier = modifier.padding(top = LcTheme.spacing.sm),
    )
}

/** The dashed outline every inference wears (GUIDE §12.2). */
fun Modifier.dashedBorder(color: Color, radius: Dp, width: Dp = 1.5.dp): Modifier = drawBehind {
    drawRoundRect(
        color = color, cornerRadius = CornerRadius(radius.toPx()),
        style = Stroke(width = width.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 7f))),
    )
}

/**
 * One event on the timeline: what the engine grouped from evidence. Solid card with an icon for
 * what it was, its stamps, its confidence and a conflict tag when sources disagree.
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
    val conflict = conflicts > 0
    Surface(
        modifier = modifier.fillMaxWidth().then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        shape = RoundedCornerShape(LcTheme.shapes.card),
        color = c.surface,
        border = BorderStroke(1.dp, if (conflict) c.conflict.copy(alpha = 0.45f) else c.outline),
        shadowElevation = if (media.isNotEmpty()) 1.dp else 0.dp,
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Top) {
                IconTile(
                    eventIcon(title, conflict),
                    tint = if (conflict) c.conflict else c.evidence,
                    background = if (conflict) c.conflictContainer else c.evidenceContainer,
                )
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(title, style = LcTheme.type.title.copy(fontWeight = FontWeight.ExtraBold), color = c.text)
                    Text(listOfNotNull(timeRange, place).joinToString(" · "), style = LcTheme.type.mono, color = c.textMuted)
                }
            }
            ThumbnailStrip(media)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(s.xs + 2.dp), verticalArrangement = Arrangement.spacedBy(s.xs)) {
                ConfidenceBadge(confidence)
                Tag("$evidenceCount evidence")
                if (inferences > 0) Tag("$inferences inferred", color = c.inference, background = c.inferenceContainer)
                if (conflict) Tag(
                    if (conflicts == 1) "Sources disagree" else "$conflicts conflicts",
                    color = c.conflict, background = c.conflictContainer, icon = LcIcons.Warning,
                )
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
    Row(
        modifier.fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 4.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(LcIcons.Smartphone, null, tint = c.textMuted, modifier = Modifier.size(16.dp))
        Text(title, style = LcTheme.type.bodyMuted.copy(fontWeight = FontWeight.SemiBold), color = c.textMuted, modifier = Modifier.weight(1f), maxLines = 1)
        Text(timeRange, style = LcTheme.type.mono, color = c.textMuted)
    }
}

/**
 * An INFERENCE (GUIDE §12.2): dashed, tinted, "Derived from N signals", confidence.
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
    kind: String? = null,
    onClick: (() -> Unit)? = null,
) {
    val c = LcTheme.colors
    val radius = LcTheme.shapes.card
    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(radius))
            .background(c.inferenceContainer.copy(alpha = if (c.isDark) 0.6f else 0.5f))
            .dashedBorder(c.inference.copy(alpha = 0.8f), radius)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(inferenceIcon(kind), null, tint = c.inference, modifier = Modifier.size(18.dp))
            Text(title, style = LcTheme.type.title, color = c.text, modifier = Modifier.weight(1f))
            ConfidenceBadge(confidence, short = true)
        }
        if (timeRange != null) Text(timeRange, style = LcTheme.type.mono, color = c.textMuted)
        Text(explanation, style = LcTheme.type.bodyMuted, color = c.text)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 2.dp)) {
            Tag("Derived from $signals ${if (signals == 1) "signal" else "signals"}", color = c.inference, background = c.inferenceContainer)
            if (ruleId != null) Tag(ruleId, color = c.inference, background = c.inferenceContainer)
        }
    }
}

/** One side of a conflict, for [ContradictionBanner]. */
data class ConflictSide(val label: String, val detail: String, val chosen: Boolean, val onPick: () -> Unit)

/**
 * A CONTRADICTION (GUIDE §12.2): warning banner, the sources side by side, "Which is right?".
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
    val resolved = sides.any { it.chosen }
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = c.conflictContainer,
        border = BorderStroke(1.dp, c.conflict.copy(alpha = if (resolved) 0.3f else 0.5f)),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(if (resolved) LcIcons.CheckCircle else LcIcons.Warning, null, tint = c.conflict, modifier = Modifier.size(18.dp))
                Text(if (resolved) "$title · resolved" else title, style = LcTheme.type.bodyMuted.copy(fontWeight = FontWeight.ExtraBold), color = c.conflict)
            }
            Text(explanation, style = LcTheme.type.body, color = c.text)
            Text(if (resolved) "You picked the one marked. Tap the other to change it." else "Which is right?",
                style = LcTheme.type.label, color = c.textMuted)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                sides.forEach { side ->
                    Surface(
                        onClick = side.onPick,
                        modifier = Modifier.weight(1f).heightIn(min = 56.dp),
                        shape = RoundedCornerShape(14.dp),
                        color = c.surface,
                        border = BorderStroke(if (side.chosen) 2.dp else 1.dp, if (side.chosen) c.conflict else c.conflict.copy(alpha = 0.35f)),
                    ) {
                        Column(Modifier.padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                if (side.chosen) Icon(LcIcons.CheckCircle, null, tint = c.conflict, modifier = Modifier.size(16.dp))
                                Text(side.label, style = LcTheme.type.bodyMuted.copy(fontWeight = FontWeight.ExtraBold), color = c.text)
                            }
                            Text(side.detail, style = LcTheme.type.label.copy(fontWeight = FontWeight.SemiBold), color = c.textMuted, maxLines = 2)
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
    val focusedLook = value.isNotBlank()
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(c.surface)
            .border(if (focusedLook) 1.5.dp else 1.dp, if (focusedLook) c.accent else c.outline, RoundedCornerShape(18.dp))
            .padding(start = 16.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(LcIcons.Search, null, tint = c.textMuted, modifier = Modifier.size(20.dp))
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier.weight(1f),
            textStyle = LcTheme.type.body.copy(color = c.text, fontWeight = FontWeight.SemiBold),
            cursorBrush = SolidColor(c.accent),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { if (value.isNotBlank()) onAsk() }),
            decorationBox = { inner ->
                Box {
                    if (value.isEmpty()) Text(placeholder, style = LcTheme.type.body, color = c.textMuted)
                    inner()
                }
            },
        )
        Box(
            Modifier.size(44.dp).clip(RoundedCornerShape(14.dp))
                .background(if (value.isNotBlank()) c.accent else c.surfaceMuted)
                .clickable(enabled = value.isNotBlank(), onClick = onAsk),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                LcIcons.ArrowUpward, contentDescription = "Ask",
                tint = if (value.isNotBlank()) Color.White else c.textMuted, modifier = Modifier.size(20.dp),
            )
        }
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
    val radius = 16.dp
    val shape = RoundedCornerShape(radius)
    val framed = when (kind) {
        AnswerKind.INFERENCE -> modifier.fillMaxWidth().clip(shape)
            .background(c.inferenceContainer.copy(alpha = if (c.isDark) 0.6f else 0.5f))
            .dashedBorder(c.inference.copy(alpha = 0.8f), radius)
        AnswerKind.EVIDENCE, AnswerKind.EVENT -> modifier.fillMaxWidth().clip(shape)
            .background(c.surface)
            .border(1.dp, c.outline, shape)
    }
    Row(
        framed.then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier).padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text,
                style = LcTheme.type.bodyMuted.copy(fontSize = 14.sp, lineHeight = 19.sp, fontWeight = if (kind == AnswerKind.EVENT) FontWeight.Bold else FontWeight.SemiBold),
                color = c.text,
            )
            if (timeRange != null) Text(timeRange, style = LcTheme.type.mono, color = c.textMuted)
        }
        if (confidence != null) ConfidenceBadge(confidence, short = kind == AnswerKind.INFERENCE)
        if (media != null) Thumbnail(media, 76.dp, rotation = 3f)
    }
}

enum class AnswerKind { EVIDENCE, INFERENCE, EVENT }
