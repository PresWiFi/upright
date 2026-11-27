package com.blakeriding.upright

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long

/**
 * The one-time move from Hourglass and Upright into Tether. The same file is copied into those apps
 * (package line changed), so keep it free of app-specific types.
 *
 * File: {"tetherExport": 1, "source": "hourglass"|"upright", "exportedAt": ms, "state": {...}}
 * where state is the app's own state JSON.
 */
object Transfer {
    const val VERSION = 1
    const val HOURGLASS = "hourglass"
    const val UPRIGHT = "upright"

    /**
     * Pairing keys are left out of Hourglass exports. A key in a file in Downloads could be used to
     * forge approvals; approvers pair again with the approver app instead.
     */
    val HOURGLASS_SKIP = setOf("approvers", "approving", "incoming", "pendingAsk", "lastAnswer")

    val json = Json { ignoreUnknownKeys = true; encodeDefaults = true; allowStructuredMapKeys = true }

    fun export(source: String, state: JsonElement, nowMs: Long): String {
        val skip = if (source == HOURGLASS) HOURGLASS_SKIP else emptySet()
        val trimmed = JsonObject(state.jsonObject.filterKeys { it !in skip })
        return json.encodeToString(
            JsonObject.serializer(),
            buildJsonObject {
                put("tetherExport", JsonPrimitive(VERSION))
                put("source", JsonPrimitive(source))
                put("exportedAt", JsonPrimitive(nowMs))
                put("state", trimmed)
            },
        )
    }

    data class File(val source: String, val exportedAt: Long, val state: JsonObject)

    /** Reads an export. Throws [IllegalArgumentException] with a readable message if it isn't one. */
    fun read(text: String): File {
        val o = try {
            json.parseToJsonElement(text).jsonObject
        } catch (_: Exception) {
            throw IllegalArgumentException("That file isn't an export from Hourglass or Upright.")
        }
        val version = o["tetherExport"]?.jsonPrimitive?.int
            ?: throw IllegalArgumentException("That file isn't an export from Hourglass or Upright.")
        require(version <= VERSION) { "That export is from a newer version. Update Tether first." }
        val source = o["source"]?.jsonPrimitive?.content
        require(source == HOURGLASS || source == UPRIGHT) { "Unknown export source: $source" }
        val state = o["state"] as? JsonObject ?: throw IllegalArgumentException("The export has no data in it.")
        return File(source, o["exportedAt"]?.jsonPrimitive?.long ?: 0L, state)
    }
}
