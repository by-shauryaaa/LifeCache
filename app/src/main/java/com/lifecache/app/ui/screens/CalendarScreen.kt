package com.lifecache.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.lifecache.app.data.db.ObservationEntity
import com.lifecache.app.designsystem.LcTheme
import com.lifecache.app.designsystem.components.LcIcons
import com.lifecache.app.designsystem.components.Stamp
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale

private data class CollageSlot(val x: Dp, val y: Dp, val w: Dp, val h: Dp, val gradient: List<Color>)

private val COLLAGE_SLOTS = listOf(
    CollageSlot((-14).dp, 236.dp, 104.dp, 96.dp, listOf(Color(0xFF8E6BD8), Color(0xFFE58A3A))),
    CollageSlot(44.dp, 184.dp, 104.dp, 120.dp, listOf(Color(0xFF3D8BF2), Color(0xFFF2C94C))),
    CollageSlot(104.dp, 132.dp, 116.dp, 104.dp, listOf(Color(0xFFF4EFE6), Color(0xFFD9CFC0))),
    CollageSlot(162.dp, 86.dp, 104.dp, 128.dp, listOf(Color(0xFF2B2F6B), Color(0xFFE9A6C8))),
    CollageSlot(218.dp, 44.dp, 112.dp, 128.dp, listOf(Color(0xFFE8E2D6), Color(0xFFBFB4A2))),
    CollageSlot(276.dp, 4.dp, 104.dp, 112.dp, listOf(Color(0xFF7FB6F0), Color(0xFFE9F2FB))),
    CollageSlot(334.dp, (-34).dp, 96.dp, 104.dp, listOf(Color(0xFF9AA3B2), Color(0xFF4A5160))),
)

/**
 * Month calendar (`Calendar.dc.html`): stamp collage hero, month switcher, 7-column grid with
 * photo stamps, evidence dots, and today marker. Follows the system theme.
 */
@Composable
fun CalendarScreen(onClose: () -> Unit, onOpenDay: (String) -> Unit) {
    val repo = appContainer().timelineRepository
    val days by repo.days.collectAsStateWithLifecycle(emptyList())
    val dayMap = remember(days) { days.associate { it.dayKey to it.count } }
    val today = remember { LocalDate.now() }
    var month by remember { mutableStateOf(YearMonth.from(today)) }

    val from = remember(month) { month.atDay(1).toString() }
    val to = remember(month) { month.atEndOfMonth().toString() }
    val collagePhotos by remember(from, to) { repo.photos(from, to, limit = 7) }.collectAsStateWithLifecycle(emptyList())
    val firstPhotos by remember(from, to) { repo.firstPhotos(from, to) }.collectAsStateWithLifecycle(emptyMap())

    val c = LcTheme.colors
    val gridLineColor = if (c.isDark) Color.White.copy(alpha = 0.05f) else c.text.copy(alpha = 0.05f)
    val cellBorder = c.divider
    val headerBg = if (c.isDark) Color(0xFF121317) else c.surfaceMuted
    val pillBg = if (c.isDark) Color(0xCC282A30) else Color.White.copy(alpha = 0.88f)

    Scaffold(containerColor = c.background, contentWindowInsets = WindowInsets(0)) { _ ->
        Column(
            Modifier
                .fillMaxSize()
                .background(c.background)
                .verticalScroll(rememberScrollState())
                .windowInsetsPadding(WindowInsets(0))
                .padding(bottom = 24.dp),
        ) {
            // Top stamp collage on grid paper (`330.dp` + status bar padding)
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(330.dp)
                    .background(c.background)
                    .drawBehind {
                        val step = 24.dp.toPx()
                        var x = 0f
                        while (x <= size.width) {
                            drawLine(gridLineColor, Offset(x, 0f), Offset(x, size.height), 1.dp.toPx())
                            x += step
                        }
                        var y = 0f
                        while (y <= size.height) {
                            drawLine(gridLineColor, Offset(0f, y), Offset(size.width, y), 1.dp.toPx())
                            y += step
                        }
                    },
            ) {
                COLLAGE_SLOTS.forEachIndexed { idx, slot ->
                    val photo = collagePhotos.getOrNull(idx)
                    Stamp(
                        modifier = Modifier.offset(x = slot.x, y = slot.y).size(slot.w, slot.h),
                        edge = 8.dp,
                        hole = 3.dp,
                        step = 10.dp,
                    ) {
                        CollageTile(photo, slot.gradient)
                    }
                }

                // Bottom fade to background
                Box(
                    Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(120.dp)
                        .background(Brush.verticalGradient(0f to Color.Transparent, 0.78f to c.background, 1f to c.background)),
                )

                // Top floating Close + Today pills
                Row(
                    Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        Modifier.size(44.dp).clip(CircleShape).background(pillBg).clickable(onClick = onClose),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(LcIcons.Close, contentDescription = "Close", tint = c.text, modifier = Modifier.size(20.dp))
                    }
                    Row(
                        Modifier.height(44.dp).clip(CircleShape).background(pillBg).clickable { month = YearMonth.from(today) }
                            .padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(LcIcons.Today, contentDescription = null, tint = c.text, modifier = Modifier.size(18.dp))
                        Text("Today", style = LcTheme.type.bodyMuted.copy(fontWeight = FontWeight.Bold), color = c.text)
                    }
                }

                // Bottom-right month switcher
                Row(
                    Modifier.align(Alignment.BottomEnd).padding(end = 20.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        Modifier.size(44.dp).clip(CircleShape).clickable { month = month.minusMonths(1) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(LcIcons.KeyboardArrowLeft, contentDescription = "Previous month", tint = c.textMuted, modifier = Modifier.size(22.dp))
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(month.year.toString(), style = LcTheme.type.mono.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold), color = c.textMuted)
                        Text(
                            month.month.getDisplayName(TextStyle.FULL, Locale.ENGLISH),
                            style = LcTheme.type.display.copy(fontSize = 32.sp, lineHeight = 36.sp, letterSpacing = (-0.8).sp),
                            color = c.text,
                        )
                    }
                    Box(
                        Modifier.size(44.dp).clip(CircleShape).clickable { month = month.plusMonths(1) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(LcIcons.KeyboardArrowRight, contentDescription = "Next month", tint = c.textSubtle, modifier = Modifier.size(22.dp))
                    }
                }
            }

            // Weekday header strip
            HorizontalDivider(color = c.divider)
            Row(Modifier.fillMaxWidth().background(headerBg)) {
                listOf("S", "M", "T", "W", "T", "F", "S").forEachIndexed { idx, d ->
                    Box(
                        Modifier.weight(1f).height(34.dp).drawRightBorder(cellBorder, idx < 6),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(d, style = LcTheme.type.label.copy(fontSize = 11.sp), color = c.textSubtle)
                    }
                }
            }

            // Month cells
            val firstOffset = month.atDay(1).dayOfWeek.value % 7 // Sunday = 0
            val daysInMonth = month.lengthOfMonth()
            val totalCells = ((firstOffset + daysInMonth + 6) / 7) * 7
            val rowsCount = totalCells / 7

            for (row in 0 until rowsCount) {
                Row(Modifier.fillMaxWidth().background(c.background)) {
                    for (col in 0 until 7) {
                        val cellIndex = row * 7 + col
                        val dayNum = cellIndex - firstOffset + 1
                        val inMonth = dayNum in 1..daysInMonth
                        val date = if (inMonth) month.atDay(dayNum) else null
                        val key = date?.toString()
                        val photo = key?.let { firstPhotos[it] }
                        val count = key?.let { dayMap[it] } ?: 0
                        val isToday = date == today
                        val isPastOrHasData = date != null && (!date.isAfter(today) || count > 0)

                        Box(
                            Modifier
                                .weight(1f)
                                .height(64.dp)
                                .drawCellBorders(cellBorder, drawRight = col < 6)
                                .then(if (key != null && (count > 0 || photo != null)) Modifier.clickable { onOpenDay(key) } else Modifier),
                            contentAlignment = Alignment.Center,
                        ) {
                            when {
                                !inMonth -> Unit
                                photo != null -> {
                                    Stamp(Modifier.size(42.dp, 46.dp), edge = 4.dp, hole = 1.6.dp, step = 6.dp) {
                                        CollageTile(photo, listOf(Color(0xFF9CC3B9), Color(0xFF3E7F73)))
                                    }
                                }
                                isToday -> {
                                    Box(
                                        Modifier.size(36.dp).background(c.accent, CircleShape),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            dayNum.toString(),
                                            style = LcTheme.type.mono.copy(fontSize = 13.sp, fontWeight = FontWeight.ExtraBold),
                                            color = c.background,
                                        )
                                    }
                                }
                                else -> {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text(
                                            dayNum.toString(),
                                            style = LcTheme.type.mono.copy(
                                                fontSize = 13.sp,
                                                fontWeight = if (isPastOrHasData) FontWeight.ExtraBold else FontWeight.Medium,
                                            ),
                                            color = if (isPastOrHasData) c.text else c.textSubtle,
                                        )
                                        Box(Modifier.size(4.dp).background(if (count > 0) c.evidence else Color.Transparent, CircleShape))
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Bottom legend
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Stamp(Modifier.size(14.dp, 16.dp), edge = 2.dp, hole = 1.2.dp, step = 4.dp) {
                        Box(Modifier.fillMaxSize().background(c.evidence))
                    }
                    Text("Photos that day", style = LcTheme.type.label.copy(fontWeight = FontWeight.SemiBold), color = c.textSubtle)
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(Modifier.size(5.dp).background(c.evidence, CircleShape))
                    Text("Evidence, no photos", style = LcTheme.type.label.copy(fontWeight = FontWeight.SemiBold), color = c.textSubtle)
                }
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun CollageTile(photo: ObservationEntity?, fallbackGradient: List<Color>) {
    if (photo != null && photo.sourceUri.startsWith("content://")) {
        AsyncImage(
            model = photo.sourceUri,
            contentDescription = photo.title,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize().background(LcTheme.colors.surfaceMuted),
        )
    } else {
        Box(Modifier.fillMaxSize().background(Brush.linearGradient(fallbackGradient)))
    }
}

private fun Modifier.drawRightBorder(color: Color, draw: Boolean): Modifier =
    if (!draw) this else drawBehind {
        drawLine(color, Offset(size.width, 0f), Offset(size.width, size.height), 1.dp.toPx())
    }

private fun Modifier.drawCellBorders(color: Color, drawRight: Boolean): Modifier = drawBehind {
    val w = 1.dp.toPx()
    drawLine(color, Offset(0f, 0f), Offset(size.width, 0f), w)
    if (drawRight) drawLine(color, Offset(size.width, 0f), Offset(size.width, size.height), w)
}
