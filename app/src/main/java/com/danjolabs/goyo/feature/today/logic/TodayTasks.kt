package com.danjolabs.goyo.feature.today.logic

import com.danjolabs.goyo.data.tasks.Task
import com.danjolabs.goyo.data.tasks.TaskState
import java.time.LocalDate

/**
 * The Tasks page of the carousel for one day: **Overdue** (only when the day is today) and
 * **Due** (that day's deadline). No counts and no dates in the sections; the week strip already names the day.
 */
data class TodayTaskPage(val overdue: List<Task>, val due: List<Task>) {
    /** "Tasks 3" on the carousel title: open tasks shown. Done ones are listed but not counted. */
    val openCount: Int get() = overdue.size + due.count { it.completedAt == null }
}

/** Which tasks Today shows where. Plain Kotlin, so it is unit tested. */
object TodayTasks {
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
        .thenBy { it.position }

    /** The carousel's Tasks page for [day]. Overdue is today's only: most late first, then the custom order. */
    fun page(tasks: List<Task>, day: LocalDate, today: LocalDate): TodayTaskPage {
        val overdue = if (day != today) {
            emptyList()
        } else {
            tasks
                .filter { it.state(today) == TaskState.Backlog }
                .sortedWith(compareBy<Task> { it.deadline }.thenBy { it.position })
        }
        return TodayTaskPage(overdue, dueOn(tasks, day).sortedWith(dueOrder))
    }

    /** Tasks due at a time on [day], for the hour grid, by time. */
    fun timed(tasks: List<Task>, day: LocalDate): List<Task> = dueOn(tasks, day).filter {
        it.dueTime != null
    }.sortedWith(compareBy<Task> { it.dueTime }.thenBy { it.position })

    /** Tasks due on [day] with no time, for the Due strip at the foot of the day column. */
    fun untimed(tasks: List<Task>, day: LocalDate): List<Task> =
        dueOn(tasks, day).filter { it.dueTime == null }.sortedWith(dueOrder)
}
