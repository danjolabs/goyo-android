package com.danjolabs.goyo.feature.overview

import com.danjolabs.goyo.data.Task
import com.danjolabs.goyo.data.TaskState
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import java.util.Locale

/**
 * Calendar layout for Today's week strip and month (canvas `hweek`): Sunday first, like the sidebar calendar.
 * Plain Kotlin, so it is unit tested.
 */
object OverviewCalendar {
    /** Weekday initials over the strip: S M T W T F S. */
    val weekdayInitials: List<String> = listOf("S", "M", "T", "W", "T", "F", "S")

    /** How many week rows the open month shows. Always six, as on the canvas, so its height never jumps. */
    const val MONTH_ROWS = 6

    /** The Sunday that starts [day]'s week. */
    fun weekStart(day: LocalDate): LocalDate = day.with(TemporalAdjusters.previousOrSame(DayOfWeek.SUNDAY))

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

/** Date wording on Today. English only for now, as on the canvas. */
object OverviewFormats {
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

    /** An hour label on the grid: "09", "17". */
    fun hour(h: Int): String = h.toString().padStart(2, '0')
}

/**
 * The Tasks page of the carousel for one day (canvas `HTASKS`): **Overdue** (only when the day is today) and
 * **Due** (that day's deadline). No counts and no dates in the sections; the week strip already names the day.
 */
data class OverviewTaskPage(val overdue: List<Task>, val due: List<Task>) {
    /** "Tasks 3" on the carousel title: open tasks shown. Done ones are listed but not counted. */
    val openCount: Int get() = overdue.size + due.count { it.completedAt == null }
}

/** Which tasks Today shows where. Plain Kotlin, so it is unit tested. */
object OverviewTasks {
    private fun Task.isDone() = completedAt != null

    /** Tasks due on [day], archived ones left out; done ones stay (struck through). */
    private fun dueOn(tasks: List<Task>, day: LocalDate): List<Task> =
        tasks.filter { it.deadline == day && !it.archived }

    /**
     * Rows in a day's Due list: open before done; among open ones, timed tasks by time first, then the rest in the
     * custom order. Done ones keep the custom order.
     */
    private val dueOrder: Comparator<Task> = compareBy<Task> { it.isDone() }
        .thenBy { if (it.isDone()) null else it.dueTime == null }
        .thenBy { if (it.isDone()) null else it.dueTime }
        .thenBy { it.order }

    /** The carousel's Tasks page for [day]. Overdue is today's only: most late first, then the custom order. */
    fun page(tasks: List<Task>, day: LocalDate, today: LocalDate): OverviewTaskPage {
        val overdue = if (day != today) emptyList() else tasks
            .filter { it.state(today) == TaskState.Backlog }
            .sortedWith(compareBy<Task> { it.deadline }.thenBy { it.order })
        return OverviewTaskPage(overdue, dueOn(tasks, day).sortedWith(dueOrder))
    }

    /** Tasks due at a time on [day], for the hour grid, by time. */
    fun timed(tasks: List<Task>, day: LocalDate): List<Task> =
        dueOn(tasks, day).filter { it.dueTime != null }.sortedWith(compareBy<Task> { it.dueTime }.thenBy { it.order })

    /** Tasks due on [day] with no time, for the Due strip at the foot of the day column. */
    fun untimed(tasks: List<Task>, day: LocalDate): List<Task> =
        dueOn(tasks, day).filter { it.dueTime == null }.sortedWith(dueOrder)

    /** Days that get a dot in the week strip: any deadline of a task that isn't archived. */
    fun deadlineDays(tasks: List<Task>): Set<LocalDate> =
        tasks.filter { !it.archived }.mapNotNull { it.deadline }.toSet()
}

/**
 * Stand-ins for events until the Appointments model lands (canvas `hevents`: "Events · layout to be decided").
 * Hours are fractional (15.5 = 15:30). The canvas draws an all-day placeholder on today only, and an evening one
 * on the other days (`01-mobile-week-month-c`).
 */
object EventPlaceholders {
    data class Block(val from: Float, val to: Float, val label: String)

    fun blocks(day: LocalDate, today: LocalDate): List<Block> = buildList {
        add(Block(10f, 11f, "placeholder"))
        add(Block(15f, 15.5f, ""))
        if (day != today) add(Block(19f, 20.5f, "placeholder"))
    }

    fun hasAllDay(day: LocalDate, today: LocalDate): Boolean = day == today
}
