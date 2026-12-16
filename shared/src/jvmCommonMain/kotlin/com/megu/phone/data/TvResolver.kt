package com.megu.phone.data

import com.megu.phone.platform.Log
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.serialization.json.JsonObject
import okhttp3.Call
import okhttp3.Callback
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import java.io.IOException
import java.net.URI
import java.net.URLDecoder
import java.net.URLEncoder
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume

/** One subtitle file of a [TvResult]. */
data class TvTrack(
    val url: String,
    val label: String,
    val kind: String,
    val lang: String?,
    val isDefault: Boolean
)

/** Intro / ending window, in seconds. */
data class TvWindow(val start: Double, val end: Double)

/**
 * What the TV app's source finder hands to its player: one playable link plus extras.
 *  - [resolver]: which source really answered (for "miruro" this is the provider's id)
 *  - [stage]: which step of the Auto order it came from
 *  - [alt]: which of that step's alternatives it is (the "next source" button moves this on)
 */
data class TvResult(
    val source: String,
    val tracks: List<TvTrack>,
    val intro: TvWindow?,
    val outro: TvWindow?,
    val server: String?,
    val resolver: String,
    val stage: String,
    val alt: Int
) {
    /** A plain .mp4 file (everything else is played as an HLS playlist), as the TV app decides. */
    val isMp4: Boolean
        get() {
            val decoded = try {
                URLDecoder.decode(source, "UTF-8")
            } catch (e: Exception) {
                source
            }
            val l = decoded.lowercase(Locale.ROOT)
            return l.contains(".mp4") && !l.contains(".m3u8")
        }
}

/**
 * The TV app's stream lookup, ported from its bytecode for the "Experimental video player"
 * setting. It does not touch [Repo]'s lookup at all.
 *
 *  - Own HTTP client like the TV app's: 15 s connect, 25 s read, and nothing but a
 *    User-Agent on every request ([API_USER_AGENT]). Each lookup is cut off after 28 s.
 *  - "Auto" tries the sources in the TV app's order and, if a source has several alternatives
 *    (miruro providers), walks through them before moving to the next source.
 *  - Links from the blocked hosts are thrown away; subtitle files are sent through
 *    meguanime.com/api/sub unless they already come from there.
 */
object TvResolver {
    /** What the TV app calls itself on every API request. Change this one line to send something else. */
    const val API_USER_AGENT = "MeguAnimesTV"

    private const val API = "https://meguanime.com/api/"
    private const val LOOKUP_MS = 28_000L
    private const val TAG = "MeguStream"

    private val BLOCKED_HOSTS = listOf("mewstream.buzz", "kryntal.top", "ibyteimg.com")

    /** The names the TV app shows for each source. */
    private val MOONS: Map<String, String> = mapOf(
        "anikoto" to "Puck",
        "kaa" to "Mimas",
        "zoko" to "Hyperion",
        "anibd" to "Oberon",
        "vidnest" to "Rhea",
        "anineko" to "Ariel",
        "animesalt" to "Enceladus",
        "anilight" to "Tethys",
        "anilight-light" to "Tethys",
        "anilight-l" to "Dione",
        "anilight-raye" to "Phoebe",
        "anilight-ryu" to "Charon",
        "hindi" to "Larissa",
        "kiwi" to "Luna",
        "megaplay" to "Proteus",
        "mpdirect" to "Proteus",
        "ally" to "Titan",
        "pewe" to "Europa",
        "bee" to "Io",
        "bonk" to "Callisto",
        "hop" to "Ganymede",
        "moo" to "Triton",
        "allanime" to "Phobos",
        "donghua" to "Deimos",
        "anihg" to "Titania",
        "anivid" to "Umbriel",
        "aniwaves" to "Miranda",
        "aniwavesx" to "Sycorax",
        "animegg" to "Iapetus",
        "hstream" to "Nix",
        "oppai" to "Kerberos",
        "hhaven" to "Hydra",
        "hmama" to "Styx",
        "selfhost" to "Megu",
        "libselfhost" to "Megu",
        "megu" to "Megu"
    )

    private val http: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .addInterceptor(
                Interceptor { chain ->
                    chain.proceed(
                        chain.request().newBuilder().header("User-Agent", API_USER_AGENT).build()
                    )
                }
            )
            .build()
    }

    /** The name to show for a source or provider key ("anikoto" -> "Puck"). */
    fun displayName(key: String): String {
        val k = key.removePrefix("miruro:")
        return MOONS[k] ?: k.replaceFirstChar { it.uppercase() }
    }

    /** The sources "Auto" goes through, in order, for this show and language ("sub" / "dub"). */
    fun autoStages(anime: Anime, lang: String): List<String> {
        val out = ArrayList<String>()
        if (anime.isAdult && lang == "sub") out.addAll(listOf("oppai", "hstream", "hhaven", "hmama"))
        out.addAll(listOf("anikoto", "kaa", "zoko"))
        if (lang == "dub") {
            out.add("anineko")
        } else {
            out.addAll(listOf("anibd", "vidnest", "anineko"))
        }
        out.addAll(listOf("miruro", "megaplay", "allanime", "kiwi"))
        if (lang == "dub") out.add("dub")
        return out
    }

    /**
     * Auto: the first source (after [prev], when it is given) that has a playable link.
     * [prev] is the result that just failed, so the lookup carries on from there instead of
     * starting over. [onStage] is told which source is being asked.
     */
    suspend fun resolveAuto(
        anime: Anime,
        ep: Int,
        lang: String,
        prev: TvResult?,
        onStage: (String) -> Unit
    ): TvResult? {
        var skipTo: TvResult? = prev
        for (stage in autoStages(anime, lang)) {
            val p = skipTo
            if (p != null && stage != p.stage) continue
            onStage(stage)
            val list: List<TvResult> = if (stage == "miruro") {
                miruroList(anime, ep, lang)
            } else {
                listOfNotNull(resolveSource(stage, anime, ep, lang))
            }
            val start = if (p != null) p.alt + 1 else 0
            if (start < list.size) {
                return list[start].copy(stage = stage, alt = start)
            }
            skipTo = null
        }
        return null
    }

    /** One chosen source (the TV app's "pick a source" path). Null when it has nothing. */
    suspend fun resolveSource(
        key: String,
        anime: Anime,
        ep: Int,
        lang: String,
        timeoutMs: Long = LOOKUP_MS
    ): TvResult? {
        val url = buildUrl(key, anime, ep, lang) ?: return null
        val json = getJson(url, timeoutMs) ?: return null
        var resolver = key
        if (key == "miruro") {
            // The answer is the first provider's; its id says which provider that was.
            val id = json.optJSONArray("providers")?.optJSONObject(0)?.optString("id")
            if (id != null && id.isNotBlank()) resolver = id
        }
        val result = parse(resolver, json) ?: return null
        Log.d(TAG, "resolved ep$ep via $key (${result.server ?: resolver})")
        return result
    }

    private suspend fun miruroList(anime: Anime, ep: Int, lang: String): List<TvResult> {
        val json = getJson("${API}miruro?al=${anime.id}&ep=$ep&lang=$lang", LOOKUP_MS)
            ?: return emptyList()
        val out = ArrayList<TvResult>()
        val providers = json.optJSONArray("providers")
        if (providers != null) {
            for (i in 0 until providers.length()) {
                val o = providers.optJSONObject(i) ?: continue
                val id = o.optString("id")
                val r = parse(if (id.isBlank()) "miruro" else id, o)
                if (r != null) out.add(r)
            }
        }
        if (out.isNotEmpty()) return out
        val single = parse("miruro", json)
        return if (single != null) listOf(single) else emptyList()
    }

    /** Tells meguanime.com whether a source started playing or froze. Same two kinds the TV app sends. */
    fun reportStat(source: String?, kind: String) {
        if (source.isNullOrBlank()) return
        try {
            val body = JsonBuilder().put("source", source).put("kind", kind).toString()
                .toRequestBody("application/json".toMediaType())
            val req = Request.Builder().url("${API}src-stat").post(body).build()
            http.newCall(req).enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) {}
                override fun onResponse(call: Call, response: Response) {
                    response.close()
                }
            })
        } catch (e: Exception) {
            // best effort only
        }
    }

    // ------------------------------------------------------------------ urls

    /** The show's names in the order the TV app sends them: English, romaji, native, then synonyms. */
    private fun titles(a: Anime): List<String> =
        (listOfNotNull(a.titleEnglish, a.titleRomaji, a.titleNative) + a.synonyms)
            .map { it.trim() }
            .filter { it.isNotBlank() }

    private fun enc(s: String): String = URLEncoder.encode(s, "UTF-8")

    private fun anineko(a: Anime, ep: Int, lang: String): String {
        val t = titles(a)
        val sb = StringBuilder("${API}anineko?al=${a.id}&ep=$ep&lang=$lang")
        if (t.isNotEmpty()) sb.append("&t=").append(enc(t[0]))
        if (t.size > 1 && t[1] != t[0]) sb.append("&t2=").append(enc(t[1]))
        return sb.toString()
    }

    private fun buildUrl(key: String, a: Anime, ep: Int, lang: String): String? {
        val id = a.id
        return when (key) {
            "anineko" -> anineko(a, ep, lang)
            "anivid", "anihg" -> anineko(a, ep, lang) + "&srv=" + key
            "anilight" -> "${API}anilight?al=$id&ep=$ep&lang=$lang&p=light"
            "anilight-raye", "anilight-ryu", "anilight-l", "anilight-light" ->
                "${API}anilight?al=$id&ep=$ep&lang=$lang&p=${key.removePrefix("anilight-")}"
            // These ones do not take a language.
            "hhaven", "hstream", "oppai", "hmama", "hindi", "anibd", "dub" ->
                "$API$key?al=$id&ep=$ep"
            "miruro", "anikoto", "animegg", "aniwaves", "kaa", "kiwi", "zoko", "vidnest" ->
                "$API$key?al=$id&ep=$ep&lang=$lang"
            "megaplay" -> {
                val mal = a.idMal
                if (mal == null) {
                    "${API}stream?ani=$id&ep=$ep&lang=$lang"
                } else {
                    "${API}stream?mal=$mal&ani=$id&ep=$ep&lang=$lang"
                }
            }
            "animesalt" -> {
                val sb = StringBuilder("${API}animesalt?al=$id&ep=$ep&lang=$lang")
                titles(a).take(4).forEachIndexed { i, t ->
                    sb.append("&t").append(if (i == 0) "" else (i + 1).toString())
                        .append("=").append(enc(t))
                }
                sb.toString()
            }
            "allanime" -> {
                val title = (a.titleEnglish ?: a.titleRomaji)?.takeIf { it.isNotBlank() } ?: "Untitled"
                "https://cdn.meguanime.com/aa?al=$id&mal=${a.idMal ?: ""}&ep=$ep&lang=$lang&title=${enc(title)}"
            }
            else -> null
        }
    }

    // ------------------------------------------------------------------ http

    /** GET and parse JSON. Anything that goes wrong (status, timeout, bad JSON) is just null. */
    private suspend fun getJson(url: String, timeoutMs: Long): JsonObject? =
        suspendCancellableCoroutine { cont ->
            val call: Call = try {
                http.newBuilder()
                    .callTimeout(timeoutMs, TimeUnit.MILLISECONDS)
                    .build()
                    .newCall(Request.Builder().url(url).build())
            } catch (e: Exception) {
                cont.resume(null)
                return@suspendCancellableCoroutine
            }
            cont.invokeOnCancellation { call.cancel() }
            call.enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) {
                    if (cont.isActive) cont.resume(null)
                }

                override fun onResponse(call: Call, response: Response) {
                    var parsed: JsonObject? = null
                    try {
                        response.use { r ->
                            if (r.isSuccessful) {
                                val text = r.body?.string()
                                if (text != null) parsed = parseJsonObject(text)
                            }
                        }
                    } catch (e: Exception) {
                        parsed = null
                    }
                    if (cont.isActive) cont.resume(parsed)
                }
            })
        }

    // ----------------------------------------------------------------- parse

    private fun parse(resolver: String, json: JsonObject): TvResult? {
        var source = json.optString("source", "")
        if (source.isBlank() || source == "null") {
            source = json.optJSONArray("sources")?.optJSONObject(0)?.optString("source", "") ?: ""
        }
        if (source.isBlank() || source == "null") return null

        val host = try {
            URI(source).host?.lowercase(Locale.ROOT) ?: ""
        } catch (e: Exception) {
            ""
        }
        if (BLOCKED_HOSTS.any { host == it || host.endsWith(".$it") }) return null

        val tracks = ArrayList<TvTrack>()
        val arr = json.optJSONArray("tracks")
        if (arr != null) {
            for (i in 0 until arr.length()) {
                val t = arr.optJSONObject(i) ?: continue
                var file = t.optString("file", "")
                if (file.isBlank() || file == "null" || t.optString("kind") == "thumbnails") continue
                if (!file.contains("/api/sub") && !file.contains("lib.meguanime.com")) {
                    file = "https://meguanime.com/api/sub?u=" + enc(file)
                }
                val label = t.optString("label", "Subtitles").ifBlank { "Subtitles" }
                val kind = t.optString("kind", "subtitles").ifBlank { "subtitles" }
                val lang = t.optString("srclang").takeIf { it.isNotBlank() }
                tracks.add(TvTrack(file, label, kind, lang, t.optBoolean("default", false)))
            }
        }

        val server = json.optString("server").takeIf { it.isNotBlank() }
        return TvResult(
            source = source,
            tracks = tracks,
            intro = window(json.optJSONObject("intro")),
            outro = window(json.optJSONObject("outro")),
            server = server,
            resolver = resolver,
            stage = resolver,
            alt = 0
        )
    }

    private fun window(o: JsonObject?): TvWindow? {
        if (o == null) return null
        val end = o.optDouble("end", 0.0)
        return if (end > 0) TvWindow(o.optDouble("start", 0.0), end) else null
    }
}
