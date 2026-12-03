package com.danjolabs.goyo.data

import java.time.LocalDate
import java.time.LocalDateTime

/*
 * Owned by the tasks branch, which may reshape it. Keep `TaskStore.addFromText` working:
 * the inbox's Move to → Task calls it.
 */

/**
 * A root task: the tree that carries the persona and the deadline (concept.md). Its state is derived,
 * never stored; see [state].
 */
data class Task(
    val id: Long,
    val title: String,
    val note: String = "",
    val personaId: Long,
    /** End of this day is the commitment. Null = no deadline. */
    val deadline: LocalDate? = null,
    val completedAt: LocalDateTime? = null,
    val archived: Boolean = false,
    val createdAt: LocalDateTime,
    /** Position in the user's custom order. */
    val order: Int = 0,
    val subtasks: List<Subtask> = emptyList(),
) {
    fun state(today: LocalDate): TaskState = when {
        archived -> TaskState.Archive
        completedAt != null -> TaskState.Done
        deadline == null -> TaskState.Open
        deadline < today -> TaskState.Backlog
        else -> TaskState.Due
    }
}

/** Derived states (concept.md, State). Tabs: No deadline = Open, Due = Due + Backlog, Done, Shelved = Archive. */
enum class TaskState { Open, Due, Backlog, Done, Archive }

/** A subtask in a tree. [followsId] links it into a sequence after another subtask of the same task. */
data class Subtask(
    val id: Long,
    val title: String,
    val done: Boolean = false,
    val followsId: Long? = null,
)
