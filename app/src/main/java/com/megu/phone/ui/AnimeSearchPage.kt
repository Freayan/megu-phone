package com.megu.phone.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.megu.phone.data.Anime
import com.megu.phone.data.Repo
import com.megu.phone.data.SearchHistory
import com.megu.phone.data.meta
import com.megu.phone.data.prettyStatus
import com.megu.phone.data.scoreText
import com.music.bitchord.ui.components.PAGE_GUTTER
import com.music.bitchord.ui.components.longPressMenuClickable
import com.music.bitchord.ui.components.thumbnailBorder
import kotlinx.coroutines.delay
import kotlin.coroutines.cancellation.CancellationException

/**
 * MeguAnimes: the Search tab's "Anime" source. The search field is the one in the top bar, so this
 * page only gets its text ([query]); it asks AniList (needs no key) once typing pauses and lists
 * the shows as rows. A row opens that anime's page. With nothing typed it shows the last searches.
 *
 * [sourceSwitcher] is the same Youtube / Library / Addons / Anime control the other sources show,
 * so the person can flip back.
 */
@Composable
fun AnimeSearchPage(
    query: String,
    contentPadding: PaddingValues,
    sourceSwitcher: @Composable () -> Unit,
    onQueryChange: (String) -> Unit,
    onOpenAnime: (id: Int, title: String) -> Unit,
) {
    val text = query.trim()
    val appContext = LocalContext.current.applicationContext
    // Megu's own SearchHistory is not started by Progress.init (BitChord has one of the same name,
    // started elsewhere), so start it here; it does nothing if it already ran.
    remember { SearchHistory.init(appContext) }

    var results by remember { mutableStateOf<List<Anime>>(emptyList()) }
    var answered by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }

    LaunchedEffect(text) {
        failed = false
        if (text.length < 2) {
            results = emptyList()
            answered = ""
            loading = false
            return@LaunchedEffect
        }
        val cached = Repo.cachedSearch(text)
        if (cached != null) {
            results = cached
            answered = text
            loading = false
            return@LaunchedEffect
        }
        loading = true
        delay(350) // wait for a pause in typing before asking
        try {
            results = Repo.search(text)
            answered = text
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            failed = true
        }
        loading = false
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = contentPadding,
    ) {
        item {
            Box(Modifier.padding(horizontal = PAGE_GUTTER, vertical = 8.dp)) { sourceSwitcher() }
        }

        if (text.length < 2) {
            val recent = SearchHistory.all()
            if (recent.isEmpty()) {
                item { Message("Type a title to search anime.") }
            } else {
                item { Message("Recent searches") }
                items(recent, key = { "recent:$it" }) { term ->
                    Text(
                        text = term,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onQueryChange(term) }
                            .padding(horizontal = PAGE_GUTTER, vertical = 12.dp),
                    )
                }
            }
        } else {
            if (loading) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 16.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator()
                    }
                }
            }
            if (failed) {
                item { Message("Could not reach AniList. Check the connection and try again.") }
            } else if (!loading && answered == text && results.isEmpty()) {
                item { Message("No anime found for \u201C$text\u201D.") }
            }
            items(results, key = { it.id }) { anime ->
                AnimeResultRow(
                    anime = anime,
                    onClick = {
                        SearchHistory.add(text)
                        onOpenAnime(anime.id, anime.title)
                    },
                )
            }
        }
    }
}

@Composable
private fun Message(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = PAGE_GUTTER, vertical = 12.dp),
    )
}

/** One result: a small poster, the title, and the facts and score underneath. */
@Composable
private fun AnimeResultRow(anime: Anime, onClick: () -> Unit) {
    AnimePosterRow(
        cover = anime.cover ?: anime.banner,
        title = anime.title,
        facts = anime.meta(),
        status = listOfNotNull(
            anime.prettyStatus(),
            anime.score?.takeIf { it > 0 }?.let { "\u2605 ${scoreText(it)}" },
        ).joinToString(" \u2022 "),
        onClick = onClick,
        onLongClick = { AnimeMenu.open(anime.id, anime.title, anime.cover ?: anime.banner) },
    )
}

/** A small 2:3 poster beside a title and up to two lines under it; shared with the My List page. */
@Composable
internal fun AnimePosterRow(
    cover: String?,
    title: String,
    facts: String,
    status: String,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            // MeguAnimes change: holding a row lifts it into the anime menu.
            .longPressMenuClickable(
                onClick = onClick,
                onLongClick = onLongClick,
                liftPadding = PaddingValues(horizontal = PAGE_GUTTER),
            )
            .padding(horizontal = PAGE_GUTTER, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .width(56.dp)
                .aspectRatio(2f / 3f)
                .clip(RoundedCornerShape(8.dp))
                .thumbnailBorder(RoundedCornerShape(8.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
        ) {
            AsyncImage(
                model = cover,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (facts.isNotEmpty()) {
                Text(
                    text = facts,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (status.isNotEmpty()) {
                Text(
                    text = status,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
