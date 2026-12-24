package com.danjolabs.goyo.feature.appointments.logic

import com.danjolabs.goyo.data.appointments.Appointment
import com.danjolabs.goyo.feature.appointments.components.HM
import com.danjolabs.goyo.feature.appointments.components.toLocalDate
import com.danjolabs.goyo.feature.appointments.components.WEEKDAY_DAY
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/**
 * The end after the start moves from [oldStart] to [newStart] (a new time or a new date): none without a start;
 * the default end for a first start; else the same length later, which may cross midnight. An end that wasn't after
 * the old start stays.
 */
internal fun movedEnd(oldStart: LocalDateTime?, oldEnd: LocalDateTime?, newStart: LocalDateTime?): LocalDateTime? {
    if (newStart == null) return null
    if (oldStart == null) return Appointment.defaultEnd(newStart)
    if (oldEnd == null || !oldEnd.isAfter(oldStart)) return oldEnd
    return newStart.plus(Duration.between(oldStart, oldEnd))
}

/**
 * The end when [time] is picked for it, on [day] (the end's current day, else the start's). On the start's day, a
 * time that isn't after the start means the next day (23:00 – 01:00 runs overnight).
 */
internal fun pickedEnd(start: LocalDateTime, day: LocalDate, time: LocalTime): LocalDateTime {
    val end = day.atTime(time)
    return if (day == start.toLocalDate() && !end.isAfter(start)) end.plusDays(1) else end
}

/** The end as the time row shows it: "01:00", with its day when that isn't [startDay]'s ("01:00 (Fri 12)"). */
internal fun endLabel(startDay: LocalDate, end: LocalDateTime): String =
    end.format(HM) + if (end.toLocalDate() != startDay) " (" + end.format(WEEKDAY_DAY) + ")" else ""
