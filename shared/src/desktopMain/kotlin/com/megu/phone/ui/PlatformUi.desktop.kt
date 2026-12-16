package com.megu.phone.ui

import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.unit.dp
import com.megu.phone.data.Anime
import com.megu.phone.data.EpisodeMeta
import java.util.Calendar

actual val supportsVoiceSearch: Boolean = false
actual fun platformCurrentTimeMillis(): Long = System.currentTimeMillis()
actual fun platformCurrentYear(): Int = Calendar.getInstance().get(Calendar.YEAR)

@Composable
actual fun rememberPlayerLauncher(): PlayerLauncher = LocalPlayerLauncher.current

@Composable
actual fun rememberVoiceSearch(onResult: (String) -> Unit): (() -> Unit)? = null

@Composable
actual fun DiscordScreen(onBack: () -> Unit) = DesktopUnsupportedScreen("Discord")

@Composable
actual fun DownloadsScreen(onOpenAnime: (Int) -> Unit) = DesktopUnsupportedScreen("Downloads")

@Composable
actual fun rememberNotificationAsker(): () -> Unit = {}

@Composable
actual fun EpisodeDownloadButton(anime: Anime, episode: Int, dub: Boolean, info: EpisodeMeta?, onBeforeStart: () -> Unit) {
    TextButton(onClick = {}) { Text("Downloads unavailable") }
}

@Composable
actual fun isEpisodeDownloaded(animeId: Int, episode: Int, dub: Boolean): Boolean = false

@Composable
actual fun EpisodeDownloadSheetActions(anime: Anime, episode: Int, dub: Boolean, info: EpisodeMeta?, onBeforeStart: () -> Unit, onDismiss: () -> Unit) {
    Text("Downloads are not supported on desktop yet.", modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp))
}

@Composable
private fun DesktopUnsupportedScreen(feature: String) {
    Column(Modifier.fillMaxWidth().padding(32.dp)) {
        Text("$feature are not supported on desktop yet.")
    }
}
