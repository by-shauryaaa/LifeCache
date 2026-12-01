package com.lifecache.app.data.repo

import android.content.Context
import com.lifecache.app.data.db.Dataset
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Small app preferences. Demo mode decides which dataset every screen shows. */
class AppSettings(context: Context) {
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    private val _demoMode = MutableStateFlow(prefs.getBoolean(KEY_DEMO, true))
    val demoMode: StateFlow<Boolean> = _demoMode.asStateFlow()

    fun setDemoMode(on: Boolean) {
        prefs.edit().putBoolean(KEY_DEMO, on).apply()
        _demoMode.value = on
    }

    fun datasetFor(demo: Boolean): Dataset = if (demo) Dataset.DEMO else Dataset.REAL

    private companion object {
        const val KEY_DEMO = "demo_mode"
    }
}
