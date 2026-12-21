package com.megu.phone.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.music.bitchord.R
import com.music.bitchord.ui.onboarding.BackButton
import com.music.bitchord.ui.onboarding.PillButton
import com.music.bitchord.ui.onboarding.Title

/**
 * The MeguAnimes version of BitChord's two welcome pages, shown while [com.megu.phone.MeguMusic.HIDE]
 * is on. They are drawn by BitChord's own `OnboardingScreen` (the moving mesh, the slide between the
 * pages, the dark look, the buttons), so the look and the animation are BitChord's: only what stands
 * on the pages is Megu's (the owner's mockup `mockup-welcome-pages.png`).
 *
 * Page 1: the Megumin picture, the title, one line and Next. BitChord's name field is for Listen
 * Together, which is hidden, so there is none.
 */
@Composable
fun ColumnScope.MeguWelcomePage(onNext: () -> Unit) {
    Spacer(Modifier.height(56.dp))
    Image(
        painter = painterResource(R.drawable.megu_logo),
        contentDescription = null,
        contentScale = ContentScale.Fit,
        modifier = Modifier.size(width = 44.dp, height = 52.dp),
    )
    Spacer(Modifier.height(24.dp))
    Title(stringResource(R.string.megu_welcome_title))

    Spacer(Modifier.weight(1f))

    Text(
        text = stringResource(R.string.megu_welcome_body),
        style = MaterialTheme.typography.bodyLarge,
        fontSize = 17.sp,
        lineHeight = 23.sp,
        color = Color.White.copy(alpha = 0.72f),
        modifier = Modifier.padding(start = 4.dp),
    )
    Spacer(Modifier.height(28.dp))
    PillButton(
        label = stringResource(R.string.onboarding_next),
        onClick = onNext,
        primary = true,
    )
    Spacer(Modifier.height(16.dp))
}

/** Page 2: sign in to the MeguAnimes account, or skip. Laid out like BitChord's `ConnectPage`. */
@Composable
fun ColumnScope.MeguWelcomeSignInPage(
    onBack: () -> Unit,
    onSignIn: () -> Unit,
    onSkip: () -> Unit,
) {
    Spacer(Modifier.height(16.dp))
    BackButton(onBack)
    Spacer(Modifier.height(20.dp))
    Title(stringResource(R.string.megu_welcome_connect_title))
    Spacer(Modifier.height(14.dp))
    Text(
        text = stringResource(R.string.megu_welcome_connect_body),
        style = MaterialTheme.typography.bodyLarge,
        fontSize = 17.sp,
        lineHeight = 23.sp,
        color = Color.White.copy(alpha = 0.72f),
    )

    Spacer(Modifier.weight(1f))

    PillButton(
        label = stringResource(R.string.megu_welcome_sign_in),
        onClick = onSignIn,
        primary = true,
    )
    Spacer(Modifier.height(12.dp))
    PillButton(
        label = stringResource(R.string.onboarding_skip_sign_in),
        onClick = onSkip,
        primary = false,
    )
    Spacer(Modifier.height(16.dp))
}
