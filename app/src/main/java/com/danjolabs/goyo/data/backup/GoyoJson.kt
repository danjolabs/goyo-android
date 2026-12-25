package com.danjolabs.goyo.data.backup

import com.danjolabs.goyo.data.GoyoData
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive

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
