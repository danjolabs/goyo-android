package com.danjolabs.goyo.data.sync

import com.danjolabs.goyo.data.appointments.Appointment
import com.danjolabs.goyo.data.appointments.AppointmentCategory
import com.danjolabs.goyo.data.appointments.AppointmentGroup
import com.danjolabs.goyo.data.areas.Area
import com.danjolabs.goyo.data.inbox.InboxItem
import com.danjolabs.goyo.data.memos.Memo
import com.danjolabs.goyo.data.storage.Rows
import com.danjolabs.goyo.data.storage.SubtaskRow
import com.danjolabs.goyo.data.storage.TaskRow
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.ZonedDateTime
import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

/**
 * What changed between two saves, as the mutations the server takes. A changed row has only its changed fields in
 * `set`, and what they were before in `base`; with those the server can tell which changes of two devices clash.
 */
internal object Changes {
    private class Table<T>(val entity: String, val serializer: KSerializer<T>, val rows: Rows.() -> List<T>) {
        /** The rows of [these] that aren't the same in [others], by id. */
        fun different(these: Rows, others: Rows): Map<String, JsonObject> {
            val same = others.rows().toHashSet()
            return these.rows().filterNot(same::contains).map(::toFields).associateBy {
                it.getValue("id").jsonPrimitive.content
            }
        }

        private fun toFields(row: T): JsonObject {
            val fields = json.encodeToJsonElement(serializer, row) as JsonObject
            return JsonObject(fields.mapValues { (name, value) -> forServer(name, value) })
        }
    }

    private val json = Json { encodeDefaults = true }

    /** A row comes after the ones it belongs to. */
    private val tables = listOf(
        Table("area", Area.serializer()) { areas },
        Table("appointmentCategory", AppointmentCategory.serializer()) { categories },
        Table("appointmentGroup", AppointmentGroup.serializer()) { groups },
        Table("appointment", Appointment.serializer()) { appointments },
        Table("task", TaskRow.serializer()) { tasks },
        Table("subtask", SubtaskRow.serializer()) { subtasks },
        Table("memo", Memo.serializer()) { memos },
        Table("inboxItem", InboxItem.serializer()) { inbox },
    )

    /** Fields the server takes only together. */
    private val units = listOf(
        setOf("date", "time", "endAt", "zone"),
        setOf("deadline", "dueTime", "deadlineZone"),
        setOf("completedAt", "archivedAt"),
        setOf("movedTo", "movedToId"),
    )

    fun between(before: Rows, after: Rows): List<JsonObject> {
        val changed = mutableListOf<JsonObject>()
        val deleted = mutableListOf<JsonObject>()
        for (table in tables) {
            val old = table.different(before, after)
            val new = table.different(after, before)
            for ((id, row) in new) {
                val set = if (id in old) changedFields(old.getValue(id), row) else row - "id"
                if (set.isEmpty()) continue
                val base = old[id]?.filterKeys { it in set }.orEmpty()
                val deletes = id in old && set["deletedAt"].let { it != null && it != JsonNull }
                (if (deletes) deleted else changed) += mutation(table.entity, id, set, base)
            }
            for ((id, row) in old - new.keys) {
                deleted += mutation(
                    table.entity,
                    id,
                    emptyMap(),
                    row.filter { (name, value) ->
                        name == "deletedAt" && value != JsonNull
                    },
                    purge = true,
                )
            }
        }
        val settings = (after.settings - before.settings.toSet()).map {
            buildJsonObject {
                put("entity", SETTING)
                put(
                    "set",
                    buildJsonObject {
                        put("key", it.key)
                        put("value", it.value)
                    },
                )
            }
        }
        // What is in an area or a group leaves it before the area or group goes, and an area stops being the default first.
        return changed + settings + deleted.asReversed()
    }

    private fun changedFields(old: JsonObject, new: JsonObject): Map<String, JsonElement> {
        val names = new.keys.filterTo(mutableSetOf()) { old[it] != new[it] }
        units.filter { unit -> unit.any(names::contains) }.forEach { unit -> names += unit.filter(new::containsKey) }
        return new.filterKeys(names::contains)
    }

    private fun mutation(
        entity: String,
        id: String,
        set: Map<String, JsonElement>,
        base: Map<String, JsonElement>,
        purge: Boolean = false,
    ) = buildJsonObject {
        put("entity", entity)
        put("id", id)
        put("set", JsonObject(set))
        put("base", JsonObject(base))
        if (purge) put("purge", true)
    }

    const val SETTING = "setting"

    private val momentFields = setOf("createdAt", "deletedAt", "completedAt", "archivedAt", "doneAt", "lastUsedAt")
    private val zoneFields = setOf("zone", "deadlineZone")

    /** The server knows the zones of the IANA database only, and a device can be set to a bare offset. */
    private fun forServer(name: String, value: JsonElement): JsonElement = when {
        value == JsonNull -> value

        name in momentFields -> {
            val moment = ZonedDateTime.parse(value.jsonPrimitive.content)
            val zone = namedZone(moment.zone)
            // A moment in an offset that has no name is still the same moment in UTC.
            JsonPrimitive(moment.withZoneSameInstant(zone ?: UTC).toString())
        }

        name in zoneFields -> ZoneId.of(value.jsonPrimitive.content).let {
            JsonPrimitive((namedZone(it) ?: it.normalized()).id)
        }

        else -> value
    }

    private val UTC = ZoneId.of("UTC")

    /** [zone] when it has a name, or the one for its offset, which only whole hours have; null when there is none. */
    private fun namedZone(zone: ZoneId): ZoneId? {
        if ('/' in zone.id) return zone
        val offset = zone.normalized() as? ZoneOffset ?: return zone
        val hours = offset.totalSeconds / 3600
        return when {
            offset.totalSeconds == 0 -> UTC

            offset.totalSeconds % 3600 != 0 || hours !in -12..14 -> null

            // These names count the other way: Etc/GMT-9 is nine hours ahead.
            else -> ZoneId.of("Etc/GMT%+d".format(-hours))
        }
    }
}
