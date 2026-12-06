package com.lifecache.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import com.lifecache.app.designsystem.components.LcIcons
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lifecache.app.data.repo.DayView
import com.lifecache.app.designsystem.LcTheme
import com.lifecache.app.designsystem.components.AskBar
import com.lifecache.app.designsystem.components.Pill
import com.lifecache.app.designsystem.components.SectionLabel
import com.lifecache.app.designsystem.components.Stamp
import com.lifecache.app.designsystem.components.Tag
import com.lifecache.app.designsystem.components.Thumbnail
import com.lifecache.app.designsystem.components.eventIcon
import com.lifecache.app.designsystem.components.mediaOf
import com.lifecache.app.engine.Clusterer
import com.lifecache.app.ui.Fmt
import com.lifecache.app.data.db.DayKey
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

/** Home: Ask, the latest day at a glance, every earlier day as a date stamp (design canvas "Home"). */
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
    val sorted = remember(days) { days.sortedByDescending { it.dayKey } }
    val latest = sorted.firstOrNull()

    Scaffold(containerColor = c.background, contentWindowInsets = WindowInsets.safeDrawing) { padding ->
        LazyColumn(
            Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            item { TopRow(demo, onOpenSources) }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(LocalDate.now().format(TODAY), style = LcTheme.type.bodyMuted.copy(fontWeight = FontWeight.SemiBold), color = c.textMuted)
                    Text(
                        "Your days, rebuilt\nfrom evidence.",
                        style = LcTheme.type.display.copy(fontSize = 30.sp, lineHeight = 36.sp, letterSpacing = (-0.8).sp), color = c.text,
                    )
                }
            }
            item {
                var question by rememberSaveable { mutableStateOf("") }
                AskBar(value = question, onValueChange = { question = it }, onAsk = { onAsk(question.trim()) })
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionLabel("Try asking", Modifier.offset(y = (-4).dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        EXAMPLES.forEach { (label, question) ->
                            Pill(label, icon = label.icon(), onClick = { onAsk(question) })
                        }
                    }
                }
            }
            if (latest == null) {
                item {
                    Text(
                        if (demo) "Loading demo data…" else "No data yet. Allow permissions, then Sync now on Sources.",
                        style = LcTheme.type.body, color = c.textMuted,
                    )
                }
            } else {
                item(key = "latest:${latest.dayKey}") { LatestDay(latest.dayKey, onOpen = { onOpenDay(latest.dayKey) }) }
            }
            if (sorted.size > 1) {
                item { SectionLabel("Earlier days") }
                item {
                    Surface(shape = RoundedCornerShape(20.dp), color = c.surface, border = BorderStroke(1.dp, c.outline), modifier = Modifier.fillMaxWidth()) {
                        Column {
                            sorted.drop(1).forEachIndexed { i, day ->
                                if (i > 0) HorizontalDivider(color = c.surfaceMuted)
                                DayRow(day.dayKey, day.count, onClick = { onOpenDay(day.dayKey) })
                            }
                        }
                    }
                }
            }
            item {
                OutlinedButton(onClick = onOpenOnboarding, modifier = Modifier.fillMaxWidth().height(48.dp), border = BorderStroke(1.dp, c.outline)) {
                    Icon(LcIcons.VerifiedUser, null, modifier = Modifier.size(18.dp), tint = c.text)
                    Spacer(Modifier.width(8.dp))
                    Text("Permissions", color = c.text, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun TopRow(demo: Boolean, onOpenSources: () -> Unit) {
    val c = LcTheme.colors
    Row(Modifier.fillMaxWidth().height(48.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Stamp(Modifier.size(34.dp), edge = 4.dp, hole = 1.8.dp, step = 6.dp) {
            Box(Modifier.fillMaxSize().background(c.accent, RoundedCornerShape(2.dp)), contentAlignment = Alignment.Center) {
                Icon(LcIcons.History, null, tint = Color.White, modifier = Modifier.size(16.dp))
            }
        }
        Text("LifeCache", style = LcTheme.type.title.copy(fontSize = 19.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.3).sp), color = c.text, modifier = Modifier.weight(1f))
        if (demo) Tag("Demo data", color = c.inference, background = c.inferenceContainer, icon = LcIcons.Science)
        else Tag("Real data", color = c.evidence, background = c.evidenceContainer, icon = LcIcons.Smartphone)
        IconButton(onClick = onOpenSources) { Icon(LcIcons.Storage, contentDescription = "Sources", tint = c.text) }
    }
}

/** The newest day as a hero card: counts, its photos as stamps, the first few events. */
@Composable
private fun LatestDay(dayKey: String, onOpen: () -> Unit) {
    val c = LcTheme.colors
    val repo = appContainer().timelineRepository
    val day by remember(dayKey) { repo.dayGraph(dayKey) }.collectAsStateWithLifecycle(null)
    Surface(
        onClick = onOpen,
        shape = RoundedCornerShape(LcTheme.shapes.hero),
        color = c.surface,
        border = BorderStroke(1.dp, c.outline),
        shadowElevation = 2.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            val d = day
            Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    SectionLabel("Latest day", Modifier.offset(y = (-8).dp).padding(bottom = 0.dp))
                    Text(Fmt.day(dayKey), style = LcTheme.type.title.copy(fontSize = 20.sp, lineHeight = 25.sp, fontWeight = FontWeight.ExtraBold), color = c.text)
                    if (d != null) Text(summaryOf(d), style = LcTheme.type.bodyMuted, color = c.textMuted)
                }
                val photos = d?.observations?.mapNotNull(::mediaOf).orEmpty()
                if (photos.isNotEmpty()) Box(Modifier.width(96.dp).height(78.dp)) {
                    Thumbnail(photos[0], 58.dp, rotation = -6f)
                    if (photos.size > 1) Thumbnail(photos[photos.size / 2], 58.dp, rotation = 5f, modifier = Modifier.offset(x = 36.dp, y = 14.dp))
                }
            }
            if (d != null) {
                val events = d.events.filter { !Clusterer.isPhoneUse(it.id) }.sortedBy { it.start }.take(4)
                Column {
                    events.forEach { e ->
                        val conflict = d.contradictionsOf(e.id).isNotEmpty()
                        HorizontalDivider(color = c.surfaceMuted)
                        Row(Modifier.fillMaxWidth().padding(vertical = 9.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text(Fmt.time(e.start), style = LcTheme.type.mono.copy(fontWeight = FontWeight.Bold), color = c.textMuted, modifier = Modifier.width(42.dp))
                            Icon(eventIcon(e.title, conflict), null, tint = if (conflict) c.conflict else c.evidence, modifier = Modifier.size(18.dp))
                            Text(e.title, style = LcTheme.type.bodyMuted.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold), color = c.text, maxLines = 1, modifier = Modifier.weight(1f))
                            if (conflict) Tag("Disagree", color = c.conflict, background = c.conflictContainer)
                        }
                    }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Open the day", style = LcTheme.type.bodyMuted.copy(fontWeight = FontWeight.Bold), color = c.accent)
                Icon(LcIcons.ArrowForward, null, tint = c.accent, modifier = Modifier.size(18.dp))
            }
        }
    }
}

private fun summaryOf(d: DayView): String {
    val events = d.events.count { !Clusterer.isPhoneUse(it.id) }
    val parts = buildList {
        add("$events event${if (events == 1) "" else "s"}")
        if (d.inferences.isNotEmpty()) add("${d.inferences.size} inferred")
        if (d.contradictions.isNotEmpty()) add("${d.contradictions.size} conflict${if (d.contradictions.size == 1) "" else "s"}")
    }
    return if (events == 0) "${d.observations.size} pieces of evidence" else parts.joinToString(" · ")
}

/** An earlier day: a date stamp, the day, how much evidence. */
@Composable
private fun DayRow(dayKey: String, count: Int, onClick: () -> Unit) {
    val c = LcTheme.colors
    val date = DayKey.toDate(dayKey)
    Box(Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Stamp(Modifier.width(46.dp).height(52.dp), edge = 5.dp, hole = 2.dp, step = 7.dp) {
                Column(Modifier.fillMaxSize().background(Color(0xFFF0F0EC)), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    Text(date.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.getDefault()).uppercase(), style = LcTheme.type.label.copy(fontSize = 9.sp, lineHeight = 10.sp, fontWeight = FontWeight.ExtraBold), color = Color(0xFF5E636E))
                    Text("%02d".format(date.dayOfMonth), style = LcTheme.type.title.copy(fontSize = 17.sp, lineHeight = 18.sp, fontWeight = FontWeight.ExtraBold), color = Color(0xFF16181D))
                }
            }
            Column(Modifier.weight(1f)) {
                Text(Fmt.day(dayKey), style = LcTheme.type.title.copy(fontSize = 15.sp), color = c.text)
                Text("$count pieces of evidence", style = LcTheme.type.bodyMuted, color = c.textMuted)
            }
            Icon(LcIcons.KeyboardArrowRight, null, tint = c.textMuted)
        }
    }
}

private val TODAY = DateTimeFormatter.ofPattern("EEEE, d MMMM")

/** Questions that work on the demo days, one tap each: short label, full question. */
private val EXAMPLES = listOf(
    "My presentation last Thursday" to "What happened during my college presentation last Thursday?",
    "Did I attend the lab?" to "Did I attend the lab session?",
    "When did I do laundry?" to "When did I do laundry?",
    "Thursday morning" to "Where was I on Thursday morning?",
)

private fun String.icon() = when {
    "presentation" in this -> LcIcons.CoPresent
    "lab" in this -> LcIcons.Science
    "laundry" in this -> LcIcons.LocalLaundryService
    else -> LcIcons.WbSunny
}
