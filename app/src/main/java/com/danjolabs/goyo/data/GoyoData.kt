package com.danjolabs.goyo.data

import com.danjolabs.goyo.data.model.Appointment
import com.danjolabs.goyo.data.model.AppointmentCategory
import com.danjolabs.goyo.data.model.AppointmentGroup
import com.danjolabs.goyo.data.model.Ids
import com.danjolabs.goyo.data.model.InboxItem
import com.danjolabs.goyo.data.model.Memo
import com.danjolabs.goyo.data.model.Area
import com.danjolabs.goyo.data.model.Positions
import com.danjolabs.goyo.data.model.Task
import com.danjolabs.goyo.data.model.UserSettings
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit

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

/**
 * Brings an exported file's JSON up to [GoyoData.VERSION] before it is decoded, one step per version. A file with no
 * `version` is version 1.
 */
internal object GoyoMigrations {
    /** [zone] is the device's: the zone that version 3's wall-clock values were in. */
    fun migrate(root: JsonObject, zone: ZoneId = ZoneId.systemDefault()): JsonObject {
        var json = root
        val version = json["version"]?.jsonPrimitive?.intOrNull ?: 1
        if (version < 2) json = endTimesToEnds(json)
        if (version < 3) json = idsToUuids(json)
        if (version < 4) json = momentsWithZones(json, zone)
        if (version < 5) json = positions(json)
        if (version < 6) json = subtasksApart(json)
        if (version < 7) json = withVersion(JsonObject(json - "groupView"), 7)
        if (version < 8) json = defaultPersonaToSettings(json)
        if (version < 9) json = personasToAreas(json)
        if (version < 10) json = colorsToCodes(json)
        if (version < 11) json = withVersion(json, 11)
        if (version < 12) json = serverFields(json, zone)
        return json
    }

    /**
     * Version 11 → 12. A row that never said when it was made gets the time in its id, or now when the id has none. A
     * subtask that was done without saying when gets its task's completion, or else its own creation.
     */
    private fun serverFields(root: JsonObject, zone: ZoneId): JsonObject {
        val now = Instant.now()
        fun JsonObject.has(key: String) = this[key].let { it != null && it !is JsonNull }
        fun JsonObject.renamed(vararg names: Pair<String, String>): JsonObject {
            val to = names.toMap()
            return JsonObject(entries.associate { (k, v) -> (to[k] ?: k) to v })
        }
        fun JsonObject.made(): JsonObject {
            if (has("createdAt")) return this
            val at = (this["id"] as? JsonPrimitive)?.content?.let(Ids::madeAt) ?: now
            return JsonObject(this + ("createdAt" to JsonPrimitive(at.truncatedTo(ChronoUnit.MILLIS).atZone(zone).toString())))
        }
        fun JsonObject.without(key: String, unless: String) = if (has(unless)) this else JsonObject(this + (key to JsonNull))
        fun subtask(s: JsonObject, task: JsonObject): JsonObject {
            val own = s.made()
            val done = (s["done"] as? JsonPrimitive)?.booleanOrNull == true
            val doneAt = when {
                s.has("doneAt") -> s.getValue("doneAt")
                !done -> JsonNull
                task.has("completedAt") -> task.getValue("completedAt")
                else -> own.getValue("createdAt")
            }
            return JsonObject(own - "done" + ("doneAt" to doneAt))
        }
        fun task(t: JsonObject): JsonObject {
            val renamed = t.renamed("description" to "note", "zone" to "deadlineZone").made().without("deadlineZone", unless = "deadline")
            val subtasks = (t["subtaskById"] as? JsonObject)?.mapValues { (_, s) -> subtask(s.jsonObject, renamed) } ?: return renamed
            return JsonObject(renamed + ("subtaskById" to JsonObject(subtasks)))
        }
        fun list(key: String, f: (JsonObject) -> JsonObject): Pair<String, JsonElement>? =
            (root[key] as? JsonArray)?.let { a -> key to JsonArray(a.map { (it as? JsonObject)?.let(f) ?: it }) }
        val positions = Positions.sequence((root["areas"] as? JsonArray)?.size ?: 0).iterator()
        val changed = listOfNotNull(
            list("areas") { JsonObject(it.made() + ("position" to JsonPrimitive(positions.next()))) },
            list("tasks", ::task),
            list("memos") { it.renamed("lastUsed" to "lastUsedAt").made() },
            list("appointmentCategories") { it.made() },
            list("appointmentGroups") { it.made() },
            list("appointments") { it.renamed("end" to "endAt").made().without("zone", unless = "time") },
            list("inbox") { it.renamed("capturedAt" to "createdAt") },
        )
        return withVersion(JsonObject(root + changed), 12)
    }

    /** Version 9 → 10: the five colour names become the codes they were drawn in. */
    private fun colorsToCodes(root: JsonObject): JsonObject {
        val codes = mapOf("Blue" to "#2563eb", "Gray" to "#737373", "Brown" to "#92400e", "Green" to "#16a34a", "Purple" to "#9333ea")
        val areas = (root["areas"] as? JsonArray)?.map { a ->
            val code = ((a as? JsonObject)?.get("color") as? JsonPrimitive)?.let { codes[it.content] }
            if (code == null) a else JsonObject((a as JsonObject) + ("color" to JsonPrimitive(code)))
        }
        return withVersion(if (areas == null) root else JsonObject(root + ("areas" to JsonArray(areas))), 10)
    }

    /** Version 8 → 9: `personas`, `personaId` and `settings.defaultPersonaId` take their new names. */
    private fun personasToAreas(root: JsonObject): JsonObject {
        fun renamed(o: JsonObject, from: String, to: String) =
            JsonObject(o.entries.associate { (k, v) -> (if (k == from) to else k) to v })
        fun list(key: String): Pair<String, JsonElement>? = (root[key] as? JsonArray)?.let { a ->
            key to JsonArray(a.map { (it as? JsonObject)?.let { o -> renamed(o, "personaId", "areaId") } ?: it })
        }
        val settings = (root["settings"] as? JsonObject)?.let { "settings" to renamed(it, "defaultPersonaId", "defaultAreaId") }
        val changed = listOfNotNull(list("tasks"), list("appointmentCategories"), settings)
        return withVersion(renamed(JsonObject(root + changed), "personas", "areas"), 9)
    }

    /** Version 7 → 8: the persona marked `isDefault` (else the first) becomes `settings.defaultPersonaId`. */
    private fun defaultPersonaToSettings(root: JsonObject): JsonObject {
        val personas = (root["personas"] as? JsonArray)?.filterIsInstance<JsonObject>().orEmpty()
        val default = personas.firstOrNull { it["isDefault"]?.jsonPrimitive?.booleanOrNull == true } ?: personas.firstOrNull()
        val changed = buildMap<String, JsonElement> {
            if (root["personas"] is JsonArray) put("personas", JsonArray(personas.map { JsonObject(it - "isDefault") }))
            default?.get("id")?.let { put("settings", JsonObject(mapOf("defaultPersonaId" to it))) }
        }
        return withVersion(JsonObject(root + changed), 8)
    }

    /** Version 5 → 6: `tree` ([[{id, title, …}]]) becomes `subtaskById` ({id: {id, title, …}}) and `layout` ([[id]]). */
    private fun subtasksApart(root: JsonObject): JsonObject {
        val tasks = root["tasks"] as? JsonArray ?: return withVersion(root, 6)
        val migrated = JsonArray(
            tasks.map { element ->
                val t = element as? JsonObject ?: return@map element
                val tree = (t["tree"] as? JsonArray)?.map { g -> (g as JsonArray).map { it.jsonObject } }.orEmpty()
                val byId = JsonObject(tree.flatten().associateBy { it["id"]!!.jsonPrimitive.content })
                val layout = JsonArray(tree.map { g -> JsonArray(g.map { it["id"]!! }) })
                JsonObject(t - "tree" + ("subtaskById" to byId) + ("layout" to layout))
            },
        )
        return withVersion(JsonObject(root + ("tasks" to migrated)), 6)
    }

    /**
     * Version 4 → 5: each reorderable list gets positions in the order it was in: tasks by their `order` number
     * (which is dropped), memos, appointment categories and groups by their place in the saved list.
     */
    private fun positions(root: JsonObject): JsonObject {
        fun placed(key: String, sortKey: (JsonObject) -> Int): Pair<String, JsonElement>? {
            val list = (root[key] as? JsonArray)?.filterIsInstance<JsonObject>() ?: return null
            val ranked = list.withIndex().sortedBy { (i, o) -> sortKey(o).toLong() * 100_000 + i }.map { it.value }
            val position = ranked.zip(Positions.sequence(ranked.size)).toMap()
            return key to JsonArray(list.map { o -> JsonObject(o - "order" + ("position" to JsonPrimitive(position.getValue(o)))) })
        }
        val changed = listOfNotNull(
            placed("tasks") { it["order"]?.jsonPrimitive?.intOrNull ?: 0 },
            placed("memos") { 0 },
            placed("appointmentCategories") { 0 },
            placed("appointmentGroups") { 0 },
        )
        return withVersion(JsonObject(root + changed), 5)
    }

    private val MOMENT_KEYS = setOf("capturedAt", "createdAt", "completedAt", "archivedAt", "lastUsed")

    /**
     * Version 3 → 4: the wall-clock moments were the device's local time, so each gets the device's [zone]
     * ("2026-12-03T10:00" → "2026-12-03T10:00+09:00[Asia/Seoul]"). Tasks and visits get `zone` too, the zone their
     * deadline or date was meant in.
     */
    private fun momentsWithZones(root: JsonObject, zone: ZoneId): JsonObject {
        fun moments(o: JsonObject) = JsonObject(
            o.mapValues { (k, v) ->
                val p = v as? JsonPrimitive
                if (k in MOMENT_KEYS && p != null && p.isString) {
                    JsonPrimitive(LocalDateTime.parse(p.content).atZone(zone).toString())
                } else {
                    v
                }
            },
        )
        fun withZone(o: JsonObject) = if ("zone" in o) o else JsonObject(o + ("zone" to JsonPrimitive(zone.id)))
        fun list(key: String, f: (JsonObject) -> JsonObject): Pair<String, JsonElement>? =
            (root[key] as? JsonArray)?.let { a -> key to JsonArray(a.map { (it as? JsonObject)?.let(f) ?: it }) }
        val changed = listOfNotNull(
            list("inbox", ::moments),
            list("memos", ::moments),
            list("tasks") { withZone(moments(it)) },
            list("appointments", ::withZone),
        )
        return withVersion(JsonObject(root + changed), 4)
    }

    /** The keys whose values are ids: an entity's own `id` and its references to other entities. */
    private val ID_KEYS = setOf("id", "personaId", "categoryId", "groupId")

    /**
     * Version 2 → 3: every numeric id becomes a new UUIDv7. The old counter gave each entity a number no other
     * entity had, so one map from number to UUID keeps every reference (a task's persona, a group's category,
     * a visit's group) pointing at the same entity. `lastId` is dropped.
     */
    private fun idsToUuids(root: JsonObject): JsonObject {
        val uuids = HashMap<String, String>()
        fun remap(e: JsonElement): JsonElement = when (e) {
            is JsonObject -> JsonObject(
                e.mapValues { (k, v) ->
                    val p = v as? JsonPrimitive
                    if (k in ID_KEYS && p != null && !p.isString && p.longOrNull != null) {
                        JsonPrimitive(uuids.getOrPut(p.content) { Ids.new() })
                    } else {
                        remap(v)
                    }
                },
            )
            is JsonArray -> JsonArray(e.map(::remap))
            else -> e
        }
        return withVersion(JsonObject(remap(root).jsonObject - "lastId"), 3)
    }

    /**
     * Version 1 → 2: an appointment's `endTime` ("16:00", on the appointment's own day) becomes `end`
     * ("2026-12-15T16:00", that day at that time). One that wasn't after the start is kept as it was saved, and the
     * store drops it as before ([Appointment.withValidEnd]).
     */
    private fun endTimesToEnds(root: JsonObject): JsonObject {
        val appointments = root["appointments"] as? JsonArray ?: return withVersion(root, 2)
        val migrated = JsonArray(
            appointments.map { element ->
                val a = element as? JsonObject ?: return@map element
                val endTime = a["endTime"]?.jsonPrimitive?.contentOrNull
                val date = a["date"]?.jsonPrimitive?.contentOrNull
                val fields = a.toMutableMap()
                fields.remove("endTime")
                if (endTime != null && date != null && "end" !in a) {
                    fields["end"] = JsonPrimitive(LocalDate.parse(date).atTime(LocalTime.parse(endTime)).toString())
                }
                JsonObject(fields)
            },
        )
        return withVersion(JsonObject(root + ("appointments" to migrated)), 2)
    }

    private fun withVersion(root: JsonObject, version: Int) = JsonObject(root + ("version" to JsonPrimitive(version)))
}

/** [GoyoData] as text, for the file Settings exports and imports. */
object GoyoJson {
    internal val format = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = true
    }

    fun encode(data: GoyoData): String = format.encodeToString(GoyoData.serializer(), data)

    /** Reads a file of this version or an older one; throws if it can't be read or is from a newer app. */
    fun decode(json: JsonObject): GoyoData {
        val version = json["version"]?.jsonPrimitive?.intOrNull ?: 1
        require(version <= GoyoData.VERSION) { "File version $version is newer than ${GoyoData.VERSION}" }
        return format.decodeFromJsonElement(GoyoData.serializer(), GoyoMigrations.migrate(json))
    }
}
