package com.megu.phone.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.megu.phone.data.Account
import com.music.bitchord.ui.components.thumbnailBorder
import com.music.bitchord.ui.icons.SfIcons
import com.music.bitchord.ui.screens.Chevron
import com.music.bitchord.ui.screens.SettingsGroup

/**
 * The top card of Settings > Account & integrations: the MeguAnimes account (it replaces BitChord's
 * "Sign in with Google" card). Signed out, a tap starts the sign-in
 * ([com.music.bitchord.ui.navigation.AppRoute.MeguSignIn]); signed in, it opens the MeguAnimes page
 * (My List, progress, Sync now, Sign out). The card itself is [MeguAccountCard].
 */
@Composable
fun MeguAccountGroup(
    onSignIn: () -> Unit,
    onOpen: () -> Unit,
) {
    val signedIn = Account.isLinked
    SettingsGroup(
        footer = if (signedIn) null else "Sign in to keep your list and progress in step with meguanime.com.",
        topSpacing = 0.dp,
    ) {
        MeguAccountCard(onClick = if (signedIn) onOpen else onSignIn, showChevron = true)
    }
}

/**
 * BitChord's account card, for the MeguAnimes account: a round picture, the name in large type, a
 * line under it, and (optionally) a chevron. Same measurements as BitChord's own `AccountCard`
 * (52 dp picture, 14 dp padding). It draws no card of its own: put it inside a [SettingsGroup].
 * Used by Settings > Account & integrations ([MeguAccountGroup]) and by the MeguAnimes page.
 *
 * @param onClick what a tap does, or null for a card that is not tappable (signed in, on the MeguAnimes page).
 */
@Composable
fun MeguAccountCard(
    onClick: (() -> Unit)?,
    showChevron: Boolean,
) {
    val linked = Account.current
    val signedIn = Account.isLinked
    val avatar = linked?.avatar
    val name = linked?.name?.takeIf { it.isNotBlank() }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (signedIn && avatar != null) {
            AsyncImage(
                model = avatar,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(52.dp).clip(CircleShape).thumbnailBorder(CircleShape),
            )
        } else {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.outline),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    SfIcons.Person,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = if (signedIn) (name ?: "Signed in") else "Not signed in",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = if (signedIn) "MeguAnimes account" else "Tap to sign in to MeguAnimes",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (showChevron) {
            Spacer(Modifier.width(8.dp))
            Chevron()
        }
    }
}

/** BitChord's full-width hairline (its own copy is private to the account screen), used under the account card. */
@Composable
fun MeguFullWidthDivider() {
    HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outline)
}
