package com.danjolabs.goyo.data

import com.danjolabs.goyo.data.model.Id
import com.danjolabs.goyo.data.model.InboxItem
import com.danjolabs.goyo.data.model.Memo
import com.danjolabs.goyo.data.model.MoveTarget
import com.danjolabs.goyo.data.model.sampleId
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.snapshots.SnapshotStateList
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZonedDateTime

/** Owned by the inbox branch. Oldest first: new captures land at the bottom, next to "+ Add item". */
class InboxStore(private val store: GoyoStore) {
    val items: SnapshotStateList<InboxItem> = mutableStateListOf()

    /** Deleted items ([trashWithUndo]), and moved ones, which the Trash screen leaves out. */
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
        val sorted = items.sortedBy { it.createdAt.toInstant() }
        if (sorted != items.toList()) { items.clear(); items.addAll(sorted) }
    }

    /** Trash → Delete forever. */
    fun purge(id: Id) {
        trash.removeAll { it.id == id }
    }

    /**
     * Move to → Task, from the Move to form: [title] (prefilled with the item's), [areaId] and [deadline]. The
     * item's body becomes the task's note. Returns an undo for the toast.
     */
    fun moveToTask(id: Id, title: String, areaId: Id, deadline: LocalDate?): () -> Unit = moveOut(id, MoveTarget.Task) { item ->
        val t = store.tasks.add(title, item.body, deadline, areaId)
        t.id to { store.tasks.remove(t.id) }
    }

    /**
     * Move to → Appointment, from the Move to form: a new group [title] in [categoryId] (or in a new category named
     * [newCategory], for the default area), with a first visit on [date] if one was picked, its note [note]
     * (prefilled with the item's body). Returns an undo for the toast, which also takes back a new category.
     */
    fun moveToAppointment(
        id: Id,
        title: String,
        categoryId: Id?,
        newCategory: String? = null,
        date: LocalDate? = null,
        note: String = "",
    ): () -> Unit = moveOut(id, MoveTarget.Appointment) {
        val appts = store.appointments
        val made = if (categoryId == null) appts.addCategory(newCategory?.trim().orEmpty().ifEmpty { "Appointments" }, store.tasks.defaultArea.id) else null
        val group = appts.addGroup(made?.id ?: categoryId!!, title)
        if (date != null) appts.addVisit(group.id, date, note = note)
        group.id to {
            appts.remove(group.id)
            made?.let { c -> appts.categories.removeAll { it.id == c.id } }
            Unit
        }
    }

    /** Move to → Memo, saved from the memo editor: [memo] is the draft ([MemoStore.draft]). Returns an undo. */
    fun moveToMemo(id: Id, memo: Memo): () -> Unit = moveOut(id, MoveTarget.Memo) {
        val m = store.memos.add(memo)
        m.id to { store.memos.remove(m.id) }
    }

    /** Runs [create], marks the item as moved to the row it made, and returns one undo for both. */
    private fun moveOut(id: Id, target: MoveTarget, create: (InboxItem) -> Pair<Id, () -> Unit>): () -> Unit {
        val item = get(id) ?: return {}
        val (targetId, undoTarget) = create(item)
        val mark = { i: InboxItem, at: ZonedDateTime? ->
            i.copy(deletedAt = at, movedTo = target.takeIf { at != null }, movedToId = targetId.takeIf { at != null })
        }
        val restore = items.trashWithUndo(trash, store.deleteMoment(), mark) { it.id == id }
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

/**
 * Which item the item page shows after the one at [removedIndex] was moved or deleted, given the inbox now has
 * [remaining] items: the next one (which now sits at the same index), or the previous one if it was the last.
 * Null when the inbox is empty and the page should close.
 */
fun indexAfterRemoval(removedIndex: Int, remaining: Int): Int? =
    if (remaining <= 0) null else removedIndex.coerceIn(0, remaining - 1)
