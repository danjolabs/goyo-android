package com.danjolabs.goyo.data

import com.danjolabs.goyo.data.model.Id
import com.danjolabs.goyo.data.model.Memo
import com.danjolabs.goyo.data.model.MemoField
import com.danjolabs.goyo.data.model.MemoLine
import com.danjolabs.goyo.data.model.MemoParser
import com.danjolabs.goyo.data.model.Positions
import com.danjolabs.goyo.data.model.sampleId
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.snapshots.SnapshotStateList

/** Owned by the memos branch. Keep [addFromText] and [remove]: the inbox's Move to uses them. */
class MemoStore(private val store: GoyoStore) {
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

    /** Parses the text once (spec §6.7) and adds the memo. */
    fun addFromText(title: String, body: String): Memo = add(draft(title, body))

    /** A memo made from [title] and [body] (parsed once, spec §6.7) that isn't in the list yet: Move to's editor. */
    fun draft(title: String, body: String): Memo {
        val parsed = MemoParser.parse(body)
        return Memo(store.nextId(), title, parsed.fields, parsed.description, lastUsedAt = store.moment(), createdAt = store.moment())
    }

    /** Adds [memo] at the end of its part (pinned or not). */
    fun add(memo: Memo): Memo {
        val part = if (memo.pinned) pinned else others
        return memo.copy(position = Positions.after(part.lastOrNull()?.position)).also { items.add(it); sort() }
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

    /** Marks the memo used now: it was opened or copied from (spec §6.1). */
    fun touch(id: Id) = edit(id) { it.copy(lastUsedAt = store.moment()) }

    /** Ticks or unticks the checkbox at [line] of the description (spec §6.4). */
    fun toggleCheck(id: Id, line: Int) = edit(id) { m ->
        val l = m.description.getOrNull(line) as? MemoLine.Check ?: return@edit m
        m.copy(description = m.description.toMutableList().also { it[line] = l.copy(done = !l.done) })
    }

    /** The canvas samples (MEMOS, MEMO_BANK, MEMO_KO and the packing list), last used relative to Thu 3 Dec 2026. */
    internal fun seed() {
        val now = store.moment()
        val positions = Positions.sequence(10).iterator()
        fun Memo.placed() = copy(position = positions.next())
        items.addAll(
            listOf(
                Memo(
                    sampleId(201), "Bank account", createdAt = now,
                    fields = listOf(
                        MemoField.Pair("Bank", "Shinhan"),
                        MemoField.Pair("Account", "110-123-456789"),
                        MemoField.Pair("Holder", "Heo J."),
                    ),
                    description = listOf(
                        MemoLine.Text("Before transfers"),
                        MemoLine.Check("Check the daily limit", true),
                        MemoLine.Check("OTP card in the drawer", false),
                    ),
                    pinned = true, lastUsedAt = now.minusDays(2),
                ),
                Memo(
                    sampleId(202), "Home address", createdAt = now,
                    description = listOf(MemoLine.Text("12-3 Yeonnam-ro, Mapo-gu"), MemoLine.Text("Seoul 03991")),
                    pinned = true, lastUsedAt = now.minusDays(9),
                ),
                Memo(
                    sampleId(203), "Wi-Fi passwords", createdAt = now,
                    fields = listOf(
                        MemoField.Pair("Home", "goyo-home / ••••••"),
                        MemoField.Pair("Studio", "studio-5G / ••••••"),
                        MemoField.Pair("Parents", "parents-2G / ••••••"),
                    ),
                    lastUsedAt = now.minusDays(1),
                ),
                Memo(
                    sampleId(204), "Packing list", createdAt = now,
                    description = listOf("Charger", "Passport", "Adapter (type C)", "Sunscreen").map { MemoLine.Check(it, false) },
                    lastUsedAt = now.minusDays(3),
                ),
                Memo(
                    sampleId(205), "Gift ideas", createdAt = now,
                    fields = listOf(MemoField.Pair("Minji", "tea set"), MemoField.Pair("Dad", "hiking socks")),
                    lastUsedAt = now.minusDays(5),
                ),
                MemoParser.parse(KO_INBOX).let { Memo(sampleId(206), "부산 정보", it.fields, it.description, createdAt = now, lastUsedAt = now.minusDays(21)) },
            ).map { it.placed() },
        )
    }

    companion object {
        /** The canvas's "Memo from inbox text" sample (KO_INBOX). */
        const val KO_INBOX = """주소: 부산광역시 해운대구

- [x] Check the daily limit
- [ ] OTP card in the drawer

기타 등등

- 계좌 번호
  - 신한은행: 000-000-000000
  - 카카오뱅크: 0000-00-0000000"""
    }
}
