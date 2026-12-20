package com.megu.phone.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import com.megu.phone.data.Account
import com.megu.phone.data.ListStatus
import com.megu.phone.data.MyList
import com.megu.phone.data.Progress
import com.music.bitchord.ui.screens.RowDivider
import com.music.bitchord.ui.screens.SettingsGroup
import com.music.bitchord.ui.screens.SettingsRow

/**
 * MeguAnimes: the anime side of Settings ([com.music.bitchord.ui.navigation.AppRoute.MeguAnimes]).
 *
 * Reads what Megu's data layer already holds on this phone (the old app's saved list, progress and
 * sign-in, because the app id and signing key are the same): no network. Built from BitChord's own
 * Settings pieces so it looks like the rest of Settings.
 */
@Composable
fun MeguAnimesScreen(
    contentPadding: PaddingValues,
    /** Opens the whole My List, on one status or (null) on All. */
    onOpenList: (String?) -> Unit = {},
) {
    // Reading the versions makes this page redraw when the list or the progress changes.
    val listVersion = MyList.version
    val progressVersion = Progress.version
    val saved = remember(listVersion) { MyList.all() }
    val watching = remember(progressVersion) { Progress.continueWatching() }
    val linked = Account.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(contentPadding),
    ) {
        SettingsGroup(
            header = "Account",
            footer = "Your list and progress are kept on this phone. Signing in links them to your MeguAnimes account.",
        ) {
            SettingsRow(
                title = if (Account.isLinked) "Signed in" else "Not signed in",
                subtitle = if (Account.isLinked) linked?.name else null,
            )
        }

        SettingsGroup(
            header = "My List",
            footer = if (saved.isEmpty()) "Nothing saved yet." else "${saved.size} saved on this phone.",
        ) {
            SettingsRow(
                title = "All",
                value = saved.size.toString(),
                onClick = { onOpenList(null) },
            )
            ListStatus.all.forEach { status ->
                RowDivider()
                SettingsRow(
                    title = ListStatus.label(status),
                    value = saved.count { it.status == status }.toString(),
                    onClick = { onOpenList(status) },
                )
            }
        }

        SettingsGroup(
            header = "Watch progress",
            footer = "Shows you started and have not finished.",
        ) {
            SettingsRow(
                title = "Continue watching",
                value = watching.size.toString(),
            )
        }
    }
}
