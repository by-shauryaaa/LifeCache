package com.lifecache.app.engine

import com.lifecache.app.data.db.ObservationEntity
import com.lifecache.app.data.db.Source

/**
 * Which calendar an entry came from ("Classes", "Birthdays"...) and what that says about it.
 * Stored in the observation's `text` as an extra "Calendar: <name>" line after the location, so
 * no schema change was needed; it is also searchable that way.
 */
object Calendars {
    enum class Kind { CLASS, BIRTHDAY, HOLIDAY, OTHER }

    private const val PREFIX = "Calendar: "
    private val CLASS = Regex("class|timetable|time table|lecture|college|school|course|semester|university|uni\\b", RegexOption.IGNORE_CASE)
    private val BIRTHDAY = Regex("birthday", RegexOption.IGNORE_CASE)
    private val HOLIDAY = Regex("holiday", RegexOption.IGNORE_CASE)
    /** Known places that are where you live: a class while you're there means you weren't in class. */
    private val HOME = Regex("hostel|home|\\bpg\\b|flat|house|apartment|dorm", RegexOption.IGNORE_CASE)

    /** What the ingestor stores in `text`. */
    fun text(location: String?, calendar: String?): String? =
        listOfNotNull(location, calendar?.takeIf { it.isNotBlank() }?.let { PREFIX + it.trim() }).joinToString("\n").ifEmpty { null }

    /** The entry's location string, without the calendar line. */
    fun location(o: ObservationEntity): String? =
        o.text?.lines()?.filterNot { it.startsWith(PREFIX) }?.joinToString(" ")?.trim()?.ifEmpty { null }

    fun calendar(o: ObservationEntity): String? =
        if (o.source != Source.CALENDAR) null else o.text?.lines()?.firstOrNull { it.startsWith(PREFIX) }?.removePrefix(PREFIX)

    fun kindOf(o: ObservationEntity): Kind {
        val name = calendar(o) ?: return Kind.OTHER
        return when {
            BIRTHDAY.containsMatchIn(name) -> Kind.BIRTHDAY
            HOLIDAY.containsMatchIn(name) -> Kind.HOLIDAY
            CLASS.containsMatchIn(name) -> Kind.CLASS
            else -> Kind.OTHER
        }
    }

    /** Birthdays and holidays are dates to remember, not something you did at that time. */
    fun isNotAnEvent(o: ObservationEntity): Boolean = o.source == Source.CALENDAR && kindOf(o).let { it == Kind.BIRTHDAY || it == Kind.HOLIDAY }

    fun isHome(label: String?): Boolean = label != null && HOME.containsMatchIn(label)
}
