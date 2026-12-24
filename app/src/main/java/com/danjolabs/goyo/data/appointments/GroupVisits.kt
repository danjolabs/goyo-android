package com.danjolabs.goyo.data.appointments

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit

/**
 * A group's visits split around now. [upcoming] is soonest first, so [next] is its head; [past] is
 * newest first, so [last] is its head. Derived, never stored: a visit moves from Next to Last by itself.
 */
data class GroupVisits(val upcoming: List<Appointment>, val past: List<Appointment>) {
    val next: Appointment? get() = upcoming.firstOrNull()
    val last: Appointment? get() = past.firstOrNull()

    /**
     * The usual gap in days: the median gap between consecutive past visits, once there are two.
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
