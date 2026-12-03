package com.danjolabs.goyo.feature.tasks

import com.danjolabs.goyo.data.GoyoStore
import com.danjolabs.goyo.data.Task
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

class TaskListsTest {
    private val store = GoyoStore.withSamples(GoyoStore.CanvasClock)
    private val today = store.today()
    private fun groups(tab: TaskTab, sort: SortMode = SortMode.Custom, persona: Long? = null) =
        TaskLists.groups(store.tasks.items, tab, sort, persona, today)
    private fun titles(g: TaskGroup) = g.tasks.map { it.title }

    @Test fun noDeadlineIsOneListInCustomOrderWithAnAddRow() {
        val g = groups(TaskTab.NoDeadline).single()
        assertNull(g.label)
        assertTrue(g.addRow)
        assertEquals(
            listOf("Fix the bike's back brake", "Set up the new NAS", "Plan Minji's birthday", "Clean up the shared drive", "Reorganise the photo library"),
            titles(g),
        )
    }

    @Test fun dueHasOverdueOnTopThenDeadlineDays() {
        val gs = groups(TaskTab.Due)
        assertEquals(
            listOf("Overdue · 2", "Today", "Tomorrow", "Fri 11 Dec · in 8 days", "Fri 18 Dec · in 15 days"),
            gs.map { it.label },
        )
        assertTrue(gs[0].late)
        assertEquals(listOf("Return the library books", "Submit the expense report"), titles(gs[0]))
        assertTrue(gs[1].addRow)
        assertEquals(listOf("Send invoice to Acme", "Quarterly report draft"), titles(gs[1]))
    }

    @Test fun todayShowsEvenWhenEmpty() {
        val gs = groups(TaskTab.Due, persona = 1) // Personal has nothing due today
        assertEquals("Today", gs[1].label)
        assertTrue(gs[1].tasks.isEmpty())
    }

    @Test fun doneIsGroupedByCompletionDayNewestFirst() {
        val gs = groups(TaskTab.Done)
        assertEquals(listOf("Today", "Yesterday", "Mon 30 Nov"), gs.map { it.label })
        assertEquals(listOf("Pay the electricity bill", "Prepare the sprint demo"), titles(gs[1]))
    }

    @Test fun shelvedIsNewestShelvedFirst() {
        assertEquals(
            listOf("Kitchen renovation quotes", "Redesign the portfolio site", "Learn Japanese"),
            titles(groups(TaskTab.Shelved).single()),
        )
    }

    @Test fun restoreKeepsTheDeadlineSoATaskCanComeBackOverdue() {
        store.tasks.restore(131)
        val overdue = groups(TaskTab.Due).first()
        assertEquals("Overdue · 3", overdue.label)
        assertEquals("Kitchen renovation quotes", overdue.tasks.first().title) // 5 days late: the latest
    }

    @Test fun personaFilter() {
        assertEquals(listOf("Clean up the shared drive"), titles(groups(TaskTab.NoDeadline, persona = 2).single()))
    }

    @Test fun sortByAddedTime() {
        assertEquals("Reorganise the photo library", titles(groups(TaskTab.NoDeadline, SortMode.Recent).single()).first())
        assertEquals("Clean up the shared drive", titles(groups(TaskTab.NoDeadline, SortMode.Earliest).single()).first())
    }

    @Test fun dragKeys() {
        val t = store.tasks.get(113)!!
        assertEquals("due:$today", TaskLists.dragKey(t, TaskTab.Due, SortMode.Custom))
        assertNull(TaskLists.dragKey(t, TaskTab.Due, SortMode.Recent))
        assertNull(TaskLists.dragKey(t, TaskTab.Done, SortMode.Custom))
    }

    @Test fun reorderMovesToTheTargetsIndex() {
        assertEquals(listOf(2L, 3L, 1L, 4L), TaskLists.reorder(listOf(1, 2, 3, 4), 1, 3))
        assertEquals(listOf(1L, 4L, 2L, 3L), TaskLists.reorder(listOf(1, 2, 3, 4), 4, 2))
    }

    @Test fun storeReorderChangesCustomOrder() {
        store.tasks.reorder(105, 101)
        assertEquals("Reorganise the photo library", titles(groups(TaskTab.NoDeadline).single()).first())
    }

    @Test fun wording() {
        val d = LocalDate.of(2026, 12, 3)
        assertEquals("1 day late", TaskLists.lateText(d.minusDays(1), d))
        assertEquals("3 days late", TaskLists.lateText(d.minusDays(3), d))
        assertEquals("Sat 5 Dec · in 2 days", TaskLists.dueDayLabel(d.plusDays(2), d))
        assertEquals("Fri 1 Jan 2027 · in 29 days", TaskLists.dueDayLabel(LocalDate.of(2027, 1, 1), d))
        assertEquals("shelved 12 Oct", TaskLists.shelvedText(LocalDateTime.of(2026, 10, 12, 9, 0), d))
        assertEquals("shelved 12 Oct 2025", TaskLists.shelvedText(LocalDateTime.of(2025, 10, 12, 9, 0), d))
        assertEquals("Due Fri 11 Dec", TaskLists.deadlineChip(d.plusDays(8), d))
        assertEquals("1 h 30 min", TaskLists.duration(90))
    }

    @Test fun addFromTextStillMakesAnOpenTaskInTheDefaultPersona() {
        val t: Task = store.tasks.addFromText("From the inbox", "note")
        assertEquals(1L, t.personaId)
        assertEquals("From the inbox", titles(groups(TaskTab.NoDeadline).single()).last())
        store.tasks.remove(t.id)
        assertNull(store.tasks.get(t.id))
    }
}
