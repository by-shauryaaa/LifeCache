package com.lifecache.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.lifecache.app.data.db.DayKey
import com.lifecache.app.data.db.ObservationEntity
import com.lifecache.app.designsystem.LcTheme
import com.lifecache.app.designsystem.components.DemoPicture
import com.lifecache.app.designsystem.components.LcIcons
import com.lifecache.app.designsystem.components.Stamp
import com.lifecache.app.designsystem.components.tabBarSpace
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlinx.coroutines.launch

/** A collage stamp: [x] and [y] as fractions of the hero, so the cascade fits any phone. */
private data class CollageSlot(val x: Float, val y: Float, val w: Dp, val h: Dp, val rotation: Float)

private val COLLAGE_SLOTS = listOf(
    CollageSlot(-0.04f, 0.70f, 104.dp, 96.dp, -6f),
    CollageSlot(0.11f, 0.56f, 104.dp, 120.dp, 4f),
    CollageSlot(0.27f, 0.43f, 116.dp, 104.dp, -4f),
    CollageSlot(0.42f, 0.31f, 104.dp, 128.dp, 5f),
    CollageSlot(0.56f, 0.20f, 112.dp, 128.dp, -4f),
    CollageSlot(0.71f, 0.10f, 104.dp, 112.dp, 5f),
    CollageSlot(0.86f, 0.02f, 96.dp, 104.dp, 6f),
)

/** Older months you can always slide back to, even with nothing in them yet. */
private const val MIN_PAST_MONTHS = 2L

/**
 * The Days tab (`DaysMonth.dc.html`). Every month is one sheet: its stamps, its name and its days
 * slide up and down together, one month per swipe. It ends at this month: nothing has happened after it.
 */
@Composable
fun CalendarScreen(onOpenDay: (String) -> Unit) {
    val c = LcTheme.colors
    val days by appContainer().timelineRepository.days.collectAsStateWithLifecycle(null)
    val today = remember { LocalDate.now() }
    Box(Modifier.fillMaxSize().background(c.background)) {
        // The first month depends on the data, so wait for it (a few ms) before placing the pages.
        val loaded = days ?: return@Box
        val counts = remember(loaded) { loaded.associate { it.dayKey to it.count } }
        val thisMonth = YearMonth.from(today)
        val first = remember {
            val oldest = loaded.minOfOrNull { it.dayKey }?.let { YearMonth.from(DayKey.toDate(it)) }
            minOf(oldest ?: thisMonth, thisMonth.minusMonths(MIN_PAST_MONTHS))
        }
        val pages = ChronoUnit.MONTHS.between(first, thisMonth).toInt() + 1
        val pager = rememberPagerState(initialPage = pages - 1) { pages }
        val scope = rememberCoroutineScope()
        fun goTo(page: Int) {
            scope.launch { pager.animateScrollToPage(page.coerceIn(0, pages - 1)) }
        }

        Column(Modifier.fillMaxSize()) {
            VerticalPager(
                state = pager,
                modifier = Modifier.fillMaxWidth().weight(1f),
                beyondViewportPageCount = 1, // the neighbours are ready, stamps included, before you slide
                key = { first.plusMonths(it.toLong()).toString() },
            ) { page ->
                MonthPage(
                    month = first.plusMonths(page.toLong()),
                    today = today,
                    counts = counts,
                    onPrevious = if (page > 0) ({ goTo(page - 1) }) else null,
                    onNext = if (page < pages - 1) ({ goTo(page + 1) }) else null,
                    onOpenDay = onOpenDay,
                )
            }
            Spacer(Modifier.height(tabBarSpace() - 14.dp))
        }

        // The clock stays readable over the stamps.
        Box(Modifier.fillMaxWidth().windowInsetsTopHeight(WindowInsets.statusBars).background(c.background.copy(alpha = 0.9f)))
        // A way back, once you've slid to an older month.
        if (pager.currentPage < pages - 1) Row(
            Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(horizontal = 16.dp, vertical = 12.dp)
                .height(44.dp).clip(CircleShape).background(if (c.isDark) Color(0xE6282A30) else Color.White.copy(alpha = 0.92f))
                .clickable { goTo(pages - 1) }.padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(LcIcons.Today, contentDescription = null, tint = c.text, modifier = Modifier.size(18.dp))
            Text("This month", style = LcTheme.type.bodyMuted.copy(fontWeight = FontWeight.Bold), color = c.text)
        }
    }
}

/** One month's sheet, exactly as tall as the screen: stamps on top, days below. */
@Composable
private fun MonthPage(
    month: YearMonth,
    today: LocalDate,
    counts: Map<String, Int>,
    onPrevious: (() -> Unit)?,
    onNext: (() -> Unit)?,
    onOpenDay: (String) -> Unit,
) {
    val repo = appContainer().timelineRepository
    val from = month.atDay(1).toString()
    val to = month.atEndOfMonth().toString()
    val collage by remember(month) { repo.photos(from, to, limit = COLLAGE_SLOTS.size) }.collectAsStateWithLifecycle(emptyList())
    val photos by remember(month) { repo.firstPhotos(from, to) }.collectAsStateWithLifecycle(emptyMap())

    BoxWithConstraints(Modifier.fillMaxSize().background(LcTheme.colors.background)) {
        val short = maxHeight < 560.dp // landscape: the sheet scrolls before it turns
        // Every month's days take the same height, so the stamps and the name don't jump between sheets.
        val days = if (short) 300.dp else (maxHeight * 0.53f).coerceAtMost(400.dp)
        Column(Modifier.fillMaxSize().then(if (short) Modifier.verticalScroll(rememberScrollState()) else Modifier)) {
            Hero(month, collage, onPrevious, onNext, if (short) Modifier.height(260.dp) else Modifier.weight(1f))
            Weekdays()
            Days(month, today, counts, photos, days, onOpenDay)
        }
    }
}

@Composable
private fun Hero(month: YearMonth, collage: List<ObservationEntity>, onPrevious: (() -> Unit)?, onNext: (() -> Unit)?, modifier: Modifier) {
    val c = LcTheme.colors
    val paperLine = if (c.isDark) Color.White.copy(alpha = 0.05f) else c.text.copy(alpha = 0.05f)
    BoxWithConstraints(
        modifier.fillMaxWidth().drawBehind {
            val step = 24.dp.toPx()
            var x = 0f
            while (x <= size.width) {
                drawLine(paperLine, Offset(x, 0f), Offset(x, size.height), 1.dp.toPx())
                x += step
            }
            var y = 0f
            while (y <= size.height) {
                drawLine(paperLine, Offset(0f, y), Offset(size.width, y), 1.dp.toPx())
                y += step
            }
        },
    ) {
        val w = maxWidth
        val h = maxHeight
        // One stamp per picture. A month with none keeps its paper empty rather than showing blank stamps.
        COLLAGE_SLOTS.take(collage.size).forEachIndexed { idx, slot ->
            Stamp(Modifier.offset(x = w * slot.x, y = h * slot.y).size(slot.w, slot.h), edge = 8.dp, hole = 3.dp, step = 10.dp, rotation = slot.rotation) {
                CollageTile(collage[idx])
            }
        }
        if (collage.isEmpty()) {
            Text("No pictures this month", style = LcTheme.type.bodyMuted, color = c.textSubtle, modifier = Modifier.align(Alignment.Center))
        }
        // Fades into the days below.
        Box(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(120.dp)
                .background(Brush.verticalGradient(0f to c.background.copy(alpha = 0f), 0.78f to c.background, 1f to c.background)),
        )
        Row(
            Modifier.align(Alignment.BottomEnd).padding(end = 20.dp, bottom = 10.dp),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Arrow(LcIcons.ExpandLess, "Previous month", onPrevious)
            Arrow(LcIcons.ExpandMore, "Next month", onNext)
            Column(Modifier.padding(start = 6.dp), horizontalAlignment = Alignment.End) {
                Text(month.year.toString(), style = LcTheme.type.mono.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold), color = c.textMuted)
                Text(
                    month.month.getDisplayName(TextStyle.FULL, Locale.ENGLISH),
                    style = LcTheme.type.display.copy(fontSize = 32.sp, lineHeight = 36.sp, letterSpacing = (-0.8).sp),
                    color = c.text,
                )
            }
        }
    }
}

@Composable
private fun Arrow(icon: ImageVector, label: String, onClick: (() -> Unit)?) {
    Box(
        Modifier.size(44.dp).clip(CircleShape).alpha(if (onClick == null) 0.3f else 1f).clickable(enabled = onClick != null) { onClick?.invoke() },
        contentAlignment = Alignment.Center,
    ) { Icon(icon, contentDescription = label, tint = LcTheme.colors.textMuted, modifier = Modifier.size(22.dp)) }
}

@Composable
private fun Weekdays() {
    val c = LcTheme.colors
    Row(Modifier.fillMaxWidth()) {
        listOf("S", "M", "T", "W", "T", "F", "S").forEach { d ->
            Box(Modifier.weight(1f).height(34.dp), contentAlignment = Alignment.Center) {
                Text(d, style = LcTheme.type.label, color = c.textMuted)
            }
        }
    }
}

@Composable
private fun Days(
    month: YearMonth,
    today: LocalDate,
    counts: Map<String, Int>,
    photos: Map<String, ObservationEntity>,
    height: Dp,
    onOpenDay: (String) -> Unit,
) {
    val c = LcTheme.colors
    val lead = month.atDay(1).dayOfWeek.value % 7 // Sunday = 0
    val rows = (lead + month.lengthOfMonth() + 6) / 7
    Column(Modifier.fillMaxWidth().height(height)) {
        for (row in 0 until rows) {
            Row(Modifier.fillMaxWidth().weight(1f)) {
                for (col in 0 until 7) {
                    val n = row * 7 + col - lead + 1
                    val date = if (n in 1..month.lengthOfMonth()) month.atDay(n) else null
                    val key = date?.toString()
                    val photo = key?.let(photos::get)
                    val count = key?.let(counts::get) ?: 0
                    Box(
                        Modifier
                            .weight(1f)
                            .fillMaxSize()
                            .topLine(c.outline)
                            .then(if (key != null && (count > 0 || photo != null)) Modifier.clickable { onOpenDay(key) } else Modifier),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (date != null) Day(date, photo, count, today)
                    }
                }
            }
        }
    }
}

@Composable
private fun Day(date: LocalDate, photo: ObservationEntity?, count: Int, today: LocalDate) {
    val c = LcTheme.colors
    val number = LcTheme.type.mono.copy(fontSize = 13.sp, fontWeight = FontWeight.ExtraBold)
    when {
        photo != null -> Stamp(Modifier.size(44.dp, 52.dp), edge = 4.dp, hole = 1.6.dp, step = 6.dp) {
            Box(Modifier.fillMaxSize()) {
                CollageTile(photo)
                val isToday = date == today
                Text(
                    date.dayOfMonth.toString(),
                    style = number.copy(fontSize = 11.sp, lineHeight = 13.sp),
                    color = if (isToday) c.background else Color.White,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .background(if (isToday) c.accent else Color.Black.copy(alpha = 0.55f), RoundedCornerShape(topEnd = 6.dp))
                        .padding(horizontal = 4.dp, vertical = 1.dp),
                )
            }
        }
        date == today -> Box(Modifier.size(36.dp).background(c.accent, CircleShape), contentAlignment = Alignment.Center) {
            Text(date.dayOfMonth.toString(), style = number, color = c.background)
        }
        else -> Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            val past = !date.isAfter(today)
            Text(
                date.dayOfMonth.toString(),
                style = if (past) number else number.copy(fontWeight = FontWeight.Medium),
                color = if (past) c.text else c.textSubtle,
            )
            Box(Modifier.size(4.dp).background(if (count > 0) c.evidence else Color.Transparent, CircleShape))
        }
    }
}

@Composable
private fun CollageTile(photo: ObservationEntity) {
    if (photo.sourceUri.startsWith("content://")) {
        AsyncImage(
            model = photo.sourceUri,
            contentDescription = photo.title,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize().background(LcTheme.colors.surfaceMuted),
        )
    } else {
        DemoPicture(photo.sourceUri, photo.title, Modifier.fillMaxSize())
    }
}

private fun Modifier.topLine(color: Color): Modifier = drawBehind {
    drawLine(color, Offset.Zero, Offset(size.width, 0f), 1.dp.toPx())
}
