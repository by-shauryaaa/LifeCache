package com.lifecache.app.widget

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

/** Widget layout bucket chosen from the dp bounds given by the launcher. */
enum class WidgetSize { SMALL, WIDE, LARGE }

/** Pure size rule: height >= 280 && width >= 280 -> LARGE; width >= 280 -> WIDE; else SMALL. */
fun chooseWidgetSize(widthDp: Float, heightDp: Float): WidgetSize = when {
    widthDp >= 280f && heightDp >= 280f -> WidgetSize.LARGE
    widthDp >= 280f -> WidgetSize.WIDE
    else -> WidgetSize.SMALL
}

/** How many moments fit in the large layout: its 168 dp header and 64 dp Ask bar are fixed, and a row needs 32 dp. */
fun largeRowsThatFit(heightDp: Float): Int = ((heightDp - 232f) / 32f).toInt().coerceIn(0, MAX_LIST_ROWS)

/** Fixed allowlist of destinations the widget (and MainActivity intent handler) may open. */
sealed class WidgetDestination {
    data object Home : WidgetDestination()
    data object Ask : WidgetDestination()
    data object Sources : WidgetDestination()
    data class Day(val dayKey: String) : WidgetDestination()
}

/** Validates an untrusted intent target against the fixed destination allowlist. */
fun parseWidgetDestination(target: String?, dayKey: String?): WidgetDestination? = when (target) {
    TARGET_HOME -> WidgetDestination.Home
    TARGET_ASK -> WidgetDestination.Ask
    TARGET_SOURCES -> WidgetDestination.Sources
    TARGET_DAY -> dayKey?.let { raw ->
        runCatching { LocalDate.parse(raw) }.getOrNull()?.let { WidgetDestination.Day(it.toString()) }
    }
    else -> null
}

const val TARGET_HOME = "home"
const val TARGET_ASK = "ask"
const val TARGET_SOURCES = "sources"
const val TARGET_DAY = "day"

enum class MomentKind { RECORDED, INFERRED, CONFLICT }

data class WidgetMomentInput(
    val title: String,
    val start: Long,
    val end: Long,
    val kind: MomentKind,
)

data class WidgetCurrentPlace(
    val label: String?,
    val since: Long,
)

data class WidgetInput(
    val hideWidget: Boolean,
    val demoMode: Boolean,
    val currentPlace: WidgetCurrentPlace?,
    val newestDay: LocalDate?,
    val moments: List<WidgetMomentInput>,
    val today: LocalDate,
    val nowMillis: Long,
    val zone: ZoneId = ZoneId.systemDefault(),
)

enum class WidgetKind { HIDDEN, NOW, LOADING, EMPTY, STALE, LATEST }
enum class PillIcon { NONE, DOT, LOCK, SYNC }

data class WidgetRow(
    val time: String,
    val title: String,
)

data class WidgetUiState(
    val kind: WidgetKind,
    val pill: String,
    val pillIcon: PillIcon,
    val livePill: Boolean,
    val title: String,
    val subtitle: String,
    val rows: List<WidgetRow>,
    val tapDestination: WidgetDestination,
    val showAsk: Boolean,
    val showAllowAccess: Boolean,
    val showSkeletonRows: Boolean,
    val dateForStamp: LocalDate?,
)

/**
 * Pure state resolver for the home screen widget (no Android types).
 * Order of checks:
 * 1. Hidden (`hideWidget` on)
 * 2. Now (`currentPlace` non-null)
 * 3. Nothing yet / Loading (`newestDay` null)
 * 4. Not updated today (`newestDay` before `today`)
 * 5. Latest
 *
 * Guesses (`INFERRED`), conflicts (`CONFLICT`), and future events (`start > nowMillis`) are never shown.
 */
fun resolveWidgetState(input: WidgetInput): WidgetUiState {
    if (input.hideWidget) {
        return WidgetUiState(
            kind = WidgetKind.HIDDEN,
            pill = "Private",
            pillIcon = PillIcon.LOCK,
            livePill = false,
            title = "Your day is hidden",
            subtitle = "Tap to open",
            rows = emptyList(),
            tapDestination = WidgetDestination.Home,
            showAsk = true,
            showAllowAccess = false,
            showSkeletonRows = true,
            dateForStamp = null,
        )
    }

    val usable = input.moments
        .filter { it.kind == MomentKind.RECORDED && it.start <= input.nowMillis }
        .sortedByDescending { it.start }

    if (input.currentPlace != null) {
        // Tracking can be on before anything else is recorded today: an earlier day's moments aren't today's.
        val todays = if (input.newestDay == input.today) usable else emptyList()
        val label = input.currentPlace.label?.takeIf { it.isNotBlank() }
        return WidgetUiState(
            kind = WidgetKind.NOW,
            pill = withDemo("Now", input.demoMode),
            pillIcon = PillIcon.DOT,
            livePill = true,
            title = if (label != null) "At $label" else "At an unnamed place",
            subtitle = "Since ${formatWidgetTime(input.currentPlace.since, input.zone)}",
            rows = todays.take(MAX_LIST_ROWS).map { WidgetRow(formatWidgetTime(it.start, input.zone), it.title) },
            tapDestination = WidgetDestination.Day(input.today.toString()),
            showAsk = true,
            showAllowAccess = false,
            showSkeletonRows = false,
            dateForStamp = input.today,
        )
    }

    val newestDay = input.newestDay
    if (newestDay == null) {
        return if (input.demoMode) {
            WidgetUiState(
                kind = WidgetKind.LOADING,
                pill = "Demo",
                pillIcon = PillIcon.NONE,
                livePill = false,
                title = "Loading",
                subtitle = "",
                rows = emptyList(),
                tapDestination = WidgetDestination.Home,
                showAsk = false,
                showAllowAccess = false,
                showSkeletonRows = false,
                dateForStamp = null,
            )
        } else {
            WidgetUiState(
                kind = WidgetKind.EMPTY,
                pill = "Welcome",
                pillIcon = PillIcon.NONE,
                livePill = false,
                title = "Start your first day",
                subtitle = "Tap to allow access",
                rows = emptyList(),
                tapDestination = WidgetDestination.Sources,
                showAsk = false,
                showAllowAccess = true,
                showSkeletonRows = false,
                dateForStamp = null,
            )
        }
    }

    if (newestDay.isBefore(input.today)) {
        val rel = widgetRelativeDay(newestDay, input.today)
        val top = usable.firstOrNull()
        val listMoments = if (top != null) usable.drop(1) else emptyList()
        return WidgetUiState(
            kind = WidgetKind.STALE,
            pill = withDemo(rel, input.demoMode),
            pillIcon = PillIcon.SYNC,
            livePill = false,
            title = top?.title ?: rel,
            subtitle = "Tap to catch up",
            rows = listMoments.take(MAX_LIST_ROWS).map { WidgetRow(formatWidgetTime(it.start, input.zone), it.title) },
            tapDestination = WidgetDestination.Home,
            showAsk = true,
            showAllowAccess = false,
            showSkeletonRows = false,
            dateForStamp = newestDay,
        )
    }

    val top = usable.firstOrNull()
    val listMoments = if (top != null) usable.drop(1) else emptyList()
    return WidgetUiState(
        kind = WidgetKind.LATEST,
        pill = withDemo("Latest", input.demoMode),
        pillIcon = PillIcon.NONE,
        livePill = false,
        title = top?.title ?: widgetRelativeDay(newestDay, input.today),
        subtitle = if (top != null) {
            formatWidgetRange(top.start, top.end, input.zone)
        } else {
            LONG_DATE_FMT.format(newestDay)
        },
        rows = listMoments.take(MAX_LIST_ROWS).map { WidgetRow(formatWidgetTime(it.start, input.zone), it.title) },
        tapDestination = WidgetDestination.Day(input.today.toString()),
        showAsk = true,
        showAllowAccess = false,
        showSkeletonRows = false,
        dateForStamp = newestDay,
    )
}

internal fun widgetRelativeDay(date: LocalDate, today: LocalDate): String = when (date) {
    today -> "Today"
    today.minusDays(1) -> "Yesterday"
    else -> if (date.isAfter(today.minusDays(7))) {
        date.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.ENGLISH)
    } else {
        SHORT_MONTH_FMT.format(date)
    }
}

private fun withDemo(label: String, demoMode: Boolean): String = if (demoMode) "$label, demo" else label

/** "12:40 to 13:20", or just "12:40" for something with no length. */
private fun formatWidgetRange(start: Long, end: Long, zone: ZoneId): String {
    val from = formatWidgetTime(start, zone)
    val to = formatWidgetTime(end, zone)
    return if (from == to) from else "$from to $to"
}

private fun formatWidgetTime(epochMillis: Long, zone: ZoneId): String =
    TIME_FMT.format(Instant.ofEpochMilli(epochMillis).atZone(zone))

private const val MAX_LIST_ROWS = 3
private val TIME_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm", Locale.ENGLISH)
private val SHORT_MONTH_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH)
private val LONG_DATE_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("EEEE, d MMMM", Locale.ENGLISH)
