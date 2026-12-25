package com.danjolabs.goyo.data.backup

import com.danjolabs.goyo.data.GoyoData
import java.time.LocalDate
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * The file Settings exports and imports: all the data, trash included, so a phone that imports it ends up
 * with exactly what the other one had.
 */
object GoyoBackup {
    const val MIME_TYPE = "application/json"

    fun fileName(today: LocalDate): String = "goyo-$today.json"

    fun export(data: GoyoData): String = GoyoJson.encode(data)

    sealed interface Import {
        data class Ready(val data: GoyoData) : Import

        /** Made by a newer app, which may keep things this one would lose. */
        data object TooNew : Import
        data object NotABackup : Import
    }

    fun read(text: String): Import {
        // Some editors and file apps put a byte order mark in front, which isn't valid JSON.
        val json = runCatching {
            GoyoJson.format.parseToJsonElement(text.removePrefix("\uFEFF")).jsonObject
        }.getOrNull()
        // Every field has a default, so any other JSON object would read as empty data and wipe the phone.
        if (json == null || !looksLikeData(json)) return Import.NotABackup
        val version = runCatching {
            json.getValue("version").jsonPrimitive.intOrNull
        }.getOrNull() ?: return Import.NotABackup
        if (version > GoyoData.VERSION) return Import.TooNew
        return runCatching { GoyoJson.decode(json) }.fold({ Import.Ready(it) }, { Import.NotABackup })
    }

    private fun looksLikeData(json: JsonObject) = (json["areas"] is JsonArray || json["personas"] is JsonArray) &&
        json["tasks"] is JsonArray &&
        json["inbox"] is JsonArray

    /** "3 tasks, 1 memo, 0 appointments and 2 inbox items", without what is in the trash. */
    fun describe(data: GoyoData): String {
        fun count(n: Int, one: String) = if (n == 1) "1 $one" else "$n ${one}s"
        return listOf(
            count(data.tasks.count { it.deletedAt == null }, "task"),
            count(data.memos.count { it.deletedAt == null }, "memo"),
            count(data.appointments.count { it.deletedAt == null }, "appointment"),
        ).joinToString(", ") + " and " + count(data.inbox.count { it.deletedAt == null }, "inbox item")
    }
}
