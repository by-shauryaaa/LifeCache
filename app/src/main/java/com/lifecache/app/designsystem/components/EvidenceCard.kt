package com.lifecache.app.designsystem.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.lifecache.app.data.db.Source
import com.lifecache.app.designsystem.LcTheme

/**
 * Several pieces of evidence of one kind ("WhatsApp · 18 sessions"), solid like EvidenceCard.
 * Tap to show every item.
 */
@Composable
fun EvidenceGroupCard(
    title: String,
    source: Source,
    count: Int,
    timeRange: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    media: List<Media> = emptyList(),
) {
    val c = LcTheme.colors
    val s = LcTheme.spacing
    Surface(
        modifier = modifier.fillMaxWidth().clickable(onClick = onToggle),
        shape = RoundedCornerShape(LcTheme.shapes.card),
        color = c.surface,
        border = BorderStroke(1.dp, c.evidence.copy(alpha = 0.55f)),
    ) {
        Column(Modifier.padding(s.md), verticalArrangement = Arrangement.spacedBy(s.xs)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                SourceChip(source)
                Text(if (expanded) "Hide" else "Show all", style = LcTheme.type.label, color = c.evidence)
            }
            Text("$title · $count ${if (source == Source.APP_USAGE) "sessions" else "items"}", style = LcTheme.type.title, color = c.text)
            Text(timeRange, style = LcTheme.type.mono, color = c.textMuted)
            ThumbnailStrip(media, size = 52.dp, max = 5)
        }
    }
}

/**
 * A piece of DIRECT evidence (GUIDE §12.2): solid border in the evidence color.
 * Inference gets its own InferenceCard (dashed, tinted) on Day 3. Never reuse this for inferences.
 */
@Composable
fun EvidenceCard(
    title: String,
    source: Source,
    timeRange: String,
    modifier: Modifier = Modifier,
    detail: String? = null,
    place: String? = null,
    media: Media? = null,
    onClick: (() -> Unit)? = null,
) {
    val c = LcTheme.colors
    val s = LcTheme.spacing
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        shape = RoundedCornerShape(LcTheme.shapes.card),
        color = c.surface,
        border = BorderStroke(1.dp, c.evidence.copy(alpha = 0.55f)),
    ) {
        Row(Modifier.padding(s.md), horizontalArrangement = Arrangement.spacedBy(s.md)) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(s.xs)) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SourceChip(source)
                Text("Evidence", style = LcTheme.type.label, color = c.evidence)
            }
            Text(title, style = LcTheme.type.title, color = c.text)
            Text(timeRange, style = LcTheme.type.mono, color = c.textMuted)
            if (place != null) Text(place, style = LcTheme.type.bodyMuted, color = c.textMuted)
            if (detail != null) Text(detail, style = LcTheme.type.bodyMuted, color = c.textMuted)
        }
        if (media != null) Thumbnail(media, 84.dp)
        }
    }
}
