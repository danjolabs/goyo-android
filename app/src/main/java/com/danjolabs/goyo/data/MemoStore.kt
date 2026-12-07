package com.danjolabs.goyo.data

import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.snapshots.SnapshotStateList

/** Owned by the memos branch. Keep [addFromText] and [remove]: the inbox's Move to uses them. */
class MemoStore(private val store: GoyoStore) {
    val items: SnapshotStateList<Memo> = mutableStateListOf()

    /**
     * Pinned memos, in their own fixed order: [items] order, which is oldest first like the inbox until moved
     * with [reorder]. Using a memo doesn't move it.
     */
    val pinned: List<Memo> get() = items.filter { it.pinned }

    /** The rest, in the same fixed order. */
    val others: List<Memo> get() = items.filter { !it.pinned }

    fun get(id: Long): Memo? = items.firstOrNull { it.id == id }

    /** Parses the text once (spec §6.7) and adds the memo. */
    fun addFromText(title: String, body: String): Memo {
        val parsed = MemoParser.parse(body)
        return Memo(store.nextId(), title, parsed.fields, parsed.description, lastUsed = store.now())
            .also { items.add(it) }
    }

    fun remove(id: Long) {
        items.removeAll { it.id == id }
    }

    /** Removes the memo and returns a function that puts it back where it was (the Undo toast). */
    fun delete(id: Long): () -> Unit {
        val index = items.indexOfFirst { it.id == id }
        if (index < 0) return {}
        val memo = items.removeAt(index)
        return { if (get(id) == null) items.add(index.coerceAtMost(items.size), memo) }
    }

    /** Removes all of [ids] (multi-select Delete) and returns one undo for the batch. */
    fun deleteAll(ids: Collection<Long>): () -> Unit = items.removeAllWithUndo { it.id in ids }

    /** Replaces the memo with the same id. */
    fun update(memo: Memo) {
        val i = items.indexOfFirst { it.id == memo.id }
        if (i >= 0) items[i] = memo
    }

    private fun edit(id: Long, f: (Memo) -> Memo) {
        val i = items.indexOfFirst { it.id == id }
        if (i >= 0) items[i] = f(items[i])
    }

    /** Moves [id] to [targetId]'s place: above it when moving up, below it when moving down. */
    fun reorder(id: Long, targetId: Long) {
        val from = items.indexOfFirst { it.id == id }
        val to = items.indexOfFirst { it.id == targetId }
        if (from < 0 || to < 0 || from == to) return
        items.add(to, items.removeAt(from))
    }

    fun togglePin(id: Long) = edit(id) { it.copy(pinned = !it.pinned) }

    /** Marks the memo used now: it was opened or copied from (spec §6.1 `date_used`). */
    fun touch(id: Long) = edit(id) { it.copy(lastUsed = store.now()) }

    /** Ticks or unticks the checkbox at [line] of the description (spec §6.4). */
    fun toggleCheck(id: Long, line: Int) = edit(id) { m ->
        val l = m.description.getOrNull(line) as? MemoLine.Check ?: return@edit m
        m.copy(description = m.description.toMutableList().also { it[line] = l.copy(done = !l.done) })
    }

    /** The canvas samples (MEMOS, MEMO_BANK, MEMO_KO and the packing list), last used relative to Thu 3 Dec 2026. */
    internal fun seed() {
        val now = store.now()
        items.addAll(
            listOf(
                Memo(
                    201, "Bank account",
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
                    pinned = true, lastUsed = now.minusDays(2),
                ),
                Memo(
                    202, "Home address",
                    description = listOf(MemoLine.Text("12-3 Yeonnam-ro, Mapo-gu"), MemoLine.Text("Seoul 03991")),
                    pinned = true, lastUsed = now.minusDays(9),
                ),
                Memo(
                    203, "Wi-Fi passwords",
                    fields = listOf(
                        MemoField.Pair("Home", "goyo-home / ••••••"),
                        MemoField.Pair("Studio", "studio-5G / ••••••"),
                        MemoField.Pair("Parents", "parents-2G / ••••••"),
                    ),
                    lastUsed = now.minusDays(1),
                ),
                Memo(
                    204, "Packing list",
                    description = listOf("Charger", "Passport", "Adapter (type C)", "Sunscreen").map { MemoLine.Check(it, false) },
                    lastUsed = now.minusDays(3),
                ),
                Memo(
                    205, "Gift ideas",
                    fields = listOf(MemoField.Pair("Minji", "tea set"), MemoField.Pair("Dad", "hiking socks")),
                    lastUsed = now.minusDays(5),
                ),
                MemoParser.parse(KO_INBOX).let { Memo(206, "부산 정보", it.fields, it.description, lastUsed = now.minusDays(21)) },
            ),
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
