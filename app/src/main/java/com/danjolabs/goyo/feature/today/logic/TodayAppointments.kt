package com.danjolabs.goyo.feature.today.logic

import com.danjolabs.goyo.data.appointments.Appointment
import com.danjolabs.goyo.data.appointments.AppointmentGroup
import com.danjolabs.goyo.lib.Id
import com.danjolabs.goyo.ui.theme.AreaColor
import java.time.LocalDate
import java.time.LocalDateTime

/**
 * An appointment as the day column draws it on one day: with its [group] (whose title it shows) and its category's
 * area [color]; [passed] ones are muted ("passed ones dimmed"). A timed one's block runs from [startMinute]
 * to [endMinute] (minutes from that day's midnight): an appointment running over several days starts at 0 on the
 * days after its first and ends at 24:00 on the days before its last.
 */
data class DayAppointment(
    val appointment: Appointment,
    val group: AppointmentGroup,
    val color: AreaColor,
    val passed: Boolean,
    val startMinute: Int = 0,
    val endMinute: Int = MINUTES_PER_DAY,
) {
    /** The group's full title ("피부과 - DDD 피부과"); the day column cuts it with "…" where it doesn't fit. */
    val title: String get() = group.title
}

private const val MINUTES_PER_DAY = 24 * 60

/**
 * A day's appointments: date-only ones for the All-day strip (with, after them, timed ones that cover the whole day,
 * the middle days of a multi-day appointment), timed ones for the hour grid.
 */
data class DayAppointments(val allDay: List<DayAppointment>, val timed: List<DayAppointment>)

/**
 * A timed appointment's place on the hour grid: [lane] of [lanes] side by side, shared by every block it overlaps
 * (directly or through others), so overlapping blocks split the width instead of covering each other. Blocks that
 * overlap that way make one [run] (numbered from 0 down the day).
 */
data class TimedSlot(val item: DayAppointment, val lane: Int, val lanes: Int, val run: Int = 0)

/**
 * Which appointments Today shows where (on Today's day view and as dots, in their category's
 * colour). Plain Kotlin, so it is unit tested.
 */
object TodayAppointments {
    /**
     * How long a timed appointment's block is on the grid when it has no end time (the end is
     * optional).
     */
    const val NOMINAL_MINUTES = 60

    /**
     * The appointments on [day] ([Appointment.isOn]), each with its group and colour (one whose group is gone is left
     * out), split into the All-day strip's and the grid's. A timed one that runs over several days is on the grid on
     * its first day from its start to 24:00 and on its last day from 00:00 to its end; on the days in between it
     * covers the whole day, so it goes in the All-day strip (after the date-only ones) instead of filling the grid.
     * The grid's are by their start on [day], then as stored; each is passed per its end ([Appointment.hasPassed]).
     */
    fun on(
        items: List<Appointment>,
        group: (Id) -> AppointmentGroup?,
        color: (AppointmentGroup) -> AreaColor,
        day: LocalDate,
        now: LocalDateTime,
    ): DayAppointments {
        val all = items.filter { it.isOn(day) }.mapNotNull { a ->
            group(a.groupId)?.let { g -> dayAppointment(a, g, color(g), day, now) }
        }
        // A day in the middle: begun on an earlier day and running past this one.
        val (grid, strip) = all.partition {
            it.appointment.time != null && !(it.appointment.date < day && it.endMinute == MINUTES_PER_DAY)
        }
        return DayAppointments(
            strip.sortedBy { it.appointment.time != null },
            grid.sortedBy { it.startMinute },
        )
    }

    private fun dayAppointment(
        a: Appointment,
        g: AppointmentGroup,
        color: AreaColor,
        day: LocalDate,
        now: LocalDateTime,
    ) = span(a, day).let { (from, to) -> DayAppointment(a, g, color, a.hasPassed(now), from, to) }

    /**
     * Minutes from [day]'s midnight where [a]'s block starts and ends on that day: 0 when it began on an earlier
     * day; its end, or 24:00 when that is on a later day; with no end, [NOMINAL_MINUTES] after the start, cut at
     * midnight. A date-only one spans the whole day.
     */
    fun span(a: Appointment, day: LocalDate): Pair<Int, Int> {
        val start = a.start ?: return 0 to MINUTES_PER_DAY
        val from = if (start.toLocalDate() < day) 0 else start.toLocalTime().toSecondOfDay() / 60
        val end = a.validEnd
        val to = when {
            end == null -> minOf(from + NOMINAL_MINUTES, MINUTES_PER_DAY)
            end.toLocalDate() > day -> MINUTES_PER_DAY
            else -> end.toLocalTime().toSecondOfDay() / 60
        }
        return from to to
    }

    /**
     * Lays the timed appointments out in lanes: each takes the first lane free at its start; a run of blocks that
     * overlap one another shares that run's lane count. Blocks run from start to end ([endMinute]).
     */
    fun lanes(timed: List<DayAppointment>): List<TimedSlot> {
        val result = mutableListOf<TimedSlot>()
        val run = mutableListOf<Pair<DayAppointment, Int>>()
        val laneEnds = mutableListOf<Int>()
        var runEnd = -1
        var runIndex = 0
        fun closeRun() {
            if (run.isEmpty()) return
            run.forEach { (item, lane) -> result.add(TimedSlot(item, lane, laneEnds.size, runIndex)) }
            runIndex++
            run.clear()
            laneEnds.clear()
        }
        for (item in timed.sortedBy { it.startMinute }) {
            val start = startMinute(item)
            val end = endMinute(item)
            if (start >= runEnd) closeRun()
            val lane = laneEnds.indexOfFirst {
                it <= start
            }.takeIf { it >= 0 } ?: laneEnds.size.also { laneEnds.add(0) }
            laneEnds[lane] = end
            run.add(item to lane)
            runEnd = maxOf(runEnd, end)
        }
        closeRun()
        return result
    }

    /** Minutes from midnight where [item]'s block starts on its day ([span]). */
    fun startMinute(item: DayAppointment): Int = item.startMinute

    /** Minutes from midnight where [item]'s block ends on its day ([span]). */
    fun endMinute(item: DayAppointment): Int = item.endMinute

    /** Where [a] comes among [day]'s appointments: date-only ones first, then by their start on that day. */
    internal fun orderOn(a: Appointment, day: LocalDate): Int = if (a.time == null) -1 else span(a, day).first
}
