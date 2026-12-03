package com.danjolabs.goyo.feature.tasks

import com.danjolabs.goyo.data.Task
import com.danjolabs.goyo.data.TaskState
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

/** The state tabs (IA §5.3). No deadline is the model's `open`; its name is a placeholder. */
enum class TaskTab(val label: String, val hint: String?) {
    NoDeadline(
        "No deadline",
        "Tasks without a deadline, in your own order: long-press and drag to move one. Set a deadline on a task to move it to Due.",
    ),
    Due("Due", "Overdue tasks sit on top, then each deadline day. Long-press and drag to reorder within a day."),
    Done("Done", null),
    Shelved("Shelved", "Set aside for now, parts and all. Restore keeps the deadline, so a task may come back as overdue."),
    ;

    /** Key for the one-time hint in `GoyoStore.dismissedHints`. */
    val hintKey: String get() = "tasks.$name"

    fun holds(state: TaskState): Boolean = when (this) {
        NoDeadline -> state == TaskState.Open
        Due -> state == TaskState.Due || state == TaskState.Backlog
        Done -> state == TaskState.Done
        Shelved -> state == TaskState.Archive
    }
}

/** The sort menu (design README, "Tasks filter bar"). */
enum class SortMode(val label: String) { Custom("Custom order"), Recent("Recently added"), Earliest("Earliest added") }

/**
 * A run of rows under one section label. [label] is null for an unlabelled list. [late] draws the label in
 * `--destructive` (`.sec.late`). [addRow] puts "+ Add task due today" (or "+ Add task") after the rows.
 */
data class TaskGroup(
    val key: String,
    val label: String?,
    val tasks: List<Task>,
    val late: Boolean = false,
    val addRow: Boolean = false,
)

/** Grouping, sorting and wording for the Tasks lists. Plain Kotlin, so it is unit tested. */
object TaskLists {
    private val weekdayDayMonth = DateTimeFormatter.ofPattern("EEE d MMM", Locale.ENGLISH)
    private val weekdayDayMonthYear = DateTimeFormatter.ofPattern("EEE d MMM yyyy", Locale.ENGLISH)
    private val dayMonth = DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH)
    private val dayMonthYear = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH)
    private val time = DateTimeFormatter.ofPattern("HH:mm", Locale.ENGLISH)

    /** The rows of [tab], filtered to [personaId] (null = All), grouped and sorted. */
    fun groups(tasks: List<Task>, tab: TaskTab, sort: SortMode, personaId: Long?, today: LocalDate): List<TaskGroup> {
        val shown = tasks.filter { tab.holds(it.state(today)) && (personaId == null || it.personaId == personaId) }
        return when (tab) {
            TaskTab.NoDeadline -> listOf(TaskGroup("open", null, shown.sortedWith(comparator(sort)), addRow = true))
            TaskTab.Due -> dueGroups(shown, sort, today)
            TaskTab.Done -> shown.groupBy { it.completedAt!!.toLocalDate() }.toSortedMap(reverseOrder())
                .map { (day, ts) ->
                    val byTime = compareByDescending<Task> { it.completedAt }
                    TaskGroup("done:$day", doneDayLabel(day, today), ts.sortedWith(if (sort == SortMode.Custom) byTime else comparator(sort)))
                }
            TaskTab.Shelved -> {
                val byShelved = compareByDescending<Task> { it.archivedAt }
                listOf(TaskGroup("shelved", null, shown.sortedWith(if (sort == SortMode.Custom) byShelved else comparator(sort))))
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
        val byDay = ahead.groupBy { it.deadline!! }.toMutableMap()
        byDay.putIfAbsent(today, emptyList()) // Today always shows, for its add row.
        byDay.toSortedMap().forEach { (day, ts) ->
            out += TaskGroup("due:$day", dueDayLabel(day, today), ts.sortedWith(comparator(sort)), addRow = day == today)
        }
        return out
    }

    fun comparator(sort: SortMode): Comparator<Task> = when (sort) {
        SortMode.Custom -> compareBy<Task> { it.order }
        SortMode.Recent -> compareByDescending<Task> { it.createdAt }.thenBy { it.order }
        SortMode.Earliest -> compareBy<Task> { it.createdAt }.thenBy { it.order }
    }

    /**
     * Rows that may be dragged past each other share a key: all of No deadline, and on Due the tasks with the same
     * deadline day. Null when the row can't be dragged (Done, Shelved, or a sort other than Custom order).
     */
    fun dragKey(task: Task, tab: TaskTab, sort: SortMode): String? = when {
        sort != SortMode.Custom -> null
        tab == TaskTab.NoDeadline -> "open"
        tab == TaskTab.Due -> "due:${task.deadline}"
        else -> null
    }

    /** [ids] with [id] moved to [target]'s index (so it lands above the target going up, below it going down). */
    fun reorder(ids: List<Long>, id: Long, target: Long): List<Long> {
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

    /** "shelved 21 Nov". */
    fun shelvedText(at: LocalDateTime, today: LocalDate): String =
        "shelved " + at.format(if (at.year == today.year) dayMonth else dayMonthYear)

    /** The tree header's deadline chip: "Due Fri 11 Dec", or "No deadline". */
    fun deadlineChip(deadline: LocalDate?, today: LocalDate): String =
        if (deadline == null) "No deadline" else "Due " + weekday(deadline, today)

    fun time(at: LocalDateTime): String = at.format(time)

    /** "10 min", "1 h", "1 h 30 min". */
    fun duration(minutes: Int): String = when {
        minutes < 60 -> "$minutes min"
        minutes % 60 == 0 -> "${minutes / 60} h"
        else -> "${minutes / 60} h ${minutes % 60} min"
    }
}
