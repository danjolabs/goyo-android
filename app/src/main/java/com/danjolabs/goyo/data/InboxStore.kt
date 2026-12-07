package com.danjolabs.goyo.data

import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.snapshots.SnapshotStateList
import java.time.LocalDateTime

/** Owned by the inbox branch. Oldest first: new captures land at the bottom, next to "+ Add item". */
class InboxStore(private val store: GoyoStore) {
    val items: SnapshotStateList<InboxItem> = mutableStateListOf()

    val count: Int get() = items.size

    fun get(id: Long): InboxItem? = items.firstOrNull { it.id == id }

    fun indexOf(id: Long): Int = items.indexOfFirst { it.id == id }

    fun add(title: String, body: String = ""): InboxItem =
        InboxItem(store.nextId(), title, body, store.now()).also { items.add(it) }

    fun update(item: InboxItem) {
        val i = indexOf(item.id)
        if (i >= 0) items[i] = item
    }

    /** Removes the item and returns a function that puts it back where it was (for the Undo toast). */
    fun delete(id: Long): () -> Unit {
        val i = indexOf(id)
        if (i < 0) return {}
        val removed = items.removeAt(i)
        return { if (indexOf(removed.id) < 0) items.add(i.coerceAtMost(items.size), removed) }
    }

    /** Removes all of [ids] (multi-select Delete) and returns one undo for the batch. */
    fun deleteAll(ids: Collection<Long>): () -> Unit = items.removeAllWithUndo { it.id in ids }

    /** Move to with defaults (handoff §4: the Move to panels aren't designed yet). Returns an undo. */
    fun moveTo(id: Long, target: MoveTarget): () -> Unit {
        val item = get(id) ?: return {}
        val restore = delete(id)
        val undoTarget: () -> Unit = when (target) {
            MoveTarget.Task -> store.tasks.addFromText(item.title, item.body).let { t -> { store.tasks.remove(t.id) } }
            MoveTarget.Appointment -> store.appointments.addFromText(item.title, item.body).let { g -> { store.appointments.remove(g.id) } }
            MoveTarget.Memo -> store.memos.addFromText(item.title, item.body).let { m -> { store.memos.remove(m.id) } }
        }
        return { undoTarget(); restore() }
    }

    /**
     * The canvas samples (`MINBOX` for the list, `ITEM`, `ITEM2` and the Wi-Fi item for the item page). With today
     * as Thu 3 Dec 2026 the list reads, oldest first, 28 Nov · Mon · Yesterday · 09:41.
     */
    internal fun seed() {
        items.addAll(samples(store.now()).asReversed())
    }

    /**
     * [total] items for the "12 of 37" frames. Like the canvas's `itemAt`, item n shows the n mod 3rd of the
     * dentist, Busan and Wi-Fi samples.
     */
    internal fun seedMany(total: Int) {
        val pages = samples(store.now()).take(3)
        items.addAll(List(total) { i -> pages[i % pages.size].copy(id = i + 1L) })
    }

    private fun samples(now: LocalDateTime): List<InboxItem> {
        val today = now.toLocalDate()
        return listOf(
            InboxItem(
                1, "Call the dentist about Friday",
                "Ask whether the 3pm slot is still open. Bring the insurance card.\n\n" +
                    "If Friday is full, Monday after 6 works too. Clinic: 02-332-1234.",
                today.atTime(9, 41),
            ),
            InboxItem(
                2, "Busan trip in spring? Check the cherry blossom forecast first",
                "Check KTX prices, ask Minji\nMaybe the weekend of 14 March.",
                today.minusDays(1).atTime(21, 10),
            ),
            InboxItem(3, "Wi-Fi password at the studio", "studio-5G / ••••••", today.minusDays(3).atTime(14, 2)),
            InboxItem(4, "Groceries", "Eggs, tofu, green onion, rice", today.minusDays(5).atTime(18, 30)),
        )
    }
}

enum class MoveTarget { Task, Appointment, Memo }

/**
 * Which item the item page shows after the one at [removedIndex] was moved or deleted, given the inbox now has
 * [remaining] items: the next one (which now sits at the same index), or the previous one if it was the last.
 * Null when the inbox is empty and the page should close.
 */
fun indexAfterRemoval(removedIndex: Int, remaining: Int): Int? =
    if (remaining <= 0) null else removedIndex.coerceIn(0, remaining - 1)
