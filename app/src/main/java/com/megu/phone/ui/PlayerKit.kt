package com.megu.phone.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.megu.phone.data.Anime
import com.megu.phone.data.EpisodeMeta
import com.music.bitchord.R
import com.music.bitchord.data.settings.AppSettings as BitChordSettings
import com.music.bitchord.data.settings.ThemeMode
import com.music.bitchord.ui.components.thumbnailBorder
import com.music.bitchord.ui.theme.BitChordTheme

/*
 * MeguAnimes change: the few pieces of Megu's old UI kit that the video player screen uses,
 * rebuilt on BitChord's own theme so the player takes its colours from BitChord. New file; no
 * BitChord file is changed by it.
 */

/** Text, icons and scrims drawn over video frames. Same in every theme so they stay readable. */
object OnImage {
    val videoBackdrop = Color(0xFF000000)
    val content = Color(0xFFFFFFFF)
    val contentMuted = Color(0xCCFFFFFF)
    val contentDisabled = Color(0x66FFFFFF)
    val scrimLight = Color(0x40000000)
    val scrim = Color(0x73000000)
    val scrimStrong = Color(0x99000000)
    val scrimBottom = Color(0xE6000000)
    val track = Color(0x55FFFFFF)
}

object MeguDims {
    val ScreenPadding = 16.dp
    val RadiusCard = 20.dp
    val RadiusThumb = 12.dp
    val EpisodeThumbWidth = 128.dp
    val Control = 40.dp
}

/** The colour names the player screen uses, filled from BitChord's current colour scheme. */
@Immutable
class PlayerPalette(
    val background: Color,
    val surface: Color,
    val card: Color,
    val elevated: Color,
    val accent: Color,
    val onAccent: Color,
    val accentText: Color,
    val textPrimary: Color,
    val textSecondary: Color,
)

val MaterialTheme.megu: PlayerPalette
    @Composable
    @ReadOnlyComposable
    get() = PlayerPalette(
        background = colorScheme.background,
        surface = colorScheme.surface,
        card = colorScheme.surfaceContainer,
        elevated = colorScheme.surfaceContainerHigh,
        accent = colorScheme.primary,
        onAccent = colorScheme.onPrimary,
        accentText = colorScheme.primary,
        textPrimary = colorScheme.onSurface,
        textSecondary = colorScheme.onSurfaceVariant,
    )

/** The player's theme is BitChord's own, with the theme and font chosen in BitChord's settings. */
@Composable
fun MeguTheme(content: @Composable () -> Unit) {
    val mode by BitChordSettings.themeMode.collectAsStateWithLifecycle()
    val font by BitChordSettings.appFont.collectAsStateWithLifecycle()
    val dark = when (mode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    BitChordTheme(darkTheme = dark, font = font, content = content)
}

/** The pill-shaped Sub / Dub switch. The picked side is filled with the accent. */
@Composable
fun SegmentedSelector(
    options: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    isEnabled: (Int) -> Boolean = { true },
) {
    val palette = MaterialTheme.megu
    val shape = RoundedCornerShape(50)
    Row(
        modifier
            .height(MeguDims.Control)
            .clip(shape)
            .background(palette.surface)
            .border(BorderStroke(1.dp, palette.elevated), shape)
            .padding(3.dp)
    ) {
        options.forEachIndexed { index, label ->
            val on = index == selected
            val enabled = isEnabled(index)
            Box(
                Modifier
                    .fillMaxHeight()
                    .defaultMinSize(minWidth = 88.dp)
                    .clip(shape)
                    .background(if (on) palette.accent else Color.Transparent)
                    .selectable(
                        selected = on,
                        enabled = enabled,
                        role = Role.RadioButton,
                        onClick = { onSelect(index) },
                    )
                    .padding(horizontal = 20.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label,
                    style = MaterialTheme.typography.labelLarge,
                    color = when {
                        on -> palette.onAccent
                        enabled -> palette.textSecondary
                        else -> palette.textSecondary.copy(alpha = 0.4f)
                    },
                )
            }
        }
    }
}

/**
 * One episode in the player's list (MeguAnimes change, step 5d), drawn like a row of BitChord's
 * own queue (`InlineQueueRow`): no card, 8 dp corners, a small rounded picture with the same thin
 * border, a medium title and a muted second line. The episode playing gets a 6 % highlight (the
 * tint BitChord gives a lifted queue row) and the accent-coloured equaliser.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PlayerEpisodeRow(
    number: Int,
    title: String?,
    subtitle: String,
    image: String?,
    progress: Float,
    watched: Boolean,
    current: Boolean,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    currentLabel: String? = null,
    playing: Boolean = false,
) {
    val palette = MaterialTheme.megu
    val thumbShape = RoundedCornerShape(6.dp)
    val secondLine = listOfNotNull(
        currentLabel?.takeIf { current },
        subtitle.takeIf { it.isNotBlank() },
    ).joinToString(" \u2022 ")
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(if (current) palette.textPrimary.copy(alpha = 0.06f) else Color.Transparent)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(horizontal = 6.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .width(78.dp)
                .height(44.dp)
                .clip(thumbShape)
                .thumbnailBorder(thumbShape)
                .background(palette.textPrimary.copy(alpha = 0.08f))
        ) {
            if (image != null) {
                AsyncImage(
                    model = image,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            Text(
                "$number",
                style = MaterialTheme.typography.labelSmall,
                color = Color.White,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(3.dp)
                    .background(Color.Black.copy(alpha = 0.55f), RoundedCornerShape(4.dp))
                    .padding(horizontal = 4.dp, vertical = 1.dp),
            )
            if (progress > 0f) {
                Box(
                    Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth(progress.coerceIn(0f, 1f))
                        .height(3.dp)
                        .background(MaterialTheme.colorScheme.primary)
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                title ?: "Episode $number",
                style = MaterialTheme.typography.titleMedium,
                color = palette.textPrimary.copy(alpha = if (current) 1f else 0.92f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (secondLine.isNotBlank()) {
                Text(
                    secondLine,
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (playing) {
            Icon(
                painterResource(R.drawable.megu_ic_equalizer),
                contentDescription = "Playing now",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = 4.dp).size(24.dp),
            )
        } else if (watched) {
            Icon(
                painterResource(R.drawable.megu_ic_watched),
                contentDescription = "Watched",
                tint = palette.textSecondary,
                modifier = Modifier.padding(horizontal = 4.dp).size(24.dp),
            )
        }
        if (trailing != null) trailing.invoke() else Spacer(Modifier.width(6.dp))
    }
}

/** A STAND-IN: the download button needs Megu's Downloads layer, which is not in this repo yet. */
@Composable
fun EpisodeDownloadButton(
    anime: Anime,
    episode: Int,
    dub: Boolean,
    info: EpisodeMeta?,
    onBeforeStart: () -> Unit,
) {
}

/** A STAND-IN for the notification-permission asker used before a download starts. */
@Composable
fun rememberNotificationAsker(): () -> Unit = {}
