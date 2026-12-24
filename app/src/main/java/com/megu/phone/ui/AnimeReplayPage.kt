package com.megu.phone.ui

import android.content.Context
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.megu.phone.data.AnimeWatch
import com.megu.phone.data.ReplayRank
import com.megu.phone.data.WatchStats
import com.megu.phone.data.WatchSummary
import com.megu.phone.data.busiestDay
import com.megu.phone.data.daysWatched
import com.megu.phone.data.isEmpty
import com.megu.phone.data.longestStreak
import com.megu.phone.data.peakHour
import com.megu.phone.data.subPercent
import com.megu.phone.data.topGenres
import com.megu.phone.data.topStudios
import com.music.bitchord.data.stats.ReplayPeriod
import com.music.bitchord.ui.components.PAGE_GUTTER
import com.music.bitchord.ui.components.thumbnailBorder
import com.music.bitchord.ui.icons.BitChordIcons
import com.music.bitchord.ui.player.MeshGradientBackground
import com.music.bitchord.ui.player.rememberArtworkColors
import com.music.bitchord.ui.replay.InitialTile
import com.music.bitchord.ui.replay.formatDay
import com.music.bitchord.ui.replay.formatHour
import com.music.bitchord.ui.replay.formatListening
import com.music.bitchord.ui.replay.localizedTab
import com.music.bitchord.ui.theme.AccentRed
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/*
 * MeguAnimes change: the anime Replay. The anime version of the music Replay (ReplayScreen), laid
 * out the same way: the page washed in the top cover's colours, a large heading with the four
 * periods, a row of headline cards, top-five charts and the habits underneath. It only reads
 * [WatchStats]. New file; no BitChord file is changed by it.
 */

/** How far down each chart goes, as on the music Replay. */
private const val CHART_LENGTH = 5

/** The last numbers read for each period, so coming back to a page does not blank it first. */
private val lastRead = HashMap<ReplayPeriod, WatchSummary>()

/** What was watched in [period]; null until it has been read. Read again after every save. */
@Composable
private fun rememberWatch(period: ReplayPeriod): WatchSummary? {
    val version = WatchStats.version
    val read by produceState<Pair<ReplayPeriod, WatchSummary>?>(null, period, version) {
        val summary = when (period) {
            ReplayPeriod.THIS_WEEK -> WatchStats.thisWeek()
            ReplayPeriod.THIS_MONTH -> WatchStats.thisMonth()
            ReplayPeriod.THIS_YEAR -> WatchStats.thisYear()
            ReplayPeriod.ALL_TIME -> WatchStats.allTime()
        }
        lastRead[period] = summary
        value = period to summary
    }
    return read?.takeIf { it.first == period }?.second ?: lastRead[period]
}

/** Rounded to the nearest minute, so five minutes of playing does not read as four. */
private fun time(context: Context, ms: Long): String = formatListening(context, ms + 30_000)

private fun count(number: Int, word: String): String =
    if (number == 1) "1 $word" else "$number ${word}s"

// ── The entry on Library ────────────────────────────────────────────────────

/**
 * The card at the top of Library that opens Replay: this month's time over the cover of the most
 * watched show. An 18+ show is never named or pictured here, since Library is in plain view.
 */
@Composable
fun AnimeReplayEntry(onClick: () -> Unit) {
    val context = LocalContext.current
    val summary = rememberWatch(ReplayPeriod.THIS_MONTH)
    val top = summary?.anime?.firstOrNull { !it.isAdult && it.totalMs > 0L }
    val cover = top?.cover?.takeIf { it.isNotEmpty() }
    Box(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = PAGE_GUTTER, vertical = 8.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(Brush.linearGradient(listOf(AccentRed, Color(0xFF5B2A86))))
            .clickable(onClick = onClick)
            .heightIn(min = 104.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        if (cover != null) {
            AsyncImage(
                model = cover,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize(),
            )
            Box(
                Modifier
                    .matchParentSize()
                    .background(
                        Brush.horizontalGradient(
                            listOf(Color.Black.copy(alpha = 0.85f), Color.Black.copy(alpha = 0.45f)),
                        ),
                    ),
            )
        }
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = "Replay",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.W800,
                    color = Color.White,
                )
                Text(
                    text = when {
                        summary == null -> ""
                        summary.isEmpty -> "Nothing watched yet this month"
                        else -> "${time(context, summary.totalMs)} watched this month"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.85f),
                )
                if (top != null) {
                    Text(
                        text = "Most watched: ${top.title}",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White.copy(alpha = 0.65f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Icon(
                imageVector = BitChordIcons.ChevronRight,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.7f),
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

// ── The page ────────────────────────────────────────────────────────────────

/** One headline card. [section] is the part of the page a tap scrolls to. */
private data class Hero(
    val label: String,
    val value: String,
    val detail: String,
    val cover: String?,
    val section: String,
)

private fun heroes(
    context: Context,
    summary: WatchSummary,
    genres: List<ReplayRank>,
    studios: List<ReplayRank>,
): List<Hero> {
    fun cover(matches: (AnimeWatch) -> Boolean): String? =
        summary.anime.firstOrNull { !it.isAdult && !it.cover.isNullOrEmpty() && matches(it) }?.cover

    return buildList {
        add(
            Hero(
                "TIME WATCHED",
                time(context, summary.totalMs),
                "${count(summary.anime.size, "show")} · ${count(summary.episodes, "episode")}",
                cover { true },
                "habits",
            ),
        )
        summary.anime.firstOrNull()?.let {
            add(Hero("TOP ANIME", it.title, "${time(context, it.totalMs)} watched", it.cover, "anime"))
        }
        genres.firstOrNull()?.let { genre ->
            add(
                Hero(
                    "TOP GENRE",
                    genre.name,
                    "${time(context, genre.ms)} · ${count(genre.shows, "show")}",
                    cover { genre.name in it.genres },
                    "genres",
                ),
            )
        }
        studios.firstOrNull()?.let { studio ->
            add(
                Hero(
                    "TOP STUDIO",
                    studio.name,
                    "${time(context, studio.ms)} · ${count(studio.shows, "show")}",
                    cover { studio.name in it.studios },
                    "studios",
                ),
            )
        }
    }
}

/** The anime Replay ([com.music.bitchord.ui.navigation.AppRoute.AnimeReplay]). */
@Composable
fun AnimeReplayPage(
    contentPadding: PaddingValues,
    /** Held by the caller, which shows the title in the top bar once the heading is scrolled off. */
    listState: LazyListState,
    onOpenAnime: (id: Int, title: String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var period by rememberSaveable { mutableStateOf(ReplayPeriod.THIS_MONTH) }
    val summary = rememberWatch(period)
    val genres = remember(summary) { summary?.topGenres().orEmpty().take(CHART_LENGTH) }
    val studios = remember(summary) { summary?.topStudios().orEmpty().take(CHART_LENGTH) }

    // What is on the page, in order, so a headline card can find its section.
    val sections = buildList {
        add("heading")
        when {
            summary == null -> add("loading")
            summary.isEmpty -> add("empty")
            else -> {
                add("cards")
                add("anime")
                if (genres.isNotEmpty()) add("genres")
                if (studios.isNotEmpty()) add("studios")
                if (summary.completed.isNotEmpty()) add("completed")
                add("habits")
            }
        }
    }

    val lead = summary?.anime?.firstOrNull { !it.isAdult && !it.cover.isNullOrEmpty() }?.cover
    val palette = rememberArtworkColors(lead)
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val ink = if (dark) Color.White else Color.Black

    Box(Modifier.fillMaxSize()) {
        MeshGradientBackground(palette = palette, trackKey = lead, animated = false)
        // The same ink over the mesh as the music Replay, so the lists stay readable.
        val veil = if (dark) Color.Black else Color.White
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            veil.copy(alpha = if (dark) 0.30f else 0.25f),
                            veil.copy(alpha = if (dark) 0.72f else 0.65f),
                            veil.copy(alpha = if (dark) 0.88f else 0.82f),
                        ),
                    ),
                ),
        )

        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = contentPadding,
        ) {
            items(sections, key = { it }) { section ->
                if (section == "heading") {
                    Heading(period, { period = it }, ink, dark)
                    return@items
                }
                if (section == "loading") {
                    Box(Modifier.fillMaxWidth().padding(64.dp), Alignment.Center) {
                        CircularProgressIndicator(color = ink.copy(alpha = 0.6f))
                    }
                    return@items
                }
                if (section == "empty") {
                    Empty(period, ink)
                    return@items
                }
                val data = summary ?: return@items
                when (section) {
                    "cards" -> HeroRow(heroes(context, data, genres, studios)) { target ->
                        val index = sections.indexOf(target)
                        if (index >= 0) scope.launch { listState.animateScrollToItem(index) }
                    }
                    "anime" -> AnimeChart(data.anime.take(CHART_LENGTH), ink, onOpenAnime)
                    "genres" -> NameChart("Top genres", genres, ink)
                    "studios" -> NameChart("Top studios", studios, ink)
                    "completed" -> Completed(data.completed, ink, onOpenAnime)
                    "habits" -> Habits(data, ink)
                }
            }
        }
    }
}

// ── Heading ─────────────────────────────────────────────────────────────────

private fun periodLabel(period: ReplayPeriod): String = when (period) {
    ReplayPeriod.THIS_WEEK -> "This week"
    ReplayPeriod.THIS_MONTH -> DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH).format(LocalDate.now())
    ReplayPeriod.THIS_YEAR -> LocalDate.now().year.toString()
    ReplayPeriod.ALL_TIME -> "All time"
}

@Composable
private fun Heading(period: ReplayPeriod, onSelect: (ReplayPeriod) -> Unit, ink: Color, dark: Boolean) {
    val context = LocalContext.current
    Column(Modifier.padding(horizontal = PAGE_GUTTER + 4.dp)) {
        Spacer(Modifier.height(48.dp))
        Text(
            text = "Replay",
            style = MaterialTheme.typography.displayLarge,
            fontWeight = FontWeight.W800,
            color = ink,
        )
        Text(
            text = periodLabel(period),
            style = MaterialTheme.typography.titleMedium,
            color = ink.copy(alpha = 0.6f),
        )
        Spacer(Modifier.height(14.dp))
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(ink.copy(alpha = 0.10f))
                .padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            ReplayPeriod.entries.forEach { option ->
                val active = option == period
                val fill by animateColorAsState(
                    if (active) ink.copy(alpha = 0.92f) else Color.Transparent,
                    tween(160),
                    label = "periodChip",
                )
                Text(
                    text = option.localizedTab(context),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.W700,
                    color = when {
                        !active -> ink.copy(alpha = 0.75f)
                        dark -> Color.Black
                        else -> Color.White
                    },
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(fill)
                        .clickable { onSelect(option) }
                        .padding(horizontal = 6.dp, vertical = 8.dp),
                )
            }
        }
        Spacer(Modifier.height(18.dp))
    }
}

@Composable
private fun Empty(period: ReplayPeriod, ink: Color) {
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 36.dp, vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            imageVector = BitChordIcons.Clock,
            contentDescription = null,
            tint = ink.copy(alpha = 0.4f),
            modifier = Modifier.size(44.dp),
        )
        Spacer(Modifier.height(16.dp))
        Text(
            text = "Nothing to replay yet",
            style = MaterialTheme.typography.titleLarge,
            color = ink,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = when (period) {
                ReplayPeriod.THIS_WEEK -> "Nothing watched this week."
                ReplayPeriod.THIS_MONTH -> "Nothing watched this month."
                ReplayPeriod.THIS_YEAR -> "Nothing watched this year."
                ReplayPeriod.ALL_TIME -> "Watch an episode on this phone and it shows up here."
            },
            style = MaterialTheme.typography.bodyMedium,
            color = ink.copy(alpha = 0.6f),
            textAlign = TextAlign.Center,
        )
    }
}

// ── Headline cards ──────────────────────────────────────────────────────────

@Composable
private fun HeroRow(cards: List<Hero>, onClick: (section: String) -> Unit) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = PAGE_GUTTER + 4.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.padding(bottom = 14.dp),
    ) {
        items(cards, key = { it.label }) { card ->
            Box(
                Modifier
                    .width(300.dp)
                    .aspectRatio(1.586f)
                    .clip(RoundedCornerShape(20.dp))
                    .background(Brush.linearGradient(listOf(AccentRed, Color(0xFF5B2A86))))
                    .clickable { onClick(card.section) },
            ) {
                if (!card.cover.isNullOrEmpty()) {
                    AsyncImage(
                        model = card.cover,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Black.copy(alpha = 0.35f), Color.Black.copy(alpha = 0.85f)),
                            ),
                        ),
                )
                Text(
                    text = card.label,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.W700,
                    letterSpacing = 1.5.sp,
                    color = Color.White.copy(alpha = 0.85f),
                    modifier = Modifier.align(Alignment.TopStart).padding(18.dp),
                )
                Column(Modifier.align(Alignment.BottomStart).padding(18.dp)) {
                    Text(
                        text = card.value,
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.W800,
                        color = Color.White,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = card.detail,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.75f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

// ── Charts ──────────────────────────────────────────────────────────────────

@Composable
private fun SectionTitle(text: String, ink: Color) {
    Text(
        text = text,
        style = MaterialTheme.typography.headlineMedium,
        fontWeight = FontWeight.W800,
        color = ink,
        modifier = Modifier.padding(
            start = PAGE_GUTTER + 4.dp,
            end = PAGE_GUTTER + 4.dp,
            top = 8.dp,
            bottom = 10.dp,
        ),
    )
}

/** Rank, a picture, two lines: the row of the music Replay's charts. */
@Composable
private fun ChartRow(
    rank: Int,
    title: String,
    detail: String,
    ink: Color,
    onClick: (() -> Unit)? = null,
    art: @Composable () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = PAGE_GUTTER + 4.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = rank.toString(),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.W800,
            color = if (rank == 1) AccentRed else ink.copy(alpha = 0.45f),
            modifier = Modifier.width(28.dp),
        )
        art()
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.W600,
                color = ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = detail,
                style = MaterialTheme.typography.bodyMedium,
                color = ink.copy(alpha = 0.55f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun Poster(cover: String?, title: String, width: Int, height: Int) {
    val shape = RoundedCornerShape(6.dp)
    if (cover.isNullOrEmpty()) {
        InitialTile(title, width.dp, shape)
    } else {
        AsyncImage(
            model = cover,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(width.dp, height.dp)
                .clip(shape)
                .thumbnailBorder(shape),
        )
    }
}

@Composable
private fun AnimeChart(shows: List<AnimeWatch>, ink: Color, onOpenAnime: (id: Int, title: String) -> Unit) {
    val context = LocalContext.current
    Column(Modifier.padding(bottom = 20.dp)) {
        SectionTitle("Top anime", ink)
        shows.forEachIndexed { index, show ->
            ChartRow(
                rank = index + 1,
                title = show.title,
                detail = listOfNotNull(
                    time(context, show.totalMs),
                    show.episodes.takeIf { it > 0 }?.let { count(it, "episode") },
                ).joinToString(" · "),
                ink = ink,
                onClick = { onOpenAnime(show.id, show.title) },
            ) { Poster(show.cover, show.title, 40, 56) }
        }
    }
}

@Composable
private fun NameChart(title: String, ranks: List<ReplayRank>, ink: Color) {
    val context = LocalContext.current
    Column(Modifier.padding(bottom = 20.dp)) {
        SectionTitle(title, ink)
        ranks.forEachIndexed { index, line ->
            ChartRow(
                rank = index + 1,
                title = line.name,
                detail = "${time(context, line.ms)} · ${count(line.shows, "show")}",
                ink = ink,
            ) { InitialTile(line.name, 40.dp, RoundedCornerShape(6.dp)) }
        }
    }
}

/** The shows whose last episode was played in the period. */
@Composable
private fun Completed(shows: List<AnimeWatch>, ink: Color, onOpenAnime: (id: Int, title: String) -> Unit) {
    val context = LocalContext.current
    Column(Modifier.padding(bottom = 20.dp)) {
        SectionTitle("Completed", ink)
        LazyRow(
            contentPadding = PaddingValues(horizontal = PAGE_GUTTER + 4.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(shows.sortedByDescending { it.completed }, key = { it.id }) { show ->
                Column(Modifier.width(96.dp).clickable { onOpenAnime(show.id, show.title) }) {
                    Poster(show.cover, show.title, 96, 144)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = show.title,
                        style = MaterialTheme.typography.labelMedium,
                        color = ink,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = show.completed?.let { formatDay(context, it.toString()) }.orEmpty(),
                        style = MaterialTheme.typography.labelSmall,
                        color = ink.copy(alpha = 0.55f),
                    )
                }
            }
        }
    }
}

// ── Habits ──────────────────────────────────────────────────────────────────

@Composable
private fun Habits(summary: WatchSummary, ink: Color) {
    val context = LocalContext.current
    val notes = buildList {
        summary.subPercent?.let { add("Sub $it% · Dub ${100 - it}%") }
        summary.peakHour?.let { add("You watch most around ${formatHour(context, it)}.") }
        summary.busiestDay?.let { (day, ms) ->
            add("Biggest day: ${formatDay(context, day.toString())}, ${time(context, ms)}.")
        }
        summary.longestStreak.takeIf { it > 1 }?.let { add("Longest run: $it days in a row.") }
    }
    Column(Modifier.padding(horizontal = PAGE_GUTTER + 4.dp).padding(bottom = 24.dp)) {
        Text(
            text = "Watching habits",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.W800,
            color = ink,
            modifier = Modifier.padding(top = 8.dp, bottom = 14.dp),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatTile("Shows", summary.anime.size, ink, Modifier.weight(1f))
            StatTile("Episodes", summary.episodes, ink, Modifier.weight(1f))
            StatTile("Days", summary.daysWatched, ink, Modifier.weight(1f))
        }
        Spacer(Modifier.height(10.dp))
        notes.forEach { note ->
            Text(
                text = note,
                style = MaterialTheme.typography.bodyMedium,
                color = ink.copy(alpha = 0.6f),
                modifier = Modifier.padding(top = 6.dp),
            )
        }
    }
}

@Composable
private fun StatTile(label: String, value: Int, ink: Color, modifier: Modifier) {
    Column(
        modifier
            .clip(RoundedCornerShape(14.dp))
            .background(ink.copy(alpha = 0.09f))
            .padding(vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = value.toString(),
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.W800,
            color = ink,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = ink.copy(alpha = 0.55f),
            letterSpacing = 1.sp,
        )
    }
}
