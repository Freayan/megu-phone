package com.megu.phone.ui

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import com.megu.phone.data.Repo
import com.megu.phone.data.TvResolver
import kotlinx.coroutines.launch

@Composable
fun DesktopPlayerDialogHost(content: @Composable () -> Unit) {
    var request by remember { mutableStateOf<DebugPlayerRequest?>(null) }
    val scope = rememberCoroutineScope()
    val launcher = remember {
        object : PlayerLauncher {
            override fun open(animeId: Int, episode: Int, dub: Boolean) {
                request = DebugPlayerRequest(animeId, episode, dub, "Resolving stream…")
                scope.launch {
                    val value = runCatching {
                        val anime = Repo.details(animeId)
                        TvResolver.resolveAuto(anime, episode, if (dub) "dub" else "sub", null) {}?.source
                            ?: "No stream was resolved"
                    }.getOrElse { "Lookup failed: ${it.message ?: it::class.simpleName}" }
                    request = DebugPlayerRequest(animeId, episode, dub, value)
                }
            }
        }
    }
    androidx.compose.runtime.CompositionLocalProvider(LocalPlayerLauncher provides launcher) {
        content()
        request?.let { current ->
            AlertDialog(
                onDismissRequest = { request = null },
                title = { Text("Desktop player preview") },
                text = { Text("Anime ${current.animeId}, episode ${current.episode}, ${if (current.dub) "dub" else "sub"}\n\n${current.result}") },
                confirmButton = { TextButton(onClick = { request = null }) { Text("Close") } }
            )
        }
    }
}

