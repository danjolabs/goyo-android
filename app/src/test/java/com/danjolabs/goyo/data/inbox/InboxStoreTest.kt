package com.danjolabs.goyo.data.inbox

import com.danjolabs.goyo.data.GoyoStore
import com.danjolabs.goyo.data.samples.seedMany
import com.danjolabs.goyo.lib.sampleId
import com.danjolabs.goyo.ui.Formats
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class InboxStoreTest {
    private val store = GoyoStore.withSamples(GoyoStore.CanvasClock)
    private val inbox = store.inbox

    @Test fun seedMatchesTheCanvasList() {
        assertEquals(
            listOf(
                "Groceries",
                "Wi-Fi password at the studio",
                "Busan trip in spring? Check the cherry blossom forecast first",
                "Call the dentist about Friday",
            ),
            inbox.items.map { it.title },
        )
        assertEquals(
            listOf("Nov 28th", "Mon", "Yesterday", "09:41"),
            inbox.items.map { Formats.listTime(it.createdAt.toLocalDateTime(), store.now()) },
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
        val undo = inbox.moveToTask(sampleId(1), "Call the dentist", sampleId(3), LocalDate.of(2026, 12, 4))
        assertEquals(3, inbox.count)
        val task = store.tasks.items.last()
        assertEquals("Call the dentist", task.title)
        assertEquals(sampleId(3), task.areaId)
        assertEquals(LocalDate.of(2026, 12, 4), task.deadline)
        assertTrue(task.note.startsWith("Ask whether the 3pm slot"))
        undo()
        assertEquals(tasksBefore, store.tasks.items.size)
        assertEquals(sampleId(1), inbox.items.last().id)
    }

    @Test fun moveToAppointmentAndMemo() {
        val groupsBefore = store.appointments.groups.size
        val undo = inbox.moveToAppointment(
            sampleId(2),
            "Busan trip",
            sampleId(303),
            date = LocalDate.of(2027, 3, 14),
            note = "KTX",
        )
        inbox.moveToMemo(sampleId(3), store.memos.draft("Wi-Fi password at the studio", "studio-5G / ••••••"))
        assertEquals(listOf(4, 1).map(::sampleId), inbox.items.map { it.id })
        // The group goes where the form said, with its first visit and the body as its note.
        val group = store.appointments.groupsIn(sampleId(303)).last()
        assertEquals("Busan trip", group.title)
        assertEquals(listOf("KTX"), store.appointments.items.filter { it.groupId == group.id }.map { it.note })
        undo()
        assertEquals(groupsBefore, store.appointments.groups.size)
        assertTrue(store.appointments.items.none { it.groupId == group.id })
        assertEquals("Wi-Fi password at the studio", store.memos.others.last().title)
    }

    @Test fun moveToAppointmentWithANewCategoryTakesItBackOnUndo() {
        val empty = GoyoStore.empty(GoyoStore.CanvasClock)
        val id = empty.inbox.add("Dentist").id
        val undo = empty.inbox.moveToAppointment(id, "Dentist", categoryId = null, newCategory = "병원")
        assertEquals(listOf("병원"), empty.appointments.categories.map { it.name })
        assertEquals(empty.areas.default.id, empty.appointments.categories.single().areaId)
        undo()
        assertTrue(empty.appointments.categories.isEmpty())
        assertEquals(1, empty.inbox.count)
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
