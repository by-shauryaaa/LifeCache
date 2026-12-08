package com.lifecache.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lifecache.app.designsystem.LcTheme
import com.lifecache.app.designsystem.components.AnswerKind
import com.lifecache.app.designsystem.components.AnswerLine
import com.lifecache.app.designsystem.components.AskDock
import com.lifecache.app.designsystem.components.ConfidenceBadge
import com.lifecache.app.designsystem.components.HeroBannerCard
import com.lifecache.app.designsystem.components.LcCard
import com.lifecache.app.designsystem.components.LcIcons
import com.lifecache.app.designsystem.components.Media
import com.lifecache.app.designsystem.components.PrimaryButton
import com.lifecache.app.designsystem.components.RailKind
import com.lifecache.app.designsystem.components.SectionLabel
import com.lifecache.app.designsystem.components.TimelineRow
import com.lifecache.app.designsystem.components.eventIcon
import com.lifecache.app.query.Answer
import com.lifecache.app.query.Line
import com.lifecache.app.query.LineKind
import com.lifecache.app.ui.Fmt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Ask (`Ask.dc.html`): your question as a bubble, the Ask box docked at the bottom, "Understood as" pills, dark headline answer card,
 * conflict note, timeline of recorded/inferred lines with photo stamps, CTA, and other matches.
 */
@Composable
fun AskScreen(
    initialQuestion: String,
    onBack: () -> Unit,
    onOpenEvent: (String) -> Unit,
    onOpenWhy: (String) -> Unit,
    active: Boolean = true,
    aboveTabBar: Boolean = true,
) {
    val repo = appContainer().askRepository
    var asked by rememberSaveable(initialQuestion) { mutableStateOf(initialQuestion) }
    var answer by remember { mutableStateOf<Answer?>(null) }
    var tookMs by remember { mutableLongStateOf(0L) }

    BackHandler(enabled = active && initialQuestion.isBlank() && asked.isNotBlank()) {
        asked = ""
    }

    LaunchedEffect(asked) {
        if (asked.isBlank()) return@LaunchedEffect
        answer = null
        val t0 = System.nanoTime()
        answer = withContext(Dispatchers.IO) { repo.ask(asked) }
        tookMs = (System.nanoTime() - t0) / 1_000_000
    }

    val c = LcTheme.colors
    val questions = suggestions()
    LcScreen(
        title = if (asked.isBlank()) "" else "Ask",
        onBack = when {
            initialQuestion.isNotBlank() -> onBack
            asked.isNotBlank() -> ({ asked = "" })
            else -> null
        },
        bottomBar = {
            AskDock(
                onAsk = { asked = it },
                placeholder = if (asked.isBlank()) "Ask about your days…" else "Ask something else…",
                aboveTabBar = aboveTabBar,
            )
        },
    ) { padding ->
        if (asked.isBlank()) {
            AskStart(questions, onAsk = { asked = it }, modifier = Modifier.padding(padding))
            return@LcScreen
        }
        LazyColumn(
            Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
                    Text(
                        asked,
                        style = LcTheme.type.body.copy(fontWeight = FontWeight.SemiBold),
                        color = c.text,
                        modifier = Modifier
                            .padding(start = 40.dp)
                            .background(c.accentContainer, RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = 20.dp, bottomEnd = 6.dp))
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                    )
                }
            }
            val a = answer
            if (a == null) {
                item { Text("Thinking…", style = LcTheme.type.bodyMuted, color = c.textMuted) }
                return@LazyColumn
            }
            item { Understood(a) }

            val n = a.narrative
            if (n == null) {
                item {
                    Text(
                        if (a.dayKeys.isEmpty()) "Nothing on this phone matches that. Try a day (\"last Thursday\") or a word from the event."
                        else "Nothing recorded for ${a.dayKeys.joinToString { Fmt.day(it) }}.",
                        style = LcTheme.type.body, color = c.text,
                    )
                }
                return@LazyColumn
            }

            item {
                HeroBannerCard {
                    Text(
                        n.headline,
                        style = LcTheme.type.display.copy(fontSize = 21.sp, lineHeight = 27.sp, letterSpacing = (-0.4).sp),
                        color = c.heroText,
                    )
                    Text(
                        n.summary,
                        style = LcTheme.type.bodyMuted.copy(lineHeight = 19.sp, fontWeight = FontWeight.Medium),
                        color = c.heroMuted,
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(top = 4.dp),
                    ) {
                        Icon(LcIcons.OfflineBolt, null, tint = c.heroHighlight, modifier = Modifier.size(16.dp))
                        Text(
                            "Built from your evidence in $tookMs ms, on this phone",
                            style = LcTheme.type.label,
                            color = c.heroHighlight,
                        )
                    }
                }
            }

            items(n.notes.size) { idx ->
                val note = n.notes[idx]
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = c.conflictContainer,
                    border = BorderStroke(1.dp, c.conflictBorder),
                    modifier = Modifier.fillMaxWidth().clickable { n.eventId?.let(onOpenEvent) ?: onOpenWhy(note.refs.first()) },
                ) {
                    Row(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(LcIcons.Warning, null, tint = c.conflict, modifier = Modifier.size(18.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(note.text, style = LcTheme.type.bodyMuted.copy(fontWeight = FontWeight.SemiBold), color = c.text)
                            Text("Open the event to pick which is right", style = LcTheme.type.label, color = c.conflict)
                        }
                    }
                }
            }

            item {
                Column(Modifier.fillMaxWidth()) {
                    n.lines.forEachIndexed { i, line ->
                        val dashed = line.kind == LineKind.INFERENCE
                        TimelineRow(
                            time = Fmt.time(line.time),
                            isFirst = i == 0,
                            isLast = i == n.lines.lastIndex,
                            kind = if (dashed) RailKind.INFERRED else RailKind.RECORDED,
                            nodeTop = 19.dp,
                            bottomPadding = 10.dp,
                        ) {
                            AnswerLine(
                                text = line.text,
                                kind = when (line.kind) {
                                    LineKind.INFERENCE -> AnswerKind.INFERENCE
                                    LineKind.EVENT -> AnswerKind.EVENT
                                    else -> AnswerKind.EVIDENCE
                                },
                                subtitle = line.subtitle(n.lines.size),
                                confidence = line.confidence,
                                icon = lineIcon(line),
                                media = line.image?.let { Media(it, line.imageTitle.orEmpty()) },
                                onClick = {
                                    val ref = line.refs.first()
                                    if (line.kind == LineKind.EVENT) onOpenEvent(ref) else onOpenWhy(ref)
                                },
                            )
                        }
                    }
                }
            }

            n.eventId?.let { id ->
                item {
                    PrimaryButton(
                        text = "Open full reconstruction",
                        icon = LcIcons.ArrowForward,
                        onClick = { onOpenEvent(id) },
                    )
                }
            }

            val others = a.events.drop(if (n.eventId != null) 1 else a.events.size).take(4)
            if (others.isNotEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SectionLabel("Other matches")
                        LcCard(radius = 18.dp) {
                            others.forEachIndexed { idx, e ->
                                if (idx > 0) HorizontalDivider(color = c.divider)
                                Row(
                                    Modifier.fillMaxWidth().clickable { onOpenEvent(e.id) }.padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Icon(eventIcon(e.title), null, tint = c.evidence, modifier = Modifier.size(18.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(e.title, style = LcTheme.type.bodyMuted.copy(fontSize = 14.sp, fontWeight = FontWeight.Bold), color = c.text)
                                        Text(
                                            "${Fmt.day(e.dayKey)} · ${Fmt.range(e.start, e.end)}",
                                            style = LcTheme.type.mono,
                                            color = c.textMuted,
                                        )
                                    }
                                    ConfidenceBadge(e.confidence, short = true)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun Line.subtitle(total: Int): String? = when {
    image != null -> imageTitle ?: "Photo"
    end != null && end > time && total > 1 -> Fmt.range(time, end)
    else -> null
}

private fun lineIcon(line: Line): ImageVector {
    val t = line.text.lowercase()
    return when {
        line.kind == LineKind.INFERENCE -> when {
            "present" in t -> LcIcons.Slideshow
            "shared" in t -> LcIcons.Share
            "paid" in t -> LcIcons.Payments
            "ride" in t -> LcIcons.DirectionsCar
            "alarm" in t -> LcIcons.Alarm
            "call" in t -> LcIcons.Call
            "travel" in t -> LcIcons.DirectionsWalk
            "late" in t -> LcIcons.Bedtime
            else -> LcIcons.AutoAwesome
        }
        "arrived" in t || "left" in t || "at " in t -> LcIcons.LocationOn
        "photo" in t -> LcIcons.PhotoCamera
        "screenshot" in t -> LcIcons.ScreenshotMonitor
        "record" in t || "audio" in t -> LcIcons.Mic
        "slides" in t || "powerpoint" in t -> LcIcons.Slideshow
        "calendar" in t -> LcIcons.CalendarMonth
        else -> eventIcon(line.text)
    }
}

@Composable
private fun Understood(a: Answer) {
    val c = LcTheme.colors
    val d = a.interpretation.dates
    val dateLabel = d?.let {
        if (it.from == it.to) Fmt.day(it.from.toString()) else "${Fmt.day(it.from.toString())} – ${Fmt.day(it.to.toString())}"
    }
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Text("Understood as", style = LcTheme.type.label.copy(fontWeight = FontWeight.SemiBold), color = c.textMuted)
        if (dateLabel != null) {
            Row(
                Modifier.background(c.pill, RoundedCornerShape(999.dp)).padding(horizontal = 10.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(LcIcons.Event, null, tint = c.text, modifier = Modifier.size(14.dp))
                Text(dateLabel, style = LcTheme.type.label, color = c.text)
            }
        }
        d?.part?.let { part ->
            Text(
                part.label,
                style = LcTheme.type.label,
                color = c.text,
                modifier = Modifier.background(c.pill, RoundedCornerShape(999.dp)).padding(horizontal = 10.dp, vertical = 4.dp),
            )
        }
        a.interpretation.keywords.forEach { kw ->
            Text(
                kw,
                style = LcTheme.type.label,
                color = c.text,
                modifier = Modifier.background(c.pill, RoundedCornerShape(999.dp)).padding(horizontal = 10.dp, vertical = 4.dp),
            )
        }
        if (dateLabel == null && a.interpretation.keywords.isEmpty()) {
            Text(
                "no date or keywords",
                style = LcTheme.type.label,
                color = c.textMuted,
                modifier = Modifier.background(c.pill, RoundedCornerShape(999.dp)).padding(horizontal = 10.dp, vertical = 4.dp),
            )
        }
    }
}
