package com.lifecache.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lifecache.app.data.db.EdgeType
import com.lifecache.app.data.db.ObservationEntity
import com.lifecache.app.data.db.Source
import com.lifecache.app.data.repo.DayView
import com.lifecache.app.data.repo.OpenConflict
import com.lifecache.app.data.repo.bestImages
import com.lifecache.app.designsystem.LcTheme
import com.lifecache.app.designsystem.components.Stamp
import com.lifecache.app.designsystem.components.eventIcon
import com.lifecache.app.designsystem.components.inferenceIcon
import com.lifecache.app.designsystem.components.label
import com.lifecache.app.engine.Clusterer
import com.lifecache.app.engine.ContradictionRules
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

internal enum class Tone { RECORDED, INFERRED, CONFLICT }

/** One step of the reconstruction: an event, or something worked out on its own. */
internal data class Moment(
    val id: String,
    val title: String,
    val detail: String,
    val time: Long,
    val end: Long,
    /** The dot on the rail. */
    val kind: Tone,
    /** The line under the title: an event can carry an inference or a conflict. */
    val tone: Tone,
    val icon: ImageVector,
    val pictures: List<ObservationEntity> = emptyList(),
    /** An inference outside any event: it opens "Why?" instead. */
    val loose: Boolean = false,
)

/** The day's events (phone use aside) and loose inferences, newest first. */
internal fun momentsOf(d: DayView, labels: Map<String, String>, conflicts: List<OpenConflict>): List<Moment> {
    val open = conflicts.map { it.contradiction.id }.toSet()
    val events = d.events.filter { !Clusterer.isPhoneUse(it.id) }.map { e ->
        val conflict = d.contradictionsOf(e.id).any { it.id in open }
        val inference = d.inferencesOf(e.id).maxByOrNull { it.confidence }
        val ids = d.supportsOf(e.id).toSet()
        val pictures = bestImages(d.observations.filter { it.id in ids })
        val place = e.placeId?.let { labels[it] }?.takeIf { !e.title.contains(it) }
        Moment(
            id = e.id,
            title = e.title,
            detail = when {
                conflict -> "Sources disagree"
                inference != null -> inference.explanation.substringBefore(":").substringBefore(". ").removeSuffix(".")
                else -> listOfNotNull(
                    place,
                    duration(e.end - e.start),
                    pictures.size.takeIf { it > 0 }?.let { "$it picture${if (it == 1) "" else "s"}" },
                ).joinToString(", ")
            },
            time = e.start,
            end = e.end,
            kind = if (conflict) Tone.CONFLICT else Tone.RECORDED,
            tone = if (conflict) Tone.CONFLICT else if (inference != null) Tone.INFERRED else Tone.RECORDED,
            icon = eventIcon(e.title, conflict),
            pictures = pictures.take(FAN_SIZE),
        )
    }
    val inferred = d.looseInferences.map { i ->
        val signals = d.edges.count { it.fromId == i.id && it.type == EdgeType.DERIVED_FROM }
        Moment(i.id, inferenceTitle(i.kind), "Worked out from $signals signal${if (signals == 1) "" else "s"}", i.start, i.end, Tone.INFERRED, Tone.INFERRED, inferenceIcon(i.kind), loose = true)
    }
    return (events + inferred).sortedByDescending { it.time }
}

/** "40 min", "1 h 10 min". */
internal fun duration(ms: Long): String {
    val m = ms / 60_000
    return when {
        m < 1 -> "under a minute"
        m < 60 -> "$m min"
        m % 60 == 0L -> "${m / 60} h"
        else -> "${m / 60} h ${m % 60} min"
    }
}

/** What to ask the user about a conflict. */
internal fun questionOf(x: OpenConflict): String {
    val title = x.event.title.removePrefix("Class · ")
    return when (x.contradiction.kind) {
        ContradictionRules.GHOST_EVENT -> "Did you go to $title?"
        ContradictionRules.VENUE_MISMATCH -> "Where was $title?"
        else -> "Which is right?"
    }
}

/** The button that says "this one is right". */
internal fun sideLabel(x: OpenConflict, o: ObservationEntity, labels: Map<String, String>): String =
    if (x.contradiction.kind == ContradictionRules.GHOST_EVENT) { if (o.source == Source.CALENDAR) "I was there" else "I wasn't" }
    else o.placeId?.let { labels[it] } ?: o.source.label()

/** Settles a conflict in favour of one observation, and rebuilds that day. */
@Composable
internal fun rememberSettle(): (OpenConflict, ObservationEntity) -> Unit {
    val container = appContainer()
    return { x, o ->
        // Not tied to the screen: leaving it mustn't stop the rebuild halfway.
        container.appScope.launch(Dispatchers.IO) {
            container.graphRebuilder.resolve(x.contradiction.dataset, x.contradiction.dayKey, x.contradiction.key, o.id)
        }
    }
}

@Composable
internal fun DateStamp(date: LocalDate, modifier: Modifier, width: Dp, height: Dp, rotation: Float) {
    Stamp(modifier.size(width, height), edge = 6.dp, hole = 2.2.dp, step = 8.dp, rotation = rotation) {
        Column(
            Modifier.fillMaxSize().background(pastel(date)),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(date.dayOfMonth.toString(), style = LcTheme.type.display.copy(fontSize = 38.sp, lineHeight = 40.sp), color = INK)
            Text(date.shortDay(), style = LcTheme.type.label, color = INK)
        }
    }
}

internal fun relativeDay(date: LocalDate, today: LocalDate = LocalDate.now()): String = when (date) {
    today -> "Today"
    today.minusDays(1) -> "Yesterday"
    else -> if (date.isAfter(today.minusDays(7))) date.dayName() else SHORT_MONTH.format(date)
}

internal fun LocalDate.dayName() = dayOfWeek.getDisplayName(TextStyle.FULL, Locale.ENGLISH)
internal fun LocalDate.shortDay() = dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.ENGLISH)

internal val LONG_DATE = DateTimeFormatter.ofPattern("EEEE, d MMMM", Locale.ENGLISH)
internal val SHORT_MONTH = DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH)

// Stamps are printed paper: the same colours in light and dark.
internal val INK = Color(0xFF16181D)
internal val MINT = Color(0xFFA9F0D1)
internal val MINT_INK = Color(0xFF06382F)
private val PAPERS = listOf(Color(0xFFDCE9E5), Color(0xFFE4E6F3), Color(0xFFF3E1DB), Color(0xFFE6EBD6), Color(0xFFE9DFEE))
internal fun pastel(date: LocalDate) = PAPERS[(date.toEpochDay() % PAPERS.size).toInt()]
