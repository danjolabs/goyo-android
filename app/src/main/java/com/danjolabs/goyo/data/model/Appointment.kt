@file:UseSerializers(LocalDateSerializer::class, LocalTimeSerializer::class, LocalDateTimeSerializer::class, ZonedDateTimeSerializer::class)

package com.danjolabs.goyo.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit

/*
 * Appointments (functional spec §5; canvas row 05). Owned by the appointment branch.
 * Three levels: a category is one calendar and belongs to an area (and takes its colour); a group is a titled
 * set of independent one-off appointments; an appointment is one occurrence on a date. Position is list order.
 */

/** One calendar (병원, 미용). Belongs to one area; an area can own several categories. */
@Entity(tableName = "appointment_categories")
@Serializable
data class AppointmentCategory(
    @PrimaryKey val id: Id,
    val name: String,
    val areaId: Id,
    /** Place in the custom order ([Positions]). */
    val position: String = Positions.FIRST,
    /** When it was made; null when that was before it was kept. */
    val createdAt: ZonedDateTime? = null,
    /** When it was put in the trash; null while it is live ([trashWithUndo]). */
    val deletedAt: ZonedDateTime? = null,
)

/**
 * A titled set of appointments, usually one place ("치과 - AAA 치과"), in a category or in none ([categoryId] null):
 * deleting a category keeps its groups, without one.
 */
@Entity(tableName = "appointment_groups")
@Serializable
data class AppointmentGroup(
    @PrimaryKey val id: Id,
    val title: String,
    val categoryId: Id?,
    /** Place among its category's groups ([Positions]). */
    val position: String = Positions.FIRST,
    /** When it was made; null when that was before it was kept. */
    val createdAt: ZonedDateTime? = null,
    /** When it was put in the trash; null while it is live ([trashWithUndo]). */
    val deletedAt: ZonedDateTime? = null,
)

/**
 * One appointment: a wall-clock date with an optional time and a note (spec §5.1). It never repeats and is never
 * completed: it happens or passes ([hasPassed]). A timed one may also have an [end], a date and time after its
 * [start], on the same day or a later one (an overnight or multi-day appointment); the spec gives appointments no
 * duration, so this is an addition of the prototype. [end] means nothing without [time] (the store drops it, see
 * [withValidEnd]). Files saved before ends existed load with none; files that saved an end time on the same day
 * (`endTime`, version 1) are migrated to [end] on load ([GoyoMigrations]).
 */
@Entity(tableName = "appointments")
@Serializable
data class Appointment(
    @PrimaryKey val id: Id,
    val groupId: Id,
    val date: LocalDate,
    val time: LocalTime? = null,
    val note: String = "",
    val end: LocalDateTime? = null,
    /**
     * The time zone [date], [time] and [end] are in (an IANA id such as "Asia/Seoul"), set to the device's zone
     * when the visit is added: a 15:00 visit in Seoul stays 15:00 Seoul time. Null would mean floating. The app shows
     * the wall-clock values as they are; converting between zones comes with sync.
     */
    val zone: String? = null,
    /** When it was made; null when that was before it was kept. */
    val createdAt: ZonedDateTime? = null,
    /** When it was put in the trash; null while it is live ([trashWithUndo]). */
    val deletedAt: ZonedDateTime? = null,
) {
    /** When a timed appointment starts; null for a date-only one. */
    val start: LocalDateTime? get() = time?.let(date::atTime)

    /**
     * Spec §5.2: a date-only appointment passes at the end of its day; a timed one at its time. The spec has no
     * duration; here a timed one with an [end] passes at its end instead, as it is still going on until then.
     */
    fun hasPassed(now: LocalDateTime): Boolean {
        val start = start ?: return date < now.toLocalDate()
        return !(validEnd ?: start).isAfter(now)
    }

    /** [end] when it is valid ([isValidEnd]), else null. */
    val validEnd: LocalDateTime? get() = end?.takeIf { isValidEnd(start, it) }

    /** This appointment with an invalid end (no start, or not after it) dropped. */
    fun withValidEnd(): Appointment = if (end == validEnd) this else copy(end = validEnd)

    /** Sort key: date, then time (a date-only one first on its day). */
    internal val at: LocalDateTime get() = date.atTime(time ?: LocalTime.MIN)

    /**
     * The days this appointment is on: its [date], and with a [validEnd] on a later day every day up to the end's
     * (the end's day only when it ends after midnight, so one ending at 00:00 doesn't reach into that day).
     */
    fun days(): List<LocalDate> {
        val last = validEnd?.let { e -> if (e.toLocalTime() == LocalTime.MIDNIGHT) e.toLocalDate().minusDays(1) else e.toLocalDate() }
            ?.takeIf { it > date } ?: return listOf(date)
        return generateSequence(date) { it.plusDays(1) }.takeWhile { it <= last }.toList()
    }

    /** Whether this appointment is on [day] ([days]). */
    fun isOn(day: LocalDate): Boolean {
        if (day == date) return true
        if (day < date) return false
        val e = validEnd ?: return false
        return e.isAfter(day.atStartOfDay())
    }

    companion object {
        /** An end is valid only with a start, and only after it (on the same day or a later one). */
        fun isValidEnd(start: LocalDateTime?, end: LocalDateTime?): Boolean = end == null || (start != null && end.isAfter(start))

        /** The end a newly set start gets by default: an hour later, which may be on the next day. */
        fun defaultEnd(start: LocalDateTime): LocalDateTime = start.plusHours(1)
    }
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
