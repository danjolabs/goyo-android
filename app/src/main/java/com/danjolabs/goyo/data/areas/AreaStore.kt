package com.danjolabs.goyo.data.areas

import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.snapshots.SnapshotStateList
import com.danjolabs.goyo.data.GoyoStore
import com.danjolabs.goyo.data.trash.trashWithUndo
import com.danjolabs.goyo.lib.Id
import com.danjolabs.goyo.lib.Ids
import com.danjolabs.goyo.lib.Positions
import com.danjolabs.goyo.lib.moveTo
import com.danjolabs.goyo.ui.theme.AreaColor

/** Areas, in their custom order. There is always one that is the default. */
class AreaStore(private val store: GoyoStore) {
    val items: SnapshotStateList<Area> = mutableStateListOf()

    /** Deleted areas, kept so that other devices can be told. They aren't in the Trash screen. */
    val trash: SnapshotStateList<Area> = mutableStateListOf()

    fun get(id: Id): Area? = items.firstOrNull { it.id == id }

    val default: Area get() = items.first(::isDefault)

    fun isDefault(area: Area): Boolean = area.id == store.settings.defaultAreaId

    /** A new area goes last, in a colour no other has while there is one. */
    fun add(name: String): Area {
        val free = AreaColor.Choices.firstOrNull { c -> items.none { it.color == c } }
        val color = free ?: AreaColor.Choices[items.size % AreaColor.Choices.size]
        return Area(store.nextId(), name, color, store.moment(), Positions.after(items.lastOrNull()?.position)).also {
            items.add(it)
        }
    }

    /** Saves an area's name and colour; a blank name leaves the old one. */
    fun edit(id: Id, name: String, color: AreaColor) {
        val i = items.indexOfFirst { it.id == id }
        if (i >= 0) items[i] = items[i].copy(name = name.trim().ifEmpty { items[i].name }, color = color)
    }

    /** New tasks go to [id] from now on. Returns the undo. */
    fun setDefault(id: Id): () -> Unit {
        val before = store.settings.defaultAreaId
        if (get(id) != null) store.settings = store.settings.copy(defaultAreaId = id)
        return { if (get(before) != null) store.settings = store.settings.copy(defaultAreaId = before) }
    }

    /** Moves [id] to [targetId]'s place. */
    fun reorder(id: Id, targetId: Id) {
        items.moveTo(items.toList(), id, targetId, { it.id }, { it.position }) { a, p -> a.copy(position = p) }
        sort()
    }

    internal fun sort() {
        val sorted = items.sortedBy { it.position }
        if (sorted != items.toList()) {
            items.clear()
            items.addAll(sorted)
        }
    }

    /** Deletes an area, with no undo. Its tasks and appointment categories, in the trash too, move to the default one. */
    fun delete(id: Id) {
        if (id == default.id) return
        if (store.areaFilter == id) store.areaFilter = null
        store.tasks.moveArea(from = id, to = default.id)
        store.appointments.moveArea(from = id, to = default.id)
        items.trashWithUndo(trash, store.deleteMoment(), { a, at -> a.copy(deletedAt = at) }) { it.id == id }
    }

    /** Makes the first area the default when there is none, or adds one when there are no areas. */
    internal fun ensureDefault() {
        if (items.any(::isDefault)) return
        val first = items.firstOrNull()
            ?: Area(Ids.DEFAULT_AREA, DEFAULT_NAME, DEFAULT_COLOR, store.moment()).also { items.add(it) }
        store.settings = store.settings.copy(defaultAreaId = first.id)
    }

    companion object {
        /** The area an empty store starts with. */
        const val DEFAULT_NAME = "Personal"
        val DEFAULT_COLOR = AreaColor.Blue
    }
}
