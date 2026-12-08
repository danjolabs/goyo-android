package com.danjolabs.goyo.data

import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.snapshots.SnapshotStateList
import java.time.LocalDateTime

/** Owned by the inbox branch. Oldest first: new captures land at the bottom, next to "+ Add item". */
class InboxStore(private val store: GoyoStore) {
    val items: SnapshotStateList<InboxItem> = mutableStateListOf()

    /** Deleted items ([trashWithUndo]), kept until Delete forever or Empty trash. */
    val trash: SnapshotStateList<InboxItem> = mutableStateListOf()

    val count: Int get() = items.size

    fun get(id: Id): InboxItem? = items.firstOrNull { it.id == id }

    fun indexOf(id: Id): Int = items.indexOfFirst { it.id == id }

    fun add(title: String, body: String = ""): InboxItem =
        InboxItem(store.nextId(), title, body, store.moment()).also { items.add(it) }

    fun update(item: InboxItem) {
        val i = indexOf(item.id)
        if (i >= 0) items[i] = item
    }

    /** Moves the item to the trash and returns a function that puts it back where it was (for the Undo toast). */
    fun delete(id: Id): () -> Unit = deleteAll(listOf(id))

    /** Moves all of [ids] to the trash (multi-select Delete) and returns one undo for the batch. */
    fun deleteAll(ids: Collection<Id>): () -> Unit =
        items.trashWithUndo(trash, store.deleteMoment(), { i, at -> i.copy(deletedAt = at) }) { it.id in ids }

    /** Trash → Restore: back into the inbox at its place by capture time. */
    fun restoreFromTrash(id: Id) {
        items.restoreFrom(trash, { i, at -> i.copy(deletedAt = at) }) { it.id == id }
        val sorted = items.sortedBy { it.capturedAt.toInstant() }
        if (sorted != items.toList()) { items.clear(); items.addAll(sorted) }
    }

    /** Trash → Delete forever. */
    fun purge(id: Id) {
        trash.removeAll { it.id == id }
    }

    /** Move to with defaults (handoff §4: the Move to panels aren't designed yet). Returns an undo. */
    fun moveTo(id: Id, target: MoveTarget): () -> Unit {
        val item = get(id) ?: return {}
        // Moved, not deleted: it leaves the inbox without going to the trash.
        val restore = items.removeAllWithUndo { it.id == id }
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
        items.addAll(List(total) { i -> pages[i % pages.size].copy(id = sampleId(i + 1)) })
    }

    private fun samples(now: LocalDateTime): List<InboxItem> {
        val today = now.toLocalDate()
        fun item(id: Id, title: String, body: String, at: LocalDateTime) = InboxItem(id, title, body, store.moment(at))
        return listOf(
            item(
                sampleId(1), "Call the dentist about Friday",
                "Ask whether the 3pm slot is still open. Bring the insurance card.\n\n" +
                    "If Friday is full, Monday after 6 works too. Clinic: 02-332-1234.",
                today.atTime(9, 41),
            ),
            item(
                sampleId(2), "Busan trip in spring? Check the cherry blossom forecast first",
                "Check KTX prices, ask Minji\nMaybe the weekend of 14 March.",
                today.minusDays(1).atTime(21, 10),
            ),
            item(sampleId(3), "Wi-Fi password at the studio", "studio-5G / ••••••", today.minusDays(3).atTime(14, 2)),
            item(sampleId(4), "Groceries", "Eggs, tofu, green onion, rice", today.minusDays(5).atTime(18, 30)),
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
