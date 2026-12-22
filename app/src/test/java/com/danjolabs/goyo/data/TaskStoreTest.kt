package com.danjolabs.goyo.data

import com.danjolabs.goyo.data.model.sampleId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalTime

class TaskStoreTest {
    private val store = GoyoStore.withSamples(GoyoStore.CanvasClock)
    private val tasks = store.tasks
    private val today = store.today()

    @Test fun setDeadlineAndDueTimeThenUndo() {
        val undoDate = tasks.setDeadline(sampleId(101), today.plusDays(2))
        val undoTime = tasks.setDueTime(sampleId(101), LocalTime.of(9, 30))
        assertEquals(today.plusDays(2), tasks.get(sampleId(101))!!.deadline)
        assertEquals(LocalTime.of(9, 30), tasks.get(sampleId(101))!!.dueTime)
        undoTime()
        assertNull(tasks.get(sampleId(101))!!.dueTime)
        assertEquals(today.plusDays(2), tasks.get(sampleId(101))!!.deadline)
        undoDate()
        assertNull(tasks.get(sampleId(101))!!.deadline)
    }

    @Test fun editTrimsAndKeepsATitle() {
        val undo = tasks.edit(sampleId(101), "  Fix both brakes ", "Pads are in the garage\n\n")
        assertEquals("Fix both brakes", tasks.get(sampleId(101))!!.title)
        assertEquals("Pads are in the garage", tasks.get(sampleId(101))!!.description)
        tasks.edit(sampleId(101), " ", "Gone")
        assertEquals("Fix both brakes", tasks.get(sampleId(101))!!.title)
        assertEquals("Pads are in the garage", tasks.get(sampleId(101))!!.description)
        undo()
        assertEquals("Fix the bike's back brake", tasks.get(sampleId(101))!!.title)
        assertEquals("", tasks.get(sampleId(101))!!.description)
    }

    @Test fun changingTheDeadlineKeepsTheTime() {
        tasks.setDeadline(sampleId(113), today.plusDays(1))
        assertEquals(LocalTime.of(17, 0), tasks.get(sampleId(113))!!.dueTime)
    }

    @Test fun clearingTheDeadlineClearsTheTimeAndUndoBringsBothBack() {
        val undo = tasks.setDeadline(sampleId(113), null)
        assertNull(tasks.get(sampleId(113))!!.deadline)
        assertNull(tasks.get(sampleId(113))!!.dueTime)
        undo()
        assertEquals(today, tasks.get(sampleId(113))!!.deadline)
        assertEquals(LocalTime.of(17, 0), tasks.get(sampleId(113))!!.dueTime)
    }

    @Test fun clearingTheTimeKeepsTheDeadline() {
        tasks.setDueTime(sampleId(113), null)
        assertEquals(today, tasks.get(sampleId(113))!!.deadline)
        assertNull(tasks.get(sampleId(113))!!.dueTime)
    }

    @Test fun addGoesToTheGivenPersonaElseTheDefault() {
        val work = tasks.personas.first { !tasks.isDefault(it) }
        assertEquals(work.id, tasks.add("Filtered", deadline = null, personaId = work.id).personaId)
        assertEquals(tasks.defaultPersona.id, tasks.add("All", deadline = null).personaId)
        assertEquals(tasks.defaultPersona.id, tasks.add("Gone", deadline = null, personaId = "missing").personaId)
    }

    @Test fun noTimeWithoutADeadline() {
        tasks.setDueTime(sampleId(101), LocalTime.of(9, 0))
        assertNull(tasks.get(sampleId(101))!!.dueTime)
    }
}
