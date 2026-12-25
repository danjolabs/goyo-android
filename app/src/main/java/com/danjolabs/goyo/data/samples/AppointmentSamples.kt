package com.danjolabs.goyo.data.samples

import com.danjolabs.goyo.data.appointments.Appointment
import com.danjolabs.goyo.data.appointments.AppointmentCategory
import com.danjolabs.goyo.data.appointments.AppointmentGroup
import com.danjolabs.goyo.data.appointments.AppointmentStore
import com.danjolabs.goyo.data.areas.Area
import com.danjolabs.goyo.lib.Positions
import com.danjolabs.goyo.lib.sampleId
import com.danjolabs.goyo.ui.theme.AreaColor
import java.time.LocalDate
import java.time.LocalTime
import java.time.temporal.ChronoUnit

/** The day the dates below were written for. They move with the store's today, so "in 12 days" reads the same any day. */
private val SAMPLES_TODAY: LocalDate = LocalDate.of(2026, 12, 3)

/** Sample appointments. Adds a Health area to the sample tasks' areas. */
internal fun AppointmentStore.seed() {
    val now = store.moment()
    val areas = store.areas.items
    val health = areas.firstOrNull { it.name == "Health" }
        ?: Area(sampleId(4), "Health", AreaColor.Green, now, Positions.after(areas.lastOrNull()?.position)).also {
            areas.add(it)
        }
    val personal = areas.firstOrNull { it.name == "Personal" } ?: store.areas.default
    val shift = ChronoUnit.DAYS.between(SAMPLES_TODAY, store.today())
    fun d(y: Int, m: Int, day: Int): LocalDate = LocalDate.of(y, m, day).plusDays(shift)

    categories.addAll(
        listOf(
            AppointmentCategory(sampleId(301), "병원", health.id, "1", now),
            AppointmentCategory(sampleId(303), "미용", personal.id, "2", now),
        ),
    )
    groups.addAll(
        listOf(
            AppointmentGroup(sampleId(311), "치과 - AAA 치과", sampleId(301), "1", now),
            AppointmentGroup(sampleId(312), "안과 - BBB 안과", sampleId(301), "2", now),
            AppointmentGroup(sampleId(313), "피부과 - DDD 피부과", sampleId(301), "3", now),
            AppointmentGroup(sampleId(315), "머리 - CCC 헤어", sampleId(303), "1", now),
        ),
    )
    sort()
    var id = 330L
    fun a(group: Int, date: LocalDate, note: String, time: LocalTime? = null, end: LocalTime? = null) = Appointment(
        sampleId(++id),
        sampleId(group),
        date,
        time,
        note,
        end?.let(date::atTime),
        createdAt = now,
    ).checked()
    items.addAll(
        listOf(
            a(311, d(2026, 11, 12), "Filling, lower left"),
            a(311, d(2026, 12, 15), "Scaling. Bring the insurance card.", LocalTime.of(15, 0), LocalTime.of(16, 0)),
            a(312, d(2026, 6, 4), "New glasses prescription"),
            a(
                313,
                d(2026, 12, 11),
                "First visit. Ask about the rash on the arm.",
                LocalTime.of(10, 30),
                LocalTime.of(11, 15),
            ),
            a(315, d(2026, 9, 17), "Cut and perm"),
            a(315, d(2026, 10, 29), "Cut, a bit shorter at the back"),
            a(315, d(2026, 12, 12), "Cut", LocalTime.of(11, 0), LocalTime.of(12, 0)),
        ),
    )
}
