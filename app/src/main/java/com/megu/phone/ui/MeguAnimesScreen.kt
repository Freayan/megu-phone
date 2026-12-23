package com.megu.phone.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import com.megu.phone.data.Account
import com.megu.phone.data.AppSettings
import com.megu.phone.data.ListStatus
import com.megu.phone.data.MyList
import com.megu.phone.data.Progress
import com.megu.phone.data.Sync
import com.megu.phone.data.SyncPhase
import com.megu.phone.data.WatchStats
import com.music.bitchord.ui.components.IosSwitch
import com.music.bitchord.ui.screens.DestructiveRow
import com.music.bitchord.ui.screens.RowDivider
import com.music.bitchord.ui.screens.SettingsGroup
import com.music.bitchord.ui.screens.SettingsRow
import kotlinx.coroutines.launch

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
    /** Starts the sign-in page ([com.music.bitchord.ui.navigation.AppRoute.MeguSignIn]). */
    onSignIn: () -> Unit = {},
) {
    // Reading the versions makes this page redraw when the list or the progress changes.
    val listVersion = MyList.version
    val progressVersion = Progress.version
    val saved = remember(listVersion) { MyList.all() }
    val watching = remember(progressVersion) { Progress.continueWatching() }
    val signedIn = Account.isLinked
    val sync = Sync.state
    val scope = rememberCoroutineScope()
    // MeguAnimes change (temporary): shows that the watch recorder is counting.
    val watchVersion = WatchStats.version
    val monthMs by produceState(0L, watchVersion) { value = WatchStats.thisMonth().totalMs }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(contentPadding),
    ) {
        SettingsGroup(
            header = "Account",
            footer = if (signedIn) {
                "Your list and progress are kept in step with your MeguAnimes account."
            } else {
                "Your list and progress are kept on this phone. Signing in links them to your MeguAnimes account."
            },
        ) {
            // The same card as BitChord's account page: round picture, name, a line under it.
            MeguAccountCard(onClick = if (signedIn) null else onSignIn, showChevron = !signedIn)
            if (signedIn) {
                MeguFullWidthDivider()
                SettingsRow(
                    title = "Sync now",
                    subtitle = when (sync.phase) {
                        SyncPhase.Syncing -> "Syncing…"
                        SyncPhase.Failed -> sync.message
                        SyncPhase.Done -> "Up to date"
                        SyncPhase.Idle -> "Bring your list and progress up to date"
                    },
                    onClick = { scope.launch { Sync.pull() } },
                )
                MeguFullWidthDivider()
                DestructiveRow(label = "Sign out", onClick = { Account.signOut() })
            }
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
            // MeguAnimes change (temporary): for the owner's test, until the Replay page exists.
            RowDivider()
            SettingsRow(title = "Watched this month: ${(monthMs + 30_000) / 60_000} min")
        }

        SettingsGroup(
            header = "Additional settings",
            footer = "Also sends the website's own headers to meguanime.com, which the site owner agreed to. Turn it off if videos or lists stop loading.",
        ) {
            SettingsRow(
                title = "Site compatibility",
                trailing = {
                    IosSwitch(
                        checked = AppSettings.siteCompat,
                        onCheckedChange = { AppSettings.changeSiteCompat(it) },
                    )
                },
                onClick = { AppSettings.changeSiteCompat(!AppSettings.siteCompat) },
            )
        }
    }
}
