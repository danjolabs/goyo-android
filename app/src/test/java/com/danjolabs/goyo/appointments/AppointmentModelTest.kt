package com.danjolabs.goyo.appointments

import com.danjolabs.goyo.data.Appointment
import com.danjolabs.goyo.data.GoyoStore
import com.danjolabs.goyo.data.GroupVisits
import com.danjolabs.goyo.feature.appointments.AppointmentFormats
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/** Last, next, the usual gap and their wording (spec §5.2–5.3), checked against the canvas's `VGROUPS`. */
class AppointmentModelTest {
    private val store = GoyoStore.withSamples(GoyoStore.CanvasClock)
    private val appts = store.appointments
    private val today = LocalDate.of(2026, 12, 3)

    private fun lastText(id: Long) = appts.visits(id).last?.let {
        AppointmentFormats.day(it.date, today) to AppointmentFormats.relative(it.date, today)
    }

    private fun nextText(id: Long) = appts.visits(id).next?.let {
        AppointmentFormats.dayTime(it, today) to AppointmentFormats.relative(it.date, today)
    }

    private fun gap(id: Long) = appts.visits(id).usualGapDays?.let(AppointmentFormats::usualGap)

    @Test fun canvasRowsReadAsDrawn() {
        assertEquals("Thu 12 Nov" to "3 weeks ago", lastText(311))
        assertEquals("Tue 15 Dec · 15:00" to "in 12 days", nextText(311))
        assertEquals("Thu 4 Jun" to "6 months ago", lastText(312))
        assertNull(nextText(312))
        assertNull(lastText(313))
        assertEquals("Fri 11 Dec · 10:30" to "in 8 days", nextText(313))
        assertEquals("Thu 29 Oct" to "5 weeks ago", lastText(315))
        assertEquals("Sat 12 Dec · 11:00" to "in 9 days", nextText(315))
        assertNull(lastText(316))
        assertNull(nextText(316))
        // The canvas says "Wed 9 Dec 2025"; 9 Dec 2025 was a Tuesday.
        assertEquals("Tue 9 Dec 2025" to "1 year ago", lastText(314))
    }

    @Test fun usualGapNeedsTwoPastVisits() {
        assertEquals("about every 6 months", gap(311))
        assertEquals("about every 6 months", gap(312))
        assertEquals("about every 6 weeks", gap(315))
        assertNull(gap(313)) // no past visits
        assertNull(gap(314)) // one past visit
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
        val dateOnly = Appointment(1, 1, LocalDate.of(2026, 12, 3))
        assertFalse(dateOnly.hasPassed(now))
        assertTrue(dateOnly.copy(date = LocalDate.of(2026, 12, 2)).hasPassed(now))
        assertTrue(dateOnly.copy(time = LocalTime.of(9, 30)).hasPassed(now))
        assertTrue(dateOnly.copy(time = LocalTime.of(10, 0)).hasPassed(now))
        assertFalse(dateOnly.copy(time = LocalTime.of(10, 30)).hasPassed(now))
    }

    @Test fun visitMovesFromNextToLastByItself() {
        val visits = appts.items.filter { it.groupId == 311L }
        val atTheDentist = LocalDateTime.of(2026, 12, 15, 15, 0)
        assertEquals("Filling, lower left", GroupVisits.of(visits, atTheDentist.minusMinutes(1)).last?.note)
        val after = GroupVisits.of(visits, atTheDentist)
        assertNull(after.next)
        assertEquals("Scaling. Bring the insurance card.", after.last?.note)
    }

    @Test fun moreThanOneUpcomingNextIsTheEarliest() {
        appts.addVisit(311, today.plusDays(40), note = "Follow-up")
        val v = appts.visits(311)
        assertEquals(2, v.upcoming.size)
        assertEquals("Scaling. Bring the insurance card.", v.next?.note)
    }

    @Test fun relativeWording() {
        fun r(days: Long) = AppointmentFormats.relative(today.plusDays(days), today)
        assertEquals("today", r(0))
        assertEquals("tomorrow", r(1))
        assertEquals("yesterday", r(-1))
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
        assertEquals("TODAY · THU 3 DEC", AppointmentFormats.todayLine(today))
        assertEquals("12 Nov 2026", AppointmentFormats.fullDate(LocalDate.of(2026, 11, 12)))
    }

    @Test fun deleteGroupTakesItsVisitsAndUndoBringsThemBack() {
        val before = appts.items.size
        val undo = appts.deleteGroup(311)
        assertNull(appts.group(311))
        assertEquals(before - 4, appts.items.size)
        undo()
        assertNotNull(appts.group(311))
        assertEquals(before, appts.items.size)
        assertEquals(listOf(311L, 312L, 313L), appts.groupsIn(301).map { it.id })
    }

    @Test fun categoryDeletesOnlyWhenEmpty() {
        assertNull(appts.deleteCategory(301))
        val empty = appts.addCategory("운동", 1)
        val undo = appts.deleteCategory(empty.id)
        assertNotNull(undo)
        assertNull(appts.category(empty.id))
        undo!!()
        assertNotNull(appts.category(empty.id))
    }

    @Test fun samplesAddTheHealthPersona() {
        val health = store.tasks.personas.single { it.name == "Health" }
        assertEquals(listOf("병원", "검진"), appts.categories.filter { it.personaId == health.id }.map { it.name })
    }
}
