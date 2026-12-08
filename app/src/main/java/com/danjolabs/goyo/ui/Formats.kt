package com.danjolabs.goyo.ui

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import java.util.Locale

/** Date and time wording shared across screens. English only for now, as on the canvas. */
object Formats {
    /** The first day of the week everywhere in the app (week strip, month grid, "this week" wording). A setting later. */
    val WEEK_START: DayOfWeek = DayOfWeek.SUNDAY

    /** The [WEEK_START] on or before [day]. */
    fun weekStart(day: LocalDate): LocalDate = day.with(TemporalAdjusters.previousOrSame(WEEK_START))

    private val time = DateTimeFormatter.ofPattern("HH:mm", Locale.ENGLISH)
    private val dayMonth = DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH)
    private val dayMonthYear = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH)
    private val weekdayDayMonth = DateTimeFormatter.ofPattern("EEE d MMM", Locale.ENGLISH)

    /**
     * A list row's capture time (canvas INBOX): "09:41" today, "Yesterday", a weekday earlier this week
     * ([WEEK_START] first, so on Thu 3 Dec Mon 30 Nov reads "Mon"), then "28 Nov", and "28 Nov 2025" in another year.
     */
    fun listTime(at: LocalDateTime, now: LocalDateTime): String {
        val days = ChronoUnit.DAYS.between(at.toLocalDate(), now.toLocalDate())
        return when {
            days <= 0L -> at.format(time)
            days == 1L -> "Yesterday"
            !at.toLocalDate().isBefore(weekStart(now.toLocalDate())) -> at.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.ENGLISH)
            at.year == now.year -> at.format(dayMonth)
            else -> at.format(dayMonthYear)
        }
    }

    /** "Fri 11 Dec", as in the Due tab's day groups. */
    fun weekdayDayMonth(d: LocalDate): String = d.format(weekdayDayMonth)

    /** "09:41". */
    fun time(at: LocalDateTime): String = at.format(time)
}
