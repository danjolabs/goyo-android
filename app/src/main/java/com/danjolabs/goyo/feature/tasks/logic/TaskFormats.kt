package com.danjolabs.goyo.feature.tasks.logic

import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

/** The task page's wording for the deadline and the subtask count. */
internal object TaskFormats {
    private val dayMonth = DateTimeFormatter.ofPattern("EEE d MMM", Locale.ENGLISH)
    private val dayMonthYear = DateTimeFormatter.ofPattern("EEE d MMM yyyy", Locale.ENGLISH)

    /** "Tue 15 Dec", "Tue 15 Dec · 17:00", or "No deadline". */
    fun deadline(day: LocalDate?, time: LocalTime?, today: LocalDate): String {
        if (day == null) return "No deadline"
        val date = day.format(if (day.year == today.year) dayMonth else dayMonthYear)
        return if (time == null) date else "$date · ${TaskLists.time(time)}"
    }

    /** "Today", "Tomorrow", "in 12 days", or "2 days late". */
    fun relative(day: LocalDate, today: LocalDate): String {
        val n = ChronoUnit.DAYS.between(today, day)
        return when {
            n == 0L -> "Today"
            n == 1L -> "Tomorrow"
            n > 1L -> "in $n days"
            else -> TaskLists.lateText(day, today)
        }
    }

    fun progress(done: Int, total: Int): String = "$done of $total done"
}
