package com.lifecache.app.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lifecache.app.data.db.DayKey
import com.lifecache.app.data.db.EdgeType
import com.lifecache.app.data.db.EventEntity
import com.lifecache.app.data.db.InferenceEntity
import com.lifecache.app.data.repo.DayView
import com.lifecache.app.data.repo.OpenConflict
import com.lifecache.app.designsystem.LcTheme
import com.lifecache.app.designsystem.components.EventCard
import com.lifecache.app.designsystem.components.EvidenceCard
import com.lifecache.app.designsystem.components.InferenceCard
import com.lifecache.app.designsystem.components.LcIcons
import com.lifecache.app.designsystem.components.PhoneUseRow
import com.lifecache.app.designsystem.components.RailKind
import com.lifecache.app.designsystem.components.TimelineRow
import com.lifecache.app.designsystem.components.mediaOf
import com.lifecache.app.engine.Clusterer
import com.lifecache.app.ui.Fmt

/**
 * One day, as a trail (`DayTrail.dc.html`) or a simple list (`DaySimple.dc.html`): solid rail for recorded
 * events, dashed for loose inferences, dotted for quiet phone-use rows. Tap an event for its reconstruction.
 * Swipe sideways for the day before or after, wherever the day was opened from.
 */
@Composable
fun TimelineScreen(
    dayKey: String,
    onBack: () -> Unit,
    onOpenEvent: (String) -> Unit,
    onOpenItem: (String) -> Unit,
) {
    val container = appContainer()
    val settings = container.settings
    val repo = container.timelineRepository
    val summaries by remember { repo.days }.collectAsStateWithLifecycle(null)
    val places by repo.places.collectAsStateWithLifecycle(emptyList())
    val labels = remember(places) { places.associate { it.id to it.label } }
    // Which day is in front, by key: a sync can add days and shift the page numbers.
    var current by rememberSaveable { mutableStateOf(dayKey) }
    val keys = remember(summaries) { summaries?.let { l -> (l.map { it.dayKey } + dayKey).distinct().sorted() } }

    if (keys == null) {
        LcScreen(title = LONG_DATE.format(DayKey.toDate(current)), onBack = onBack) { }
        return
    }
    key(keys) {
        val pager = rememberPagerState(initialPage = keys.indexOf(current).coerceAtLeast(0)) { keys.size }
        LaunchedEffect(pager) { snapshotFlow { pager.settledPage }.collect { current = keys[it] } }
        val shown = keys[pager.currentPage]
        val day by remember(shown) { repo.dayGraph(shown) }.collectAsStateWithLifecycle(null)
        val simple by settings.simpleDay.collectAsStateWithLifecycle()
        val conflicts by repo.openConflicts.collectAsStateWithLifecycle(emptyList())
        val paper = if (simple) LcTheme.colors.background else trailMap().paper
        Scaffold(
            containerColor = paper,
            contentWindowInsets = WindowInsets.safeDrawing,
            topBar = { DayBar(shown, day?.let(::subtitleOf), simple, paper, onBack, onSimple = settings::setSimpleDay) },
        ) { padding ->
            HorizontalPager(
                state = pager,
                modifier = Modifier.fillMaxSize().padding(padding),
                beyondViewportPageCount = 1,
                key = { keys[it] },
            ) { page -> DayPage(keys[page], simple, labels, conflicts, onOpenEvent, onOpenItem) }
        }
    }
}

private fun subtitleOf(d: DayView): String {
    val events = d.events.count { !Clusterer.isPhoneUse(it.id) }
    return listOfNotNull(
        "$events event${if (events == 1) "" else "s"}",
        d.inferences.size.takeIf { it > 0 }?.let { "$it inferred" },
        d.contradictions.size.takeIf { it > 0 }?.let { "$it conflict${if (it == 1) "" else "s"}" },
    ).joinToString(", ")
}

@Composable
private fun DayBar(dayKey: String, subtitle: String?, simple: Boolean, paper: Color, onBack: () -> Unit, onSimple: (Boolean) -> Unit) {
    val c = LcTheme.colors
    Column(
        Modifier
            .background(paper)
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
            .padding(top = 4.dp, bottom = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(Modifier.padding(start = 8.dp, end = 20.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Box(Modifier.size(48.dp).clip(CircleShape).clickable(onClick = onBack), contentAlignment = Alignment.Center) {
                Icon(LcIcons.ArrowBack, contentDescription = "Back", tint = c.text, modifier = Modifier.size(24.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(
                    LONG_DATE.format(DayKey.toDate(dayKey)),
                    style = LcTheme.type.display.copy(fontSize = 22.sp, lineHeight = 28.sp),
                    color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                Text(subtitle.orEmpty(), style = LcTheme.type.bodyMuted.copy(fontWeight = FontWeight.SemiBold), color = c.textMuted, maxLines = 1)
            }
        }
        Row(Modifier.padding(horizontal = 20.dp).fillMaxWidth().background(c.surface, CircleShape).padding(4.dp)) {
            listOf(Triple(false, "Trail", LcIcons.Route), Triple(true, "Simple", LcIcons.ViewAgenda)).forEach { (value, label, icon) ->
                val on = simple == value
                val tint = if (on) Color.White else c.textMuted
                Row(
                    Modifier.weight(1f).height(44.dp).clip(CircleShape).background(if (on) c.album else Color.Transparent)
                        .selectable(selected = on, role = Role.RadioButton) { onSimple(value) },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                ) {
                    Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
                    Text(label, style = LcTheme.type.title.copy(fontSize = 15.sp, fontWeight = FontWeight.ExtraBold), color = tint)
                }
            }
        }
    }
}

@Composable
private fun DayPage(
    dayKey: String,
    simple: Boolean,
    labels: Map<String, String>,
    conflicts: List<OpenConflict>,
    onOpenEvent: (String) -> Unit,
    onOpenItem: (String) -> Unit,
) {
    val repo = appContainer().timelineRepository
    val day by remember(dayKey) { repo.dayGraph(dayKey) }.collectAsStateWithLifecycle(null)
    val d = day
    if (!simple && d != null && d.events.isNotEmpty()) {
        DayTrail(d, labels, conflicts, onOpenEvent, onOpenItem)
        return
    }
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 28.dp),
    ) {
        when {
            d == null -> item { Text("Loading…", style = LcTheme.type.body, color = LcTheme.colors.textMuted) }
            d.events.isEmpty() && d.observations.isEmpty() -> item {
                Text("Nothing recorded on this day.", style = LcTheme.type.body, color = LcTheme.colors.textMuted)
            }
            d.events.isEmpty() -> itemsIndexed(d.observations, key = { _, o -> o.id }) { i, o ->
                TimelineRow(time = Fmt.time(o.startTime), isFirst = i == 0, isLast = i == d.observations.lastIndex) {
                    EvidenceCard(
                        title = o.title, source = o.source, timeRange = Fmt.range(o.startTime, o.endTime),
                        place = o.placeId?.let { labels[it] }, detail = o.text, media = mediaOf(o), onClick = { onOpenItem(o.id) },
                    )
                }
            }
            else -> {
                item { Legend() }
                val rows = rows(d)
                itemsIndexed(rows, key = { _, r -> r.id }) { i, r ->
                    val first = i == 0
                    val last = i == rows.lastIndex
                    when (r) {
                        is DayRow.Event -> if (Clusterer.isPhoneUse(r.e.id)) {
                            TimelineRow(
                                time = Fmt.time(r.e.start), isFirst = first, isLast = last,
                                kind = RailKind.PHONE,
                            ) {
                                PhoneUseRow(r.e.title, Fmt.range(r.e.start, r.e.end), onClick = { onOpenEvent(r.e.id) })
                            }
                        } else {
                            val conflicts = d.contradictionsOf(r.e.id)
                            val inferences = d.inferencesOf(r.e.id)
                            val media = d.supportsOf(r.e.id).toSet().let { ids -> d.observations.filter { it.id in ids }.mapNotNull(::mediaOf) }
                            val inlineInf = inferences.firstOrNull()?.takeIf { media.isEmpty() && conflicts.isEmpty() }?.let { inf ->
                                inf.kind to "${inferenceTitle(inf.kind)} · ${"%.2f".format(inf.confidence)}"
                            }
                            val conflictHint = conflicts.firstOrNull()?.explanation?.substringBefore(" for ")?.takeIf { it.length <= 28 }
                                ?: conflicts.firstOrNull()?.let { "Sources disagree" }
                            TimelineRow(
                                time = Fmt.time(r.e.start), isFirst = first, isLast = last,
                                kind = RailKind.RECORDED,
                                railColor = if (conflicts.isNotEmpty()) LcTheme.colors.conflict else LcTheme.colors.evidence,
                            ) {
                                EventCard(
                                    title = r.e.title,
                                    timeRange = Fmt.range(r.e.start, r.e.end),
                                    confidence = r.e.confidence,
                                    evidenceCount = d.supportsOf(r.e.id).size,
                                    place = r.e.placeId?.let { labels[it] },
                                    conflicts = conflicts.size,
                                    inferences = inferences.size,
                                    media = media,
                                    inlineInference = inlineInf,
                                    conflictHint = conflictHint,
                                    onClick = { onOpenEvent(r.e.id) },
                                )
                            }
                        }
                        is DayRow.Inference -> TimelineRow(
                            time = Fmt.time(r.i.start), isFirst = first, isLast = last,
                            kind = RailKind.INFERRED,
                        ) {
                            InferenceCard(
                                title = inferenceTitle(r.i.kind),
                                explanation = r.i.explanation,
                                confidence = r.i.confidence,
                                signals = d.edges.count { it.fromId == r.i.id && it.type == EdgeType.DERIVED_FROM },
                                timeRange = Fmt.range(r.i.start, r.i.end),
                                kind = r.i.kind,
                                showMeta = false,
                                onClick = { onOpenItem(r.i.id) },
                            )
                        }
                    }
                }
            }
        }
    }
}

private sealed interface DayRow {
    val id: String
    val start: Long
    data class Event(val e: EventEntity) : DayRow { override val id = e.id; override val start = e.start }
    data class Inference(val i: InferenceEntity) : DayRow { override val id = i.id; override val start = i.start }
}

/** Phone-use rows under two minutes are left out: they'd only be noise between real events. */
private fun rows(d: DayView): List<DayRow> =
    (d.events.filter { !Clusterer.isPhoneUse(it.id) || it.end - it.start >= PHONE_ROW_MIN_MS }.map { DayRow.Event(it) } +
        d.looseInferences.map { DayRow.Inference(it) }).sortedBy { it.start }

private const val PHONE_ROW_MIN_MS = 2 * 60_000L

/** Legend matching `Timeline.dc.html`: drawn solid, dashed, and dotted bars. */
@Composable
private fun Legend() {
    val c = LcTheme.colors
    Row(Modifier.padding(start = 4.dp, bottom = 14.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        LegendSwatch("Recorded", c.evidence, dashed = false, dotted = false)
        LegendSwatch("Inferred", c.inference, dashed = true, dotted = false)
        LegendSwatch("Phone use", c.textMuted, dashed = false, dotted = true, lineColor = c.textSubtle)
    }
}

@Composable
private fun LegendSwatch(label: String, textColor: Color, dashed: Boolean, dotted: Boolean, lineColor: Color = textColor) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        Canvas(Modifier.size(width = 14.dp, height = 4.dp)) {
            val y = size.height / 2f
            val effect = when {
                dashed -> PathEffect.dashPathEffect(floatArrayOf(6f, 4f))
                dotted -> PathEffect.dashPathEffect(floatArrayOf(2f, 4f))
                else -> null
            }
            drawLine(lineColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 2.dp.toPx(), pathEffect = effect)
        }
        Text(label, style = LcTheme.type.label.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold), color = textColor)
    }
}
