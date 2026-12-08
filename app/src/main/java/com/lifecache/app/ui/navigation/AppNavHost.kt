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
import com.lifecache.app.ui.screens.SettingsScreen
import com.lifecache.app.ui.screens.TimelineScreen
import com.lifecache.app.ui.screens.WhyScreen
import com.lifecache.app.ui.screens.missingPermissions
import com.lifecache.app.widget.WidgetDestination

/** Every screen from GUIDE §12.3 + v2 design (`calendar`, `settings`) and how to reach it. */
object Routes {
    const val HOME = "home"
    const val CALENDAR = "calendar"
    const val SETTINGS = "settings"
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

private val TABS = mapOf(LcTab.HOME to Routes.HOME, LcTab.DAYS to Routes.CALENDAR, LcTab.ASK to Routes.ASK)
private const val FADE_MS = 180

/** Every screen, with the tab bar floating over the three main ones. */
@Composable
fun AppNavHost(
    destination: WidgetDestination? = null,
    onDestinationHandled: () -> Unit = {},
) {
    val nav = rememberNavController()
    val back: () -> Unit = { nav.popBackStack() }
    val entry by nav.currentBackStackEntryAsState()
    val tab = TABS.entries.firstOrNull { it.value == entry?.destination?.route }?.key

    // Home is always at the bottom of the stack, so Back from the other tabs goes there.
    fun open(target: LcTab) {
        if (target == tab) return
        when (target) {
            LcTab.HOME -> nav.popBackStack(Routes.HOME, inclusive = false)
            LcTab.DAYS -> nav.navigate(Routes.CALENDAR) {
                popUpTo(Routes.HOME)
                launchSingleTop = true
            }
            LcTab.ASK -> nav.navigate(Routes.ask("")) {
                popUpTo(Routes.HOME)
                launchSingleTop = true
            }
        }
    }

    LaunchedEffect(destination) {
        val dest = destination ?: return@LaunchedEffect
        when (dest) {
            WidgetDestination.Home -> nav.popBackStack(Routes.HOME, inclusive = false)
            WidgetDestination.Sources -> nav.navigate(Routes.SETTINGS) {
                popUpTo(Routes.HOME) { inclusive = false }
                launchSingleTop = true
            }
            WidgetDestination.Ask -> nav.navigate(Routes.ask("")) {
                popUpTo(Routes.HOME) { inclusive = false }
                launchSingleTop = true
            }
            is WidgetDestination.Day -> nav.navigate(Routes.timeline(dest.dayKey)) {
                popUpTo(Routes.HOME) { inclusive = false }
                launchSingleTop = true
            }
        }
        onDestinationHandled()
    }

    val context = LocalContext.current
    var missing by remember { mutableIntStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { missing = missingPermissions(context) }

    Box(Modifier.fillMaxSize().background(LcTheme.colors.background)) {
        Screens(nav, back, ::open, settingsAlert = missing > 0)

        var last by remember { mutableStateOf(LcTab.HOME) }
        LaunchedEffect(tab) { if (tab != null) last = tab }
        val typing = WindowInsets.ime.getBottom(LocalDensity.current) > 0
        AnimatedVisibility(
            visible = tab != null && !typing,
            modifier = Modifier.align(Alignment.BottomCenter),
            enter = fadeIn(tween(FADE_MS)),
            exit = fadeOut(tween(FADE_MS)),
        ) {
            LcTabBar(
                selected = tab ?: last,
                onSelect = { open(it) },
            )
        }
    }
}

@Composable
private fun Screens(nav: NavHostController, back: () -> Unit, open: (LcTab) -> Unit, settingsAlert: Boolean) {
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
                onOpenSettings = { nav.navigate(Routes.SETTINGS) },
                settingsAlert = settingsAlert,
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
        composable(Routes.SETTINGS) { SettingsScreen(onBack = back) }
    }
}
