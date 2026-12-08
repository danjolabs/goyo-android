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
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit

/**
 * Owned by the appointment branch. Categories, groups and appointments (spec §5), each list in its own order.
 * Keep [addFromText] and [remove]: the inbox's Move to → Appointment uses them.
 */
class AppointmentStore(private val store: GoyoStore) {
    val categories: SnapshotStateList<AppointmentCategory> = mutableStateListOf()
    val groups: SnapshotStateList<AppointmentGroup> = mutableStateListOf()
    val items: SnapshotStateList<Appointment> = mutableStateListOf()

    /** Deleted categories, groups and visits ([trashWithUndo]), kept until Delete forever or Empty trash. */
    val trashedCategories: SnapshotStateList<AppointmentCategory> = mutableStateListOf()
    val trashedGroups: SnapshotStateList<AppointmentGroup> = mutableStateListOf()
    val trashedItems: SnapshotStateList<Appointment> = mutableStateListOf()

    /** The group page's view, remembered for every group (spec §5.4: per device, saved by [DevicePrefs]). */
    var view by mutableStateOf(GroupView.Summary)

    fun category(id: Id): AppointmentCategory? = categories.firstOrNull { it.id == id }
    fun group(id: Id): AppointmentGroup? = groups.firstOrNull { it.id == id }
    fun get(id: Id): Appointment? = items.firstOrNull { it.id == id }

    fun groupsIn(categoryId: Id): List<AppointmentGroup> = groups.filter { it.categoryId == categoryId }

    /** The group's visits split into upcoming and past at the store's now. */
    fun visits(groupId: Id): GroupVisits = GroupVisits.of(items.filter { it.groupId == groupId }, store.now())

    fun addCategory(name: String, personaId: Id): AppointmentCategory =
        AppointmentCategory(store.nextId(), name, personaId, Positions.after(categories.lastOrNull()?.position))
            .also { categories.add(it) }

    /** The position after every group in [categoryId]. */
    private fun lastIn(categoryId: Id): String = Positions.after(groupsIn(categoryId).lastOrNull()?.position)

    fun setCategoryPersona(id: Id, personaId: Id) {
        val i = categories.indexOfFirst { it.id == id }
        if (i >= 0) categories[i] = categories[i].copy(personaId = personaId)
    }

    /**
     * Deletes the category if it has no groups (spec §5.4) and returns the undo; null when it still has groups.
     */
    fun deleteCategory(id: Id): (() -> Unit)? {
        if (groups.any { it.categoryId == id }) return null
        return categories.trashWithUndo(trashedCategories, store.deleteMoment(), ::markCategory) { it.id == id }
    }

    /** A new group at the end of [categoryId]'s groups. */
    fun addGroup(categoryId: Id, title: String): AppointmentGroup =
        AppointmentGroup(store.nextId(), title, categoryId, lastIn(categoryId)).also { groups.add(it) }

    /** Renames the group; moved to another category, it goes last there. */
    fun updateGroup(id: Id, title: String, categoryId: Id) {
        val i = groups.indexOfFirst { it.id == id }
        if (i < 0) return
        val g = groups[i]
        groups[i] = if (g.categoryId == categoryId) g.copy(title = title) else g.copy(title = title, categoryId = categoryId, position = lastIn(categoryId))
        sort()
    }

    /** Keeps [categories] and [groups] in position order (groups by category, then position). */
    internal fun sort() {
        val cats = categories.sortedBy { it.position }
        if (cats != categories.toList()) { categories.clear(); categories.addAll(cats) }
        val gs = groups.sortedBy { it.position }
        if (gs != groups.toList()) { groups.clear(); groups.addAll(gs) }
    }

    /**
     * Moves the group with its appointments to the trash and returns one undo for both (spec §5.4). They share one
     * deletedAt, so restoring the group brings back the visits deleted with it, not ones deleted before.
     */
    fun deleteGroup(id: Id): () -> Unit {
        val at = store.deleteMoment()
        val undoGroup = groups.trashWithUndo(trashedGroups, at, ::markGroup) { it.id == id }
        val undoItems = items.trashWithUndo(trashedItems, at, ::markVisit) { it.groupId == id }
        return { undoGroup(); undoItems() }
    }

    /** A new visit. An [end] that isn't after the start (or comes without a [time]) is dropped. */
    fun addVisit(
        groupId: Id,
        date: LocalDate,
        time: LocalTime? = null,
        note: String = "",
        end: LocalDateTime? = null,
    ): Appointment = Appointment(store.nextId(), groupId, date, time, note, end, zone = store.clock.zone.id).withValidEnd().also { items.add(it) }

    /** Saves [a] over the visit with its id; an invalid end is dropped, as in [addVisit]. */
    fun updateVisit(a: Appointment) {
        val i = items.indexOfFirst { it.id == a.id }
        if (i >= 0) items[i] = a.withValidEnd()
    }

    /** Moves the appointment to the trash and returns the undo. */
    fun deleteVisit(id: Id): () -> Unit = items.trashWithUndo(trashedItems, store.deleteMoment(), ::markVisit) { it.id == id }

    /** Trash → Restore a category. */
    fun restoreCategory(id: Id) {
        categories.restoreFrom(trashedCategories, ::markCategory) { it.id == id }
        sort()
    }

    /** Trash → Restore a group, with the visits deleted together with it, and its category if that is in the trash. */
    fun restoreGroup(id: Id) {
        val g = trashedGroups.firstOrNull { it.id == id } ?: return
        restoreCategory(g.categoryId)
        groups.restoreFrom(trashedGroups, ::markGroup) { it.id == id }
        items.restoreFrom(trashedItems, ::markVisit) { it.groupId == id && it.deletedAt == g.deletedAt }
        sort()
    }

    /** Trash → Restore one visit, and its group (without the group's other visits) if that is in the trash. */
    fun restoreVisit(id: Id) {
        val a = trashedItems.firstOrNull { it.id == id } ?: return
        trashedGroups.firstOrNull { it.id == a.groupId }?.let { g ->
            restoreCategory(g.categoryId)
            groups.restoreFrom(trashedGroups, ::markGroup) { it.id == g.id }
            sort()
        }
        items.restoreFrom(trashedItems, ::markVisit) { it.id == id }
    }

    /** Trash → Delete forever: a category. */
    fun purgeCategory(id: Id) {
        trashedCategories.removeAll { it.id == id }
    }

    /** Trash → Delete forever: a group, with the visits deleted together with it. */
    fun purgeGroup(id: Id) {
        val g = trashedGroups.firstOrNull { it.id == id } ?: return
        trashedGroups.remove(g)
        trashedItems.removeAll { it.groupId == id && it.deletedAt == g.deletedAt }
    }

    /** Trash → Delete forever: one visit. */
    fun purgeVisit(id: Id) {
        trashedItems.removeAll { it.id == id }
    }

    private fun markCategory(c: AppointmentCategory, at: ZonedDateTime?) = c.copy(deletedAt = at)
    private fun markGroup(g: AppointmentGroup, at: ZonedDateTime?) = g.copy(deletedAt = at)
    private fun markVisit(a: Appointment, at: ZonedDateTime?) = a.copy(deletedAt = at)

    /**
     * Inbox Move to → Appointment, with defaults: the spec asks for a group and a date at triage (§4), which isn't
     * designed yet. The item becomes a new group named after it, with nothing scheduled, in the "Unsorted"
     * category (made on first use, owned by the default persona). The body is not kept.
     */
    fun addFromText(title: String, @Suppress("UNUSED_PARAMETER") body: String): AppointmentGroup {
        val unsorted = categories.firstOrNull { it.name == UNSORTED }
            ?: addCategory(UNSORTED, store.tasks.defaultPersona.id)
        return addGroup(unsorted.id, title)
    }

    /** Removes a group made by [addFromText] (the Move to undo), and its category if that is now an empty Unsorted. */
    fun remove(groupId: Id) {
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
            ?: Persona(sampleId(4), "Health", PersonaColor.Green).also { personas.add(it) }
        val personal = personas.firstOrNull { it.name == "Personal" } ?: store.tasks.defaultPersona
        val shift = ChronoUnit.DAYS.between(CANVAS_TODAY, store.today())
        fun d(y: Int, m: Int, day: Int): LocalDate = LocalDate.of(y, m, day).plusDays(shift)

        categories.addAll(
            listOf(
                AppointmentCategory(sampleId(301), "병원", health.id, "1"),
                AppointmentCategory(sampleId(303), "미용", personal.id, "2"),
            ),
        )
        groups.addAll(
            listOf(
                AppointmentGroup(sampleId(311), "치과 - AAA 치과", sampleId(301), "1"),
                AppointmentGroup(sampleId(312), "안과 - BBB 안과", sampleId(301), "2"),
                AppointmentGroup(sampleId(313), "피부과 - DDD 피부과", sampleId(301), "3"),
                AppointmentGroup(sampleId(315), "머리 - CCC 헤어", sampleId(303), "1"),
            ),
        )
        sort()
        var id = 330L
        fun a(group: Int, date: LocalDate, note: String, time: LocalTime? = null, end: LocalTime? = null) =
            Appointment(sampleId(++id), sampleId(group), date, time, note, end?.let(date::atTime), zone = store.clock.zone.id)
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
