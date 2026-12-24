package com.danjolabs.goyo.feature.today.logic

import com.danjolabs.goyo.data.appointments.Appointment
import com.danjolabs.goyo.data.appointments.AppointmentGroup
import com.danjolabs.goyo.data.tasks.Task
import com.danjolabs.goyo.lib.Id
import com.danjolabs.goyo.ui.theme.AreaColor
import java.time.LocalDate

/**
 * What marks a day in the week strip: the distinct area [colors] of its appointments and its tasks due, in that
 * order (one dot each), and how many [appointments] and [tasks] there are, for a screen reader.
 */
data class DayMarks(val colors: List<AreaColor>, val appointments: Int, val tasks: Int)

/** The dots under a day in the week strip. Plain Kotlin, so it is unit tested. */
object WeekDots {
    /**
     * The marks of every day with something on it. Every appointment and every task belongs to an area, so each
     * dot is an area colour: first those of the day's appointments ([Appointment.days]: each day it covers;
     * date-only ones first, then by start), then those of its tasks due (timed ones by time, then the rest in the
     * custom order), each colour once. Tasks count when they are open: archived and completed ones are left out (a
     * done task needs no attention). Appointments whose group is gone are left out. No cap: there are at most as many
     * dots as area colours.
     */
    fun marks(
        appointments: List<Appointment>,
        group: (Id) -> AppointmentGroup?,
        appointmentColor: (AppointmentGroup) -> AreaColor,
        tasks: List<Task>,
        taskColor: (Task) -> AreaColor,
    ): Map<LocalDate, DayMarks> {
        val appts = appointments
            .mapNotNull { a -> group(a.groupId)?.let { a to it } }
            .flatMap { (a, g) -> a.days().map { d -> Triple(d, a, g) } }
            .groupBy({ it.first }, { (d, a, g) -> Triple(TodayAppointments.orderOn(a, d), a, g) })
        val due = tasks
            .filter { it.deadline != null && !it.archived && it.completedAt == null }
            .groupBy { it.deadline!! }
        return (appts.keys + due.keys).associateWith { day ->
            val dayAppts = appts[day].orEmpty().sortedBy { it.first }
            val dayTasks = due[day].orEmpty().sortedWith(
                compareBy<Task>({
                    it.dueTime == null
                }, { it.dueTime }, { it.position }),
            )
            DayMarks(
                (dayAppts.map { appointmentColor(it.third) } + dayTasks.map(taskColor)).distinct(),
                dayAppts.size,
                dayTasks.size,
            )
        }
    }

    /** What the dots say, for a screen reader: "Has 2 appointments and 1 task due"; null with no dots. */
    fun description(marks: DayMarks?): String? {
        val parts = listOfNotNull(
            marks?.appointments?.takeIf { it > 0 }?.let { if (it == 1) "1 appointment" else "$it appointments" },
            marks?.tasks?.takeIf { it > 0 }?.let { if (it == 1) "1 task due" else "$it tasks due" },
        )
        return if (parts.isEmpty()) null else "Has " + parts.joinToString(" and ")
    }
}
