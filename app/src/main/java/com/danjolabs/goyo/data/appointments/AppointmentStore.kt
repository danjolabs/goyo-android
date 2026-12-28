package com.danjolabs.goyo.data.appointments

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import com.danjolabs.goyo.data.GoyoStore
import com.danjolabs.goyo.data.settings.DevicePrefs
import com.danjolabs.goyo.data.trash.restoreFrom
import com.danjolabs.goyo.data.trash.trashWithUndo
import com.danjolabs.goyo.lib.Id
import com.danjolabs.goyo.lib.Positions
import com.danjolabs.goyo.lib.moveTo
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZonedDateTime

/**
 * Categories, groups and appointments, each list in its own order.
 */
class AppointmentStore(internal val store: GoyoStore) {
    val categories: SnapshotStateList<AppointmentCategory> = mutableStateListOf()
    val groups: SnapshotStateList<AppointmentGroup> = mutableStateListOf()
    val items: SnapshotStateList<Appointment> = mutableStateListOf()

    /** Deleted categories, groups and visits ([trashWithUndo]), kept until Delete forever or Empty trash. */
    val trashedCategories: SnapshotStateList<AppointmentCategory> = mutableStateListOf()
    val trashedGroups: SnapshotStateList<AppointmentGroup> = mutableStateListOf()
    val trashedItems: SnapshotStateList<Appointment> = mutableStateListOf()

    /** The group page's view, remembered for every group (per device, saved by [DevicePrefs]). */
    var view by mutableStateOf(GroupView.Summary)

    fun category(id: Id?): AppointmentCategory? = id?.let { categories.firstOrNull { c -> c.id == it } }
    fun group(id: Id): AppointmentGroup? = groups.firstOrNull { it.id == id }
    fun get(id: Id): Appointment? = items.firstOrNull { it.id == id }

    /** The groups in [categoryId], or the groups in no category when it is null. */
    fun groupsIn(categoryId: Id?): List<AppointmentGroup> = groups.filter { it.categoryId == categoryId }

    /** The group's visits split into upcoming and past at the store's now. */
    fun visits(groupId: Id): GroupVisits = GroupVisits.of(items.filter { it.groupId == groupId }, store.now())

    fun addCategory(name: String, areaId: Id): AppointmentCategory = AppointmentCategory(
        store.nextId(),
        name,
        areaId,
        Positions.after(categories.lastOrNull()?.position),
        store.moment(),
    )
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
        val undoCategory = categories.trashWithUndo(trashedCategories, store.deleteMoment(), ::markCategory) {
            it.id == id
        }
        return {
            undoCategory()
            moved.forEach { g ->
                val i = groups.indexOfFirst { it.id == g.id }
                if (i >= 0 && groups[i].categoryId == null) {
                    groups[i] = groups[i].copy(
                        categoryId = id,
                        position = g.position,
                    )
                }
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
        groups[i] = if (g.categoryId == categoryId) {
            g.copy(
                title = title,
            )
        } else {
            g.copy(title = title, categoryId = categoryId, position = lastIn(categoryId))
        }
        sort()
    }

    /** Moves the category to [targetId]'s place: above it when moving up, below it when moving down. */
    fun reorderCategory(id: Id, targetId: Id) {
        categories.moveTo(categories.toList(), id, targetId, {
            it.id
        }, { it.position }) { c, p -> c.copy(position = p) }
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

    /** Keeps [categories] and [groups] in position order (groups by category, then position). */
    internal fun sort() {
        val cats = categories.sortedBy { it.position }
        if (cats != categories.toList()) {
            categories.clear()
            categories.addAll(cats)
        }
        val gs = groups.sortedBy { it.position }
        if (gs != groups.toList()) {
            groups.clear()
            groups.addAll(gs)
        }
    }

    /**
     * Moves the group with its appointments to the trash and returns one undo for both. They share one
     * deletedAt, so restoring the group brings back the visits deleted with it, not ones deleted before.
     */
    fun deleteGroup(id: Id): () -> Unit {
        val at = store.deleteMoment()
        val undoGroup = groups.trashWithUndo(trashedGroups, at, ::markGroup) { it.id == id }
        val undoItems = items.trashWithUndo(trashedItems, at, ::markVisit) { it.groupId == id }
        return {
            undoGroup()
            undoItems()
        }
    }

    /** A new visit. An [end] that isn't after the start (or comes without a [time]) is dropped. */
    fun addVisit(
        groupId: Id,
        date: LocalDate,
        time: LocalTime? = null,
        note: String = "",
        end: LocalDateTime? = null,
    ): Appointment =
        Appointment(store.nextId(), groupId, date, time, note, end, createdAt = store.moment()).checked().also {
            items.add(it)
        }

    /** A new group [title] in no category, with its first visit. */
    fun addWithGroup(title: String, date: LocalDate, time: LocalTime?, end: LocalDateTime?): AppointmentGroup =
        addGroup(null, title).also { addVisit(it.id, date, time, end = end) }

    /** Without an invalid end, and with a zone only when there is a time for it. */
    internal fun Appointment.checked() =
        withValidEnd().copy(zone = if (time == null) null else zone ?: store.clock.zone.id)

    /** Saves [a] over the visit with its id; an invalid end is dropped, as in [addVisit]. */
    fun updateVisit(a: Appointment) {
        val i = items.indexOfFirst { it.id == a.id }
        if (i >= 0) items[i] = a.checked()
    }

    /** Moves the appointment to the trash and returns the undo. */
    fun deleteVisit(id: Id): () -> Unit =
        items.trashWithUndo(trashedItems, store.deleteMoment(), ::markVisit) { it.id == id }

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
        if (g.categoryId != null && category(
                g.categoryId,
            ) == null
        ) {
            groups[i] = g.copy(categoryId = null, position = lastIn(null))
        }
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
}
