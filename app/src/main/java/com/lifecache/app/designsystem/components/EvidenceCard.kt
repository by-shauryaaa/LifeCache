package com.lifecache.app.designsystem.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lifecache.app.data.db.Source
import com.lifecache.app.designsystem.LcTheme

/**
 * Several pieces of evidence of one kind ("WhatsApp ×18"), solid like EvidenceCard.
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
    Surface(
        modifier = modifier.fillMaxWidth().clickable(onClick = onToggle),
        shape = RoundedCornerShape(LcTheme.shapes.card),
        color = if (expanded) c.surfaceMuted.copy(alpha = 0.5f) else c.surface,
        border = BorderStroke(1.dp, c.outline),
    ) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                IconTile(sourceIcon(source), tint = c.textMuted, background = c.surfaceMuted)
                Column(Modifier.weight(1f)) {
                    Text("$title ×$count", style = LcTheme.type.bodyMuted.copy(fontSize = 14.sp, fontWeight = FontWeight.Bold), color = c.text)
                    Text("${source.label()} · $timeRange", style = LcTheme.type.mono, color = c.textMuted)
                }
                Icon(if (expanded) LcIcons.ExpandLess else LcIcons.ExpandMore, if (expanded) "Hide" else "Show all", tint = c.textMuted)
            }
            ThumbnailStrip(media, size = 52.dp, max = 5)
        }
    }
}

/**
 * A piece of DIRECT evidence (GUIDE §12.2): solid card, the source's icon, a stamp if it's a
 * picture. Never reuse this for inferences.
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
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        shape = RoundedCornerShape(LcTheme.shapes.card),
        color = c.surface,
        border = BorderStroke(1.dp, c.outline),
    ) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            IconTile(sourceIcon(source), tint = c.evidence, background = c.evidenceContainer, modifier = Modifier.align(Alignment.Top))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, style = LcTheme.type.bodyMuted.copy(fontSize = 14.sp, fontWeight = FontWeight.Bold), color = c.text)
                Text("${source.label()} · $timeRange", style = LcTheme.type.mono, color = c.textMuted)
                if (place != null) Text(place, style = LcTheme.type.bodyMuted, color = c.textMuted)
                if (detail != null) Text(detail, style = LcTheme.type.bodyMuted, color = c.textMuted, maxLines = 3)
            }
            if (media != null) Thumbnail(media, 64.dp)
            else if (onClick != null) Icon(LcIcons.KeyboardArrowRight, null, tint = c.textMuted, modifier = Modifier.size(20.dp))
        }
    }
}
