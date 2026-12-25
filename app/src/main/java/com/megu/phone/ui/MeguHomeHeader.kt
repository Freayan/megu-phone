package com.megu.phone.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.music.bitchord.R

/**
 * MeguAnimes' own mark at the top left of Home: the Megumin picture and the
 * name beside it. It stands in for BitChord's three-line wordmark while the
 * music features are hidden ([MeguMusic.HIDE]); `HomeScreen` draws it through
 * its `titleContent` slot and gives it the wordmark's spacing.
 *
 * The row is as tall as the wordmark was (the heading's font size times 0.9,
 * as BitChord's `HomeTitle` computes it), so nothing under it moves and the
 * mark stays level with the profile button in the bar.
 */
@Composable
fun MeguHomeHeader(modifier: Modifier = Modifier) {
    val rowHeight = with(LocalDensity.current) {
        (MaterialTheme.typography.displayLarge.fontSize * 0.9f).toDp()
    }
    Column(modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(rowHeight),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Image(
                painter = painterResource(R.drawable.megu_logo),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier.height(44.dp),
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text = "MeguAnimes",
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Bold,
                ),
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        // MeguAnimes change: in December, the way into the year recap.
        AnimeYearButton(Modifier.padding(top = 10.dp))
    }
}
