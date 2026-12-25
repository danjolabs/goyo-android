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

    /** "1st", "2nd", "3rd", "4th", "11th", "12th", "13th", "21st", "22nd", "23rd". */
    fun ordinal(n: Int): String {
        val suffix = when {
            n % 100 in 11..13 -> "th"
            n % 10 == 1 -> "st"
            n % 10 == 2 -> "nd"
            n % 10 == 3 -> "rd"
            else -> "th"
        }
        return "$n$suffix"
    }

    /** "Fri". */
    fun weekday(d: LocalDate): String = d.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.ENGLISH)

    /** "Nov 12th". */
    fun shortDate(d: LocalDate): String =
        "${d.month.getDisplayName(TextStyle.SHORT, Locale.ENGLISH)} ${ordinal(d.dayOfMonth)}"

    /** "Nov 12th, 2026". */
    fun fullDate(d: LocalDate): String = "${shortDate(d)}, ${d.year}"

    /** "Jan 1st, 2027 (Fri)". */
    fun fullWeekdayDate(d: LocalDate): String = "${fullDate(d)} (${weekday(d)})"

    /** [shortDate], with the year when it isn't [today]'s. */
    fun dateNear(d: LocalDate, today: LocalDate): String = if (d.year == today.year) shortDate(d) else fullDate(d)

    /** "Nov 12th (Thu)", with the year when it isn't [today]'s. */
    fun weekdayDate(d: LocalDate, today: LocalDate): String = "${dateNear(d, today)} (${weekday(d)})"

    /** "December 3rd", with the year when it isn't [today]'s. */
    fun dayTitle(d: LocalDate, today: LocalDate): String {
        val title = "${d.month.getDisplayName(TextStyle.FULL, Locale.ENGLISH)} ${ordinal(d.dayOfMonth)}"
        return if (d.year == today.year) title else "$title, ${d.year}"
    }

    /**
     * A list row's capture time: "09:41" today, "Yesterday", a weekday earlier this week
     * ([WEEK_START] first, so on Thu Dec 3rd Mon Nov 30th reads "Mon"), then "Nov 28th", and "Nov 28th, 2025" in
     * another year.
     */
    fun listTime(at: LocalDateTime, now: LocalDateTime): String {
        val day = at.toLocalDate()
        val today = now.toLocalDate()
        val days = ChronoUnit.DAYS.between(day, today)
        return when {
            days <= 0L -> at.format(time)
            days == 1L -> "Yesterday"
            !day.isBefore(weekStart(today)) -> weekday(day)
            else -> dateNear(day, today)
        }
    }

    /** "09:41". */
    fun time(at: LocalDateTime): String = at.format(time)
}
