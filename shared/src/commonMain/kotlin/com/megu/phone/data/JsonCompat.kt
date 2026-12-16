package com.megu.phone.data

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/*
 * org.json only exists on Android, so the data layer reads and writes JSON with kotlinx.serialization's
 * element tree (JsonObject, JsonArray...). This file gives that tree the handful of org.json calls
 * the app was written with (optString, optInt, getJSONObject...), and makes them behave the same way,
 * so the parsing code keeps working on data it already handled:
 *
 *  - Missing or null fields do not throw in the opt* calls; they give the fallback.
 *  - Numbers and strings convert into each other like org.json does: optInt("5") is 5, optString of the
 *    number 7 is "7", and optString of a JSON null is the text "null" (yes, really: Account.poll relies
 *    on that, see the `!= "null"` check on the avatar).
 *  - get* calls throw JsonException when the field is missing or of the wrong kind.
 *  - Text that is not JSON (an HTML error page, say) throws JsonException, which classifyFailure treats
 *    like org.json's JSONException.
 *
 * What is NOT copied: org.json's leniency (single quotes, comments, text after the value). The site and
 * AniList send strict JSON, and everything the app stored itself was written as strict JSON.
 */

/** Plays the part of org.json.JSONException. */
class JsonException(message: String, cause: Throwable? = null) : Exception(message, cause)

private fun parseElement(text: String): JsonElement =
    try {
        Json.parseToJsonElement(text)
    } catch (e: IllegalArgumentException) {
        // kotlinx.serialization's SerializationException is an IllegalArgumentException.
        throw JsonException(e.message ?: "Invalid JSON", e)
    }

/** Like `JSONObject(text)`: throws [JsonException] unless the text is a JSON object. */
fun parseJsonObject(text: String): JsonObject =
    parseElement(text) as? JsonObject ?: throw JsonException("Value is not a JSON object")

/** Like `JSONArray(text)`: throws [JsonException] unless the text is a JSON array. */
fun parseJsonArray(text: String): JsonArray =
    parseElement(text) as? JsonArray ?: throw JsonException("Value is not a JSON array")

// ---------------------------------------------------------------- converting values

/** org.json's JSON.toString: text for anything that has a value; a JSON null is "null". */
private fun JsonElement?.asText(): String? = when (this) {
    null -> null
    is JsonPrimitive -> content
    else -> toString()
}

/** org.json's number conversions: a number, or a string that parses as one. Long or Double. */
private fun JsonElement?.asNumber(): Number? {
    val p = this as? JsonPrimitive ?: return null
    if (p is JsonNull) return null
    val text = p.content
    if (p.isString) return text.toDoubleOrNull()
    if (text == "true" || text == "false") return null
    return text.toLongOrNull() ?: text.toDoubleOrNull()
}

/** org.json's boolean conversion: true/false, or the strings "true"/"false" in any case. */
private fun JsonElement?.asBoolean(): Boolean? {
    val p = this as? JsonPrimitive ?: return null
    if (p is JsonNull) return null
    val text = p.content
    if (!p.isString) {
        return when (text) {
            "true" -> true
            "false" -> false
            else -> null
        }
    }
    return when {
        text.equals("true", ignoreCase = true) -> true
        text.equals("false", ignoreCase = true) -> false
        else -> null
    }
}

private fun mismatch(what: String, wanted: String): JsonException =
    JsonException("$what is missing or is not $wanted")

// ---------------------------------------------------------------- reading an object

fun JsonObject.has(key: String): Boolean = containsKey(key)

/** True when the key is absent or its value is a JSON null. */
fun JsonObject.isNull(key: String): Boolean {
    val v = this[key]
    return v == null || v is JsonNull
}

fun JsonObject.optString(key: String, fallback: String = ""): String = this[key].asText() ?: fallback

fun JsonObject.optInt(key: String, fallback: Int = 0): Int = this[key].asNumber()?.toInt() ?: fallback

fun JsonObject.optLong(key: String, fallback: Long = 0L): Long = this[key].asNumber()?.toLong() ?: fallback

fun JsonObject.optDouble(key: String, fallback: Double = Double.NaN): Double =
    this[key].asNumber()?.toDouble() ?: fallback

fun JsonObject.optBoolean(key: String, fallback: Boolean = false): Boolean =
    this[key].asBoolean() ?: fallback

fun JsonObject.optJSONObject(key: String): JsonObject? = this[key] as? JsonObject

fun JsonObject.optJSONArray(key: String): JsonArray? = this[key] as? JsonArray

fun JsonObject.getInt(key: String): Int =
    this[key].asNumber()?.toInt() ?: throw mismatch("\"$key\"", "an int")

fun JsonObject.getString(key: String): String =
    this[key].asText() ?: throw mismatch("\"$key\"", "a string")

fun JsonObject.getJSONObject(key: String): JsonObject =
    this[key] as? JsonObject ?: throw mismatch("\"$key\"", "an object")

fun JsonObject.getJSONArray(key: String): JsonArray =
    this[key] as? JsonArray ?: throw mismatch("\"$key\"", "an array")

// ---------------------------------------------------------------- reading an array

fun JsonArray.length(): Int = size

fun JsonArray.optJSONObject(index: Int): JsonObject? = getOrNull(index) as? JsonObject

fun JsonArray.getJSONObject(index: Int): JsonObject =
    getOrNull(index) as? JsonObject ?: throw mismatch("index $index", "an object")

fun JsonArray.optString(index: Int, fallback: String = ""): String = getOrNull(index).asText() ?: fallback

fun JsonArray.getString(index: Int): String =
    getOrNull(index).asText() ?: throw mismatch("index $index", "a string")

fun JsonArray.getInt(index: Int): Int =
    getOrNull(index).asNumber()?.toInt() ?: throw mismatch("index $index", "an int")

// ---------------------------------------------------------------- writing

/**
 * Builds a JSON object the way `JSONObject().put(a, b).put(c, d)` did, keeping the order the fields were
 * added in. A null String is written as a JSON null (org.json needed JSONObject.NULL for that).
 */
class JsonBuilder {
    private val fields = LinkedHashMap<String, JsonElement>()

    fun put(key: String, value: String?): JsonBuilder {
        fields[key] = JsonPrimitive(value)
        return this
    }

    fun put(key: String, value: Int): JsonBuilder {
        fields[key] = JsonPrimitive(value)
        return this
    }

    fun put(key: String, value: Long): JsonBuilder {
        fields[key] = JsonPrimitive(value)
        return this
    }

    fun put(key: String, value: Boolean): JsonBuilder {
        fields[key] = JsonPrimitive(value)
        return this
    }

    fun put(key: String, value: JsonElement): JsonBuilder {
        fields[key] = value
        return this
    }

    val isEmpty: Boolean get() = fields.isEmpty()

    fun build(): JsonObject = JsonObject(LinkedHashMap(fields))

    /** The JSON text, without spaces. */
    override fun toString(): String = build().toString()
}

/** A JSON array of strings. */
fun jsonArrayOfStrings(items: List<String>): JsonArray = JsonArray(items.map { JsonPrimitive(it) })
