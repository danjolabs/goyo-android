package com.danjolabs.goyo.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalTime

class TaskStoreTest {
    private val store = GoyoStore.withSamples(GoyoStore.CanvasClock)
    private val tasks = store.tasks
    private val today = store.today()

    @Test fun setDeadlineAndDueTimeThenUndo() {
        val undoDate = tasks.setDeadline(101, today.plusDays(2))
        val undoTime = tasks.setDueTime(101, LocalTime.of(9, 30))
        assertEquals(today.plusDays(2), tasks.get(101)!!.deadline)
        assertEquals(LocalTime.of(9, 30), tasks.get(101)!!.dueTime)
        undoTime()
        assertNull(tasks.get(101)!!.dueTime)
        assertEquals(today.plusDays(2), tasks.get(101)!!.deadline)
        undoDate()
        assertNull(tasks.get(101)!!.deadline)
    }

    @Test fun changingTheDeadlineKeepsTheTime() {
        tasks.setDeadline(113, today.plusDays(1))
        assertEquals(LocalTime.of(17, 0), tasks.get(113)!!.dueTime)
    }

    @Test fun clearingTheDeadlineClearsTheTimeAndUndoBringsBothBack() {
        val undo = tasks.setDeadline(113, null)
        assertNull(tasks.get(113)!!.deadline)
        assertNull(tasks.get(113)!!.dueTime)
        undo()
        assertEquals(today, tasks.get(113)!!.deadline)
        assertEquals(LocalTime.of(17, 0), tasks.get(113)!!.dueTime)
    }

    @Test fun clearingTheTimeKeepsTheDeadline() {
        tasks.setDueTime(113, null)
        assertEquals(today, tasks.get(113)!!.deadline)
        assertNull(tasks.get(113)!!.dueTime)
    }

    @Test fun addGoesToTheGivenPersonaElseTheDefault() {
        val work = tasks.personas.first { !it.isDefault }
        assertEquals(work.id, tasks.add("Filtered", deadline = null, personaId = work.id).personaId)
        assertEquals(tasks.defaultPersona.id, tasks.add("All", deadline = null).personaId)
        assertEquals(tasks.defaultPersona.id, tasks.add("Gone", deadline = null, personaId = -1L).personaId)
    }

    @Test fun noTimeWithoutADeadline() {
        tasks.setDueTime(101, LocalTime.of(9, 0))
        assertNull(tasks.get(101)!!.dueTime)
    }
}
