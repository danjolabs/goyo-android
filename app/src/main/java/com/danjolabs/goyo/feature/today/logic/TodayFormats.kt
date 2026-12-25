package com.danjolabs.goyo.feature.today.logic

import com.danjolabs.goyo.feature.appointments.logic.AppointmentFormats
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Time wording on Today. */
object TodayFormats {
    private val time = DateTimeFormatter.ofPattern("HH:mm", Locale.ENGLISH)

    /** "17:00". */
    fun time(t: LocalTime): String = t.format(time)

    /** "11:00–12:00", "22:00–01:30 +1d" with an end on a later day, or "11:00" with no [end]. */
    fun timeRange(start: LocalDateTime, end: LocalDateTime?): String = AppointmentFormats.timeRange(start, end)

    /** An hour label on the grid: "09", "17". */
    fun hour(h: Int): String = h.toString().padStart(2, '0')
}
