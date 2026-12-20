package com.megu.phone.player

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.music.bitchord.ui.haptics.Haptic
import com.music.bitchord.ui.haptics.rememberHaptics
import com.music.bitchord.ui.player.PlayerDrawer
import dev.chrisbanes.haze.HazeState

/*
 * MeguAnimes change (step 5d): the player's gear menu, drawn in BitChord's own bottom drawer
 * (`PlayerDrawer`: frosted over the player, grab handle, drag down to put it away) with its rows
 * drawn as BitChord's `QualityRow` / `OutputRow` draw theirs (16 dp corners, 5 % white fill, 10 %
 * for the chosen one, white text, a check). `PlayerDrawer`, `ThinSlider` and `playerMenuSurface`
 * are BitChord's public pieces; nothing in BitChord was changed for this. New file, Megu's own.
 *
 * The pages and what each row does are exactly what the old floating menu had (`SettingsMenu`
 * in PlayerUi.kt, now removed): only the look changed.
 */

/** BitChord's `ROW_SHAPE` is `internal` to its module, so the same 16 dp is repeated here. */
private val RowShape = RoundedCornerShape(16.dp)

@Composable
fun PlayerMenuDrawer(c: PlayerController, hazeState: HazeState, landscape: Boolean) {
    val page = c.menu ?: return
    PlayerDrawer(
        hazeState = hazeState,
        title = when (page) {
            MenuPage.Main -> "Playback"
            MenuPage.Quality -> "Quality"
            MenuPage.Speed -> "Speed"
            MenuPage.Subtitles -> "Subtitles"
            MenuPage.Audio -> "Audio"
            MenuPage.Server -> if (c.tvMode) "Source" else "Server"
        },
        onDismiss = { c.menu = null },
        // In landscape the picture is only about 360 dp tall: keep the drawer to the lower part.
        maxHeight = if (landscape) 300.dp else 560.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .animateContentSize(),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (page != MenuPage.Main) {
                DrawerBackRow { c.menu = MenuPage.Main }
            }
            when (page) {
                MenuPage.Main -> {
                    DrawerNavRow("Quality", c.qualityLabel()) { c.menu = MenuPage.Quality }
                    DrawerNavRow("Speed", speedLabel(c.speed)) { c.menu = MenuPage.Speed }
                    DrawerNavRow("Subtitles", c.subtitleLabel()) { c.menu = MenuPage.Subtitles }
                    DrawerNavRow("Audio", c.audioLabel()) { c.menu = MenuPage.Audio }
                    if (c.tvMode) {
                        DrawerNavRow("Source", c.tvSourceLabel()) { c.menu = MenuPage.Server }
                    } else if (c.servers.size > 1) {
                        val s = c.servers.getOrNull(c.serverIndex)
                        DrawerNavRow("Server", s?.label ?: "") { c.menu = MenuPage.Server }
                    }
                    // The engine switch lives here, where a frozen video is. It acts at once
                    // (it reopens the screen), so it has no chevron.
                    DrawerNavRow("Player", if (c.tvMode) "Current" else "Old", chevron = false) {
                        c.switchEngine()
                    }
                }
                MenuPage.Quality -> {
                    if (c.videoOptions.size <= 1) {
                        DrawerInfo("This stream only offers automatic quality.")
                    }
                    c.videoOptions.forEach { o ->
                        DrawerOptionRow(o.label, o.selected) {
                            c.selectVideo(o)
                            c.menu = null
                        }
                    }
                }
                MenuPage.Speed -> {
                    listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f).forEach { v ->
                        DrawerOptionRow(speedLabel(v), c.speed == v) {
                            c.changeSpeed(v)
                            c.menu = null
                        }
                    }
                }
                MenuPage.Subtitles -> {
                    val server = c.servers.getOrNull(c.serverIndex)
                    if (c.textOptions.size <= 1) {
                        DrawerInfo(
                            if (server != null && server.hardsub)
                                "This server has subtitles built into the video."
                            else
                                "No subtitle tracks for this stream."
                        )
                    }
                    c.textOptions.forEach { o ->
                        DrawerOptionRow(o.label, o.selected) {
                            c.selectText(o)
                            c.menu = null
                        }
                    }
                }
                MenuPage.Audio -> {
                    val canDub = c.dubAvailable()
                    DrawerOptionRow("Japanese (Sub)", !c.dub) {
                        c.switchLanguage(false)
                        c.menu = null
                    }
                    if (canDub || c.dub) {
                        DrawerOptionRow("English (Dub)", c.dub) {
                            c.switchLanguage(true)
                            c.menu = null
                        }
                    } else {
                        DrawerInfo("No English dub for this episode.")
                    }
                    if (c.audioOptions.size > 1) {
                        DrawerInfo("Audio tracks in this stream")
                        c.audioOptions.forEach { o ->
                            DrawerOptionRow(o.label, o.selected) {
                                c.selectAudio(o)
                                c.menu = null
                            }
                        }
                    }
                }
                MenuPage.Server -> if (c.tvMode) {
                    DrawerOptionRow("Auto", c.tvSourceKey == null) {
                        c.tvPickSource(null)
                        c.menu = null
                    }
                    DrawerOptionRow("Next source", false) {
                        c.tvNextSource()
                        c.menu = null
                    }
                    c.tvSources().forEach { (key, label) ->
                        DrawerOptionRow(label, c.tvSourceKey == key) {
                            c.tvPickSource(key)
                            c.menu = null
                        }
                    }
                } else {
                    c.servers.forEachIndexed { i, s ->
                        DrawerOptionRow(
                            s.label + (if (s.hardsub) " (hardsub)" else ""),
                            i == c.serverIndex
                        ) {
                            c.switchServer(i)
                            c.menu = null
                        }
                    }
                }
            }
        }
    }
}

/** A row that opens a page: the name, what is set now, and a chevron. */
@Composable
private fun DrawerNavRow(
    title: String,
    value: String,
    chevron: Boolean = true,
    onClick: () -> Unit,
) {
    val haptics = rememberHaptics()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RowShape)
            .background(Color.White.copy(alpha = 0.05f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) {
                haptics.play(Haptic.Select)
                onClick()
            }
            .padding(horizontal = 16.dp, vertical = 15.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            color = Color.White.copy(alpha = 0.85f),
            maxLines = 1,
            modifier = Modifier.weight(1f),
        )
        if (value.isNotBlank()) {
            Text(
                text = value,
                style = MaterialTheme.typography.labelMedium,
                color = Color.White.copy(alpha = 0.55f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .widthIn(max = 170.dp)
                    .padding(horizontal = 10.dp),
            )
        }
        if (chevron) {
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.35f),
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

/** One choice on a page. The chosen one is lit and carries a check, as in BitChord's drawers. */
@Composable
private fun DrawerOptionRow(label: String, selected: Boolean, onClick: () -> Unit) {
    val haptics = rememberHaptics()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RowShape)
            .background(Color.White.copy(alpha = if (selected) 0.10f else 0.05f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) {
                haptics.play(Haptic.Select)
                onClick()
            }
            .padding(horizontal = 16.dp, vertical = 15.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge.copy(
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            ),
            color = Color.White.copy(alpha = if (selected) 1f else 0.85f),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Box(Modifier.size(20.dp), contentAlignment = Alignment.Center) {
            if (selected) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = "Selected",
                    tint = Color.White,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

/** The way back from a page to the main list, drawn like the other rows. */
@Composable
private fun DrawerBackRow(onClick: () -> Unit) {
    val haptics = rememberHaptics()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RowShape)
            .background(Color.White.copy(alpha = 0.05f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) {
                haptics.play(Haptic.Select)
                onClick()
            }
            .padding(horizontal = 16.dp, vertical = 15.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
            contentDescription = "Back",
            tint = Color.White.copy(alpha = 0.7f),
            modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = "Back",
            style = MaterialTheme.typography.bodyLarge,
            color = Color.White.copy(alpha = 0.85f),
            maxLines = 1,
        )
    }
}

/** A line of explanation between rows. */
@Composable
private fun DrawerInfo(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = Color.White.copy(alpha = 0.55f),
        modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
    )
}
