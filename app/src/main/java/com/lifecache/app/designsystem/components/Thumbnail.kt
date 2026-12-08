package com.lifecache.app.designsystem.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.lifecache.app.R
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
 * The stamp motif: tinted paper with perforated edges (holes punched out, so the screen shows
 * through) and a soft shadow that follows the perforations. Every photo in the app sits on one; nothing is a plain rectangle.
 */
@Composable
fun Stamp(
    modifier: Modifier = Modifier,
    edge: Dp = 5.dp,
    hole: Dp = 2.4.dp,
    step: Dp = 8.dp,
    rotation: Float = 0f,
    paperColor: Color? = null,
    elevation: Dp = 2.dp,
    content: @Composable () -> Unit,
) {
    val paper = paperColor ?: LcTheme.colors.stampPaper
    val outline = remember(hole, step) { PerforatedShape(hole, step) }
    Box(
        modifier
            .graphicsLayer { rotationZ = rotation }
            .shadow(elevation, outline, clip = false)
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawWithContent {
                val r = hole.toPx()
                drawRect(paper)
                drawContent()
                holes(size, step.toPx()).forEach { drawCircle(Color.Black, r, it, blendMode = BlendMode.Clear) }
            }
            .padding(edge),
    ) { content() }
}

/** Where the punched holes sit: evenly along all four edges. */
private fun holes(size: Size, step: Float): List<Offset> = buildList {
    fun along(length: Float, at: (Float) -> Unit) {
        val n = max(1, (length / step).roundToInt())
        val gap = length / n
        for (i in 0 until n) at(gap / 2 + i * gap)
    }
    along(size.width) { x -> add(Offset(x, 0f)); add(Offset(x, size.height)) }
    along(size.height) { y -> add(Offset(0f, y)); add(Offset(size.width, y)) }
}

/** The stamp's outline, so its shadow has the same holes. */
private class PerforatedShape(private val hole: Dp, private val step: Dp) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline = with(density) {
        val paper = Path().apply { addRect(Rect(Offset.Zero, size)) }
        val punched = Path().apply { holes(size, step.toPx()).forEach { addOval(Rect(it, hole.toPx())) } }
        Outline.Generic(Path.combine(PathOperation.Difference, paper, punched))
    }
}

internal val DEMO_PICTURES = mapOf(
    "slides" to R.drawable.demo_slides, "campus" to R.drawable.demo_campus, "coffee" to R.drawable.demo_coffee,
    "shelf" to R.drawable.demo_shelf, "food" to R.drawable.demo_food, "sunset" to R.drawable.demo_sunset,
    "window" to R.drawable.demo_window, "night" to R.drawable.demo_night, "pitch" to R.drawable.demo_pitch,
    "cake" to R.drawable.demo_cake, "cinema" to R.drawable.demo_cinema, "board" to R.drawable.demo_board,
    "ticket" to R.drawable.demo_ticket, "lake" to R.drawable.demo_lake,
)

/** A drawn picture for a demo photo, which has no file behind it. Its URI names one: "seed:coffee/IMG_2110.jpg". */
@Composable
fun DemoPicture(uri: String, title: String, modifier: Modifier = Modifier) {
    val picture = DEMO_PICTURES[uri.removePrefix("seed:").substringBefore('/')] ?: R.drawable.demo_campus
    Image(painterResource(picture), contentDescription = title, contentScale = ContentScale.Crop, modifier = modifier)
}

/**
 * A photo/screenshot on a stamp. Real items load from their `content://` URI on the phone (Coil, no
 * network). Demo items have no file, so they get a drawn picture.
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
                DemoPicture(media.uri, media.title, Modifier.fillMaxSize())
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
