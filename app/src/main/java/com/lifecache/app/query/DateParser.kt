package com.lifecache.app.query

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.Month
import java.time.temporal.TemporalAdjusters

// PURE KOTLIN (GUIDE §7.1): no android.* in query/. Unit-tested on the JVM.

/** Part of a day a question can narrow to. */
enum class DayPart(val from: LocalTime, val to: LocalTime, val label: String) {
    MORNING(LocalTime.of(5, 0), LocalTime.of(12, 0), "morning"),
    AFTERNOON(LocalTime.of(12, 0), LocalTime.of(17, 0), "afternoon"),
    EVENING(LocalTime.of(17, 0), LocalTime.of(21, 0), "evening"),
    NIGHT(LocalTime.of(21, 0), LocalTime.MAX, "night"),
}

/** What a question says about time. [from]..[to] are inclusive local dates. */
data class DateQuery(
    val from: LocalDate,
    val to: LocalDate,
    val part: DayPart?,
    /** The words that were about time, so the rest can be used as keywords. */
    val consumed: Set<String>,
) {
    val days: List<LocalDate> get() = generateSequence(from) { it.plusDays(1) }.takeWhile { !it.isAfter(to) }.toList()
}

/**
 * D4.1 DateParser (GUIDE §11): relative and plain dates, in code, no AI.
 * "last Thursday" is the most recent Thursday strictly before today (a week ago if today is
 * Thursday), the same rule the demo seed uses, so the example question always lands on it.
 */
object DateParser {
    private val WEEKDAYS = DayOfWeek.entries.associateBy { it.name.lowercase() } +
        DayOfWeek.entries.associateBy { it.name.lowercase().take(3) } +
        mapOf("tues" to DayOfWeek.TUESDAY, "weds" to DayOfWeek.WEDNESDAY, "thur" to DayOfWeek.THURSDAY, "thurs" to DayOfWeek.THURSDAY)
    private val MONTHS = Month.entries.associateBy { it.name.lowercase() } +
        Month.entries.associateBy { it.name.lowercase().take(3) } + mapOf("sept" to Month.SEPTEMBER)
    private val PARTS = mapOf(
        "morning" to DayPart.MORNING, "afternoon" to DayPart.AFTERNOON, "evening" to DayPart.EVENING,
        "night" to DayPart.NIGHT, "tonight" to DayPart.NIGHT,
    )
    private val NUMBERS = mapOf("one" to 1, "two" to 2, "three" to 3, "four" to 4, "five" to 5, "six" to 6, "seven" to 7)
    private val ORDINAL = Regex("""^(\d{1,2})(st|nd|rd|th)?$""")
    private val ISO = Regex("""^(\d{4})-(\d{2})-(\d{2})$""")
    private val SLASH = Regex("""^(\d{1,2})[/.](\d{1,2})(?:[/.](\d{2,4}))?$""")

    fun tokens(text: String): List<String> =
        text.lowercase().replace(Regex("""[^a-z0-9/.\-]+"""), " ").split(' ').map { it.trim('.', '-') }.filter { it.isNotBlank() }

    fun parse(text: String, today: LocalDate): DateQuery? {
        val t = tokens(text)
        val consumed = mutableSetOf<String>()
        var range: Pair<LocalDate, LocalDate>? = null

        fun take(vararg words: String) { consumed += words }
        fun at(i: Int) = t.getOrNull(i)

        var i = 0
        while (i < t.size && range == null) {
            val w = t[i]
            val next = at(i + 1)
            when {
                w == "today" -> { range = today to today; take(w) }
                w == "yesterday" -> { range = today.minusDays(1).let { it to it }; take(w) }
                w == "day" && next == "before" && at(i + 2) == "yesterday" -> {
                    range = today.minusDays(2).let { it to it }; take("day", "before", "yesterday")
                }
                (w == "last" || w == "past" || w == "previous") && next == "week" -> {
                    val monday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).minusWeeks(1)
                    range = monday to monday.plusDays(6); take(w, "week")
                }
                w == "this" && next == "week" -> {
                    range = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)) to today; take(w, "week")
                }
                (w == "last" || w == "previous") && next != null && next in WEEKDAYS -> {
                    val d = today.with(TemporalAdjusters.previous(WEEKDAYS.getValue(next)))
                    range = d to d; take(w, next)
                }
                w == "this" && next != null && next in WEEKDAYS -> {
                    val d = today.with(TemporalAdjusters.previousOrSame(WEEKDAYS.getValue(next)))
                    range = d to d; take(w, next)
                }
                w in WEEKDAYS && w !in setOf("sun", "sat", "mon", "wed") -> { // short forms are too often real words
                    val d = today.with(TemporalAdjusters.previousOrSame(WEEKDAYS.getValue(w)))
                    range = d to d; take(w)
                }
                (w.toIntOrNull() ?: NUMBERS[w]) != null && next in setOf("days", "day") && at(i + 2) == "ago" -> {
                    val n = (w.toIntOrNull() ?: NUMBERS.getValue(w)).toLong()
                    range = today.minusDays(n).let { it to it }; take(w, next!!, "ago")
                }
                ISO.matches(w) -> {
                    val (y, m, d) = ISO.find(w)!!.destructured
                    range = date(y.toInt(), m.toInt(), d.toInt())?.let { it to it }; take(w)
                }
                SLASH.matches(w) -> { // day/month, as written in India
                    val (d, m, y) = SLASH.find(w)!!.destructured
                    val year = y.toIntOrNull()?.let { if (it < 100) 2000 + it else it }
                    range = resolve(d.toInt(), m.toInt(), year, today)?.let { it to it }; take(w)
                }
                ORDINAL.matches(w) && next != null && next in MONTHS -> { // "3 Dec", "3rd of December"
                    range = resolve(ORDINAL.find(w)!!.groupValues[1].toInt(), MONTHS.getValue(next).value, null, today)?.let { it to it }
                    take(w, next)
                }
                ORDINAL.matches(w) && next == "of" && at(i + 2) in MONTHS -> {
                    val m = at(i + 2)!!
                    range = resolve(ORDINAL.find(w)!!.groupValues[1].toInt(), MONTHS.getValue(m).value, null, today)?.let { it to it }
                    take(w, "of", m)
                }
                w in MONTHS && next != null && ORDINAL.matches(next) -> { // "Dec 3"
                    range = resolve(ORDINAL.find(next)!!.groupValues[1].toInt(), MONTHS.getValue(w).value, null, today)?.let { it to it }
                    take(w, next)
                }
            }
            i++
        }

        val partWord = t.firstOrNull { it in PARTS }
        val part = partWord?.let(PARTS::get)
        if (partWord != null) consumed += partWord
        if (range == null) {
            // "this morning", "tonight" alone mean today.
            if (part != null && (t.contains("this") || partWord == "tonight")) {
                consumed += "this"
                range = today to today
            } else {
                return null
            }
        }
        consumed += setOf("on", "at", "in", "during", "of", "the", "last", "this")
        return DateQuery(range.first, range.second, part, consumed)
    }

    /** A day and month without a year: the most recent one not in the future. */
    private fun resolve(day: Int, month: Int, year: Int?, today: LocalDate): LocalDate? {
        if (year != null) return date(year, month, day)
        val thisYear = date(today.year, month, day) ?: return null
        return if (thisYear.isAfter(today)) date(today.year - 1, month, day) else thisYear
    }

    private fun date(y: Int, m: Int, d: Int): LocalDate? = runCatching { LocalDate.of(y, m, d) }.getOrNull()
}
