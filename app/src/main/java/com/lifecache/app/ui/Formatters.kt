package com.lifecache.app.ui

import com.lifecache.app.data.db.DayKey
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Display formatting for times and days (device time zone). */
object Fmt {
    private val time = DateTimeFormatter.ofPattern("HH:mm", Locale.getDefault())
    private val day = DateTimeFormatter.ofPattern("EEEE, d MMM", Locale.getDefault())

    fun time(epochMillis: Long, zone: ZoneId = ZoneId.systemDefault()): String =
        time.format(Instant.ofEpochMilli(epochMillis).atZone(zone))

    fun range(start: Long, end: Long?): String =
        if (end == null || end == start) time(start) else "${time(start)} – ${time(end)}"

    fun day(dayKey: String): String = day.format(DayKey.toDate(dayKey))

    fun uncertainty(seconds: Int): String = when {
        seconds <= 1 -> "exact time"
        seconds < 60 -> "± $seconds s"
        else -> "± ${seconds / 60} min"
    }
}
