package com.danjolabs.goyo.memos

import com.danjolabs.goyo.data.model.sampleId
import com.danjolabs.goyo.data.GoyoStore
import com.danjolabs.goyo.data.model.MemoLine
import com.danjolabs.goyo.feature.memos.MemoFormats
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime

class MemoStoreTest {
    private val store = GoyoStore.withSamples(GoyoStore.CanvasClock)
    private val memos = store.memos

    @Test fun rowLinesShowCheckboxesNotMarkdown() {
        assertEquals("☒ Passport", memos.addFromText("Done", "- [x] Passport").firstLine)
        assertEquals("☐ Charger", memos.addFromText("Open", "- [ ] Charger").firstLine)
    }

    @Test fun canvasListOrderAndLabels() {
        val now = store.now()
        val rows = (memos.pinned + memos.others).map { Triple(it.title, it.firstLine, MemoFormats.lastUsed(it.lastUsedAt.toLocalDateTime(), now)) }
        assertEquals(
            listOf(
                Triple("Bank account", "Bank: Shinhan", "2 days"),
                Triple("Home address", "12-3 Yeonnam-ro, Mapo-gu", "last week"),
                Triple("Wi-Fi passwords", "Home: goyo-home / ••••••", "yesterday"),
                Triple("Packing list", "☐ Charger", "Mon"),
                Triple("Gift ideas", "Minji: tea set", "28 Nov"),
                Triple("부산 정보", "주소: 부산광역시 해운대구", "12 Nov"),
            ),
            rows,
        )
    }

    @Test fun lastUsedWording() {
        val now = LocalDateTime.of(2026, 12, 3, 10, 0)
        assertEquals("today", MemoFormats.lastUsed(now.minusHours(2), now))
        assertEquals("yesterday", MemoFormats.lastUsed(now.minusDays(1), now))
        assertEquals("2 days", MemoFormats.lastUsed(now.minusDays(2), now))
        assertEquals("Mon", MemoFormats.lastUsed(now.minusDays(3), now))
        assertEquals("28 Nov", MemoFormats.lastUsed(now.minusDays(5), now))
        assertEquals("last week", MemoFormats.lastUsed(now.minusDays(9), now))
        assertEquals("28 Nov 2025", MemoFormats.lastUsed(LocalDateTime.of(2025, 11, 28, 9, 0), now))
    }

    @Test fun addFromTextParses() {
        val m = memos.addFromText("Bank", "Bank: Shinhan\n- [ ] OTP")
        assertEquals(1, m.fields.size)
        assertEquals(listOf(MemoLine.Check("OTP", false)), m.description)
        assertTrue(memos.items.contains(m))
        memos.remove(m.id)
        assertNull(memos.get(m.id))
    }

    @Test fun deleteAndUndoRestoresPosition() {
        val before = memos.items.toList()
        val undo = memos.delete(sampleId(203))
        assertNull(memos.get(sampleId(203)))
        undo()
        assertEquals(before, memos.items.toList())
    }

    @Test fun pinCheckAndTouch() {
        memos.togglePin(sampleId(201))
        assertEquals(false, memos.get(sampleId(201))!!.pinned)
        memos.toggleCheck(sampleId(201), 2)
        assertEquals(MemoLine.Check("OTP card in the drawer", true), memos.get(sampleId(201))!!.description[2])
        memos.toggleCheck(sampleId(201), 0) // a text line: nothing happens
        assertEquals(MemoLine.Text("Before transfers"), memos.get(sampleId(201))!!.description[0])
        memos.touch(sampleId(206))
        assertEquals(store.moment(), memos.get(sampleId(206))!!.lastUsedAt)
    }

    @Test fun fixedOrderAndReorder() {
        memos.touch(sampleId(206)) // using a memo doesn't move it
        val added = memos.addFromText("New", "")
        assertEquals(listOf(203, 204, 205, 206).map(::sampleId) + added.id, memos.others.map { it.id })
        memos.reorder(added.id, sampleId(203)) // up: lands above the target
        assertEquals(listOf(added.id) + listOf(203, 204, 205, 206).map(::sampleId), memos.others.map { it.id })
        memos.reorder(sampleId(203), sampleId(205)) // down: lands below the target
        assertEquals(listOf(added.id) + listOf(204, 205, 203, 206).map(::sampleId), memos.others.map { it.id })
        assertEquals(listOf(201, 202).map(::sampleId), memos.pinned.map { it.id })
    }

    @Test fun copyAll() {
        assertEquals(
            "Bank: Shinhan\nAccount: 110-123-456789\nHolder: Heo J.\n\nBefore transfers\n- [x] Check the daily limit\n- [ ] OTP card in the drawer",
            memos.get(sampleId(201))!!.copyAllText(),
        )
    }
}
