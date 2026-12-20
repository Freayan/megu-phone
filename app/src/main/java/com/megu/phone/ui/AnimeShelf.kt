package com.megu.phone.ui

import com.megu.phone.data.Anime
import com.megu.phone.data.Repo
import com.music.bitchord.data.model.HomeShelf
import com.music.bitchord.data.model.ShelfItem
import com.music.bitchord.data.model.ShelfLayout
import kotlin.coroutines.cancellation.CancellationException

/**
 * MeguAnimes: anime on BitChord's Home as an ordinary [HomeShelf], so BitChord's own
 * header, card, row and motion draw it and nothing about the look is re-made here.
 *
 * An anime card is a [ShelfItem] whose [ShelfItem.browseId] starts with [ID_PREFIX]. It has
 * no videoId, so BitChord never treats it as a track; the screens that take a shelf item
 * check [isAnime] first and leave it alone (its own page comes with step 4).
 */
object AnimeShelf {
    const val TITLE = "Trending anime"
    private const val ID_PREFIX = "megu-anime:"

    fun isAnime(item: ShelfItem): Boolean = item.browseId?.startsWith(ID_PREFIX) == true

    /** AniList's trending list as a shelf, or null when it could not be loaded or is empty. */
    suspend fun loadTrending(): HomeShelf? = try {
        val items = Repo.page("TRENDING_DESC", perPage = 20).map { toItem(it) }
        if (items.isEmpty()) null else HomeShelf(title = TITLE, items = items, layout = ShelfLayout.CARDS)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        null
    }

    private fun toItem(a: Anime): ShelfItem = ShelfItem(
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

    private fun formatLabel(format: String): String = when (format) {
        "TV_SHORT" -> "TV Short"
        "MOVIE" -> "Movie"
        "SPECIAL" -> "Special"
        "MUSIC" -> "Music"
        else -> format.replace('_', ' ')
    }
}
