package com.danjolabs.goyo.data

import com.danjolabs.goyo.data.model.Appointment
import com.danjolabs.goyo.data.model.AppointmentCategory
import com.danjolabs.goyo.data.model.AppointmentGroup
import com.danjolabs.goyo.data.model.GroupView
import com.danjolabs.goyo.data.model.GroupVisits
import com.danjolabs.goyo.data.model.Id
import com.danjolabs.goyo.data.model.Area
import com.danjolabs.goyo.data.model.Positions
import com.danjolabs.goyo.data.model.sampleId
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import com.danjolabs.goyo.ui.theme.AreaColor
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit

/**
 * Owned by the appointment branch. Categories, groups and appointments (spec §5), each list in its own order.
 * Keep [addGroup], [addVisit] and [remove]: the inbox's Move to → Appointment uses them.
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

    fun category(id: Id?): AppointmentCategory? = id?.let { categories.firstOrNull { c -> c.id == it } }
    fun group(id: Id): AppointmentGroup? = groups.firstOrNull { it.id == id }
    fun get(id: Id): Appointment? = items.firstOrNull { it.id == id }

    /** The groups in [categoryId], or the groups in no category when it is null. */
    fun groupsIn(categoryId: Id?): List<AppointmentGroup> = groups.filter { it.categoryId == categoryId }

    /** The group's visits split into upcoming and past at the store's now. */
    fun visits(groupId: Id): GroupVisits = GroupVisits.of(items.filter { it.groupId == groupId }, store.now())

    fun addCategory(name: String, areaId: Id): AppointmentCategory =
        AppointmentCategory(store.nextId(), name, areaId, Positions.after(categories.lastOrNull()?.position), store.moment())
            .also { categories.add(it) }

    /** The position after every group in [categoryId]. */
    private fun lastIn(categoryId: Id?): String = Positions.after(groupsIn(categoryId).maxOfOrNull { it.position })

    /** Renames the category; a blank name leaves it as it was. */
    fun renameCategory(id: Id, name: String) {
        val i = categories.indexOfFirst { it.id == id }
        if (i >= 0 && name.isNotBlank()) categories[i] = categories[i].copy(name = name.trim())
    }

    fun setCategoryArea(id: Id, areaId: Id) {
        val i = categories.indexOfFirst { it.id == id }
        if (i >= 0) categories[i] = categories[i].copy(areaId = areaId)
    }

    internal fun moveArea(from: Id, to: Id) {
        for (list in listOf(categories, trashedCategories)) {
            list.indices.forEach { if (list[it].areaId == from) list[it] = list[it].copy(areaId = to) }
        }
    }

    /**
     * Moves the category to the trash and returns the undo. Its groups stay, in no category, after the groups
     * already there; the undo puts them back in it, where they were.
     */
    fun deleteCategory(id: Id): () -> Unit {
        val moved = groups.filter { it.categoryId == id }
        moved.forEach { g -> groups[groups.indexOf(g)] = g.copy(categoryId = null, position = lastIn(null)) }
        sort()
        val undoCategory = categories.trashWithUndo(trashedCategories, store.deleteMoment(), ::markCategory) { it.id == id }
        return {
            undoCategory()
            moved.forEach { g ->
                val i = groups.indexOfFirst { it.id == g.id }
                if (i >= 0 && groups[i].categoryId == null) groups[i] = groups[i].copy(categoryId = id, position = g.position)
            }
            sort()
        }
    }

    /** A new group at the end of [categoryId]'s groups (null: in no category). */
    fun addGroup(categoryId: Id?, title: String): AppointmentGroup =
        AppointmentGroup(store.nextId(), title, categoryId, lastIn(categoryId), store.moment()).also { groups.add(it) }

    /** Renames the group; moved to another category (or to none), it goes last there. */
    fun updateGroup(id: Id, title: String, categoryId: Id?) {
        val i = groups.indexOfFirst { it.id == id }
        if (i < 0) return
        val g = groups[i]
        groups[i] = if (g.categoryId == categoryId) g.copy(title = title) else g.copy(title = title, categoryId = categoryId, position = lastIn(categoryId))
        sort()
    }

    /** Moves the category to [targetId]'s place: above it when moving up, below it when moving down. */
    fun reorderCategory(id: Id, targetId: Id) {
        categories.moveTo(categories.toList(), id, targetId, { it.id }, { it.position }) { c, p -> c.copy(position = p) }
        sort()
    }

    /**
     * Moves the group to [targetId]'s place, as [reorderCategory] does. Only within its category: a group changes
     * category through [updateGroup].
     */
    fun reorderGroup(id: Id, targetId: Id) {
        val g = group(id) ?: return
        if (group(targetId)?.categoryId != g.categoryId) return
        groups.moveTo(groupsIn(g.categoryId), id, targetId, { it.id }, { it.position }) { x, p -> x.copy(position = p) }
        sort()
    }

    /**
     * Gives the item [id] of [part] (a run of this list, in order) a position at [targetId]'s index among the rest.
     * When its new neighbours share a position, the whole part gets fresh positions instead.
     */
    private fun <T> SnapshotStateList<T>.moveTo(
        part: List<T>,
        id: Id,
        targetId: Id,
        idOf: (T) -> Id,
        positionOf: (T) -> String,
        withPosition: (T, String) -> T,
    ) {
        val from = part.indexOfFirst { idOf(it) == id }
        val to = part.indexOfFirst { idOf(it) == targetId }
        if (from < 0 || to < 0 || from == to) return
        val others = part.filterIndexed { i, _ -> i != from }
        val fresh = Positions.at(others.map(positionOf), to)?.let { mapOf(id to it) }
            ?: others.toMutableList().apply { add(to, part[from]) }.map(idOf).zip(Positions.sequence(part.size)).toMap()
        for (i in indices) fresh[idOf(this[i])]?.let { this[i] = withPosition(this[i], it) }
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
    ): Appointment = Appointment(store.nextId(), groupId, date, time, note, end, zone = store.clock.zone.id, createdAt = store.moment()).withValidEnd().also { items.add(it) }

    /** Saves [a] over the visit with its id; an invalid end is dropped, as in [addVisit]. */
    fun updateVisit(a: Appointment) {
        val i = items.indexOfFirst { it.id == a.id }
        if (i >= 0) items[i] = a.withValidEnd()
    }

    /** Moves the appointment to the trash and returns the undo. */
    fun deleteVisit(id: Id): () -> Unit = items.trashWithUndo(trashedItems, store.deleteMoment(), ::markVisit) { it.id == id }

    /** Trash → Restore a category. Groups it had when deleted stay in no category, unless its undo ran. */
    fun restoreCategory(id: Id?) {
        if (id == null) return
        categories.restoreFrom(trashedCategories, ::markCategory) { it.id == id }
        sort()
    }

    /** Trash → Restore a group, with the visits deleted together with it, and its category if that is in the trash. */
    fun restoreGroup(id: Id) {
        val g = trashedGroups.firstOrNull { it.id == id } ?: return
        restoreCategory(g.categoryId)
        groups.restoreFrom(trashedGroups, ::markGroup) { it.id == id }
        keepCategory(id)
        items.restoreFrom(trashedItems, ::markVisit) { it.groupId == id && it.deletedAt == g.deletedAt }
        sort()
    }

    /** Trash → Restore one visit, and its group (without the group's other visits) if that is in the trash. */
    fun restoreVisit(id: Id) {
        val a = trashedItems.firstOrNull { it.id == id } ?: return
        trashedGroups.firstOrNull { it.id == a.groupId }?.let { g ->
            restoreCategory(g.categoryId)
            groups.restoreFrom(trashedGroups, ::markGroup) { it.id == g.id }
            keepCategory(g.id)
            sort()
        }
        items.restoreFrom(trashedItems, ::markVisit) { it.id == id }
    }

    /** A restored group whose category is gone for good goes in no category, at the end. */
    private fun keepCategory(groupId: Id) {
        val i = groups.indexOfFirst { it.id == groupId }
        if (i < 0) return
        val g = groups[i]
        if (g.categoryId != null && category(g.categoryId) == null) groups[i] = g.copy(categoryId = null, position = lastIn(null))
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

    /** Removes a group with its visits outright (the Move to undo; a delete goes to the trash instead). */
    fun remove(groupId: Id) {
        groups.removeAll { it.id == groupId }
        items.removeAll { it.groupId == groupId }
    }

    /**
     * The canvas samples (`VGROUPS`, web-canvas.html row 05). Dates are the canvas's, shifted by however far
     * today is from the canvas today (Thu 3 Dec 2026), so "3 weeks ago" and "in 12 days" read the same any day.
     * A trimmed set: 병원 (치과, 안과, 피부과) and 미용 (머리 only); the canvas's 검진 and 네일 are left out.
     * 병원's groups have at most one past and one upcoming visit, one group per case: 치과 has a last and a next,
     * 안과 only a last, 피부과 only a next. 머리 keeps its full history, for the group's Timeline view.
     * Adds the canvas's Health area (green), which owns 병원; 미용 belongs to Personal. The canvas has no end
     * times; the timed visits get plausible ones on their own day (scaling an hour, a first dermatology visit
     * 45 minutes, a cut an hour).
     */
    internal fun seed() {
        val areas = store.tasks.areas
        val health = areas.firstOrNull { it.name == "Health" }
            ?: Area(sampleId(4), "Health", AreaColor.Green).also { areas.add(it) }
        val personal = areas.firstOrNull { it.name == "Personal" } ?: store.tasks.defaultArea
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
        private val CANVAS_TODAY: LocalDate = LocalDate.of(2026, 12, 3)
    }
}
