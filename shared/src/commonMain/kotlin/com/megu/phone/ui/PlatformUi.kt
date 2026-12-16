package com.megu.phone.ui

import androidx.compose.runtime.Composable
import com.megu.phone.data.Anime
import com.megu.phone.data.EpisodeMeta

interface PlayerLauncher {
    fun open(animeId: Int, episode: Int, dub: Boolean)
}

@Composable
expect fun rememberPlayerLauncher(): PlayerLauncher

@Composable
expect fun rememberVoiceSearch(onResult: (String) -> Unit): (() -> Unit)?

expect val supportsVoiceSearch: Boolean
expect fun platformCurrentTimeMillis(): Long
expect fun platformCurrentYear(): Int

@Composable
expect fun DiscordScreen(onBack: () -> Unit)

@Composable
expect fun DownloadsScreen(onOpenAnime: (Int) -> Unit)

@Composable
expect fun rememberNotificationAsker(): () -> Unit

@Composable
expect fun EpisodeDownloadButton(
    anime: Anime,
    episode: Int,
    dub: Boolean,
    info: EpisodeMeta?,
    onBeforeStart: () -> Unit
)

@Composable
expect fun isEpisodeDownloaded(animeId: Int, episode: Int, dub: Boolean): Boolean

@Composable
expect fun EpisodeDownloadSheetActions(
    anime: Anime,
    episode: Int,
    dub: Boolean,
    info: EpisodeMeta?,
    onBeforeStart: () -> Unit,
    onDismiss: () -> Unit
)


data class DebugPlayerRequest(val animeId: Int, val episode: Int, val dub: Boolean, val result: String)
