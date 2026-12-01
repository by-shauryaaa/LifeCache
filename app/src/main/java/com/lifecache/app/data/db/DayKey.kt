package com.lifecache.app.data.db

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * A `dayKey` is the local calendar date of a moment, as "YYYY-MM-DD".
 * Every observation and every generated row carries one, so a single day can be
 * fetched, deleted and rebuilt cheaply (GUIDE §8, §10.6).
 */
object DayKey {
    fun of(epochMillis: Long, zone: ZoneId = ZoneId.systemDefault()): String =
        Instant.ofEpochMilli(epochMillis).atZone(zone).toLocalDate().toString()

    fun of(date: LocalDate): String = date.toString()

    fun toDate(dayKey: String): LocalDate = LocalDate.parse(dayKey)
}
