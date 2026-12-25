package com.danjolabs.goyo.data.storage

import com.danjolabs.goyo.data.GoyoData
import com.danjolabs.goyo.data.appointments.Appointment
import com.danjolabs.goyo.data.appointments.AppointmentCategory
import com.danjolabs.goyo.data.appointments.AppointmentGroup
import com.danjolabs.goyo.data.areas.Area
import com.danjolabs.goyo.data.inbox.InboxItem
import com.danjolabs.goyo.data.memos.Memo
import com.danjolabs.goyo.data.settings.UserSettings
import com.danjolabs.goyo.data.tasks.Subtask
import com.danjolabs.goyo.data.tasks.Task

/** [GoyoData] as the tables hold it. */
internal data class Rows(
    val settings: List<SettingRow>,
    val areas: List<Area>,
    val inbox: List<InboxItem>,
    val tasks: List<TaskRow>,
    val subtasks: List<SubtaskRow>,
    val memos: List<Memo>,
    val categories: List<AppointmentCategory>,
    val groups: List<AppointmentGroup>,
    val appointments: List<Appointment>,
) {
    fun toData(): GoyoData {
        val byTask = subtasks.groupBy { it.taskId }
        return GoyoData(
            settings = settings.firstOrNull {
                it.key == DEFAULT_AREA
            }?.let { UserSettings(it.value) } ?: UserSettings(),
            areas = areas,
            // By capture time, as the list is shown: an item put back by Undo is a newer row than its neighbours.
            inbox = inbox.sortedBy { it.createdAt.toInstant() },
            tasks = tasks.map { it.toTask(byTask[it.id].orEmpty()) },
            memos = memos,
            appointmentCategories = categories,
            appointmentGroups = groups,
            appointments = appointments,
        )
    }

    companion object {
        val Empty = Rows(
            emptyList(),
            emptyList(),
            emptyList(),
            emptyList(),
            emptyList(),
            emptyList(),
            emptyList(),
            emptyList(),
            emptyList(),
        )

        const val DEFAULT_AREA = "defaultAreaId"

        fun of(data: GoyoData) = Rows(
            settings = listOf(SettingRow(DEFAULT_AREA, data.settings.defaultAreaId)),
            areas = data.areas,
            inbox = data.inbox,
            tasks = data.tasks.map { it.toRow() },
            subtasks = data.tasks.flatMap { t ->
                t.subtaskById.values.map {
                    SubtaskRow(
                        it.id,
                        t.id,
                        it.title,
                        it.createdAt,
                        it.doneAt,
                        it.durationMinutes,
                        it.deletedAt,
                        it.conflictOf,
                    )
                }
            },
            memos = data.memos,
            categories = data.appointmentCategories,
            groups = data.appointmentGroups,
            appointments = data.appointments,
        )
    }
}

private fun Task.toRow() = TaskRow(
    id,
    title,
    note,
    areaId,
    deadline,
    dueTime,
    deadlineZone,
    completedAt,
    archivedAt,
    createdAt,
    position,
    layout,
    deletedAt,
    conflictOf,
)

private fun TaskRow.toTask(subtasks: List<SubtaskRow>) = Task(
    id, title, note, areaId, deadline, dueTime, deadlineZone, completedAt, archivedAt, createdAt, position,
    subtaskById = subtasks.associate {
        it.id to Subtask(it.id, it.title, it.createdAt, it.doneAt, it.durationMinutes, it.deletedAt, it.conflictOf)
    },
    layout = layout,
    deletedAt = deletedAt,
    conflictOf = conflictOf,
)
