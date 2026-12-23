package com.megu.phone.data

import android.content.Context
import android.os.SystemClock
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.util.TreeMap
import java.util.TreeSet
import java.util.concurrent.Executors

/** One anime on one day. */
data class AnimeDay(val subMs: Long, val dubMs: Long, val episodes: Int) {
    val ms: Long get() = subMs + dubMs
}

/** One anime added up over the period that was asked for. */
data class AnimeWatch(
    val id: Int,
    val title: String,
    val cover: String?,
    val genres: List<String>,
    val studios: List<String>,
    val isAdult: Boolean,
    val subMs: Long,
    val dubMs: Long,
    /** Episodes finished in the period. */
    val episodes: Int,
    /** The day in the period the last episode of the finished show was played, or null. */
    val completed: LocalDate?,
    val days: Map<LocalDate, AnimeDay>
) {
    val totalMs: Long get() = subMs + dubMs
}

/** One day, all anime together. */
data class DayWatch(
    val ms: Long,
    val episodes: Int,
    /** 24 values: time watched in each hour of the day. */
    val hours: List<Long>
)

/** What was watched in one period. */
data class WatchSummary(
    /** Most watched first. */
    val anime: List<AnimeWatch>,
    /** Oldest first. Only days with something on them. */
    val days: Map<LocalDate, DayWatch>
) {
    val subMs: Long get() = anime.sumOf { it.subMs }
    val dubMs: Long get() = anime.sumOf { it.dubMs }
    val totalMs: Long get() = subMs + dubMs
    val episodes: Int get() = anime.sumOf { it.episodes }

    /** Shows completed in the period. */
    val completed: List<AnimeWatch> get() = anime.filter { it.completed != null }

    /** 24 values: time watched in each hour of the day, all days of the period added up. */
    val hours: List<Long> get() = List(24) { h -> days.values.sumOf { it.hours[h] } }
}

/**
 * MeguAnimes change: the anime watch recorder, the anime side of the music Replay's
 * ListeningStats and ListeningRecorder. The file format is described in
 * docs/MEGUANIMES-PROGRESS.md.
 *
 * Time is real time on the clock while the video is moving, never taken from the position:
 * seeking adds nothing and 2x speed counts as the time it really took. One JSON file per month
 * in the phone's time zone, kept out of Android's backup, so it stays on this phone.
 *
 * Everything that touches the data runs on one background thread, in the order it was asked
 * for, so the player only hands over numbers and never waits for the disk.
 */
object WatchStats {
    private const val TAG = "WatchStats"
    private const val DIRECTORY = "anime_stats"

    /** The most one tick may add. The player ticks every 250 ms; a late tick still counts. */
    private const val MAX_STEP_MS = 5_000L

    /** Watched time that may be waiting for the next save. */
    private const val SAVE_EVERY_MS = 30_000L

    /** Same point as [Progress.record]. */
    private const val FINISHED_AT = 0.93

    private val MONTH_FILE = Regex("\\d{4}-\\d{2}\\.json")

    private val executor = Executors.newSingleThreadExecutor { task ->
        Thread(task, "watch-stats").apply { isDaemon = true }
    }
    private val io = executor.asCoroutineDispatcher()

    /** Goes up after every save, so a screen showing these numbers can read them again. */
    var version by mutableIntStateOf(0)
        private set

    // Only touched on the background thread.
    private var directory: File? = null
    private var open: Month? = null
    private var dirty = false
    private var unsavedMs = 0L

    /** Episodes already counted as finished since the player was opened. */
    private val sitting = HashSet<String>()

    fun init(context: Context) {
        val app = context.applicationContext
        post { if (directory == null) directory = File(app.noBackupFilesDir, DIRECTORY) }
    }

    /** The player was closed for good: an episode watched again from now on counts again. */
    fun endSitting() {
        post { sitting.clear() }
    }

    // ---------------------------------------------------------------- recording

    private data class Playing(
        val animeId: Int,
        val episode: Int,
        val dub: Boolean,
        /** Null until the show's details have arrived. */
        val anime: Anime?
    ) {
        fun sameVideoAs(other: Playing?): Boolean =
            other != null && animeId == other.animeId && episode == other.episode && dub == other.dub
    }

    /**
     * The clock of one player screen. Each screen has its own, so a second player that is
     * sitting paused can't reset the one that is playing. Main thread only.
     */
    class Recorder {
        private var lastAt = 0L
        private var lastPositionMs = 0L
        private var last: Playing? = null

        /** The episode that has really been playing since it was loaded. */
        private var played: Playing? = null

        /** The video last reported as finished, so it is not reported again on every tick. */
        private var reported: Playing? = null

        /** Call on every tick while the player is playing, and only then. */
        fun sample(
            animeId: Int,
            anime: Anime?,
            episode: Int,
            dub: Boolean,
            positionMs: Long,
            durationMs: Long
        ) {
            val now = SystemClock.elapsedRealtime()
            val playing = Playing(animeId, episode, dub, anime)
            // The first tick after a stop only starts the clock. A picture that has not moved
            // since the last tick is frozen, not playing.
            val step = if (lastAt > 0L && playing.sameVideoAs(last) && positionMs != lastPositionMs) {
                (now - lastAt).coerceIn(0L, MAX_STEP_MS)
            } else {
                0L
            }
            lastAt = now
            lastPositionMs = positionMs
            last = playing
            if (step <= 0L) return
            played = playing
            val wallClock = System.currentTimeMillis()
            post { addTime(playing, step, wallClock) }
            checkFinished(positionMs, durationMs)
        }

        /** Playback stopped for any reason (pause, buffering, exit): the clock is forgotten. */
        fun stopped() {
            if (lastAt == 0L) return
            lastAt = 0L
            post { save() }
        }

        /** A different video is about to be loaded. */
        fun newVideo() {
            stopped()
            last = null
            played = null
            reported = null
        }

        /**
         * Counts the episode that has been playing as finished once [positionMs] is at 93%.
         * Counted once per sitting; an episode that was never really played does not count.
         */
        fun checkFinished(positionMs: Long, durationMs: Long) {
            val playing = played ?: return
            if (durationMs <= 0L || positionMs < durationMs * FINISHED_AT) return
            if (playing.sameVideoAs(reported)) return
            reported = playing
            val wallClock = System.currentTimeMillis()
            post { addFinished(playing, wallClock) }
        }
    }

    private fun addTime(playing: Playing, ms: Long, wallClock: Long) {
        val at = Instant.ofEpochMilli(wallClock).atZone(ZoneId.systemDefault())
        val date = at.toLocalDate().toString()
        val month = monthFor(YearMonth.from(at).toString()) ?: return
        val day = month.entry(playing).day(date)
        if (playing.dub) day.dubMs += ms else day.subMs += ms
        month.hours.getOrPut(date) { LongArray(24) }[at.hour] += ms
        dirty = true
        unsavedMs += ms
        if (unsavedMs >= SAVE_EVERY_MS) save()
    }

    private fun addFinished(playing: Playing, wallClock: Long) {
        if (!sitting.add("${playing.animeId}:${playing.episode}")) return
        val at = Instant.ofEpochMilli(wallClock).atZone(ZoneId.systemDefault())
        val date = at.toLocalDate().toString()
        val month = monthFor(YearMonth.from(at).toString()) ?: return
        val entry = month.entry(playing)
        entry.day(date).episodes++
        // Offline the details don't say whether the show has finished airing, so fall back to
        // what was saved while online, this month or earlier.
        val finalEpisode = entry.finalEpisode.takeIf { it > 0 }
            ?: allMonths().mapNotNull { it.anime[playing.animeId]?.finalEpisode }
                .maxOrNull() ?: 0
        if (finalEpisode > 0 && playing.episode >= finalEpisode && entry.completed == null) {
            entry.completed = date
        }
        dirty = true
        save()
    }

    // ---------------------------------------------------------------- reading

    /** Monday to today. */
    suspend fun thisWeek(): WatchSummary {
        val today = LocalDate.now()
        return between(today.with(DayOfWeek.MONDAY), today)
    }

    suspend fun thisMonth(): WatchSummary {
        val month = YearMonth.now()
        return between(month.atDay(1), month.atEndOfMonth())
    }

    suspend fun thisYear(): WatchSummary = year(LocalDate.now().year)

    suspend fun year(year: Int): WatchSummary =
        between(LocalDate.of(year, 1, 1), LocalDate.of(year, 12, 31))

    suspend fun allTime(): WatchSummary = between(null, null)

    /** Both ends included; null means no limit on that side. */
    suspend fun between(from: LocalDate?, to: LocalDate?): WatchSummary = withContext(io) {
        fun inRange(date: LocalDate) =
            (from == null || !date.isBefore(from)) && (to == null || !date.isAfter(to))

        // Titles, genres and so on come from every month, not only the ones in the period, so
        // a show watched offline this month still has what was saved about it before.
        val about = HashMap<Int, Entry>()
        val perAnime = HashMap<Int, TreeMap<LocalDate, AnimeDay>>()
        val completed = HashMap<Int, LocalDate>()
        val hours = TreeMap<LocalDate, LongArray>()
        for (month in allMonths()) {
            for (entry in month.anime.values) {
                about.getOrPut(entry.id) { Entry(entry.id) }.describe(entry)
                for ((text, count) in entry.days) {
                    val date = parseDate(text) ?: continue
                    if (!inRange(date)) continue
                    val days = perAnime.getOrPut(entry.id) { TreeMap() }
                    val before = days[date]
                    days[date] = AnimeDay(
                        count.subMs + (before?.subMs ?: 0L),
                        count.dubMs + (before?.dubMs ?: 0L),
                        count.episodes + (before?.episodes ?: 0)
                    )
                }
                val done = entry.completed?.let { parseDate(it) }
                if (done != null && inRange(done)) {
                    val first = completed[entry.id]
                    if (first == null || done.isBefore(first)) completed[entry.id] = done
                }
            }
            for ((text, values) in month.hours) {
                val date = parseDate(text) ?: continue
                if (!inRange(date)) continue
                val sum = hours.getOrPut(date) { LongArray(24) }
                for (h in 0 until 24) sum[h] += values[h]
            }
        }

        val anime = perAnime.map { (id, days) ->
            val entry = about.getValue(id)
            AnimeWatch(
                id = id,
                title = entry.title,
                cover = entry.cover,
                genres = entry.genres,
                studios = entry.studios,
                isAdult = entry.isAdult,
                subMs = days.values.sumOf { it.subMs },
                dubMs = days.values.sumOf { it.dubMs },
                episodes = days.values.sumOf { it.episodes },
                completed = completed[id],
                days = days
            )
        }.sortedByDescending { it.totalMs }

        val dates = TreeSet<LocalDate>(hours.keys)
        anime.forEach { dates.addAll(it.days.keys) }
        val days = LinkedHashMap<LocalDate, DayWatch>()
        for (date in dates) {
            val values = hours[date] ?: LongArray(24)
            days[date] = DayWatch(
                ms = anime.sumOf { it.days[date]?.ms ?: 0L },
                episodes = anime.sumOf { it.days[date]?.episodes ?: 0 },
                hours = values.toList()
            )
        }
        WatchSummary(anime, days)
    }

    private fun parseDate(text: String): LocalDate? =
        try {
            LocalDate.parse(text)
        } catch (e: Exception) {
            null
        }

    // ---------------------------------------------------------------- storage

    private class DayCount {
        var subMs = 0L
        var dubMs = 0L
        var episodes = 0
    }

    private class Entry(val id: Int) {
        var title = ""
        var cover = ""
        var genres: List<String> = emptyList()
        var studios: List<String> = emptyList()
        var isAdult = false

        /** The number of the last episode, once the show has finished airing; 0 if unknown. */
        var finalEpisode = 0
        var completed: String? = null
        val days = TreeMap<String, DayCount>()

        fun day(date: String): DayCount = days.getOrPut(date) { DayCount() }

        /** Takes over what [other] knows about the show. An empty value never replaces one. */
        fun describe(other: Entry) {
            if (other.title.isNotEmpty()) title = other.title
            if (other.cover.isNotEmpty()) cover = other.cover
            if (other.genres.isNotEmpty()) genres = other.genres
            if (other.studios.isNotEmpty()) studios = other.studios
            if (other.isAdult) isAdult = true
            if (other.finalEpisode > 0) finalEpisode = other.finalEpisode
        }

        fun describe(anime: Anime) {
            val other = Entry(id)
            other.title = anime.title
            other.cover = anime.cover.orEmpty()
            other.genres = anime.genres
            other.studios = anime.studios
            other.isAdult = anime.isAdult
            if (anime.status == "FINISHED") other.finalEpisode = anime.episodes ?: 0
            describe(other)
        }
    }

    private class Month(val key: String) {
        val anime = LinkedHashMap<Int, Entry>()

        /** Date to 24 values, one per hour of the day. */
        val hours = TreeMap<String, LongArray>()

        fun entry(playing: Playing): Entry {
            val entry = anime.getOrPut(playing.animeId) { Entry(playing.animeId) }
            playing.anime?.let { entry.describe(it) }
            return entry
        }

        fun toJson(): JSONObject {
            val shows = JSONArray()
            for (e in anime.values) {
                val days = JSONObject()
                for ((date, d) in e.days) {
                    days.put(
                        date,
                        JSONObject()
                            .put("subMs", d.subMs)
                            .put("dubMs", d.dubMs)
                            .put("episodes", d.episodes)
                    )
                }
                val o = JSONObject()
                    .put("id", e.id)
                    .put("title", e.title)
                    .put("cover", e.cover)
                    .put("genres", JSONArray(e.genres))
                    .put("studios", JSONArray(e.studios))
                    .put("isAdult", e.isAdult)
                    .put("finalEpisode", e.finalEpisode)
                    .put("days", days)
                e.completed?.let { o.put("completed", it) }
                shows.put(o)
            }
            val byHour = JSONObject()
            for ((date, values) in hours) {
                val array = JSONArray()
                values.forEach { array.put(it) }
                byHour.put(date, array)
            }
            return JSONObject()
                .put("version", 1)
                .put("month", key)
                .put("anime", shows)
                .put("hours", byHour)
        }

        companion object {
            fun fromJson(key: String, root: JSONObject): Month {
                val month = Month(key)
                val shows = root.getJSONArray("anime")
                for (i in 0 until shows.length()) {
                    val o = shows.getJSONObject(i)
                    val e = Entry(o.getInt("id"))
                    e.title = o.optString("title")
                    e.cover = o.optString("cover")
                    e.genres = strings(o.optJSONArray("genres"))
                    e.studios = strings(o.optJSONArray("studios"))
                    e.isAdult = o.optBoolean("isAdult", false)
                    e.finalEpisode = o.optInt("finalEpisode", 0)
                    e.completed = if (o.has("completed")) o.getString("completed") else null
                    val days = o.getJSONObject("days")
                    val dates = days.keys()
                    while (dates.hasNext()) {
                        val date = dates.next()
                        val d = days.getJSONObject(date)
                        val count = e.day(date)
                        count.subMs = d.optLong("subMs", 0L)
                        count.dubMs = d.optLong("dubMs", 0L)
                        count.episodes = d.optInt("episodes", 0)
                    }
                    month.anime[e.id] = e
                }
                val byHour = root.getJSONObject("hours")
                val dates = byHour.keys()
                while (dates.hasNext()) {
                    val date = dates.next()
                    val array = byHour.getJSONArray(date)
                    month.hours[date] = LongArray(24) { array.optLong(it, 0L) }
                }
                return month
            }

            private fun strings(array: JSONArray?): List<String> =
                if (array == null) emptyList() else (0 until array.length()).map { array.getString(it) }
        }
    }

    private fun post(task: () -> Unit) {
        executor.execute {
            // Statistics must never take the app down.
            try {
                task()
            } catch (e: Exception) {
                Log.w(TAG, "Watch statistics failed", e)
            }
        }
    }

    /** The month being written to, loading it and putting away the one before. */
    private fun monthFor(key: String): Month? {
        val dir = directory ?: return null
        open?.let { current ->
            if (current.key == key) return current
            save()
        }
        val file = File(dir, "$key.json")
        val month = read(file, key) ?: run {
            // A file that can't be read is set aside, not written over.
            if (file.exists()) file.renameTo(File(dir, "$key.unreadable-${System.currentTimeMillis()}"))
            Month(key)
        }
        open = month
        dirty = false
        unsavedMs = 0L
        return month
    }

    private fun read(file: File, key: String): Month? {
        if (!file.exists()) return null
        return try {
            Month.fromJson(key, JSONObject(file.readText()))
        } catch (e: Exception) {
            Log.w(TAG, "Could not read ${file.name}", e)
            null
        }
    }

    /** Every month there is, oldest first; the open one as it is in memory. */
    private fun allMonths(): List<Month> {
        val dir = directory ?: return emptyList()
        val keys = TreeSet<String>()
        dir.listFiles()?.forEach { if (MONTH_FILE.matches(it.name)) keys.add(it.name.removeSuffix(".json")) }
        open?.let { keys.add(it.key) }
        return keys.mapNotNull { key ->
            open?.takeIf { it.key == key } ?: read(File(dir, "$key.json"), key)
        }
    }

    /**
     * Writes the open month if it has changed: to a second file first, which then replaces the
     * old one in one step, so being killed half way leaves the old file as it was.
     */
    private fun save() {
        val dir = directory ?: return
        val month = open ?: return
        if (!dirty) return
        // Also after a failure, so a full disk is not retried on every tick.
        unsavedMs = 0L
        try {
            dir.mkdirs()
            val file = File(dir, "${month.key}.json")
            val temporary = File(dir, "${month.key}.json.tmp")
            FileOutputStream(temporary).use { out ->
                out.write(month.toJson().toString().toByteArray(Charsets.UTF_8))
                out.fd.sync()
            }
            if (!temporary.renameTo(file)) throw IOException("Could not replace ${file.name}")
            dirty = false
            version++
        } catch (e: Exception) {
            Log.w(TAG, "Could not save ${month.key}", e)
        }
    }
}
