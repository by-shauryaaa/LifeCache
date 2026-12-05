package com.lifecache.app.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.lifecache.app.data.db.ObservationEntity
import com.lifecache.app.data.db.Source
import com.lifecache.app.designsystem.LcTheme

/** A photo or screenshot to show: where it lives and what it's called. */
data class Media(val uri: String, val title: String)

/** The picture behind an observation, if it has one (GUIDE §22.3 D6.D). */
fun mediaOf(o: ObservationEntity): Media? =
    if (o.source == Source.PHOTO || o.source == Source.SCREENSHOT) Media(o.sourceUri, o.title) else null

/**
 * A photo/screenshot thumbnail. Real items load from their `content://` URI on the phone (Coil, no
 * network). Demo items have no file, so they get a drawn tile with their name instead.
 */
@Composable
fun Thumbnail(media: Media, size: Dp, modifier: Modifier = Modifier) {
    val c = LcTheme.colors
    val shape = RoundedCornerShape(LcTheme.shapes.chip)
    val box = modifier.size(size).clip(shape)
    if (media.uri.startsWith("content://")) {
        AsyncImage(
            model = media.uri,
            contentDescription = media.title,
            contentScale = ContentScale.Crop,
            modifier = box.background(c.surfaceMuted),
        )
    } else {
        Box(
            box.background(Brush.linearGradient(listOf(c.evidence.copy(alpha = 0.35f), c.inference.copy(alpha = 0.25f)))),
            contentAlignment = Alignment.BottomStart,
        ) {
            Text(
                media.title, style = LcTheme.type.label, color = c.text, maxLines = 2, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(4.dp),
            )
        }
    }
}

/** Up to [max] thumbnails in a row, "+N" after that. */
@Composable
fun ThumbnailStrip(media: List<Media>, modifier: Modifier = Modifier, size: Dp = 44.dp, max: Int = 4) {
    if (media.isEmpty()) return
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(LcTheme.spacing.xs), verticalAlignment = Alignment.CenterVertically) {
        media.take(max).forEach { Thumbnail(it, size) }
        if (media.size > max) Text("+${media.size - max}", style = LcTheme.type.label, color = LcTheme.colors.textMuted)
    }
}
