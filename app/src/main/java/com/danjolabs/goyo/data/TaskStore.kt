package com.danjolabs.goyo.data

import com.danjolabs.goyo.data.model.Id
import com.danjolabs.goyo.data.model.Ids
import com.danjolabs.goyo.data.model.Persona
import com.danjolabs.goyo.data.model.Positions
import com.danjolabs.goyo.data.model.Subtask
import com.danjolabs.goyo.data.model.Task
import com.danjolabs.goyo.data.model.sampleId
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.snapshots.SnapshotStateList
import com.danjolabs.goyo.ui.theme.PersonaColor
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZonedDateTime

/** Owned by the tasks branch. Keep [addFromText] and [remove]: the inbox's Move to uses them. */
class TaskStore(private val store: GoyoStore) {
    val personas: SnapshotStateList<Persona> = mutableStateListOf()
    val items: SnapshotStateList<Task> = mutableStateListOf()

    /** Deleted tasks with their subtasks ([trashWithUndo]), kept until Delete forever or Empty trash. */
    val trash: SnapshotStateList<Task> = mutableStateListOf()

    fun persona(id: Id): Persona? = personas.firstOrNull { it.id == id }
    val defaultPersona: Persona get() = personas.first { it.id == store.settings.defaultPersonaId }

    fun isDefault(p: Persona): Boolean = p.id == store.settings.defaultPersonaId

    fun get(id: Id): Task? = items.firstOrNull { it.id == id }

    /** After every task, live or in the trash (a restored task keeps its place). */
    private fun nextPosition(): String = Positions.after((items + trash).maxOfOrNull { it.position })

    /** A new task with no deadline in the default persona, at the end of the custom order. */
    fun addFromText(title: String, description: String = ""): Task = add(title, description, deadline = null)

    /**
     * A new task with [deadline] (Due's "Add task due today" passes today) in [personaId] (the persona the list is
     * filtered to), or the default persona when that is null or no longer exists.
     */
    fun add(title: String, description: String = "", deadline: LocalDate?, personaId: Id? = null): Task =
        Task(
            id = store.nextId(),
            title = title,
            description = description,
            personaId = personaId?.let(::persona)?.id ?: defaultPersona.id,
            deadline = deadline,
            zone = store.clock.zone.id,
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
        items.trashWithUndo(trash, store.deleteMoment(), { t, at -> t.copy(deletedAt = at) }) { it.id in ids }

    /** Trash → Restore. It keeps its place in the custom order. A persona that is gone becomes the default. */
    fun restoreFromTrash(id: Id) {
        items.restoreFrom(trash, { t, at -> t.copy(deletedAt = at) }) { it.id == id }.forEach { t ->
            if (persona(t.personaId) == null) update(t.id) { it.copy(personaId = defaultPersona.id) }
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

    /** Clearing the deadline clears the due time with it. */
    fun setDeadline(id: Id, deadline: LocalDate?): () -> Unit =
        update(id) { it.copy(deadline = deadline, dueTime = it.dueTime.takeIf { deadline != null }) }

    /** Sets the time on the deadline day the task is due by; null clears it. A task with no deadline keeps none. */
    fun setDueTime(id: Id, time: LocalTime?): () -> Unit =
        update(id) { t -> t.copy(dueTime = time.takeIf { t.deadline != null }) }

    /**
     * Saves the edit screen's title and description: the title trimmed, the description without trailing blank
     * lines. A blank title is not saved, as a task needs one.
     */
    fun edit(id: Id, title: String, description: String): () -> Unit =
        if (title.isBlank()) ({}) else update(id) { it.copy(title = title.trim(), description = description.trimEnd()) }

    fun setPersona(id: Id, personaId: Id): () -> Unit = update(id) { it.copy(personaId = personaId) }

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
        Subtask(store.nextId(), title).also { s -> update(id) { it.withSubtask(s) } }

    fun toggleSubtask(id: Id, subtaskId: Id): () -> Unit =
        update(id) { t -> t.updateSubtask(subtaskId) { it.copy(done = !it.done) } }

    fun renameSubtask(id: Id, subtaskId: Id, title: String) {
        update(id) { t -> t.updateSubtask(subtaskId) { it.copy(title = title) } }
    }

    /**
     * Adds the default persona if there is none: the app needs exactly one ([defaultPersona], task adds, Move to).
     * An existing persona is promoted first; otherwise a new one is made like the samples' default.
     */
    internal fun ensureDefaultPersona() {
        if (personas.any(::isDefault)) return
        val p = personas.firstOrNull()
            ?: Persona(Ids.DEFAULT_PERSONA, DEFAULT_PERSONA_NAME, DEFAULT_PERSONA_COLOR).also { personas.add(it) }
        store.settings = store.settings.copy(defaultPersonaId = p.id)
    }

    /** The canvas's task samples (web-canvas.html, `03-mobile-*`), relative to the store's today. */
    internal fun seed() {
        personas.addAll(
            listOf(
                Persona(sampleId(1), DEFAULT_PERSONA_NAME, DEFAULT_PERSONA_COLOR),
                Persona(sampleId(2), "Work", PersonaColor.Gray),
                Persona(sampleId(3), "Family", PersonaColor.Brown),
            ),
        )
        val now = store.now()
        val today = store.today()
        var sub = 5000L
        fun s(title: String, done: Boolean = false, minutes: Int? = null) = Subtask(sampleId(sub++), title, done, minutes)

        /** Single subtasks; the first [done] are complete. */
        fun steps(done: Int, vararg titles: String) = titles.mapIndexed { i, t -> listOf(s(t, i < done)) }
        fun at(day: LocalDate, h: Int, m: Int): ZonedDateTime = store.moment(day.atTime(h, m))
        val created = { days: Long -> store.moment(now.minusDays(days)) }
        val P = sampleId(1)
        val W = sampleId(2)
        val F = sampleId(3)
        val positions = Positions.sequence(100).iterator()
        fun t(
            id: Int, title: String, persona: Id, deadline: LocalDate? = null, tree: List<List<Subtask>> = emptyList(),
            completedAt: ZonedDateTime? = null, archivedAt: ZonedDateTime? = null, createdDaysAgo: Long = 10,
            dueTime: LocalTime? = null, description: String = "",
        ) = Task(
            sampleId(id), title, description = description, personaId = persona, deadline = deadline, dueTime = dueTime, completedAt = completedAt, archivedAt = archivedAt,
            zone = store.clock.zone.id, createdAt = created(createdDaysAgo), position = positions.next(),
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
                    description = "The old one runs out in March.\nBring the old one along to the visit.",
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
        /** The samples' default persona, also the one an empty store starts with. */
        const val DEFAULT_PERSONA_NAME = "Personal"
        val DEFAULT_PERSONA_COLOR = PersonaColor.Blue
    }
}
