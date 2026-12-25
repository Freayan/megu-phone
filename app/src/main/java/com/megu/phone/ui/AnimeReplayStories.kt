package com.megu.phone.ui

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.megu.phone.data.AnimeStoryPage
import com.megu.phone.data.AnimeWatch
import com.megu.phone.data.ReplayRank
import com.megu.phone.data.WatchSummary
import com.megu.phone.data.busiestDay
import com.megu.phone.data.daysWatched
import com.megu.phone.data.isEmpty
import com.megu.phone.data.longestStreak
import com.megu.phone.data.namedAnime
import com.megu.phone.data.namedCompleted
import com.megu.phone.data.peakHour
import com.megu.phone.data.storyCover
import com.megu.phone.data.storyPages
import com.megu.phone.data.subPercent
import com.megu.phone.data.topGenres
import com.megu.phone.data.topStudios
import com.megu.phone.data.withoutAdult
import com.music.bitchord.R
import com.music.bitchord.data.stats.ReplayPeriod
import com.music.bitchord.ui.player.MeshGradientBackground
import com.music.bitchord.ui.player.rememberArtworkColors
import com.music.bitchord.ui.replay.BACK_ZONE
import com.music.bitchord.ui.replay.CHROME_HEIGHT
import com.music.bitchord.ui.replay.HeadlineRun
import com.music.bitchord.ui.replay.InitialTile
import com.music.bitchord.ui.replay.Segment
import com.music.bitchord.ui.replay.ShareAction
import com.music.bitchord.ui.replay.StoryFrame
import com.music.bitchord.ui.replay.cacheForSharing
import com.music.bitchord.ui.replay.formatDay
import com.music.bitchord.ui.replay.formatHour
import com.music.bitchord.ui.replay.rotated
import com.music.bitchord.ui.replay.sendIntent
import com.music.bitchord.ui.theme.AccentRed
import kotlinx.coroutines.launch
import java.io.Serializable
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/*
 * MeguAnimes change: the anime Replay as full-screen cards you tap through, and its share sheet.
 * The anime version of ReplayStories and ReplayShareSheet, with the same moves: tap right to go
 * on, left to go back, hold to stop the clock. It uses their frame, progress bars and share
 * helpers. 18+ shows are left out of all of it. New file; no BitChord file is changed by it.
 */

/** What to show over the window: the story cards from [start], or the share sheet for it all. */
data class AnimeReplayShow(
    val period: ReplayPeriod,
    val start: AnimeStoryPage = AnimeStoryPage.INTRO,
    /** Share the whole Replay as one picture, without opening the story. */
    val shareAll: Boolean = false,
) : Serializable

/** How long a card holds before moving on, as on the music Replay. */
private const val CARD_MILLIS = 14_000f

/** How far down a chart a card goes. */
private const val CARD_ROWS = 5

/** One poster of the collage, on a board 320 wide and 320 high. */
internal data class CollageSpot(val x: Float, val y: Float, val width: Float, val tilt: Float)

internal val COLLAGE = listOf(
    CollageSpot(95f, 60f, 130f, -3f),
    CollageSpot(12f, 8f, 86f, -9f),
    CollageSpot(228f, 6f, 74f, 7f),
    CollageSpot(10f, 178f, 76f, 5f),
    CollageSpot(226f, 158f, 80f, -6f),
)

// ── What the cards say ──────────────────────────────────────────────────────
// Shared with the picture drawn in AnimeReplayPoster, so a card and its picture say the same.

/** "this week", "in December", "in 2026", "so far". */
internal fun periodPhrase(period: ReplayPeriod): String = when (period) {
    ReplayPeriod.THIS_WEEK -> "this week"
    ReplayPeriod.THIS_MONTH -> "in " + DateTimeFormatter.ofPattern("MMMM", Locale.ENGLISH).format(LocalDate.now())
    ReplayPeriod.THIS_YEAR -> "in ${LocalDate.now().year}"
    ReplayPeriod.ALL_TIME -> "so far"
}

/** The sentence at the top of a card. */
internal fun animeHeadline(
    context: Context,
    summary: WatchSummary,
    page: AnimeStoryPage,
    period: ReplayPeriod,
): List<HeadlineRun> {
    fun plain(text: String) = HeadlineRun(text, false)
    fun bold(text: String) = HeadlineRun(text, true)
    val phrase = periodPhrase(period)
    return when (page) {
        AnimeStoryPage.INTRO -> listOf(plain("Your "), bold("anime Replay"), plain(" $phrase."))
        AnimeStoryPage.TIME -> listOf(
            plain("You watched "),
            bold(watchTime(context, summary.totalMs)),
            plain(" of anime $phrase."),
        )
        AnimeStoryPage.TOP_ANIME -> listOf(plain("Your "), bold("top anime"), plain(" $phrase."))
        AnimeStoryPage.GENRES -> listOf(
            plain("You kept coming back to "),
            bold(summary.topGenres().firstOrNull()?.name.orEmpty()),
            plain("."),
        )
        AnimeStoryPage.STUDIOS -> listOf(
            plain("Your top studio was "),
            bold(summary.topStudios().firstOrNull()?.name.orEmpty()),
            plain("."),
        )
        AnimeStoryPage.COMPLETED -> listOf(
            plain("You finished "),
            bold(countOf(summary.namedCompleted().size, "show")),
            plain(" $phrase."),
        )
        AnimeStoryPage.HABITS -> listOf(plain("This is "), bold("how you watch"), plain("."))
        AnimeStoryPage.SUMMARY -> listOf(plain("Your Replay, "), bold("all in one place"), plain("."))
    }
}

/** The big figures of the time and habits cards: the figure, then what it is. */
internal fun cardStats(context: Context, summary: WatchSummary, page: AnimeStoryPage): List<Pair<String, String>> =
    buildList {
        if (page == AnimeStoryPage.TIME) {
            add(summary.anime.size.toString() to "shows")
            add(summary.episodes.toString() to "episodes finished")
            add(summary.daysWatched.toString() to "days with anime")
        } else {
            summary.peakHour?.let { add(formatHour(context, it) to "when you watch the most") }
            summary.busiestDay?.let { (day, ms) ->
                add(formatDay(context, day.toString()) to "your biggest day, ${watchTime(context, ms)}")
            }
            summary.longestStreak.takeIf { it > 1 }?.let { add("$it days" to "your longest run in a row") }
            summary.subPercent?.let { add("$it% sub" to "${100 - it}% dub") }
        }
    }

/** The lines of the last card: what it is, then the answer. */
internal fun recapLines(context: Context, summary: WatchSummary): List<Pair<String, String>> = buildList {
    add("Time" to watchTime(context, summary.totalMs))
    summary.namedAnime().firstOrNull()?.let { add("Top anime" to it.title) }
    summary.topGenres().firstOrNull()?.let { add("Genre" to it.name) }
    summary.topStudios().firstOrNull()?.let { add("Studio" to it.name) }
    add("Episodes" to summary.episodes.toString())
}

internal fun hueOf(page: AnimeStoryPage): Float = page.ordinal * 45f

// ── Over the window ─────────────────────────────────────────────────────────

/** The story cards and the share sheet. Mounted over the whole window, tab bar included. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AnimeReplayOverlay(show: AnimeReplayShow, onClose: () -> Unit) {
    val everything = rememberWatch(show.period)
    val summary = remember(everything) { everything?.withoutAdult() } ?: return
    if (summary.isEmpty) {
        LaunchedEffect(Unit) { onClose() }
        return
    }
    // The card whose share button was pressed, while its sheet is up.
    var sharing by rememberSaveable { mutableStateOf<AnimeStoryPage?>(null) }

    if (!show.shareAll) {
        BackHandler(enabled = sharing == null, onBack = onClose)
        AnimeStories(
            summary = summary,
            period = show.period,
            start = show.start,
            onClose = onClose,
            onShare = { sharing = it },
            paused = sharing != null,
        )
    }
    if (show.shareAll || sharing != null) {
        val dismiss: () -> Unit = {
            if (show.shareAll) {
                onClose()
            } else {
                sharing = null
            }
        }
        ModalBottomSheet(
            onDismissRequest = dismiss,
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.background,
        ) {
            AnimeShareSheet(summary, show.period, sharing, dismiss)
        }
    }
}

// ── The story ───────────────────────────────────────────────────────────────

@Composable
private fun AnimeStories(
    summary: WatchSummary,
    period: ReplayPeriod,
    start: AnimeStoryPage,
    onClose: () -> Unit,
    onShare: (AnimeStoryPage) -> Unit,
    /** Holds the clock while the share sheet is in front. */
    paused: Boolean,
) {
    val pages = remember(summary) { summary.storyPages() }
    val pagerState = rememberPagerState(
        initialPage = pages.indexOf(start).coerceAtLeast(0),
        pageCount = { pages.size },
    )
    val scope = rememberCoroutineScope()
    var held by remember { mutableStateOf(false) }
    val progress = remember { Animatable(0f) }
    val current by remember { derivedStateOf { pagerState.settledPage } }

    // As in ReplayStories: run on the composition's scope, so a page change can't cancel it.
    fun goTo(target: Int, animate: Boolean) {
        val next = target.coerceIn(0, pages.lastIndex)
        scope.launch {
            progress.snapTo(0f)
            if (animate) pagerState.animateScrollToPage(next) else pagerState.scrollToPage(next)
        }
    }

    fun step(forward: Boolean) {
        val at = pagerState.settledPage
        if (forward && at == pages.lastIndex) {
            onClose()
            return
        }
        goTo(at + if (forward) 1 else -1, animate = false)
    }

    LaunchedEffect(current) { progress.snapTo(0f) }
    LaunchedEffect(current, held, paused) {
        if (held || paused) return@LaunchedEffect
        val remaining = ((1f - progress.value) * CARD_MILLIS).toInt().coerceAtLeast(0)
        progress.animateTo(1f, tween(remaining, easing = LinearEasing))
        if (current == pages.lastIndex) onClose() else goTo(current + 1, animate = true)
    }

    val page = pages.getOrElse(current) { AnimeStoryPage.INTRO }
    val palette = rememberArtworkColors(summary.storyCover(page)).rotated(hueOf(page))

    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black)
            // Keeps touches beside the card from reaching the page underneath.
            .pointerInput(Unit) { detectTapGestures { } }
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentAlignment = Alignment.Center,
    ) {
        StoryFrame {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color(0xFF17171A))
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onPress = {
                                held = true
                                tryAwaitRelease()
                                held = false
                            },
                            // Empty on purpose: without it a long hold also counts as a tap.
                            onLongPress = {},
                            onTap = { offset -> step(offset.x >= size.width * BACK_ZONE) },
                        )
                    },
            ) {
                MeshGradientBackground(palette = palette, trackKey = page.name, animated = false)
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                0.0f to Color.Black.copy(alpha = 0.45f),
                                0.35f to Color.Black.copy(alpha = 0.10f),
                                1.0f to Color.Black.copy(alpha = 0.34f),
                            ),
                        ),
                )
                HorizontalPager(state = pagerState, modifier = Modifier.fillMaxSize()) { index ->
                    StoryCard(pages[index], summary, period, onShare)
                }
                StoryTop(
                    title = "Replay · ${periodLabel(period)}",
                    count = pages.size,
                    current = current,
                    progress = progress.value,
                    onClose = onClose,
                )
            }
        }
    }
}

/** The cross, the progress bars and the two names, which stay put while the cards slide. */
@Composable
internal fun StoryTop(title: String, count: Int, current: Int, progress: Float, onClose: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
        Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.End) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = "Close Replay",
                tint = Color.White,
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onClose)
                    .padding(4.dp),
            )
        }
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            repeat(count) { index ->
                Segment(
                    fraction = when {
                        index < current -> 1f
                        index > current -> 0f
                        else -> progress
                    },
                    modifier = Modifier.weight(1f),
                )
            }
        }
        Spacer(Modifier.height(14.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.W700,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Image(
                painter = painterResource(R.drawable.megu_logo),
                contentDescription = null,
                modifier = Modifier.size(width = 20.dp, height = 24.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = "MeguAnimes",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.W700,
                color = Color.White.copy(alpha = 0.9f),
            )
        }
    }
}

@Composable
private fun StoryCard(
    page: AnimeStoryPage,
    summary: WatchSummary,
    period: ReplayPeriod,
    onShare: (AnimeStoryPage) -> Unit,
) {
    val context = LocalContext.current
    Column(
        Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp)
            .padding(top = CHROME_HEIGHT, bottom = 18.dp),
    ) {
        Column(Modifier.weight(1f).fillMaxWidth()) {
            Headline(animeHeadline(context, summary, page, period))
            when (page) {
                AnimeStoryPage.INTRO -> {
                    Collage(summary)
                    Text(
                        text = "Counted on this phone, from what you played.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.5f),
                    )
                }
                AnimeStoryPage.TIME, AnimeStoryPage.HABITS -> BigFigures(cardStats(context, summary, page))
                AnimeStoryPage.TOP_ANIME -> TopShows(summary.namedAnime().take(CARD_ROWS))
                AnimeStoryPage.GENRES -> Names(summary.topGenres().take(CARD_ROWS))
                AnimeStoryPage.STUDIOS -> Names(summary.topStudios().take(CARD_ROWS))
                AnimeStoryPage.COMPLETED -> Finished(summary.namedCompleted().take(6))
                AnimeStoryPage.SUMMARY -> Recap(recapLines(context, summary))
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            Box(
                Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.18f))
                    .clickable { onShare(page) },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.IosShare,
                    contentDescription = "Share this card",
                    tint = Color.White,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

/** Two weights in one sentence, so the number or name is the loud part of it. */
@Composable
private fun Headline(parts: List<HeadlineRun>) {
    Text(
        text = buildAnnotatedString {
            parts.forEach { run ->
                withStyle(
                    SpanStyle(
                        fontWeight = if (run.bold) FontWeight.W800 else FontWeight.W600,
                        color = if (run.bold) Color.White else Color.White.copy(alpha = 0.62f),
                    ),
                ) { append(run.text) }
            }
        },
        style = MaterialTheme.typography.displayLarge,
        fontSize = 30.sp,
        lineHeight = 37.sp,
        modifier = Modifier.fillMaxWidth(),
    )
}

// ── Card bodies ─────────────────────────────────────────────────────────────

@Composable
internal fun StoryPoster(cover: String?, title: String, width: Int, height: Int) {
    val shape = RoundedCornerShape(6.dp)
    if (cover.isNullOrEmpty()) {
        InitialTile(title, width.dp, shape)
    } else {
        AsyncImage(
            model = cover,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.size(width.dp, height.dp).clip(shape),
        )
    }
}

@Composable
private fun ColumnScope.Collage(summary: WatchSummary) {
    val covers = remember(summary) {
        summary.namedAnime().mapNotNull { show -> show.cover?.takeIf { it.isNotEmpty() } }.take(COLLAGE.size)
    }
    BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
        val scale = minOf(maxWidth / 320.dp, maxHeight / 320.dp, 1.2f)
        val left = (maxWidth - 320.dp * scale) / 2
        val top = (maxHeight - 320.dp * scale) / 2
        // Last first, so the most watched lies on top.
        covers.indices.reversed().forEach { index ->
            val spot = COLLAGE[index]
            val shape = RoundedCornerShape(6.dp)
            AsyncImage(
                model = covers[index],
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .offset(x = left + (spot.x * scale).dp, y = top + (spot.y * scale).dp)
                    .size((spot.width * scale).dp, (spot.width * 1.5f * scale).dp)
                    .rotate(spot.tilt)
                    .shadow(14.dp, shape, clip = false)
                    .clip(shape),
            )
        }
    }
}

@Composable
private fun ColumnScope.BigFigures(stats: List<Pair<String, String>>) {
    Spacer(Modifier.weight(1f))
    stats.forEach { (value, label) ->
        Column(Modifier.padding(bottom = 18.dp)) {
            Text(
                text = value,
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.W800,
                color = Color.White,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(alpha = 0.58f),
            )
        }
    }
    Spacer(Modifier.height(8.dp))
}

@Composable
private fun ColumnScope.TopShows(shows: List<AnimeWatch>) {
    val context = LocalContext.current
    val lead = shows.firstOrNull() ?: return
    Spacer(Modifier.height(16.dp))
    Row(verticalAlignment = Alignment.CenterVertically) {
        StoryPoster(lead.cover, lead.title, 92, 138)
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = lead.title,
                style = MaterialTheme.typography.headlineMedium,
                fontSize = 22.sp,
                lineHeight = 27.sp,
                fontWeight = FontWeight.W800,
                color = Color.White,
                maxLines = 4,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "${watchTime(context, lead.totalMs)} · ${countOf(lead.episodes, "episode")}",
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(alpha = 0.6f),
            )
        }
    }
    Spacer(Modifier.weight(1f))
    shows.drop(1).forEachIndexed { index, show ->
        CardRow(index + 2, show.title, watchTime(context, show.totalMs)) {
            StoryPoster(show.cover, show.title, 28, 42)
            Spacer(Modifier.width(12.dp))
        }
    }
}

@Composable
internal fun CardRow(rank: Int, title: String, figure: String, art: @Composable () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = rank.toString(),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.W800,
            color = AccentRed,
            modifier = Modifier.width(28.dp),
        )
        art()
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.W600,
            color = Color.White.copy(alpha = 0.92f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = figure,
            style = MaterialTheme.typography.labelMedium,
            color = Color.White.copy(alpha = 0.5f),
        )
    }
}

@Composable
private fun ColumnScope.Names(ranks: List<ReplayRank>) {
    val context = LocalContext.current
    val lead = ranks.firstOrNull() ?: return
    Spacer(Modifier.weight(1f))
    Text(
        text = lead.name,
        style = MaterialTheme.typography.displayLarge,
        fontSize = 52.sp,
        lineHeight = 56.sp,
        fontWeight = FontWeight.W800,
        color = Color.White,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
    )
    Text(
        text = "${watchTime(context, lead.ms)} · ${countOf(lead.shows, "show")}",
        style = MaterialTheme.typography.titleMedium,
        color = Color.White.copy(alpha = 0.6f),
    )
    Spacer(Modifier.height(22.dp))
    ranks.drop(1).forEachIndexed { index, line ->
        CardRow(index + 2, line.name, watchTime(context, line.ms)) {}
    }
    Spacer(Modifier.height(8.dp))
}

@Composable
private fun ColumnScope.Finished(shows: List<AnimeWatch>) {
    Spacer(Modifier.weight(1f))
    shows.chunked(3).forEach { row ->
        Row(
            Modifier.fillMaxWidth().padding(bottom = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            row.forEach { show ->
                Column(Modifier.weight(1f)) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .aspectRatio(2f / 3f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color.White.copy(alpha = 0.10f)),
                    ) {
                        AsyncImage(
                            model = show.cover,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                    Text(
                        text = show.title,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.7f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
        }
    }
    Spacer(Modifier.weight(1f))
}

@Composable
private fun ColumnScope.Recap(lines: List<Pair<String, String>>) {
    Spacer(Modifier.height(20.dp))
    lines.forEach { (label, value) ->
        Row(
            Modifier.fillMaxWidth().padding(vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(alpha = 0.5f),
                modifier = Modifier.width(96.dp),
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.W700,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
        }
    }
    Spacer(Modifier.weight(1f))
    Text(
        text = "Tap share to send this as a picture.",
        style = MaterialTheme.typography.bodyLarge,
        color = Color.White.copy(alpha = 0.55f),
    )
}

// ── Sharing ─────────────────────────────────────────────────────────────────

/** The picture, then Save and Share. [page] is the card being sent, or null for the whole Replay. */
@Composable
internal fun AnimeShareSheet(
    summary: WatchSummary,
    period: ReplayPeriod,
    page: AnimeStoryPage?,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var picture by remember { mutableStateOf<Bitmap?>(null) }
    var failed by remember { mutableStateOf(false) }
    var saved by remember { mutableStateOf<Boolean?>(null) }

    LaunchedEffect(summary, page) {
        picture = runCatching { renderAnimeReplayPoster(context, summary, period, page) }
            .onFailure { failed = true }
            .getOrNull()
    }

    Column(
        Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp)
            .padding(bottom = 20.dp),
    ) {
        Text(
            text = "Share my Replay",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.W800,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.padding(bottom = 4.dp),
        )
        Text(
            text = "18+ shows are left out of the picture.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(16.dp))
        Box(
            Modifier
                .fillMaxWidth(0.42f)
                .align(Alignment.CenterHorizontally)
                .aspectRatio(9f / 16f)
                .clip(RoundedCornerShape(18.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center,
        ) {
            val image = picture
            when {
                image != null -> Image(
                    bitmap = image.asImageBitmap(),
                    contentDescription = "Your Replay",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxWidth(),
                )
                failed -> Text(
                    text = "Couldn't draw the picture.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                else -> CircularProgressIndicator()
            }
        }
        Spacer(Modifier.height(22.dp))
        // Disabled rather than hidden while the picture is drawn, so nothing jumps.
        val ready = picture != null
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            ShareAction(
                label = when (saved) {
                    true -> "Saved"
                    false -> "Couldn't save"
                    null -> "Save"
                },
                icon = Icons.Rounded.Download,
                accent = false,
                enabled = ready && saved != true,
                modifier = Modifier.weight(1f),
            ) {
                val image = picture ?: return@ShareAction
                val name = "meguanimes-replay-" + periodLabel(period).replace(' ', '-').lowercase(Locale.ROOT)
                scope.launch { saved = saveReplayPicture(context, image, name) }
            }
            ShareAction(
                label = "Share",
                icon = Icons.Rounded.IosShare,
                accent = true,
                enabled = ready,
                modifier = Modifier.weight(1f),
            ) {
                val image = picture ?: return@ShareAction
                scope.launch {
                    val uri = cacheForSharing(context, image, "anime-replay.png") ?: return@launch
                    context.startActivity(Intent.createChooser(sendIntent(uri), "Share your Replay"))
                    onDismiss()
                }
            }
        }
    }
}
