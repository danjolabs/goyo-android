package com.danjolabs.goyo.feature.today.logic

import com.danjolabs.goyo.feature.appointments.logic.AppointmentFormats
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

/** Date wording on Today. English only for now, as on the canvas. */
object TodayFormats {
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

    /** The top bar's title: "December 3rd"; the year is added outside the current one ("January 4th 2027"). */
    fun title(day: LocalDate, today: LocalDate): String {
        val month = day.month.getDisplayName(TextStyle.FULL, Locale.ENGLISH)
        val base = "$month ${ordinal(day.dayOfMonth)}"
        return if (day.year == today.year) base else "$base ${day.year}"
    }

    /** "17:00". */
    fun time(t: LocalTime): String = t.format(time)

    /** "11:00–12:00", "22:00–01:30 +1d" with an end on a later day, or "11:00" with no [end]. */
    fun timeRange(start: LocalDateTime, end: LocalDateTime?): String = AppointmentFormats.timeRange(start, end)

    /** An hour label on the grid: "09", "17". */
    fun hour(h: Int): String = h.toString().padStart(2, '0')
}
