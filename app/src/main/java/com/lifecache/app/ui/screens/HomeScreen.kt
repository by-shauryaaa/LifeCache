package com.lifecache.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.lifecache.app.designsystem.components.AskBar
import com.lifecache.app.designsystem.components.Tag
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lifecache.app.designsystem.LcTheme
import com.lifecache.app.ui.Fmt

/** Home: Ask bar, the days that have data, and links to other screens. */
@Composable
fun HomeScreen(
    onAsk: (String) -> Unit,
    onOpenDay: (String) -> Unit,
    onOpenSources: () -> Unit,
    onOpenOnboarding: () -> Unit,
) {
    val container = appContainer()
    val days by container.timelineRepository.days.collectAsStateWithLifecycle(emptyList())
    val demo by container.settings.demoMode.collectAsStateWithLifecycle()
    val c = LcTheme.colors
    val s = LcTheme.spacing

    LcScreen(title = "LifeCache") { padding ->
        LazyColumn(
            Modifier.fillMaxSize().padding(padding).padding(horizontal = s.lg),
            verticalArrangement = Arrangement.spacedBy(s.md),
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(s.xs)) {
                    Text("Your days, rebuilt from evidence.", style = LcTheme.type.display, color = c.text)
                    Text(
                        if (demo) "Demo mode: showing synthetic demo data" else "Showing this phone's real data",
                        style = LcTheme.type.bodyMuted,
                        color = if (demo) c.inference else c.evidence,
                    )
                }
            }
            item {
                var question by rememberSaveable { mutableStateOf("") }
                Column(verticalArrangement = Arrangement.spacedBy(s.sm)) {
                    AskBar(value = question, onValueChange = { question = it }, onAsk = { onAsk(question.trim()) })
                    EXAMPLES.forEach { q ->
                        Tag(q, Modifier.clickable { onAsk(q) })
                    }
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(s.sm)) {
                    OutlinedButton(onClick = onOpenSources) { Text("Sources") }
                    OutlinedButton(onClick = onOpenOnboarding) { Text("Permissions") }
                }
            }
            item { Text("Days", style = LcTheme.type.label, color = c.textMuted) }
            if (days.isEmpty()) {
                item {
                    Text(
                        if (demo) "Loading demo data…" else "No real data yet. Ingestion arrives on Day 2.",
                        style = LcTheme.type.body,
                        color = c.textMuted,
                    )
                }
            }
            items(days, key = { it.dayKey }) { day ->
                Surface(
                    shape = RoundedCornerShape(LcTheme.shapes.card),
                    color = c.surface,
                    border = BorderStroke(1.dp, c.outline),
                    modifier = Modifier.fillMaxWidth().clickable { onOpenDay(day.dayKey) },
                ) {
                    Column(Modifier.padding(s.lg), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(Fmt.day(day.dayKey), style = LcTheme.type.title, color = c.text)
                        Text("${day.count} pieces of evidence", style = LcTheme.type.bodyMuted, color = c.textMuted)
                    }
                }
            }
        }
    }
}

/** Questions that work on the demo days, one tap each. */
private val EXAMPLES = listOf(
    "What happened during my college presentation last Thursday?",
    "Did I attend the lab session?",
    "Where was I on Thursday morning?",
)
