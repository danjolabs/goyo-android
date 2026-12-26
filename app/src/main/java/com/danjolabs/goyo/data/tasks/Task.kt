@file:UseSerializers(LocalDateSerializer::class, LocalTimeSerializer::class, ZonedDateTimeSerializer::class)

package com.danjolabs.goyo.data.tasks

import com.danjolabs.goyo.lib.Id
import com.danjolabs.goyo.lib.LocalDateSerializer
import com.danjolabs.goyo.lib.LocalTimeSerializer
import com.danjolabs.goyo.lib.Positions
import com.danjolabs.goyo.lib.ZonedDateTimeSerializer
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZonedDateTime
import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers

/**
 * A root task: the tree that carries the area and the deadline. Its state is derived,
 * never stored; see [state].
 *
 * Subtasks are kept as data and structure apart, so editing a subtask and rearranging the tree change different
 * fields: [subtaskById] holds each subtask's content, and [layout] is the structure, as ids. Each of its entries is one
 * subtask (a list of one) or a sequence of 2+ subtasks whose members happen in order. Order is position. [tree] puts the two together.
 */
@Serializable
data class Task(
    val id: Id,
    val title: String,
    /** Plain text under the title. */
    val note: String = "",
    val areaId: Id,
    /** End of this day is the commitment. Null = no deadline. */
    val deadline: LocalDate? = null,
    /**
     * A time on the [deadline] day the task is due by ("Send invoice to Acme 17:00"). Null = any time that day.
     * Only meaningful with a deadline. Today draws a timed task on its hour line, the rest in its Due strip.
     */
    val dueTime: LocalTime? = null,
    /**
     * The time zone [deadline] and [dueTime] are in (an IANA id such as "Asia/Seoul"), set to the device's zone
     * when the deadline was first set. Null without a deadline. The app shows the wall-clock values as they are.
     */
    val deadlineZone: String? = null,
    val completedAt: ZonedDateTime? = null,
    /** When it was archived. Null = not archived. Never set together with [completedAt]. */
    val archivedAt: ZonedDateTime? = null,
    val createdAt: ZonedDateTime,
    /** Place in the custom order ([Positions]): a fractional index, so a move rewrites only this row. */
    val position: String = Positions.FIRST,
    /** Each subtask's content, by id, deleted ones too. */
    val subtaskById: Map<Id, Subtask> = emptyMap(),
    /** The structure, as subtask ids ([tree]). */
    val layout: List<List<Id>> = emptyList(),
    /** When it was put in the trash; null while it is live ([trashWithUndo]). */
    val deletedAt: ZonedDateTime? = null,
    /** The row this one is a copy of, when two devices changed the same text and both versions were kept. */
    val conflictOf: Id? = null,
) {
    val archived: Boolean get() = archivedAt != null

    /**
     * The structure with each id's subtask. It repairs what sync could leave behind: an id with no subtask is
     * skipped, an id is used once, and a subtask the layout doesn't name (added on another device) goes at the end.
     */
    val tree: List<List<Subtask>>
        get() {
            // Those deleted with the task share its moment and are still part of it.
            val shown = subtaskById.filterValues { it.deletedAt == null || it.deletedAt == deletedAt }
            val seen = HashSet<Id>()
            val placed = layout.map { g ->
                g.mapNotNull { id -> shown[id]?.takeIf { seen.add(id) } }
            }.filter { it.isNotEmpty() }
            return placed + shown.values.filter { it.id !in seen }.map { listOf(it) }
        }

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

    /** The task deleted at [at] with its subtasks, or, when null, restored with those that were deleted with it. */
    fun withDeletedAt(at: ZonedDateTime?): Task = copy(
        deletedAt = at,
        subtaskById = subtaskById.mapValues { (_, s) ->
            if (s.deletedAt == if (at == null) deletedAt else null) s.copy(deletedAt = at) else s
        },
    )

    /** A new structure (ids of this task's subtasks, from `Sequences` in feature/tasks). Unknown ids are dropped. */
    fun withLayout(layout: List<List<Id>>): Task =
        copy(layout = layout.map { g -> g.filter { it in subtaskById } }.filter { it.isNotEmpty() })

    /** [id] and the subtasks before it in its sequence. */
    fun upTo(id: Id): List<Id> {
        val group = tree.map { g -> g.map { it.id } }.firstOrNull { id in it } ?: return listOf(id)
        return group.take(group.indexOf(id) + 1)
    }

    /** [id] and the subtasks after it in its sequence. */
    fun startingAt(id: Id): List<Id> {
        val group = tree.map { g -> g.map { it.id } }.firstOrNull { id in it } ?: return listOf(id)
        return group.drop(group.indexOf(id))
    }

    /** Changes one subtask's content; the structure stays as it is. */
    fun updateSubtask(id: Id, change: (Subtask) -> Subtask): Task {
        val s = subtaskById[id] ?: return this
        return copy(subtaskById = subtaskById + (id to change(s)))
    }

    /** Adds [s] at the end of the tree, on its own. */
    fun withSubtask(s: Subtask): Task =
        copy(subtaskById = subtaskById + (s.id to s), layout = layout + listOf(listOf(s.id)))

    /** Replaces data and structure with [tree]. */
    fun withTree(tree: List<List<Subtask>>): Task =
        copy(subtaskById = tree.flatten().associateBy { it.id }, layout = tree.map { g -> g.map { it.id } })
}

/** Derived states. Done has no tab of its own: its tasks show in Open or Due, by their deadline. */
enum class TaskState { Open, Due, Backlog, Done, Archive }

/** A subtask: content, completion, and an optional planned duration. Subtasks have no subtasks. */
@Serializable
data class Subtask(
    val id: Id,
    val title: String,
    val createdAt: ZonedDateTime,
    /** When it was done; null while it isn't. */
    val doneAt: ZonedDateTime? = null,
    val durationMinutes: Int? = null,
    /** When it was deleted, by itself or with its task; null while it is live. */
    val deletedAt: ZonedDateTime? = null,
    /** The row this one is a copy of, when two devices changed the same text and both versions were kept. */
    val conflictOf: Id? = null,
) {
    val done: Boolean get() = doneAt != null
}
