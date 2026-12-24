package com.danjolabs.goyo.feature.today.logic

import com.danjolabs.goyo.ui.Formats
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit

/**
 * Calendar layout for Today's week strip and month: Sunday first, like the sidebar calendar.
 * Plain Kotlin, so it is unit tested.
 */
object TodayCalendar {
    /** Weekday initials over the strip: S M T W T F S. */
    val weekdayInitials: List<String> = listOf("S", "M", "T", "W", "T", "F", "S")

    /** How many week rows the open month shows. Always six, as on the canvas, so its height never jumps. */
    const val MONTH_ROWS = 6

    /** The Sunday that starts [day]'s week. */
    fun weekStart(day: LocalDate): LocalDate = Formats.weekStart(day)

    /** The seven days of [day]'s week, Sunday first. */
    fun week(day: LocalDate): List<LocalDate> = weekStart(day).let { s -> List(7) { s.plusDays(it.toLong()) } }

    /**
     * The month grid for [month]: [MONTH_ROWS] weeks from the Sunday on or before the 1st. Days of the months on
     * either side fill the first and last rows (drawn greyed, `.out`).
     */
    fun monthGrid(month: YearMonth): List<List<LocalDate>> {
        val start = weekStart(month.atDay(1))
        return List(MONTH_ROWS) { r -> List(7) { c -> start.plusDays((r * 7 + c).toLong()) } }
    }

    /** Which row of [day]'s month grid holds [day]. */
    fun rowOf(day: LocalDate): Int =
        (ChronoUnit.DAYS.between(weekStart(YearMonth.from(day).atDay(1)), day) / 7).toInt()

    /**
     * The day a sideways swipe on the strip lands on: a week ([month] false) or a month away, on the same weekday
     * or, for a month, the same day number (cut to the month's last day).
     */
    fun step(day: LocalDate, forward: Boolean, month: Boolean): LocalDate {
        val n = if (forward) 1L else -1L
        return if (month) day.plusMonths(n) else day.plusWeeks(n)
    }
}
