package com.danjolabs.goyo.data.samples

import androidx.compose.runtime.getValue
import com.danjolabs.goyo.data.GoyoStore
import com.danjolabs.goyo.lib.Positions
import com.danjolabs.goyo.lib.sampleId

/** One of each kind and state. The rest fill the lists that tests and their screenshots look at. */
private fun GoyoStore.keepAFew() {
    fun ids(vararg n: Int) = n.map(::sampleId).toSet()
    val shownTasks = ids(101, 112, 113, 116, 121, 131)
    val shownMemos = ids(201, 204, 206)
    val shownInbox = ids(1, 2)
    val shownGroups = ids(311, 315)
    tasks.items.retainAll { it.id in shownTasks }
    memos.items.retainAll { it.id in shownMemos }
    inbox.items.retainAll { it.id in shownInbox }
    appointments.groups.retainAll { it.id in shownGroups }
    appointments.items.retainAll { it.groupId in shownGroups }
}

/**
 * Settings → Load sample data: adds a few of the samples to what is already here, with fresh ids so nothing
 * clashes. Sample areas join an existing area with the same name; the existing default stays the default.
 * Tasks go after the existing ones in the custom order; inbox items fall in by capture time.
 */
fun GoyoStore.addSamples() {
    val s = GoyoStore.withSamples(clock).apply { keepAFew() }
    val areaIds = s.areas.items.associate { p ->
        val existing = areas.items.firstOrNull { it.name == p.name }
        p.id to (
            existing?.id ?: nextId().also { id ->
                areas.items.add(p.copy(id = id, position = Positions.after(areas.items.lastOrNull()?.position)))
            }
            )
    }
    areas.ensureDefault()
    val categoryIds = s.appointments.categories.associate { c ->
        c.id to appointments.addCategory(c.name, areaIds.getValue(c.areaId)).id
    }
    val groupIds = s.appointments.groups.associate { g ->
        g.id to appointments.addGroup(g.categoryId?.let(categoryIds::getValue), g.title).id
    }
    s.appointments.items.forEach { a ->
        appointments.items.add(a.copy(id = nextId(), groupId = groupIds.getValue(a.groupId)))
    }
    var position = (tasks.items + tasks.trash).maxOfOrNull { it.position }
    s.tasks.items.sortedBy { it.position }.forEach { t ->
        position = Positions.after(position)
        tasks.items.add(
            t.copy(
                id = nextId(),
                areaId = areaIds.getValue(t.areaId),
                position = position!!,
            ).withTree(t.tree.map { g -> g.map { it.copy(id = nextId()) } }),
        )
    }
    s.memos.items.forEach { m ->
        val part = if (m.pinned) memos.pinned else memos.others
        memos.items.add(m.copy(id = nextId(), position = Positions.after(part.lastOrNull()?.position)))
        memos.sort()
    }
    // The inbox is oldest first, so the samples go in by capture time rather than at the end.
    val mergedInbox = (inbox.items + s.inbox.items.map { it.copy(id = nextId()) }).sortedBy { it.createdAt }
    inbox.items.clear()
    inbox.items.addAll(mergedInbox)
}
