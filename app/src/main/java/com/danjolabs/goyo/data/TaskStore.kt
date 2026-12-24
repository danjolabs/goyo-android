package com.danjolabs.goyo.data

import com.danjolabs.goyo.data.model.Id
import com.danjolabs.goyo.data.model.Ids
import com.danjolabs.goyo.data.model.Area
import com.danjolabs.goyo.data.model.Positions
import com.danjolabs.goyo.data.model.Subtask
import com.danjolabs.goyo.data.model.Task
import com.danjolabs.goyo.data.model.sampleId
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.snapshots.SnapshotStateList
import com.danjolabs.goyo.ui.theme.AreaColor
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZonedDateTime

/** Owned by the tasks branch. Keep [addFromText] and [remove]: the inbox's Move to uses them. */
class TaskStore(private val store: GoyoStore) {
    /** In position order. */
    val areas: SnapshotStateList<Area> = mutableStateListOf()

    /** Deleted areas, kept so that other devices can be told. They aren't in the Trash screen. */
    val trashedAreas: SnapshotStateList<Area> = mutableStateListOf()
    val items: SnapshotStateList<Task> = mutableStateListOf()

    /** Deleted tasks with their subtasks ([trashWithUndo]), kept until Delete forever or Empty trash. */
    val trash: SnapshotStateList<Task> = mutableStateListOf()

    fun area(id: Id): Area? = areas.firstOrNull { it.id == id }
    val defaultArea: Area get() = areas.first { it.id == store.settings.defaultAreaId }

    fun isDefault(p: Area): Boolean = p.id == store.settings.defaultAreaId

    /** A new area goes last, in a colour no other has while there is one. */
    fun addArea(name: String): Area {
        val free = AreaColor.Choices.firstOrNull { c -> areas.none { it.color == c } }
        val color = free ?: AreaColor.Choices[areas.size % AreaColor.Choices.size]
        return Area(store.nextId(), name, color, store.moment(), Positions.after(areas.lastOrNull()?.position)).also { areas.add(it) }
    }

    /** Saves an area's name and colour; a blank name leaves the old one. */
    fun editArea(id: Id, name: String, color: AreaColor) {
        val i = areas.indexOfFirst { it.id == id }
        if (i >= 0) areas[i] = areas[i].copy(name = name.trim().ifEmpty { areas[i].name }, color = color)
    }

    /** New tasks go to [id] from now on. Returns the undo. */
    fun setDefaultArea(id: Id): () -> Unit {
        val before = store.settings.defaultAreaId
        if (area(id) != null) store.settings = store.settings.copy(defaultAreaId = id)
        return { if (area(before) != null) store.settings = store.settings.copy(defaultAreaId = before) }
    }

    /** Moves [id] to [targetId]'s place. */
    fun reorderArea(id: Id, targetId: Id) {
        areas.moveTo(areas.toList(), id, targetId, { it.id }, { it.position }) { a, p -> a.copy(position = p) }
        sortAreas()
    }

    internal fun sortAreas() {
        val sorted = areas.sortedBy { it.position }
        if (sorted != areas.toList()) { areas.clear(); areas.addAll(sorted) }
    }

    /** Deletes an area, with no way back in the app; its tasks and appointment categories, in the trash too, move to the default area. */
    fun deleteArea(id: Id) {
        if (id == defaultArea.id) return
        if (store.areaFilter == id) store.areaFilter = null
        for (list in listOf(items, trash)) {
            list.indices.forEach { if (list[it].areaId == id) list[it] = list[it].copy(areaId = defaultArea.id) }
        }
        store.appointments.moveArea(from = id, to = defaultArea.id)
        areas.trashWithUndo(trashedAreas, store.deleteMoment(), { a, at -> a.copy(deletedAt = at) }) { it.id == id }
    }

    fun get(id: Id): Task? = items.firstOrNull { it.id == id }

    /** After every task, live or in the trash (a restored task keeps its place). */
    private fun nextPosition(): String = Positions.after((items + trash).maxOfOrNull { it.position })

    /** A new task with no deadline in the default area, at the end of the custom order. */
    fun addFromText(title: String, note: String = ""): Task = add(title, note, deadline = null)

    /**
     * A new task with [deadline] (Due's "Add task due today" passes today) in [areaId] (the area the list is
     * filtered to), or the default area when that is null or no longer exists.
     */
    fun add(title: String, note: String = "", deadline: LocalDate?, areaId: Id? = null): Task =
        Task(
            id = store.nextId(),
            title = title,
            note = note,
            areaId = areaId?.let(::area)?.id ?: defaultArea.id,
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
            if (area(t.areaId) == null) update(t.id) { it.copy(areaId = defaultArea.id) }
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
    fun setDeadline(id: Id, deadline: LocalDate?): () -> Unit =
        update(id) {
            if (deadline == null) it.copy(deadline = null, dueTime = null, deadlineZone = null)
            else it.copy(deadline = deadline, deadlineZone = it.deadlineZone ?: store.clock.zone.id)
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

    fun toggleSubtask(id: Id, subtaskId: Id): () -> Unit =
        update(id) { t -> t.updateSubtask(subtaskId) { it.copy(doneAt = if (it.done) null else store.moment()) } }

    fun renameSubtask(id: Id, subtaskId: Id, title: String) {
        update(id) { t -> t.updateSubtask(subtaskId) { it.copy(title = title) } }
    }

    /**
     * Adds the default area if there is none: the app needs exactly one ([defaultArea], task adds, Move to).
     * An existing area is promoted first; otherwise a new one is made like the samples' default.
     */
    internal fun ensureDefaultArea() {
        if (areas.any(::isDefault)) return
        val p = areas.firstOrNull()
            ?: Area(Ids.DEFAULT_AREA, DEFAULT_AREA_NAME, DEFAULT_AREA_COLOR, store.moment()).also { areas.add(it) }
        store.settings = store.settings.copy(defaultAreaId = p.id)
    }

    /** The canvas's task samples (web-canvas.html, `03-mobile-*`), relative to the store's today. */
    internal fun seed() {
        val made = store.moment()
        areas.addAll(
            listOf(
                Area(sampleId(1), DEFAULT_AREA_NAME, DEFAULT_AREA_COLOR, made, "1"),
                Area(sampleId(2), "Work", AreaColor.Gray, made, "2"),
                Area(sampleId(3), "Family", AreaColor.Brown, made, "3"),
            ),
        )
        val now = store.now()
        val today = store.today()
        var sub = 5000L
        fun s(title: String, done: Boolean = false, minutes: Int? = null) =
            Subtask(sampleId(sub++), title, made, doneAt = made.takeIf { done }, durationMinutes = minutes)

        /** Single subtasks; the first [done] are complete. */
        fun steps(done: Int, vararg titles: String) = titles.mapIndexed { i, t -> listOf(s(t, i < done)) }
        fun at(day: LocalDate, h: Int, m: Int): ZonedDateTime = store.moment(day.atTime(h, m))
        val created = { days: Long -> store.moment(now.minusDays(days)) }
        val P = sampleId(1)
        val W = sampleId(2)
        val F = sampleId(3)
        val positions = Positions.sequence(100).iterator()
        fun t(
            id: Int, title: String, area: Id, deadline: LocalDate? = null, tree: List<List<Subtask>> = emptyList(),
            completedAt: ZonedDateTime? = null, archivedAt: ZonedDateTime? = null, createdDaysAgo: Long = 10,
            dueTime: LocalTime? = null, note: String = "",
        ) = Task(
            sampleId(id), title, note = note, areaId = area, deadline = deadline, dueTime = dueTime, completedAt = completedAt, archivedAt = archivedAt,
            deadlineZone = deadline?.let { store.clock.zone.id }, createdAt = created(createdDaysAgo), position = positions.next(),
        ).withTree(tree)

        items.addAll(
            listOf(
                // Open
                t(101, "Fix the bike's back brake", P, createdDaysAgo = 12),
                t(
                    102, "Set up the new NAS", P, createdDaysAgo = 9,
                    tree = steps(1, "Unbox and mount the drives", "Install the OS", "Create the shares", "Move the photo backup", "Set up remote access", "Schedule a nightly check"),
                ),
                t(103, "Plan Minji's birthday", F, createdDaysAgo = 6, tree = steps(0, "Pick a date", "Book the restaurant", "Order the cake", "Invite friends")),
                t(104, "Clean up the shared drive", W, createdDaysAgo = 20, tree = steps(2, "Archive 2024 projects", "Delete duplicates", "Fix folder names")),
                t(105, "Reorganise the photo library", P, createdDaysAgo = 2),
                // Due: overdue
                t(111, "Return the library books", P, deadline = today.minusDays(3), createdDaysAgo = 21),
                t(112, "Submit the expense report", W, deadline = today.minusDays(1), createdDaysAgo = 8, tree = steps(1, "Collect the receipts", "Fill in the form")),
                // Due: today, tomorrow, later
                t(113, "Send invoice to Acme", W, deadline = today, dueTime = LocalTime.of(17, 0), createdDaysAgo = 4),
                t(114, "Quarterly report draft", W, deadline = today, createdDaysAgo = 15, tree = steps(1, "Pull the numbers", "Write the summary", "Make the charts", "Send for review")),
                t(115, "Book the car service", P, deadline = today.plusDays(1), createdDaysAgo = 30),
                t(
                    116, "Renew passport", P, deadline = today.plusDays(8), createdDaysAgo = 10,
                    note = "The old one runs out in March.\nBring the old one along to the visit.",
                    tree = listOf(
                        listOf(s("Take a passport photo", true)),
                        listOf(s("Fill in the online form", true)),
                        listOf(s("Pay the fee", minutes = 10), s("Book a visit at the district office", minutes = 15), s("Pick up the passport", minutes = 30)),
                    ),
                ),
                t(
                    117, "Write the onboarding guide", W, deadline = today.plusDays(15), createdDaysAgo = 14,
                    tree = listOf(
                        listOf(s("Collect questions from new hires", true)),
                        listOf(s("Outline the sections", true)),
                        listOf(s("Draft the setup chapter"), s("Draft the tools chapter"), s("Review with Jisoo")),
                        listOf(s("Take screenshots")),
                        listOf(s("Publish to the wiki")),
                    ),
                ),
                // Tomorrow on Today (`01-mobile-week-month-c`): one at a time, one any time that day.
                t(118, "Call the bank", P, deadline = today.plusDays(1), dueTime = LocalTime.of(11, 0), createdDaysAgo = 5),
                t(119, "Pick up dry cleaning", F, deadline = today.plusDays(1), createdDaysAgo = 2),
                // Done. Buy bus card was due today, so Today shows it struck through (`01-mobile-home-a`).
                t(121, "Buy bus card", P, deadline = today, completedAt = at(today, 10, 42), createdDaysAgo = 3),
                t(122, "Pay the electricity bill", P, deadline = today.minusDays(1), completedAt = at(today.minusDays(1), 21, 5), createdDaysAgo = 7),
                t(
                    123, "Prepare the sprint demo", W, deadline = today.minusDays(1), completedAt = at(today.minusDays(1), 16, 30), createdDaysAgo = 9,
                    tree = steps(4, "Pick the stories", "Record the clips", "Write the script", "Dry run"),
                ),
                t(124, "Send the wedding RSVP", F, completedAt = at(today.minusDays(3), 9, 12), createdDaysAgo = 25),
                // Archived. Kitchen renovation quotes keeps a past deadline, so Restore brings it back overdue.
                t(
                    131, "Kitchen renovation quotes", F, deadline = today.minusDays(5), archivedAt = at(today.minusDays(12), 20, 0), createdDaysAgo = 40,
                    tree = steps(1, "List what to change", "Ask three companies", "Compare the quotes", "Check the budget", "Decide"),
                ),
                t(
                    132, "Redesign the portfolio site", W, archivedAt = at(today.minusDays(30), 18, 0), createdDaysAgo = 60,
                    tree = steps(2, "Collect references", "Pick a template", "Write the about page", "Update the case studies", "Take new photos", "Set up the domain", "Launch"),
                ),
                t(
                    133, "Learn Japanese", P, archivedAt = at(today.minusDays(52), 9, 0), createdDaysAgo = 120,
                    tree = steps(4, *Array(20) { "Lesson ${it + 1}" }),
                ),
            ),
        )
    }

    companion object {
        /** The samples' default area, also the one an empty store starts with. */
        const val DEFAULT_AREA_NAME = "Personal"
        val DEFAULT_AREA_COLOR = AreaColor.Blue
    }
}
