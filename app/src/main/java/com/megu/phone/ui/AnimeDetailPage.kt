package com.megu.phone.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import androidx.compose.ui.platform.LocalContext
import com.megu.phone.player.PlayerActivity // MeguAnimes change
import com.megu.phone.data.Anime
import com.megu.phone.data.AppSettings
import com.megu.phone.data.EpisodeMeta
import com.megu.phone.data.LangInfo
import com.megu.phone.data.ListStatus
import com.megu.phone.data.MyList
import com.megu.phone.data.Progress
import com.megu.phone.data.Repo
import com.megu.phone.data.episodeList
import com.megu.phone.data.meta
import com.megu.phone.data.prettyStatus
import com.megu.phone.data.scoreText
import com.music.bitchord.ui.components.PAGE_GUTTER
import com.music.bitchord.ui.components.SHELF_CARD_WIDTH
import com.music.bitchord.ui.components.ShelfRow
import com.music.bitchord.ui.components.longPressMenuClickable
import com.music.bitchord.ui.components.thumbnailBorder
import kotlin.coroutines.cancellation.CancellationException

/**
 * MeguAnimes: one anime's page, opened from an anime card ([com.music.bitchord.ui.navigation.AppRoute.Anime]).
 *
 * Drawn the way BitChord draws a release page: no background of its own (the app's gradient
 * shows through), the page gutter, BitChord's text styles and colours, its poster-card
 * border and its snapping shelf row. It shows what AniList gives (title, art, facts, genres,
 * description, related shows) and, under it, the episode list with Sub / Dub.
 *
 * The data comes from [Repo] and every part loads on its own: the page appears as soon as
 * AniList answers, the Sub / Dub counts follow when meguanime.com does, and the episode
 * titles and pictures when ani.zip does. A part that never answers is simply left out.
 * Tapping an episode opens the video player (step 5a; Downloads and Discord are stand-ins for now).
 */
@Composable
fun AnimeDetailPage(
    animeId: Int,
    contentPadding: PaddingValues,
    onOpenAnime: (id: Int, title: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var attempt by remember(animeId) { mutableIntStateOf(0) }
    var state by remember(animeId) { mutableStateOf<DetailState>(DetailState.Loading) }
    var lang by remember(animeId) { mutableStateOf<LangInfo?>(null) }
    var episodeMeta by remember(animeId) { mutableStateOf<Map<Int, EpisodeMeta>>(emptyMap()) }

    LaunchedEffect(animeId, attempt) {
        state = DetailState.Loading
        state = try {
            DetailState.Ready(Repo.details(animeId))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            DetailState.Failed
        }
    }
    val loaded = state is DetailState.Ready
    // Each part on its own, so a slow one never holds the page up.
    LaunchedEffect(animeId, loaded) {
        if (loaded) lang = Repo.langInfo(animeId)
    }
    LaunchedEffect(animeId, loaded) {
        if (loaded) episodeMeta = Repo.episodeMeta(animeId)
    }

    when (val current = state) {
        DetailState.Loading -> Box(
            modifier = modifier.fillMaxSize().padding(contentPadding),
            contentAlignment = Alignment.Center,
        ) {
            CircularProgressIndicator(
                modifier = Modifier.size(28.dp),
                strokeWidth = 2.dp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        DetailState.Failed -> Column(
            modifier = modifier.fillMaxSize().padding(contentPadding).padding(horizontal = PAGE_GUTTER),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = "This anime could not be loaded.",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Check the connection and try again.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(16.dp))
            Text(
                text = "Try again",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .clickable { attempt++ }
                    .padding(horizontal = 18.dp, vertical = 10.dp),
            )
        }
        is DetailState.Ready -> AnimeDetailContent(
            anime = current.anime,
            lang = lang,
            episodeMeta = episodeMeta,
            contentPadding = contentPadding,
            onOpenAnime = onOpenAnime,
            modifier = modifier,
        )
    }
}

private sealed interface DetailState {
    data object Loading : DetailState
    data object Failed : DetailState
    data class Ready(val anime: Anime) : DetailState
}

@Composable
private fun AnimeDetailContent(
    anime: Anime,
    lang: LangInfo?,
    episodeMeta: Map<Int, EpisodeMeta>,
    contentPadding: PaddingValues,
    onOpenAnime: (id: Int, title: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var dub by remember(anime.id) { mutableStateOf(AppSettings.defaultDub) }
    // A show with no English dub is always Sub, whatever was chosen for another one.
    val showDub = dub && lang?.hasDub == true
    val episodes = remember(anime, lang, showDub) { episodeList(anime, lang, showDub) }
    val askNotifications = rememberNotificationAsker() // MeguAnimes change: asked once, before a download starts

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = contentPadding,
    ) {
        item(key = "head") { AnimeHead(anime) }
        item(key = "list") { ListButton(anime) }
        item(key = "about") { AnimeAbout(anime) }
        item(key = "episodes-head") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = PAGE_GUTTER, end = PAGE_GUTTER, top = 22.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Episodes",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.weight(1f),
                )
                if (lang?.hasDub == true) {
                    LanguageChoice(label = "Sub", selected = !showDub, onClick = { dub = false })
                    Spacer(Modifier.width(4.dp))
                    LanguageChoice(label = "Dub", selected = showDub, onClick = { dub = true })
                }
            }
        }
        if (episodes.isEmpty()) {
            item(key = "no-episodes") {
                Text(
                    text = anime.nextEpisode?.let { "Episode $it has not aired yet." }
                        ?: "No episodes are listed yet.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = PAGE_GUTTER, vertical = 8.dp),
                )
            }
        } else {
            item(key = "episodes-hint") {
                Text(
                    text = "Hold an episode to mark it watched, or not watched.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = PAGE_GUTTER, vertical = 2.dp),
                )
            }
            items(episodes, key = { "episode-$it" }) { number ->
                EpisodeRow(
                    anime = anime,
                    number = number,
                    meta = episodeMeta[number],
                    dub = showDub,
                    onBeforeDownload = askNotifications,
                )
            }
        }
        if (anime.related.isNotEmpty()) {
            item(key = "related") {
                Column(Modifier.padding(top = 26.dp)) {
                    Text(
                        text = "Related",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.padding(horizontal = PAGE_GUTTER, vertical = 10.dp),
                    )
                    ShelfRow(
                        contentPadding = PaddingValues(horizontal = PAGE_GUTTER),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        items(anime.related, key = { it.id }) { related ->
                            PosterCard(
                                title = related.title,
                                subtitle = listOfNotNull(
                                    related.relation,
                                    related.format?.let { AnimeShelf.formatLabel(it) },
                                ).joinToString(" • "),
                                imageUrl = related.cover,
                                onClick = { onOpenAnime(related.id, related.title) },
                                onLongClick = { AnimeMenu.open(related.id, related.title, related.cover) },
                            )
                        }
                    }
                }
            }
        }
    }
}

/** The poster beside the title and the facts, as a release page opens. */
@Composable
private fun AnimeHead(anime: Anime) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = PAGE_GUTTER, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Box(
            modifier = Modifier
                .width(124.dp)
                .aspectRatio(2f / 3f)
                .clip(RoundedCornerShape(12.dp))
                .thumbnailBorder(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
        ) {
            AsyncImage(
                model = anime.cover ?: anime.banner,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
        Column(Modifier.weight(1f)) {
            Text(
                text = anime.title,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 4,
                overflow = TextOverflow.Ellipsis,
            )
            if (anime.romaji.isNotBlank() && !anime.romaji.equals(anime.title, ignoreCase = true)) {
                Text(
                    text = anime.romaji,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.height(10.dp))
            val facts = anime.meta()
            if (facts.isNotEmpty()) {
                Text(
                    text = facts,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            val status = listOfNotNull(
                anime.prettyStatus(),
                anime.score?.takeIf { it > 0 }?.let { "★ ${scoreText(it)}" },
            ).joinToString(" • ")
            if (status.isNotEmpty()) {
                Text(
                    text = status,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            anime.nextEpisode?.let { next ->
                Text(
                    text = "Episode $next is next",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

/**
 * Adds the show to My List, or shows where it stands there; a tap on it takes it off again.
 * Once it is on the list, a row of the five statuses under it moves it between them.
 */
@Composable
private fun ListButton(anime: Anime) {
    // Read so the button is drawn again whenever My List changes.
    val version = MyList.version
    val status = remember(version, anime.id) { MyList.statusOf(anime.id) }
    val saved = status != null
    Column {
        Text(
            text = if (status == null) "Add to My List" else "In My List \u2022 ${ListStatus.label(status)}",
            style = MaterialTheme.typography.titleSmall,
            color = if (saved) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier
                .padding(horizontal = PAGE_GUTTER, vertical = 8.dp)
                .clip(RoundedCornerShape(50))
                .background(if (saved) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.primary)
                .clickable { MyList.toggle(anime) }
                .padding(horizontal = 18.dp, vertical = 10.dp),
        )
        if (status != null) {
            Row(
                modifier = Modifier
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = PAGE_GUTTER),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                ListStatus.all.forEach { option ->
                    LanguageChoice(
                        label = ListStatus.label(option),
                        selected = option == status,
                        onClick = { MyList.setStatus(anime.id, option) },
                    )
                }
            }
        }
    }
}

/** Genres and the description, which opens out when tapped. */
@Composable
private fun AnimeAbout(anime: Anime) {
    var expanded by remember(anime.id) { mutableStateOf(false) }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = PAGE_GUTTER, vertical = 8.dp),
    ) {
        if (anime.genres.isNotEmpty()) {
            Text(
                text = anime.genres.joinToString(" • "),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(10.dp))
        }
        if (anime.description.isNotBlank()) {
            Text(
                text = anime.description.trim(),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = if (expanded) Int.MAX_VALUE else 5,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { expanded = !expanded },
            )
        }
    }
}

@Composable
internal fun LanguageChoice(label: String, selected: Boolean, onClick: () -> Unit) {
    Text(
        text = label,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
    )
}

/**
 * One episode: its picture if ani.zip has one, else its number; the title and length. A watched
 * episode is dimmed and says so; holding a row marks it watched, or not (the tap is for the player).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun EpisodeRow(anime: Anime, number: Int, meta: EpisodeMeta?, dub: Boolean, onBeforeDownload: () -> Unit) {
    val animeId = anime.id
    // MeguAnimes change: a tap plays the episode in the video player.
    val context = LocalContext.current
    // Read so the row is drawn again whenever watched marks change.
    val progressVersion = Progress.version
    val watched = remember(progressVersion, animeId, number) { Progress.isWatched(animeId, number) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (watched) 0.55f else 1f)
            .combinedClickable(
                onClick = { PlayerActivity.start(context, animeId, number, dub) },
                onLongClick = { Progress.setWatched(animeId, number, !watched) },
            )
            .padding(horizontal = PAGE_GUTTER, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .width(128.dp)
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(10.dp))
                .thumbnailBorder(RoundedCornerShape(10.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center,
        ) {
            val picture = meta?.image
            if (picture != null) {
                AsyncImage(
                    model = picture,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Text(
                    text = number.toString(),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Column(Modifier.weight(1f)) {
            Text(
                text = "$number. ${meta?.title ?: "Episode $number"}",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            val line = listOfNotNull(
                if (watched) "Watched" else null,
                meta?.runtime?.takeIf { it > 0 }?.let { "$it min" },
            ).joinToString(" \u2022 ")
            if (line.isNotEmpty()) {
                Text(
                    text = line,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        // MeguAnimes change (Downloads): tap to save the episode for offline, tap again for its menu.
        EpisodeDownloadButton(
            anime = anime,
            episode = number,
            dub = dub,
            info = meta,
            onBeforeStart = onBeforeDownload,
        )
    }
}

/** A portrait poster card for the Related shelf, drawn like BitChord's own shelf card. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PosterCard(
    title: String,
    subtitle: String,
    imageUrl: String?,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .width(SHELF_CARD_WIDTH)
            .longPressMenuClickable(onClick = onClick, onLongClick = onLongClick),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f)
                .clip(RoundedCornerShape(12.dp))
                .thumbnailBorder(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
        ) {
            AsyncImage(
                model = imageUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
        Spacer(Modifier.height(10.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
