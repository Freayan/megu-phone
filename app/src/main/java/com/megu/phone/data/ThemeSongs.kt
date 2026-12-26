package com.megu.phone.data

import android.content.Context
import com.music.bitchord.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.IOException

/*
 * MeguAnimes change: finds shows' opening songs on AnimeThemes (https://animethemes.moe) for the
 * December recap, and remembers them. Only the shows' AniList ids are sent. New file.
 */
object ThemeSongs {
    private const val ENDPOINT = "https://rs.animethemes.moe/graphql"
    private const val PREFS = "megu_theme_songs"

    /** Their servers ask every app to say who it is, and this app says so plainly. */
    val USER_AGENT = "MeguAnimes/${BuildConfig.VERSION_NAME} (Android)"

    /**
     * The openings of [ids], by id; a show with none is missing. Songs found before come from the
     * phone. Throws when the site has to be asked and cannot answer and nothing is remembered.
     */
    suspend fun find(context: Context, ids: List<Int>): Map<Int, ThemeSong> = withContext(Dispatchers.IO) {
        val kept = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val found = LinkedHashMap<Int, ThemeSong>()
        for (id in ids) {
            val saved = kept.getString(id.toString(), null) ?: continue
            runCatching {
                val o = JSONObject(saved)
                found[id] = ThemeSong(o.getString("title"), o.getString("artist"), o.getString("url"))
            }
        }
        val missing = ids.filter { it !in found }.distinct()
        if (missing.isEmpty()) return@withContext found
        val fresh = try {
            ask(missing)
        } catch (e: IOException) {
            if (found.isEmpty()) throw e
            emptyMap()
        }
        if (fresh.isNotEmpty()) {
            val edit = kept.edit()
            for ((id, song) in fresh) {
                val o = JSONObject().put("title", song.title).put("artist", song.artist).put("url", song.url)
                edit.putString(id.toString(), o.toString())
            }
            edit.apply()
        }
        found.putAll(fresh)
        found
    }

    fun forget(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().clear().apply()
    }

    private fun ask(ids: List<Int>): Map<Int, ThemeSong> {
        val body = JSONObject().put("query", themeQuery(ids)).toString()
            .toRequestBody("application/json".toMediaType())
        val request = Request.Builder()
            .url(ENDPOINT)
            .header("User-Agent", USER_AGENT)
            .post(body)
            .build()
        Repo.client.newCall(request).execute().use { response ->
            val text = response.body?.string().orEmpty()
            if (!response.isSuccessful) throw IOException("AnimeThemes answered HTTP ${response.code}")
            val answer = runCatching { JSONObject(text) }.getOrNull()
                ?: throw IOException("AnimeThemes sent something that is not an answer")
            val data = answer.optJSONObject("data")
                ?: throw IOException(
                    answer.optJSONArray("errors")?.optJSONObject(0)?.optString("message")
                        ?: "AnimeThemes sent an empty answer",
                )
            return parseThemes(data, ids)
        }
    }
}
