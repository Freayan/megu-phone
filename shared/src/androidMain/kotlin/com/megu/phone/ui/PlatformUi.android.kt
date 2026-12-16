package com.megu.phone.ui

import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.megu.phone.data.Anime
import com.megu.phone.data.EpisodeMeta
import com.megu.phone.data.Downloads
import com.megu.phone.data.DlState
import com.megu.phone.player.PlayerActivity
import com.megu.phone.R
import androidx.compose.material3.Icon
import androidx.compose.ui.res.painterResource
import java.util.Calendar

actual val supportsVoiceSearch: Boolean = true
actual fun platformCurrentTimeMillis(): Long = System.currentTimeMillis()
actual fun platformCurrentYear(): Int = Calendar.getInstance().get(Calendar.YEAR)

@Composable
actual fun rememberPlayerLauncher(): PlayerLauncher {
    val context = LocalContext.current
    return remember(context) {
        object : PlayerLauncher {
            override fun open(animeId: Int, episode: Int, dub: Boolean) {
                PlayerActivity.start(context, animeId, episode, dub)
            }
        }
    }
}

@Composable
actual fun rememberVoiceSearch(onResult: (String) -> Unit): (() -> Unit)? {
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()?.trim()
                ?.takeIf(String::isNotEmpty)?.let(onResult)
        }
    }
    return remember(launcher, context) {
        {
            try {
                launcher.launch(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    putExtra(RecognizerIntent.EXTRA_PROMPT, "Say an anime title")
                })
            } catch (e: Exception) {
                Toast.makeText(context, "Voice search isn't available on this phone.", Toast.LENGTH_LONG).show()
            }
        }
    }
}

@Composable
actual fun isEpisodeDownloaded(animeId: Int, episode: Int, dub: Boolean): Boolean {
    val version = Downloads.version
    return remember(version, animeId, episode, dub) {
        Downloads.item(animeId, episode, dub)?.state == DlState.Completed
    }
}

@Composable
actual fun EpisodeDownloadSheetActions(
    anime: Anime,
    episode: Int,
    dub: Boolean,
    info: EpisodeMeta?,
    onBeforeStart: () -> Unit,
    onDismiss: () -> Unit
) {
    val item = remember(Downloads.version, anime.id, episode, dub) {
        Downloads.item(anime.id, episode, dub)
    }
    if (item == null) {
        SheetAction(
            label = "Download episode $episode",
            leading = { Icon(painterResource(R.drawable.ic_download), contentDescription = null) },
            onClick = {
                onDismiss()
                onBeforeStart()
                Downloads.start(anime, episode, dub, info)
            }
        )
    } else if (item.state == DlState.Completed) {
        SheetAction(
            label = "Delete download",
            color = androidx.compose.material3.MaterialTheme.colorScheme.error,
            leading = { Icon(painterResource(R.drawable.ic_download_done), contentDescription = null) },
            onClick = { onDismiss(); Downloads.remove(item.key) }
        )
    }
}
