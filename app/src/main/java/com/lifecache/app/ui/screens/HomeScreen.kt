package com.lifecache.app.ui.screens

import android.app.Activity
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lifecache.app.data.db.DayKey
import com.lifecache.app.data.db.ObservationEntity
import com.lifecache.app.data.repo.OpenConflict
import com.lifecache.app.data.repo.bestImages
import com.lifecache.app.designsystem.LcTheme
import com.lifecache.app.designsystem.components.RailKind
import com.lifecache.app.designsystem.components.Stamp
import com.lifecache.app.designsystem.components.Thumbnail
import com.lifecache.app.designsystem.components.TimelineRow
import com.lifecache.app.designsystem.components.eventIcon
import com.lifecache.app.designsystem.components.label
import com.lifecache.app.designsystem.components.mediaOf
import com.lifecache.app.designsystem.components.tabBarSpace
import com.lifecache.app.ui.Fmt
import java.time.LocalDate
import java.time.LocalTime
import kotlinx.coroutines.flow.flowOf

private val SIDE = 20.dp
private const val MOMENTS = 4
private const val EARLIER_DAYS = 14

/**
 * Home (`Home2.dc.html`): a greeting in the sky, where you are on the hill below it, questions to ask,
 * the last few moments, a conflict still to settle, and earlier days as stamps.
 */
@Composable
fun HomeScreen(
    onAsk: (String) -> Unit,
    onOpenDay: (String) -> Unit,
    onOpenEvent: (String) -> Unit,
    onOpenWhy: (String) -> Unit,
    onOpenDays: () -> Unit,
    onOpenSettings: () -> Unit,
    settingsAlert: Boolean = false,
    active: Boolean = true,
) {
    val container = appContainer()
    val repo = container.timelineRepository
    val loaded by repo.days.collectAsStateWithLifecycle(null)
    val demo by container.settings.demoMode.collectAsStateWithLifecycle()
    val places by repo.places.collectAsStateWithLifecycle(emptyList())
    val labels = remember(places) { places.associate { it.id to it.label } }
    val c = LcTheme.colors

    val days = remember(loaded) { loaded.orEmpty().map { it.dayKey }.sortedDescending() }
    val latest = days.firstOrNull()
    val before = days.getOrNull(1)
    val earlier = remember(days) { days.drop(1).take(EARLIER_DAYS) }
    val day by remember(latest, demo) { latest?.let { repo.dayGraph(it) } ?: flowOf(null) }.collectAsStateWithLifecycle(null)
    val dayBefore by remember(before, demo) { before?.let { repo.dayGraph(it) } ?: flowOf(null) }.collectAsStateWithLifecycle(null)
    val photos by remember(earlier, demo) {
        if (earlier.isEmpty()) flowOf(emptyMap()) else repo.firstPhotos(earlier.last(), earlier.first())
    }.collectAsStateWithLifecycle(emptyMap())
    val here by repo.currentPlace.collectAsStateWithLifecycle(null)
    val conflicts by repo.openConflicts.collectAsStateWithLifecycle(emptyList())
    val questions = suggestions(days)

    val pictures = remember(day) { bestImages(day?.observations.orEmpty()).take(FAN_SIZE) }
    val moments = remember(day, labels, conflicts) { day?.let { momentsOf(it, labels, conflicts) }.orEmpty() }
    val older = remember(dayBefore, labels, conflicts) { dayBefore?.let { momentsOf(it, labels, conflicts) }.orEmpty() }

    var hour by remember { mutableIntStateOf(LocalTime.now().hour) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { hour = LocalTime.now().hour }
    val sky = Sky.at(hour)

    val list = rememberLazyListState()
    Box(Modifier.fillMaxSize().background(c.background)) {
        LazyColumn(
            Modifier.fillMaxSize(),
            state = list,
            contentPadding = PaddingValues(bottom = tabBarSpace()),
            verticalArrangement = Arrangement.spacedBy(22.dp),
        ) {
            // With live tracking the hill is where you are; otherwise it's the last thing recorded.
            val live = here
            val top = if (live == null) moments.firstOrNull() else null
            val date = latest?.let(DayKey::toDate)
            item {
                SkyHeader(
                    sky = sky,
                    hello = greeting(hour),
                    demo = demo,
                    live = live != null,
                    pill = when {
                        live != null -> "Now"
                        date == null -> "Welcome"
                        date == LocalDate.now() -> "Latest"
                        else -> relativeDay(date)
                    },
                    title = when {
                        live != null -> "At ${live.label ?: "an unnamed place"}"
                        date == null -> if (loaded == null || demo) "Loading…" else "Nothing yet"
                        else -> top?.title ?: relativeDay(date)
                    },
                    detail = when {
                        live != null -> "Since ${Fmt.time(live.since)}, ${duration(System.currentTimeMillis() - live.since)}"
                        date == null -> if (loaded == null || demo) "" else "Tap to allow access"
                        else -> top?.let { Fmt.range(it.time, it.end) } ?: LONG_DATE.format(date)
                    },
                    pictures = pictures,
                    stampDate = date,
                    settingsAlert = settingsAlert,
                    onOpenSettings = onOpenSettings,
                    onOpen = { if (latest != null) onOpenDay(latest) else onOpenSettings() },
                )
            }
            if (questions.isNotEmpty()) item { SuggestionChips(questions, onAsk) }
            if (latest != null) {
                // What the hill already says isn't "before this".
                val rest = when {
                    live != null -> moments.filterNot { it.title == "At ${live.label}" && it.end >= live.since }
                    top == null -> moments
                    else -> moments.drop(1)
                }
                val shown = rest.take(MOMENTS)
                // Early in the day there's little to show yet, so carry on into the day before.
                val more = if (shown.size < 2) older.take(MOMENTS - shown.size) else emptyList()
                if (shown.isNotEmpty()) item {
                    Column(Modifier.padding(horizontal = SIDE)) {
                        Heading("Before this", Modifier.padding(bottom = 4.dp))
                        Moments(shown, onOpenEvent, onOpenWhy)
                    }
                }
                if (more.isNotEmpty() && before != null) item {
                    Column(Modifier.padding(horizontal = SIDE)) {
                        Heading(relativeDay(DayKey.toDate(before)), Modifier.padding(bottom = 4.dp))
                        Moments(more, onOpenEvent, onOpenWhy)
                    }
                }
            }
            conflicts.firstOrNull()?.let { x -> item { ConflictCard(x, labels, onOpen = { onOpenEvent(x.event.id) }) } }
            if (earlier.isNotEmpty()) item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = SIDE), verticalAlignment = Alignment.CenterVertically) {
                        Heading("Earlier", Modifier.weight(1f))
                        Text(
                            "All days",
                            style = LcTheme.type.bodyMuted.copy(fontSize = 14.sp, fontWeight = FontWeight.Bold),
                            color = c.accent,
                            modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClick = onOpenDays).padding(horizontal = 8.dp, vertical = 10.dp),
                        )
                    }
                    LazyRow(contentPadding = PaddingValues(horizontal = SIDE, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(earlier, key = { it }) { key -> DayStamp(key, photos[key], onClick = { onOpenDay(key) }) }
                    }
                }
            }
        }
        StatusBarStrip(list, sky, active)
    }
}

/** Keeps the clock readable: clear over the sky, then solid as the page slides under it. */
@Composable
private fun StatusBarStrip(list: LazyListState, sky: Sky, active: Boolean) {
    val c = LcTheme.colors
    val bar = with(LocalDensity.current) { WindowInsets.statusBars.getTop(this) }
    val moved by remember { derivedStateOf { list.firstVisibleItemIndex > 0 || list.firstVisibleItemScrollOffset > 0 } }
    val pastSky by remember(bar) {
        derivedStateOf {
            val header = list.layoutInfo.visibleItemsInfo.firstOrNull { it.index == 0 }
            list.layoutInfo.totalItemsCount > 0 && list.layoutInfo.visibleItemsInfo.isNotEmpty() && (header == null || header.offset + header.size < bar)
        }
    }
    if (moved) Box(Modifier.fillMaxWidth().windowInsetsTopHeight(WindowInsets.statusBars).background((if (pastSky) c.background else sky.top).copy(alpha = 0.96f)))

    // The sky has its own colours, so the system's icons follow it rather than the theme.
    val view = LocalView.current
    val darkIcons = if (pastSky) !c.isDark else !sky.dark
    DisposableEffect(active, darkIcons, c.isDark) {
        val bars = (view.context as? Activity)?.window?.let { WindowCompat.getInsetsController(it, view) }
        if (active) {
            bars?.isAppearanceLightStatusBars = darkIcons
        } else {
            bars?.isAppearanceLightStatusBars = !c.isDark
        }
        onDispose { bars?.isAppearanceLightStatusBars = !c.isDark }
    }
}

@Composable
private fun Heading(text: String, modifier: Modifier = Modifier) {
    Text(text, style = LcTheme.type.title.copy(fontSize = 20.sp, lineHeight = 26.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.4).sp), color = LcTheme.colors.text, modifier = modifier)
}

@Composable
private fun Moments(moments: List<Moment>, onOpenEvent: (String) -> Unit, onOpenWhy: (String) -> Unit) {
    val c = LcTheme.colors
    moments.forEachIndexed { i, m ->
        TimelineRow(
            time = Fmt.time(m.time),
            isFirst = i == 0,
            isLast = i == moments.lastIndex,
            kind = if (m.kind == Tone.INFERRED) RailKind.INFERRED else RailKind.RECORDED,
            railColor = when (m.kind) { Tone.CONFLICT -> c.conflict; Tone.INFERRED -> c.inference; Tone.RECORDED -> c.evidence },
            bottomPadding = 10.dp,
        ) {
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                    .clickable { if (m.loose) onOpenWhy(m.id) else onOpenEvent(m.id) }
                    .padding(vertical = 10.dp),
            ) {
                Text(m.title, style = LcTheme.type.title.copy(fontSize = 16.sp, lineHeight = 22.sp), color = c.text, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(
                    m.detail,
                    style = LcTheme.type.bodyMuted.copy(lineHeight = 18.sp),
                    color = when (m.tone) { Tone.CONFLICT -> c.conflict; Tone.INFERRED -> c.inference; Tone.RECORDED -> c.textMuted },
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (m.pictures.isNotEmpty()) {
                    val one = m.pictures.size == 1
                    Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        m.pictures.mapNotNull(::mediaOf).forEach {
                            if (one) Thumbnail(it, size = 104.dp, height = 120.dp, edge = 6.dp, hole = 2.4.dp, step = 8.dp)
                            else Thumbnail(it, size = 76.dp, height = 92.dp, edge = 6.dp)
                        }
                    }
                }
            }
        }
    }
}

/** Two sources disagree and the user hasn't said which is right: ask, right here. */
@Composable
private fun ConflictCard(x: OpenConflict, labels: Map<String, String>, onOpen: () -> Unit) {
    val c = LcTheme.colors
    val settle = rememberSettle()
    Column(
        Modifier.padding(horizontal = SIDE).fillMaxWidth()
            .clip(RoundedCornerShape(24.dp)).background(c.surface).border(1.dp, c.outline, RoundedCornerShape(24.dp)).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(Modifier.fillMaxWidth().clickable(onClick = onOpen), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.size(40.dp).background(c.conflictContainer, RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) {
                Icon(eventIcon(x.event.title, conflict = true), null, tint = c.conflict, modifier = Modifier.size(20.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(
                    questionOf(x),
                    style = LcTheme.type.title.copy(fontSize = 16.sp, lineHeight = 22.sp), color = c.text,
                )
                Text(
                    "${relativeDay(DayKey.toDate(x.contradiction.dayKey))}. ${x.contradiction.explanation}",
                    style = LcTheme.type.bodyMuted.copy(fontSize = 14.sp, lineHeight = 20.sp), color = c.textMuted,
                )
            }
        }
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            x.sides.forEach { o ->
                val label = sideLabel(x, o, labels)
                Box(
                    Modifier.weight(1f).fillMaxHeight().heightIn(min = 46.dp).clip(RoundedCornerShape(15.dp)).border(1.dp, c.outline, RoundedCornerShape(15.dp))
                        .clickable { settle(x, o) }
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center,
                ) { Text(label, style = LcTheme.type.title.copy(fontSize = 14.sp), color = c.text, textAlign = TextAlign.Center) }
            }
        }
    }
}

/** An earlier day as a stamp: its first photo, or coloured paper. */
@Composable
private fun DayStamp(dayKey: String, photo: ObservationEntity?, onClick: () -> Unit) {
    val date = DayKey.toDate(dayKey)
    val media = photo?.let(::mediaOf)
    val ink = if (media != null) Color.White else INK
    Box(Modifier.size(88.dp, 104.dp).clickable(onClickLabel = Fmt.day(dayKey), onClick = onClick)) {
        if (media != null) Thumbnail(media, size = 88.dp, height = 104.dp, edge = 6.dp)
        else Stamp(Modifier.fillMaxSize(), edge = 6.dp, hole = 2.2.dp, step = 8.dp) { Box(Modifier.fillMaxSize().background(pastel(date))) }
        Column(
            Modifier
                .fillMaxSize()
                .padding(6.dp)
                .then(if (media != null) Modifier.background(Brush.verticalGradient(0.35f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.65f))) else Modifier)
                .padding(7.dp),
            verticalArrangement = Arrangement.Bottom,
        ) {
            Text(date.dayOfMonth.toString(), style = LcTheme.type.display.copy(fontSize = 24.sp, lineHeight = 26.sp), color = ink)
            Text(date.shortDay(), style = LcTheme.type.label, color = ink)
        }
    }
}
