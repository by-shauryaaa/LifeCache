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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lifecache.app.data.db.Source
import com.lifecache.app.designsystem.LcTheme
import com.lifecache.app.designsystem.components.EvidenceCard
import com.lifecache.app.designsystem.components.TimelineRow
import com.lifecache.app.ui.Fmt

/**
 * Day timeline. Day 1: raw observations as evidence on the rail.
 * Day 3 adds events, inferences (dashed) and contradictions from the engine.
 */
@Composable
fun TimelineScreen(dayKey: String, onBack: () -> Unit, onOpenItem: (String) -> Unit) {
    val repo = appContainer().timelineRepository
    val observations by remember(dayKey) { repo.observationsForDay(dayKey) }
        .collectAsStateWithLifecycle(emptyList())
    val places by repo.places.collectAsStateWithLifecycle(emptyList())
    val placeLabels = remember(places) { places.associate { it.id to it.label } }

    LcScreen(title = Fmt.day(dayKey), onBack = onBack) { padding ->
        LazyColumn(
            Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(LcTheme.spacing.lg),
        ) {
            if (observations.isEmpty()) {
                item { Text("Nothing recorded on this day.", style = LcTheme.type.body, color = LcTheme.colors.textMuted) }
            }
            itemsIndexed(observations, key = { _, o -> o.id }) { index, o ->
                TimelineRow(
                    time = Fmt.time(o.startTime),
                    isFirst = index == 0,
                    isLast = index == observations.lastIndex,
                ) {
                    EvidenceCard(
                        title = o.title,
                        source = o.source,
                        timeRange = Fmt.range(o.startTime, o.endTime),
                        place = o.placeId?.let { placeLabels[it] }
                            ?: if (o.lat != null && o.source == Source.PHOTO) "GPS: no known place" else null,
                        detail = o.text,
                        onClick = { onOpenItem(o.id) },
                    )
                }
            }
        }
    }
}
