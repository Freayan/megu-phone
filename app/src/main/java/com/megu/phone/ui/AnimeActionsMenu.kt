package com.megu.phone.ui

import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.megu.phone.data.Anime
import com.megu.phone.data.AppSettings
import com.megu.phone.data.DlState
import com.megu.phone.data.Downloads
import com.megu.phone.data.EpisodeMeta
import com.megu.phone.data.ListStatus
import com.megu.phone.data.MyList
import com.megu.phone.data.Progress
import com.megu.phone.data.Repo
import com.megu.phone.data.episodeList
import com.megu.phone.player.PlayerActivity
import com.music.bitchord.ui.components.ActionRow
import com.music.bitchord.ui.components.ActionRowStyle
import com.music.bitchord.ui.components.HeldContextMenu
import com.music.bitchord.ui.components.HeldItem
import com.music.bitchord.ui.components.IosMenuRow
import com.music.bitchord.ui.components.LocalActionRowStyle
import com.music.bitchord.ui.components.LongPressOrigin
import com.music.bitchord.ui.icons.SfIcons
import dev.chrisbanes.haze.HazeState
import kotlinx.coroutines.CancellationException

/*
 * MeguAnimes change: what holding an anime does. The card lifts off the page and a menu hangs
 * under it, using the same HeldContextMenu as holding an album or a song. New file.
 */

/** The show a held card stands for. */
data class AnimeMenuTarget(val id: Int, val title: String, val cover: String?)

/**
 * The one anime hold menu. Any page asks for it with [open]; [AnimeMenuHost] draws it over the
 * window. The card that was held must use `longPressMenuClickable`, which is what remembers
 * where it was.
 */
object AnimeMenu {
    var target by mutableStateOf<AnimeMenuTarget?>(null)
        private set

    /** Kept after [close], so the menu can animate back to where it came from. */
    var held by mutableStateOf<HeldItem?>(null)
        private set

    fun open(id: Int, title: String, cover: String?) {
        held = LongPressOrigin.consume() ?: return
        target = AnimeMenuTarget(id, title, cover)
    }

    fun close() {
        target = null
    }
}

@Composable
fun AnimeMenuHost(hazeState: HazeState, onOpenAnime: (id: Int, title: String) -> Unit) {
    // Held here, not in the menu, which is gone once a row has been tapped.
    val askNotifications = rememberNotificationAsker()
    val open: (AnimeMenuTarget) -> Unit = { show ->
        AnimeMenu.close()
        onOpenAnime(show.id, show.title)
    }
    // Not carried across a rebuilt window, where the card it was lifted from is somewhere else.
    DisposableEffect(Unit) { onDispose { AnimeMenu.close() } }
    HeldContextMenu(
        item = AnimeMenu.target,
        held = AnimeMenu.held,
        hazeState = hazeState,
        onDismiss = { AnimeMenu.close() },
        onPreviewClick = open,
    ) { show ->
        AnimeActions(show, onOpen = { open(show) }, askNotifications = askNotifications)
    }
}

@Composable
private fun AnimeActions(show: AnimeMenuTarget, onOpen: () -> Unit, askNotifications: () -> Unit) {
    val context = LocalContext.current

    // Looked up as the menu opens. The rows that need it are greyed out until it arrives.
    val anime by produceState<Anime?>(null, show.id) {
        value = try {
            Repo.details(show.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            null
        }
    }
    val episodeInfo by produceState<Map<Int, EpisodeMeta>>(emptyMap(), show.id) {
        value = Repo.episodeMeta(show.id)
    }

    val progressVersion = Progress.version
    val watching = remember(progressVersion, show.id) {
        Progress.continueWatching().firstOrNull { it.animeId == show.id }
    }
    // Only a new start in Dub needs to know which episodes are dubbed.
    val wantsDub = watching == null && AppSettings.defaultDub
    val dubStart by produceState<Pair<Boolean, Int?>?>(null, show.id, wantsDub, anime) {
        val loaded = anime ?: return@produceState
        val lang = if (wantsDub) Repo.langInfo(show.id) else null
        val dub = wantsDub && lang?.hasDub == true
        value = dub to episodeList(loaded, lang, dub).firstOrNull()
    }

    val aired = anime?.status != "NOT_YET_RELEASED"
    val episode = watching?.episode ?: dubStart?.second?.takeIf { aired }
    val dub = watching?.dub ?: (dubStart?.first == true)

    val listVersion = MyList.version
    val status = remember(listVersion, show.id) { MyList.statusOf(show.id) }
    var choosing by remember(show.id) { mutableStateOf(false) }
    var removing by remember(show.id) { mutableStateOf(false) }

    val downloadsVersion = Downloads.version
    val download = remember(downloadsVersion, show.id, episode, dub) {
        episode?.let { Downloads.item(show.id, it, dub) }
    }

    CompositionLocalProvider(LocalActionRowStyle provides ActionRowStyle.Menu) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
            ActionRow(
                icon = SfIcons.Play,
                label = when {
                    watching != null -> "Resume episode ${watching.episode}"
                    episode != null -> "Play episode $episode"
                    !aired -> "Not aired yet"
                    dubStart != null -> "No episodes yet"
                    else -> "Play"
                },
                enabled = episode != null,
            ) {
                val number = episode ?: return@ActionRow
                AnimeMenu.close()
                PlayerActivity.start(context, show.id, number, dub)
            }

            ActionRow(
                icon = SfIcons.AddToPlaylist,
                label = if (status == null) "Add to My List" else "My List",
                value = status?.let { ListStatus.label(it) },
                // Adding needs the show's details; changing what is already there does not.
                enabled = status != null || anime != null,
            ) {
                if (status != null) {
                    choosing = !choosing
                } else {
                    anime?.let { MyList.add(it) }
                }
            }
            if (choosing && status != null) {
                ListStatus.all.forEach { option ->
                    // Ticked for the status it has now.
                    IosMenuRow(
                        label = ListStatus.label(option),
                        icon = if (option == status) SfIcons.Check else null,
                        onClick = {
                            MyList.setStatus(show.id, option)
                            choosing = false
                        },
                    )
                }
                ActionRow(icon = SfIcons.Trash, label = "Remove from My List") {
                    MyList.remove(show.id)
                    choosing = false
                }
            }

            ActionRow(
                icon = SfIcons.Download,
                label = if (episode == null) "Download episode" else "Download episode $episode",
                value = when (download?.state) {
                    null -> null
                    DlState.Completed -> "Downloaded"
                    DlState.Failed -> "Retry"
                    else -> "In Downloads"
                },
                enabled = episode != null && anime != null &&
                    (download == null || download.state == DlState.Failed),
            ) {
                val loaded = anime ?: return@ActionRow
                val number = episode ?: return@ActionRow
                askNotifications()
                Downloads.start(loaded, number, dub, episodeInfo[number])
                Toast.makeText(context, "Downloading episode $number", Toast.LENGTH_SHORT).show()
                AnimeMenu.close()
            }

            ActionRow(icon = SfIcons.Open, label = "Open anime", onClick = onOpen)

            ActionRow(icon = SfIcons.Share, label = "Share") {
                val send = Intent(Intent.ACTION_SEND)
                    .setType("text/plain")
                    .putExtra(Intent.EXTRA_TEXT, "${show.title}\nhttps://anilist.co/anime/${show.id}")
                context.startActivity(Intent.createChooser(send, "Share anime"))
                AnimeMenu.close()
            }

            if (watching != null) {
                // Two taps: it also takes the show out of the history on meguanime.com.
                ActionRow(
                    icon = SfIcons.Trash,
                    label = if (removing) "Tap again to remove" else "Remove from Continue watching",
                ) {
                    if (removing) {
                        Progress.removeEntry(show.id)
                        AnimeMenu.close()
                    } else {
                        removing = true
                    }
                }
            }
        }
    }
}
