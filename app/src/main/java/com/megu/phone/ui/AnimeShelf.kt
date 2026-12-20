package com.megu.phone.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.megu.phone.data.Anime
import com.megu.phone.data.ListStatus
import com.megu.phone.data.MyList
import com.megu.phone.data.Progress
import com.megu.phone.data.Repo
import com.music.bitchord.data.model.HomeShelf
import com.music.bitchord.data.model.ShelfItem
import com.music.bitchord.data.model.ShelfLayout
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlin.coroutines.cancellation.CancellationException

/**
 * MeguAnimes: anime on BitChord's Home as ordinary [HomeShelf]s, so BitChord's own
 * header, card, row and motion draw them and nothing about the look is re-made here.
 *
 * An anime card is a [ShelfItem] whose [ShelfItem.browseId] starts with [ID_PREFIX]. It has
 * no videoId, so BitChord never treats it as a track. Home's tap opens its page
 * ([AnimeDetailPage]); the other screens that take a shelf item check [isAnime] first and
 * leave it alone. BitChord's `ShelfCard` draws these cards as portrait posters (it checks the
 * same prefix, so keep the two in step).
 */
object AnimeShelf {
    const val TITLE = "Trending anime"
    private const val ID_PREFIX = "megu-anime:"

    /** One row of Home: its title, AniList's sort order, and an optional AniList status. */
    private data class Row(val title: String, val sort: String, val status: String? = null)

    // Titles must stay unique: BitChord keys each Home row by its title.
    private val rows = listOf(
        Row(TITLE, "TRENDING_DESC"),
        Row("Airing now", "POPULARITY_DESC", "RELEASING"),
        Row("Popular anime", "POPULARITY_DESC"),
        Row("Top rated anime", "SCORE_DESC"),
    )

    const val CONTINUE_TITLE = "Continue watching"
    const val MY_LIST_TITLE = "My List"

    fun isAnime(item: ShelfItem): Boolean = item.browseId?.startsWith(ID_PREFIX) == true

    /** The AniList id behind an anime card, or null for any other card. */
    fun idOf(item: ShelfItem): Int? =
        item.browseId?.takeIf { it.startsWith(ID_PREFIX) }?.removePrefix(ID_PREFIX)?.toIntOrNull()

    /**
     * "Continue watching" and "My List", from what this phone already holds (the old
     * MeguAnimes' saved data, read at start-up by `Progress.init`). No network, so they are
     * there the moment Home is. Empty rows are left out.
     */
    fun localShelves(): List<HomeShelf> {
        val out = ArrayList<HomeShelf>()
        val watching = Progress.continueWatching().sortedByDescending { it.updatedAt }
        if (watching.isNotEmpty()) {
            out += HomeShelf(
                title = CONTINUE_TITLE,
                items = watching.map { w ->
                    ShelfItem(
                        title = w.title,
                        subtitle = if (w.dub) "Episode ${w.episode} • Dub" else "Episode ${w.episode}",
                        thumbnailUrl = w.cover,
                        videoId = null,
                        browseId = ID_PREFIX + w.animeId,
                    )
                },
                layout = ShelfLayout.CARDS,
            )
        }
        val saved = MyList.all().sortedByDescending { it.addedAt }
        if (saved.isNotEmpty()) {
            out += HomeShelf(
                title = MY_LIST_TITLE,
                items = saved.map { s ->
                    ShelfItem(
                        title = s.title,
                        subtitle = ListStatus.label(s.status),
                        thumbnailUrl = s.cover,
                        videoId = null,
                        browseId = ID_PREFIX + s.id,
                    )
                },
                layout = ShelfLayout.CARDS,
            )
        }
        return out
    }

    /** [localShelves], drawn again whenever Continue watching or My List changes. */
    @Composable
    fun rememberLocalShelves(): List<HomeShelf> {
        val progressVersion = Progress.version
        val listVersion = MyList.version
        return remember(progressVersion, listVersion) { localShelves() }
    }

    /**
     * Every anime row, in Home's order. A row AniList could not give is left out, so the
     * list is empty only when none loaded (the caller tries again later).
     */
    suspend fun loadAll(): List<HomeShelf> = coroutineScope {
        rows.map { row -> async { load(row) } }.awaitAll().filterNotNull()
    }

    private suspend fun load(row: Row): HomeShelf? = try {
        val items = Repo.page(row.sort, row.status, perPage = 20).map { toItem(it) }
        if (items.isEmpty()) null else HomeShelf(title = row.title, items = items, layout = ShelfLayout.CARDS)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        null
    }

    /** AniList's own card for [a], as BitChord draws every card: a [ShelfItem]. */
    fun toItem(a: Anime): ShelfItem = ShelfItem(
        title = a.title,
        // BitChord's own " • " between the parts of a card's second line.
        subtitle = listOfNotNull(
            a.format?.let { formatLabel(it) },
            a.year?.toString(),
            a.score?.takeIf { it > 0 }?.let { "★ ${it / 10}.${it % 10}" },
        ).joinToString(" • "),
        thumbnailUrl = a.cover ?: a.banner,
        videoId = null,
        browseId = ID_PREFIX + a.id,
    )

    fun formatLabel(format: String): String = when (format) {
        "TV_SHORT" -> "TV Short"
        "MOVIE" -> "Movie"
        "SPECIAL" -> "Special"
        "MUSIC" -> "Music"
        else -> format.replace('_', ' ')
    }
}
