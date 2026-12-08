package com.lifecache.app.data.repo

import android.content.Context
import com.lifecache.app.data.db.Dataset
import com.lifecache.app.data.db.Source
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** User-selectable color theme. */
enum class AppTheme(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark"),
}

/** Small app preferences. Demo mode decides which dataset every screen shows. */
class AppSettings(context: Context) {
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    private val _demoMode = MutableStateFlow(prefs.getBoolean(KEY_DEMO, true))
    val demoMode: StateFlow<Boolean> = _demoMode.asStateFlow()

    /** How a day is shown: the trail, or the simple list. */
    private val _simpleDay = MutableStateFlow(prefs.getBoolean(KEY_SIMPLE_DAY, false))
    val simpleDay: StateFlow<Boolean> = _simpleDay.asStateFlow()

    /** Whether the home screen widget hides personal day details. */
    private val _hideWidget = MutableStateFlow(prefs.getBoolean(KEY_HIDE_WIDGET, false))
    val hideWidget: StateFlow<Boolean> = _hideWidget.asStateFlow()

    /** App color theme preference (System / Light / Dark). */
    private val _appTheme = MutableStateFlow(loadAppTheme())
    val appTheme: StateFlow<AppTheme> = _appTheme.asStateFlow()

    /** Whether the user has seen or skipped the first-run onboarding flow. */
    private val _onboardingDone = MutableStateFlow(prefs.getBoolean(KEY_ONBOARDING_DONE, false))
    val onboardingDone: StateFlow<Boolean> = _onboardingDone.asStateFlow()

    private val _enabledSources = MutableStateFlow(loadEnabledSources())
    val enabledSources: StateFlow<Set<Source>> = _enabledSources.asStateFlow()

    fun setDemoMode(on: Boolean) {
        prefs.edit().putBoolean(KEY_DEMO, on).apply()
        _demoMode.value = on
    }

    fun setSimpleDay(on: Boolean) {
        prefs.edit().putBoolean(KEY_SIMPLE_DAY, on).apply()
        _simpleDay.value = on
    }

    fun setHideWidget(on: Boolean) {
        prefs.edit().putBoolean(KEY_HIDE_WIDGET, on).apply()
        _hideWidget.value = on
    }

    fun setAppTheme(theme: AppTheme) {
        prefs.edit().putString(KEY_APP_THEME, theme.name).apply()
        _appTheme.value = theme
    }

    fun setOnboardingDone(done: Boolean) {
        prefs.edit().putBoolean(KEY_ONBOARDING_DONE, done).apply()
        _onboardingDone.value = done
    }

    fun isSourceEnabled(source: Source): Boolean = source in _enabledSources.value

    fun setSourceEnabled(source: Source, enabled: Boolean) {
        if (source !in TOGGLEABLE_SOURCES) return
        prefs.edit().putBoolean(sourceKey(source), enabled).apply()
        _enabledSources.value = if (enabled) _enabledSources.value + source else _enabledSources.value - source
    }

    fun datasetFor(demo: Boolean): Dataset = if (demo) Dataset.DEMO else Dataset.REAL

    private fun loadAppTheme(): AppTheme =
        prefs.getString(KEY_APP_THEME, null)
            ?.let { raw -> AppTheme.entries.firstOrNull { it.name == raw } }
            ?: AppTheme.SYSTEM

    private fun loadEnabledSources(): Set<Source> =
        TOGGLEABLE_SOURCES.filter { prefs.getBoolean(sourceKey(it), true) }.toSet()

    private fun sourceKey(source: Source): String = "$KEY_SOURCE_PREFIX${source.name}"

    companion object {
        private const val KEY_DEMO = "demo_mode"
        private const val KEY_SIMPLE_DAY = "simple_day"
        private const val KEY_HIDE_WIDGET = "hide_widget"
        private const val KEY_APP_THEME = "app_theme"
        private const val KEY_ONBOARDING_DONE = "onboarding_done"
        private const val KEY_SOURCE_PREFIX = "source_enabled_"
        val TOGGLEABLE_SOURCES: Set<Source> = setOf(
            Source.PHOTO,
            Source.SCREENSHOT,
            Source.AUDIO,
            Source.CALENDAR,
            Source.APP_USAGE,
            Source.LOCATION,
        )
    }
}
