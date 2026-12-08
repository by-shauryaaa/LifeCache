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
            .padding(horizontal = 7.dp, vertical = 3.dp),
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
        modifier.background(background, RoundedCornerShape(6.dp)).padding(horizontal = 8.dp, vertical = 4.dp),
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
        text.uppercase(),
        style = LcTheme.type.label.copy(fontSize = 12.sp, letterSpacing = 0.6.sp),
        color = LcTheme.colors.textMuted,
        modifier = modifier,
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
 * One event on the timeline (`Timeline.dc.html`): solid card with icon tile, optional stamp strip,
 * optional inline inference highlight (e.g. "Likely paid for it · 0.65"), or confidence/evidence/conflict tags.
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
    inlineInference: Pair<String, String>? = null,
    conflictHint: String? = null,
    onClick: (() -> Unit)? = null,
) {
    val c = LcTheme.colors
    val conflict = conflicts > 0
    val rich = media.isNotEmpty()
    val compact = !rich && !conflict && inlineInference == null && inferences == 0 && evidenceCount <= 5
    Surface(
        modifier = modifier.fillMaxWidth().then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        shape = RoundedCornerShape(LcTheme.shapes.card),
        color = c.surface,
        border = BorderStroke(1.dp, if (conflict) c.conflictBorder else c.outline),
        shadowElevation = if (rich) 2.dp else 0.dp,
    ) {
        Column(
            Modifier.padding(horizontal = 14.dp, vertical = if (rich) 14.dp else 12.dp),
            verticalArrangement = Arrangement.spacedBy(if (rich) 10.dp else 8.dp),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = if (rich) Alignment.Top else Alignment.CenterVertically,
            ) {
                IconTile(
                    eventIcon(title, conflict),
                    tint = if (conflict) c.conflict else c.evidence,
                    background = if (conflict) c.conflictContainer else c.evidenceContainer,
                )
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        title,
                        style = if (rich) LcTheme.type.title.copy(fontSize = 16.sp, lineHeight = 20.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.2).sp)
                        else LcTheme.type.title.copy(fontSize = 15.sp, fontWeight = FontWeight.Bold),
                        color = c.text,
                    )
                    Text(listOfNotNull(timeRange, place).joinToString(" · "), style = LcTheme.type.mono, color = c.textMuted)
                }
                if (compact) ConfidenceBadge(confidence, short = true)
            }
            if (rich) ThumbnailStrip(media, size = 54.dp, max = 3)
            if (inlineInference != null) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(inferenceIcon(inlineInference.first), null, tint = c.inference, modifier = Modifier.size(16.dp))
                    Text(inlineInference.second, style = LcTheme.type.bodyMuted.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold), color = c.inference)
                }
            }
            if (conflict) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Tag(
                        conflictHint ?: if (conflicts == 1) "Sources disagree" else "$conflicts conflicts",
                        color = c.conflict, background = c.conflictContainer, icon = LcIcons.Warning,
                    )
                    ConfidenceBadge(confidence)
                }
            } else if (!compact && inlineInference == null) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    ConfidenceBadge(confidence)
                    Tag("$evidenceCount evidence")
                    if (inferences > 0) Tag("$inferences inferred", color = c.inference, background = c.inferenceContainer)
                }
            }
        }
    }
}

/**
 * A "Phone use" row (`Timeline.dc.html`): background app use, one quiet line with no confidence.
 */
@Composable
fun PhoneUseRow(title: String, timeRange: String, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null) {
    val c = LcTheme.colors
    Row(
        modifier.fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 4.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(LcIcons.Smartphone, null, tint = c.textMuted, modifier = Modifier.size(16.dp))
        Text(title, style = LcTheme.type.bodyMuted.copy(fontWeight = FontWeight.SemiBold), color = c.textMuted, modifier = Modifier.weight(1f), maxLines = 1)
        Text(timeRange, style = LcTheme.type.mono, color = c.textMuted)
    }
}

/**
 * An INFERENCE (`Timeline.dc.html`, `Event.dc.html`): dashed, warm amber tinted, icon + title + short confidence.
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
    showMeta: Boolean = false,
    onClick: (() -> Unit)? = null,
) {
    val c = LcTheme.colors
    DashedCard(modifier = modifier, radius = LcTheme.shapes.card, onClick = onClick) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(inferenceIcon(kind), null, tint = c.inference, modifier = Modifier.size(18.dp))
                Text(title, style = LcTheme.type.title.copy(fontSize = 15.sp, fontWeight = FontWeight.Bold), color = c.text, modifier = Modifier.weight(1f))
                ConfidenceBadge(confidence, short = true)
            }
            if (showMeta && timeRange != null) Text(timeRange, style = LcTheme.type.mono, color = c.textMuted)
            Text(explanation, style = LcTheme.type.bodyMuted.copy(fontSize = 13.sp, lineHeight = 18.sp, fontWeight = FontWeight.Medium), color = c.textSecondary)
            if (showMeta) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 4.dp)) {
                    Tag("Derived from $signals ${if (signals == 1) "signal" else "signals"}", color = c.inference, background = c.inferenceContainer)
                    if (ruleId != null) Tag(ruleId, color = c.inference, background = c.inferenceContainer)
                }
            }
        }
    }
}

/** One side of a conflict, for [ContradictionBanner]. */
data class ConflictSide(val label: String, val detail: String, val chosen: Boolean, val onPick: () -> Unit)

/**
 * A CONTRADICTION (`Event.dc.html`): warning banner, the sources side by side, "Which is right?".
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
        border = BorderStroke(1.dp, c.conflictBorder),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(if (resolved) LcIcons.CheckCircle else LcIcons.Warning, null, tint = c.conflict, modifier = Modifier.size(18.dp))
                Text(if (resolved) "$title · resolved" else title, style = LcTheme.type.bodyMuted.copy(fontWeight = FontWeight.ExtraBold), color = c.conflict)
            }
            Text(explanation, style = LcTheme.type.body.copy(fontSize = 14.sp, lineHeight = 20.sp), color = c.text)
            Text(
                if (resolved) "You picked the one marked. Tap the other to change it." else "Which is right?",
                style = LcTheme.type.label.copy(fontWeight = FontWeight.SemiBold),
                color = if (c.isDark) c.textMuted else Color(0xFF7A3A2E),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                sides.forEach { side ->
                    Surface(
                        onClick = side.onPick,
                        modifier = Modifier.weight(1f).heightIn(min = 56.dp),
                        shape = RoundedCornerShape(14.dp),
                        color = c.surface,
                        border = BorderStroke(if (side.chosen) 2.dp else 1.dp, if (side.chosen) c.conflict else c.conflictBorder),
                    ) {
                        Column(Modifier.padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                if (side.chosen) Icon(LcIcons.CheckCircle, null, tint = c.conflict, modifier = Modifier.size(16.dp))
                                Text(side.label, style = LcTheme.type.bodyMuted.copy(fontWeight = FontWeight.ExtraBold), color = c.text)
                            }
                            Text(side.detail, style = LcTheme.type.label.copy(fontSize = 11.sp, fontWeight = FontWeight.SemiBold), color = c.textMuted, maxLines = 2)
                        }
                    }
                }
            }
        }
    }
}

/**
 * The Ask bar (`Main.dc.html` with search icon, `Ask.dc.html` with active accent border).
 */
@Composable
fun AskBar(
    value: String,
    onValueChange: (String) -> Unit,
    onAsk: () -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "Ask about your day…",
    showSearchIcon: Boolean = true,
    activeBorder: Boolean = false,
    container: Color = LcTheme.colors.surface,
) {
    val c = LcTheme.colors
    val focusedLook = activeBorder || value.isNotBlank()
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(container)
            .border(if (focusedLook) 1.5.dp else 1.dp, if (focusedLook) c.accent else c.outline, RoundedCornerShape(18.dp))
            .padding(start = 16.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (showSearchIcon) Icon(LcIcons.Search, null, tint = c.textMuted, modifier = Modifier.size(20.dp))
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
                .background(if (value.isNotBlank()) c.accent else c.accent.copy(alpha = 0.85f))
                .clickable(enabled = value.isNotBlank(), onClick = onAsk),
            contentAlignment = Alignment.Center,
        ) {
            Icon(LcIcons.ArrowUpward, contentDescription = "Ask", tint = Color.White, modifier = Modifier.size(20.dp))
        }
    }
}

/**
 * One line of an answer (`Ask.dc.html`): solid recorded card, dashed amber inferred card, or photo stamp card.
 */
@Composable
fun AnswerLine(
    text: String,
    kind: AnswerKind,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    confidence: Double? = null,
    icon: ImageVector? = null,
    media: Media? = null,
    onClick: (() -> Unit)? = null,
) {
    val c = LcTheme.colors
    val radius = 16.dp
    val shape = RoundedCornerShape(radius)
    val framed = when (kind) {
        AnswerKind.INFERENCE -> modifier.fillMaxWidth().clip(shape)
            .background(c.inferenceSurface)
            .dashedBorder(c.inferenceBorder, radius)
        AnswerKind.EVIDENCE, AnswerKind.EVENT -> modifier.fillMaxWidth().clip(shape)
            .background(c.surface)
            .border(1.dp, c.outline, shape)
    }
    Row(
        framed.then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier).padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(if (media != null) 12.dp else 8.dp),
    ) {
        if (icon != null && media == null) {
            Icon(icon, null, tint = if (kind == AnswerKind.INFERENCE) c.inference else c.evidence, modifier = Modifier.size(18.dp))
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text,
                style = LcTheme.type.bodyMuted.copy(
                    fontSize = 14.sp, lineHeight = 19.sp,
                    fontWeight = if (kind == AnswerKind.EVENT) FontWeight.Bold else FontWeight.SemiBold,
                ),
                color = c.text,
            )
            if (subtitle != null) Text(subtitle, style = LcTheme.type.mono, color = c.textMuted)
        }
        if (confidence != null) ConfidenceBadge(confidence, short = true)
        if (media != null) {
            Thumbnail(media, size = 72.dp, height = 80.dp, edge = 6.dp, hole = 2.4.dp, step = 8.dp, rotation = 3f)
        } else if (kind == AnswerKind.EVIDENCE && onClick != null) {
            Icon(LcIcons.KeyboardArrowRight, null, tint = c.textSubtle, modifier = Modifier.size(18.dp))
        }
    }
}

enum class AnswerKind { EVIDENCE, INFERENCE, EVENT }
