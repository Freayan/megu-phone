package com.megu.phone.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.FloatState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.megu.phone.data.AnimeStoryPage
import com.megu.phone.data.AnimeYearCard
import com.megu.phone.data.AppSettings as MeguSettings
import com.megu.phone.data.ReplayRank
import com.megu.phone.data.ThemeSong
import com.megu.phone.data.WatchSummary
import com.megu.phone.data.busiestDay
import com.megu.phone.data.daysWatched
import com.megu.phone.data.isEmpty
import com.megu.phone.data.monthTotals
import com.megu.phone.data.namedAnime
import com.megu.phone.data.namedCompleted
import com.megu.phone.data.peakHour
import com.megu.phone.data.recapYear
import com.megu.phone.data.storyCover
import com.megu.phone.data.topGenres
import com.megu.phone.data.topStudios
import com.megu.phone.data.watcherName
import com.megu.phone.data.withoutAdult
import com.megu.phone.data.yearCards
import com.music.bitchord.data.settings.AppSettings
import com.music.bitchord.data.stats.ReplayPeriod
import com.music.bitchord.ui.player.MeshGradientBackground
import com.music.bitchord.ui.player.rememberArtworkColors
import com.music.bitchord.ui.replay.BACK_ZONE
import com.music.bitchord.ui.replay.CHROME_HEIGHT
import com.music.bitchord.ui.replay.HeadlineRun
import com.music.bitchord.ui.replay.StoryFrame
import com.music.bitchord.ui.replay.formatDay
import com.music.bitchord.ui.replay.formatHour
import com.music.bitchord.ui.replay.rotated
import com.music.bitchord.ui.replay.year.Burst
import com.music.bitchord.ui.replay.year.CountUp
import com.music.bitchord.ui.replay.year.KineticText
import com.music.bitchord.ui.replay.year.LocalSlideClock
import com.music.bitchord.ui.replay.year.SlideClock
import com.music.bitchord.ui.replay.year.breathe
import com.music.bitchord.ui.replay.year.easeOutCubic
import com.music.bitchord.ui.replay.year.enter
import com.music.bitchord.ui.replay.year.slam
import com.music.bitchord.ui.replay.year.window
import com.music.bitchord.ui.theme.AccentRed
import java.time.LocalDate
import java.time.Month
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale

/*
 * MeguAnimes change: the December year recap, the anime version of the music Replay's year story.
 * Its music is in AnimeYearMusic.kt.
 * It moves with that story's own toolkit (ReplayYearMotion) and is shared through the anime
 * Replay's share sheet. Like everything shareable it leaves 18+ shows out. New file.
 */

private const val CARD_MILLIS = 12_000f

/** The number one is held back this long on its card. */
private const val REVEAL_AT = 3_000L

/** Whether the recap is up. Home's button opens it; MainActivity draws it over everything. */
object AnimeYear {
    var isOpen by mutableStateOf(false)
        private set

    /** Made-up watching from the developer page, to try the recap with; null for the real year. */
    var sample by mutableStateOf<WatchSummary?>(null)
        private set

    fun open(sample: WatchSummary? = null) {
        this.sample = sample
        isOpen = true
    }

    fun close() {
        isOpen = false
        sample = null
    }
}

/** The pill under the MeguAnimes name, there in December when the year has something to tell. */
@Composable
fun AnimeYearButton(modifier: Modifier = Modifier) {
    val year = recapYear(LocalDate.now()) ?: return
    val everything = rememberWatch(ReplayPeriod.THIS_YEAR) ?: return
    val summary = remember(everything) { everything.withoutAdult() }
    if (summary.isEmpty) return
    Box(
        modifier
            .clip(CircleShape)
            .background(AccentRed)
            .clickable { AnimeYear.open() }
            .padding(horizontal = 16.dp, vertical = 9.dp),
    ) {
        Text(
            text = "Your $year anime Replay ›",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.W700,
            color = Color.White,
        )
    }
}

/** The recap and its share sheet, over the whole window. Draws nothing until opened. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AnimeYearOverlay() {
    if (!AnimeYear.isOpen) return
    val real = rememberWatch(ReplayPeriod.THIS_YEAR)
    val everything = AnimeYear.sample ?: real
    val summary = remember(everything) { everything?.withoutAdult() } ?: return
    if (summary.isEmpty) {
        LaunchedEffect(Unit) { AnimeYear.close() }
        return
    }
    // The picture whose share button was pressed, while its sheet is up.
    var sharing by rememberSaveable { mutableStateOf<AnimeStoryPage?>(null) }
    BackHandler(enabled = sharing == null) { AnimeYear.close() }
    YearStories(
        summary = summary,
        paused = sharing != null,
        onShare = { sharing = it },
        onClose = { AnimeYear.close() },
    )
    if (sharing != null) {
        ModalBottomSheet(
            onDismissRequest = { sharing = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.background,
        ) {
            AnimeShareSheet(summary, ReplayPeriod.THIS_YEAR, sharing) { sharing = null }
        }
    }
}

@Composable
private fun YearStories(
    summary: WatchSummary,
    paused: Boolean,
    onShare: (AnimeStoryPage) -> Unit,
    onClose: () -> Unit,
) {
    val cards = remember(summary) { summary.yearCards() }
    var at by rememberSaveable { mutableIntStateOf(0) }
    val index = at.coerceIn(0, cards.lastIndex)
    val card = cards[index]
    var held by remember { mutableStateOf(false) }
    // How far into the card we are, in ms. Every movement on a card is read from this one number.
    val elapsed = remember(index) { mutableFloatStateOf(0f) }

    LaunchedEffect(index, held, paused) {
        if (held || paused) return@LaunchedEffect
        var last = withFrameMillis { it }
        while (elapsed.floatValue < CARD_MILLIS) {
            val now = withFrameMillis { it }
            // Capped, so coming back from another app does not skip to the end.
            elapsed.floatValue = (elapsed.floatValue + (now - last).coerceAtMost(64L)).coerceAtMost(CARD_MILLIS)
            last = now
        }
        if (index == cards.lastIndex) onClose() else at = index + 1
    }

    val reduceMotion by AppSettings.reduceAnimation.collectAsStateWithLifecycle()
    val clock = remember(elapsed, reduceMotion) { SlideClock({ elapsed.floatValue }, reduceMotion) }
    // The music waits on the reveal card until the number one is on screen.
    val revealed by remember(elapsed, reduceMotion) {
        derivedStateOf { reduceMotion || elapsed.floatValue >= REVEAL_AT }
    }
    val muted = MeguSettings.recapMuted
    val song = yearMusic(summary, cards, index, revealed, holding = held || paused, muted = muted)
    val palette = rememberArtworkColors(summary.storyCover(card.share)).rotated(card.ordinal * 33f)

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
                    .pointerInput(index, cards) {
                        detectTapGestures(
                            onPress = {
                                held = true
                                tryAwaitRelease()
                                held = false
                            },
                            // Empty on purpose: without it a long hold also counts as a tap.
                            onLongPress = {},
                            onTap = { offset ->
                                when {
                                    offset.x < size.width * BACK_ZONE -> {
                                        elapsed.floatValue = 0f
                                        at = (index - 1).coerceAtLeast(0)
                                    }
                                    index == cards.lastIndex -> onClose()
                                    else -> at = index + 1
                                }
                            },
                        )
                    },
            ) {
                MeshGradientBackground(palette = palette, trackKey = card.name, animated = false)
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                0.0f to Color.Black.copy(alpha = 0.45f),
                                0.35f to Color.Black.copy(alpha = 0.10f),
                                1.0f to Color.Black.copy(alpha = 0.40f),
                            ),
                        ),
                )
                // Keyed, so each card's animations start from nothing.
                key(card) {
                    CompositionLocalProvider(LocalSlideClock provides clock) {
                        YearCard(card, summary, song, muted, onShare)
                    }
                }
                YearTop(cards.size, index, elapsed, onClose)
            }
        }
    }
}

/** Apart from the cards, so that only this is composed again as the bar fills. */
@Composable
private fun YearTop(count: Int, current: Int, elapsed: FloatState, onClose: () -> Unit) {
    StoryTop(
        title = "Replay · ${LocalDate.now().year}",
        count = count,
        current = current,
        progress = elapsed.floatValue / CARD_MILLIS,
        onClose = onClose,
    )
}

@Composable
private fun YearCard(
    card: AnimeYearCard,
    summary: WatchSummary,
    song: ThemeSong?,
    muted: Boolean,
    onShare: (AnimeStoryPage) -> Unit,
) {
    Column(
        Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp)
            .padding(top = CHROME_HEIGHT, bottom = 18.dp),
    ) {
        Column(Modifier.weight(1f).fillMaxWidth()) {
            when (card) {
                AnimeYearCard.OPENER -> Opener(summary)
                AnimeYearCard.TIME -> Time(summary)
                AnimeYearCard.BUSIEST_DAY -> BusiestDay(summary)
                AnimeYearCard.CLOCK -> Clock(summary)
                AnimeYearCard.GENRES -> Ranking("Your genre of the year:", summary.topGenres())
                AnimeYearCard.STUDIOS -> Ranking("Your studio of the year:", summary.topStudios())
                AnimeYearCard.REVEAL -> Reveal(summary)
                AnimeYearCard.TOP_ANIME -> TopFive(summary)
                AnimeYearCard.MONTHS -> Months(summary)
                AnimeYearCard.COMPLETED -> Completed(summary)
                AnimeYearCard.SUMMARY -> Summary(summary)
            }
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f).padding(end = 10.dp)) {
                if (song != null) SongPill(song)
            }
            RoundButton(
                icon = if (muted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                label = if (muted) "Turn music on" else "Turn music off",
            ) { MeguSettings.changeRecapMuted(!muted) }
            Spacer(Modifier.width(10.dp))
            RoundButton(Icons.Rounded.IosShare, "Share this card") { onShare(card.share) }
        }
    }
}

@Composable
private fun RoundButton(icon: ImageVector, label: String, onClick: () -> Unit) {
    Box(
        Modifier
            .size(44.dp)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.18f))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(imageVector = icon, contentDescription = label, tint = Color.White, modifier = Modifier.size(20.dp))
    }
}

/** The name of the opening being heard. */
@Composable
private fun SongPill(song: ThemeSong) {
    Row(
        Modifier
            .clip(CircleShape)
            .background(Color.Black.copy(alpha = 0.35f))
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(8.dp))
        Text(
            text = if (song.artist.isEmpty()) song.title else "${song.title} · ${song.artist}",
            style = MaterialTheme.typography.labelMedium,
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** The sentence at the top of a card: a plain lead-in, then the answer set heavy. */
@Composable
private fun Title(lead: String, answer: String = "") {
    KineticText(
        runs = listOf(HeadlineRun(lead, false), HeadlineRun(answer, true)),
        start = 100,
        style = MaterialTheme.typography.headlineMedium,
    )
}

@Composable
private fun Note(text: String, start: Long) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyLarge,
        color = Color.White.copy(alpha = 0.7f),
        modifier = Modifier.enter(LocalSlideClock.current, start = start),
    )
}

@Composable
private fun ColumnScope.Opener(summary: WatchSummary) {
    val context = LocalContext.current
    val clock = LocalSlideClock.current
    Text(
        text = LocalDate.now().year.toString(),
        fontSize = 92.sp,
        fontWeight = FontWeight.W900,
        color = Color.White,
        modifier = Modifier.slam(clock, start = 200),
    )
    Title("Your year in ", "anime.")
    Spacer(Modifier.height(18.dp))
    val covers = summary.namedAnime().mapNotNull { show -> show.cover?.takeIf { it.isNotEmpty() } }.take(8)
    covers.chunked(4).forEachIndexed { row, line ->
        Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            line.forEachIndexed { column, cover ->
                AsyncImage(
                    model = cover,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .weight(1f)
                        .aspectRatio(2f / 3f)
                        .enter(clock, start = 1_100L + (row * 4 + column) * 120L, fromScale = 0.6f)
                        .clip(RoundedCornerShape(8.dp)),
                )
            }
            repeat(4 - line.size) { Spacer(Modifier.weight(1f)) }
        }
    }
    Spacer(Modifier.weight(1f))
    // Watching has only been counted since this was added, so the card says from when.
    summary.days.keys.minOrNull()?.let {
        Note("Counted on this phone since ${formatDay(context, it.toString())}.", 2_400)
    }
}

@Composable
private fun ColumnScope.Time(summary: WatchSummary) {
    Title("This year you watched anime for")
    Spacer(Modifier.height(24.dp))
    val minutes = (summary.totalMs + 30_000) / 60_000
    CountUp(
        target = minutes,
        start = 600,
        duration = 2_200,
        style = MaterialTheme.typography.displayLarge.copy(fontSize = 76.sp, fontWeight = FontWeight.W900),
    ) { String.format(Locale.getDefault(), "%,d", it) }
    Note(if (minutes == 1L) "minute" else "minutes", 700)
    Spacer(Modifier.height(20.dp))
    Note(
        "${countOf(summary.episodes, "episode")} finished, over ${countOf(summary.daysWatched, "day")}.",
        3_000,
    )
    Burst(at = 2_800, colors = listOf(AccentRed, Color.White, Color(0xFFFFC53D)), modifier = Modifier.fillMaxWidth().weight(1f))
}

@Composable
private fun ColumnScope.BusiestDay(summary: WatchSummary) {
    val context = LocalContext.current
    val (day, ms) = summary.busiestDay ?: return
    Title("Your biggest day was ", formatDay(context, day.toString()))
    Spacer(Modifier.height(12.dp))
    Note("${watchTime(context, ms)} of anime in one day.", 900)
    Spacer(Modifier.height(28.dp))
    // The year, a row to a month and a square to a day.
    val most = ms.coerceAtLeast(1L)
    Canvas(
        Modifier
            .fillMaxWidth()
            .aspectRatio(31f / 12f)
            .enter(LocalSlideClock.current, start = 1_200),
    ) {
        val cell = size.width / 31f
        for (month in 1..12) {
            for (date in 1..YearMonth.of(day.year, month).lengthOfMonth()) {
                val here = LocalDate.of(day.year, month, date)
                val watched = summary.days[here]?.ms ?: 0L
                drawRoundRect(
                    color = when {
                        here == day -> AccentRed
                        watched > 0L -> Color.White.copy(alpha = 0.35f + 0.55f * watched / most)
                        else -> Color.White.copy(alpha = 0.10f)
                    },
                    topLeft = Offset((date - 1) * cell, (month - 1) * cell),
                    size = Size(cell * 0.82f, cell * 0.82f),
                    cornerRadius = CornerRadius(cell * 0.2f),
                )
            }
        }
    }
    Spacer(Modifier.height(10.dp))
    Note("Each row is a month, January at the top.", 1_600)
}

@Composable
private fun ColumnScope.Clock(summary: WatchSummary) {
    val context = LocalContext.current
    val clock = LocalSlideClock.current
    val peak = summary.peakHour ?: return
    val hours = remember(summary) { summary.hours }
    Title("You watch the most around ", formatHour(context, peak))
    Spacer(Modifier.height(12.dp))
    Note("That makes you ${watcherName(peak)}.", 1_600)
    Spacer(Modifier.weight(1f))
    val most = hours.maxOrNull()?.coerceAtLeast(1L) ?: 1L
    Canvas(Modifier.fillMaxWidth().height(190.dp)) {
        val slot = size.width / 24f
        val grown = if (clock.reduceMotion) 1f else easeOutCubic(window(clock.elapsed(), 600, 900))
        for (hour in 0 until 24) {
            val tall = (size.height * grown * hours[hour] / most).coerceAtLeast(3.dp.toPx())
            drawRoundRect(
                color = if (hour == peak) AccentRed else Color.White.copy(alpha = 0.5f),
                topLeft = Offset(hour * slot, size.height - tall),
                size = Size(slot * 0.7f, tall),
                cornerRadius = CornerRadius(slot * 0.25f),
            )
        }
    }
    Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        listOf(0, 6, 12, 18, 23).forEach { hour ->
            Text(
                text = formatHour(context, hour),
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.5f),
            )
        }
    }
    Spacer(Modifier.weight(1f))
}

/** Genres or studios: the first named at the top, then up to five against each other. */
@Composable
private fun ColumnScope.Ranking(lead: String, ranks: List<ReplayRank>) {
    val context = LocalContext.current
    val clock = LocalSlideClock.current
    val first = ranks.firstOrNull() ?: return
    Title("$lead ", first.name)
    Spacer(Modifier.height(28.dp))
    ranks.take(5).forEachIndexed { index, rank ->
        Column(Modifier.fillMaxWidth().padding(bottom = 18.dp).enter(clock, start = 900L + index * 220L)) {
            Row(Modifier.fillMaxWidth()) {
                Text(
                    text = rank.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.W700,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = watchTime(context, rank.ms),
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White.copy(alpha = 0.6f),
                )
            }
            Spacer(Modifier.height(6.dp))
            Box(
                Modifier
                    .fillMaxWidth((rank.ms.toFloat() / first.ms).coerceIn(0.04f, 1f))
                    .height(8.dp)
                    .clip(CircleShape)
                    .background(if (index == 0) AccentRed else Color.White.copy(alpha = 0.55f)),
            )
        }
    }
}

/** A count of three, then the show watched the most. */
@Composable
private fun ColumnScope.Reveal(summary: WatchSummary) {
    val context = LocalContext.current
    val clock = LocalSlideClock.current
    val top = summary.namedAnime().firstOrNull() ?: return
    Title("And your anime of the year is…")
    val revealed by remember(clock) { derivedStateOf { clock.reduceMotion || clock.elapsed() >= REVEAL_AT } }
    val counting by remember(clock) { derivedStateOf { (3 - (clock.elapsed() / 1_000f).toInt()).coerceIn(1, 3) } }
    Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
        if (!revealed) {
            Text(
                text = counting.toString(),
                fontSize = 140.sp,
                fontWeight = FontWeight.W900,
                color = Color.White,
            )
        } else {
            val from = if (clock.reduceMotion) 0L else REVEAL_AT
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.slam(clock, start = from).breathe(clock, start = from + 600)) {
                    StoryPoster(top.cover, top.title, 170, 250)
                }
                Spacer(Modifier.height(18.dp))
                Text(
                    text = top.title,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.W800,
                    color = Color.White,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.enter(clock, start = from + 400),
                )
                Spacer(Modifier.height(6.dp))
                Note("${watchTime(context, top.totalMs)} together.", from + 700)
            }
            Burst(at = from + 200, colors = listOf(AccentRed, Color.White, Color(0xFFFFC53D)), modifier = Modifier.fillMaxSize())
        }
    }
}

@Composable
private fun ColumnScope.TopFive(summary: WatchSummary) {
    val context = LocalContext.current
    val clock = LocalSlideClock.current
    val shows = summary.namedAnime().take(5)
    Title("The shows that made ", "your year")
    Spacer(Modifier.height(24.dp))
    shows.forEachIndexed { index, show ->
        Box(Modifier.enter(clock, start = 700L + index * 260L, fromX = 60.dp)) {
            CardRow(index + 1, show.title, watchTime(context, show.totalMs)) {
                StoryPoster(show.cover, show.title, 44, 66)
                Spacer(Modifier.width(12.dp))
            }
        }
        Spacer(Modifier.height(6.dp))
    }
}

@Composable
private fun ColumnScope.Months(summary: WatchSummary) {
    val context = LocalContext.current
    val clock = LocalSlideClock.current
    val months = remember(summary) { summary.monthTotals }
    val best = months.indices.maxByOrNull { months[it] } ?: return
    val most = months[best].coerceAtLeast(1L)
    Title("Your biggest month was ", Month.of(best + 1).getDisplayName(TextStyle.FULL, Locale.ENGLISH))
    Spacer(Modifier.height(12.dp))
    Note("${watchTime(context, months[best])} of anime.", 1_200)
    Spacer(Modifier.weight(1f))
    Canvas(Modifier.fillMaxWidth().height(200.dp)) {
        val slot = size.width / 12f
        val grown = if (clock.reduceMotion) 1f else easeOutCubic(window(clock.elapsed(), 600, 900))
        for (month in 0 until 12) {
            val tall = (size.height * grown * months[month] / most).coerceAtLeast(3.dp.toPx())
            drawRoundRect(
                color = if (month == best) AccentRed else Color.White.copy(alpha = 0.5f),
                topLeft = Offset(month * slot, size.height - tall),
                size = Size(slot * 0.7f, tall),
                cornerRadius = CornerRadius(slot * 0.2f),
            )
        }
    }
    Row(Modifier.fillMaxWidth().padding(top = 6.dp)) {
        Month.values().forEach { month ->
            Text(
                text = month.getDisplayName(TextStyle.NARROW, Locale.ENGLISH),
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.5f),
                modifier = Modifier.weight(1f),
            )
        }
    }
    Spacer(Modifier.weight(1f))
}

@Composable
private fun ColumnScope.Completed(summary: WatchSummary) {
    val clock = LocalSlideClock.current
    val shows = summary.namedCompleted()
    Title("You finished ", "${countOf(shows.size, "show")}.")
    Spacer(Modifier.height(24.dp))
    shows.take(6).chunked(3).forEachIndexed { row, line ->
        Row(Modifier.fillMaxWidth().padding(bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            line.forEachIndexed { column, show ->
                Box(Modifier.slam(clock, start = 800L + (row * 3 + column) * 250L)) {
                    StoryPoster(show.cover, show.title, 88, 130)
                }
            }
        }
    }
    if (shows.size > 6) Note("…and ${shows.size - 6} more.", 2_600)
}

@Composable
private fun ColumnScope.Summary(summary: WatchSummary) {
    val context = LocalContext.current
    val clock = LocalSlideClock.current
    Title("That was your ", "${LocalDate.now().year}.")
    Spacer(Modifier.height(24.dp))
    recapLines(context, summary).forEachIndexed { index, (label, answer) ->
        Column(Modifier.fillMaxWidth().padding(bottom = 14.dp).enter(clock, start = 700L + index * 200L)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = Color.White.copy(alpha = 0.55f),
            )
            Text(
                text = answer,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.W800,
                color = Color.White,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
    Spacer(Modifier.weight(1f))
    Note("See you next December.", 2_200)
}
