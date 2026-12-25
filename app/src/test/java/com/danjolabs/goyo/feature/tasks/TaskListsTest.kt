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

    @Test fun openIsOneListInCustomOrder() {
        val g = groups(TaskTab.Open).first()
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

    @Test fun dueIsDeadlineDaysFromTodayOn() {
        val gs = groups(TaskTab.Due)
        assertEquals(
            listOf("Today", "Tomorrow", "Dec 11th (Fri) · in 8 days", "Dec 18th (Fri) · in 15 days", "Done"),
            gs.map { it.label },
        )
        assertEquals(listOf("Send invoice to Acme", "Quarterly report draft"), titles(gs[0]))
    }

    @Test fun noTodaySectionWhenNothingIsDueToday() {
        val gs = groups(TaskTab.Due, area = sampleId(1)) // Personal has nothing left to do today
        assertEquals(listOf("Tomorrow", "Dec 11th (Fri) · in 8 days", "Done"), gs.map { it.label })
    }

    @Test fun backlogIsOneListMostLateFirst() {
        val late = store.tasks.add("Late too", deadline = today.minusDays(2))
        val g = groups(TaskTab.Backlog).single()
        assertNull(g.label)
        assertEquals(listOf("Return the library books", late.title, "Submit the expense report"), titles(g))
        assertEquals(titles(g), titles(groups(TaskTab.Backlog, SortMode.Recent).single()))
    }

    @Test fun everyTaskIsInOneTab() {
        fun tab(deadline: LocalDate?, done: Boolean = false, archived: Boolean = false): TaskTab {
            val id = store.tasks.add("t", deadline = deadline).id
            if (done) store.tasks.setCompleted(id, true)
            if (archived) store.tasks.archive(id)
            return TaskTab.entries.single { tab -> groups(tab).any { g -> g.tasks.any { it.id == id } } }
        }
        val yesterday = today.minusDays(1)
        val tomorrow = today.plusDays(1)
        assertEquals(TaskTab.Open, tab(null))
        assertEquals(TaskTab.Open, tab(null, done = true))
        assertEquals(TaskTab.Due, tab(today))
        assertEquals(TaskTab.Due, tab(today, done = true))
        assertEquals(TaskTab.Due, tab(tomorrow))
        assertEquals(TaskTab.Due, tab(tomorrow, done = true))
        assertEquals(TaskTab.Backlog, tab(yesterday))
        assertEquals(TaskTab.Due, tab(yesterday, done = true))
        for (deadline in listOf(null, yesterday, today)) {
            assertEquals(TaskTab.Archived, tab(deadline, archived = true))
        }
    }

    @Test fun finishingABacklogTaskMovesItToDuesDoneSection() {
        store.tasks.setCompleted(sampleId(111), true)
        assertEquals(listOf("Submit the expense report"), titles(groups(TaskTab.Backlog).single()))
        assertTrue("Return the library books" in titles(groups(TaskTab.Due).last()))
        store.tasks.setCompleted(sampleId(111), false)
        assertEquals("Return the library books", titles(groups(TaskTab.Backlog).single()).first())
    }

    @Test fun openAndDueHaveAnAddRow() {
        assertEquals(listOf(TaskTab.Open, TaskTab.Due), TaskTab.entries.filter { it.adds })
    }

    @Test fun doneIsTheLastSectionNewestFirstInAnySort() {
        for (sort in SortMode.entries) {
            val due = groups(TaskTab.Due, sort)
            assertEquals(listOf("Done"), due.filter { it.done }.map { it.label })
            assertEquals(
                listOf("Buy bus card", "Pay the electricity bill", "Prepare the sprint demo"),
                titles(due.last()),
            )
            assertEquals(listOf("Send the wedding RSVP"), titles(groups(TaskTab.Open, sort).last()))
        }
    }

    @Test fun aTabWithNothingInItHasNoGroups() {
        assertEquals(emptyList<TaskGroup>(), groups(TaskTab.Backlog, area = sampleId(3)))
    }

    @Test fun archivedIsNewestArchivedFirst() {
        assertEquals(
            listOf("Kitchen renovation quotes", "Redesign the portfolio site", "Learn Japanese"),
            titles(groups(TaskTab.Archived).single()),
        )
    }

    @Test fun restoreKeepsTheDeadlineSoATaskCanComeBackLate() {
        store.tasks.restore(sampleId(131))
        // 5 days late: the latest
        assertEquals("Kitchen renovation quotes", titles(groups(TaskTab.Backlog).single()).first())
    }

    @Test fun areaFilter() {
        assertEquals(listOf("Clean up the shared drive"), titles(groups(TaskTab.Open, area = sampleId(2)).single()))
    }

    @Test fun sortByAddedTime() {
        assertEquals("Reorganise the photo library", titles(groups(TaskTab.Open, SortMode.Recent).first()).first())
        assertEquals("Clean up the shared drive", titles(groups(TaskTab.Open, SortMode.Earliest).first()).first())
    }

    @Test fun dragKeys() {
        val task = store.tasks.get(sampleId(101))!!
        val done = store.tasks.get(sampleId(124))!!
        assertEquals("open", TaskLists.dragKey(task, TaskTab.Open, SortMode.Custom))
        assertNull(TaskLists.dragKey(done, TaskTab.Open, SortMode.Custom))
        assertNull(TaskLists.dragKey(task, TaskTab.Open, SortMode.Recent))
        for (tab in TaskTab.entries - TaskTab.Open) assertNull(TaskLists.dragKey(task, tab, SortMode.Custom))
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
        assertEquals("Reorganise the photo library", titles(groups(TaskTab.Open).first()).first())
    }

    @Test fun wording() {
        val d = LocalDate.of(2026, 12, 3)
        assertEquals("1 day late", TaskLists.lateText(d.minusDays(1), d))
        assertEquals("3 days late", TaskLists.lateText(d.minusDays(3), d))
        assertEquals("Dec 5th (Sat) · in 2 days", TaskLists.dueDayLabel(d.plusDays(2), d))
        assertEquals("Jan 1st, 2027 (Fri) · in 29 days", TaskLists.dueDayLabel(LocalDate.of(2027, 1, 1), d))
        assertEquals("Archived Oct 12th", TaskLists.archivedText(LocalDateTime.of(2026, 10, 12, 9, 0), d))
        assertEquals("Archived Oct 12th, 2025", TaskLists.archivedText(LocalDateTime.of(2025, 10, 12, 9, 0), d))
        assertEquals("09:05", TaskLists.doneText(d.atTime(9, 5), d))
        assertEquals("Dec 2nd", TaskLists.doneText(d.minusDays(1).atTime(9, 5), d))
        assertEquals("Dec 3rd, 2025", TaskLists.doneText(d.minusYears(1).atTime(9, 5), d))
        assertEquals("1 h 30 min", TaskLists.duration(90))
    }

    @Test fun addFromTextStillMakesAnOpenTaskInTheDefaultArea() {
        val t: Task = store.tasks.addFromText("From the inbox", "note")
        assertEquals(sampleId(1), t.areaId)
        assertEquals("From the inbox", titles(groups(TaskTab.Open).first()).last())
        store.tasks.remove(t.id)
        assertNull(store.tasks.get(t.id))
    }
}
