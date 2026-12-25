package com.danjolabs.goyo.feature.tasks.logic

import com.danjolabs.goyo.ui.Formats
import java.time.LocalDate
import java.time.LocalTime
import java.time.temporal.ChronoUnit

/** The task page's wording for the deadline and the subtask count. */
internal object TaskFormats {
    /** "Dec 15th (Tue)", "Dec 15th (Tue) · 17:00", or "No deadline". */
    fun deadline(day: LocalDate?, time: LocalTime?, today: LocalDate): String {
        if (day == null) return "No deadline"
        val date = Formats.weekdayDate(day, today)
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
