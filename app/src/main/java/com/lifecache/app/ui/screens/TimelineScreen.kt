package com.lifecache.app.ui.screens

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lifecache.app.data.db.EdgeType
import com.lifecache.app.data.db.EventEntity
import com.lifecache.app.data.db.InferenceEntity
import com.lifecache.app.data.repo.DayView
import com.lifecache.app.designsystem.LcTheme
import com.lifecache.app.designsystem.components.EventCard
import com.lifecache.app.designsystem.components.EvidenceCard
import com.lifecache.app.designsystem.components.InferenceCard
import com.lifecache.app.designsystem.components.PhoneUseRow
import com.lifecache.app.designsystem.components.mediaOf
import com.lifecache.app.engine.Clusterer
import com.lifecache.app.designsystem.components.TimelineRow
import com.lifecache.app.ui.Fmt

/**
 * Day timeline (GUIDE §12.3 #3): the engine's events on a solid rail, and inferences that sit
 * between events (travel) on a dashed one. Tap an event for its reconstruction.
 * Until a day has been built, its raw evidence is shown instead.
 */
@Composable
fun TimelineScreen(
    dayKey: String,
    onBack: () -> Unit,
    onOpenEvent: (String) -> Unit,
    onOpenItem: (String) -> Unit,
) {
    val repo = appContainer().timelineRepository
    val day by remember(dayKey) { repo.dayGraph(dayKey) }.collectAsStateWithLifecycle(null)
    val places by repo.places.collectAsStateWithLifecycle(emptyList())
    val labels = remember(places) { places.associate { it.id to it.label } }

    val subtitle = day?.let { d ->
        val events = d.events.count { !Clusterer.isPhoneUse(it.id) }
        listOfNotNull(
            "$events event${if (events == 1) "" else "s"}",
            d.inferences.size.takeIf { it > 0 }?.let { "$it inferred" },
            d.contradictions.size.takeIf { it > 0 }?.let { "$it conflict${if (it == 1) "" else "s"}" },
        ).joinToString(" · ")
    }
    LcScreen(title = Fmt.day(dayKey), onBack = onBack, subtitle = subtitle) { padding ->
        val d = day
        LazyColumn(Modifier.fillMaxSize().padding(padding), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 28.dp)) {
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
                            is Row.Event -> if (Clusterer.isPhoneUse(r.e.id)) TimelineRow(
                                time = Fmt.time(r.e.start), isFirst = first, isLast = last,
                                dashed = true, railColor = LcTheme.colors.textMuted,
                            ) {
                                PhoneUseRow(r.e.title, Fmt.range(r.e.start, r.e.end), onClick = { onOpenEvent(r.e.id) })
                            } else TimelineRow(time = Fmt.time(r.e.start), isFirst = first, isLast = last) {
                                EventCard(
                                    title = r.e.title,
                                    timeRange = Fmt.range(r.e.start, r.e.end),
                                    confidence = r.e.confidence,
                                    evidenceCount = d.supportsOf(r.e.id).size,
                                    place = r.e.placeId?.let { labels[it] },
                                    conflicts = d.contradictionsOf(r.e.id).size,
                                    inferences = d.inferencesOf(r.e.id).size,
                                    media = d.supportsOf(r.e.id).toSet().let { ids -> d.observations.filter { it.id in ids }.mapNotNull(::mediaOf) },
                                    onClick = { onOpenEvent(r.e.id) },
                                )
                            }
                            is Row.Inference -> TimelineRow(
                                time = Fmt.time(r.i.start), isFirst = first, isLast = last,
                                dashed = true, railColor = LcTheme.colors.inference,
                            ) {
                                InferenceCard(
                                    title = inferenceTitle(r.i.kind),
                                    explanation = r.i.explanation,
                                    confidence = r.i.confidence,
                                    signals = d.edges.count { it.fromId == r.i.id && it.type == EdgeType.DERIVED_FROM },
                                    timeRange = Fmt.range(r.i.start, r.i.end),
                                    kind = r.i.kind,
                                    onClick = { onOpenItem(r.i.id) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private sealed interface Row {
    val id: String
    val start: Long
    data class Event(val e: EventEntity) : Row { override val id = e.id; override val start = e.start }
    data class Inference(val i: InferenceEntity) : Row { override val id = i.id; override val start = i.start }
}

/** Phone-use rows under two minutes are left out: they'd only be noise between real events. */
private fun rows(d: DayView): List<Row> =
    (d.events.filter { !Clusterer.isPhoneUse(it.id) || it.end - it.start >= PHONE_ROW_MIN_MS }.map { Row.Event(it) } +
        d.looseInferences.map { Row.Inference(it) }).sortedBy { it.start }

private const val PHONE_ROW_MIN_MS = 2 * 60_000L

/** What the rail styles mean: solid recorded, dashed inferred, quiet phone use. */
@Composable
private fun Legend() {
    val c = LcTheme.colors
    androidx.compose.foundation.layout.Row(
        Modifier.padding(start = 4.dp, bottom = 12.dp),
        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(14.dp),
    ) {
        Text("━ Recorded", style = LcTheme.type.label, color = c.evidence)
        Text("┅ Inferred", style = LcTheme.type.label, color = c.inference)
        Text("┄ Phone use", style = LcTheme.type.label, color = c.textMuted)
    }
}
