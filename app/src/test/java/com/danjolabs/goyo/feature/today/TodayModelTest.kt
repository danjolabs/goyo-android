package com.danjolabs.goyo.feature.today

import com.danjolabs.goyo.data.GoyoStore
import com.danjolabs.goyo.data.appointments.AppointmentGroup
import com.danjolabs.goyo.data.tasks.Task
import com.danjolabs.goyo.feature.appointments.components.areaColor
import com.danjolabs.goyo.feature.today.logic.BlockLine
import com.danjolabs.goyo.feature.today.logic.BlockText
import com.danjolabs.goyo.feature.today.logic.DAY_TASK_LAYOUT
import com.danjolabs.goyo.feature.today.logic.DayAppointments
import com.danjolabs.goyo.feature.today.logic.DayGridLayout
import com.danjolabs.goyo.feature.today.logic.DayMarks
import com.danjolabs.goyo.feature.today.logic.DayTaskLayout
import com.danjolabs.goyo.feature.today.logic.GridZoom
import com.danjolabs.goyo.feature.today.logic.TASK_ROW_DP
import com.danjolabs.goyo.feature.today.logic.TodayAppointments
import com.danjolabs.goyo.feature.today.logic.TodayCalendar
import com.danjolabs.goyo.feature.today.logic.TodayFormats
import com.danjolabs.goyo.feature.today.logic.TodayState
import com.danjolabs.goyo.feature.today.logic.TodayTasks
import com.danjolabs.goyo.feature.today.logic.WeekDots
import com.danjolabs.goyo.lib.Id
import com.danjolabs.goyo.lib.sampleId
import com.danjolabs.goyo.ui.Formats
import com.danjolabs.goyo.ui.theme.AreaColor
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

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
        assertEquals("11:00–12:00", TodayFormats.timeRange(today.atTime(11, 0), today.atTime(12, 0)))
        assertEquals("22:00–01:30 +1d", TodayFormats.timeRange(today.atTime(22, 0), d(4).atTime(1, 30)))
        assertEquals("11:00", TodayFormats.timeRange(today.atTime(11, 0), null))
        assertEquals("December 3rd", Formats.dayTitle(today, today))
        assertEquals("December 4th", Formats.dayTitle(d(4), today))
        assertEquals("January 1st, 2027", Formats.dayTitle(d(1, 1, 2027), today))
        assertEquals(
            listOf("1st", "2nd", "3rd", "4th", "11th", "12th", "13th", "21st", "22nd", "23rd", "31st"),
            listOf(1, 2, 3, 4, 11, 12, 13, 21, 22, 23, 31).map(Formats::ordinal),
        )
        assertEquals("09", TodayFormats.hour(9))
        assertEquals("17:00", TodayFormats.time(LocalTime.of(17, 0)))
    }

    @Test fun todayHasOverdueThenDueWithTimedFirstAndDoneLast() {
        val page = TodayTasks.page(tasks, today, today)
        assertEquals(listOf("Return the library books", "Submit the expense report"), page.overdue.map { it.title })
        assertEquals(
            listOf("Send invoice to Acme", "Quarterly report draft", "Buy bus card"),
            page.due.map {
                it.title
            },
        )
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
        assertEquals(
            listOf("Quarterly report draft", "Buy bus card"),
            TodayTasks.untimed(tasks, today).map {
                it.title
            },
        )
        assertEquals(listOf("Call the bank"), TodayTasks.timed(tasks, d(4)).map { it.title })
    }

    @Test fun archivedTasksAreLeftOut() {
        store.tasks.archive(sampleId(114))
        assertFalse(TodayTasks.untimed(tasks, today).any { it.id == sampleId(114) })
        assertFalse(TodayTasks.page(tasks, today, today).due.any { it.id == sampleId(114) })
    }

    @Test fun clearingTheDeadlineClearsTheDueTime() {
        store.tasks.setDeadline(sampleId(113), null)
        assertEquals(null, store.tasks.get(sampleId(113))!!.dueTime)
    }

    // Appointments (samples: 피부과 Fri 11 Dec 10:30–11:15, 머리 Sat 12 Dec 11:00–12:00, 치과 Tue 15 Dec
    // 15:00–16:00; 병원 is Health, green; 미용 is Personal, blue).
    private val appts = store.appointments
    private val colorOf = { g: AppointmentGroup -> areaColor(store, appts.category(g.categoryId)) }
    private fun on(day: LocalDate, now: LocalDateTime = store.now()): DayAppointments =
        TodayAppointments.on(appts.items.toList(), appts::group, colorOf, day, now)

    @Test fun appointmentsOnADaySplitIntoAllDayAndTimedByTime() {
        val dec11 = on(d(11))
        assertEquals(emptyList<Any>(), dec11.allDay)
        assertEquals(listOf("피부과 - DDD 피부과"), dec11.timed.map { it.title })
        assertEquals(AreaColor.Green, dec11.timed.single().color)
        assertEquals(AreaColor.Blue, on(d(12)).timed.single().color)

        appts.addVisit(sampleId(312), d(11), note = "Drops")
        appts.addVisit(sampleId(315), d(11), LocalTime.of(9, 0))
        appts.addVisit(sampleId(311), d(11))
        val more = on(d(11))
        assertEquals(listOf("안과 - BBB 안과", "치과 - AAA 치과"), more.allDay.map { it.title }) // date-only ones as stored
        assertEquals(listOf("머리 - CCC 헤어", "피부과 - DDD 피부과"), more.timed.map { it.title }) // 09:00, 10:30
        assertTrue(on(today).allDay.isEmpty() && on(today).timed.isEmpty())
    }

    @Test fun passedAppointmentsAreMarked() {
        appts.addVisit(sampleId(312), today)
        appts.addVisit(sampleId(311), today, LocalTime.of(9, 0))
        appts.addVisit(sampleId(313), today, LocalTime.of(11, 0))
        val day = on(today, today.atTime(10, 0))
        assertFalse(day.allDay.single().passed) // a date-only one passes at the end of its day
        assertEquals(listOf(true, false), day.timed.map { it.passed })
        assertTrue(on(today, d(4).atTime(0, 0)).allDay.single().passed)
    }

    @Test fun overlappingBlocksShareTheWidth() {
        appts.addVisit(sampleId(311), d(11), LocalTime.of(10, 0)) // overlaps 피부과 10:30
        appts.addVisit(sampleId(312), d(11), LocalTime.of(11, 0)) // overlaps 피부과, not 10:00: reuses lane 0
        appts.addVisit(sampleId(315), d(11), LocalTime.of(14, 0)) // alone
        val slots = TodayAppointments.lanes(on(d(11)).timed)
        assertEquals(
            listOf(
                Triple("치과 - AAA 치과", 0, 2),
                Triple("피부과 - DDD 피부과", 1, 2),
                Triple("안과 - BBB 안과", 0, 2),
                Triple("머리 - CCC 헤어", 0, 1),
            ),
            slots.map { Triple(it.item.title, it.lane, it.lanes) },
        )
        // 피부과 runs 10:30–11:15 (its end); the others have none and are a nominal hour.
        assertEquals(
            listOf(10 * 60 to 11 * 60, 10 * 60 + 30 to 11 * 60 + 15),
            slots.take(2).map {
                TodayAppointments.startMinute(it.item) to TodayAppointments.endMinute(it.item)
            },
        )
        // A block late in the evening is cut at midnight.
        appts.addVisit(sampleId(313), d(20), LocalTime.of(23, 30))
        assertEquals(24 * 60, TodayAppointments.endMinute(on(d(20)).timed.single()))
    }

    @Test fun anOvernightAppointmentIsOnTheGridOnBothDays() {
        appts.addVisit(sampleId(313), d(11), LocalTime.of(22, 0), "Night shift", end = d(12).atTime(1, 30))
        val first = on(d(11)).timed.last()
        assertEquals("Night shift", first.appointment.note)
        assertEquals(22 * 60 to 24 * 60, first.startMinute to first.endMinute)
        val second = on(d(12)).timed.first() // before 머리 at 11:00
        assertEquals("Night shift", second.appointment.note)
        assertEquals(0 to 90, second.startMinute to second.endMinute)
        assertTrue(on(d(12)).allDay.isEmpty())
        assertTrue(on(d(13)).timed.isEmpty())
        // Passed per its end, on both days.
        assertFalse(on(d(11), d(12).atTime(1, 0)).timed.last().passed)
        assertFalse(on(d(12), d(12).atTime(1, 0)).timed.first().passed)
        assertTrue(on(d(12), d(12).atTime(1, 30)).timed.first().passed)
        // Lanes are per day: on the 12th it doesn't overlap 머리 at 11:00.
        assertEquals(listOf(1, 1), TodayAppointments.lanes(on(d(12)).timed).map { it.lanes })
    }

    @Test fun aMultiDayAppointmentFillsTheAllDayStripOnTheDaysBetween() {
        appts.addVisit(sampleId(313), d(20), LocalTime.of(18, 0), "Trip", end = d(23).atTime(9, 0))
        appts.addVisit(sampleId(312), d(21), note = "Drops") // date-only: first in the strip
        assertEquals(18 * 60 to 24 * 60, on(d(20)).timed.single().let { it.startMinute to it.endMinute })
        assertTrue(on(d(20)).allDay.isEmpty())
        assertEquals(listOf("Drops", "Trip"), on(d(21)).allDay.map { it.appointment.note })
        assertTrue(on(d(21)).timed.isEmpty())
        assertEquals(listOf("Trip"), on(d(22)).allDay.map { it.appointment.note })
        assertEquals(0 to 9 * 60, on(d(23)).timed.single().let { it.startMinute to it.endMinute })
        assertTrue(on(d(24)).let { it.allDay.isEmpty() && it.timed.isEmpty() })
        // One ending at midnight isn't on the next day.
        appts.addVisit(sampleId(313), d(26), LocalTime.of(20, 0), "Late", end = d(27).atStartOfDay())
        assertEquals(20 * 60 to 24 * 60, on(d(26)).timed.single().let { it.startMinute to it.endMinute })
        assertTrue(on(d(27)).timed.isEmpty() && on(d(27)).allDay.isEmpty())
        // Each day it covers gets its dot.
        store.tasks.items.clear()
        val days = WeekDots.marks(appts.items.toList(), appts::group, colorOf, emptyList()) { AreaColor.Gray }
        assertEquals(listOf(20, 21, 22, 23, 26).map { d(it) }.toSet(), days.keys.filter { it >= d(20) }.toSet())
    }

    private val taskColor = { t: Task -> store.areas.get(t.areaId)!!.color }
    private fun marks() = WeekDots.marks(appts.items.toList(), appts::group, colorOf, tasks, taskColor)

    @Test fun dotsMarkAppointmentDaysOnePerColour() {
        store.tasks.items.clear()
        appts.addVisit(sampleId(315), d(11)) // date-only 머리 (blue) comes before 피부과 (green) at 10:30
        appts.addVisit(sampleId(312), d(11), LocalTime.of(16, 0)) // 안과, green again: no second green dot
        val days = marks()
        assertEquals(DayMarks(listOf(AreaColor.Blue, AreaColor.Green), 3, 0), days[d(11)])
        assertEquals(DayMarks(listOf(AreaColor.Blue), 1, 0), days[d(12)])
        assertEquals(DayMarks(listOf(AreaColor.Green), 1, 0), days[d(15)])
        assertFalse(today in days)
    }

    @Test fun dotsAddTheColoursOfOpenTasksDueAfterTheAppointments() {
        // Areas: Personal (blue, default), Work (gray), Family (brown), Health (green).
        val (personal, work, family) = store.areas.items.take(3).map { it.id }
        store.tasks.items.clear()
        fun task(title: String, area: Id, day: LocalDate, at: LocalTime? = null) =
            store.tasks.add(title, deadline = day).also { t ->
                store.tasks.update(t.id) { it.copy(areaId = area, dueTime = at) }
            }
        // The 11th: 피부과 (green) at 10:30; a Family task untimed, a Work task at 18:00, a Personal one.
        task("Untimed family", family, d(11))
        task("Evening work", work, d(11), LocalTime.of(18, 0))
        task("Personal", personal, d(11))
        val done = task("Done family", family, d(5))
        store.tasks.setCompleted(done.id, true)
        val archived = task("Archived work", work, d(6))
        store.tasks.archive(archived.id)
        task("Only a task", work, d(7))
        val days = marks()
        // Appointments first, then tasks: timed first, then the custom order. No cap.
        assertEquals(
            DayMarks(listOf(AreaColor.Green, AreaColor.Gray, AreaColor.Brown, AreaColor.Blue), 1, 3),
            days[d(11)],
        )
        assertEquals(DayMarks(listOf(AreaColor.Gray), 0, 1), days[d(7)])
        assertFalse(d(5) in days) // completed tasks don't count
        assertFalse(d(6) in days) // nor archived ones
        // A colour shared by an appointment and a task is one dot.
        task("Blue on the 12th", personal, d(12))
        assertEquals(DayMarks(listOf(AreaColor.Blue), 1, 1), marks()[d(12)])
        // All five colours: five dots.
        appts.addVisit(sampleId(311), d(11)) // green again
        val purple = store.areas.items.first().copy(id = sampleId(99), name = "Purple", color = AreaColor.Purple)
        store.areas.items.add(purple)
        task("Purple", purple.id, d(11))
        assertEquals(5, marks()[d(11)]!!.colors.size)
    }

    @Test fun dotsDescribeWhatIsOnTheDay() {
        assertEquals("Has 2 appointments and 3 tasks due", WeekDots.description(DayMarks(listOf(AreaColor.Blue), 2, 3)))
        assertEquals("Has 1 appointment", WeekDots.description(DayMarks(listOf(AreaColor.Blue), 1, 0)))
        assertEquals("Has 1 task due", WeekDots.description(DayMarks(listOf(AreaColor.Blue), 0, 1)))
        assertEquals("Has 1 appointment and 1 task due", WeekDots.description(DayMarks(listOf(AreaColor.Blue), 1, 1)))
        assertNull(WeekDots.description(null))
    }

    // The day column's layout: 피부과 10:30–11:15 on the 11th, with more added per test.
    private fun timedTask(title: String, day: LocalDate, at: LocalTime) =
        store.tasks.add(title, deadline = day).also { t -> store.tasks.update(t.id) { it.copy(dueTime = at) } }
            .let { store.tasks.get(it.id)!! }

    private fun grid(day: LocalDate, tasks: List<Task>?, layout: DayTaskLayout) =
        DayGridLayout.of(TodayAppointments.lanes(on(day).timed), tasks, layout)

    @Test fun splitOnOverlapSplitsOnlyWhereATaskFallsInABlock() {
        appts.addVisit(sampleId(311), d(11), LocalTime.of(14, 0)) // 치과 14:00, nominal hour to 15:00
        val inBlock = timedTask("In 피부과", d(11), LocalTime.of(10, 45))
        val after = timedTask("After 피부과", d(11), LocalTime.of(11, 30)) // its row starts below the block's end
        val inNominal = timedTask("In the nominal hour", d(11), LocalTime.of(14, 59))
        val atStart = timedTask("At 치과's start", d(11), LocalTime.of(14, 0))
        val g = grid(d(11), listOf(inBlock, after, inNominal, atStart), DayTaskLayout.SplitOnOverlap)
        assertEquals(listOf(true, false, true, true), g.tasks.map { it.half })
        assertEquals(
            listOf("피부과 - DDD 피부과" to true, "치과 - AAA 치과" to true),
            g.blocks.map {
                it.slot.item.title to it.half
            },
        )
        // Without the tasks in 치과, it takes the full width.
        val g2 = grid(d(11), listOf(inBlock, after), DayTaskLayout.SplitOnOverlap)
        assertEquals(listOf(true, false), g2.blocks.map { it.half })
        // No tasks at all: every block full width.
        assertTrue(grid(d(11), emptyList(), DayTaskLayout.SplitOnOverlap).blocks.none { it.half })
    }

    @Test fun aTaskWhoseRowReachesIntoABlockSplits() {
        // 피부과 ends 11:15; a task at its end has the upper half of its row in the block.
        val atEnd = timedTask("At 피부과's end", d(11), LocalTime.of(11, 15))
        val g = grid(d(11), listOf(atEnd), DayTaskLayout.SplitOnOverlap)
        assertTrue(g.tasks.single().half && g.blocks.single().half)
    }

    @Test fun tasksAtTheSameTimeStack() {
        val row = TASK_ROW_DP.toFloat()
        assertEquals(listOf(0f, row, 2 * row), DayGridLayout.rowDrops(listOf(17 * 60, 17 * 60, 17 * 60)))
        // 15 minutes is 13 dp: the second row moves down by the 11 dp it would overlap.
        assertEquals(listOf(0f, row - 13f), DayGridLayout.rowDrops(listOf(17 * 60, 17 * 60 + 15)))
        // Far enough apart: no change; a stack pushes the next one down only if it reaches it.
        assertEquals(listOf(0f, 0f), DayGridLayout.rowDrops(listOf(9 * 60, 10 * 60)))
        val drops = DayGridLayout.rowDrops(listOf(17 * 60, 17 * 60, 17 * 60 + 30, 19 * 60))
        assertEquals(listOf(0f, row, row * 2 - 26f, 0f), drops)
    }

    @Test fun aStackedTaskPushedIntoABlockSplits() {
        appts.addVisit(sampleId(311), d(11), LocalTime.of(17, 30)) // 치과 17:30–18:30
        val first = timedTask("First", d(11), LocalTime.of(17, 0))
        val second = timedTask("Second", d(11), LocalTime.of(17, 0))
        val third = timedTask("Third", d(11), LocalTime.of(17, 0))
        val g = grid(d(11), listOf(first, second, third), DayTaskLayout.SplitOnOverlap)
        // Each row 24 dp below the last: the second's reaches past 17:30, so it and the third overlap 치과.
        // The first is clear of it, but shares its line and time with them.
        assertEquals(listOf(0f, 24f, 48f), g.tasks.map { it.drop })
        assertEquals(listOf(true, true, true), g.tasks.map { it.half })
        assertEquals(listOf(false, true), g.blocks.map { it.half })
    }

    @Test fun onlyTheFirstOfTheTasksAtATimeLeads() {
        val tasks = listOf(17 to 0, 17 to 15, 17 to 0, 9 to 0).mapIndexed { i, (hour, minute) ->
            timedTask("Task $i", d(20), LocalTime.of(hour, minute))
        }
        for (layout in DayTaskLayout.entries) {
            assertEquals(listOf(true, true, false, true), grid(d(20), tasks, layout).tasks.map { it.leads })
        }
    }

    @Test fun aNarrowBlockShowsTheTimeThenTheTitle() {
        fun lines(text: Float, title: Float = 120f, time: Float = 70f, fit: Int = 2, note: Boolean = true) =
            BlockText.lines(text, title, time, gap = 4f, linesThatFit = fit, hasNote = note)
        // Wide: the title (cut) beside the time, then the note.
        assertEquals(listOf(BlockLine.TitleAndTime, BlockLine.Note), lines(300f))
        assertEquals(listOf(BlockLine.TitleAndTime, BlockLine.Note), lines(70f + 4f + BlockText.MIN_TITLE_DP))
        assertEquals(listOf(BlockLine.TitleAndTime), lines(300f, note = false))
        // A short title that fits whole beside the time keeps the block wide.
        assertEquals(listOf(BlockLine.TitleAndTime, BlockLine.Note), lines(110f, title = 30f))
        // Narrow: the time, then the title; no note.
        assertEquals(listOf(BlockLine.Time, BlockLine.Title), lines(70f + 4f + BlockText.MIN_TITLE_DP - 1f))
        assertEquals(listOf(BlockLine.Time, BlockLine.Title), lines(50f))
        // Too short for two lines: the first line only.
        assertEquals(listOf(BlockLine.TitleAndTime), lines(300f, fit = 1))
        assertEquals(listOf(BlockLine.Time), lines(50f, fit = 1))
        // Too thin for any text: a bare block.
        assertEquals(listOf(BlockLine.Time, BlockLine.Title), lines(BlockText.MIN_TEXT_DP))
        assertEquals(emptyList<BlockLine>(), lines(BlockText.MIN_TEXT_DP - 1f))
    }

    @Test fun splitOnOverlapKeepsOverlappingBlocksTogether() {
        appts.addVisit(sampleId(311), d(11), LocalTime.of(11, 0)) // overlaps 피부과 10:30–11:15: one run, two lanes
        appts.addVisit(sampleId(312), d(11), LocalTime.of(16, 0)) // a run of its own
        val task = timedTask("Both", d(11), LocalTime.of(11, 5)) // in both blocks
        val g = grid(d(11), listOf(task), DayTaskLayout.SplitOnOverlap)
        assertEquals(listOf(true), g.tasks.map { it.half })
        assertEquals(
            listOf(Triple(0, 2, true), Triple(1, 2, true), Triple(0, 1, false)),
            g.blocks.map {
                Triple(it.slot.lane, it.slot.lanes, it.half)
            },
        )
        // A task in only one of two overlapping blocks still moves the whole run to the left half.
        val early = timedTask("Early", d(11), LocalTime.of(10, 40))
        assertEquals(
            listOf(true, true, false),
            grid(d(11), listOf(early), DayTaskLayout.SplitOnOverlap).blocks.map {
                it.half
            },
        )
    }

    @Test fun anOvernightBlockSplitsForATaskAfterMidnight() {
        appts.addVisit(sampleId(313), d(20), LocalTime.of(22, 0), end = d(21).atTime(1, 30))
        val late = timedTask("Late", d(21), LocalTime.of(1, 0))
        val later = timedTask("Later", d(21), LocalTime.of(2, 0))
        val g = grid(d(21), listOf(late, later), DayTaskLayout.SplitOnOverlap)
        assertEquals(listOf(true, false), g.tasks.map { it.half })
        assertTrue(g.blocks.single().half)
    }

    @Test fun alwaysSplitPutsBlocksLeftAndTasksRight() {
        val far = timedTask("Far from 피부과", d(11), LocalTime.of(18, 0))
        val g = grid(d(11), listOf(far), DayTaskLayout.AlwaysSplit)
        assertTrue(g.tasks.single().half)
        assertTrue(g.blocks.single().half)
        // As before: with the tasks shown, the blocks keep to the left half even without any.
        assertTrue(grid(d(11), emptyList(), DayTaskLayout.AlwaysSplit).blocks.single().half)
    }

    @Test fun withTheCarouselOpenBlocksTakeTheWholeArea() {
        for (layout in DayTaskLayout.entries) {
            val g = grid(d(11), null, layout)
            assertTrue(g.tasks.isEmpty())
            assertFalse(g.blocks.single().half)
        }
        assertEquals(DayTaskLayout.SplitOnOverlap, DAY_TASK_LAYOUT)
    }

    // Zoom: the hour height runs from half to twice the canvas's 52 dp.
    @Test fun theZoomStaysBetweenHalfAndTwiceTheUsualHour() {
        assertEquals(52f, GridZoom.DEFAULT)
        assertEquals(26f, GridZoom.clamp(10f))
        assertEquals(104f, GridZoom.clamp(500f))
        assertEquals(70f, GridZoom.clamp(70f))
        assertEquals(2, GridZoom.labelStep(26f))
        assertEquals(2, GridZoom.labelStep(35.9f))
        assertEquals(1, GridZoom.labelStep(36f))
        assertEquals(1, GridZoom.labelStep(104f))
    }

    @Test fun aPositionOnTheGridScalesWithTheHour() {
        for (hour in listOf(26f, 52f, 78f, 104f)) {
            assertEquals(hour, DayGridLayout.y(60, hour), 0.001f)
            assertEquals(hour * 13.5f, DayGridLayout.y(13 * 60 + 30, hour), 0.001f)
        }
        assertEquals(DayGridLayout.y(600), DayGridLayout.y(600, GridZoom.DEFAULT))
    }

    @Test fun tasksStackByTheirRowsWhateverTheZoom() {
        val row = TASK_ROW_DP.toFloat()
        // 15 minutes apart: 26 dp at twice the zoom, so the rows no longer overlap.
        assertEquals(listOf(0f, 0f), DayGridLayout.rowDrops(listOf(17 * 60, 17 * 60 + 15), 104f))
        // Zoomed out, 15 minutes is 6.5 dp, so the second row drops by the 17.5 dp it would overlap.
        assertEquals(listOf(0f, row - 6.5f), DayGridLayout.rowDrops(listOf(17 * 60, 17 * 60 + 15), 26f))
        // At the same time they stack a row apart at any zoom.
        for (hour in listOf(26f, 52f, 104f)) {
            assertEquals(listOf(0f, row, 2 * row), DayGridLayout.rowDrops(listOf(600, 600, 600), hour))
        }
        // Zoomed out, an hour apart (26 dp) is still clear; half an hour (13 dp) drops the second by 11.
        assertEquals(listOf(0f, 0f), DayGridLayout.rowDrops(listOf(9 * 60, 10 * 60), 26f))
        assertEquals(listOf(0f, row - 13f), DayGridLayout.rowDrops(listOf(9 * 60, 9 * 60 + 30), 26f))
    }

    @Test fun aTaskSplitsOnlyWhereItsRowMeetsABlockAtThatZoom() {
        // 피부과 ends 11:15; a task at 11:30 is clear of it at the usual zoom, but zoomed out its row reaches back
        // into the block (15 minutes is 6.5 dp, less than half a row).
        val after = timedTask("After 피부과", d(11), LocalTime.of(11, 30))
        assertFalse(grid(d(11), listOf(after), DayTaskLayout.SplitOnOverlap).tasks.single().half)
        val zoomedOut = DayGridLayout.of(
            TodayAppointments.lanes(on(d(11)).timed),
            listOf(after),
            DayTaskLayout.SplitOnOverlap,
            hourDp = 26f,
        )
        assertTrue(zoomedOut.tasks.single().half && zoomedOut.blocks.single().half)
        val zoomedIn = DayGridLayout.of(
            TodayAppointments.lanes(on(d(11)).timed),
            listOf(after),
            DayTaskLayout.SplitOnOverlap,
            hourDp = 104f,
        )
        assertFalse(zoomedIn.tasks.single().half)
    }

    @Test fun zoomingKeepsTheTimeUnderTheFingers() {
        // 10 px above the first line, an hour 100 px: 300 px down the viewport at scroll 500 is hour 7.9.
        val top = 10f
        val scroll = GridZoom.anchoredScroll(500f, 300f, top, 100f, 200f)
        assertEquals(7.9f, (scroll + 300f - top) / 200f, 0.0001f)
        assertEquals(500f, GridZoom.anchoredScroll(500f, 300f, top, 100f, 100f), 0.0001f)
        // Zooming out at the top never scrolls above the grid.
        assertEquals(0f, GridZoom.anchoredScroll(0f, 300f, top, 100f, 50f))
    }

    @Test fun theStateZoomsAroundTheAnchorAndClamps() {
        val density = 2f
        val state = TodayState(today, carouselOpen = false, monthOpen = false, page = 0, gridScroll = 1000)
        val anchor = 400f
        fun hourAt(s: TodayState) = (s.gridScroll.value + anchor - 10 * density) / (s.hourDp * density)
        val before = hourAt(state)
        state.zoomTo(80f, anchor, density)
        // Twice in a row before a layout: the second builds on the first.
        state.zoomTo(100f, anchor, density)
        state.applyZoomScroll()
        assertEquals(100f, state.hourDp)
        assertEquals(before, hourAt(state), 0.01f)
        state.zoomTo(1000f, anchor, density)
        assertEquals(104f, state.hourDp)
        state.zoomTo(1f, anchor, density)
        assertEquals(26f, state.hourDp)
    }
}
