package com.lifecache.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lifecache.app.data.db.ObservationEntity
import com.lifecache.app.data.db.Source
import com.lifecache.app.data.repo.ConflictView
import com.lifecache.app.data.repo.EventDetail
import com.lifecache.app.designsystem.LcTheme
import com.lifecache.app.designsystem.components.Chevron
import com.lifecache.app.designsystem.components.ConfidenceBadge
import com.lifecache.app.designsystem.components.ConflictSide
import com.lifecache.app.designsystem.components.ContradictionBanner
import com.lifecache.app.designsystem.components.GraphLink
import com.lifecache.app.designsystem.components.GraphNode
import com.lifecache.app.designsystem.components.IconTile
import com.lifecache.app.designsystem.components.InferenceCard
import com.lifecache.app.designsystem.components.LcCard
import com.lifecache.app.designsystem.components.LcIcons
import com.lifecache.app.designsystem.components.MiniGraph
import com.lifecache.app.designsystem.components.NodeKind
import com.lifecache.app.designsystem.components.SectionLabel
import com.lifecache.app.designsystem.components.Thumbnail
import com.lifecache.app.designsystem.components.ThumbnailStrip
import com.lifecache.app.designsystem.components.eventIcon
import com.lifecache.app.designsystem.components.label
import com.lifecache.app.designsystem.components.mediaOf
import com.lifecache.app.designsystem.components.observationIcon
import com.lifecache.app.engine.Calendars
import com.lifecache.app.engine.ContradictionRules
import com.lifecache.app.engine.InferenceRules
import com.lifecache.app.ui.Fmt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Event reconstruction (`Event.dc.html`): hero header, conflict banner, experience graph card,
 * inferences, unified Evidence list card with collapsible app groups, and "How sure, and why" card.
 */
@Composable
fun EventScreen(eventId: String, onBack: () -> Unit, onOpenItem: (String) -> Unit) {
    val container = appContainer()
    val detail by remember(eventId) { container.timelineRepository.eventDetail(eventId) }
        .collectAsStateWithLifecycle(null)
    val scope = rememberCoroutineScope()

    LcScreen(
        title = detail?.let { Fmt.day(it.event.dayKey) } ?: "Event",
        onBack = onBack,
        quietTitle = true,
    ) { padding ->
        val d = detail
        if (d == null) {
            PlaceholderBody(padding, listOf("Loading…"))
            return@LcScreen
        }
        val c = LcTheme.colors
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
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

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionLabel("Experience graph")
                val (nodes, links) = remember(d) { graphOf(d) }
                MiniGraph(
                    nodes = nodes,
                    links = links,
                    centerIcon = eventIcon(d.event.title, d.conflicts.isNotEmpty()),
                    onTap = { n -> if (n.kind != NodeKind.EVENT) onOpenItem(itemOf(d, n.id)) },
                )
                Row(
                    Modifier.padding(horizontal = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Text("● recorded", style = LcTheme.type.label.copy(fontSize = 11.sp, fontWeight = FontWeight.SemiBold), color = c.textMuted)
                    Text("◌ inferred", style = LcTheme.type.label.copy(fontSize = 11.sp, fontWeight = FontWeight.SemiBold), color = c.inference)
                    Text("■ disagree", style = LcTheme.type.label.copy(fontSize = 11.sp, fontWeight = FontWeight.SemiBold), color = c.conflict)
                    Text("Tap a dot", style = LcTheme.type.label.copy(fontSize = 11.sp, fontWeight = FontWeight.SemiBold), color = c.textMuted)
                }
            }

            if (d.inferences.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
                            showMeta = true,
                            onClick = { onOpenItem(inf.id) },
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionLabel("Evidence (${d.evidence.size})")
                val groups = remember(d) { evidenceGroups(d) }
                LcCard(radius = 20.dp) {
                    groups.forEachIndexed { idx, g ->
                        if (idx > 0) HorizontalDivider(color = c.divider)
                        if (g.items.size == 1) {
                            SingleEvidenceRow(g.items.single(), d.placeLabels, onClick = { onOpenItem(g.items.single().id) })
                        } else {
                            GroupEvidenceRow(g, onOpenItem = onOpenItem)
                        }
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionLabel("How sure, and why")
                LcCard(radius = 20.dp) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        d.score.modalities.forEach { m ->
                            Row(
                                Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Text(
                                    "${m.source.label()}${if (m.count > 1) " ×${m.count}" else ""}",
                                    style = LcTheme.type.bodyMuted.copy(fontWeight = FontWeight.SemiBold),
                                    color = c.text,
                                    modifier = Modifier.width(96.dp),
                                )
                                Box(
                                    Modifier.weight(1f).height(6.dp).clip(RoundedCornerShape(3.dp)).background(c.surfaceMuted),
                                ) {
                                    Box(
                                        Modifier.fillMaxWidth(m.score.toFloat().coerceIn(0f, 1f)).fillMaxHeight()
                                            .clip(RoundedCornerShape(3.dp)).background(c.evidence),
                                    )
                                }
                                Text(
                                    "%.2f".format(m.score),
                                    style = LcTheme.type.mono.copy(fontWeight = FontWeight.Bold),
                                    color = c.textMuted,
                                    textAlign = TextAlign.End,
                                    modifier = Modifier.width(34.dp),
                                )
                            }
                        }
                        HorizontalDivider(color = c.divider)
                        val penalty = d.score.combined.coerceAtMost(0.99) - d.event.confidence
                        Text(
                            buildAnnotatedString {
                                append("Combined %.2f".format(d.score.combined.coerceAtMost(0.99)))
                                if (penalty > 0.005) append(" · minus %.2f for sources that disagree".format(penalty))
                                append(" · ")
                                withStyle(SpanStyle(fontWeight = FontWeight.ExtraBold, color = c.text)) {
                                    append("final %.2f".format(d.event.confidence))
                                }
                            },
                            style = LcTheme.type.mono.copy(fontSize = 13.sp, lineHeight = 19.sp, fontWeight = FontWeight.Medium),
                            color = c.textSecondary,
                        )
                        Text(
                            "Each source type counts once. A calendar slot alone is only intent (0.50). Apps used during a class don't count as being in it.",
                            style = LcTheme.type.label.copy(lineHeight = 17.sp, fontWeight = FontWeight.Medium),
                            color = c.textMuted,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SingleEvidenceRow(o: ObservationEntity, placeLabels: Map<String, String>, onClick: () -> Unit) {
    val c = LcTheme.colors
    val (tint, bg) = when (o.source) {
        Source.CALENDAR -> c.accent to c.accentContainer
        Source.APP_USAGE -> c.textMuted to c.surfaceMuted
        else -> c.evidence to c.evidenceContainer
    }
    val media = mediaOf(o)
    val sub = listOfNotNull(o.source.label(), Fmt.range(o.startTime, o.endTime), o.placeId?.let { placeLabels[it] }).joinToString(" · ")
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        IconTile(observationIcon(o), tint = tint, background = bg)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(o.title, style = LcTheme.type.bodyMuted.copy(fontSize = 14.sp, fontWeight = FontWeight.Bold), color = c.text)
            Text(sub, style = LcTheme.type.mono, color = c.textMuted)
        }
        if (media != null) Thumbnail(media, size = 48.dp, edge = 4.dp, hole = 1.8.dp, step = 6.dp)
        else Chevron()
    }
}

@Composable
private fun GroupEvidenceRow(g: EvidenceGroup, onOpenItem: (String) -> Unit) {
    val c = LcTheme.colors
    var expanded by remember(g.key) { mutableStateOf(false) }
    var showAll by remember(g.key) { mutableStateOf(false) }
    val expandedBg = if (c.isDark) c.surfaceMuted.copy(alpha = 0.35f) else Color(0xFFFAFAF8)
    val rowBg = if (expanded) expandedBg else c.surface
    val media = remember(g.items) { g.items.mapNotNull(::mediaOf) }
    val range = remember(g.items) { Fmt.range(g.items.minOf { it.startTime }, g.items.maxOf { it.endTime ?: it.startTime }) }

    Column(Modifier.fillMaxWidth().background(rowBg)) {
        Row(
            Modifier.fillMaxWidth().clickable { expanded = !expanded }.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            IconTile(observationIcon(g.items.first()), tint = c.textMuted, background = c.surfaceMuted)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    buildAnnotatedString {
                        append(g.label)
                        withStyle(SpanStyle(color = c.textMuted)) { append(" ×${g.items.size}") }
                    },
                    style = LcTheme.type.bodyMuted.copy(fontSize = 14.sp, fontWeight = FontWeight.Bold),
                    color = c.text,
                )
                Text("${g.source.label()} · $range", style = LcTheme.type.mono, color = c.textMuted)
            }
            Icon(
                if (expanded) LcIcons.ExpandLess else LcIcons.ExpandMore,
                contentDescription = if (expanded) "Collapse" else "Expand",
                tint = c.textMuted,
                modifier = Modifier.size(20.dp),
            )
        }
        if (media.isNotEmpty() && !expanded) {
            Box(Modifier.padding(start = 58.dp, end = 14.dp, bottom = 12.dp)) {
                ThumbnailStrip(media, size = 48.dp, max = 4)
            }
        }
        if (expanded) {
            Column(Modifier.fillMaxWidth().padding(start = 58.dp, end = 14.dp, bottom = 8.dp)) {
                if (media.isNotEmpty()) {
                    Box(Modifier.padding(bottom = 8.dp)) { ThumbnailStrip(media, size = 48.dp, max = 5) }
                }
                val visible = if (showAll) g.items else g.items.take(2)
                visible.forEach { o ->
                    HorizontalDivider(color = c.divider)
                    val right = o.endTime?.let { "${((it - o.startTime) / 60_000).coerceAtLeast(1)} min" } ?: o.title
                    Row(
                        Modifier.fillMaxWidth().clickable { onOpenItem(o.id) }.padding(vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(Fmt.range(o.startTime, o.endTime), style = LcTheme.type.mono, color = c.textSecondary)
                        Text(right, style = LcTheme.type.mono, color = c.textMuted)
                    }
                }
                if (!showAll && g.items.size > 2) {
                    HorizontalDivider(color = c.divider)
                    Text(
                        "Show ${g.items.size - 2} more",
                        style = LcTheme.type.label.copy(fontSize = 12.sp),
                        color = c.accent,
                        modifier = Modifier.fillMaxWidth().clickable { showAll = true }.padding(vertical = 6.dp),
                    )
                }
            }
        }
    }
}

/** Evidence of one kind: every WhatsApp session, every photo, each calendar entry on its own. */
private data class EvidenceGroup(val key: String, val label: String, val source: Source, val items: List<ObservationEntity>) {
    val id: String get() = items.singleOrNull()?.id ?: "group:$key"
}

private fun evidenceGroups(d: EventDetail, max: Int = 9): List<EvidenceGroup> {
    fun keyOf(o: ObservationEntity): Pair<String, String> = when (o.source) {
        Source.CALENDAR -> "cal:${o.id}" to o.title
        Source.LOCATION -> "loc:${o.placeId}" to (o.placeId?.let { d.placeLabels[it] } ?: "Location")
        Source.PHOTO -> when {
            o.text?.contains("sent image", ignoreCase = true) == true -> "sent" to "Sent images"
            o.text?.contains("received image", ignoreCase = true) == true -> "received" to "Received images"
            else -> "photos" to "Photos"
        }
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

private fun itemOf(d: EventDetail, nodeId: String): String =
    evidenceGroups(d).firstOrNull { it.id == nodeId }?.items?.first()?.id ?: nodeId

@Composable
private fun Header(d: EventDetail) {
    val c = LcTheme.colors
    Column(Modifier.padding(horizontal = 4.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            d.event.title,
            style = LcTheme.type.display.copy(fontSize = 28.sp, lineHeight = 34.sp, letterSpacing = (-0.7).sp),
            color = c.text,
        )
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                Fmt.range(d.event.start, d.event.end),
                style = LcTheme.type.mono.copy(fontSize = 14.sp, fontWeight = FontWeight.Bold),
                color = c.textSecondary,
            )
            ConfidenceBadge(d.event.confidence)
        }
        val where = d.place ?: d.evidence.firstOrNull { it.source == Source.CALENDAR }?.let { o ->
            val cal = Calendars.calendar(o)?.let { "From your “$it” calendar" }
            val loc = Calendars.location(o) ?: "no room given"
            listOfNotNull(cal, loc).joinToString(" · ").ifEmpty { null }
        }
        where?.let {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(
                    if (d.place != null) LcIcons.LocationOn else LcIcons.CalendarMonth,
                    null, tint = c.textMuted, modifier = Modifier.size(17.dp),
                )
                Text(it, style = LcTheme.type.bodyMuted.copy(fontWeight = FontWeight.SemiBold), color = c.textMuted)
            }
        }
    }
}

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
    ContradictionRules.GHOST_EVENT -> "A class you may have missed"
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
