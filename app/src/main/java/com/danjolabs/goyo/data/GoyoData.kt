package com.danjolabs.goyo.data

import com.danjolabs.goyo.data.appointments.Appointment
import com.danjolabs.goyo.data.appointments.AppointmentCategory
import com.danjolabs.goyo.data.appointments.AppointmentGroup
import com.danjolabs.goyo.data.areas.Area
import com.danjolabs.goyo.data.backup.GoyoJson
import com.danjolabs.goyo.data.inbox.InboxItem
import com.danjolabs.goyo.data.memos.Memo
import com.danjolabs.goyo.data.settings.DevicePrefs
import com.danjolabs.goyo.data.settings.UserSettings
import com.danjolabs.goyo.data.storage.GoyoStorage
import com.danjolabs.goyo.data.tasks.Task
import com.danjolabs.goyo.lib.Ids
import com.danjolabs.goyo.lib.Positions
import kotlinx.serialization.Serializable

/**
 * Everything [GoyoStore] keeps between launches: the user's data, not UI state or device settings ([DevicePrefs]).
 * [GoyoStorage] keeps it in the database; as JSON ([GoyoJson]), with [version] for migrations, it is what Settings exports.
 */
@Serializable
data class GoyoData(
    val version: Int = VERSION,
    val settings: UserSettings = UserSettings(),
    val areas: List<Area> = emptyList(),
    val tasks: List<Task> = emptyList(),
    val memos: List<Memo> = emptyList(),
    val appointmentCategories: List<AppointmentCategory> = emptyList(),
    val appointmentGroups: List<AppointmentGroup> = emptyList(),
    val appointments: List<Appointment> = emptyList(),
    val inbox: List<InboxItem> = emptyList(),
) {
    companion object {
        /**
         * 2: an appointment's end is a date-time (`end`) instead of a time on its day (`endTime`).
         * 3: ids are UUIDv7 strings ([Ids]) instead of numbers from a counter (`lastId`).
         * 4: moments (`capturedAt`, `createdAt`, `completedAt`, `archivedAt`, `lastUsed`) carry their zone
         *    ("2026-12-03T10:00+09:00[Asia/Seoul]"); tasks and visits get the `zone` their dates are in.
         * 5: tasks, memos, appointment categories and groups have a `position` ([Positions]) instead of a task's
         *    `order` number or a place in the list.
         * 6: a task's subtasks are `subtaskById` (content) and `layout` (structure, as ids) instead of one `tree`.
         * 7: `groupView` moved out to [DevicePrefs]: it belongs to the device, not the user's data.
         * 8: the default persona is `settings.defaultPersonaId` instead of a persona's `isDefault`.
         * 9: personas are areas: `areas`, `areaId` and `settings.defaultAreaId`.
         * 10: an area's `color` is a code ("#2563eb") instead of one of five names.
         * 11: areas, subtasks, memos and appointment rows have `createdAt`, and subtasks `doneAt`. Older rows have
         *     none, as nothing says when it was.
         * 12: the server's names and fields: `createdAt` for `capturedAt`, `lastUsedAt` for `lastUsed`, `endAt` for
         *     `end`, a task's `note` and `deadlineZone` for `description` and `zone`. Every row has `createdAt`, areas
         *     have a `position`, and a subtask is done when it has a `doneAt`.
         */
        const val VERSION = 12
    }
}
