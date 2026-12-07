package com.danjolabs.goyo.data

import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.snapshots.SnapshotStateList
import com.danjolabs.goyo.ui.theme.PersonaColor
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/** Owned by the tasks branch. Keep [addFromText] and [remove]: the inbox's Move to uses them. */
class TaskStore(private val store: GoyoStore) {
    val personas: SnapshotStateList<Persona> = mutableStateListOf()
    val items: SnapshotStateList<Task> = mutableStateListOf()

    fun persona(id: Long): Persona? = personas.firstOrNull { it.id == id }
    val defaultPersona: Persona get() = personas.first { it.isDefault }

    fun get(id: Long): Task? = items.firstOrNull { it.id == id }

    private fun nextOrder(): Int = (items.maxOfOrNull { it.order } ?: 0) + 1

    /** A new task with no deadline in the default persona, at the end of the custom order. */
    fun addFromText(title: String, note: String = ""): Task = add(title, note, deadline = null)

    /**
     * A new task with [deadline] (Due's "Add task due today" passes today) in [personaId] (the persona the list is
     * filtered to), or the default persona when that is null or no longer exists.
     */
    fun add(title: String, note: String = "", deadline: LocalDate?, personaId: Long? = null): Task =
        Task(
            id = store.nextId(),
            title = title,
            note = note,
            personaId = personaId?.let(::persona)?.id ?: defaultPersona.id,
            deadline = deadline,
            createdAt = store.now(),
            order = nextOrder(),
        ).also { items.add(it) }

    fun remove(id: Long) {
        items.removeAll { it.id == id }
    }

    /** Removes the task and returns a function that puts it back (for the Undo toast). */
    fun delete(id: Long): () -> Unit {
        val i = items.indexOfFirst { it.id == id }
        if (i < 0) return {}
        val removed = items.removeAt(i)
        return { items.add(i.coerceAtMost(items.size), removed) }
    }

    /** Removes all of [ids] with their subtasks (multi-select Delete) and returns one undo for the batch. */
    fun deleteAll(ids: Collection<Long>): () -> Unit = items.removeAllWithUndo { it.id in ids }

    /** Applies [change] to the task and returns an undo that puts the old version back. */
    fun update(id: Long, change: (Task) -> Task): () -> Unit {
        val i = items.indexOfFirst { it.id == id }
        if (i < 0) return {}
        val old = items[i]
        items[i] = change(old)
        return {
            val j = items.indexOfFirst { it.id == id }
            if (j >= 0) items[j] = old
        }
    }

    fun setCompleted(id: Long, completed: Boolean): () -> Unit =
        update(id) { it.copy(completedAt = if (completed) store.now() else null, archivedAt = null) }

    fun archive(id: Long): () -> Unit = update(id) { it.copy(archivedAt = store.now(), completedAt = null) }

    /** Takes the task off the shelf. The deadline is kept, so it may come back overdue. */
    fun restore(id: Long): () -> Unit = update(id) { it.copy(archivedAt = null) }

    /** Clearing the deadline clears the due time with it. */
    fun setDeadline(id: Long, deadline: LocalDate?): () -> Unit =
        update(id) { it.copy(deadline = deadline, dueTime = it.dueTime.takeIf { deadline != null }) }

    /** Sets the time on the deadline day the task is due by; null clears it. A task with no deadline keeps none. */
    fun setDueTime(id: Long, time: LocalTime?): () -> Unit =
        update(id) { t -> t.copy(dueTime = time.takeIf { t.deadline != null }) }

    fun setPersona(id: Long, personaId: Long): () -> Unit = update(id) { it.copy(personaId = personaId) }

    /** Moves [id] to [targetId]'s place in the custom order: above it when moving up, below it when moving down. */
    fun reorder(id: Long, targetId: Long) {
        val ordered = items.sortedBy { it.order }.map { it.id }
        val from = ordered.indexOf(id)
        val to = ordered.indexOf(targetId)
        if (from < 0 || to < 0 || from == to) return
        val next = ordered.toMutableList().apply { add(to, removeAt(from)) }
        val rank = next.withIndex().associate { (i, v) -> v to i + 1 }
        for (i in items.indices) {
            val t = items[i]
            val r = rank.getValue(t.id)
            if (t.order != r) items[i] = t.copy(order = r)
        }
    }

    fun setLayout(id: Long, layout: List<List<Long>>): () -> Unit = update(id) { it.withLayout(layout) }

    fun addSubtask(id: Long, title: String): Subtask =
        Subtask(store.nextId(), title).also { s -> update(id) { it.copy(tree = it.tree + listOf(listOf(s))) } }

    fun toggleSubtask(id: Long, subtaskId: Long): () -> Unit =
        update(id) { t -> t.updateSubtask(subtaskId) { it.copy(done = !it.done) } }

    fun renameSubtask(id: Long, subtaskId: Long, title: String) {
        update(id) { t -> t.updateSubtask(subtaskId) { it.copy(title = title) } }
    }

    /**
     * Adds the default persona if there is none: the app needs exactly one ([defaultPersona], task adds, Move to).
     * An existing persona is promoted first; otherwise a new one is made like the samples' default.
     */
    internal fun ensureDefaultPersona() {
        if (personas.any { it.isDefault }) return
        if (personas.isNotEmpty()) personas[0] = personas[0].copy(isDefault = true)
        else personas.add(Persona(store.nextId(), DEFAULT_PERSONA_NAME, DEFAULT_PERSONA_COLOR, isDefault = true))
    }

    /** The canvas's task samples (web-canvas.html, `03-mobile-*`), relative to the store's today. */
    internal fun seed() {
        personas.addAll(
            listOf(
                Persona(1, DEFAULT_PERSONA_NAME, DEFAULT_PERSONA_COLOR, isDefault = true),
                Persona(2, "Work", PersonaColor.Gray),
                Persona(3, "Family", PersonaColor.Brown),
            ),
        )
        val now = store.now()
        val today = store.today()
        var sub = 5000L
        fun s(title: String, done: Boolean = false, minutes: Int? = null) = Subtask(sub++, title, done, minutes)

        /** Single subtasks; the first [done] are complete. */
        fun steps(done: Int, vararg titles: String) = titles.mapIndexed { i, t -> listOf(s(t, i < done)) }
        fun at(day: LocalDate, h: Int, m: Int): LocalDateTime = day.atTime(h, m)
        val created = { days: Long -> now.minusDays(days) }
        val P = 1L
        val W = 2L
        val F = 3L
        var order = 0
        fun t(
            id: Long, title: String, persona: Long, deadline: LocalDate? = null, tree: List<List<Subtask>> = emptyList(),
            completedAt: LocalDateTime? = null, archivedAt: LocalDateTime? = null, createdDaysAgo: Long = 10,
            dueTime: LocalTime? = null,
        ) = Task(
            id, title, personaId = persona, deadline = deadline, dueTime = dueTime, completedAt = completedAt, archivedAt = archivedAt,
            createdAt = created(createdDaysAgo), order = ++order, tree = tree,
        )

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
                    131, "Kitchen renovation quotes", F, deadline = today.minusDays(5), archivedAt = at(LocalDate.of(today.year, 11, 21), 20, 0), createdDaysAgo = 40,
                    tree = steps(1, "List what to change", "Ask three companies", "Compare the quotes", "Check the budget", "Decide"),
                ),
                t(
                    132, "Redesign the portfolio site", W, archivedAt = at(LocalDate.of(today.year, 11, 3), 18, 0), createdDaysAgo = 60,
                    tree = steps(2, "Collect references", "Pick a template", "Write the about page", "Update the case studies", "Take new photos", "Set up the domain", "Launch"),
                ),
                t(
                    133, "Learn Japanese", P, archivedAt = at(LocalDate.of(today.year, 10, 12), 9, 0), createdDaysAgo = 120,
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
