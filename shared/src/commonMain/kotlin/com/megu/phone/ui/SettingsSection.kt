package com.megu.phone.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.Role
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.megu.phone.data.AppSettings

private val QUALITIES = listOf(0 to "Auto", 1080 to "1080p", 720 to "720p", 480 to "480p")

/** The heading of one setting inside a settings card ("Preferred audio", "Maximum quality"). */
private val SettingHeading
    @Composable get() = MaterialTheme.typography.titleMedium.copy(
        fontSize = 20.sp,
        fontWeight = FontWeight.Bold
    )

/** Appearance and playback options, shown at the bottom of the Profile screen. */
@Composable
fun SettingsSection(onOpenDiscord: () -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        Text(
            "Settings",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(12.dp))

        SettingsCard(title = "Appearance") {
            Text("Theme", style = MaterialTheme.typography.bodyLarge)
            Text(
                "Only the colours change. The layout is the same in every theme.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(12.dp))
            val rows = MeguThemes.chunked(4)
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                for (row in rows) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        for (palette in row) {
                            ThemeTile(
                                palette = palette,
                                picked = palette.id == AppSettings.theme,
                                onPick = { AppSettings.changeTheme(palette.id) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Pure black background", style = MaterialTheme.typography.bodyLarge)
                    Text(
                        "A true black background in any theme. Saves battery on OLED screens.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = AppSettings.amoled,
                    onCheckedChange = { AppSettings.changeAmoled(it) },
                    colors = meguSwitchColors()
                )
            }
        }

        Spacer(Modifier.height(16.dp))

        SettingsCard(title = "Playback") {
            val palette = MaterialTheme.megu
            Text("Preferred audio", style = SettingHeading)
            Spacer(Modifier.height(12.dp))
            SettingsSegmented(
                options = listOf("Sub", "Dub"),
                selected = if (AppSettings.defaultDub) 1 else 0,
                onSelect = { AppSettings.changeDefaultDub(it == 1) },
                height = 50.dp,
                labelSize = 18.sp
            )
            Spacer(Modifier.height(10.dp))
            Text(
                "Dub is used only when available.",
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textSecondary
            )
            Spacer(Modifier.height(16.dp))
            HorizontalDivider(color = palette.elevated)
            Spacer(Modifier.height(16.dp))
            Text("Maximum quality", style = SettingHeading)
            Spacer(Modifier.height(12.dp))
            SettingsSegmented(
                options = QUALITIES.map { it.second },
                selected = QUALITIES.indexOfFirst { it.first == AppSettings.maxQuality },
                onSelect = { AppSettings.changeMaxQuality(QUALITIES[it].first) },
                height = 44.dp,
                labelSize = 16.sp
            )
            Spacer(Modifier.height(10.dp))
            Text(
                "Applies the next time you start an episode.",
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textSecondary
            )
        }
        Spacer(Modifier.height(16.dp))
        var additionalOpen by remember { mutableStateOf(false) }
        if (AppSettings.modernUi) {
            GroupCard {
                NavRow(
                    glyph = GlyphKind.Gear,
                    title = "Additional Settings",
                    subtitle = "Look, shortcuts and Discord",
                    onClick = { additionalOpen = true }
                )
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(MeguDims.RadiusCard))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .clickable(role = Role.Button) { additionalOpen = true }
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "Additional Settings",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = MaterialTheme.megu.textPrimary,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    Icons.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.megu.textSecondary,
                    modifier = Modifier.size(24.dp)
                )
            }
        }
        if (additionalOpen) {
            AdditionalSettingsSheet(
                onDismiss = { additionalOpen = false },
                onOpenDiscord = onOpenDiscord
            )
        }
        Spacer(Modifier.height(24.dp))
    }
}

/**
 * An icon, a title with a grey line under it, and an arrow: a row that opens something. It sits
 * inside a [GroupCard] and is separated from its neighbours by a [RowDivider].
 */
@Composable
internal fun NavRow(glyph: GlyphKind, title: String, subtitle: String?, onClick: () -> Unit) {
    val palette = MaterialTheme.megu
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RowGlyph(glyph, palette.textPrimary)
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 18.sp, color = palette.textPrimary)
            if (subtitle != null) {
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textSecondary
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        Icon(
            Icons.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = palette.textSecondary
        )
    }
}

@Composable
internal fun SettingsCard(title: String, content: @Composable () -> Unit) {
    if (!AppSettings.modernUi) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(MeguDims.RadiusCard))
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .padding(16.dp)
        ) {
            Text(
                title,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = MaterialTheme.megu.textPrimary
            )
            Spacer(Modifier.height(16.dp))
            content()
        }
        return
    }
    Column(Modifier.fillMaxWidth()) {
        // BitChord puts a small grey capitalised label above each rounded card.
        Text(
            title.uppercase(),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.megu.textSecondary,
            modifier = Modifier.padding(start = 4.dp, bottom = 8.dp)
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(MeguDims.RadiusCard))
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .padding(16.dp)
        ) {
            content()
        }
    }
}

/** A small preview of one theme: its background, a card, and its accent colour. */
@Composable
private fun ThemeTile(
    palette: MeguPalette,
    picked: Boolean,
    onPick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(MeguDims.RadiusThumb)
    val current = MaterialTheme.megu
    Column(
        modifier
            .clip(shape)
            .clickable(onClick = onPick),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(56.dp)
                .clip(shape)
                .background(palette.background)
                .border(
                    width = if (picked) 2.dp else 1.dp,
                    color = if (picked) current.accent else current.elevated,
                    shape = shape
                )
                .padding(8.dp)
        ) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(18.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(palette.card)
            )
            Box(
                Modifier
                    .align(Alignment.BottomStart)
                    .size(width = 22.dp, height = 8.dp)
                    .clip(CircleShape)
                    .background(palette.accent)
            )
            if (picked) {
                Icon(
                    Icons.Filled.Check,
                    contentDescription = "${palette.name} (selected)",
                    tint = palette.accent,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .size(16.dp)
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            palette.name,
            style = MaterialTheme.typography.labelMedium,
            color = if (picked) current.textPrimary else current.textSecondary,
            maxLines = 1
        )
    }
}

/** The menu behind "Additional Settings". More options can be added here later. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AdditionalSettingsSheet(onDismiss: () -> Unit, onOpenDiscord: () -> Unit) {
    val palette = MaterialTheme.megu
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = meguSheetColor()
    ) {
        // Modern: grouped icon rows with footnotes. Same sheet as Legacy, so switching the look
        // from in here doesn't close and reopen it.
        if (AppSettings.modernUi) {
            ModernAdditionalSettings(onDismiss, onOpenDiscord)
            return@ModalBottomSheet
        }
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = MeguDims.ScreenPadding)
        ) {
            Text(
                "Additional Settings",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = palette.textPrimary
            )
            Spacer(Modifier.height(16.dp))
            Text("UI Settings", style = MaterialTheme.typography.bodyLarge, color = palette.textPrimary)
            Text(
                "Modern is the new BitChord-style look. Legacy is the look from before.",
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary
            )
            Spacer(Modifier.height(10.dp))
            SettingsSegmented(
                options = listOf("Legacy", "Modern"),
                selected = if (AppSettings.modernUi) 1 else 0,
                onSelect = { AppSettings.changeModernUi(it == 1) },
                height = 44.dp,
                labelSize = 16.sp
            )
            Spacer(Modifier.height(16.dp))
            SettingToggleRow(
                title = "Hold for 2x speed",
                description = "Press and hold the video to play at 2x until you let go.",
                checked = AppSettings.holdFor2x,
                onChange = { AppSettings.changeHoldFor2x(it) }
            )
            Spacer(Modifier.height(8.dp))
            SettingToggleRow(
                title = "My List",
                description = "Show the My List tab in the bottom bar. Turning it off keeps your saved list.",
                checked = AppSettings.showMyList,
                onChange = { AppSettings.changeShowMyList(it) }
            )
            Spacer(Modifier.height(8.dp))
            SettingToggleRow(
                title = "Discord presence",
                description = "Show what you're watching on your Discord profile, so friends can " +
                    "see it. Needs the Discord app on this phone, signed in.",
                checked = AppSettings.discordEnabled,
                onChange = { AppSettings.changeDiscordEnabled(it) }
            )
            Spacer(Modifier.height(8.dp))
            CustomizeRow(onClick = {
                onDismiss()
                onOpenDiscord()
            })
            Spacer(Modifier.height(16.dp))
            SettingToggleRow(
                title = "Site compatibility mode",
                description = "On by default: also send meguanime.com the headers its own website sends. " +
                    "Turn it off if videos stop loading. Only goes to meguanime.com.",
                checked = AppSettings.siteCompat,
                onChange = { AppSettings.changeSiteCompat(it) }
            )
            Spacer(Modifier.height(8.dp))
            SettingToggleRow(
                title = "Experimental video player",
                description = "Plays video the way the TV app does: its way of finding a source, its " +
                    "player settings and its freeze recovery. Try it if videos freeze or won't start. " +
                    "Applies the next time a video opens.",
                checked = AppSettings.experimentalPlayer,
                onChange = { AppSettings.changeExperimentalPlayer(it) }
            )
            Spacer(Modifier.height(24.dp))
        }
    }
}

/** The Modern content of the Additional Settings sheet: labelled groups of icon rows. */
@Composable
private fun ModernAdditionalSettings(onDismiss: () -> Unit, onOpenDiscord: () -> Unit) {
    val palette = MaterialTheme.megu
    Column(
        Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = MeguDims.ScreenPadding)
    ) {
        Text(
            "Additional Settings",
            style = MaterialTheme.typography.headlineMedium,
            color = palette.textPrimary
        )

        SectionLabel("Look")
        GroupCard {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, top = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                RowGlyph(GlyphKind.Look, palette.textPrimary)
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f)) {
                    Text("UI Settings", fontSize = 18.sp, color = palette.textPrimary)
                    Text(
                        "Modern is the new BitChord-style look. Legacy is the look from before.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textSecondary
                    )
                }
            }
            SettingsSegmented(
                options = listOf("Legacy", "Modern"),
                selected = if (AppSettings.modernUi) 1 else 0,
                onSelect = { AppSettings.changeModernUi(it == 1) },
                modifier = Modifier.padding(16.dp),
                height = 44.dp,
                labelSize = 16.sp
            )
        }

        SectionLabel("Playback")
        GroupCard {
            PresenceRow(
                glyph = GlyphKind.Speed,
                title = "Hold for 2x speed",
                description = "Press and hold the video to play at 2x until you let go.",
                checked = AppSettings.holdFor2x,
                onChange = { AppSettings.changeHoldFor2x(it) }
            )
            RowDivider()
            PresenceRow(
                glyph = GlyphKind.Play,
                title = "Experimental video player",
                description = null,
                checked = AppSettings.experimentalPlayer,
                onChange = { AppSettings.changeExperimentalPlayer(it) }
            )
        }
        HelperText(
            "Plays video the way the TV app does: its way of finding a source, its player " +
                "settings and its freeze recovery. Try it if videos freeze or won't start. " +
                "Applies the next time a video opens."
        )

        SectionLabel("Library")
        GroupCard {
            PresenceRow(
                glyph = GlyphKind.Bookmark,
                title = "My List",
                description = "Show the My List tab in the bottom bar. Turning it off keeps your saved list.",
                checked = AppSettings.showMyList,
                onChange = { AppSettings.changeShowMyList(it) }
            )
        }

        SectionLabel("Rich presence")
        GroupCard {
            PresenceRow(
                glyph = GlyphKind.Play,
                title = "Discord presence",
                description = null,
                checked = AppSettings.discordEnabled,
                onChange = { AppSettings.changeDiscordEnabled(it) }
            )
            RowDivider()
            NavRow(
                glyph = GlyphKind.Tune,
                title = "Customize",
                subtitle = "Activity, wording, cover, and a preview of the card.",
                onClick = {
                    onDismiss()
                    onOpenDiscord()
                }
            )
        }
        HelperText(
            "Shows what you're watching on your Discord profile, so friends can see it. " +
                "Needs the Discord app on this phone, signed in."
        )

        SectionLabel("Compatibility")
        GroupCard {
            PresenceRow(
                glyph = GlyphKind.Gear,
                title = "Site compatibility mode",
                description = null,
                checked = AppSettings.siteCompat,
                onChange = { AppSettings.changeSiteCompat(it) }
            )
        }
        HelperText(
            "On by default: also sends meguanime.com the headers its own website sends. Turn it " +
                "off if videos stop loading. Only goes to meguanime.com."
        )
        Spacer(Modifier.height(24.dp))
    }
}

/** The row under the Discord switch that opens the advanced Discord screen. */
@Composable
private fun CustomizeRow(onClick: () -> Unit) {
    val palette = MaterialTheme.megu
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(MeguDims.RadiusThumb))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text("Customize", style = MaterialTheme.typography.bodyLarge, color = palette.textPrimary)
            Text(
                "Activity, wording, cover, and a preview of the card.",
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary
            )
        }
        Icon(
            Icons.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = palette.textSecondary,
            modifier = Modifier.size(24.dp)
        )
    }
}

/** One on/off setting: a title, a short description, and a switch. The whole row toggles it. */
@Composable
internal fun SettingToggleRow(
    title: String,
    description: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
    enabled: Boolean = true
) {
    val palette = MaterialTheme.megu
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(MeguDims.RadiusThumb))
            .toggleable(value = checked, enabled = enabled, role = Role.Switch, onValueChange = onChange)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                title,
                style = MaterialTheme.typography.bodyLarge,
                color = if (enabled) palette.textPrimary else palette.textSecondary.copy(alpha = 0.5f)
            )
            Text(
                description,
                style = MaterialTheme.typography.bodySmall,
                color = if (enabled) palette.textSecondary else palette.textSecondary.copy(alpha = 0.5f)
            )
        }
        Spacer(Modifier.width(12.dp))
        Switch(checked = checked, onCheckedChange = null, enabled = enabled, colors = meguSwitchColors())
    }
}
