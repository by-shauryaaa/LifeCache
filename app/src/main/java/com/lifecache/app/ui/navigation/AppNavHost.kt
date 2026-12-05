package com.lifecache.app.ui.navigation

import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.lifecache.app.ui.screens.EventScreen
import com.lifecache.app.ui.screens.HomeScreen
import com.lifecache.app.ui.screens.OnboardingScreen
import com.lifecache.app.ui.screens.SourcesScreen
import com.lifecache.app.ui.screens.TimelineScreen
import com.lifecache.app.ui.screens.WhyScreen

/** Every screen from GUIDE §12.3 and how to reach it. */
object Routes {
    const val HOME = "home"
    const val ONBOARDING = "onboarding"
    const val SOURCES = "sources"
    const val TIMELINE = "timeline/{dayKey}"
    const val EVENT = "event/{eventId}"
    const val WHY = "why/{itemId}"

    fun timeline(dayKey: String) = "timeline/$dayKey"
    fun event(eventId: String) = "event/${Uri.encode(eventId)}"
    fun why(itemId: String) = "why/${Uri.encode(itemId)}"
}

@Composable
fun AppNavHost() {
    val nav = rememberNavController()
    val back: () -> Unit = { nav.popBackStack() }

    NavHost(navController = nav, startDestination = Routes.HOME) {
        composable(Routes.HOME) {
            HomeScreen(
                onOpenDay = { nav.navigate(Routes.timeline(it)) },
                onOpenSources = { nav.navigate(Routes.SOURCES) },
                onOpenOnboarding = { nav.navigate(Routes.ONBOARDING) },
            )
        }
        composable(Routes.TIMELINE) { entry ->
            TimelineScreen(
                dayKey = entry.arguments?.getString("dayKey").orEmpty(),
                onBack = back,
                onOpenEvent = { nav.navigate(Routes.event(it)) },
                onOpenItem = { nav.navigate(Routes.why(it)) },
            )
        }
        composable(Routes.EVENT) { entry ->
            EventScreen(
                eventId = entry.arguments?.getString("eventId").orEmpty(),
                onBack = back,
                onOpenItem = { nav.navigate(Routes.why(it)) },
            )
        }
        composable(Routes.WHY) { entry ->
            WhyScreen(itemId = entry.arguments?.getString("itemId").orEmpty(), onBack = back)
        }
        composable(Routes.SOURCES) { SourcesScreen(onBack = back) }
        composable(Routes.ONBOARDING) { OnboardingScreen(onBack = back) }
    }
}
