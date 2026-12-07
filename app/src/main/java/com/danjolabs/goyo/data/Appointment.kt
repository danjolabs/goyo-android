@file:UseSerializers(LocalDateSerializer::class, LocalTimeSerializer::class, LocalDateTimeSerializer::class)

package com.danjolabs.goyo.data

import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.temporal.ChronoUnit

/*
 * Appointments (functional spec §5; canvas row 05). Owned by the appointment branch.
 * Three levels: a category is one calendar and belongs to a persona (and takes its colour); a group is a titled
 * set of independent one-off appointments; an appointment is one occurrence on a date. Position is list order.
 */

/** One calendar (병원, 검진, 미용). Belongs to one persona; a persona can own several categories. */
@Serializable
data class AppointmentCategory(
    val id: Long,
    val name: String,
    val personaId: Long,
)

/** A titled set of appointments in one category, usually one place ("치과 - AAA 치과"). */
@Serializable
data class AppointmentGroup(
    val id: Long,
    val title: String,
    val categoryId: Long,
)

/**
 * One appointment: a wall-clock date with an optional time and a note (spec §5.1). It never repeats and is never
 * completed: it happens or passes ([hasPassed]). Duration is left out of this prototype.
 */
@Serializable
data class Appointment(
    val id: Long,
    val groupId: Long,
    val date: LocalDate,
    val time: LocalTime? = null,
    val note: String = "",
) {
    /**
     * Spec §5.2: a date-only appointment passes at the end of its day; a timed one at its time (no duration here).
     */
    fun hasPassed(now: LocalDateTime): Boolean =
        if (time == null) date < now.toLocalDate() else !date.atTime(time).isAfter(now)

    /** Sort key: date, then time (a date-only one first on its day). */
    internal val at: LocalDateTime get() = date.atTime(time ?: LocalTime.MIN)
}

/** How the group page shows its visits (`05-mobile-menu-a/b`). Summary is the default. */
enum class GroupView { Summary, Timeline }

/**
 * A group's visits split around now (spec §5.3). [upcoming] is soonest first, so [next] is its head; [past] is
 * newest first, so [last] is its head. Derived, never stored: a visit moves from Next to Last by itself.
 */
data class GroupVisits(val upcoming: List<Appointment>, val past: List<Appointment>) {
    val next: Appointment? get() = upcoming.firstOrNull()
    val last: Appointment? get() = past.firstOrNull()

    /**
     * The usual gap in days: the median gap between consecutive past visits, once there are two (spec §5.3).
     * Null with fewer than two past visits.
     */
    val usualGapDays: Double? get() = usualGapDays(past.map { it.date })

    companion object {
        fun of(visits: List<Appointment>, now: LocalDateTime): GroupVisits {
            val (past, upcoming) = visits.partition { it.hasPassed(now) }
            return GroupVisits(upcoming.sortedBy { it.at }, past.sortedByDescending { it.at })
        }

        /** The median of the day gaps between [dates] (any order); null with fewer than two dates. */
        fun usualGapDays(dates: List<LocalDate>): Double? {
            if (dates.size < 2) return null
            val sorted = dates.sorted()
            val gaps = sorted.zipWithNext { a, b -> ChronoUnit.DAYS.between(a, b).toDouble() }.sorted()
            val mid = gaps.size / 2
            return if (gaps.size % 2 == 1) gaps[mid] else (gaps[mid - 1] + gaps[mid]) / 2
        }
    }
}
