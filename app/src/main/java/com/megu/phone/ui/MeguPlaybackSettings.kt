package com.megu.phone.ui

import androidx.compose.runtime.Composable
import com.megu.phone.data.AppSettings
import com.music.bitchord.ui.components.IosSwitch
import com.music.bitchord.ui.screens.RowDivider
import com.music.bitchord.ui.screens.SettingsGroup
import com.music.bitchord.ui.screens.SettingsRow

/**
 * MeguAnimes: the content of the Settings > Playback tab (BitChord's `SettingsCategory.PLAYBACK`
 * while `MeguMusic.HIDE` is on). It used to be a group on the MeguAnimes page
 * ([MeguAnimesScreen]); it is now a tab of its own, next to Appearance. Same rows, same settings,
 * same texts. The caller puts it inside the Settings page's column.
 */
@Composable
fun MeguPlaybackGroup() {
    SettingsGroup(
        header = "Playback",
        footer = "Applies to the next video you open. Downloads use the same maximum quality.",
    ) {
        SettingsRow(
            title = "Prefer Dub",
            subtitle = "Open shows in Dub when they have one",
            trailing = {
                IosSwitch(
                    checked = AppSettings.defaultDub,
                    onCheckedChange = { AppSettings.changeDefaultDub(it) },
                )
            },
            onClick = { AppSettings.changeDefaultDub(!AppSettings.defaultDub) },
        )
        RowDivider()
        SettingsRow(
            title = "Maximum quality",
            subtitle = "Tap to change",
            value = qualityLabel(AppSettings.maxQuality),
            onClick = { AppSettings.changeMaxQuality(nextQuality(AppSettings.maxQuality)) },
        )
        RowDivider()
        SettingsRow(
            title = "Hold for 2x",
            subtitle = "Press and hold the video to play faster",
            trailing = {
                IosSwitch(
                    checked = AppSettings.holdFor2x,
                    onCheckedChange = { AppSettings.changeHoldFor2x(it) },
                )
            },
            onClick = { AppSettings.changeHoldFor2x(!AppSettings.holdFor2x) },
        )
    }
}

/** 0 means "no limit chosen": the player decides (it stops at 720p on a metered network). */
private fun qualityLabel(height: Int): String = if (height > 0) "${height}p" else "Auto"

/** Auto, then 1080p, 720p, 480p, then back to Auto. */
private fun nextQuality(height: Int): Int = when (height) {
    0 -> 1080
    1080 -> 720
    720 -> 480
    else -> 0
}
