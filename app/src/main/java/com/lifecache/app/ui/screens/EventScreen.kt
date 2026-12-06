package com.lifecache.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lifecache.app.data.db.ObservationEntity
import com.lifecache.app.data.db.Source
import com.lifecache.app.data.repo.ConflictView
import com.lifecache.app.data.repo.EventDetail
import com.lifecache.app.designsystem.LcTheme
import com.lifecache.app.designsystem.components.ConfidenceBadge
import com.lifecache.app.designsystem.components.ConflictSide
import com.lifecache.app.designsystem.components.ContradictionBanner
import com.lifecache.app.designsystem.components.EvidenceCard
import com.lifecache.app.designsystem.components.EvidenceGroupCard
import com.lifecache.app.designsystem.components.GraphLink
import com.lifecache.app.designsystem.components.GraphNode
import com.lifecache.app.designsystem.components.InferenceCard
import com.lifecache.app.designsystem.components.MiniGraph
import com.lifecache.app.designsystem.components.NodeKind
import com.lifecache.app.designsystem.components.label
import com.lifecache.app.designsystem.components.mediaOf
import com.lifecache.app.engine.Calendars
import com.lifecache.app.engine.ContradictionRules
import androidx.compose.foundation.layout.size
import com.lifecache.app.engine.InferenceRules
import com.lifecache.app.ui.Fmt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * D3.9 Event reconstruction (GUIDE §12.3 #4): conflicts first, then what was inferred (dashed),
 * then the raw evidence (solid), then how the confidence was worked out.
 */
@Composable
fun EventScreen(eventId: String, onBack: () -> Unit, onOpenItem: (String) -> Unit) {
    val container = appContainer()
    val detail by remember(eventId) { container.timelineRepository.eventDetail(eventId) }
        .collectAsStateWithLifecycle(null)
    val scope = rememberCoroutineScope()

    LcScreen(title = detail?.let { Fmt.day(it.event.dayKey) } ?: "Event", onBack = onBack) { padding ->
        val d = detail
        if (d == null) {
            PlaceholderBody(padding, listOf("Loading…"))
            return@LcScreen
        }
        val s = LcTheme.spacing
        val c = LcTheme.colors
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(s.lg),
            verticalArrangement = Arrangement.spacedBy(s.md),
        ) {
            Header(d)

            d.conflicts.forEach { conflict ->
                ContradictionBanner(
                    title = conflictTitle(conflict.contradiction.kind),
                    explanation = conflict.contradiction.explanation,
                    sides = sidesFor(conflict, d.placeLabels) { trusted ->
                        scope.launch {
                            withContext(Dispatchers.IO) {
                                container.graphRebuilder.resolve(
                                    d.event.dataset, d.event.dayKey, conflict.contradiction.key, trusted,
                                )
                            }
                        }
                    },
                )
            }

            SectionLabel("Experience graph")
            val (nodes, links) = remember(d) { graphOf(d) }
            MiniGraph(nodes, links, onTap = { n -> if (n.kind != NodeKind.EVENT) onOpenItem(itemOf(d, n.id)) })
            Text(
                "Solid: recorded evidence · dashed: inferred, linked to its signals · red: sources disagree. Tap a dot.",
                style = LcTheme.type.bodyMuted, color = c.textMuted,
            )

            if (d.inferences.isNotEmpty()) {
                SectionLabel("What we inferred")
                d.inferences.forEach { (inf, signals) ->
                    InferenceCard(
                        title = inferenceTitle(inf.kind),
                        explanation = inf.explanation,
                        confidence = inf.confidence,
                        signals = signals,
                        timeRange = Fmt.range(inf.start, inf.end),
                        ruleId = inf.ruleId,
                        kind = inf.kind,
                        onClick = { onOpenItem(inf.id) },
                    )
                }
            }

            SectionLabel("Evidence (${d.evidence.size})")
            evidenceGroups(d).forEach { g ->
                if (g.items.size == 1) {
                    val o = g.items.single()
                    EvidenceCard(
                        title = o.title,
                        source = o.source,
                        timeRange = Fmt.range(o.startTime, o.endTime),
                        place = o.placeId?.let { d.placeLabels[it] },
                        detail = o.text,
                        media = mediaOf(o),
                        onClick = { onOpenItem(o.id) },
                    )
                } else {
                    var open by remember(g.key) { mutableStateOf(false) }
                    EvidenceGroupCard(
                        title = g.label,
                        source = g.source,
                        count = g.items.size,
                        timeRange = Fmt.range(g.items.minOf { it.startTime }, g.items.maxOf { it.endTime ?: it.startTime }),
                        media = g.items.mapNotNull(::mediaOf),
                        expanded = open,
                        onToggle = { open = !open },
                    )
                    if (open) g.items.forEach { o ->
                        EvidenceCard(
                            title = o.title,
                            source = o.source,
                            timeRange = Fmt.range(o.startTime, o.endTime),
                            place = o.placeId?.let { d.placeLabels[it] },
                            media = mediaOf(o),
                            modifier = Modifier.padding(start = s.lg),
                            onClick = { onOpenItem(o.id) },
                        )
                    }
                }
            }

            HorizontalDivider(color = c.outline)
            SectionLabel("How sure, and why")
            d.score.modalities.forEach { m ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(s.sm)) {
                    Text(
                        "${m.source.label()}${if (m.count > 1) " ×${m.count}" else ""}",
                        style = LcTheme.type.body, color = c.text, modifier = Modifier.weight(0.38f),
                    )
                    LinearProgressIndicator(
                        progress = { m.score.toFloat() },
                        modifier = Modifier.weight(0.45f).padding(vertical = 6.dp),
                        color = c.evidence,
                        trackColor = c.surfaceMuted,
                    )
                    Text("%.2f".format(m.score), style = LcTheme.type.mono, color = c.textMuted, modifier = Modifier.weight(0.17f))
                }
            }
            val penalty = d.score.combined.coerceAtMost(0.99) - d.event.confidence
            Text(
                "Combined: %.2f".format(d.score.combined.coerceAtMost(0.99)) +
                    (if (penalty > 0.005) " · minus %.2f for sources that disagree".format(penalty) else "") +
                    " · final %.2f".format(d.event.confidence),
                style = LcTheme.type.bodyMuted, color = c.textMuted,
            )
            Text(
                "Each source type counts once, more items of one type add a little. A calendar slot alone is only intent (0.50).",
                style = LcTheme.type.bodyMuted, color = c.textMuted,
            )
        }
    }
}

/** Evidence of one kind: every WhatsApp session, every photo, each calendar entry on its own. */
private data class EvidenceGroup(val key: String, val label: String, val source: Source, val items: List<ObservationEntity>) {
    /** A single item keeps its own id (tap opens it); a group gets its own. */
    val id: String get() = items.singleOrNull()?.id ?: "group:$key"
}

/**
 * Groups an event's evidence so a busy event reads as "WhatsApp ×18" instead of 18 dots/cards.
 * Calendar, location, photos and recordings come first; past [max] groups the rest of the apps
 * share one "Other apps" group.
 */
private fun evidenceGroups(d: EventDetail, max: Int = 9): List<EvidenceGroup> {
    fun keyOf(o: ObservationEntity): Pair<String, String> = when (o.source) {
        Source.CALENDAR -> "cal:${o.id}" to o.title
        Source.LOCATION -> "loc:${o.placeId}" to (o.placeId?.let { d.placeLabels[it] } ?: "Location")
        Source.PHOTO -> if (o.text?.contains("received image", ignoreCase = true) == true) "received" to "Received images" else "photos" to "Photos"
        Source.SCREENSHOT -> "shots" to "Screenshots"
        Source.AUDIO -> "audio" to "Recordings"
        Source.APP_USAGE -> "app:${o.title}" to o.title
        Source.MESSAGE -> "msg" to "Messages"
    }
    val groups = d.evidence.groupBy { keyOf(it) }.map { (k, items) -> EvidenceGroup(k.first, k.second, items.first().source, items) }
    val order = listOf(Source.CALENDAR, Source.LOCATION, Source.PHOTO, Source.AUDIO, Source.SCREENSHOT, Source.MESSAGE, Source.APP_USAGE)
    val sorted = groups.sortedWith(compareBy<EvidenceGroup> { order.indexOf(it.source) }.thenByDescending { it.items.size }.thenBy { it.label })
    if (sorted.size <= max) return sorted
    val rest = sorted.drop(max - 1)
    return sorted.take(max - 1) + EvidenceGroup("other", "Other apps", Source.APP_USAGE, rest.flatMap { it.items }.sortedBy { it.startTime })
}

private fun EvidenceGroup.graphLabel(): String = if (items.size > 1) "$label ×${items.size}" else label

/** Nodes and typed links for the mini experience graph, one node per evidence group. */
private fun graphOf(d: EventDetail): Pair<List<GraphNode>, List<GraphLink>> {
    val groups = evidenceGroups(d)
    val groupOf = groups.flatMap { g -> g.items.map { it.id to g.id } }.toMap()
    val nodes = buildList {
        add(GraphNode(d.event.id, d.event.title, NodeKind.EVENT))
        groups.forEach { add(GraphNode(it.id, it.graphLabel(), NodeKind.EVIDENCE)) }
        d.inferences.forEach { (i, _) -> add(GraphNode(i.id, inferenceTitle(i.kind).removePrefix("Likely "), NodeKind.INFERENCE)) }
        d.conflicts.forEach { add(GraphNode(it.contradiction.id, "Conflict", NodeKind.CONFLICT)) }
    }
    val links = buildList {
        groups.forEach { add(GraphLink(it.id, d.event.id, NodeKind.EVIDENCE)) }
        d.inferences.forEach { (i, _) ->
            val sources = d.inferenceSources[i.id].orEmpty().mapNotNull(groupOf::get).distinct()
            if (sources.isEmpty()) add(GraphLink(i.id, d.event.id, NodeKind.INFERENCE))
            sources.forEach { add(GraphLink(i.id, it, NodeKind.INFERENCE)) }
        }
        d.conflicts.forEach { k -> k.sides.mapNotNull { groupOf[it.id] }.distinct().forEach { add(GraphLink(k.contradiction.id, it, NodeKind.CONFLICT)) } }
    }
    return nodes to links
}

/** The first item behind a graph node, for opening its "Why?" (groups open their first item). */
private fun itemOf(d: EventDetail, nodeId: String): String =
    evidenceGroups(d).firstOrNull { it.id == nodeId }?.items?.first()?.id ?: nodeId

@Composable
private fun Header(d: EventDetail) {
    val c = LcTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(LcTheme.spacing.xs)) {
        Text(d.event.title, style = LcTheme.type.display, color = c.text)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(LcTheme.spacing.sm)) {
            Text(Fmt.range(d.event.start, d.event.end), style = LcTheme.type.mono, color = c.textMuted)
            ConfidenceBadge(d.event.confidence)
        }
        val where = d.place ?: d.evidence.firstOrNull { it.source == Source.CALENDAR }?.let { o ->
            listOfNotNull(Calendars.calendar(o)?.let { "From your “$it” calendar" }, Calendars.location(o)).joinToString(" · ").ifEmpty { null }
        }
        where?.let {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                androidx.compose.material3.Icon(
                    if (d.place != null) com.lifecache.app.designsystem.components.LcIcons.LocationOn else com.lifecache.app.designsystem.components.LcIcons.CalendarMonth,
                    null, tint = c.textMuted, modifier = Modifier.size(17.dp),
                )
                Text(it, style = LcTheme.type.bodyMuted.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold), color = c.textMuted)
            }
        }
    }
}

@Composable
private fun SectionLabel(text: String) = com.lifecache.app.designsystem.components.SectionLabel(text)

/** The two choices of a conflict: the calendar entry vs. the strongest other evidence. */
private fun sidesFor(conflict: ConflictView, places: Map<String, String>, onPick: (String) -> Unit): List<ConflictSide> {
    val cal = conflict.sides.firstOrNull { it.source == Source.CALENDAR }
    val others = conflict.sides.filter { it.source != Source.CALENDAR }
    val other = others.firstOrNull { it.source == Source.PHOTO } ?: others.firstOrNull { it.source == Source.LOCATION } ?: others.firstOrNull()
    val picks = if (cal != null) listOfNotNull(cal, other) else conflict.sides.take(2)
    return picks.map { o ->
        ConflictSide(
            label = when {
                o.source == Source.CALENDAR && conflict.contradiction.kind == ContradictionRules.GHOST_EVENT -> "I was there"
                o.source == Source.CALENDAR -> "Calendar"
                conflict.contradiction.kind == ContradictionRules.GHOST_EVENT -> "I wasn't"
                else -> o.source.label()
            },
            detail = sideDetail(o, places),
            chosen = conflict.trustedId == o.id,
            onPick = { onPick(o.id) },
        )
    }
}

private fun sideDetail(o: ObservationEntity, places: Map<String, String>): String =
    when (o.source) {
        Source.CALENDAR -> o.placeId?.let { places[it] } ?: o.text ?: o.title
        else -> listOfNotNull(o.placeId?.let { places[it] }, Fmt.time(o.startTime)).joinToString(" · ")
    }

private fun conflictTitle(kind: String) = when (kind) {
    ContradictionRules.VENUE_MISMATCH -> "Venue mismatch"
    ContradictionRules.GHOST_EVENT -> "Calendar event you may have missed"
    ContradictionRules.IMPOSSIBLE_OVERLAP -> "Two places at once"
    ContradictionRules.CLOCK_MISMATCH -> "Camera clock looks off"
    else -> "Sources disagree"
}

fun inferenceTitle(kind: String) = when (kind) {
    InferenceRules.PRESENCE -> "Likely still there"
    InferenceRules.ATTENDANCE -> "Likely attended"
    InferenceRules.PRESENTING -> "Likely presenting"
    InferenceRules.SHARED_DOCUMENT -> "Likely shared a document"
    InferenceRules.TRAVEL -> "Travel"
    InferenceRules.PAID -> "Likely paid"
    InferenceRules.RIDE -> "Likely took a ride"
    InferenceRules.ALARMS -> "Alarms"
    InferenceRules.CALL -> "Likely on a call"
    InferenceRules.JOINED_ONLINE -> "Likely joined online"
    InferenceRules.UP_LATE -> "Up late"
    else -> kind.lowercase().replaceFirstChar { it.uppercase() }
}
