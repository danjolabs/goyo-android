@file:UseSerializers(LocalDateSerializer::class, LocalTimeSerializer::class, LocalDateTimeSerializer::class)

package com.danjolabs.goyo.data

import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/*
 * Owned by the tasks branch. Keep `TaskStore.addFromText` working: the inbox's Move to → Task calls it.
 */

/**
 * A root task: the tree that carries the persona and the deadline (concept.md). Its state is derived,
 * never stored; see [state].
 *
 * [tree] is the structure document from concept.md at depth two: each entry is one subtask (a list of one)
 * or a sequence of 2+ subtasks whose members happen in order. Order is position.
 */
@Serializable
data class Task(
    val id: Long,
    val title: String,
    val note: String = "",
    val personaId: Long,
    /** End of this day is the commitment. Null = no deadline. */
    val deadline: LocalDate? = null,
    /**
     * A time on the [deadline] day the task is due by ("Send invoice to Acme 17:00"). Null = any time that day.
     * Only meaningful with a deadline. Today draws a timed task on its hour line, the rest in its Due strip.
     */
    val dueTime: LocalTime? = null,
    val completedAt: LocalDateTime? = null,
    /** When it was archived. Null = not archived. Never set together with [completedAt]. */
    val archivedAt: LocalDateTime? = null,
    val createdAt: LocalDateTime,
    /** Position in the user's custom order. */
    val order: Int = 0,
    val tree: List<List<Subtask>> = emptyList(),
) {
    val archived: Boolean get() = archivedAt != null

    /** Every subtask in tree order. */
    val subtasks: List<Subtask> get() = tree.flatten()

    val doneCount: Int get() = subtasks.count { it.done }

    /** "1/4", or null when the tree has no subtasks. */
    val progress: String? get() = subtasks.size.takeIf { it > 0 }?.let { "$doneCount/$it" }

    fun state(today: LocalDate): TaskState = when {
        archived -> TaskState.Archive
        completedAt != null -> TaskState.Done
        deadline == null -> TaskState.Open
        deadline < today -> TaskState.Backlog
        else -> TaskState.Due
    }

    /** The tree as ids, for `Sequences` in feature/tasks. */
    val layout: List<List<Long>> get() = tree.map { g -> g.map { it.id } }

    /** Rebuilds the tree from [layout] (ids of this task's subtasks). Unknown ids are dropped. */
    fun withLayout(layout: List<List<Long>>): Task {
        val byId = subtasks.associateBy { it.id }
        return copy(tree = layout.map { g -> g.mapNotNull { byId[it] } }.filter { it.isNotEmpty() })
    }

    fun updateSubtask(id: Long, change: (Subtask) -> Subtask): Task =
        copy(tree = tree.map { g -> g.map { if (it.id == id) change(it) else it } })
}

/** Derived states (concept.md, State). Tabs: Open, Due = Due + Backlog, Done, Archived = Archive. */
enum class TaskState { Open, Due, Backlog, Done, Archive }

/** A subtask: content, completion, and an optional planned duration. Subtasks have no subtasks (concept.md). */
@Serializable
data class Subtask(
    val id: Long,
    val title: String,
    val done: Boolean = false,
    val durationMinutes: Int? = null,
)
