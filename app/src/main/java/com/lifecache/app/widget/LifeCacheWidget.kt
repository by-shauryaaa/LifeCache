package com.lifecache.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.util.SizeF
import android.view.View
import android.widget.RemoteViews
import com.lifecache.app.LifeCacheApp
import com.lifecache.app.MainActivity
import com.lifecache.app.R
import com.lifecache.app.data.repo.bestImages
import com.lifecache.app.ui.screens.Sky
import com.lifecache.app.ui.screens.Tone
import com.lifecache.app.ui.screens.momentsOf
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeout
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import kotlin.math.roundToInt

/**
 * Plain AppWidgetProvider + RemoteViews home screen widget (no Glance / WorkManager, BRIEF §Hard rules).
 */
class LifeCacheWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        if (appWidgetIds.isEmpty()) return
        val pendingResult = goAsync()
        val appContext = context.applicationContext
        val scope = (appContext as LifeCacheApp).container.appScope
        scope.launch {
            try {
                withTimeout(TIMEOUT_MS) {
                    LifeCacheWidget.updateWidgets(appContext, appWidgetManager, appWidgetIds)
                }
            } catch (t: Throwable) {
                Log.e(TAG, "Widget onUpdate failed", t)
            } finally {
                pendingResult.finish()
            }
        }
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle,
    ) {
        val pendingResult = goAsync()
        val appContext = context.applicationContext
        val scope = (appContext as LifeCacheApp).container.appScope
        scope.launch {
            try {
                withTimeout(TIMEOUT_MS) {
                    LifeCacheWidget.updateWidgets(appContext, appWidgetManager, intArrayOf(appWidgetId))
                }
            } catch (t: Throwable) {
                Log.e(TAG, "Widget onAppWidgetOptionsChanged failed", t)
            } finally {
                pendingResult.finish()
            }
        }
    }

    private companion object {
        const val TAG = "LifeCacheWidget"
        const val TIMEOUT_MS = 8_000L
    }
}

/** Single entry point for refreshing all placed LifeCache widgets. */
object LifeCacheWidget {
    private const val TAG = "LifeCacheWidget"
    private const val TIMEOUT_MS = 8_000L
    private const val EMPTY_TEXT_MIN_HEIGHT_DP = 335f
    private const val DEFAULT_WIDTH_DP = 352f
    private const val DEFAULT_HEIGHT_DP = 168f

    const val EXTRA_WIDGET_TARGET = "com.lifecache.app.WIDGET_TARGET"
    const val EXTRA_WIDGET_DAY_KEY = "com.lifecache.app.WIDGET_DAY_KEY"

    private val mutex = Mutex()

    /** Refreshes placed widgets asynchronously; does nothing when no widget is placed. */
    fun refresh(context: Context) {
        val appContext = context.applicationContext
        val app = appContext as? LifeCacheApp ?: return
        val manager = runCatching { AppWidgetManager.getInstance(appContext) }.getOrNull() ?: return
        val ids = runCatching {
            manager.getAppWidgetIds(ComponentName(appContext, LifeCacheWidgetProvider::class.java))
        }.getOrNull() ?: return
        if (ids.isEmpty()) return

        app.container.appScope.launch {
            try {
                withTimeout(TIMEOUT_MS) {
                    updateWidgets(appContext, manager, ids)
                }
            } catch (t: Throwable) {
                Log.e(TAG, "Widget refresh failed", t)
            }
        }
    }

    internal suspend fun updateWidgets(
        appContext: Context,
        manager: AppWidgetManager,
        widgetIds: IntArray,
    ) = mutex.withLock {
        if (widgetIds.isEmpty()) return@withLock
        val snapshot = loadSnapshot(appContext)
        val photos = if (snapshot.state.kind == WidgetKind.HIDDEN || snapshot.stampUris.isEmpty()) {
            emptyList()
        } else {
            WidgetRenderer.loadStampPhotos(appContext, snapshot.stampUris)
        }
        val sky = Sky.at(LocalTime.now().hour)

        try {
            for (widgetId in widgetIds) {
                val options = manager.getAppWidgetOptions(widgetId)
                val remoteViews = buildForOptions(appContext, options, snapshot.state, photos, sky)
                manager.updateAppWidget(widgetId, remoteViews)
            }
        } finally {
            photos.forEach { if (!it.isRecycled) it.recycle() }
        }
    }

    private data class Snapshot(val state: WidgetUiState, val stampUris: List<String>)

    private suspend fun loadSnapshot(appContext: Context): Snapshot {
        val container = (appContext as LifeCacheApp).container
        val hideWidget = container.settings.hideWidget.first()
        val demoMode = container.settings.demoMode.first()
        val nowMillis = System.currentTimeMillis()
        val zone = ZoneId.systemDefault()
        val today = LocalDate.now(zone)

        if (hideWidget) {
            // Privacy rule: never read days, places, or photos when Hidden is active.
            val state = resolveWidgetState(
                WidgetInput(
                    hideWidget = true,
                    demoMode = demoMode,
                    currentPlace = null,
                    newestDay = null,
                    moments = emptyList(),
                    today = today,
                    nowMillis = nowMillis,
                    zone = zone,
                ),
            )
            return Snapshot(state, emptyList())
        }

        val repo = container.timelineRepository
        val days = repo.days.first()
        val currentPlace = repo.currentPlace.first()
        val newestDayKey = days.maxByOrNull { it.dayKey }?.dayKey
        val newestDay = newestDayKey?.let { runCatching { LocalDate.parse(it) }.getOrNull() }

        val (moments, stamps) = if (newestDayKey != null) {
            val day = repo.dayGraph(newestDayKey).first()
            val places = repo.places.first()
            val labels = places.associate { it.id to it.label }
            val conflicts = repo.openConflicts.first()
            val rawMoments = momentsOf(day, labels, conflicts)
                .filter { it.kind == Tone.RECORDED && it.time <= nowMillis }
                .map {
                    WidgetMomentInput(
                        title = it.title,
                        start = it.time,
                        end = it.end,
                        kind = MomentKind.RECORDED,
                    )
                }
            // "Now" never borrows an earlier day's pictures.
            val showPictures = currentPlace == null || newestDay == today
            val best = if (showPictures) bestImages(day.observations).take(2).map { it.sourceUri } else emptyList()
            rawMoments to best
        } else {
            emptyList<WidgetMomentInput>() to emptyList()
        }

        val state = resolveWidgetState(
            WidgetInput(
                hideWidget = false,
                demoMode = demoMode,
                currentPlace = currentPlace?.let { WidgetCurrentPlace(it.label, it.since) },
                newestDay = newestDay,
                moments = moments,
                today = today,
                nowMillis = nowMillis,
                zone = zone,
            ),
        )
        return Snapshot(state, stamps)
    }

    private fun buildForOptions(
        context: Context,
        options: Bundle,
        state: WidgetUiState,
        photos: List<Bitmap>,
        sky: Sky,
    ): RemoteViews {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val sizes: ArrayList<SizeF>? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                options.getParcelableArrayList(AppWidgetManager.OPTION_APPWIDGET_SIZES, SizeF::class.java)
            } else {
                @Suppress("DEPRECATION")
                options.getParcelableArrayList(AppWidgetManager.OPTION_APPWIDGET_SIZES)
            }
            if (!sizes.isNullOrEmpty()) {
                val map = LinkedHashMap<SizeF, RemoteViews>(sizes.size)
                for (size in sizes) {
                    val w = size.width.takeIf { it > 0f } ?: DEFAULT_WIDTH_DP
                    val h = size.height.takeIf { it > 0f } ?: DEFAULT_HEIGHT_DP
                    map[size] = buildRemoteViews(context, state, photos, sky, w, h)
                }
                return RemoteViews(map)
            }
        }

        val w = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0).takeIf { it > 0 }?.toFloat()
            ?: DEFAULT_WIDTH_DP
        val h = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0).takeIf { it > 0 }?.toFloat()
            ?: DEFAULT_HEIGHT_DP
        return buildRemoteViews(context, state, photos, sky, w, h)
    }

    private fun buildRemoteViews(
        context: Context,
        state: WidgetUiState,
        photos: List<Bitmap>,
        sky: Sky,
        widthDp: Float,
        heightDp: Float,
    ): RemoteViews {
        val bucket = chooseWidgetSize(widthDp, heightDp)
        val layoutId = when (bucket) {
            WidgetSize.SMALL -> R.layout.widget_small
            WidgetSize.WIDE -> R.layout.widget_wide
            WidgetSize.LARGE -> R.layout.widget_large
        }
        val rv = RemoteViews(context.packageName, layoutId)
        val headerBitmap = WidgetRenderer.renderHeader(context, bucket, widthDp, heightDp, sky, state, photos)
        rv.setImageViewBitmap(R.id.widget_bg, headerBitmap)

        // Pill
        rv.setInt(
            R.id.widget_pill,
            "setBackgroundResource",
            if (state.livePill) R.drawable.widget_pill_mint else R.drawable.widget_pill_white,
        )
        rv.setTextViewText(R.id.widget_pill_text, state.pill)
        rv.setViewVisibility(R.id.widget_pill_dot, if (state.pillIcon == PillIcon.DOT) View.VISIBLE else View.GONE)
        when (state.pillIcon) {
            PillIcon.LOCK -> {
                rv.setImageViewResource(R.id.widget_pill_icon, R.drawable.ic_widget_lock)
                rv.setViewVisibility(R.id.widget_pill_icon, View.VISIBLE)
            }
            PillIcon.SYNC -> {
                rv.setImageViewResource(R.id.widget_pill_icon, R.drawable.ic_widget_sync)
                rv.setViewVisibility(R.id.widget_pill_icon, View.VISIBLE)
            }
            else -> rv.setViewVisibility(R.id.widget_pill_icon, View.GONE)
        }

        // Title and subtitle
        rv.setTextViewText(R.id.widget_title, state.title)
        if (state.subtitle.isNotEmpty()) {
            rv.setTextViewText(R.id.widget_subtitle, state.subtitle)
            rv.setViewVisibility(R.id.widget_subtitle, View.VISIBLE)
        } else {
            rv.setViewVisibility(R.id.widget_subtitle, View.GONE)
        }

        // Main tap area
        val mainTap = pendingIntentFor(context, state.tapDestination)
        val mainTargetId = if (bucket == WidgetSize.LARGE) R.id.widget_header else R.id.widget_root
        rv.setOnClickPendingIntent(mainTargetId, mainTap)
        val mainDesc = listOf(state.pill, state.title, state.subtitle)
            .filter { it.isNotBlank() }
            .joinToString(". ")
        rv.setContentDescription(mainTargetId, mainDesc)

        when (bucket) {
            WidgetSize.SMALL -> Unit
            WidgetSize.WIDE -> bindWide(context, rv, state)
            WidgetSize.LARGE -> bindLarge(context, rv, state, mainTap, heightDp)
        }
        return rv
    }

    private fun bindWide(context: Context, rv: RemoteViews, state: WidgetUiState) {
        when {
            state.showAllowAccess -> {
                rv.setViewVisibility(R.id.widget_action_btn, View.VISIBLE)
                rv.setInt(R.id.widget_action_btn, "setBackgroundResource", R.drawable.widget_mint_circle)
                rv.setImageViewResource(R.id.widget_action_icon, R.drawable.ic_widget_arrow_forward)
                rv.setOnClickPendingIntent(R.id.widget_action_btn, pendingIntentFor(context, WidgetDestination.Sources))
                rv.setContentDescription(R.id.widget_action_btn, "Allow access")
            }
            state.showAsk -> {
                rv.setViewVisibility(R.id.widget_action_btn, View.VISIBLE)
                rv.setInt(R.id.widget_action_btn, "setBackgroundResource", R.drawable.widget_ask_circle)
                rv.setImageViewResource(R.id.widget_action_icon, R.drawable.ic_widget_forum)
                rv.setOnClickPendingIntent(R.id.widget_action_btn, pendingIntentFor(context, WidgetDestination.Ask))
                rv.setContentDescription(R.id.widget_action_btn, "Ask about your days")
            }
            else -> rv.setViewVisibility(R.id.widget_action_btn, View.GONE)
        }
    }

    private fun bindLarge(context: Context, rv: RemoteViews, state: WidgetUiState, mainTap: PendingIntent, heightDp: Float) {
        val density = context.resources.displayMetrics.density
        val hasStamps = state.kind != WidgetKind.EMPTY && state.kind != WidgetKind.LOADING
        rv.setViewPadding(
            R.id.widget_words,
            (18f * density).roundToInt(),
            0,
            ((if (hasStamps) 166f else 20f) * density).roundToInt(),
            (16f * density).roundToInt(),
        )

        if (state.showAllowAccess) {
            rv.setViewVisibility(R.id.widget_body_normal, View.GONE)
            rv.setViewVisibility(R.id.widget_empty_container, View.VISIBLE)
            rv.setViewVisibility(R.id.widget_empty_text, if (heightDp >= EMPTY_TEXT_MIN_HEIGHT_DP) View.VISIBLE else View.GONE)
            val sourcesTap = pendingIntentFor(context, WidgetDestination.Sources)
            rv.setOnClickPendingIntent(R.id.widget_allow_btn, sourcesTap)
            rv.setContentDescription(R.id.widget_allow_btn, "Allow access")
            return
        }

        rv.setViewVisibility(R.id.widget_empty_container, View.GONE)
        rv.setViewVisibility(R.id.widget_body_normal, View.VISIBLE)

        val rowIds = listOf(
            RowViews(
                R.id.widget_row_0,
                R.id.widget_row_time_0,
                R.id.widget_row_time_skel_0,
                R.id.widget_row_line_top_0,
                R.id.widget_row_line_bot_0,
                R.id.widget_row_title_0,
                R.id.widget_row_title_skel_0,
            ),
            RowViews(
                R.id.widget_row_1,
                R.id.widget_row_time_1,
                R.id.widget_row_time_skel_1,
                R.id.widget_row_line_top_1,
                R.id.widget_row_line_bot_1,
                R.id.widget_row_title_1,
                R.id.widget_row_title_skel_1,
            ),
            RowViews(
                R.id.widget_row_2,
                R.id.widget_row_time_2,
                R.id.widget_row_time_skel_2,
                R.id.widget_row_line_top_2,
                R.id.widget_row_line_bot_2,
                R.id.widget_row_title_2,
                R.id.widget_row_title_skel_2,
            ),
        )

        val fit = largeRowsThatFit(heightDp)
        val visibleCount = if (state.showSkeletonRows) fit else state.rows.size.coerceAtMost(fit)
        for (i in rowIds.indices) {
            val ids = rowIds[i]
            if (i >= visibleCount) {
                rv.setViewVisibility(ids.row, View.GONE)
                continue
            }
            rv.setViewVisibility(ids.row, View.VISIBLE)
            rv.setViewVisibility(ids.lineTop, if (i > 0) View.VISIBLE else View.GONE)
            rv.setViewVisibility(ids.lineBot, if (i < visibleCount - 1) View.VISIBLE else View.GONE)
            rv.setOnClickPendingIntent(ids.row, mainTap)

            if (state.showSkeletonRows) {
                rv.setViewVisibility(ids.timeText, View.GONE)
                rv.setViewVisibility(ids.titleText, View.GONE)
                rv.setViewVisibility(ids.timeSkel, View.VISIBLE)
                rv.setViewVisibility(ids.titleSkel, View.VISIBLE)
                rv.setContentDescription(ids.row, "Hidden moment")
            } else {
                val item = state.rows[i]
                rv.setViewVisibility(ids.timeSkel, View.GONE)
                rv.setViewVisibility(ids.titleSkel, View.GONE)
                rv.setViewVisibility(ids.timeText, View.VISIBLE)
                rv.setViewVisibility(ids.titleText, View.VISIBLE)
                rv.setTextViewText(ids.timeText, item.time)
                rv.setTextViewText(ids.titleText, item.title)
                rv.setContentDescription(ids.row, "${item.time}, ${item.title}")
            }
        }

        if (state.showAsk) {
            rv.setViewVisibility(R.id.widget_ask_bar, View.VISIBLE)
            rv.setOnClickPendingIntent(R.id.widget_ask_bar, pendingIntentFor(context, WidgetDestination.Ask))
            rv.setContentDescription(R.id.widget_ask_bar, "Ask about your days")
        } else {
            rv.setViewVisibility(R.id.widget_ask_bar, View.GONE)
        }
    }

    private data class RowViews(
        val row: Int,
        val timeText: Int,
        val timeSkel: Int,
        val lineTop: Int,
        val lineBot: Int,
        val titleText: Int,
        val titleSkel: Int,
    )

    private fun pendingIntentFor(context: Context, dest: WidgetDestination): PendingIntent {
        val code: Int
        val action: String
        val target: String
        var dayKey: String? = null
        when (dest) {
            WidgetDestination.Home -> {
                code = 1001; action = "com.lifecache.app.WIDGET_OPEN_HOME"; target = TARGET_HOME
            }
            WidgetDestination.Ask -> {
                code = 1002; action = "com.lifecache.app.WIDGET_OPEN_ASK"; target = TARGET_ASK
            }
            WidgetDestination.Sources -> {
                code = 1003; action = "com.lifecache.app.WIDGET_OPEN_SOURCES"; target = TARGET_SOURCES
            }
            is WidgetDestination.Day -> {
                code = 1004; action = "com.lifecache.app.WIDGET_OPEN_DAY"; target = TARGET_DAY; dayKey = dest.dayKey
            }
        }
        val intent = Intent(context, MainActivity::class.java).apply {
            this.action = action
            putExtra(EXTRA_WIDGET_TARGET, target)
            if (dayKey != null) putExtra(EXTRA_WIDGET_DAY_KEY, dayKey)
        }
        return PendingIntent.getActivity(
            context,
            code,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
    }
}
