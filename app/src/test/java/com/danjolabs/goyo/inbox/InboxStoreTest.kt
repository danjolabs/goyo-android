package com.danjolabs.goyo.inbox

import com.danjolabs.goyo.data.GoyoStore
import com.danjolabs.goyo.data.MoveTarget
import com.danjolabs.goyo.data.indexAfterRemoval
import com.danjolabs.goyo.ui.Formats
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class InboxStoreTest {
    private val store = GoyoStore.withSamples(GoyoStore.CanvasClock)
    private val inbox = store.inbox

    @Test fun seedMatchesTheCanvasList() {
        assertEquals(
            listOf("Call the dentist about Friday", "Busan trip in spring? Check the cherry blossom forecast first",
                "Wi-Fi password at the studio", "Groceries"),
            inbox.items.map { it.title },
        )
        assertEquals(
            listOf("09:41", "Yesterday", "Mon", "28 Nov"),
            inbox.items.map { Formats.listTime(it.capturedAt, store.now()) },
        )
    }

    @Test fun seedManyCyclesThePageSamples() {
        val many = GoyoStore(GoyoStore.CanvasClock).apply { inbox.seedMany(37) }.inbox
        assertEquals(37, many.count)
        assertEquals((1L..37L).toList(), many.items.map { it.id })
        assertTrue(many.items[11].title.startsWith("Wi-Fi")) // 12 of 37, as on the canvas
        assertTrue(many.items[36].title.startsWith("Call the dentist")) // 37 of 37
    }

    @Test fun deleteAndUndoRestoresThePosition() {
        val undo = inbox.delete(3)
        assertEquals(listOf(1L, 2L, 4L), inbox.items.map { it.id })
        undo()
        assertEquals(listOf(1L, 2L, 3L, 4L), inbox.items.map { it.id })
        undo() // a second Undo does nothing
        assertEquals(4, inbox.count)
    }

    @Test fun moveToTaskAndUndo() {
        val tasksBefore = store.tasks.items.size
        val undo = inbox.moveTo(1, MoveTarget.Task)
        assertEquals(3, inbox.count)
        assertEquals("Call the dentist about Friday", store.tasks.items.last().title)
        undo()
        assertEquals(tasksBefore, store.tasks.items.size)
        assertEquals(1L, inbox.items.first().id)
    }

    @Test fun moveToPlanAndMemo() {
        inbox.moveTo(2, MoveTarget.Plan)
        inbox.moveTo(3, MoveTarget.Memo)
        assertEquals(listOf(1L, 4L), inbox.items.map { it.id })
        assertEquals("Busan trip in spring? Check the cherry blossom forecast first", store.plans.items.single().title)
        assertEquals("Wi-Fi password at the studio", store.memos.items.last().title)
    }

    @Test fun updateReplacesInPlace() {
        inbox.update(inbox.get(2)!!.copy(title = "Busan in April"))
        assertEquals("Busan in April", inbox.items[1].title)
    }

    @Test fun addGoesOnTop() {
        inbox.add("Ask Minji about the fish market")
        assertEquals("Ask Minji about the fish market", inbox.items.first().title)
    }

    @Test fun nextItemAfterRemoval() {
        assertEquals(1, indexAfterRemoval(removedIndex = 1, remaining = 3)) // the next one moved up
        assertEquals(2, indexAfterRemoval(removedIndex = 3, remaining = 3)) // was the last: previous
        assertEquals(0, indexAfterRemoval(removedIndex = 0, remaining = 1))
        assertNull(indexAfterRemoval(removedIndex = 0, remaining = 0)) // empty: close
    }
}
