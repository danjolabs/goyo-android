package com.danjolabs.goyo.data

import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.snapshots.SnapshotStateList

/** Owned by the inbox branch. Newest first, as the canvas list shows them. */
class InboxStore(private val store: GoyoStore) {
    val items: SnapshotStateList<InboxItem> = mutableStateListOf()

    val count: Int get() = items.size

    fun add(title: String, body: String = ""): InboxItem =
        InboxItem(store.nextId(), title, body, store.now()).also { items.add(0, it) }

    fun update(item: InboxItem) {
        val i = items.indexOfFirst { it.id == item.id }
        if (i >= 0) items[i] = item
    }

    /** Removes the item and returns a function that puts it back where it was (for the Undo toast). */
    fun delete(id: Long): () -> Unit {
        val i = items.indexOfFirst { it.id == id }
        if (i < 0) return {}
        val removed = items.removeAt(i)
        return { items.add(i.coerceAtMost(items.size), removed) }
    }

    /** Move to with defaults (handoff §4: the Move to panels aren't designed yet). Returns an undo. */
    fun moveTo(id: Long, target: MoveTarget): () -> Unit {
        val item = items.firstOrNull { it.id == id } ?: return {}
        val restore = delete(id)
        val undoTarget: () -> Unit = when (target) {
            MoveTarget.Task -> store.tasks.addFromText(item.title, item.body).let { t -> { store.tasks.remove(t.id) } }
            MoveTarget.Plan -> store.plans.addFromText(item.title, item.body).let { p -> { store.plans.remove(p.id) } }
            MoveTarget.Memo -> store.memos.addFromText(item.title, item.body).let { m -> { store.memos.remove(m.id) } }
        }
        return { undoTarget(); restore() }
    }

    /** Sample data. The inbox branch replaces it with the canvas's INBOX list. */
    internal fun seed() {
        val now = store.now()
        items.addAll(
            listOf(
                InboxItem(1, "Call the dentist about Friday", "Ask whether the 3pm slot is still open. Bring the insurance card.", now.withHour(9).withMinute(41)),
                InboxItem(2, "Busan trip in spring?", "Check KTX prices, ask Minji", now.minusDays(1).withHour(21).withMinute(5)),
                InboxItem(3, "Wi-Fi password at the studio", "studio-5G / …", now.minusDays(3).withHour(14).withMinute(20)),
                InboxItem(4, "Groceries", "Eggs, tofu, green onion, rice", now.minusDays(5).withHour(18).withMinute(30)),
            ),
        )
    }
}

enum class MoveTarget { Task, Plan, Memo }
