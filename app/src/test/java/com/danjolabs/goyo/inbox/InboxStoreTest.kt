package com.danjolabs.goyo.inbox

import com.danjolabs.goyo.data.sampleId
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
            listOf("Groceries", "Wi-Fi password at the studio",
                "Busan trip in spring? Check the cherry blossom forecast first", "Call the dentist about Friday"),
            inbox.items.map { it.title },
        )
        assertEquals(
            listOf("28 Nov", "Mon", "Yesterday", "09:41"),
            inbox.items.map { Formats.listTime(it.capturedAt.toLocalDateTime(), store.now()) },
        )
    }

    @Test fun seedManyCyclesThePageSamples() {
        val many = GoyoStore(GoyoStore.CanvasClock).apply { inbox.seedMany(37) }.inbox
        assertEquals(37, many.count)
        assertEquals((1L..37L).map(::sampleId), many.items.map { it.id })
        assertTrue(many.items[11].title.startsWith("Wi-Fi")) // 12 of 37, as on the canvas
        assertTrue(many.items[36].title.startsWith("Call the dentist")) // 37 of 37
    }

    @Test fun deleteAndUndoRestoresThePosition() {
        val undo = inbox.delete(sampleId(3))
        assertEquals(listOf(4, 2, 1).map(::sampleId), inbox.items.map { it.id })
        undo()
        assertEquals(listOf(4, 3, 2, 1).map(::sampleId), inbox.items.map { it.id })
        undo() // a second Undo does nothing
        assertEquals(4, inbox.count)
    }

    @Test fun moveToTaskAndUndo() {
        val tasksBefore = store.tasks.items.size
        val undo = inbox.moveTo(sampleId(1), MoveTarget.Task)
        assertEquals(3, inbox.count)
        assertEquals("Call the dentist about Friday", store.tasks.items.last().title)
        undo()
        assertEquals(tasksBefore, store.tasks.items.size)
        assertEquals(sampleId(1), inbox.items.last().id)
    }

    @Test fun moveToAppointmentAndMemo() {
        val groupsBefore = store.appointments.groups.size
        val undo = inbox.moveTo(sampleId(2), MoveTarget.Appointment)
        inbox.moveTo(sampleId(3), MoveTarget.Memo)
        assertEquals(listOf(4, 1).map(::sampleId), inbox.items.map { it.id })
        // Defaults until triage asks for a group and a date: a new, unscheduled group in "Unsorted".
        val group = store.appointments.groups.last()
        assertEquals("Busan trip in spring? Check the cherry blossom forecast first", group.title)
        assertEquals("Unsorted", store.appointments.category(group.categoryId)?.name)
        undo()
        assertEquals(groupsBefore, store.appointments.groups.size)
        assertTrue(store.appointments.categories.none { it.name == "Unsorted" })
        assertEquals("Wi-Fi password at the studio", store.memos.items.last().title)
    }

    @Test fun updateReplacesInPlace() {
        inbox.update(inbox.get(sampleId(2))!!.copy(title = "Busan in April"))
        assertEquals("Busan in April", inbox.items[2].title)
    }

    @Test fun addGoesAtTheBottom() {
        inbox.add("Ask Minji about the fish market")
        assertEquals("Ask Minji about the fish market", inbox.items.last().title)
    }

    @Test fun nextItemAfterRemoval() {
        assertEquals(1, indexAfterRemoval(removedIndex = 1, remaining = 3)) // the next one moved up
        assertEquals(2, indexAfterRemoval(removedIndex = 3, remaining = 3)) // was the last: previous
        assertEquals(0, indexAfterRemoval(removedIndex = 0, remaining = 1))
        assertNull(indexAfterRemoval(removedIndex = 0, remaining = 0)) // empty: close
    }
}
