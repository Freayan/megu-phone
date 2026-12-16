package com.megu.phone.storage

import com.megu.phone.data.JsonBuilder
import com.megu.phone.data.JsonException
import com.megu.phone.data.getJSONObject
import com.megu.phone.data.parseJsonObject
import com.megu.phone.data.optInt
import com.megu.phone.platform.Log
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/**
 * A [KeyValueStore] kept in one JSON file: `{"format":1,"values":{"key":value,...}}` where a value is a
 * string, a number, a boolean or an array of strings.
 *
 * - Every applied batch rewrites the whole file: written to `<name>.tmp`, flushed to disk, then
 *   renamed over the real file. A crash leaves either the old file or the new one, never half of one.
 * - All changes go through [MapStore]'s lock, so concurrent writers cannot interleave.
 * - A file that cannot be read as JSON is set aside as `<name>.corrupt-<time>` (not deleted) and the
 *   store starts empty.
 * - A failed save is logged, not thrown: the change stays in memory for this run.
 *
 * Tokens are kept in plain text in this file for now (the desktop app has no OS credential store yet).
 */
class JsonFileStore private constructor(
    private val file: File,
    initial: Map<String, Any>
) : MapStore(initial) {

    override fun persist(snapshot: Map<String, Any>) {
        try {
            writeAtomically(file, encode(snapshot))
        } catch (e: IOException) {
            Log.w(TAG, "could not save ${file.name}", e)
        }
    }

    companion object {
        private const val TAG = "MeguStore"
        private const val FORMAT = 1

        /** Opens the store kept in [file], reading it if it exists. Does not create the file yet. */
        fun open(file: File): JsonFileStore = JsonFileStore(file, readValues(file))

        private fun readValues(file: File): Map<String, Any> {
            if (!file.isFile) return emptyMap()
            return try {
                decode(file.readText(Charsets.UTF_8))
            } catch (e: IOException) {
                Log.w(TAG, "could not read ${file.name}", e)
                emptyMap()
            } catch (e: JsonException) {
                val aside = File(file.parentFile, "${file.name}.corrupt-${System.currentTimeMillis()}")
                val moved = try {
                    file.renameTo(aside)
                } catch (se: SecurityException) {
                    false
                }
                Log.w(TAG, "${file.name} is not valid JSON; " + (if (moved) "kept as ${aside.name}" else "left in place"), e)
                emptyMap()
            }
        }

        internal fun decode(text: String): Map<String, Any> {
            val root = parseJsonObject(text)
            if (root.optInt("format", 0) != FORMAT) throw JsonException("unknown store format")
            val out = LinkedHashMap<String, Any>()
            for ((key, element) in root.getJSONObject("values")) {
                val value = fromJson(element) ?: continue
                out[key] = value
            }
            return out
        }

        private fun fromJson(element: JsonElement): Any? = when (element) {
            is JsonNull -> null
            is JsonPrimitive -> when {
                element.isString -> element.content
                element.content == "true" -> true
                element.content == "false" -> false
                else -> element.content.toLongOrNull()
            }
            is JsonArray -> {
                val items = element.map { (it as? JsonPrimitive)?.takeIf { p -> p.isString && p !is JsonNull }?.content }
                if (items.all { it != null }) LinkedHashSet(items.filterNotNull()) else null
            }
            else -> null
        }

        internal fun encode(values: Map<String, Any>): String {
            val fields = LinkedHashMap<String, JsonElement>()
            for ((key, value) in values) {
                fields[key] = when (value) {
                    is String -> JsonPrimitive(value)
                    is Boolean -> JsonPrimitive(value)
                    is Number -> JsonPrimitive(value.toLong())
                    is Set<*> -> JsonArray(value.filterIsInstance<String>().map { JsonPrimitive(it) })
                    else -> continue
                }
            }
            return JsonBuilder().put("format", FORMAT).put("values", JsonObject(fields)).toString()
        }

        /** Writes the text next to the file, flushes it, and renames it over the file. */
        internal fun writeAtomically(file: File, text: String) {
            val dir = file.absoluteFile.parentFile
            if (dir != null && !dir.isDirectory && !dir.mkdirs() && !dir.isDirectory) {
                throw IOException("cannot create ${dir.path}")
            }
            val tmp = File(dir, file.name + ".tmp")
            FileOutputStream(tmp).use { out ->
                out.write(text.toByteArray(Charsets.UTF_8))
                out.flush()
                out.fd.sync()
            }
            var attempt = 0
            while (true) {
                try {
                    try {
                        Files.move(
                            tmp.toPath(), file.toPath(),
                            StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING
                        )
                    } catch (e: AtomicMoveNotSupportedException) {
                        Files.move(tmp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING)
                    }
                    return
                } catch (e: IOException) {
                    // On Windows another program (a virus scanner, say) can hold the file for a moment.
                    if (++attempt >= 4) throw e
                    Thread.sleep(25L * attempt)
                }
            }
        }
    }
}

/**
 * One [JsonFileStore] per store name, in one folder: `<dir>/<name>.json`. Asking for a name twice gives
 * the same store, so two parts of the app that share a name (My List and Search history both use
 * "megu_library") never overwrite each other.
 */
class JsonFileStores(private val dir: File) : StoreFactory {
    private val stores = HashMap<String, KeyValueStore>()

    @Synchronized
    override fun open(name: String): KeyValueStore =
        stores.getOrPut(name) { JsonFileStore.open(File(dir, "$name.json")) }
}
