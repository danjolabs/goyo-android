package com.danjolabs.goyo.feature.tasks

import com.danjolabs.goyo.data.model.Id
import com.danjolabs.goyo.data.model.Task
import com.danjolabs.goyo.data.model.TaskState
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

/** The state tabs (IA §5.3). Open is the model's `open`; Archived is its `archive`. */
enum class TaskTab(val label: String) {
    Open("Open"),
    Due("Due"),
    Done("Done"),
    Archived("Archived"),
    ;

    /** Open and Due end with an add row; Due's adds a task due today. */
    val adds: Boolean get() = this == Open || this == Due

    fun holds(state: TaskState): Boolean = when (this) {
        Open -> state == TaskState.Open
        Due -> state == TaskState.Due || state == TaskState.Backlog
        Done -> state == TaskState.Done
        Archived -> state == TaskState.Archive
    }
}

/** The sort menu (design README, "Tasks filter bar"). */
enum class SortMode(val label: String) { Custom("Custom order"), Recent("Recently added"), Earliest("Earliest added") }

/**
 * A run of rows under one section label. [label] is null for an unlabelled list. [late] draws the label in
 * `--destructive` (`.sec.late`).
 */
data class TaskGroup(
    val key: String,
    val label: String?,
    val tasks: List<Task>,
    val late: Boolean = false,
)

/** Grouping, sorting and wording for the Tasks lists. Plain Kotlin, so it is unit tested. */
object TaskLists {
    private val weekdayDayMonth = DateTimeFormatter.ofPattern("EEE d MMM", Locale.ENGLISH)
    private val weekdayDayMonthYear = DateTimeFormatter.ofPattern("EEE d MMM yyyy", Locale.ENGLISH)
    private val dayMonth = DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH)
    private val dayMonthYear = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH)
    private val time = DateTimeFormatter.ofPattern("HH:mm", Locale.ENGLISH)

    /** The rows of [tab], filtered to [personaId] (null = All), grouped and sorted. */
    fun groups(tasks: List<Task>, tab: TaskTab, sort: SortMode, personaId: Id?, today: LocalDate): List<TaskGroup> {
        val shown = tasks.filter { tab.holds(it.state(today)) && (personaId == null || it.personaId == personaId) }
        return when (tab) {
            TaskTab.Open -> listOf(TaskGroup("open", null, shown.sortedWith(comparator(sort))))
            TaskTab.Due -> dueGroups(shown, sort, today)
            TaskTab.Done -> shown.groupBy { it.completedAt!!.toLocalDate() }.toSortedMap(reverseOrder())
                .map { (day, ts) ->
                    val byTime = compareByDescending<Task> { it.completedAt }
                    TaskGroup("done:$day", doneDayLabel(day, today), ts.sortedWith(if (sort == SortMode.Custom) byTime else comparator(sort)))
                }
            TaskTab.Archived -> {
                val byArchived = compareByDescending<Task> { it.archivedAt }
                listOf(TaskGroup("archived", null, shown.sortedWith(if (sort == SortMode.Custom) byArchived else comparator(sort))))
            }
        }
    }

    private fun dueGroups(shown: List<Task>, sort: SortMode, today: LocalDate): List<TaskGroup> {
        val (late, ahead) = shown.partition { it.deadline!! < today }
        val out = mutableListOf<TaskGroup>()
        if (late.isNotEmpty()) {
            // Most late first; tasks due the same day keep the chosen order.
            val rows = late.sortedWith(compareBy<Task> { it.deadline }.then(comparator(sort)))
            out += TaskGroup("overdue", "Overdue · ${late.size}", rows, late = true)
        }
        ahead.groupBy { it.deadline!! }.toSortedMap().forEach { (day, ts) ->
            out += TaskGroup("due:$day", dueDayLabel(day, today), ts.sortedWith(comparator(sort)))
        }
        return out
    }

    fun comparator(sort: SortMode): Comparator<Task> = when (sort) {
        SortMode.Custom -> compareBy<Task> { it.position }
        SortMode.Recent -> compareByDescending<Task> { it.createdAt }.thenBy { it.position }
        SortMode.Earliest -> compareBy<Task> { it.createdAt }.thenBy { it.position }
    }

    /**
     * Rows that may be dragged past each other share a key: all of Open, and on Due the tasks with the same
     * deadline day. Null when the row can't be dragged (Done, Archived, or a sort other than Custom order).
     */
    fun dragKey(task: Task, tab: TaskTab, sort: SortMode): String? = when {
        sort != SortMode.Custom -> null
        tab == TaskTab.Open -> "open"
        tab == TaskTab.Due -> "due:${task.deadline}"
        else -> null
    }

    /** [ids] with [id] moved to [target]'s index (so it lands above the target going up, below it going down). */
    fun reorder(ids: List<Id>, id: Id, target: Id): List<Id> {
        val from = ids.indexOf(id)
        val to = ids.indexOf(target)
        if (from < 0 || to < 0 || from == to) return ids
        return ids.toMutableList().apply { add(to, removeAt(from)) }
    }

    /** "Today", "Tomorrow", then "Fri 11 Dec · in 8 days" (a year is added outside the current one). */
    fun dueDayLabel(day: LocalDate, today: LocalDate): String {
        val n = ChronoUnit.DAYS.between(today, day)
        return when (n) {
            0L -> "Today"
            1L -> "Tomorrow"
            else -> "${weekday(day, today)} · in $n days"
        }
    }

    /** "Today", "Yesterday", then "Mon 30 Nov". */
    fun doneDayLabel(day: LocalDate, today: LocalDate): String = when (ChronoUnit.DAYS.between(day, today)) {
        0L -> "Today"
        1L -> "Yesterday"
        else -> weekday(day, today)
    }

    private fun weekday(day: LocalDate, today: LocalDate): String =
        day.format(if (day.year == today.year) weekdayDayMonth else weekdayDayMonthYear)

    /** "1 day late", "3 days late". */
    fun lateText(deadline: LocalDate, today: LocalDate): String {
        val n = ChronoUnit.DAYS.between(deadline, today)
        return if (n == 1L) "1 day late" else "$n days late"
    }

    /** "archived 21 Nov". */
    fun archivedText(at: LocalDateTime, today: LocalDate): String =
        "archived " + at.format(if (at.year == today.year) dayMonth else dayMonthYear)

    /** The tree header's deadline chip: "Due Fri 11 Dec", "Due Fri 11 Dec · 17:00" with a [dueTime], or "No deadline". */
    fun deadlineChip(deadline: LocalDate?, today: LocalDate, dueTime: LocalTime? = null): String = when {
        deadline == null -> "No deadline"
        dueTime == null -> "Due " + weekday(deadline, today)
        else -> "Due " + weekday(deadline, today) + " · " + time(dueTime)
    }

    fun time(at: LocalDateTime): String = at.format(time)

    fun time(at: LocalTime): String = at.format(time)

    /** "10 min", "1 h", "1 h 30 min". */
    fun duration(minutes: Int): String = when {
        minutes < 60 -> "$minutes min"
        minutes % 60 == 0 -> "${minutes / 60} h"
        else -> "${minutes / 60} h ${minutes % 60} min"
    }
}
