package com.danjolabs.goyo.data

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
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import java.io.FileOutputStream
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter

/**
 * Everything [GoyoStore] keeps between launches: the user's data, not UI state. One JSON file, with [version] for
 * later migrations. [lastId] is the id counter, so new ids never reuse a saved one.
 */
@Serializable
data class GoyoData(
    val version: Int = VERSION,
    val lastId: Long = 0,
    val personas: List<Persona> = emptyList(),
    val tasks: List<Task> = emptyList(),
    val memos: List<Memo> = emptyList(),
    val appointmentCategories: List<AppointmentCategory> = emptyList(),
    val appointmentGroups: List<AppointmentGroup> = emptyList(),
    val appointments: List<Appointment> = emptyList(),
    val inbox: List<InboxItem> = emptyList(),
    /** The group page's Summary / Timeline choice (spec §5.4: remembered per device). */
    val groupView: GroupView = GroupView.Summary,
) {
    companion object {
        /** 2: an appointment's end is a date-time ([Appointment.end]) instead of a time on its day (`endTime`). */
        const val VERSION = 2
    }
}

/**
 * Brings a saved file's JSON up to [GoyoData.VERSION] before it is decoded, one step per version. A file with no
 * `version` is version 1.
 */
internal object GoyoMigrations {
    fun migrate(root: JsonObject): JsonObject {
        var json = root
        val version = json["version"]?.jsonPrimitive?.intOrNull ?: 1
        if (version < 2) json = endTimesToEnds(json)
        return json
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
            val json = JSON.parseToJsonElement(file.readText()).jsonObject
            val version = json["version"]?.jsonPrimitive?.intOrNull ?: 1
            require(version <= GoyoData.VERSION) { "File version $version is newer than ${GoyoData.VERSION}" }
            JSON.decodeFromJsonElement(GoyoData.serializer(), GoyoMigrations.migrate(json))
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
                out.write(JSON.encodeToString(GoyoData.serializer(), data).toByteArray(Charsets.UTF_8))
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
    }
}

/**
 * Saves [store] to [persistence] after it changes: [snapshotFlow] watches [GoyoStore.toData], waits for
 * [debounceMillis] of quiet, then writes on [Dispatchers.IO]. Its scope outlives the screen, so a save started in
 * onStop finishes even if the activity is going away.
 */
@OptIn(FlowPreview::class)
class StoreAutoSaver(
    private val store: GoyoStore,
    private val persistence: GoyoPersistence,
    private val debounceMillis: Long = 500,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate),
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

    fun stop() {
        watching?.cancel()
        watching = null
    }

    private suspend fun write(data: GoyoData) = mutex.withLock {
        if (data == lastSaved) return@withLock
        withContext(Dispatchers.IO) { persistence.save(data) }
        lastSaved = data
    }
}
