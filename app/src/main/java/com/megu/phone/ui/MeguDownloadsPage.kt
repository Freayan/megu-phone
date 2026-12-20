package com.megu.phone.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.megu.phone.data.DlState
import com.megu.phone.data.DownloadItem
import com.megu.phone.data.Downloads
import com.megu.phone.player.PlayerActivity
import com.music.bitchord.ui.components.PAGE_GUTTER
import com.music.bitchord.ui.components.thumbnailBorder
import com.music.bitchord.ui.icons.SfIcons
import com.music.bitchord.ui.screens.SettingsGroup
import com.music.bitchord.ui.screens.SettingsRow
import java.io.File

/*
 * MeguAnimes: the Downloads page ([com.music.bitchord.ui.navigation.AppRoute.MeguDownloads]) and
 * the row that opens it. Built from the same pieces as BitChord's own download page
 * (DownloadManagerPage): a summary line with a thin progress bar and a hairline under it, rows with
 * a small rounded cover, the status in labelMedium, the error in the error colour, and one control
 * at the end of each row. New file; no BitChord file is changed by it.
 */

private val ACTIVE_STATES = setOf(DlState.Preparing, DlState.Queued, DlState.Downloading)

/** Everything saved for offline watching, grouped by show, with how much space it takes. */
@Composable
fun MeguDownloadsPage(
    contentPadding: PaddingValues,
    onOpenAnime: (id: Int, title: String) -> Unit,
) {
    val context = LocalContext.current
    val askNotifications = rememberNotificationAsker()

    // Reading the version redraws this page as downloads progress.
    val version = Downloads.version
    val list = remember(version) { Downloads.items() }
    val used = remember(version) { Downloads.usedBytes() }
    val free = remember(version) { Downloads.freeBytes() }

    var confirmAll by remember { mutableStateOf(false) }
    var confirmOne by remember { mutableStateOf<DownloadItem?>(null) }

    val groups = remember(list) {
        list.groupBy { it.animeId }.values
            .map { group -> group.sortedBy { it.episode } }
            .sortedByDescending { group -> group.maxOf { it.createdAt } }
    }
    val running = list.filter { it.state in ACTIVE_STATES }
    val done = list.count { it.state == DlState.Completed }
    val failed = list.count { it.state == DlState.Failed }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = contentPadding,
    ) {
        item(key = "summary") {
            Column(Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = PAGE_GUTTER, end = 8.dp, top = 8.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        val counts = listOfNotNull(
                            running.size.takeIf { it > 0 }?.let { "$it downloading" },
                            done.takeIf { it > 0 }?.let { if (it == 1) "1 episode saved" else "$it episodes saved" },
                            failed.takeIf { it > 0 }?.let { "$it failed" },
                        ).joinToString(" \u00B7 ")
                        Text(
                            text = counts.ifBlank { "Nothing downloaded yet." },
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (failed > 0 && running.isEmpty()) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        )
                        Text(
                            text = "Uses ${formatBytes(used)} \u00B7 ${formatBytes(free)} free on this phone",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (list.isNotEmpty()) {
                        TextButton(onClick = { confirmAll = true }) { Text("Delete all") }
                    }
                }
                if (running.isNotEmpty()) {
                    val overall = running.map { it.progress }.average().toFloat().coerceIn(0f, 1f)
                    LinearProgressIndicator(
                        progress = { overall },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = PAGE_GUTTER)
                            .height(3.dp),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.18f),
                        strokeCap = StrokeCap.Round,
                        gapSize = 0.dp,
                        drawStopIndicator = {},
                    )
                    Spacer(Modifier.height(8.dp))
                }
                HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outline)
            }
        }

        if (list.isEmpty()) {
            item(key = "empty") {
                Text(
                    text = "Tap the download icon next to an episode to watch it later, even without internet.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = PAGE_GUTTER, vertical = 16.dp),
                )
            }
        }

        for (group in groups) {
            val first = group.first()
            item(key = "show-${first.animeId}") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenAnime(first.animeId, first.animeTitle) }
                        .padding(horizontal = PAGE_GUTTER, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = first.animeTitle,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(12.dp))
                    Text(
                        text = if (group.size == 1) "1 episode" else "${group.size} episodes",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            items(group, key = { it.key }) { item ->
                DownloadRow(
                    item = item,
                    onPlay = { PlayerActivity.start(context, item.animeId, item.episode, item.dub) },
                    onRetry = {
                        askNotifications()
                        Downloads.retry(item.key)
                    },
                    onAskDelete = { confirmOne = item },
                )
            }
        }
    }

    confirmOne?.let { item ->
        AlertDialog(
            onDismissRequest = { confirmOne = null },
            title = { Text("Delete this download?") },
            text = {
                Text(
                    "Episode ${item.episode} of ${item.animeTitle} will be removed from this phone " +
                        "and its space freed. You can download it again later.",
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        Downloads.remove(item.key)
                        confirmOne = null
                    },
                ) { Text("Delete", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { confirmOne = null }) { Text("Keep") }
            },
        )
    }

    if (confirmAll) {
        AlertDialog(
            onDismissRequest = { confirmAll = false },
            title = { Text("Delete all downloads?") },
            text = {
                Text(
                    "Every downloaded episode will be removed from this phone, freeing " +
                        "${formatBytes(used)}. Downloads still in progress are cancelled.",
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        Downloads.removeAll()
                        confirmAll = false
                    },
                ) { Text("Delete all", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { confirmAll = false }) { Text("Keep") }
            },
        )
    }
}

/** One episode: its picture, what it is, where it has got to, and one menu at the end. */
@Composable
private fun DownloadRow(
    item: DownloadItem,
    onPlay: () -> Unit,
    onRetry: () -> Unit,
    onAskDelete: () -> Unit,
) {
    var menu by remember { mutableStateOf(false) }
    val coverShape = RoundedCornerShape(8.dp)
    val failed = item.state == DlState.Failed
    val finished = item.state == DlState.Completed

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = finished, onClick = onPlay)
            .padding(start = PAGE_GUTTER, end = 4.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(width = 78.dp, height = 44.dp)
                .clip(coverShape)
                .thumbnailBorder(coverShape)
                .background(MaterialTheme.colorScheme.surfaceVariant),
        ) {
            val picture: Any? = item.thumbFile?.let { File(it) } ?: item.thumbUrl
            if (picture != null) {
                AsyncImage(
                    model = picture,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            Text(
                text = "${item.episode}",
                style = MaterialTheme.typography.labelSmall,
                color = Color.White,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(3.dp)
                    .background(Color.Black.copy(alpha = 0.55f), RoundedCornerShape(4.dp))
                    .padding(horizontal = 4.dp, vertical = 1.dp),
            )
            if (failed) {
                // A failed episode is stated over its own cover, as BitChord's download page does.
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.45f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ErrorOutline,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = item.episodeTitle?.let { "${item.episode}. $it" } ?: "Episode ${item.episode}",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = if (failed) {
                    downloadStatus(item)
                } else {
                    (if (item.dub) "Dub" else "Sub") + " \u2022 " + downloadStatus(item)
                },
                style = MaterialTheme.typography.labelMedium,
                color = if (failed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = if (failed) 4 else 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (item.state == DlState.Downloading || item.state == DlState.Paused) {
                Spacer(Modifier.height(4.dp))
                LinearProgressIndicator(
                    progress = { item.progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp),
                    color = if (item.state == DlState.Paused) {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    } else {
                        MaterialTheme.colorScheme.primary
                    },
                    trackColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.18f),
                    strokeCap = StrokeCap.Round,
                    gapSize = 0.dp,
                    drawStopIndicator = {},
                )
            }
        }
        if (item.state != DlState.Removing) {
            Box {
                IconButton(onClick = { menu = true }, modifier = Modifier.size(40.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = "More",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    when (item.state) {
                        DlState.Completed -> {
                            DropdownMenuItem(
                                text = { Text("Play") },
                                onClick = {
                                    menu = false
                                    onPlay()
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("Delete download", color = MaterialTheme.colorScheme.error) },
                                onClick = {
                                    menu = false
                                    onAskDelete()
                                },
                            )
                        }
                        DlState.Failed -> {
                            DropdownMenuItem(
                                text = { Text("Retry") },
                                onClick = {
                                    menu = false
                                    onRetry()
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("Remove", color = MaterialTheme.colorScheme.error) },
                                onClick = {
                                    menu = false
                                    Downloads.remove(item.key)
                                },
                            )
                        }
                        DlState.Paused -> {
                            DropdownMenuItem(
                                text = { Text("Resume") },
                                onClick = {
                                    menu = false
                                    Downloads.resume(item.key)
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("Cancel download", color = MaterialTheme.colorScheme.error) },
                                onClick = {
                                    menu = false
                                    Downloads.remove(item.key)
                                },
                            )
                        }
                        DlState.Downloading, DlState.Queued -> {
                            DropdownMenuItem(
                                text = { Text("Pause") },
                                onClick = {
                                    menu = false
                                    Downloads.pause(item.key)
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("Cancel download", color = MaterialTheme.colorScheme.error) },
                                onClick = {
                                    menu = false
                                    Downloads.remove(item.key)
                                },
                            )
                        }
                        else -> {
                            DropdownMenuItem(
                                text = { Text("Cancel download", color = MaterialTheme.colorScheme.error) },
                                onClick = {
                                    menu = false
                                    Downloads.remove(item.key)
                                },
                            )
                        }
                    }
                }
            }
        } else {
            Spacer(Modifier.width(40.dp))
        }
    }
}

/**
 * The row that opens the Downloads page, drawn with BitChord's Settings pieces. Sits at the top of
 * My List (the Library tab).
 */
@Composable
fun DownloadsEntry(onClick: () -> Unit) {
    // Read so the line under the title follows the downloads.
    val version = Downloads.version
    val list = remember(version) { Downloads.items() }
    val saved = list.count { it.state == DlState.Completed }
    val running = list.count { it.state in ACTIVE_STATES }
    val subtitle = if (list.isEmpty()) {
        "Watch episodes without internet"
    } else {
        listOfNotNull(
            running.takeIf { it > 0 }?.let { "$it downloading" },
            saved.takeIf { it > 0 }?.let { if (it == 1) "1 episode" else "$it episodes" },
        ).joinToString(" \u00B7 ").ifBlank { "See your downloads" }
    }
    SettingsGroup(topSpacing = 8.dp) {
        SettingsRow(
            icon = SfIcons.Download,
            title = "Downloads",
            subtitle = subtitle,
            onClick = onClick,
        )
    }
}
