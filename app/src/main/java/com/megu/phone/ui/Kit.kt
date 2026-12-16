package com.megu.phone.ui

import androidx.compose.foundation.background
import com.megu.phone.data.AppSettings
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SwitchColors
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/*
 * The small building blocks every screen shares, so a title, a chip, a toggle or a search field
 * looks and measures the same wherever it appears. Colours come from the theme only.
 */

/** The title row at the top of a main tab (Home, My List, Downloads, Profile). */
@Composable
fun ScreenHeader(
    title: String,
    modifier: Modifier = Modifier,
    titleColor: Color = MaterialTheme.colorScheme.onBackground,
    trailing: (@Composable RowScope.() -> Unit)? = null
) {
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .padding(start = MeguDims.ScreenPadding, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            title,
            style = if (AppSettings.modernUi) MaterialTheme.typography.headlineLarge else MaterialTheme.typography.headlineMedium,
            color = titleColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        trailing?.invoke(this)
    }
}

/** The top row of a page you open from a list: a back arrow and the page's title. */
@Composable
fun BackBar(title: String, onBack: () -> Unit, modifier: Modifier = Modifier) {
    if (!AppSettings.modernUi) {
        Row(
            modifier
                .fillMaxWidth()
                .height(56.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
            Text(
                title,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(end = MeguDims.ScreenPadding)
            )
        }
        return
    }
    Row(
        modifier
            .fillMaxWidth()
            .height(64.dp)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // BitChord's back button: a round dark disc instead of a bare arrow.
        Box(
            Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(MaterialTheme.megu.card)
                .clickable(role = Role.Button, onClick = onBack),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Back",
                modifier = Modifier.size(22.dp)
            )
        }
        // Modern shows the title in the page itself (big, under this button), not in the bar.
    }
}

/** The pill-shaped two-way switch used for Sub / Dub. The picked side is filled with the accent. */
@Composable
fun SegmentedSelector(
    options: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    isEnabled: (Int) -> Boolean = { true }
) {
    val palette = MaterialTheme.megu
    val shape = RoundedCornerShape(50)
    Row(
        modifier
            .height(MeguDims.Control)
            .clip(shape)
            .background(palette.surface)
            .border(1.dp, palette.elevated, shape)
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
                        onClick = { onSelect(index) }
                    )
                    .padding(horizontal = 20.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    label,
                    style = MaterialTheme.typography.labelLarge,
                    color = when {
                        on -> palette.onAccent
                        enabled -> palette.textSecondary
                        else -> palette.textSecondary.copy(alpha = 0.4f)
                    }
                )
            }
        }
    }
}

/**
 * A full-width segmented control for settings: every option gets an equal share of a dark track,
 * and the picked one sits on the quiet accent tint with bold text. (The Sub / Dub switch on the
 * player and details screens uses [SegmentedSelector], which is filled with the accent.)
 */
@Composable
fun SettingsSegmented(
    options: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 48.dp,
    labelSize: TextUnit = 16.sp
) {
    val palette = MaterialTheme.megu
    val shape = RoundedCornerShape(50)
    Row(
        modifier
            .fillMaxWidth()
            .height(height)
            .clip(shape)
            .background(palette.surface)
            .border(1.dp, palette.elevated, shape)
            .padding(3.dp)
    ) {
        options.forEachIndexed { index, label ->
            val on = index == selected
            Box(
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(shape)
                    .background(if (on) palette.accentContainer else Color.Transparent)
                    .selectable(
                        selected = on,
                        role = Role.RadioButton,
                        onClick = { onSelect(index) }
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    label,
                    style = MaterialTheme.typography.labelLarge,
                    fontSize = labelSize,
                    fontWeight = if (on) FontWeight.Bold else FontWeight.Medium,
                    color = if (on) palette.textPrimary else palette.textSecondary,
                    maxLines = 1
                )
            }
        }
    }
}

/** A filter / choice chip. Unpicked chips sit on the card colour, the picked one on the accent tint. */
@Composable
fun MeguChip(
    selected: Boolean,
    onClick: () -> Unit,
    label: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leadingIcon: (@Composable () -> Unit)? = null,
    trailingIcon: (@Composable () -> Unit)? = null
) {
    val palette = MaterialTheme.megu
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = label,
        modifier = modifier,
        enabled = enabled,
        leadingIcon = leadingIcon,
        trailingIcon = trailingIcon,
        shape = RoundedCornerShape(MeguDims.RadiusPill),
        colors = FilterChipDefaults.filterChipColors(
            containerColor = palette.card,
            labelColor = palette.textSecondary,
            selectedContainerColor = if (AppSettings.modernUi) palette.elevated else palette.accentContainer,
            selectedLabelColor = palette.textPrimary
        ),
        border = null
    )
}

/** Colours shared by every text field: a quiet filled box that gets an accent outline when focused. */
@Composable
fun meguFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedContainerColor = MaterialTheme.megu.surface,
    unfocusedContainerColor = MaterialTheme.megu.surface,
    focusedBorderColor = MaterialTheme.megu.accent,
    unfocusedBorderColor = MaterialTheme.megu.elevated,
    cursorColor = MaterialTheme.megu.accent,
    focusedPlaceholderColor = MaterialTheme.megu.textSecondary,
    unfocusedPlaceholderColor = MaterialTheme.megu.textSecondary
)

/** The corner shape of every text field. */
val MeguFieldShape: Shape
    get() = RoundedCornerShape(if (AppSettings.modernUi) 16.dp else MeguDims.RadiusCard)

/** iOS-style switch, as in BitChord: white thumb, grey track when off, green track when on. */
@Composable
fun meguSwitchColors(): SwitchColors {
    if (!AppSettings.modernUi) return SwitchDefaults.colors()
    val palette = MaterialTheme.megu
    return SwitchDefaults.colors(
        checkedThumbColor = Color.White,
        checkedTrackColor = palette.switchOn,
        checkedBorderColor = Color.Transparent,
        uncheckedThumbColor = Color.White,
        uncheckedTrackColor = palette.elevated,
        uncheckedBorderColor = Color.Transparent,
        disabledCheckedThumbColor = Color.White.copy(alpha = 0.6f),
        disabledCheckedTrackColor = palette.switchOn.copy(alpha = 0.4f),
        disabledCheckedBorderColor = Color.Transparent,
        disabledUncheckedThumbColor = Color.White.copy(alpha = 0.6f),
        disabledUncheckedTrackColor = palette.elevated.copy(alpha = 0.5f),
        disabledUncheckedBorderColor = Color.Transparent
    )
}

/**
 * The fill of a bottom sheet. Modern: BitChord's dark panel, slightly see-through so the page
 * behind it shows faintly. Legacy: the solid elevated colour it always had.
 */
@Composable
fun meguSheetColor(): Color {
    val palette = MaterialTheme.megu
    return if (AppSettings.modernUi) palette.surface.copy(alpha = 0.94f) else palette.elevated
}

/**
 * A dropdown menu. Modern: a large-radius, dark, slightly see-through panel like BitChord's
 * account popup. The stock menu draws itself from the theme's smallest corner shape and its
 * surface-container colour, so a local theme restyles just this menu and nothing around it.
 * Legacy: the stock menu, unchanged.
 */
@Composable
fun MeguDropdownMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    if (!AppSettings.modernUi) {
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = onDismissRequest,
            modifier = modifier,
            content = content
        )
        return
    }
    val palette = MaterialTheme.megu
    MaterialTheme(
        colorScheme = MaterialTheme.colorScheme.copy(surfaceContainer = palette.elevated.copy(alpha = 0.88f)),
        shapes = MaterialTheme.shapes.copy(extraSmall = RoundedCornerShape(24.dp)),
        typography = MaterialTheme.typography
    ) {
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = onDismissRequest,
            modifier = modifier,
            content = content
        )
    }
}
