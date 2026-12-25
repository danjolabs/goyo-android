package com.danjolabs.goyo.data.memos

import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.snapshots.SnapshotStateList
import com.danjolabs.goyo.data.GoyoStore
import com.danjolabs.goyo.data.trash.restoreFrom
import com.danjolabs.goyo.data.trash.trashWithUndo
import com.danjolabs.goyo.lib.Id
import com.danjolabs.goyo.lib.Positions

/** Memos, pinned ones first. */
class MemoStore(internal val store: GoyoStore) {
    val items: SnapshotStateList<Memo> = mutableStateListOf()

    /** Deleted memos ([trashWithUndo]), kept until Delete forever or Empty trash. */
    val trash: SnapshotStateList<Memo> = mutableStateListOf()

    /**
     * Pinned memos, in their own order ([Memo.position]), which is oldest first like the inbox until moved with
     * [reorder]. Using a memo doesn't move it. [items] is kept sorted: pinned first, then by position.
     */
    val pinned: List<Memo> get() = items.filter { it.pinned }

    /** The rest, in the same fixed order. */
    val others: List<Memo> get() = items.filter { !it.pinned }

    fun get(id: Id): Memo? = items.firstOrNull { it.id == id }

    /** Parses the text once and adds the memo. */
    fun addFromText(title: String, body: String): Memo = add(draft(title, body))

    /** A memo made from [title] and [body] that isn't in the list yet: Move to's editor. */
    fun draft(title: String, body: String): Memo {
        val parsed = MemoParser.parse(body)
        return Memo(
            store.nextId(),
            title,
            parsed.fields,
            parsed.description,
            lastUsedAt = store.moment(),
            createdAt = store.moment(),
        )
    }

    /** Adds [memo] at the end of its part (pinned or not). */
    fun add(memo: Memo): Memo {
        val part = if (memo.pinned) pinned else others
        return memo.copy(position = Positions.after(part.lastOrNull()?.position)).also {
            items.add(it)
            sort()
        }
    }

    fun remove(id: Id) {
        items.removeAll { it.id == id }
    }

    /** Moves the memo to the trash and returns a function that puts it back where it was (the Undo toast). */
    fun delete(id: Id): () -> Unit = deleteAll(listOf(id))

    /** Moves all of [ids] to the trash (multi-select Delete) and returns one undo for the batch. */
    fun deleteAll(ids: Collection<Id>): () -> Unit =
        items.trashWithUndo(trash, store.deleteMoment(), { m, at -> m.copy(deletedAt = at) }) { it.id in ids }

    /** Trash → Restore: back at the end of its part (pinned or not). */
    fun restoreFromTrash(id: Id) {
        items.restoreFrom(trash, { m, at -> m.copy(deletedAt = at) }) { it.id == id }
        sort()
    }

    /** Trash → Delete forever. */
    fun purge(id: Id) {
        trash.removeAll { it.id == id }
    }

    /** Replaces the memo with the same id. */
    fun update(memo: Memo) {
        val i = items.indexOfFirst { it.id == memo.id }
        if (i >= 0) items[i] = memo
    }

    private fun edit(id: Id, f: (Memo) -> Memo) {
        val i = items.indexOfFirst { it.id == id }
        if (i >= 0) items[i] = f(items[i])
    }

    /**
     * Moves [id] to [targetId]'s place within its part (pinned or not): above it when moving up, below it when moving
     * down. Only the moved memo gets a new position.
     */
    fun reorder(id: Id, targetId: Id) {
        val memo = get(id) ?: return
        val part = items.filter { it.pinned == memo.pinned }
        val from = part.indexOfFirst { it.id == id }
        val to = part.indexOfFirst { it.id == targetId }
        if (from < 0 || to < 0 || from == to) return
        val others = part.filter { it.id != id }
        val position = Positions.at(others.map { it.position }, to)
        if (position != null) {
            edit(id) { it.copy(position = position) }
        } else {
            val next = others.toMutableList().apply { add(to, memo) }
            val fresh = next.map { it.id }.zip(Positions.sequence(next.size)).toMap()
            for (i in items.indices) fresh[items[i].id]?.let { p -> items[i] = items[i].copy(position = p) }
        }
        sort()
    }

    /** Pinning puts the memo last among the pinned; unpinning puts it first among the rest. */
    fun togglePin(id: Id) {
        edit(id) { m ->
            if (m.pinned) {
                m.copy(pinned = false, position = Positions.before(others.firstOrNull()?.position))
            } else {
                m.copy(pinned = true, position = Positions.after(pinned.lastOrNull()?.position))
            }
        }
        sort()
    }

    /** Keeps [items] pinned first, then by position. */
    internal fun sort() {
        val sorted = items.sortedWith(compareBy<Memo>({ !it.pinned }, { it.position }))
        if (sorted != items.toList()) {
            items.clear()
            items.addAll(sorted)
        }
    }

    /** Marks the memo used now: it was opened or copied from. */
    fun touch(id: Id) = edit(id) { it.copy(lastUsedAt = store.moment()) }

    /** Ticks or unticks the checkbox at [line] of the description. */
    fun toggleCheck(id: Id, line: Int) = edit(id) { m ->
        val l = m.description.getOrNull(line) as? MemoLine.Check ?: return@edit m
        m.copy(description = m.description.toMutableList().also { it[line] = l.copy(done = !l.done) })
    }
}
