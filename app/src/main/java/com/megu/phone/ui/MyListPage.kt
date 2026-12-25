package com.megu.phone.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.megu.phone.data.ListStatus
import com.megu.phone.data.MyList
import com.megu.phone.data.scoreText
import com.music.bitchord.ui.components.PAGE_GUTTER

/**
 * MeguAnimes: the whole My List ([com.music.bitchord.ui.navigation.AppRoute.MeguList]), newest
 * first, with a row of status filters on top (All, Watching, Plan, Completed, On hold, Dropped,
 * each with its count). [initialStatus] picks the filter it opens on; null is All. A row opens that
 * anime's page, where its status can be changed or the show taken off the list.
 */
@Composable
fun MyListPage(
    initialStatus: String?,
    contentPadding: PaddingValues,
    onOpenAnime: (id: Int, title: String) -> Unit,
    /** Shows a Downloads row at the top (the Library tab) when set. */
    onOpenDownloads: (() -> Unit)? = null,
    /** Shows the Replay card above everything (the Library tab) when set. */
    onOpenReplay: (() -> Unit)? = null,
) {
    // Read so the page is drawn again whenever My List changes.
    val version = MyList.version
    val saved = remember(version) { MyList.all().sortedByDescending { it.addedAt } }
    var filter by remember(initialStatus) { mutableStateOf(initialStatus) }
    val shown = remember(saved, filter) {
        val wanted = filter
        if (wanted == null) saved else saved.filter { it.status == wanted }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = contentPadding,
    ) {
        if (onOpenReplay != null) {
            item(key = "replay") { AnimeReplayEntry(onClick = onOpenReplay) }
        }
        if (onOpenDownloads != null) {
            item(key = "downloads") { DownloadsEntry(onClick = onOpenDownloads) }
        }
        item(key = "filters") {
            Row(
                modifier = Modifier
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = PAGE_GUTTER, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                LanguageChoice(
                    label = "All ${saved.size}",
                    selected = filter == null,
                    onClick = { filter = null },
                )
                ListStatus.all.forEach { option ->
                    LanguageChoice(
                        label = "${ListStatus.label(option)} ${saved.count { it.status == option }}",
                        selected = filter == option,
                        onClick = { filter = option },
                    )
                }
            }
        }
        if (shown.isEmpty()) {
            item(key = "empty") {
                Text(
                    text = if (saved.isEmpty()) {
                        "Nothing saved yet. Open an anime and tap Add to My List."
                    } else {
                        "Nothing here."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = PAGE_GUTTER, vertical = 12.dp),
                )
            }
        } else {
            items(shown, key = { it.id }) { entry ->
                AnimePosterRow(
                    cover = entry.cover,
                    title = entry.title,
                    facts = ListStatus.stripOldMeta(entry.meta),
                    status = listOfNotNull(
                        ListStatus.label(entry.status),
                        entry.score?.takeIf { it > 0 }?.let { "\u2605 ${scoreText(it)}" },
                    ).joinToString(" \u2022 "),
                    onClick = { onOpenAnime(entry.id, entry.title) },
                    onLongClick = { AnimeMenu.open(entry.id, entry.title, entry.cover) },
                )
            }
        }
    }
}
