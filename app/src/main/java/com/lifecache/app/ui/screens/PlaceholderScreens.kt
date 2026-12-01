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

/** Onboarding & permissions (D2.1). */
@Composable
fun OnboardingScreen(onBack: () -> Unit) {
    LcScreen(title = "Permissions", onBack = onBack) { padding ->
        PlaceholderBody(
            padding,
            listOf(
                "Permissions",
                "Built on Day 2. Each permission is explained before it's requested.",
                "Photos (Allow all), photo location, audio, calendar, location, notifications, and Usage access.",
                "LifeCache has no internet permission. Nothing you grant here can leave the phone.",
            ),
        )
    }
}
