package com.megu.phone.ui

import android.widget.Toast
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import com.megu.phone.data.Anime
import com.megu.phone.data.AppSettings
import com.megu.phone.data.Repo
import com.megu.phone.data.SAMPLE_IDS
import com.megu.phone.data.ThemeSong
import com.megu.phone.data.ThemeSongs
import com.megu.phone.data.WatchStats
import com.megu.phone.data.WatchSummary
import com.megu.phone.data.namedAnime
import com.megu.phone.data.sampleYear
import com.megu.phone.data.withoutAdult
import com.music.bitchord.ui.components.IosSwitch
import com.music.bitchord.ui.screens.DestructiveRow
import com.music.bitchord.ui.screens.RowDivider
import com.music.bitchord.ui.screens.SettingsGroup
import com.music.bitchord.ui.screens.SettingsRow
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.time.LocalDate

/*
 * MeguAnimes change: the hidden developer settings, found by tapping the version at the bottom of
 * Settings seven times. Tools to try things out with, and the switches that are not for everyone.
 * New file.
 */

/** One show in the song check: its name, and what was found for it. */
private class Checked(val id: Int, val show: String, val song: ThemeSong?)

private suspend fun sampleDetails(): Map<Int, Anime> = try {
    Repo.byIds(SAMPLE_IDS).associateBy { it.id }
} catch (e: CancellationException) {
    throw e
} catch (e: Exception) {
    emptyMap() // The sample has names of its own; only the covers are missed.
}

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
fun MeguDeveloperPage(
    contentPadding: PaddingValues,
    /** Leaves this page, after the developer settings are hidden again. */
    onHide: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var opening by remember { mutableStateOf(false) }
    var checking by remember { mutableStateOf<String?>(null) }
    var checked by remember { mutableStateOf<List<Checked>>(emptyList()) }
    var problem by remember { mutableStateOf<String?>(null) }
    var playing by remember { mutableStateOf<String?>(null) }

    val player = remember { ExoPlayer.Builder(context.applicationContext).build() }
    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onPlayerError(error: PlaybackException) {
                val cause = error.cause?.message ?: error.message
                problem = "Could not play: ${error.errorCodeName}. $cause"
                playing = null
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_ENDED) playing = null
            }
        }
        player.addListener(listener)
        onDispose {
            player.removeListener(listener)
            player.release()
        }
    }

    fun say(text: String) = Toast.makeText(context, text, Toast.LENGTH_SHORT).show()

    fun preview(sample: Boolean) {
        if (opening) return
        opening = true
        player.stop()
        playing = null
        scope.launch {
            try {
                if (sample) {
                    AnimeYear.open(sampleYear(LocalDate.now().year, sampleDetails()))
                } else if (WatchStats.thisYear().withoutAdult().totalMs <= 0L) {
                    say("Nothing watched this year yet. Use the sample year.")
                } else {
                    AnimeYear.open()
                }
            } finally {
                opening = false
            }
        }
    }

    fun check(sample: Boolean) {
        if (checking != null) return
        checking = if (sample) "sample" else "mine"
        player.stop()
        playing = null
        problem = null
        checked = emptyList()
        scope.launch {
            try {
                val summary: WatchSummary =
                    if (sample) sampleYear(LocalDate.now().year) else WatchStats.thisYear().withoutAdult()
                val shows = summary.namedAnime().take(5)
                if (shows.isEmpty()) {
                    problem = "Nothing watched this year yet. Check the sample shows instead."
                    return@launch
                }
                val songs = ThemeSongs.find(context, shows.map { it.id })
                checked = shows.map { Checked(it.id, it.title, songs[it.id]) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                problem = "Lookup failed: ${e.message ?: e.javaClass.simpleName}"
            } finally {
                checking = null
            }
        }
    }

    fun toggle(song: ThemeSong) {
        if (playing == song.url) {
            player.stop()
            playing = null
            return
        }
        problem = null
        player.setMediaSource(themeSource(song))
        player.prepare()
        player.play()
        playing = song.url
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(contentPadding),
    ) {
        SettingsGroup(
            header = "December recap",
            footer = "Opens the recap now, whatever the month. The sample year is made up and is not saved.",
        ) {
            SettingsRow(
                title = "Preview with your watching",
                onClick = { preview(sample = false) },
            )
            RowDivider()
            SettingsRow(
                title = "Preview with a sample year",
                subtitle = if (opening) "Opening…" else null,
                onClick = { preview(sample = true) },
            )
        }

        SettingsGroup(
            header = "Opening songs",
            footer = "Looks up your top five on AnimeThemes. Tap a song to play or stop it.",
        ) {
            SettingsRow(
                title = "Check your shows",
                subtitle = if (checking == "mine") "Asking…" else null,
                onClick = { check(sample = false) },
            )
            RowDivider()
            SettingsRow(
                title = "Check the sample shows",
                subtitle = if (checking == "sample") "Asking…" else null,
                onClick = { check(sample = true) },
            )
            checked.forEach { row ->
                RowDivider()
                val song = row.song
                SettingsRow(
                    title = row.show,
                    subtitle = when {
                        song == null -> "No opening found"
                        song.artist.isEmpty() -> song.title
                        else -> "${song.title} · ${song.artist}"
                    },
                    value = if (song == null) null else if (playing == song.url) "Stop" else "Play",
                    onClick = song?.let { { toggle(it) } },
                )
            }
            RowDivider()
            SettingsRow(
                title = "Forget saved songs",
                onClick = {
                    ThemeSongs.forget(context)
                    player.stop()
                    playing = null
                    checked = emptyList()
                    say("Saved songs forgotten")
                },
            )
        }
        problem?.let { message ->
            SettingsGroup(header = "Problem") {
                SettingsRow(title = "What went wrong", subtitle = message)
            }
        }

        SettingsGroup(
            header = "Site",
            footer = "Also sends the website's own headers to meguanime.com, which the site owner agreed to. Turn it off if videos or lists stop loading.",
        ) {
            SettingsRow(
                title = "Site compatibility mode",
                trailing = {
                    IosSwitch(
                        checked = AppSettings.siteCompat,
                        onCheckedChange = { AppSettings.changeSiteCompat(it) },
                    )
                },
                onClick = { AppSettings.changeSiteCompat(!AppSettings.siteCompat) },
            )
        }

        SettingsGroup {
            DestructiveRow(
                label = "Hide developer settings",
                onClick = {
                    AppSettings.changeDeveloperUnlocked(false)
                    onHide()
                },
            )
        }
    }
}
