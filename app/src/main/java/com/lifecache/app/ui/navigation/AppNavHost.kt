package com.lifecache.app.ui.navigation

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.invisibleToUser
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.zIndex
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
import com.lifecache.app.ui.screens.OnboardingScreen
import com.lifecache.app.ui.screens.SettingsScreen
import com.lifecache.app.ui.screens.TimelineScreen
import com.lifecache.app.ui.screens.WhyScreen
import com.lifecache.app.ui.screens.appContainer
import com.lifecache.app.ui.screens.missingPermissions
import com.lifecache.app.widget.WidgetDestination

/** Every screen from GUIDE §12.3 + v2 design (`settings`, `onboarding`) and how to reach it. */
object Routes {
    const val ONBOARDING = "onboarding"
    const val HOME = "home"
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

private const val FADE_MS = 140

/**
 * Every screen, with the 3 main tabs (Home, Days, Ask) kept warm inside [MainTabsScreen]
 * so switching tabs never drops state, re-queries Room, or jitters.
 */
@Composable
fun AppNavHost(
    destination: WidgetDestination? = null,
    onDestinationHandled: () -> Unit = {},
) {
    val nav = rememberNavController()
    val container = appContainer()
    val startDest = remember {
        if (destination != null || container.settings.onboardingDone.value) Routes.HOME else Routes.ONBOARDING
    }
    val back: () -> Unit = { nav.popBackStack() }
    var activeTab by rememberSaveable { mutableStateOf(LcTab.HOME) }
    val entry by nav.currentBackStackEntryAsState()
    val onMainTabs = entry?.destination?.route == Routes.HOME

    fun openTab(target: LcTab) {
        if (target == activeTab && onMainTabs) return
        activeTab = target
        if (!onMainTabs) nav.popBackStack(Routes.HOME, inclusive = false)
    }

    LaunchedEffect(destination) {
        val dest = destination ?: return@LaunchedEffect
        if (nav.currentBackStackEntry?.destination?.route == Routes.ONBOARDING) {
            nav.navigate(Routes.HOME) { popUpTo(Routes.ONBOARDING) { inclusive = true } }
        }
        when (dest) {
            WidgetDestination.Home -> {
                activeTab = LcTab.HOME
                nav.popBackStack(Routes.HOME, inclusive = false)
            }
            WidgetDestination.Sources -> nav.navigate(Routes.SETTINGS) {
                popUpTo(Routes.HOME) { inclusive = false }
                launchSingleTop = true
            }
            WidgetDestination.Ask -> {
                activeTab = LcTab.ASK
                nav.popBackStack(Routes.HOME, inclusive = false)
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
        Screens(
            nav = nav,
            startDest = startDest,
            back = back,
            activeTab = activeTab,
            onSelectTab = ::openTab,
            settingsAlert = missing > 0,
        )

        val typing = WindowInsets.ime.getBottom(LocalDensity.current) > 0
        AnimatedVisibility(
            visible = onMainTabs && !typing,
            modifier = Modifier.align(Alignment.BottomCenter),
            enter = fadeIn(tween(FADE_MS)),
            exit = fadeOut(tween(FADE_MS)),
        ) {
            LcTabBar(
                selected = activeTab,
                onSelect = ::openTab,
            )
        }
    }
}

@Composable
private fun Screens(
    nav: NavHostController,
    startDest: String,
    back: () -> Unit,
    activeTab: LcTab,
    onSelectTab: (LcTab) -> Unit,
    settingsAlert: Boolean,
) {
    NavHost(
        navController = nav,
        startDestination = startDest,
        enterTransition = { fadeIn(tween(FADE_MS)) },
        exitTransition = { fadeOut(tween(FADE_MS)) },
    ) {
        composable(Routes.ONBOARDING) {
            OnboardingScreen(
                onSkip = {
                    if (nav.previousBackStackEntry != null) nav.popBackStack()
                    else nav.navigate(Routes.HOME) { popUpTo(Routes.ONBOARDING) { inclusive = true } }
                },
                onComplete = {
                    onSelectTab(LcTab.HOME)
                    nav.navigate(Routes.HOME) {
                        popUpTo(0) { inclusive = true }
                        launchSingleTop = true
                    }
                },
            )
        }
        composable(Routes.HOME) {
            MainTabsScreen(
                activeTab = activeTab,
                onSelectTab = onSelectTab,
                onAskQuestion = { nav.navigate(Routes.ask(it)) },
                onOpenDay = { nav.navigate(Routes.timeline(it)) },
                onOpenEvent = { nav.navigate(Routes.event(it)) },
                onOpenWhy = { nav.navigate(Routes.why(it)) },
                onOpenSettings = { nav.navigate(Routes.SETTINGS) },
                settingsAlert = settingsAlert,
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
                aboveTabBar = false,
            )
        }
        composable(Routes.SETTINGS) {
            SettingsScreen(
                onBack = back,
                onStartOnboarding = { nav.navigate(Routes.ONBOARDING) },
            )
        }
    }
}

@Composable
private fun MainTabsScreen(
    activeTab: LcTab,
    onSelectTab: (LcTab) -> Unit,
    onAskQuestion: (String) -> Unit,
    onOpenDay: (String) -> Unit,
    onOpenEvent: (String) -> Unit,
    onOpenWhy: (String) -> Unit,
    onOpenSettings: () -> Unit,
    settingsAlert: Boolean,
) {
    var visited by remember { mutableStateOf(setOf(activeTab)) }
    val focusManager = LocalFocusManager.current
    LaunchedEffect(activeTab) {
        visited = visited + activeTab
        if (activeTab != LcTab.ASK) focusManager.clearFocus()
    }

    BackHandler(enabled = activeTab != LcTab.HOME) {
        onSelectTab(LcTab.HOME)
    }

    Box(Modifier.fillMaxSize()) {
        if (LcTab.HOME in visited) {
            TabSlot(active = activeTab == LcTab.HOME) {
                HomeScreen(
                    onAsk = onAskQuestion,
                    onOpenDay = onOpenDay,
                    onOpenEvent = onOpenEvent,
                    onOpenWhy = onOpenWhy,
                    onOpenDays = { onSelectTab(LcTab.DAYS) },
                    onOpenSettings = onOpenSettings,
                    settingsAlert = settingsAlert,
                    active = activeTab == LcTab.HOME,
                )
            }
        }
        if (LcTab.DAYS in visited) {
            TabSlot(active = activeTab == LcTab.DAYS) {
                CalendarScreen(onOpenDay = onOpenDay)
            }
        }
        if (LcTab.ASK in visited) {
            TabSlot(active = activeTab == LcTab.ASK) {
                AskScreen(
                    initialQuestion = "",
                    onBack = { onSelectTab(LcTab.HOME) },
                    onOpenEvent = onOpenEvent,
                    onOpenWhy = onOpenWhy,
                    active = activeTab == LcTab.ASK,
                    aboveTabBar = true,
                )
            }
        }
    }
}

@Composable
private fun TabSlot(active: Boolean, content: @Composable () -> Unit) {
    val alpha by animateFloatAsState(if (active) 1f else 0f, tween(FADE_MS), label = "tabSlotAlpha")
    Box(
        Modifier
            .fillMaxSize()
            .zIndex(if (active) 1f else 0f)
            .graphicsLayer { this.alpha = alpha }
            .then(if (active) Modifier else Modifier.semantics { invisibleToUser() }),
    ) {
        content()
    }
}
