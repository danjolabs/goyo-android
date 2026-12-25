package com.danjolabs.goyo.data.samples

import com.danjolabs.goyo.data.inbox.InboxItem
import com.danjolabs.goyo.data.inbox.InboxStore
import com.danjolabs.goyo.lib.Id
import com.danjolabs.goyo.lib.sampleId
import java.time.LocalDateTime

/** Sample inbox items, oldest first. */
internal fun InboxStore.seed() {
    items.addAll(samples(store.now()).asReversed())
}

/** [total] items, going round the first three samples. */
internal fun InboxStore.seedMany(total: Int) {
    val pages = samples(store.now()).take(3)
    items.addAll(List(total) { i -> pages[i % pages.size].copy(id = sampleId(i + 1)) })
}

private fun InboxStore.samples(now: LocalDateTime): List<InboxItem> {
    val today = now.toLocalDate()
    fun item(id: Id, title: String, body: String, at: LocalDateTime) = InboxItem(id, title, body, store.moment(at))
    return listOf(
        item(
            sampleId(1),
            "Call the dentist about Friday",
            "Ask whether the 3pm slot is still open. Bring the insurance card.\n\n" +
                "If Friday is full, Monday after 6 works too. Clinic: 02-332-1234.",
            today.atTime(9, 41),
        ),
        item(
            sampleId(2),
            "Busan trip in spring? Check the cherry blossom forecast first",
            "Check KTX prices, ask Minji\nMaybe the weekend of 14 March.",
            today.minusDays(1).atTime(21, 10),
        ),
        item(sampleId(3), "Wi-Fi password at the studio", "studio-5G / ••••••", today.minusDays(3).atTime(14, 2)),
        item(sampleId(4), "Groceries", "Eggs, tofu, green onion, rice", today.minusDays(5).atTime(18, 30)),
    )
}
