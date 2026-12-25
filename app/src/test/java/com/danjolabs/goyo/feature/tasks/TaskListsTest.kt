package com.danjolabs.goyo.feature.tasks

import com.danjolabs.goyo.data.GoyoStore
import com.danjolabs.goyo.data.tasks.Task
import com.danjolabs.goyo.feature.tasks.logic.SortMode
import com.danjolabs.goyo.feature.tasks.logic.TaskGroup
import com.danjolabs.goyo.feature.tasks.logic.TaskLists
import com.danjolabs.goyo.feature.tasks.logic.TaskTab
import com.danjolabs.goyo.lib.Id
import com.danjolabs.goyo.lib.sampleId
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TaskListsTest {
    private val store = GoyoStore.withSamples(GoyoStore.CanvasClock)
    private val today = store.today()
    private fun groups(tab: TaskTab, sort: SortMode = SortMode.Custom, area: Id? = null) =
        TaskLists.groups(store.tasks.items, tab, sort, area, today)
    private fun titles(g: TaskGroup) = g.tasks.map { it.title }

    @Test fun noDeadlineIsOneListInCustomOrder() {
        val g = groups(TaskTab.Open).single()
        assertNull(g.label)
        assertEquals(
            listOf(
                "Fix the bike's back brake",
                "Set up the new NAS",
                "Plan Minji's birthday",
                "Clean up the shared drive",
                "Reorganise the photo library",
            ),
            titles(g),
        )
    }

    @Test fun dueHasOverdueOnTopThenDeadlineDays() {
        val gs = groups(TaskTab.Due)
        assertEquals(
            listOf("Overdue · 2", "Today", "Tomorrow", "Dec 11th (Fri) · in 8 days", "Dec 18th (Fri) · in 15 days"),
            gs.map { it.label },
        )
        assertTrue(gs[0].late)
        assertEquals(listOf("Return the library books", "Submit the expense report"), titles(gs[0]))
        assertEquals(listOf("Send invoice to Acme", "Quarterly report draft"), titles(gs[1]))
    }

    @Test fun noTodaySectionWhenNothingIsDueToday() {
        val gs = groups(TaskTab.Due, area = sampleId(1)) // Personal has nothing due today
        assertEquals(listOf("Overdue · 1", "Tomorrow", "Dec 11th (Fri) · in 8 days"), gs.map { it.label })
    }

    @Test fun openAndDueEndWithAnAddRow() {
        assertEquals(listOf(TaskTab.Open, TaskTab.Due), TaskTab.entries.filter { it.adds })
    }

    @Test fun doneIsGroupedByCompletionDayNewestFirst() {
        val gs = groups(TaskTab.Done)
        assertEquals(listOf("Today", "Yesterday", "Nov 30th (Mon)"), gs.map { it.label })
        assertEquals(listOf("Pay the electricity bill", "Prepare the sprint demo"), titles(gs[1]))
    }

    @Test fun archivedIsNewestArchivedFirst() {
        assertEquals(
            listOf("Kitchen renovation quotes", "Redesign the portfolio site", "Learn Japanese"),
            titles(groups(TaskTab.Archived).single()),
        )
    }

    @Test fun restoreKeepsTheDeadlineSoATaskCanComeBackOverdue() {
        store.tasks.restore(sampleId(131))
        val overdue = groups(TaskTab.Due).first()
        assertEquals("Overdue · 3", overdue.label)
        assertEquals("Kitchen renovation quotes", overdue.tasks.first().title) // 5 days late: the latest
    }

    @Test fun areaFilter() {
        assertEquals(listOf("Clean up the shared drive"), titles(groups(TaskTab.Open, area = sampleId(2)).single()))
    }

    @Test fun sortByAddedTime() {
        assertEquals("Reorganise the photo library", titles(groups(TaskTab.Open, SortMode.Recent).single()).first())
        assertEquals("Clean up the shared drive", titles(groups(TaskTab.Open, SortMode.Earliest).single()).first())
    }

    @Test fun dragKeys() {
        assertEquals("open", TaskLists.dragKey(TaskTab.Open, SortMode.Custom))
        assertNull(TaskLists.dragKey(TaskTab.Open, SortMode.Recent))
        assertNull(TaskLists.dragKey(TaskTab.Due, SortMode.Custom))
        assertNull(TaskLists.dragKey(TaskTab.Done, SortMode.Custom))
        assertNull(TaskLists.dragKey(TaskTab.Archived, SortMode.Custom))
    }

    @Test fun reorderMovesToTheTargetsIndex() {
        assertEquals(
            listOf(2, 3, 1, 4).map(::sampleId),
            TaskLists.reorder(listOf(1, 2, 3, 4).map(::sampleId), sampleId(1), sampleId(3)),
        )
        assertEquals(
            listOf(1, 4, 2, 3).map(::sampleId),
            TaskLists.reorder(listOf(1, 2, 3, 4).map(::sampleId), sampleId(4), sampleId(2)),
        )
    }

    @Test fun storeReorderChangesCustomOrder() {
        store.tasks.reorder(sampleId(105), sampleId(101))
        assertEquals("Reorganise the photo library", titles(groups(TaskTab.Open).single()).first())
    }

    @Test fun wording() {
        val d = LocalDate.of(2026, 12, 3)
        assertEquals("1 day late", TaskLists.lateText(d.minusDays(1), d))
        assertEquals("3 days late", TaskLists.lateText(d.minusDays(3), d))
        assertEquals("Dec 5th (Sat) · in 2 days", TaskLists.dueDayLabel(d.plusDays(2), d))
        assertEquals("Jan 1st, 2027 (Fri) · in 29 days", TaskLists.dueDayLabel(LocalDate.of(2027, 1, 1), d))
        assertEquals("Archived Oct 12th", TaskLists.archivedText(LocalDateTime.of(2026, 10, 12, 9, 0), d))
        assertEquals("Archived Oct 12th, 2025", TaskLists.archivedText(LocalDateTime.of(2025, 10, 12, 9, 0), d))
        assertEquals("1 h 30 min", TaskLists.duration(90))
    }

    @Test fun addFromTextStillMakesAnOpenTaskInTheDefaultArea() {
        val t: Task = store.tasks.addFromText("From the inbox", "note")
        assertEquals(sampleId(1), t.areaId)
        assertEquals("From the inbox", titles(groups(TaskTab.Open).single()).last())
        store.tasks.remove(t.id)
        assertNull(store.tasks.get(t.id))
    }
}
