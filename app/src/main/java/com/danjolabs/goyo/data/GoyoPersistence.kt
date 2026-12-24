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
import android.util.Log
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import java.io.File
import java.io.FileOutputStream
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * Everything [GoyoStore] keeps between launches: the user's data, not UI state or device settings ([DevicePrefs]).
 * One JSON file, with [version] for later migrations.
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
         * 2: an appointment's end is a date-time ([Appointment.end]) instead of a time on its day (`endTime`).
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
         */
        const val VERSION = 11
    }
}

/**
 * Brings a saved file's JSON up to [GoyoData.VERSION] before it is decoded, one step per version. A file with no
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
        return json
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

/**
 * Reads and writes [GoyoData] as JSON in [file]. Writes go to a temp file that is then renamed over [file], so a
 * crash mid-write leaves the old file whole. A file that can't be read is copied aside (`*.corrupt-<time>.json`)
 * and [load] returns null, so the app starts empty instead of crashing.
 */
class GoyoPersistence(
    val file: File,
    private val log: (String, Throwable?) -> Unit = { msg, e -> Log.w(TAG, msg, e) },
) {
    private val lock = Any()

    /** The saved data; null when there is no file yet or it can't be read. */
    fun load(): GoyoData? = synchronized(lock) {
        if (!file.exists()) return null
        try {
            decode(JSON.parseToJsonElement(file.readText()).jsonObject)
        } catch (e: Exception) {
            val stamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss"))
            val copy = File(file.parentFile, "${file.nameWithoutExtension}.corrupt-$stamp.json")
            val kept = runCatching { file.copyTo(copy, overwrite = true) }.isSuccess
            log("Couldn't read ${file.name}; starting empty" + if (kept) ". Kept a copy as ${copy.name}" else "", e)
            null
        }
    }

    /** Writes [data] atomically: temp file, fsync, rename. */
    fun save(data: GoyoData) = synchronized(lock) {
        try {
            file.parentFile?.mkdirs()
            val tmp = File(file.parentFile, "${file.name}.tmp")
            FileOutputStream(tmp).use { out ->
                out.write(encode(data).toByteArray(Charsets.UTF_8))
                out.fd.sync()
            }
            if (!tmp.renameTo(file)) error("Couldn't rename ${tmp.name} to ${file.name}")
        } catch (e: Exception) {
            log("Couldn't save ${file.name}", e)
        }
    }

    companion object {
        private const val TAG = "GoyoPersistence"
        const val FILE_NAME = "goyo-data.json"

        internal val JSON = Json {
            ignoreUnknownKeys = true
            encodeDefaults = true
            prettyPrint = true
        }

        fun encode(data: GoyoData): String = JSON.encodeToString(GoyoData.serializer(), data)

        /** Reads a saved file of this version or an older one; throws if it can't be read or is from a newer app. */
        fun decode(json: JsonObject): GoyoData {
            val version = json["version"]?.jsonPrimitive?.intOrNull ?: 1
            require(version <= GoyoData.VERSION) { "File version $version is newer than ${GoyoData.VERSION}" }
            return JSON.decodeFromJsonElement(GoyoData.serializer(), GoyoMigrations.migrate(json))
        }
    }
}

/**
 * Saves [store] to [persistence] after it changes: [snapshotFlow] watches [GoyoStore.toData], waits for
 * [debounceMillis] of quiet, then writes on [Dispatchers.IO]. Its scope outlives the screen, so a save started in
 * onStop finishes even if the activity is going away. [onSaved] runs after each write that changed the file.
 */
@OptIn(FlowPreview::class)
class StoreAutoSaver(
    private val store: GoyoStore,
    private val persistence: GoyoPersistence,
    private val debounceMillis: Long = 500,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate),
    private val onSaved: suspend () -> Unit = {},
) {
    private val mutex = Mutex()
    private var lastSaved: GoyoData? = null
    private var watching: Job? = null

    fun start() {
        if (watching != null) return
        lastSaved = store.toData()
        watching = scope.launch {
            snapshotFlow { store.toData() }.drop(1).debounce(debounceMillis).collect { write(it) }
        }
    }

    /** Saves now (onStop). The data is read here, on the caller's thread; the write happens off it. */
    fun saveNow() {
        val data = store.toData()
        scope.launch { write(data) }
    }

    /**
     * Saves now and returns once the file is written. For changes made where nothing may be left running to save
     * them later, such as a home-screen widget's action.
     */
    suspend fun flush() = write(store.toData())

    fun stop() {
        watching?.cancel()
        watching = null
    }

    private suspend fun write(data: GoyoData) = mutex.withLock {
        if (data == lastSaved) return@withLock
        withContext(Dispatchers.IO) { persistence.save(data) }
        lastSaved = data
        onSaved()
    }
}
