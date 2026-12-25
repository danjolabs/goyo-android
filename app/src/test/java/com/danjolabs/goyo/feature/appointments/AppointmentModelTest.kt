package com.danjolabs.goyo.feature.appointments

import com.danjolabs.goyo.data.GoyoStore
import com.danjolabs.goyo.data.appointments.Appointment
import com.danjolabs.goyo.data.appointments.GroupVisits
import com.danjolabs.goyo.feature.appointments.logic.AppointmentFormats
import com.danjolabs.goyo.feature.appointments.logic.endLabel
import com.danjolabs.goyo.feature.appointments.logic.movedEnd
import com.danjolabs.goyo.feature.appointments.logic.pickedEnd
import com.danjolabs.goyo.lib.Id
import com.danjolabs.goyo.lib.sampleId
import com.danjolabs.goyo.ui.Formats
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Last, next, the usual gap and their wording (spec §5.2–5.3), checked against the canvas's `VGROUPS`. */
class AppointmentModelTest {
    private val store = GoyoStore.withSamples(GoyoStore.CanvasClock)
    private val appts = store.appointments
    private val today = LocalDate.of(2026, 12, 3)

    private fun lastText(id: Id) = appts.visits(id).last?.let {
        Formats.weekdayDate(it.date, today) to AppointmentFormats.relative(it.date, today)
    }

    private fun nextText(id: Id) = appts.visits(id).next?.let {
        AppointmentFormats.dayTime(it, today) to AppointmentFormats.relative(it.date, today)
    }

    private fun gap(id: Id) = appts.visits(id).usualGapDays?.let(AppointmentFormats::usualGap)

    @Test fun canvasRowsReadAsDrawn() {
        assertEquals("Nov 12th (Thu)" to "3 weeks ago", lastText(sampleId(311)))
        assertEquals("Dec 15th (Tue) · 15:00–16:00" to "in 12 days", nextText(sampleId(311)))
        assertEquals("Jun 4th (Thu)" to "6 months ago", lastText(sampleId(312)))
        assertNull(nextText(sampleId(312)))
        assertNull(lastText(sampleId(313)))
        assertEquals("Dec 11th (Fri) · 10:30–11:15" to "in 8 days", nextText(sampleId(313)))
        assertEquals("Oct 29th (Thu)" to "5 weeks ago", lastText(sampleId(315)))
        assertEquals("Dec 12th (Sat) · 11:00–12:00" to "in 9 days", nextText(sampleId(315)))
        // A group with no visits (the canvas's 네일, not in the samples) has neither.
        val empty = appts.addGroup(sampleId(303), "네일 - EEE 네일").id
        assertNull(lastText(empty))
        assertNull(nextText(empty))
        // Over a year ago, the year shows. (The canvas's 건강검진 row says "Wed 9 Dec 2025"; it was a Tuesday.)
        val yearly = appts.addGroup(sampleId(301), "건강검진 - HHH 병원").id
        appts.addVisit(yearly, LocalDate.of(2025, 12, 9), note = "Yearly check-up")
        assertEquals("Dec 9th, 2025 (Tue)" to "1 year ago", lastText(yearly))
    }

    @Test fun usualGapNeedsTwoPastVisits() {
        assertEquals("about every 6 weeks", gap(sampleId(315)))
        assertNull(gap(sampleId(313))) // no past visits
        assertNull(gap(sampleId(311))) // one past visit (the samples keep 병원 to a last and a next)
        assertNull(gap(sampleId(312)))
        // With the canvas's older visits back, 치과 and 안과 read as drawn.
        appts.addVisit(sampleId(311), LocalDate.of(2025, 11, 14), note = "Check-up")
        appts.addVisit(sampleId(311), LocalDate.of(2026, 5, 21), note = "Check-up and scaling")
        appts.addVisit(sampleId(312), LocalDate.of(2025, 12, 2), note = "Dry eye check")
        assertEquals("about every 6 months", gap(sampleId(311)))
        assertEquals("about every 6 months", gap(sampleId(312)))
        val once = appts.addGroup(sampleId(301), "건강검진 - HHH 병원").id
        appts.addVisit(once, LocalDate.of(2025, 12, 9))
        assertNull(gap(once)) // one past visit
    }

    @Test fun medianGap() {
        fun d(day: Long) = LocalDate.of(2026, 1, 1).plusDays(day)
        assertNull(GroupVisits.usualGapDays(listOf(d(0))))
        assertEquals(10.0, GroupVisits.usualGapDays(listOf(d(0), d(10)))!!, 0.0)
        // Gaps 10, 30, 100: the median is 30, however the dates are ordered.
        assertEquals(30.0, GroupVisits.usualGapDays(listOf(d(140), d(0), d(10), d(40)))!!, 0.0)
        // Even count: the mean of the middle two.
        assertEquals(15.0, GroupVisits.usualGapDays(listOf(d(0), d(10), d(30)))!!, 0.0)
    }

    @Test fun passesAtEndOfDayOrAtItsTime() {
        val now = LocalDateTime.of(2026, 12, 3, 10, 0)
        val dateOnly = visitOn(LocalDate.of(2026, 12, 3))
        assertFalse(dateOnly.hasPassed(now))
        assertTrue(dateOnly.copy(date = LocalDate.of(2026, 12, 2)).hasPassed(now))
        assertTrue(dateOnly.copy(time = LocalTime.of(9, 30)).hasPassed(now))
        assertTrue(dateOnly.copy(time = LocalTime.of(10, 0)).hasPassed(now))
        assertFalse(dateOnly.copy(time = LocalTime.of(10, 30)).hasPassed(now))
    }

    @Test fun withAnEndItPassesAtTheEnd() {
        val now = LocalDateTime.of(2026, 12, 3, 10, 0)
        val timed = visitOn(LocalDate.of(2026, 12, 3), LocalTime.of(9, 30))
        fun at(h: Int, m: Int = 0, day: Int = 3) = LocalDateTime.of(2026, 12, day, h, m)
        assertFalse(timed.copy(endAt = at(10, 30)).hasPassed(now)) // still going on
        assertTrue(timed.copy(endAt = at(10)).hasPassed(now))
        assertTrue(timed.copy(endAt = at(9, 45)).hasPassed(now))
        // An invalid end (not after the start) is ignored: it passes at its start, as without an end.
        assertTrue(timed.copy(endAt = at(9)).hasPassed(now))
        // An end without a start means nothing: a date-only one passes at the end of its day.
        assertFalse(visitOn(LocalDate.of(2026, 12, 3), endAt = at(9)).hasPassed(now))
        // Overnight from the day before: still going on until its end today.
        val overnight = visitOn(LocalDate.of(2026, 12, 2), LocalTime.of(22, 0), endAt = at(10, 30))
        assertFalse(overnight.hasPassed(now))
        assertTrue(overnight.hasPassed(at(10, 30)))
    }

    @Test fun anEndMustBeAfterTheStart() {
        fun at(h: Int, m: Int = 0, day: Int = 3) = LocalDateTime.of(2026, 12, day, h, m)
        assertTrue(Appointment.isValidEnd(at(9), null))
        assertTrue(Appointment.isValidEnd(null, null))
        assertTrue(Appointment.isValidEnd(at(9), at(9, 1)))
        assertTrue(Appointment.isValidEnd(at(23), at(1, day = 4))) // overnight
        assertTrue(Appointment.isValidEnd(at(9), at(8, day = 6))) // several days
        assertFalse(Appointment.isValidEnd(at(9), at(9)))
        assertFalse(Appointment.isValidEnd(at(9), at(8)))
        assertFalse(Appointment.isValidEnd(at(9), at(10, day = 2)))
        assertFalse(Appointment.isValidEnd(null, at(9)))
        // The store drops an invalid end on add and on update.
        val bad = appts.addVisit(sampleId(313), today, LocalTime.of(14, 0), end = today.atTime(13, 0))
        assertNull(appts.get(bad.id)!!.endAt)
        val noStart = appts.addVisit(sampleId(313), today, end = today.atTime(13, 0))
        assertNull(appts.get(noStart.id)!!.endAt)
        val good = appts.addVisit(sampleId(313), today, LocalTime.of(14, 0), end = today.atTime(14, 45))
        assertEquals(today.atTime(14, 45), appts.get(good.id)!!.endAt)
        val overnight = appts.addVisit(sampleId(313), today, LocalTime.of(23, 0), end = today.plusDays(1).atTime(1, 0))
        assertEquals(today.plusDays(1).atTime(1, 0), appts.get(overnight.id)!!.endAt)
        appts.updateVisit(good.copy(time = LocalTime.of(15, 0)))
        assertNull(appts.get(good.id)!!.endAt)
    }

    @Test fun theDefaultEndIsAnHourLaterEvenPastMidnight() {
        fun at(h: Int, m: Int = 0, day: Int = 3) = LocalDateTime.of(2026, 12, day, h, m)
        assertEquals(at(16), Appointment.defaultEnd(at(15)))
        assertEquals(at(23, 59), Appointment.defaultEnd(at(22, 59)))
        assertEquals(at(0, 30, day = 4), Appointment.defaultEnd(at(23, 30)))
    }

    @Test fun anAppointmentIsOnEveryDayItCovers() {
        val d3 = LocalDate.of(2026, 12, 3)
        fun on(a: Appointment) = (1..8).map { LocalDate.of(2026, 12, it) }.filter(a::isOn)
        val dateOnly = visitOn(d3)
        assertEquals(listOf(d3), dateOnly.days())
        assertEquals(listOf(d3), on(dateOnly))
        val sameDay = visitOn(d3, LocalTime.of(10, 0), endAt = d3.atTime(11, 0))
        assertEquals(listOf(d3), sameDay.days())
        val overnight = sameDay.copy(time = LocalTime.of(22, 0), endAt = d3.plusDays(1).atTime(1, 30))
        assertEquals(listOf(d3, d3.plusDays(1)), overnight.days())
        assertEquals(overnight.days(), on(overnight))
        val untilMidnight = sameDay.copy(time = LocalTime.of(22, 0), endAt = d3.plusDays(1).atStartOfDay())
        assertEquals(listOf(d3), untilMidnight.days()) // ends at 00:00: not on the next day
        assertEquals(listOf(d3), on(untilMidnight))
        val threeDays = sameDay.copy(endAt = d3.plusDays(2).atTime(9, 0))
        assertEquals(listOf(d3, d3.plusDays(1), d3.plusDays(2)), threeDays.days())
        assertEquals(threeDays.days(), on(threeDays))
        // An invalid end covers nothing more.
        assertEquals(listOf(d3), sameDay.copy(endAt = d3.minusDays(1).atTime(9, 0)).days())
    }

    @Test fun movingTheStartMovesTheEnd() {
        fun t(h: Int, m: Int = 0, day: Int = 3) = LocalDateTime.of(2026, 12, day, h, m)
        assertEquals(t(11), movedEnd(null, null, t(10))) // a first start gets the default end
        assertNull(movedEnd(t(10), t(11), null)) // clearing the start clears the end
        assertEquals(t(14, 45), movedEnd(t(10), t(10, 45), t(14))) // keeps the length
        assertEquals(t(1, day = 4), movedEnd(t(10), t(12), t(23))) // may now run past midnight
        assertEquals(t(11, day = 9), movedEnd(t(10), t(11), t(10, day = 9))) // a new date moves the end too
        assertNull(movedEnd(t(10), null, t(14))) // no end stays none
        assertEquals(t(9), movedEnd(t(10), t(9), t(14))) // an invalid end stays as it is
    }

    @Test fun pickingAnEndTimeBeforeTheStartMeansTheNextDay() {
        val start = LocalDateTime.of(2026, 12, 11, 23, 0)
        val d11 = start.toLocalDate()
        assertEquals(LocalDateTime.of(2026, 12, 12, 1, 0), pickedEnd(start, d11, LocalTime.of(1, 0)))
        assertEquals(LocalDateTime.of(2026, 12, 12, 23, 0), pickedEnd(start, d11, LocalTime.of(23, 0)))
        assertEquals(LocalDateTime.of(2026, 12, 11, 23, 30), pickedEnd(start, d11, LocalTime.of(23, 30)))
        // On another day the time is taken as it is.
        assertEquals(LocalDateTime.of(2026, 12, 13, 8, 0), pickedEnd(start, d11.plusDays(2), LocalTime.of(8, 0)))
        assertEquals("01:00 (Sat 12)", endLabel(d11, LocalDateTime.of(2026, 12, 12, 1, 0)))
        assertEquals("23:30", endLabel(d11, LocalDateTime.of(2026, 12, 11, 23, 30)))
    }

    @Test fun timesShowTheEnd() {
        val a = visitOn(LocalDate.of(2026, 12, 15), LocalTime.of(15, 0), endAt = LocalDateTime.of(2026, 12, 15, 16, 0))
        assertEquals("15:00–16:00", AppointmentFormats.time(a))
        assertEquals("Dec 15th (Tue) · 15:00–16:00", AppointmentFormats.dayTime(a, today))
        assertEquals("15:00", AppointmentFormats.time(a.copy(endAt = null)))
        assertEquals("Dec 15th (Tue) · 15:00", AppointmentFormats.dayTime(a.copy(endAt = null), today))
        assertNull(AppointmentFormats.time(a.copy(time = null)))
        assertEquals("Dec 15th (Tue)", AppointmentFormats.dayTime(a.copy(time = null), today))
        // An end on a later day says how many days later.
        val overnight = a.copy(time = LocalTime.of(23, 0), endAt = LocalDateTime.of(2026, 12, 16, 1, 0))
        assertEquals("23:00–01:00 +1d", AppointmentFormats.time(overnight))
        assertEquals(
            "23:00–09:00 +2d",
            AppointmentFormats.time(overnight.copy(endAt = LocalDateTime.of(2026, 12, 17, 9, 0))),
        )
    }

    @Test fun visitMovesFromNextToLastByItself() {
        val visits = appts.items.filter { it.groupId == sampleId(311) }
        // Scaling runs 15:00–16:00: it is still Next while it goes on, and Last from its end.
        val done = LocalDateTime.of(2026, 12, 15, 16, 0)
        assertEquals("Filling, lower left", GroupVisits.of(visits, done.minusMinutes(1)).last?.note)
        val after = GroupVisits.of(visits, done)
        assertNull(after.next)
        assertEquals("Scaling. Bring the insurance card.", after.last?.note)
    }

    @Test fun moreThanOneUpcomingNextIsTheEarliest() {
        appts.addVisit(sampleId(311), today.plusDays(40), note = "Follow-up")
        val v = appts.visits(sampleId(311))
        assertEquals(2, v.upcoming.size)
        assertEquals("Scaling. Bring the insurance card.", v.next?.note)
    }

    @Test fun relativeWording() {
        fun r(days: Long) = AppointmentFormats.relative(today.plusDays(days), today)
        assertEquals("Today", r(0))
        assertEquals("Tomorrow", r(1))
        assertEquals("Yesterday", r(-1))
        assertEquals("in 13 days", r(13))
        assertEquals("in 2 weeks", r(14))
        assertEquals("2 months ago", r(-60))
        assertEquals("1 year ago", r(-359))
        assertEquals("in 2 years", r(730))
    }

    @Test fun gapWording() {
        assertEquals("about every week", AppointmentFormats.usualGap(8.0))
        assertEquals("about every 6 weeks", AppointmentFormats.usualGap(42.0))
        assertEquals("about every 2 months", AppointmentFormats.usualGap(60.0))
        assertEquals("about every year", AppointmentFormats.usualGap(365.0))
    }

    @Test fun todayLine() {
        assertEquals("Today · Dec 3rd (Thu)", AppointmentFormats.todayLine(today))
        assertEquals("Nov 12th, 2026", Formats.fullDate(LocalDate.of(2026, 11, 12)))
    }

    @Test fun deleteGroupTakesItsVisitsAndUndoBringsThemBack() {
        val before = appts.items.size
        val undo = appts.deleteGroup(sampleId(311))
        assertNull(appts.group(sampleId(311)))
        assertEquals(before - 2, appts.items.size)
        undo()
        assertNotNull(appts.group(sampleId(311)))
        assertEquals(before, appts.items.size)
        assertEquals(listOf(311, 312, 313).map(::sampleId), appts.groupsIn(sampleId(301)).map { it.id })
    }

    @Test fun renamingACategoryTrimsAndIgnoresBlank() {
        appts.renameCategory(sampleId(303), "  뷰티 ")
        assertEquals("뷰티", appts.category(sampleId(303))!!.name)
        appts.renameCategory(sampleId(303), "   ")
        assertEquals("뷰티", appts.category(sampleId(303))!!.name)
    }

    @Test fun anEmptyCategoryDeletesAndComesBack() {
        val empty = appts.addCategory("운동", sampleId(1))
        val undo = appts.deleteCategory(empty.id)
        assertNull(appts.category(empty.id))
        undo()
        assertNotNull(appts.category(empty.id))
    }

    @Test fun deletingACategoryKeepsItsGroupsInNoCategory() {
        val loose = appts.addGroup(null, "약국")
        val before = appts.groupsIn(sampleId(301)).map { it.id }
        val undo = appts.deleteCategory(sampleId(301))
        assertNull(appts.category(sampleId(301)))
        assertEquals(emptyList<String>(), appts.groupsIn(sampleId(301)).map { it.id })
        // The category's groups follow the ones already in no category, in their order.
        assertEquals(listOf(loose.id) + before, appts.groupsIn(null).map { it.id })
        undo()
        assertEquals(before, appts.groupsIn(sampleId(301)).map { it.id })
        assertEquals(listOf(loose.id), appts.groupsIn(null).map { it.id })
    }

    @Test fun aGroupMovesToNoCategoryAndBack() {
        appts.updateGroup(sampleId(311), "치과", null)
        assertEquals(listOf(sampleId(311)), appts.groupsIn(null).map { it.id })
        assertNull(appts.category(appts.group(sampleId(311))!!.categoryId))
        appts.updateGroup(sampleId(311), "치과", sampleId(303))
        assertEquals(sampleId(311), appts.groupsIn(sampleId(303)).last().id)
    }

    @Test fun aRestoredGroupWhoseCategoryIsGoneGoesInNoCategory() {
        val cat = appts.addCategory("운동", sampleId(1))
        val g = appts.addGroup(cat.id, "PT")
        appts.deleteGroup(g.id)
        appts.deleteCategory(cat.id)
        appts.purgeCategory(cat.id)
        appts.restoreGroup(g.id)
        assertEquals(listOf(g.id), appts.groupsIn(null).map { it.id })
    }

    @Test fun samplesAddTheHealthArea() {
        val health = store.areas.items.single { it.name == "Health" }
        assertEquals(listOf("병원"), appts.categories.filter { it.areaId == health.id }.map { it.name })
    }

    @Test fun categoriesReorder() {
        appts.reorderCategory(sampleId(303), sampleId(301)) // up: lands above the target
        assertEquals(listOf(303, 301).map(::sampleId), appts.categories.map { it.id })
        appts.reorderCategory(sampleId(303), sampleId(301)) // down: lands below the target
        assertEquals(listOf(301, 303).map(::sampleId), appts.categories.map { it.id })
    }

    @Test fun groupsReorderWithinTheirCategoryOnly() {
        appts.reorderGroup(sampleId(311), sampleId(313))
        assertEquals(listOf(312, 313, 311).map(::sampleId), appts.groupsIn(sampleId(301)).map { it.id })
        appts.reorderGroup(sampleId(311), sampleId(312))
        assertEquals(listOf(311, 312, 313).map(::sampleId), appts.groupsIn(sampleId(301)).map { it.id })
        appts.reorderGroup(sampleId(315), sampleId(311))
        assertEquals(listOf(sampleId(315)), appts.groupsIn(sampleId(303)).map { it.id })
        assertEquals(listOf(311, 312, 313).map(::sampleId), appts.groupsIn(sampleId(301)).map { it.id })
    }

    @Test fun groupsInNoCategoryReorder() {
        val a = appts.addGroup(null, "약국")
        val b = appts.addGroup(null, "한의원")
        appts.reorderGroup(b.id, a.id)
        assertEquals(listOf(b.id, a.id), appts.groupsIn(null).map { it.id })
    }

    @Test fun aMoveBetweenEqualPositionsRenumbersTheCategories() {
        val third = appts.addCategory("운동", sampleId(1))
        appts.categories[1] = appts.categories[1].copy(position = appts.categories[0].position)
        appts.reorderCategory(third.id, appts.categories[1].id)
        assertEquals(third.id, appts.categories[1].id)
        assertEquals(appts.categories.map { it.position }.sorted(), appts.categories.map { it.position })
        assertEquals(3, appts.categories.map { it.position }.toSet().size)
    }

    private fun visitOn(date: LocalDate, time: LocalTime? = null, endAt: LocalDateTime? = null) = Appointment(
        sampleId(1),
        sampleId(1),
        date,
        time,
        endAt = endAt,
        createdAt = java.time.ZonedDateTime.parse("2026-12-01T09:00+09:00[Asia/Seoul]"),
    )
}
