package com.megu.phone.ui

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.megu.phone.data.Account
import com.megu.phone.data.LinkPoll
import com.megu.phone.data.LinkSession
import com.music.bitchord.ui.screens.RowDivider
import com.music.bitchord.ui.screens.SettingsGroup
import com.music.bitchord.ui.screens.SettingsRow
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay

/**
 * Signs this phone in to meguanime.com with the "link a device" flow ([Account.startLink] and
 * [Account.poll]): the page shows a short code, you type it on meguanime.com/tv, and this page
 * signs in by itself as soon as the site approves it. Drawn from BitChord's own Settings pieces
 * ([com.music.bitchord.ui.navigation.AppRoute.MeguSignIn]).
 */
@Composable
fun MeguSignInPage(
    contentPadding: PaddingValues,
    /** Called once after a successful sign-in; the caller goes back a page. */
    onDone: () -> Unit,
) {
    val context = LocalContext.current
    var session by remember { mutableStateOf<LinkSession?>(null) }
    var problem by remember { mutableStateOf<String?>(null) }
    var attempt by remember { mutableIntStateOf(0) }

    // One run per code: ask for a code, then check every few seconds until it is approved or ends.
    LaunchedEffect(attempt) {
        session = null
        problem = null
        val s = try {
            Account.startLink()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            problem = "Couldn't reach meguanime.com. Check your connection and try again."
            return@LaunchedEffect
        }
        session = s
        var wait = s.intervalMs
        while (true) {
            delay(wait)
            if (System.currentTimeMillis() > s.expiresAt) {
                problem = "This code has expired."
                return@LaunchedEffect
            }
            val result: LinkPoll = try {
                Account.poll(s)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                LinkPoll.Pending
            }
            when (result) {
                is LinkPoll.Approved -> {
                    Account.signIn(result)
                    onDone()
                    return@LaunchedEffect
                }
                LinkPoll.Expired -> {
                    problem = "This code has expired."
                    return@LaunchedEffect
                }
                LinkPoll.SlowDown -> wait = (wait + 2_000L).coerceAtMost(30_000L)
                LinkPoll.Pending -> Unit
            }
        }
    }

    val current = session
    val failure = problem

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(contentPadding),
    ) {
        when {
            failure != null -> SettingsGroup(topSpacing = 0.dp) {
                SettingsRow(title = failure)
                RowDivider()
                SettingsRow(title = "Get a new code", onClick = { attempt++ })
            }

            current == null -> SettingsGroup(topSpacing = 0.dp) {
                SettingsRow(title = "Getting a code…")
            }

            else -> {
                SettingsGroup(
                    header = "Your code",
                    footer = "Open meguanime.com/tv, sign in there and type this code. " +
                        "This page signs you in as soon as you do.",
                    topSpacing = 0.dp,
                ) {
                    Text(
                        text = current.userCode,
                        style = MaterialTheme.typography.displaySmall,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 4.sp,
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 28.dp),
                    )
                    RowDivider()
                    SettingsRow(
                        title = "Open meguanime.com/tv",
                        onClick = { openSite(context, current.verifyUrl) },
                    )
                    RowDivider()
                    SettingsRow(
                        title = "Copy code",
                        onClick = { copyCode(context, current.userCode) },
                    )
                }
            }
        }
    }
}

/** Only ever opens meguanime.com: the address comes from the site's answer, so it is checked first. */
private fun openSite(context: Context, url: String) {
    val safe = url.takeIf { it == "https://meguanime.com" || it.startsWith("https://meguanime.com/") }
        ?: Account.DEFAULT_VERIFY_URL
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(safe)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (e: ActivityNotFoundException) {
        // No browser on the phone: the code stays on screen to type elsewhere.
    }
}

private fun copyCode(context: Context, code: String) {
    val manager = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    manager.setPrimaryClip(ClipData.newPlainText("MeguAnimes code", code))
}
