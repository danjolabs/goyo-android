package com.danjolabs.goyo.today

import com.danjolabs.goyo.data.GoyoStore
import com.danjolabs.goyo.feature.today.TodayCalendar
import com.danjolabs.goyo.feature.today.TodayFormats
import com.danjolabs.goyo.feature.today.TodayTasks
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth

class TodayModelTest {
    private val store = GoyoStore.withSamples(GoyoStore.CanvasClock)
    private val today = store.today() // Thu 3 Dec 2026
    private val tasks get() = store.tasks.items.toList()
    private fun d(day: Int, month: Int = 12, year: Int = 2026) = LocalDate.of(year, month, day)

    @Test fun weekIsSundayFirst() {
        assertEquals((29..30).map { d(it, 11) } + (1..5).map { d(it) }, TodayCalendar.week(today))
        assertEquals(d(6), TodayCalendar.weekStart(d(6)))
        assertEquals(d(6), TodayCalendar.weekStart(d(12)))
    }

    @Test fun monthGridHasSixRowsFromTheSundayBeforeThe1st() {
        val g = TodayCalendar.monthGrid(YearMonth.of(2026, 12))
        assertEquals(6, g.size)
        assertTrue(g.all { it.size == 7 })
        assertEquals(d(29, 11), g.first().first())
        assertEquals(d(9, 1, 2027), g.last().last())
        assertEquals(0, TodayCalendar.rowOf(today))
        assertEquals(4, TodayCalendar.rowOf(d(31)))
        // A month starting on a Sunday starts on its 1st (Nov 2026).
        assertEquals(d(1, 11), TodayCalendar.monthGrid(YearMonth.of(2026, 11)).first().first())
    }

    @Test fun swipingStepsAWeekOrAMonth() {
        assertEquals(d(10), TodayCalendar.step(today, forward = true, month = false))
        assertEquals(d(26, 11), TodayCalendar.step(today, forward = false, month = false))
        assertEquals(d(3, 1, 2027), TodayCalendar.step(today, forward = true, month = true))
        assertEquals(d(28, 2, 2027), TodayCalendar.step(d(31, 1, 2027), forward = true, month = true))
    }

    @Test fun titleIsMonthAndOrdinal() {
        assertEquals("December 3rd", TodayFormats.title(today, today))
        assertEquals("December 4th", TodayFormats.title(d(4), today))
        assertEquals("January 1st 2027", TodayFormats.title(d(1, 1, 2027), today))
        assertEquals(
            listOf("1st", "2nd", "3rd", "4th", "11th", "12th", "13th", "21st", "22nd", "23rd", "31st"),
            listOf(1, 2, 3, 4, 11, 12, 13, 21, 22, 23, 31).map(TodayFormats::ordinal),
        )
        assertEquals("09", TodayFormats.hour(9))
        assertEquals("17:00", TodayFormats.time(LocalTime.of(17, 0)))
    }

    @Test fun todayHasOverdueThenDueWithTimedFirstAndDoneLast() {
        val page = TodayTasks.page(tasks, today, today)
        assertEquals(listOf("Return the library books", "Submit the expense report"), page.overdue.map { it.title })
        assertEquals(listOf("Send invoice to Acme", "Quarterly report draft", "Buy bus card"), page.due.map { it.title })
        assertEquals(4, page.openCount) // the done Buy bus card is listed, not counted
    }

    @Test fun anotherDayHasNoOverdue() {
        val page = TodayTasks.page(tasks, d(4), today)
        assertTrue(page.overdue.isEmpty())
        assertEquals(listOf("Call the bank", "Book the car service", "Pick up dry cleaning"), page.due.map { it.title })
        assertEquals(3, page.openCount)
    }

    @Test fun timedTasksGoOnTheGridTheRestInTheDueStrip() {
        assertEquals(listOf("Send invoice to Acme"), TodayTasks.timed(tasks, today).map { it.title })
        assertEquals(listOf("Quarterly report draft", "Buy bus card"), TodayTasks.untimed(tasks, today).map { it.title })
        assertEquals(listOf("Call the bank"), TodayTasks.timed(tasks, d(4)).map { it.title })
    }

    @Test fun archivedTasksAreLeftOut() {
        store.tasks.archive(114)
        assertFalse(TodayTasks.untimed(tasks, today).any { it.id == 114L })
        assertFalse(TodayTasks.page(tasks, today, today).due.any { it.id == 114L })
    }

    @Test fun dotsMarkDeadlineDays() {
        val days = TodayTasks.deadlineDays(tasks)
        assertTrue(today in days)
        assertTrue(d(4) in days)
        assertTrue(d(11) in days)
        assertFalse(d(5) in days)
        assertFalse(d(28, 11) in days) // Kitchen renovation quotes is archived
    }

    @Test fun clearingTheDeadlineClearsTheDueTime() {
        store.tasks.setDeadline(113, null)
        assertEquals(null, store.tasks.get(113)!!.dueTime)
    }
}
