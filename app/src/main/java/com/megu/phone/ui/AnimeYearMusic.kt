package com.megu.phone.ui

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import androidx.annotation.OptIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import com.megu.phone.data.AnimeYearCard
import com.megu.phone.data.ThemeSong
import com.megu.phone.data.ThemeSongs
import com.megu.phone.data.WatchSummary
import com.megu.phone.data.namedAnime
import com.megu.phone.data.yearSoundtrack
import com.music.bitchord.ui.replay.year.YearClipPlayer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay

/*
 * MeguAnimes change: the December recap's music. It plays through the music Replay's own two-deck
 * player (YearClipPlayer), so a change of song crossfades and nothing reaches the queue, the history
 * or the listening Replay. New file.
 */

/** The audio of one opening, asked for under the app's own name. */
@OptIn(UnstableApi::class)
internal fun themeSource(song: ThemeSong) = DefaultMediaSourceFactory(
    DefaultHttpDataSource.Factory()
        .setUserAgent(ThemeSongs.USER_AGENT)
        .setAllowCrossProtocolRedirects(true),
).createMediaSource(MediaItem.fromUri(song.url))

/** Plain values that outlive recompositions without causing any. */
private class Quiet(var count: Int = 0, var sounding: Boolean = false)

/**
 * Plays what belongs to the card on screen and returns it, or null while the card is quiet.
 *
 * [revealed] is whether the reveal card has named its show yet. [holding] is a finger on the card or
 * the share sheet; a short press is let through, so tapping to the next card does not stutter.
 */
@Composable
internal fun yearMusic(
    summary: WatchSummary,
    cards: List<AnimeYearCard>,
    index: Int,
    revealed: Boolean,
    holding: Boolean,
    muted: Boolean,
): ThemeSong? {
    val context = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    val player = remember { YearClipPlayer(context, scope) }
    DisposableEffect(player) { onDispose { player.release() } }

    val top = remember(summary) { summary.namedAnime().take(5).map { it.id } }
    val songs by produceState(emptyMap<Int, ThemeSong>(), top) {
        value = try {
            ThemeSongs.find(context, top)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            emptyMap() // No music, and the recap carries on. The developer page shows why.
        }
    }
    val plan = remember(cards, top, songs) { yearSoundtrack(cards, top, songs.keys) }
    val waiting = cards.getOrNull(index) == AnimeYearCard.REVEAL && !revealed
    val showId = plan.getOrNull(index)
    val song = if (waiting) null else showId?.let { songs[it] }
    // What to have ready: the number one during the count of three, else the next different song.
    val nextId = if (waiting) showId else plan.drop(index + 1).firstOrNull { it != null && it != showId }
    val next = nextId?.let { songs[it] }

    var interrupted by remember { mutableStateOf(false) }
    var away by remember { mutableStateOf(false) }
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) away = true
            if (event == Lifecycle.Event.ON_START) away = false
        }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }

    // Other music is only paused while there is something here to hear.
    val wantsSound = songs.isNotEmpty() && !muted && !away
    DisposableEffect(wantsSound) {
        val manager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build(),
            )
            .setOnAudioFocusChangeListener { change -> interrupted = change < 0 }
            .build()
        interrupted = false
        if (wantsSound) manager.requestAudioFocus(request)
        onDispose { if (wantsSound) manager.abandonAudioFocusRequest(request) }
    }

    LaunchedEffect(muted) { player.muted = muted }
    LaunchedEffect(holding, away, interrupted) {
        if (holding && !away && !interrupted) delay(250)
        player.hold(holding || away || interrupted)
    }

    // Going quiet changes the key of whatever comes after, so a song that is still fading out is
    // never mistaken for one still playing.
    val quiet = remember { Quiet() }
    fun clip(of: ThemeSong) = YearClipPlayer.Clip("${of.url}#${quiet.count}", 0L) { themeSource(of) }
    LaunchedEffect(song, next) {
        if (song == null) {
            if (quiet.sounding) quiet.count++
            quiet.sounding = false
            player.play(null)
        } else {
            quiet.sounding = true
            player.play(clip(song))
        }
        if (next != null && next != song) player.prime(clip(next))
    }
    return song
}
