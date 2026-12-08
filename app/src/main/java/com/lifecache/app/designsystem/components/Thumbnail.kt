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
    paperColor: Color? = null,
    content: @Composable () -> Unit,
) {
    val paper = paperColor ?: if (LcTheme.colors.isDark) Color(0xFFF1F1ED) else Color.White
    Box(
        modifier
            .graphicsLayer { rotationZ = rotation; compositingStrategy = CompositingStrategy.Offscreen }
            .drawWithContent {
                val r = hole.toPx()
                drawRect(Color.Black.copy(alpha = 0.12f), topLeft = Offset(0f, 2.dp.toPx()), size = size)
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

private val DEMO_PALETTES = listOf(
    listOf(Color(0xFF9CC3B9), Color(0xFF3E7F73)),
    listOf(Color(0xFFB8C4F0), Color(0xFF4F63B8)),
    listOf(Color(0xFFF2C98B), Color(0xFFC27A2C)),
    listOf(Color(0xFF8E6BD8), Color(0xFFE58A3A)),
    listOf(Color(0xFF9AA3B2), Color(0xFF4A5160)),
)

/**
 * A photo/screenshot on a stamp. Real items load from their `content://` URI on the phone (Coil, no
 * network). Demo items have no file, so they get a warm/editorial gradient tile.
 */
@Composable
fun Thumbnail(
    media: Media,
    size: Dp,
    modifier: Modifier = Modifier,
    height: Dp = size,
    edge: Dp = if (size >= 100.dp) 9.dp else 5.dp,
    hole: Dp = if (size >= 100.dp) 3.dp else 2.2.dp,
    step: Dp = if (size >= 100.dp) 10.dp else 8.dp,
    rotation: Float = 0f,
    badge: String? = null,
) {
    val c = LcTheme.colors
    Stamp(modifier.size(width = size, height = height), edge = edge, hole = hole, step = step, rotation = rotation) {
        Box(Modifier.fillMaxSize()) {
            if (media.uri.startsWith("content://")) {
                AsyncImage(
                    model = media.uri,
                    contentDescription = media.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize().background(c.surfaceMuted),
                )
            } else {
                val colors = DEMO_PALETTES[kotlin.math.abs(media.title.hashCode()) % DEMO_PALETTES.size]
                Box(Modifier.fillMaxSize().background(Brush.linearGradient(colors)))
            }
            if (badge != null) {
                Text(
                    badge,
                    style = LcTheme.type.label.copy(fontSize = androidx.compose.ui.unit.TextUnit.Unspecified).let {
                        LcTheme.type.label
                    },
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(10.dp)
                        .background(Color.Black.copy(alpha = 0.32f), androidx.compose.foundation.shape.RoundedCornerShape(6.dp))
                        .padding(horizontal = 7.dp, vertical = 3.dp),
                )
            }
        }
    }
}

/** Up to [max] stamps in a row, "+N" after that. */
@Composable
fun ThumbnailStrip(media: List<Media>, modifier: Modifier = Modifier, size: Dp = 54.dp, max: Int = 3) {
    if (media.isEmpty()) return
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        media.take(max).forEach { Thumbnail(it, size) }
        if (media.size > max) Text("+${media.size - max}", style = LcTheme.type.label, color = LcTheme.colors.textMuted, modifier = Modifier.padding(start = 4.dp))
    }
}
