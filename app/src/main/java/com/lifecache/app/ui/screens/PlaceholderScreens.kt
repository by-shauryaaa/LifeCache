package com.lifecache.app.ui.screens

import androidx.compose.runtime.Composable

/** Event reconstruction (D3.9): evidence vs. inference, conflicts, narrative, mini-graph. */
@Composable
fun EventScreen(eventId: String, onBack: () -> Unit) {
    LcScreen(title = "Event", onBack = onBack) { padding ->
        PlaceholderBody(
            padding,
            listOf(
                "Event reconstruction",
                "Built on Day 3 once the engine groups evidence into events.",
                "Event id: $eventId",
            ),
        )
    }
}
