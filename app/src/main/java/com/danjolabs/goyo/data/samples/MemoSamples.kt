package com.danjolabs.goyo.data.samples

import com.danjolabs.goyo.data.memos.Memo
import com.danjolabs.goyo.data.memos.MemoField
import com.danjolabs.goyo.data.memos.MemoLine
import com.danjolabs.goyo.data.memos.MemoParser
import com.danjolabs.goyo.data.memos.MemoStore
import com.danjolabs.goyo.lib.Positions
import com.danjolabs.goyo.lib.sampleId

/** An inbox text that becomes a memo with fields, a group and checkboxes. */
internal const val KO_INBOX = """주소: 부산광역시 해운대구

- [x] Check the daily limit
- [ ] OTP card in the drawer

기타 등등

- 계좌 번호
  - 신한은행: 000-000-000000
  - 카카오뱅크: 0000-00-0000000"""

/** Sample memos. */
internal fun MemoStore.seed() {
    val now = store.moment()
    val positions = Positions.sequence(10).iterator()
    fun Memo.placed() = copy(position = positions.next())
    items.addAll(
        listOf(
            Memo(
                sampleId(201),
                "Bank account",
                createdAt = now,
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
                pinned = true,
                lastUsedAt = now.minusDays(2),
            ),
            Memo(
                sampleId(202),
                "Home address",
                createdAt = now,
                description = listOf(MemoLine.Text("12-3 Yeonnam-ro, Mapo-gu"), MemoLine.Text("Seoul 03991")),
                pinned = true,
                lastUsedAt = now.minusDays(9),
            ),
            Memo(
                sampleId(203),
                "Wi-Fi passwords",
                createdAt = now,
                fields = listOf(
                    MemoField.Pair("Home", "goyo-home / ••••••"),
                    MemoField.Pair("Studio", "studio-5G / ••••••"),
                    MemoField.Pair("Parents", "parents-2G / ••••••"),
                ),
                lastUsedAt = now.minusDays(1),
            ),
            Memo(
                sampleId(204),
                "Packing list",
                createdAt = now,
                description = listOf("Charger", "Passport", "Adapter (type C)", "Sunscreen").map {
                    MemoLine.Check(it, false)
                },
                lastUsedAt = now.minusDays(3),
            ),
            Memo(
                sampleId(205),
                "Gift ideas",
                createdAt = now,
                fields = listOf(MemoField.Pair("Minji", "tea set"), MemoField.Pair("Dad", "hiking socks")),
                lastUsedAt = now.minusDays(5),
            ),
            MemoParser.parse(KO_INBOX).let {
                Memo(sampleId(206), "부산 정보", it.fields, it.description, createdAt = now, lastUsedAt = now.minusDays(21))
            },
        ).map { it.placed() },
    )
}
