package com.lifecache.app.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.lifecache.app.data.db.ObservationEntity
import com.lifecache.app.data.db.Source
import com.lifecache.app.designsystem.LcTheme
import kotlin.math.max
import kotlin.math.roundToInt

/** A photo or screenshot to show: where it lives and what it's called. */
data class Media(val uri: String, val title: String)

/** The picture behind an observation, if it has one (GUIDE §22.3 D6.D). */
fun mediaOf(o: ObservationEntity): Media? =
    if (o.source == Source.PHOTO || o.source == Source.SCREENSHOT) Media(o.sourceUri, o.title) else null

/**
 * The stamp motif: a white paper with perforated edges (holes punched out, so the screen shows
 * through) and a soft shadow. Every photo in the app sits on one; nothing is a plain rectangle.
 */
@Composable
fun Stamp(
    modifier: Modifier = Modifier,
    edge: Dp = 5.dp,
    hole: Dp = 2.4.dp,
    step: Dp = 8.dp,
    rotation: Float = 0f,
    content: @Composable () -> Unit,
) {
    val paper = if (LcTheme.colors.isDark) Color(0xFFF1F1ED) else Color.White
    Box(
        modifier
            .graphicsLayer { rotationZ = rotation; compositingStrategy = CompositingStrategy.Offscreen }
            .drawWithContent {
                val r = hole.toPx()
                drawRect(Color.Black.copy(alpha = 0.10f), topLeft = Offset(0f, 1.5.dp.toPx()), size = size)
                drawRect(paper)
                drawContent()
                fun along(length: Float, at: (Float) -> Unit) {
                    val n = max(1, (length / step.toPx()).roundToInt())
                    val gap = length / n
                    for (i in 0 until n) at(gap / 2 + i * gap)
                }
                along(size.width) { x ->
                    drawCircle(Color.Black, r, Offset(x, 0f), blendMode = BlendMode.Clear)
                    drawCircle(Color.Black, r, Offset(x, size.height), blendMode = BlendMode.Clear)
                }
                along(size.height) { y ->
                    drawCircle(Color.Black, r, Offset(0f, y), blendMode = BlendMode.Clear)
                    drawCircle(Color.Black, r, Offset(size.width, y), blendMode = BlendMode.Clear)
                }
            }
            .padding(edge),
    ) { content() }
}

/**
 * A photo/screenshot on a stamp. Real items load from their `content://` URI on the phone (Coil, no
 * network). Demo items have no file, so they get a drawn tile with their name instead.
 */
@Composable
fun Thumbnail(media: Media, size: Dp, modifier: Modifier = Modifier, rotation: Float = 0f) {
    val c = LcTheme.colors
    val edge = if (size >= 100.dp) 8.dp else 5.dp
    Stamp(modifier.size(size), edge = edge, rotation = rotation) {
        if (media.uri.startsWith("content://")) {
            AsyncImage(
                model = media.uri,
                contentDescription = media.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().background(c.surfaceMuted),
            )
        } else {
            Box(
                Modifier.fillMaxSize().background(Brush.linearGradient(listOf(Color(0xFF9CC3B9), Color(0xFF3E7F73)))),
                contentAlignment = Alignment.BottomStart,
            ) {
                if (size >= 64.dp) Text(
                    media.title, style = LcTheme.type.label, color = Color.White, maxLines = 2, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(4.dp),
                )
            }
        }
    }
}

/** Up to [max] stamps in a row, "+N" after that. */
@Composable
fun ThumbnailStrip(media: List<Media>, modifier: Modifier = Modifier, size: Dp = 54.dp, max: Int = 4) {
    if (media.isEmpty()) return
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        media.take(max).forEach { Thumbnail(it, size) }
        if (media.size > max) Text("+${media.size - max}", style = LcTheme.type.label, color = LcTheme.colors.textMuted, modifier = Modifier.padding(start = 4.dp))
    }
}
