package com.danjolabs.goyo.data

import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.snapshots.SnapshotStateList

/** Owned by the memos branch. Keep [addFromText] and [remove]: the inbox's Move to uses them. */
class MemoStore(private val store: GoyoStore) {
    val items: SnapshotStateList<Memo> = mutableStateListOf()

    /** Parses the text once (spec §6.7) and adds the memo. */
    fun addFromText(title: String, body: String): Memo {
        val parsed = MemoParser.parse(body)
        return Memo(store.nextId(), title, parsed.fields, parsed.description, lastUsed = store.now())
            .also { items.add(it) }
    }

    fun remove(id: Long) {
        items.removeAll { it.id == id }
    }

    /** Sample data. The memos branch replaces it with the canvas's MEMOS list. */
    internal fun seed() {
        val now = store.now()
        items.addAll(
            listOf(
                Memo(
                    201, "Bank account",
                    fields = listOf(MemoField.Pair("Bank", "Shinhan"), MemoField.Pair("Account", "110-000-000000")),
                    pinned = true, lastUsed = now.minusDays(2),
                ),
                Memo(
                    202, "Packing list",
                    description = listOf(MemoLine.Check("Charger", false), MemoLine.Check("Passport", true)),
                    lastUsed = now.minusDays(3),
                ),
            ),
        )
    }
}
