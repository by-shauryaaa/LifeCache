package com.lifecache.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lifecache.app.data.db.DayKey
import com.lifecache.app.data.repo.DayView
import com.lifecache.app.designsystem.LcTheme
import com.lifecache.app.designsystem.components.AskBar
import com.lifecache.app.designsystem.components.Chevron
import com.lifecache.app.designsystem.components.LcIcons
import com.lifecache.app.designsystem.components.Pill
import com.lifecache.app.designsystem.components.SectionLabel
import com.lifecache.app.designsystem.components.Stamp
import com.lifecache.app.designsystem.components.StatusPill
import com.lifecache.app.designsystem.components.Tag
import com.lifecache.app.designsystem.components.Thumbnail
import com.lifecache.app.designsystem.components.eventIcon
import com.lifecache.app.designsystem.components.mediaOf
import com.lifecache.app.engine.Clusterer
import com.lifecache.app.ui.Fmt
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

/** Home (`Main.dc.html`): header, Ask bar, Try asking pills, Latest day hero card, Earlier days, Permissions. */
@Composable
fun HomeScreen(
    onAsk: (String) -> Unit,
    onOpenDay: (String) -> Unit,
    onOpenCalendar: () -> Unit,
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
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            item { TopRow(demo, onOpenCalendar, onOpenSources) }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        LocalDate.now().format(TODAY),
                        style = LcTheme.type.bodyMuted.copy(fontWeight = FontWeight.SemiBold),
                        color = c.textMuted,
                    )
                    Text(
                        "Your days, rebuilt\nfrom evidence.",
                        style = LcTheme.type.display.copy(fontSize = 30.sp, lineHeight = 36.sp, letterSpacing = (-0.8).sp),
                        color = c.text,
                    )
                }
            }
            item {
                var question by rememberSaveable { mutableStateOf("") }
                AskBar(
                    value = question,
                    onValueChange = { question = it },
                    onAsk = { onAsk(question.trim()) },
                    showSearchIcon = true,
                )
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionLabel("Try asking")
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
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        SectionLabel("Earlier days")
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = c.surface,
                            border = BorderStroke(1.dp, c.outline),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column {
                                sorted.drop(1).forEachIndexed { i, day ->
                                    if (i > 0) HorizontalDivider(color = c.divider)
                                    DayRow(day.dayKey, day.count, onClick = { onOpenDay(day.dayKey) })
                                }
                            }
                        }
                    }
                }
            }
            item {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .border(1.dp, c.outline, RoundedCornerShape(14.dp))
                        .clickable(onClick = onOpenOnboarding),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    Icon(LcIcons.VerifiedUser, null, modifier = Modifier.size(18.dp), tint = c.text)
                    Spacer(Modifier.width(8.dp))
                    Text("Permissions", style = LcTheme.type.bodyMuted.copy(fontSize = 14.sp, fontWeight = FontWeight.Bold), color = c.text)
                }
            }
        }
    }
}

@Composable
private fun TopRow(demo: Boolean, onOpenCalendar: () -> Unit, onOpenSources: () -> Unit) {
    val c = LcTheme.colors
    Row(
        Modifier.fillMaxWidth().height(48.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Stamp(Modifier.size(34.dp), edge = 4.dp, hole = 1.6.dp, step = 6.dp) {
            Box(Modifier.fillMaxSize().background(c.evidence, RoundedCornerShape(2.dp)), contentAlignment = Alignment.Center) {
                Icon(LcIcons.History, null, tint = Color.White, modifier = Modifier.size(16.dp))
            }
        }
        Text(
            "LifeCache",
            style = LcTheme.type.title.copy(fontSize = 19.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.3).sp),
            color = c.text,
            modifier = Modifier.weight(1f),
        )
        if (demo) StatusPill("Demo", color = c.inference, background = c.inferenceContainer, icon = LcIcons.Science)
        else StatusPill("Real", color = c.evidence, background = c.evidenceContainer, icon = LcIcons.Smartphone)
        Box(
            Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).clickable(onClick = onOpenCalendar),
            contentAlignment = Alignment.Center,
        ) {
            Icon(LcIcons.CalendarMonth, contentDescription = "Month view", tint = c.text, modifier = Modifier.size(20.dp))
        }
        Box(
            Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).clickable(onClick = onOpenSources),
            contentAlignment = Alignment.Center,
        ) {
            Icon(LcIcons.Storage, contentDescription = "Sources", tint = c.text, modifier = Modifier.size(20.dp))
        }
    }
}

/** The newest day as a hero card (`Main.dc.html`): counts, tilted stamps, key event lines, "Open the day". */
@Composable
private fun LatestDay(dayKey: String, onOpen: () -> Unit) {
    val c = LcTheme.colors
    val repo = appContainer().timelineRepository
    val day by remember(dayKey) { repo.dayGraph(dayKey) }.collectAsStateWithLifecycle(null)
    Surface(
        onClick = onOpen,
        shape = RoundedCornerShape(22.dp),
        color = c.surface,
        border = BorderStroke(1.dp, c.outline),
        shadowElevation = 2.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            val d = day
            Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    SectionLabel("Latest day")
                    Text(
                        Fmt.day(dayKey),
                        style = LcTheme.type.title.copy(fontSize = 20.sp, lineHeight = 25.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.3).sp),
                        color = c.text,
                    )
                    if (d != null) {
                        Text(summaryOf(d), style = LcTheme.type.bodyMuted.copy(fontWeight = FontWeight.Medium), color = c.textMuted)
                    }
                }
                val photos = d?.observations?.mapNotNull(::mediaOf).orEmpty()
                if (photos.isNotEmpty()) {
                    Box(Modifier.width(94.dp).height(72.dp)) {
                        Thumbnail(photos[0], size = 56.dp, height = 66.dp, edge = 6.dp, hole = 2.4.dp, step = 8.dp, rotation = -6f)
                        if (photos.size > 1) {
                            Thumbnail(
                                photos[photos.size / 2],
                                size = 56.dp, height = 66.dp, edge = 6.dp, hole = 2.4.dp, step = 8.dp, rotation = 5f,
                                modifier = Modifier.offset(x = 38.dp, y = 6.dp),
                            )
                        }
                    }
                }
            }
            if (d != null) {
                val events = d.events.filter { !Clusterer.isPhoneUse(it.id) }.sortedBy { it.start }.take(3)
                Column {
                    events.forEach { e ->
                        val conflict = d.contradictionsOf(e.id).isNotEmpty()
                        HorizontalDivider(color = c.divider)
                        Row(
                            Modifier.fillMaxWidth().padding(vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Text(
                                Fmt.time(e.start),
                                style = LcTheme.type.mono.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold),
                                color = c.textMuted,
                                modifier = Modifier.width(44.dp),
                            )
                            Icon(eventIcon(e.title, conflict), null, tint = if (conflict) c.conflict else c.evidence, modifier = Modifier.size(18.dp))
                            Text(
                                e.title,
                                style = LcTheme.type.bodyMuted.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
                                color = c.text,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            when {
                                conflict -> Tag(
                                    if (e.title.startsWith("Class", ignoreCase = true)) "Missed?" else "Conflict",
                                    color = c.conflict,
                                    background = c.conflictContainer,
                                )
                                e.confidence >= 0.75 -> Box(Modifier.size(8.dp).background(c.evidence, CircleShape))
                            }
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

/** An earlier day (`Main.dc.html`): date stamp + day + evidence count + chevron. */
@Composable
private fun DayRow(dayKey: String, count: Int, onClick: () -> Unit) {
    val c = LcTheme.colors
    val date = DayKey.toDate(dayKey)
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Stamp(Modifier.width(46.dp).height(52.dp), edge = 5.dp, hole = 2.dp, step = 7.dp) {
            Column(
                Modifier.fillMaxSize().background(c.surfaceMuted),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Text(
                    date.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.getDefault()).uppercase(),
                    style = LcTheme.type.label.copy(fontSize = 9.sp, lineHeight = 10.sp, fontWeight = FontWeight.ExtraBold),
                    color = c.textMuted,
                )
                Text(
                    "%02d".format(date.dayOfMonth),
                    style = LcTheme.type.title.copy(fontSize = 17.sp, lineHeight = 18.sp, fontWeight = FontWeight.ExtraBold),
                    color = c.text,
                )
            }
        }
        Column(Modifier.weight(1f)) {
            Text(Fmt.day(dayKey), style = LcTheme.type.title.copy(fontSize = 15.sp, fontWeight = FontWeight.Bold), color = c.text)
            Text("$count pieces of evidence", style = LcTheme.type.bodyMuted.copy(fontWeight = FontWeight.Medium), color = c.textMuted)
        }
        Chevron()
    }
}

private val TODAY = DateTimeFormatter.ofPattern("EEEE, d MMMM")

/** Questions matching `Main.dc.html` ("Try asking"), one tap each. */
private val EXAMPLES = listOf(
    "My presentation last Thursday" to "What happened during my college presentation last Thursday?",
    "Did I attend the lab?" to "Did I attend the lab session?",
    "When did I do laundry?" to "When did I do laundry?",
)

private fun String.icon() = when {
    "presentation" in this -> LcIcons.CoPresent
    "lab" in this -> LcIcons.Science
    else -> LcIcons.LocalLaundryService
}
