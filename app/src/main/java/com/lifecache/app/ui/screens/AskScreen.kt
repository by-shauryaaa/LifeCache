package com.lifecache.app.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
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
import androidx.compose.ui.Modifier
import androidx.compose.foundation.BorderStroke
import androidx.compose.ui.unit.dp
import com.lifecache.app.designsystem.LcTheme
import com.lifecache.app.designsystem.components.AnswerKind
import com.lifecache.app.designsystem.components.AnswerLine
import com.lifecache.app.designsystem.components.AskBar
import com.lifecache.app.designsystem.components.Media
import com.lifecache.app.designsystem.components.TimelineRow
import com.lifecache.app.query.Answer
import com.lifecache.app.query.LineKind
import com.lifecache.app.ui.Fmt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * D4.4 Ask: the question, how it was understood, then the template answer as a timeline
 * (recorded lines solid, inferred lines dashed). Every line opens its "Why?".
 */
@Composable
fun AskScreen(
    initialQuestion: String,
    onBack: () -> Unit,
    onOpenEvent: (String) -> Unit,
    onOpenWhy: (String) -> Unit,
) {
    val repo = appContainer().askRepository
    var text by rememberSaveable { mutableStateOf(initialQuestion) }
    var asked by rememberSaveable { mutableStateOf(initialQuestion) }
    var answer by remember { mutableStateOf<Answer?>(null) }
    var tookMs by remember { mutableLongStateOf(0L) }

    LaunchedEffect(asked) {
        if (asked.isBlank()) return@LaunchedEffect
        answer = null
        val t0 = System.nanoTime()
        answer = withContext(Dispatchers.IO) { repo.ask(asked) }
        tookMs = (System.nanoTime() - t0) / 1_000_000
    }

    val c = LcTheme.colors
    val s = LcTheme.spacing
    LcScreen(title = "Ask", onBack = onBack) { padding ->
        LazyColumn(
            Modifier.fillMaxSize().padding(padding).imePadding(),
            contentPadding = PaddingValues(s.lg),
            verticalArrangement = Arrangement.spacedBy(s.sm),
        ) {
            item { AskBar(value = text, onValueChange = { text = it }, onAsk = { asked = text.trim() }) }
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
                Column(Modifier.padding(top = s.sm), verticalArrangement = Arrangement.spacedBy(s.xs)) {
                    Text(n.headline, style = LcTheme.type.title, color = c.text)
                    Text(n.summary, style = LcTheme.type.bodyMuted, color = c.textMuted)
                    Text(
                        "Built from your evidence in $tookMs ms, on this phone. No AI involved.",
                        style = LcTheme.type.label, color = c.evidence,
                    )
                }
            }
            items(n.notes) { note ->
                Surface(
                    shape = RoundedCornerShape(LcTheme.shapes.card),
                    color = c.conflictContainer,
                    border = BorderStroke(1.dp, c.conflict.copy(alpha = 0.8f)),
                    modifier = Modifier.fillMaxWidth().clickable { n.eventId?.let(onOpenEvent) ?: onOpenWhy(note.refs.first()) },
                ) {
                    Column(Modifier.padding(s.md), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("⚠ Sources disagree", style = LcTheme.type.label, color = c.conflict)
                        Text(note.text, style = LcTheme.type.body, color = c.text)
                        Text("Open the event to pick which is right.", style = LcTheme.type.bodyMuted, color = c.textMuted)
                    }
                }
            }
            itemsIndexed(n.lines) { i, line ->
                val dashed = line.kind == LineKind.INFERENCE
                TimelineRow(
                    time = Fmt.time(line.time),
                    isFirst = i == 0,
                    isLast = i == n.lines.lastIndex,
                    dashed = dashed,
                    railColor = if (dashed) c.inference else c.evidence,
                ) {
                    AnswerLine(
                        text = line.text,
                        kind = when (line.kind) {
                            LineKind.INFERENCE -> AnswerKind.INFERENCE
                            LineKind.EVENT -> AnswerKind.EVENT
                            else -> AnswerKind.EVIDENCE
                        },
                        timeRange = line.end?.takeIf { it > line.time }?.let { Fmt.range(line.time, it) },
                        confidence = line.confidence,
                        media = line.image?.let { Media(it, line.imageTitle.orEmpty()) },
                        onClick = {
                            val ref = line.refs.first()
                            if (line.kind == LineKind.EVENT) onOpenEvent(ref) else onOpenWhy(ref)
                        },
                    )
                }
            }
            n.eventId?.let { id ->
                item { Button(onClick = { onOpenEvent(id) }, modifier = Modifier.padding(top = s.sm)) { Text("Open full reconstruction") } }
            }
            val others = a.events.drop(if (n.eventId != null) 1 else a.events.size).take(4)
            if (others.isNotEmpty()) {
                item { Text("Other matches", style = LcTheme.type.label, color = c.textMuted, modifier = Modifier.padding(top = s.md)) }
                items(others, key = { it.id }) { e ->
                    AnswerLine(
                        text = "${e.title} · ${Fmt.day(e.dayKey)}",
                        kind = AnswerKind.EVENT,
                        timeRange = Fmt.range(e.start, e.end),
                        confidence = e.confidence,
                        onClick = { onOpenEvent(e.id) },
                    )
                }
            }
        }
    }
}

@Composable
private fun Understood(a: Answer) {
    val d = a.interpretation.dates
    val parts = buildList {
        if (d != null) add(if (d.from == d.to) Fmt.day(d.from.toString()) else "${Fmt.day(d.from.toString())} – ${Fmt.day(d.to.toString())}")
        d?.part?.let { add(it.label) }
        if (a.interpretation.keywords.isNotEmpty()) add("words: " + a.interpretation.keywords.joinToString(", "))
    }
    Text(
        "Understood as: " + parts.ifEmpty { listOf("no date or keywords") }.joinToString(" · "),
        style = LcTheme.type.bodyMuted, color = LcTheme.colors.textMuted,
    )
}
