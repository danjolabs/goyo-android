package com.danjolabs.goyo.data

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import com.danjolabs.goyo.ui.theme.PersonaColor
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.temporal.ChronoUnit

/**
 * Owned by the appointment branch. Categories, groups and appointments (spec §5), each list in its own order.
 * Keep [addFromText] and [remove]: the inbox's Move to → Appointment uses them.
 */
class AppointmentStore(private val store: GoyoStore) {
    val categories: SnapshotStateList<AppointmentCategory> = mutableStateListOf()
    val groups: SnapshotStateList<AppointmentGroup> = mutableStateListOf()
    val items: SnapshotStateList<Appointment> = mutableStateListOf()

    /** The group page's view, remembered for every group (spec §5.4: per device; in memory in this prototype). */
    var view by mutableStateOf(GroupView.Summary)

    fun category(id: Long): AppointmentCategory? = categories.firstOrNull { it.id == id }
    fun group(id: Long): AppointmentGroup? = groups.firstOrNull { it.id == id }
    fun get(id: Long): Appointment? = items.firstOrNull { it.id == id }

    fun groupsIn(categoryId: Long): List<AppointmentGroup> = groups.filter { it.categoryId == categoryId }

    /** The group's visits split into upcoming and past at the store's now. */
    fun visits(groupId: Long): GroupVisits = GroupVisits.of(items.filter { it.groupId == groupId }, store.now())

    fun addCategory(name: String, personaId: Long): AppointmentCategory =
        AppointmentCategory(store.nextId(), name, personaId).also { categories.add(it) }

    fun setCategoryPersona(id: Long, personaId: Long) {
        val i = categories.indexOfFirst { it.id == id }
        if (i >= 0) categories[i] = categories[i].copy(personaId = personaId)
    }

    /**
     * Deletes the category if it has no groups (spec §5.4) and returns the undo; null when it still has groups.
     */
    fun deleteCategory(id: Long): (() -> Unit)? {
        if (groups.any { it.categoryId == id }) return null
        return categories.removeAllWithUndo { it.id == id }
    }

    /** A new group at the end of [categoryId]'s groups. */
    fun addGroup(categoryId: Long, title: String): AppointmentGroup =
        AppointmentGroup(store.nextId(), title, categoryId).also { groups.add(it) }

    fun updateGroup(id: Long, title: String, categoryId: Long) {
        val i = groups.indexOfFirst { it.id == id }
        if (i >= 0) groups[i] = groups[i].copy(title = title, categoryId = categoryId)
    }

    /** Deletes the group with its appointments and returns one undo for both (spec §5.4). */
    fun deleteGroup(id: Long): () -> Unit {
        val undoGroup = groups.removeAllWithUndo { it.id == id }
        val undoItems = items.removeAllWithUndo { it.groupId == id }
        return { undoGroup(); undoItems() }
    }

    /** A new visit. An [end] that isn't after the start (or comes without a [time]) is dropped. */
    fun addVisit(
        groupId: Long,
        date: LocalDate,
        time: LocalTime? = null,
        note: String = "",
        end: LocalDateTime? = null,
    ): Appointment = Appointment(store.nextId(), groupId, date, time, note, end).withValidEnd().also { items.add(it) }

    /** Saves [a] over the visit with its id; an invalid end is dropped, as in [addVisit]. */
    fun updateVisit(a: Appointment) {
        val i = items.indexOfFirst { it.id == a.id }
        if (i >= 0) items[i] = a.withValidEnd()
    }

    /** Removes the appointment and returns the undo. */
    fun deleteVisit(id: Long): () -> Unit = items.removeAllWithUndo { it.id == id }

    /**
     * Inbox Move to → Appointment, with defaults: the spec asks for a group and a date at triage (§4), which isn't
     * designed yet. The item becomes a new group named after it, with nothing scheduled, in the "Unsorted"
     * category (made on first use, owned by the default persona). The body is not kept.
     */
    fun addFromText(title: String, @Suppress("UNUSED_PARAMETER") body: String): AppointmentGroup {
        val unsorted = categories.firstOrNull { it.name == UNSORTED }
            ?: addCategory(UNSORTED, store.tasks.personas.firstOrNull { it.isDefault }?.id ?: 0L)
        return addGroup(unsorted.id, title)
    }

    /** Removes a group made by [addFromText] (the Move to undo), and its category if that is now an empty Unsorted. */
    fun remove(groupId: Long) {
        val g = group(groupId) ?: return
        groups.removeAll { it.id == groupId }
        items.removeAll { it.groupId == groupId }
        val cat = category(g.categoryId)
        if (cat?.name == UNSORTED && groups.none { it.categoryId == cat.id }) categories.remove(cat)
    }

    /**
     * The canvas samples (`VGROUPS`, web-canvas.html row 05). Dates are the canvas's, shifted by however far
     * today is from the canvas today (Thu 3 Dec 2026), so "3 weeks ago" and "in 12 days" read the same any day.
     * A trimmed set: 병원 (치과, 안과, 피부과) and 미용 (머리 only); the canvas's 검진 and 네일 are left out.
     * 병원's groups have at most one past and one upcoming visit, one group per case: 치과 has a last and a next,
     * 안과 only a last, 피부과 only a next. 머리 keeps its full history, for the group's Timeline view.
     * Adds the canvas's Health persona (green), which owns 병원; 미용 belongs to Personal. The canvas has no end
     * times; the timed visits get plausible ones on their own day (scaling an hour, a first dermatology visit
     * 45 minutes, a cut an hour).
     */
    internal fun seed() {
        val personas = store.tasks.personas
        val health = personas.firstOrNull { it.name == "Health" }
            ?: Persona(4, "Health", PersonaColor.Green).also { personas.add(it) }
        val personal = personas.firstOrNull { it.name == "Personal" } ?: store.tasks.defaultPersona
        val shift = ChronoUnit.DAYS.between(CANVAS_TODAY, store.today())
        fun d(y: Int, m: Int, day: Int): LocalDate = LocalDate.of(y, m, day).plusDays(shift)

        categories.addAll(
            listOf(
                AppointmentCategory(301, "병원", health.id),
                AppointmentCategory(303, "미용", personal.id),
            ),
        )
        groups.addAll(
            listOf(
                AppointmentGroup(311, "치과 - AAA 치과", 301),
                AppointmentGroup(312, "안과 - BBB 안과", 301),
                AppointmentGroup(313, "피부과 - DDD 피부과", 301),
                AppointmentGroup(315, "머리 - CCC 헤어", 303),
            ),
        )
        var id = 330L
        fun a(group: Long, date: LocalDate, note: String, time: LocalTime? = null, end: LocalTime? = null) =
            Appointment(++id, group, date, time, note, end?.let(date::atTime))
        items.addAll(
            listOf(
                a(311, d(2026, 11, 12), "Filling, lower left"),
                a(311, d(2026, 12, 15), "Scaling. Bring the insurance card.", LocalTime.of(15, 0), LocalTime.of(16, 0)),
                a(312, d(2026, 6, 4), "New glasses prescription"),
                a(
                    313, d(2026, 12, 11), "First visit. Ask about the rash on the arm.",
                    LocalTime.of(10, 30), LocalTime.of(11, 15),
                ),
                a(315, d(2026, 9, 17), "Cut and perm"),
                a(315, d(2026, 10, 29), "Cut, a bit shorter at the back"),
                a(315, d(2026, 12, 12), "Cut", LocalTime.of(11, 0), LocalTime.of(12, 0)),
            ),
        )
    }

    companion object {
        const val UNSORTED = "Unsorted"
        private val CANVAS_TODAY: LocalDate = LocalDate.of(2026, 12, 3)
    }
}
