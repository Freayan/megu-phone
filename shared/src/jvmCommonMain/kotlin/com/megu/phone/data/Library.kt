package com.megu.phone.data

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import com.megu.phone.storage.KeyValueStore
import com.megu.phone.storage.StoreFactory
import com.megu.phone.storage.StoreNames
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement

/**
 * The status a show has in My List. The text values are exactly what meguanime.com stores,
 * so they sync both ways.
 */
object ListStatus {
    const val WATCHING = "watching"
    const val PLAN = "plan-to-watch"
    const val COMPLETED = "completed"
    const val ON_HOLD = "on-hold"
    const val DROPPED = "dropped"

    /** In the order they are shown in menus. */
    val all = listOf(WATCHING, PLAN, COMPLETED, ON_HOLD, DROPPED)

    fun label(status: String): String = when (status) {
        WATCHING -> "Watching"
        PLAN -> "Plan to watch"
        COMPLETED -> "Completed"
        ON_HOLD -> "On hold"
        DROPPED -> "Dropped"
        else -> "Plan to watch"
    }

    /** Anything the site sends that we don't know becomes "Plan to watch". */
    fun clean(status: String?): String = if (status != null && status in all) status else PLAN

    /** Older versions of the app kept the status in front of the details line ("Watching • TV • 2020"). */
    fun fromOldMeta(meta: String): String? {
        for (s in all) {
            val l = label(s)
            if (meta == l || meta.startsWith("$l • ")) return s
        }
        return null
    }

    fun stripOldMeta(meta: String): String {
        for (s in all) {
            val l = label(s)
            if (meta == l) return ""
            if (meta.startsWith("$l • ")) return meta.removePrefix("$l • ")
        }
        return meta
    }
}

/** One show saved to My List. Only what the grid needs, so it opens instantly. */
data class SavedAnime(
    val id: Int,
    val title: String,
    val cover: String?,
    val score: Int?,
    val meta: String,
    val addedAt: Long,
    val status: String = ListStatus.PLAN
)

// My List and Search history share one store ("megu_library"), as they always did.
private fun libStore(stores: StoreFactory): KeyValueStore = stores.open(StoreNames.LIBRARY)

/**
 * "My List", stored on the phone and filed under the current profile.
 * [version] goes up on every change, so screens that read it redraw by themselves.
 */
object MyList {
    private var prefs: KeyValueStore? = null

    /** Read this inside a composable to be redrawn whenever the list changes. */
    var version by mutableIntStateOf(0)
        private set

    fun init(stores: StoreFactory) {
        if (prefs == null) prefs = libStore(stores)
    }

    private fun store(): KeyValueStore = prefs ?: error("MyList.init() was not called")

    private fun key() = "mylist:${Progress.profile}"

    // The saved list is parsed from its stored text only when that text has changed. Before,
    // every call parsed all of it again (Home asks once per hero slide, My List asks several
    // times), which made switching tabs slower the more shows were saved.
    private var cachedRaw: String? = null
    private var cachedList: List<SavedAnime> = emptyList()

    @Synchronized
    fun all(): List<SavedAnime> {
        val raw = store().getString(key(), null) ?: return emptyList()
        if (raw == cachedRaw) return cachedList
        val parsed = try {
            val arr = parseJsonArray(raw)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                val oldMeta = o.optString("meta")
                val saved = o.optString("status")
                SavedAnime(
                    id = o.getInt("id"),
                    title = o.getString("title"),
                    cover = o.optString("cover").takeIf { c -> c.isNotBlank() },
                    score = if (o.has("score") && !o.isNull("score")) o.optInt("score") else null,
                    meta = ListStatus.stripOldMeta(oldMeta),
                    addedAt = o.optLong("ts", 0L),
                    status = if (saved.isNotBlank()) {
                        ListStatus.clean(saved)
                    } else {
                        ListStatus.fromOldMeta(oldMeta) ?: ListStatus.PLAN
                    }
                )
            }
        } catch (e: Exception) {
            return emptyList()
        }
        cachedRaw = raw
        cachedList = parsed
        return parsed
    }

    fun contains(id: Int): Boolean = all().any { it.id == id }

    /** The status of a saved show, or null when it is not in My List. */
    fun statusOf(id: Int): String? = all().firstOrNull { it.id == id }?.status

    fun add(anime: Anime) {
        val entry = SavedAnime(
            id = anime.id,
            title = anime.title,
            cover = anime.cover,
            score = anime.score,
            meta = anime.meta(),
            addedAt = System.currentTimeMillis()
        )
        save(listOf(entry) + all().filter { it.id != anime.id })
        Sync.pushListAdd(anime)
    }

    fun remove(id: Int) {
        save(all().filter { it.id != id })
        Sync.pushListRemove(id)
    }

    /** Puts back a show that was just removed ("Undo"), at the spot it was in. */
    fun restore(item: SavedAnime, index: Int) {
        val list = all()
        if (list.any { it.id == item.id }) return
        val mutable = list.toMutableList()
        mutable.add(index.coerceIn(0, mutable.size), item)
        save(mutable)
        Sync.pushListRestore(item)
    }

    /** Changes the status of a saved show here and on meguanime.com. */
    fun setStatus(id: Int, status: String) {
        val list = all()
        val current = list.firstOrNull { it.id == id } ?: return
        if (current.status == status) return
        save(list.map { if (it.id == id) it.copy(status = status) else it })
        Sync.pushListStatus(id, status)
    }

    /** Called while you watch: a show saved as "Plan to watch" becomes "Watching". */
    fun markWatching(id: Int) {
        if (prefs == null) return
        val current = all().firstOrNull { it.id == id } ?: return
        if (current.status == ListStatus.PLAN) setStatus(id, ListStatus.WATCHING)
    }

    /**
     * Brings in what is on meguanime.com. Shows already here are kept (their status is
     * refreshed from the site), new ones are added after them, and shows removed on the
     * site are dropped.
     */
    fun importRemote(remote: List<SavedAnime>, removedOnSite: Set<Int>) {
        val before = all()
        val remoteById = remote.associateBy { it.id }
        val kept = before
            .filter { it.id !in removedOnSite }
            .map { local ->
                val r = remoteById[local.id]
                if (r != null && r.status != local.status) local.copy(status = r.status) else local
            }
        val have = kept.map { it.id }.toSet()
        val fresh = remote.filter { it.id !in have }
        if (fresh.isEmpty() && kept == before) return
        save(kept + fresh)
    }

    /** Adds the show if it is not saved, removes it if it is. Returns true when it is saved now. */
    fun toggle(anime: Anime): Boolean {
        return if (contains(anime.id)) {
            remove(anime.id)
            false
        } else {
            add(anime)
            true
        }
    }

    private fun save(list: List<SavedAnime>) {
        val items = ArrayList<JsonElement>()
        for (e in list) {
            val o = JsonBuilder()
                .put("id", e.id)
                .put("title", e.title)
                .put("cover", e.cover ?: "")
                .put("meta", e.meta)
                .put("ts", e.addedAt)
                .put("status", e.status)
            if (e.score != null) o.put("score", e.score)
            items.add(o.build())
        }
        store().edit().putString(key(), JsonArray(items).toString()).apply()
        version++
    }
}

/** The last few things typed into Search, newest first. */
object SearchHistory {
    private var prefs: KeyValueStore? = null
    private const val MAX = 8

    fun init(stores: StoreFactory) {
        if (prefs == null) prefs = libStore(stores)
    }

    private fun store(): KeyValueStore = prefs ?: error("SearchHistory.init() was not called")

    private fun key() = "searches:${Progress.profile}"

    fun all(): List<String> {
        val raw = store().getString(key(), null) ?: return emptyList()
        return try {
            val arr = parseJsonArray(raw)
            (0 until arr.length()).map { arr.getString(it) }
        } catch (e: Exception) {
            emptyList()
        }
    }

    fun add(text: String) {
        val t = text.trim()
        if (t.length < 2) return
        val list = listOf(t) + all().filter { !it.equals(t, ignoreCase = true) }
        save(list.take(MAX))
    }

    fun remove(text: String) {
        save(all().filter { it != text })
    }

    fun clear() {
        save(emptyList())
    }

    private fun save(list: List<String>) {
        store().edit().putString(key(), jsonArrayOfStrings(list).toString()).apply()
    }
}
