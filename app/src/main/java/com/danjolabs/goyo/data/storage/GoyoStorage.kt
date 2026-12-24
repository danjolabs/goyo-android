package com.danjolabs.goyo.data.storage

import androidx.room.withTransaction
import com.danjolabs.goyo.data.GoyoData
import com.danjolabs.goyo.data.GoyoStore
import com.danjolabs.goyo.data.appointments.Appointment
import com.danjolabs.goyo.data.appointments.AppointmentCategory
import com.danjolabs.goyo.data.appointments.AppointmentGroup
import com.danjolabs.goyo.data.areas.Area
import com.danjolabs.goyo.data.inbox.InboxItem
import com.danjolabs.goyo.data.memos.Memo
import com.danjolabs.goyo.data.settings.UserSettings
import com.danjolabs.goyo.data.tasks.Subtask
import com.danjolabs.goyo.data.tasks.Task
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Keeps [GoyoData] in [db]. The app works on the data in memory ([GoyoStore]), so this reads it all once, and each
 * save writes only the rows that changed since the last one, in one transaction.
 */
class GoyoStorage(private val db: GoyoDatabase) {
    private val mutex = Mutex()

    /** What the database holds; null until it has been read. */
    private var saved: Rows? = null

    /** The saved data; null when nothing has been saved yet. */
    suspend fun load(): GoyoData? = mutex.withLock { read().takeIf { it.settings.isNotEmpty() }?.toData() }

    /** Returns whether there was anything to write. When it throws, nothing was written. */
    suspend fun save(data: GoyoData): Boolean = withContext(Dispatchers.Default) { mutex.withLock { write(data) } }

    private suspend fun write(data: GoyoData): Boolean {
        val before = saved ?: read()
        val after = Rows.of(data)
        if (after == before) return false
        db.withTransaction {
            db.settings().write(before.settings, after.settings) { it.key }
            db.areas().write(before.areas, after.areas) { it.id }
            db.inbox().write(before.inbox, after.inbox) { it.id }
            db.tasks().write(before.tasks, after.tasks) { it.id }
            db.subtasks().write(before.subtasks, after.subtasks) { it.id }
            db.memos().write(before.memos, after.memos) { it.id }
            db.categories().write(before.categories, after.categories) { it.id }
            db.groups().write(before.groups, after.groups) { it.id }
            db.appointments().write(before.appointments, after.appointments) { it.id }
        }
        saved = after
        return true
    }

    private suspend fun read(): Rows = db.withTransaction {
        Rows(
            db.settings().all(), db.areas().all(), db.inbox().all(), db.tasks().all(), db.subtasks().all(),
            db.memos().all(), db.categories().all(), db.groups().all(), db.appointments().all(),
        )
    }.also { saved = it }

    private suspend fun <T> RowDao<T>.write(before: List<T>, after: List<T>, key: (T) -> String) {
        val old = before.associateBy(key)
        val kept = after.mapTo(HashSet(), key)
        delete(before.filter { key(it) !in kept })
        upsert(after.filter { old[key(it)] != it })
    }
}

/** [GoyoData] as the tables hold it. */
private data class Rows(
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
            settings = settings.firstOrNull { it.key == DEFAULT_AREA }?.let { UserSettings(it.value) } ?: UserSettings(),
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
        private const val DEFAULT_AREA = "defaultAreaId"

        fun of(data: GoyoData) = Rows(
            settings = listOf(SettingRow(DEFAULT_AREA, data.settings.defaultAreaId)),
            areas = data.areas,
            inbox = data.inbox,
            tasks = data.tasks.map { it.toRow() },
            subtasks = data.tasks.flatMap { t ->
                t.subtaskById.values.map {
                    SubtaskRow(it.id, t.id, it.title, it.createdAt, it.doneAt, it.durationMinutes, it.deletedAt, it.conflictOf)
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
    id, title, note, areaId, deadline, dueTime, deadlineZone, completedAt, archivedAt, createdAt, position, layout, deletedAt, conflictOf,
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
