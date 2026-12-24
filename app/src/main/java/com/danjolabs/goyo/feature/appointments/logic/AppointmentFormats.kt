package com.danjolabs.goyo.feature.appointments.logic

import com.danjolabs.goyo.data.appointments.Appointment
import com.danjolabs.goyo.feature.appointments.components.toLocalDate
import com.danjolabs.goyo.ui.Formats
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToInt

/** Appointment wording. */
object AppointmentFormats {
    private val hm = DateTimeFormatter.ofPattern("HH:mm", Locale.ENGLISH)

    /** "Dec 15th (Tue) · 15:00–16:00" ("· 15:00" with no end), or just the day when there's no time. */
    fun dayTime(a: Appointment, today: LocalDate): String =
        Formats.weekdayDate(a.date, today) + (time(a)?.let { " · $it" } ?: "")

    /**
     * "15:00–16:00" with an end, "15:00" without; null for a date-only appointment. An end on a later day gets how
     * many days later: "23:00–01:00 +1d".
     */
    fun time(a: Appointment): String? = a.start?.let { timeRange(it, a.validEnd) }

    /** "15:00–16:00", "23:00–01:00 +1d" (the end [days] later), or "15:00" with no [end]. */
    fun timeRange(start: LocalDateTime, end: LocalDateTime?): String {
        val base = start.format(hm)
        if (end == null) return base
        val days = ChronoUnit.DAYS.between(start.toLocalDate(), end.toLocalDate())
        return "$base–${end.format(hm)}" + if (days > 0) " +${days}d" else ""
    }

    /** "15:00–16:00 · in 12 days", or just how soon when there's no time. */
    fun timeAndRelative(a: Appointment, today: LocalDate): String =
        listOfNotNull(time(a), relative(a.date, today)).joinToString(" · ")

    /** "Today · Dec 3rd (Thu)": the timeline's red line. */
    fun todayLine(today: LocalDate): String = "Today · " + Formats.weekdayDate(today, today)

    /**
     * How long ago or how soon, by whole days: "Today", "Tomorrow", "Yesterday"; "in 8 days" up to 13 days;
     * then weeks ("3 weeks ago") under 60 days; then months ("6 months ago"); from 12 months on, years ("1 year ago").
     */
    fun relative(d: LocalDate, today: LocalDate): String {
        val days = ChronoUnit.DAYS.between(today, d)
        return when (days) {
            0L -> "Today"

            1L -> "Tomorrow"

            -1L -> "Yesterday"

            else -> {
                val span = span(kotlin.math.abs(days).toDouble())
                if (days > 0) "in $span" else "$span ago"
            }
        }
    }

    /** "about every 6 months", from the usual gap in days (rounded to weeks or months). */
    fun usualGap(days: Double): String = "about every " + when {
        days < 60 -> plural(max(1, (days / 7).roundToInt()), "week")
        (days / DAYS_PER_MONTH).roundToInt() < 12 -> plural((days / DAYS_PER_MONTH).roundToInt(), "month")
        else -> plural(max(1, (days / DAYS_PER_YEAR).roundToInt()), "year")
    }

    private fun span(days: Double): String = when {
        days < 14 -> "${days.toInt()} days"
        days < 60 -> count((days / 7).roundToInt(), "week")
        (days / DAYS_PER_MONTH).roundToInt() < 12 -> count((days / DAYS_PER_MONTH).roundToInt(), "month")
        else -> count(max(1, (days / DAYS_PER_YEAR).roundToInt()), "year")
    }

    private fun count(n: Int, unit: String) = "$n $unit" + if (n == 1) "" else "s"

    /** "week", "6 weeks": "about every week" reads better than "about every 1 week". */
    private fun plural(n: Int, unit: String) = if (n == 1) unit else "$n ${unit}s"

    private const val DAYS_PER_MONTH = 30.44
    private const val DAYS_PER_YEAR = 365.25
}
