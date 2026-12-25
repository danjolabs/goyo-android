package com.danjolabs.goyo.feature.tasks.logic

import com.danjolabs.goyo.data.tasks.Task
import com.danjolabs.goyo.data.tasks.TaskState
import com.danjolabs.goyo.lib.Id
import com.danjolabs.goyo.ui.Formats
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

/** The state tabs. An unarchived task is in exactly one of the first three, by its deadline ([of]). */
enum class TaskTab(val label: String) {
    Open("Open"),
    Due("Due"),
    Backlog("Backlog"),
    Archived("Archived"),
    ;

    /** Tasks are added on Open and on Due, where a new one is due today. */
    val adds: Boolean get() = this == Open || this == Due

    companion object {
        /** The tab [task] is in. A done task is never late, so with a passed deadline it is in Due, not Backlog. */
        fun of(task: Task, today: LocalDate): TaskTab = when (task.state(today)) {
            TaskState.Open -> Open
            TaskState.Due -> Due
            TaskState.Backlog -> Backlog
            TaskState.Done -> if (task.deadline == null) Open else Due
            TaskState.Archive -> Archived
        }
    }
}

/** The sort menu. */
enum class SortMode(val label: String) { Custom("Custom order"), Recent("Recently added"), Earliest("Earliest added") }

/**
 * A run of rows under one section label. [label] is null for an unlabelled list. [late] draws the label in
 * `--destructive` (`.sec.late`). [done] marks a tab's Done section.
 */
data class TaskGroup(
    val key: String,
    val label: String?,
    val tasks: List<Task>,
    val late: Boolean = false,
    val done: Boolean = false,
)

/** Grouping, sorting and wording for the Tasks lists. Plain Kotlin, so it is unit tested. */
object TaskLists {
    private val time = DateTimeFormatter.ofPattern("HH:mm", Locale.ENGLISH)

    /** The rows of [tab], filtered to [areaId] (null = All), grouped and sorted. No group is empty. */
    fun groups(tasks: List<Task>, tab: TaskTab, sort: SortMode, areaId: Id?, today: LocalDate): List<TaskGroup> {
        val shown = tasks.filter { TaskTab.of(it, today) == tab && (areaId == null || it.areaId == areaId) }
        val (done, notDone) = shown.partition { it.state(today) == TaskState.Done }
        val groups = when (tab) {
            TaskTab.Open -> listOf(TaskGroup("open", null, notDone.sortedWith(comparator(sort))))

            TaskTab.Due -> notDone.groupBy { it.deadline!! }.toSortedMap().map { (day, ts) ->
                TaskGroup("due:$day", dueDayLabel(day, today), ts.sortedWith(comparator(sort)))
            }

            TaskTab.Backlog -> {
                // Most late first; tasks due the same day keep the chosen order.
                val byLate = compareBy<Task> { it.deadline }.then(comparator(sort))
                listOf(TaskGroup("backlog", null, notDone.sortedWith(byLate)))
            }

            TaskTab.Archived -> {
                val byArchived = compareByDescending<Task> { it.archivedAt }
                listOf(
                    TaskGroup(
                        "archived",
                        null,
                        notDone.sortedWith(if (sort == SortMode.Custom) byArchived else comparator(sort)),
                    ),
                )
            }
        }
        val doneGroup = TaskGroup("done", "Done", done.sortedByDescending { it.completedAt }, done = true)
        return (groups + doneGroup).filter { it.tasks.isNotEmpty() }
    }

    fun comparator(sort: SortMode): Comparator<Task> = when (sort) {
        SortMode.Custom -> compareBy<Task> { it.position }
        SortMode.Recent -> compareByDescending<Task> { it.createdAt }.thenBy { it.position }
        SortMode.Earliest -> compareBy<Task> { it.createdAt }.thenBy { it.position }
    }

    /**
     * Rows that may be dragged past each other share a key. Only Open's not-done tasks in Custom order
     * reorder; elsewhere the key is null and a long press selects instead.
     */
    fun dragKey(task: Task, tab: TaskTab, sort: SortMode): String? =
        if (tab == TaskTab.Open && sort == SortMode.Custom && task.completedAt == null) "open" else null

    /** [ids] with [id] moved to [target]'s index (so it lands above the target going up, below it going down). */
    fun reorder(ids: List<Id>, id: Id, target: Id): List<Id> {
        val from = ids.indexOf(id)
        val to = ids.indexOf(target)
        if (from < 0 || to < 0 || from == to) return ids
        return ids.toMutableList().apply { add(to, removeAt(from)) }
    }

    /** "Today", "Tomorrow", then "Dec 11th (Fri) · in 8 days" (a year is added outside the current one). */
    fun dueDayLabel(day: LocalDate, today: LocalDate): String {
        val n = ChronoUnit.DAYS.between(today, day)
        return when (n) {
            0L -> "Today"
            1L -> "Tomorrow"
            else -> "${Formats.weekdayDate(day, today)} · in $n days"
        }
    }

    /** When a done task was completed: "10:42" today, else "Dec 2nd". */
    fun doneText(at: LocalDateTime, today: LocalDate): String =
        if (at.toLocalDate() == today) time(at) else Formats.dateNear(at.toLocalDate(), today)

    /** "1 day late", "3 days late". */
    fun lateText(deadline: LocalDate, today: LocalDate): String {
        val n = ChronoUnit.DAYS.between(deadline, today)
        return if (n == 1L) "1 day late" else "$n days late"
    }

    /** "Archived Nov 21st". */
    fun archivedText(at: LocalDateTime, today: LocalDate): String =
        "Archived " + Formats.dateNear(at.toLocalDate(), today)

    fun time(at: LocalDateTime): String = at.format(time)

    fun time(at: LocalTime): String = at.format(time)

    /** "10 min", "1 h", "1 h 30 min". */
    fun duration(minutes: Int): String = when {
        minutes < 60 -> "$minutes min"
        minutes % 60 == 0 -> "${minutes / 60} h"
        else -> "${minutes / 60} h ${minutes % 60} min"
    }
}
