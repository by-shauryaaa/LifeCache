package com.lifecache.app.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lifecache.app.data.db.ObservationEntity
import com.lifecache.app.designsystem.LcTheme
import com.lifecache.app.designsystem.components.LcIcons
import com.lifecache.app.designsystem.components.StatusPill
import com.lifecache.app.designsystem.components.Thumbnail
import com.lifecache.app.designsystem.components.mediaOf
import java.time.LocalDate

/** The drawn sky at the top of Home. It follows the clock, not the app's theme. */
internal enum class Sky(
    val top: Color, val middle: Color, val low: Color,
    val far: Color, val near: Color, val hill: Color,
    val ink: Color, val subInk: Color,
    /** The sun or moon, on the 390×424 drawing. */
    val sunAt: Offset, val sunRadius: Float, val sun: Color,
) {
    MORNING(
        Color(0xFFFFC9A3), Color(0xFFFFE6C4), Color(0xFFDCEBDD), Color(0xFFB9D3AE), Color(0xFF6FAA8C), Color(0xFF0B4F44),
        Color(0xFF3A2317), Color(0xFF5A3B29), Offset(76f, 222f), 34f, Color(0xFFFF9F5A),
    ),
    AFTERNOON(
        Color(0xFF8CCBEA), Color(0xFFCBE7EF), Color(0xFFFCEBC9), Color(0xFFA5D0B4), Color(0xFF4E9A82), Color(0xFF0B4F44),
        Color(0xFF0D2B3A), Color(0xFF1F4254), Offset(306f, 168f), 38f, Color(0xFFFFDC7A),
    ),
    EVENING(
        Color(0xFF54468A), Color(0xFFD9736A), Color(0xFFFFC98A), Color(0xFF8F5C79), Color(0xFF57476C), Color(0xFF12403F),
        Color.White, Color(0xFFF3E6F2), Offset(304f, 226f), 40f, Color(0xFFFFE0A0),
    ),
    NIGHT(
        Color(0xFF0E1633), Color(0xFF1D2850), Color(0xFF34417A), Color(0xFF2F3B70), Color(0xFF202B56), Color(0xFF0A302D),
        Color.White, Color(0xFFC9D2F0), Offset(322f, 128f), 26f, Color(0xFFF5E9BD),
    );

    /** Needs white status bar icons over it. */
    val dark get() = this == EVENING || this == NIGHT

    companion object {
        fun at(hour: Int) = when (hour) {
            in 5..11 -> MORNING
            in 12..16 -> AFTERNOON
            in 17..18 -> EVENING
            else -> NIGHT
        }
    }
}

internal fun greeting(hour: Int) = when (hour) {
    in 5..11 -> "Good morning"
    in 12..16 -> "Good afternoon"
    in 17..23 -> "Good evening"
    else -> "Up late?"
}

private const val W = 390f
private const val H = 424f

/**
 * The top of Home (`Home2.dc.html`): a greeting in the sky, and where you are on the green hill,
 * with up to three of the day's pictures. Tapping the hill opens the day.
 */
@Composable
internal fun SkyHeader(
    sky: Sky,
    hello: String,
    demo: Boolean,
    pill: String,
    live: Boolean,
    title: String,
    detail: String,
    pictures: List<ObservationEntity>,
    stampDate: LocalDate?,
    settingsAlert: Boolean = false,
    onOpenSettings: () -> Unit = {},
    onOpen: () -> Unit,
) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val s = (maxWidth / W.dp).coerceAtMost(1.15f)
        Box(Modifier.fillMaxWidth().height(H.dp * s).clip(RoundedCornerShape(bottomStart = 34.dp, bottomEnd = 34.dp))) {
            Canvas(Modifier.fillMaxSize()) { scenery(sky) }
            Column(Modifier.statusBarsPadding().padding(start = 22.dp, end = 74.dp, top = 8.dp)) {
                Text(
                    hello,
                    style = LcTheme.type.display.copy(fontSize = 37.sp, lineHeight = 43.sp, letterSpacing = (-1.3).sp),
                    color = sky.ink, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(LONG_DATE.format(LocalDate.now()), style = LcTheme.type.body.copy(fontWeight = FontWeight.SemiBold), color = sky.subInk)
                    if (demo) StatusPill("Demo", color = Color(0xFF7A4600), background = Color(0xFFFBF0DC), icon = LcIcons.Science)
                }
            }
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(top = 10.dp, end = 16.dp)
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(if (sky.dark) Color.White.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.58f))
                    .clickable(onClickLabel = "Settings", onClick = onOpenSettings),
                contentAlignment = Alignment.Center,
            ) {
                Box {
                    androidx.compose.material3.Icon(
                        LcIcons.Settings,
                        contentDescription = "Settings",
                        tint = sky.ink,
                        modifier = Modifier.size(21.dp),
                    )
                    if (settingsAlert) {
                        Box(
                            Modifier
                                .align(Alignment.TopEnd)
                                .size(8.dp)
                                .background(LcTheme.colors.inferenceBorder, CircleShape),
                        )
                    }
                }
            }
            Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(146.dp * s).clickable(onClickLabel = title, onClick = onOpen))
            PictureFan(pictures, s, 274.dp * s, stampDate)
            Column(Modifier.align(Alignment.BottomStart).padding(start = 22.dp, end = 180.dp * s, bottom = 24.dp)) {
                MintPill(pill, dot = live)
                Text(
                    title,
                    style = LcTheme.type.display.copy(
                        fontSize = if (title.length > 14) 20.sp else 27.sp,
                        lineHeight = if (title.length > 14) 24.sp else 31.sp,
                        letterSpacing = (-0.7).sp,
                    ),
                    color = Color.White,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 8.dp),
                )
                Text(
                    detail,
                    style = LcTheme.type.bodyMuted.copy(fontSize = 14.sp, lineHeight = 19.sp, fontWeight = FontWeight.SemiBold),
                    color = Color(0xFFB9DDD4),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
        }
    }
}

/** The small mint label on the green cards. */
@Composable
internal fun MintPill(text: String, dot: Boolean = false) {
    Row(
        Modifier.height(28.dp).background(MINT, CircleShape).padding(start = if (dot) 10.dp else 12.dp, end = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (dot) Box(Modifier.size(8.dp).background(MINT_INK, CircleShape))
        Text(text, style = LcTheme.type.bodyMuted.copy(fontWeight = FontWeight.ExtraBold), color = MINT_INK, maxLines = 1)
    }
}

private class FanSpot(val end: Dp, val down: Dp, val w: Dp, val h: Dp, val rotation: Float)

private val FAN = listOf(
    FanSpot(92.dp, 0.dp, 72.dp, 88.dp, -12f),
    FanSpot(60.dp, 14.dp, 72.dp, 88.dp, -2f),
    FanSpot(18.dp, 28.dp, 80.dp, 96.dp, 8f),
)
internal const val FAN_SIZE = 3

/** Up to three stamps fanned out at the right, the best one in front. With no pictures, a date stamp. */
@Composable
internal fun BoxScope.PictureFan(pictures: List<ObservationEntity>, s: Float, top: Dp, emptyDate: LocalDate?) {
    if (pictures.isEmpty()) {
        if (emptyDate != null) DateStamp(emptyDate, Modifier.align(Alignment.TopEnd).padding(end = 26.dp * s, top = top + 12.dp * s), 84.dp * s, 104.dp * s, 6f)
        return
    }
    val shown = pictures.take(FAN.size)
    val spots = FAN.takeLast(shown.size)
    shown.reversed().forEachIndexed { i, o ->
        val at = spots[i]
        mediaOf(o)?.let {
            Thumbnail(
                it, size = at.w * s, height = at.h * s, edge = 5.dp, rotation = at.rotation,
                modifier = Modifier.align(Alignment.TopEnd).padding(end = at.end * s, top = top + at.down * s),
            )
        }
    }
}

private fun shape(d: String): Path = PathParser().parsePathString(d).toPath()
private val FAR by lazy { shape("M0 236 Q70 194 150 226 T290 216 T390 222 V424 H0 Z") }
private val NEAR by lazy { shape("M0 260 Q90 230 190 254 T390 240 V424 H0 Z") }
private val HILL by lazy { shape("M0 294 Q110 256 220 280 T390 270 V424 H0 Z") }
private val ROOF by lazy { shape("M0 16 L38 -4 L76 16 Z") }

/** One outline, so a see-through cloud doesn't show its parts. */
private val CLOUD by lazy {
    Path.combine(
        PathOperation.Union,
        shape("M11 16 H73 A11 11 0 0 1 73 38 H11 A11 11 0 0 1 11 16 Z"),
        shape("M14 18 A16 16 0 0 1 43 9 A12 12 0 0 1 64 20 V24 H14 Z"),
    )
}
private val STARS = listOf(354f to 72f, 240f to 148f, 350f to 168f, 282f to 182f, 60f to 186f, 128f to 170f, 196f to 190f, 226f to 122f, 30f to 150f, 168f to 144f)

private fun DrawScope.scenery(sky: Sky) = withTransform({ scale(size.width / W, size.height / H, Offset.Zero) }) {
    drawRect(Brush.verticalGradient(0f to sky.top, 0.6f to sky.middle, 1f to sky.low, startY = 0f, endY = 260f), size = Size(W, H))
    if (sky == Sky.NIGHT) STARS.forEach { (x, y) -> drawCircle(Color.White.copy(alpha = 0.8f), 1.5f, Offset(x, y)) }
    drawCircle(sky.sun.copy(alpha = 0.28f), sky.sunRadius * 1.7f, sky.sunAt)
    drawCircle(sky.sun, sky.sunRadius, sky.sunAt)
    when (sky) {
        Sky.MORNING -> { cloud(268f, 100f, 0.9f, 0.75f); cloud(196f, 160f, 0.6f, 0.6f) }
        Sky.AFTERNOON -> { cloud(232f, 176f, 0.95f, 0.9f); cloud(36f, 168f, 0.7f, 0.75f) }
        Sky.EVENING -> { cloud(250f, 112f, 0.8f, 0.25f); cloud(196f, 158f, 0.6f, 0.25f) }
        Sky.NIGHT -> Unit
    }
    drawPath(FAR, sky.far)
    translate(120f, 206f) {
        drawRect(if (sky.dark) Color(0xFF4A558C) else Color(0xFFE9C9A8), Offset(6f, 16f), Size(64f, 34f))
        drawPath(ROOF, if (sky.dark) Color(0xFF5F6BA6) else Color(0xFFB4674B))
        val glass = if (sky.dark) Color(0xFFF2C95C) else Color(0xFF7FA9BF)
        listOf(13f, 26f, 43f, 56f).forEach { drawRoundRect(glass, Offset(it, 23f), Size(7f, 27f), CornerRadius(3.5f)) }
    }
    drawPath(NEAR, sky.near)
    tree(40f, 232f, 13f, sky.hill)
    tree(62f, 238f, 10f, sky.hill)
    tree(222f, 244f, 9f, sky.hill)
    drawPath(HILL, sky.hill)
}

private fun DrawScope.cloud(x: Float, y: Float, s: Float, alpha: Float) = translate(x, y) {
    scale(s, Offset.Zero) { drawPath(CLOUD, Color.White.copy(alpha = alpha)) }
}

private fun DrawScope.tree(x: Float, y: Float, r: Float, color: Color) {
    drawCircle(color, r, Offset(x, y))
    drawRect(color, Offset(x - 1.5f, y + r - 3f), Size(3f, 14f))
}
