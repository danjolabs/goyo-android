@file:UseSerializers(
    LocalDateSerializer::class,
    LocalTimeSerializer::class,
    LocalDateTimeSerializer::class,
    ZonedDateTimeSerializer::class,
)

package com.danjolabs.goyo.data.appointments

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.danjolabs.goyo.lib.Id
import com.danjolabs.goyo.lib.LocalDateSerializer
import com.danjolabs.goyo.lib.LocalDateTimeSerializer
import com.danjolabs.goyo.lib.LocalTimeSerializer
import com.danjolabs.goyo.lib.Positions
import com.danjolabs.goyo.lib.ZonedDateTimeSerializer
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZonedDateTime
import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers

/*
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
    val createdAt: ZonedDateTime,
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
    val createdAt: ZonedDateTime,
    /** When it was put in the trash; null while it is live ([trashWithUndo]). */
    val deletedAt: ZonedDateTime? = null,
    /** The row this one is a copy of, when two devices changed the same text and both versions were kept. */
    val conflictOf: Id? = null,
)

/**
 * One appointment: a wall-clock date with an optional time and a note. It never repeats and is never
 * completed: it happens or passes ([hasPassed]). A timed one may also have an end ([endAt]), a date and time after its
 * [start], on the same day or a later one (an overnight or multi-day appointment).
 * An end means nothing without [time], so the store drops it ([withValidEnd]).
 */
@Entity(tableName = "appointments")
@Serializable
data class Appointment(
    @PrimaryKey val id: Id,
    val groupId: Id,
    val date: LocalDate,
    val time: LocalTime? = null,
    val note: String = "",
    val endAt: LocalDateTime? = null,
    /**
     * The time zone [time] and [endAt] are in (an IANA id such as "Asia/Seoul"), the device's when the time was first
     * set: a 15:00 visit in Seoul stays 15:00 Seoul time. Null without a time. The app shows the wall-clock values as
     * they are.
     */
    val zone: String? = null,
    val createdAt: ZonedDateTime,
    /** When it was put in the trash; null while it is live ([trashWithUndo]). */
    val deletedAt: ZonedDateTime? = null,
    /** Minutes before the start to remind at. */
    val remindBefore: Int? = null,
    /** The row this one is a copy of, when two devices changed the same text and both versions were kept. */
    val conflictOf: Id? = null,
) {
    /** When a timed appointment starts; null for a date-only one. */
    val start: LocalDateTime? get() = time?.let(date::atTime)

    /**
     * A date-only appointment passes at the end of its day, a timed one at its end, or at its start when it has none.
     */
    fun hasPassed(now: LocalDateTime): Boolean {
        val start = start ?: return date < now.toLocalDate()
        return !(validEnd ?: start).isAfter(now)
    }

    /** [endAt] when it is valid ([isValidEnd]), else null. */
    val validEnd: LocalDateTime? get() = endAt?.takeIf { isValidEnd(start, it) }

    /** This appointment with an invalid end (no start, or not after it) dropped. */
    fun withValidEnd(): Appointment = if (endAt == validEnd) this else copy(endAt = validEnd)

    /** Sort key: date, then time (a date-only one first on its day). */
    internal val at: LocalDateTime get() = date.atTime(time ?: LocalTime.MIN)

    /**
     * The days this appointment is on: its [date], and with a [validEnd] on a later day every day up to the end's
     * (the end's day only when it ends after midnight, so one ending at 00:00 doesn't reach into that day).
     */
    fun days(): List<LocalDate> {
        val last = validEnd?.let { e ->
            if (e.toLocalTime() == LocalTime.MIDNIGHT) e.toLocalDate().minusDays(1) else e.toLocalDate()
        }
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
        fun isValidEnd(start: LocalDateTime?, end: LocalDateTime?): Boolean =
            end == null || (start != null && end.isAfter(start))

        /** The end a newly set start gets by default: an hour later, which may be on the next day. */
        fun defaultEnd(start: LocalDateTime): LocalDateTime = start.plusHours(1)
    }
}

/** How the group page shows its visits. Summary is the default. */
enum class GroupView { Summary, Timeline }
