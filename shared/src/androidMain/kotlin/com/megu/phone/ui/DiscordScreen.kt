package com.megu.phone.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.megu.phone.data.AppSettings
import com.megu.phone.discord.DiscordAuth
import com.megu.phone.discord.DiscordConnection
import com.megu.phone.discord.DiscordPresence
import com.megu.phone.discord.PresenceFormat
import com.megu.phone.discord.PresenceKind
import com.megu.phone.discord.PresenceLinks
import kotlinx.coroutines.launch

/**
 * The Discord presence screen (Profile > Additional Settings > Customize), laid out like the
 * BitChord app: a round back button, a big title, the Discord account card, then sections of
 * icon rows (Rich presence, Presence, Buttons), a preview card and a Disconnect button.
 * The settings only decide what the card looks like; nothing is sent to Discord unless the
 * test button is pressed or a video is playing with the switch on.
 */
@Composable
actual fun DiscordScreen(onBack: () -> Unit) {
    val palette = MaterialTheme.megu
    val context = LocalContext.current
    var pickActivity by remember { mutableStateOf(false) }
    val hidden = AppSettings.discordHideTitle

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = MeguDims.ScreenPadding)
    ) {
        Spacer(Modifier.height(8.dp))
        Box(
            Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(palette.card)
                .clickable(role = Role.Button, onClick = onBack),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Back",
                tint = palette.textPrimary
            )
        }
        Spacer(Modifier.height(20.dp))
        Text(
            "Discord",
            style = MaterialTheme.typography.displaySmall,
            fontWeight = FontWeight.Bold,
            color = palette.textPrimary
        )
        Spacer(Modifier.height(20.dp))

        DiscordAccountCard()

        SectionLabel("Rich presence")
        GroupCard {
            PresenceRow(
                glyph = GlyphKind.Play,
                title = "Show what I'm watching",
                description = null,
                checked = AppSettings.discordEnabled,
                onChange = { AppSettings.changeDiscordEnabled(it) }
            )
            RowDivider()
            PresenceRow(
                glyph = GlyphKind.Tag,
                title = "Lead with the title",
                description = "Puts the anime title on the bold line instead of the episode.",
                checked = AppSettings.discordLeadTitle,
                onChange = { AppSettings.changeDiscordLeadTitle(it) },
                enabled = !hidden
            )
            RowDivider()
            PresenceRow(
                glyph = GlyphKind.Hide,
                title = "Hide the title",
                description = "Doesn't show the anime's name, cover or button, only the " +
                    "episode line.",
                checked = hidden,
                onChange = { AppSettings.changeDiscordHideTitle(it) }
            )
            RowDivider()
            PresenceRow(
                glyph = GlyphKind.Wave,
                title = "Show Sub / Dub",
                description = "Adds the audio language to the episode line.",
                checked = AppSettings.discordShowAudio,
                onChange = { AppSettings.changeDiscordShowAudio(it) }
            )
            RowDivider()
            PresenceRow(
                glyph = GlyphKind.Hd,
                title = "Show quality",
                description = "Adds the video quality, like 1080p, to the episode line.",
                checked = AppSettings.discordShowQuality,
                onChange = { AppSettings.changeDiscordShowQuality(it) }
            )
            RowDivider()
            PresenceRow(
                glyph = GlyphKind.Picture,
                title = "Show the anime cover",
                description = "Sends the cover's web address to Discord so it can show the " +
                    "picture. Off: only the MeguAnimes logo.",
                checked = AppSettings.discordShowCover,
                onChange = { AppSettings.changeDiscordShowCover(it) },
                enabled = !hidden
            )
        }
        HelperText(
            "Friends can see the anime you watch on your Discord profile. It works through " +
                "the Discord app on this phone, or through your Discord login above. The card " +
                "updates when the episode, position or play state changes, and it clears " +
                "when you leave the player. Off by default."
        )

        SectionLabel("Presence")
        GroupCard {
            ValueRow(
                glyph = GlyphKind.Tune,
                title = "Activity",
                value = PresenceKind.fromId(AppSettings.discordType).label,
                onClick = { pickActivity = true }
            )
        }

        SectionLabel("Buttons")
        GroupCard {
            PresenceRow(
                glyph = GlyphKind.Button,
                title = "Watch now button",
                description = "Opens the anime's page on meguanime.com.",
                checked = AppSettings.discordShowButton,
                onChange = { AppSettings.changeDiscordShowButton(it) },
                enabled = !hidden
            )
        }
        HelperText(
            "Discord may not show you your own button, but friends can see it. It's hidden " +
                "when the title is hidden."
        )

        SectionLabel("Preview")
        PresencePreview()

        SectionLabel("Test")
        GroupCard {
            Column(Modifier.padding(16.dp)) { DiscordTest() }
        }

        if (DiscordAuth.loggedIn) {
            Spacer(Modifier.height(24.dp))
            Box(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(palette.card)
                    .clickable(role = Role.Button) {
                        context.findActivity()?.let { DiscordAuth.logout(it) }
                    }
                    .padding(vertical = 22.dp),
                contentAlignment = Alignment.Center
            ) {
                Text("Disconnect", fontSize = 20.sp, color = palette.textPrimary)
            }
        }
        Spacer(Modifier.height(32.dp))
    }

    if (pickActivity) {
        AlertDialog(
            onDismissRequest = { pickActivity = false },
            title = { Text("Activity") },
            text = {
                Column {
                    PresenceKind.values().forEach { kind ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clickable(role = Role.RadioButton) {
                                    AppSettings.changeDiscordType(kind.id)
                                    pickActivity = false
                                }
                                .padding(vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(selected = AppSettings.discordType == kind.id, onClick = null)
                            Spacer(Modifier.width(12.dp))
                            Text(kind.label, fontSize = 18.sp)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { pickActivity = false }) { Text("Close") } }
        )
    }
}

/** The small grey section name above a card, like "RICH PRESENCE". */
/**
 * Who is signed in to Discord. Logging in is optional: the status also works through the
 * Discord app without it. Signing in opens Discord's own page in the browser, so the app never
 * sees the password. Disconnect sits at the bottom of the screen.
 */
@Composable
private fun DiscordAccountCard() {
    val palette = MaterialTheme.megu
    val context = LocalContext.current
    LaunchedEffect(Unit) { DiscordAuth.restore(context) }
    val profile = DiscordAuth.profile
    GroupCard {
        Column(Modifier.padding(16.dp)) {
            if (DiscordAuth.loggedIn) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(64.dp)) {
                        Box(
                            Modifier
                                .fillMaxSize()
                                .clip(CircleShape)
                                .background(palette.elevated)
                        ) {
                            val avatar = profile?.avatarUrl.orEmpty()
                            if (avatar.isNotBlank()) {
                                AsyncImage(
                                    model = avatar,
                                    contentDescription = "Your Discord picture",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }
                        Box(
                            Modifier
                                .align(Alignment.BottomEnd)
                                .size(20.dp)
                                .clip(CircleShape)
                                .background(palette.card)
                                .padding(4.dp)
                                .clip(CircleShape)
                                .background(
                                    if (DiscordAuth.connection == DiscordConnection.Connected) {
                                        palette.success
                                    } else {
                                        palette.textSecondary
                                    }
                                )
                        )
                    }
                    Spacer(Modifier.width(16.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            profile?.displayName ?: "Discord account",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (profile != null) {
                            Text(
                                "@" + profile.username,
                                style = MaterialTheme.typography.bodyLarge,
                                color = palette.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                when (DiscordAuth.connection) {
                    DiscordConnection.Connected -> Text(
                        "Connected to Discord",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                        color = palette.success
                    )
                    DiscordConnection.Connecting -> Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(10.dp))
                        Text(
                            "Connecting\u2026",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textSecondary
                        )
                    }
                    else -> Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "Connects when you start watching.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textSecondary,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = { context.findActivity()?.let { DiscordAuth.connect(it) } }) {
                            Text("Connect now")
                        }
                    }
                }
            } else {
                Text(
                    "Optional. Log in with your Discord account and MeguAnimes sends your " +
                        "status through it. Discord's own page opens in the browser, so the app " +
                        "never sees your password. That page lists exactly what you're allowing, " +
                        "including some friend and invite items that come bundled with sharing " +
                        "your status. You can log out at any time.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textSecondary
                )
                Spacer(Modifier.height(12.dp))
                if (DiscordAuth.loggingIn) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(10.dp))
                        Text(
                            "Waiting for Discord\u2026",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textSecondary,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = { DiscordAuth.cancelLogin() }) { Text("Cancel") }
                    }
                } else {
                    Button(
                        onClick = { context.findActivity()?.let { DiscordAuth.startLogin(it) } },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Log in with Discord") }
                }
            }
            if (DiscordAuth.message.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Text(
                    DiscordAuth.message,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (DiscordAuth.connection == DiscordConnection.Failed) {
                        MaterialTheme.colorScheme.error
                    } else {
                        palette.textSecondary
                    }
                )
            }
        }
    }
}

/** What the card will look like on Discord, with a made-up episode. */
@Composable
private fun PresencePreview() {
    val palette = MaterialTheme.megu
    val card = PresenceFormat.sample()
    val showCover = AppSettings.discordShowCover && !AppSettings.discordHideTitle
    val showButton = AppSettings.discordShowButton && !AppSettings.discordHideTitle
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(palette.card)
            .padding(16.dp)
    ) {
        Text(
            card.heading.uppercase(),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = palette.textPrimary
        )
        Spacer(Modifier.height(14.dp))
        Row {
            Box(
                Modifier
                    .size(84.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (showCover) palette.elevated else palette.accent),
                contentAlignment = Alignment.Center
            ) {
                if (showCover) {
                    Text(
                        "Cover",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.textSecondary
                    )
                } else {
                    Text(
                        "M",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = palette.onAccent
                    )
                }
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                card.details?.let {
                    Text(
                        it,
                        fontSize = 20.sp,
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                card.state?.let {
                    Text(
                        it,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = palette.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.height(10.dp))
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(palette.elevated)
                ) {
                    Box(
                        Modifier
                            .fillMaxWidth(0.04f)
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(palette.accent)
                    )
                }
                Spacer(Modifier.height(6.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("0:42", style = MaterialTheme.typography.bodyMedium, color = palette.textSecondary)
                    Text("23:42", style = MaterialTheme.typography.bodyMedium, color = palette.textSecondary)
                }
            }
        }
        if (showButton) {
            Spacer(Modifier.height(14.dp))
            Box(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(palette.elevated)
                    .padding(vertical = 14.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(PresenceLinks.BUTTON_LABEL, fontSize = 18.sp, color = palette.textPrimary)
            }
        }
    }
}

/** Sends the preview card to the user's own Discord profile once, and clears it again. */
@Composable
private fun DiscordTest() {
    val palette = MaterialTheme.megu
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var message by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    Text(
        "Sends the card above to your Discord profile once, so you can check how it looks " +
            "(through your Discord login when you're logged in, otherwise through the Discord " +
            "app). The test has no cover picture or button; the real status does.",
        style = MaterialTheme.typography.bodySmall,
        color = palette.textSecondary
    )
    Spacer(Modifier.height(12.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Button(
            enabled = !busy,
            onClick = {
                busy = true
                message = "Contacting Discord\u2026"
                scope.launch {
                    message = DiscordPresence.showTest(context.findActivity(), PresenceFormat.sample())
                    busy = false
                }
            }
        ) { Text("Send test status") }
        OutlinedButton(
            enabled = !busy,
            onClick = {
                busy = true
                message = "Contacting Discord\u2026"
                scope.launch {
                    message = DiscordPresence.clear(context.findActivity())
                    busy = false
                }
            }
        ) { Text("Clear") }
    }
    if (message.isNotEmpty()) {
        Spacer(Modifier.height(8.dp))
        Text(message, style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
    }
    Spacer(Modifier.height(16.dp))
    HorizontalDivider(color = palette.elevated)
    Spacer(Modifier.height(12.dp))
    // Lets you check the "Watch now" link in your browser, using Overgeared as the example.
    val exampleLink = PresenceLinks.watchUrl(212888, "Temppal: Item no Chikara").orEmpty()
    Text(
        "The Watch now button opens a link like this one (Overgeared):",
        style = MaterialTheme.typography.bodySmall,
        color = palette.textSecondary
    )
    Spacer(Modifier.height(4.dp))
    Text(exampleLink, style = MaterialTheme.typography.bodySmall, color = palette.textPrimary)
    Spacer(Modifier.height(8.dp))
    OutlinedButton(
        onClick = {
            try {
                context.startActivity(
                    Intent(Intent.ACTION_VIEW, Uri.parse(exampleLink))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            } catch (t: Throwable) {
                message = "Couldn't open the browser."
            }
        }
    ) { Text("Open example link") }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
