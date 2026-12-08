package com.lifecache.app.ui.navigation

import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.ime
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.lifecache.app.designsystem.LcTheme
import com.lifecache.app.designsystem.components.LcTab
import com.lifecache.app.designsystem.components.LcTabBar
import com.lifecache.app.ui.screens.AskScreen
import com.lifecache.app.ui.screens.CalendarScreen
import com.lifecache.app.ui.screens.EventScreen
import com.lifecache.app.ui.screens.HomeScreen
import com.lifecache.app.ui.screens.SourcesScreen
import com.lifecache.app.ui.screens.TimelineScreen
import com.lifecache.app.ui.screens.WhyScreen
import com.lifecache.app.ui.screens.missingPermissions

/** Every screen from GUIDE §12.3 + v2 design (`calendar`) and how to reach it. */
object Routes {
    const val HOME = "home"
    const val CALENDAR = "calendar"
    const val SOURCES = "sources"
    const val TIMELINE = "timeline/{dayKey}"
    const val EVENT = "event/{eventId}"
    const val WHY = "why/{itemId}"
    const val ASK = "ask?q={q}"

    fun timeline(dayKey: String) = "timeline/$dayKey"
    fun event(eventId: String) = "event/${Uri.encode(eventId)}"
    fun why(itemId: String) = "why/${Uri.encode(itemId)}"
    /** Blank opens Ask with suggestions. */
    fun ask(question: String) = if (question.isBlank()) "ask" else "ask?q=${Uri.encode(question)}"
}

private val TABS = mapOf(LcTab.TODAY to Routes.HOME, LcTab.DAYS to Routes.CALENDAR, LcTab.SOURCES to Routes.SOURCES)
private const val FADE_MS = 180

/** Every screen, with the tab bar floating over the three main ones. */
@Composable
fun AppNavHost() {
    val nav = rememberNavController()
    val back: () -> Unit = { nav.popBackStack() }
    // Today is always at the bottom of the stack, so Back from the other tabs goes there.
    fun open(tab: LcTab) {
        if (tab == LcTab.TODAY) nav.popBackStack(Routes.HOME, inclusive = false)
        else nav.navigate(TABS.getValue(tab)) {
            popUpTo(Routes.HOME)
            launchSingleTop = true
        }
    }

    Box(Modifier.fillMaxSize().background(LcTheme.colors.background)) {
        Screens(nav, back, ::open)

        val entry by nav.currentBackStackEntryAsState()
        val tab = TABS.entries.firstOrNull { it.value == entry?.destination?.route }?.key
        var last by remember { mutableStateOf(LcTab.TODAY) }
        LaunchedEffect(tab) { if (tab != null) last = tab }
        val typing = WindowInsets.ime.getBottom(LocalDensity.current) > 0
        val context = LocalContext.current
        var missing by remember { mutableIntStateOf(0) }
        LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { missing = missingPermissions(context) }
        AnimatedVisibility(
            visible = tab != null && !typing,
            modifier = Modifier.align(Alignment.BottomCenter),
            enter = fadeIn(tween(FADE_MS)),
            exit = fadeOut(tween(FADE_MS)),
        ) {
            LcTabBar(
                selected = tab ?: last,
                onSelect = { open(it) },
                onAsk = { nav.navigate(Routes.ask("")) },
                alert = if (missing > 0) LcTab.SOURCES else null,
            )
        }
    }
}

@Composable
private fun Screens(nav: NavHostController, back: () -> Unit, open: (LcTab) -> Unit) {
    NavHost(
        navController = nav,
        startDestination = Routes.HOME,
        enterTransition = { fadeIn(tween(FADE_MS)) },
        exitTransition = { fadeOut(tween(FADE_MS)) },
    ) {
        composable(Routes.HOME) {
            HomeScreen(
                onAsk = { nav.navigate(Routes.ask(it)) },
                onOpenDay = { nav.navigate(Routes.timeline(it)) },
                onOpenEvent = { nav.navigate(Routes.event(it)) },
                onOpenWhy = { nav.navigate(Routes.why(it)) },
                onOpenDays = { open(LcTab.DAYS) },
                onOpenSources = { open(LcTab.SOURCES) },
            )
        }
        composable(Routes.CALENDAR) { CalendarScreen(onOpenDay = { nav.navigate(Routes.timeline(it)) }) }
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
            WhyScreen(
                itemId = entry.arguments?.getString("itemId").orEmpty(),
                onBack = back,
                onOpenWhy = { nav.navigate(Routes.why(it)) },
                onOpenEvent = { nav.navigate(Routes.event(it)) },
            )
        }
        composable(Routes.ASK, arguments = listOf(navArgument("q") { defaultValue = "" })) { entry ->
            AskScreen(
                initialQuestion = entry.arguments?.getString("q").orEmpty(),
                onBack = back,
                onOpenEvent = { nav.navigate(Routes.event(it)) },
                onOpenWhy = { nav.navigate(Routes.why(it)) },
            )
        }
        composable(Routes.SOURCES) { SourcesScreen() }
    }
}
