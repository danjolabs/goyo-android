package com.danjolabs.goyo.data.tasks

import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.snapshots.SnapshotStateList
import com.danjolabs.goyo.data.GoyoStore
import com.danjolabs.goyo.data.trash.restoreFrom
import com.danjolabs.goyo.data.trash.trashWithUndo
import com.danjolabs.goyo.lib.Id
import com.danjolabs.goyo.lib.Positions
import java.time.LocalDate
import java.time.LocalTime

/** Tasks with their subtasks. */
class TaskStore(internal val store: GoyoStore) {
    val items: SnapshotStateList<Task> = mutableStateListOf()

    /** Deleted tasks with their subtasks ([trashWithUndo]), kept until Delete forever or Empty trash. */
    val trash: SnapshotStateList<Task> = mutableStateListOf()

    fun get(id: Id): Task? = items.firstOrNull { it.id == id }

    /** After every task, live or in the trash (a restored task keeps its place). */
    private fun nextPosition(): String = Positions.after((items + trash).maxOfOrNull { it.position })

    /** A new task with no deadline in the default area, at the end of the custom order. */
    fun addFromText(title: String, note: String = ""): Task = add(title, note, deadline = null)

    /**
     * A new task with [deadline] (adding on Due passes today) in [areaId] (the area the list is
     * filtered to), or the default area when that is null or no longer exists.
     */
    fun add(title: String, note: String = "", deadline: LocalDate?, areaId: Id? = null): Task = Task(
        id = store.nextId(),
        title = title,
        note = note,
        areaId = areaId?.let(store.areas::get)?.id ?: store.areas.default.id,
        deadline = deadline,
        deadlineZone = deadline?.let { store.clock.zone.id },
        createdAt = store.moment(),
        position = nextPosition(),
    ).also { items.add(it) }

    fun remove(id: Id) {
        items.removeAll { it.id == id }
    }

    /** Moves the task to the trash and returns a function that puts it back (for the Undo toast). */
    fun delete(id: Id): () -> Unit = deleteAll(listOf(id))

    /** Moves all of [ids] with their subtasks to the trash (multi-select Delete) and returns one undo for the batch. */
    fun deleteAll(ids: Collection<Id>): () -> Unit =
        items.trashWithUndo(trash, store.deleteMoment(), Task::withDeletedAt) { it.id in ids }

    /** Trash → Restore. It keeps its place in the custom order. An area that is gone becomes the default. */
    fun restoreFromTrash(id: Id) {
        items.restoreFrom(trash, Task::withDeletedAt) { it.id == id }.forEach { t ->
            if (store.areas.get(t.areaId) == null) update(t.id) { it.copy(areaId = store.areas.default.id) }
        }
    }

    /** Trash → Delete forever. */
    fun purge(id: Id) {
        trash.removeAll { it.id == id }
    }

    /** Applies [change] to the task and returns an undo that puts the old version back. */
    fun update(id: Id, change: (Task) -> Task): () -> Unit {
        val i = items.indexOfFirst { it.id == id }
        if (i < 0) return {}
        val old = items[i]
        items[i] = change(old)
        return {
            val j = items.indexOfFirst { it.id == id }
            if (j >= 0) items[j] = old
        }
    }

    fun setCompleted(id: Id, completed: Boolean): () -> Unit =
        update(id) { it.copy(completedAt = if (completed) store.moment() else null, archivedAt = null) }

    fun archive(id: Id): () -> Unit = update(id) { it.copy(archivedAt = store.moment(), completedAt = null) }

    /** Takes the task off the shelf. The deadline is kept, so it may come back overdue. */
    fun restore(id: Id): () -> Unit = update(id) { it.copy(archivedAt = null) }

    /** Clearing the deadline clears the due time and the zone with it. */
    fun setDeadline(id: Id, deadline: LocalDate?): () -> Unit = update(id) {
        if (deadline == null) {
            it.copy(deadline = null, dueTime = null, deadlineZone = null)
        } else {
            it.copy(deadline = deadline, deadlineZone = it.deadlineZone ?: store.clock.zone.id)
        }
    }

    /** Sets the time on the deadline day the task is due by; null clears it. A task with no deadline keeps none. */
    fun setDueTime(id: Id, time: LocalTime?): () -> Unit =
        update(id) { t -> t.copy(dueTime = time.takeIf { t.deadline != null }) }

    /**
     * Saves the edit screen's title and note: the title trimmed, the note without trailing blank
     * lines. A blank title is not saved, as a task needs one.
     */
    fun edit(id: Id, title: String, note: String): () -> Unit =
        if (title.isBlank()) ({}) else update(id) { it.copy(title = title.trim(), note = note.trimEnd()) }

    /** Moves every task in area [from], in the trash too, to area [to]. */
    internal fun moveArea(from: Id, to: Id) {
        for (list in listOf(items, trash)) {
            list.indices.forEach { if (list[it].areaId == from) list[it] = list[it].copy(areaId = to) }
        }
    }

    fun setArea(id: Id, areaId: Id): () -> Unit = update(id) { it.copy(areaId = areaId) }

    /** Moves [id] to [targetId]'s place in the custom order: above it when moving up, below it when moving down. */
    fun reorder(id: Id, targetId: Id) {
        val ordered = items.sortedBy { it.position }
        val from = ordered.indexOfFirst { it.id == id }
        val to = ordered.indexOfFirst { it.id == targetId }
        if (from < 0 || to < 0 || from == to) return
        val others = ordered.filter { it.id != id }
        val position = Positions.at(others.map { it.position }, to)
        if (position != null) {
            update(id) { it.copy(position = position) }
        } else {
            // Neighbours share a position: give the whole list fresh ones in the new order.
            val next = others.toMutableList().apply { add(to, ordered[from]) }
            val fresh = next.map { it.id }.zip(Positions.sequence(next.size)).toMap()
            for (i in items.indices) items[i] = items[i].copy(position = fresh.getValue(items[i].id))
        }
    }

    fun setLayout(id: Id, layout: List<List<Id>>): () -> Unit = update(id) { it.withLayout(layout) }

    fun addSubtask(id: Id, title: String): Subtask =
        Subtask(store.nextId(), title, store.moment()).also { s -> update(id) { it.withSubtask(s) } }

    /**
     * Marks the subtask as done or not. In a sequence one step waits for the one before it, so completing one also
     * completes those before it, and undoing one also undoes those after it.
     */
    fun toggleSubtask(id: Id, subtaskId: Id): () -> Unit = update(id) { t ->
        if (t.subtaskById[subtaskId]?.done == true) {
            t.startingAt(subtaskId).fold(t) { task, sid -> task.updateSubtask(sid) { it.copy(doneAt = null) } }
        } else {
            val at = store.moment()
            t.upTo(subtaskId).fold(t) { task, sid ->
                task.updateSubtask(sid) { if (it.done) it else it.copy(doneAt = at) }
            }
        }
    }

    fun renameSubtask(id: Id, subtaskId: Id, title: String) {
        update(id) { t -> t.updateSubtask(subtaskId) { it.copy(title = title) } }
    }

    /** Deletes one subtask and returns its undo. The layout keeps its place, so it comes back where it was. */
    fun deleteSubtask(id: Id, subtaskId: Id): () -> Unit {
        val at = store.deleteMoment()
        update(id) { t -> t.updateSubtask(subtaskId) { it.copy(deletedAt = at) } }
        return { update(id) { t -> t.updateSubtask(subtaskId) { it.copy(deletedAt = null) } } }
    }
}
