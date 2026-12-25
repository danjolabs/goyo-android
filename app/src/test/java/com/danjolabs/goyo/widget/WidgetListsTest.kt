package com.danjolabs.goyo.widget

import com.danjolabs.goyo.data.GoyoStore
import com.danjolabs.goyo.data.appointments.Appointment
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Test

class WidgetListsTest {
    /** The canvas today: Thu 3 Dec 2026, 10:00. */
    private val store = GoyoStore.empty(GoyoStore.CanvasClock)
    private val today = LocalDate.of(2026, 12, 3)

    private fun visit(groupId: String, date: LocalDate, time: LocalTime? = null, end: LocalDateTime? = null) =
        Appointment(store.nextId(), groupId, date, time, endAt = end, createdAt = store.moment()).also {
            store.appointments.items.add(it)
        }

    @Test fun inboxIsNewestFirst() {
        store.inbox.add("first")
        store.inbox.add("second")
        assertEquals(listOf("second", "first"), WidgetLists.inbox(store).map { it.title })
    }

    @Test fun tasksAreOverdueThenEachDueDayWithDoneAndUndatedLeftOut() {
        store.tasks.add("late", deadline = today.minusDays(2))
        store.tasks.add("later", deadline = today.minusDays(5))
        store.tasks.add("today", deadline = today)
        store.tasks.add("tomorrow", deadline = today.plusDays(1))
        store.tasks.add("someday", deadline = null)
        val done = store.tasks.add("done today", deadline = today)
        store.tasks.setCompleted(done.id, true)
        val doneLate = store.tasks.add("done late", deadline = today.minusDays(3))
        store.tasks.setCompleted(doneLate.id, true)
        val groups = WidgetLists.tasks(store)
        assertEquals(listOf("Overdue · 2", "Today", "Tomorrow"), groups.map { it.label })
        assertEquals(
            listOf(listOf("later", "late"), listOf("today"), listOf("tomorrow")),
            groups.map { g ->
                g.tasks.map { it.title }
            },
        )
        assertEquals(true, groups.first().late)
    }

    @Test fun appointmentsAreUpcomingOnlySoonestFirstWithTheirGroup() {
        val category = store.appointments.addCategory("Health", store.areas.default.id)
        val dentist = store.appointments.addGroup(category.id, "Dentist")
        val eyes = store.appointments.addGroup(category.id, "Eye check")
        visit(dentist.id, today, LocalTime.of(9, 0)) // passed this morning
        val later = visit(dentist.id, today.plusDays(7))
        val soon = visit(eyes.id, today, LocalTime.of(15, 0))
        val rows = WidgetLists.appointments(store)
        assertEquals(listOf(soon.id, later.id), rows.map { it.visit.id })
        assertEquals(listOf("Eye check", "Dentist"), rows.map { it.group.title })
    }

    @Test fun memosAreAllOfThemPinnedFirst() {
        store.memos.addFromText("Unpinned", "")
        val a = store.memos.addFromText("Wi-Fi", "pw: 1234")
        store.memos.togglePin(a.id)
        assertEquals(listOf("Wi-Fi", "Unpinned"), WidgetLists.memos(store).map { it.title })
    }

    @Test fun nextChangeIsMidnightOrTheNextAppointmentToPass() {
        val now = store.now()
        assertEquals(today.plusDays(1).atStartOfDay(), WidgetLists.nextChange(store, now))
        val category = store.appointments.addCategory("Health", store.areas.default.id)
        val group = store.appointments.addGroup(category.id, "Dentist")
        visit(group.id, today, LocalTime.of(15, 0), end = today.atTime(16, 0))
        assertEquals(today.atTime(16, 0), WidgetLists.nextChange(store, now))
    }
}
