package com.megu.phone.player

import android.content.Context
import android.content.res.Configuration
import android.graphics.Color as AndroidColor
import android.os.SystemClock
import android.view.Gravity
import android.view.SurfaceView
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.tween
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import com.music.bitchord.ui.player.MeguTransportRow
import com.music.bitchord.ui.player.ThinSlider
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.CaptionStyleCompat
import androidx.media3.ui.SubtitleView
import com.music.bitchord.R
import com.megu.phone.data.Progress
import com.megu.phone.ui.EpisodeDownloadButton
import com.megu.phone.data.AppSettings
import com.megu.phone.ui.PlayerEpisodeRow
import com.megu.phone.ui.MeguDims
import com.megu.phone.ui.OnImage
import com.megu.phone.ui.SegmentedSelector
import com.megu.phone.ui.megu
import com.megu.phone.ui.rememberNotificationAsker
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull

// ===================================================================== video

/** Video surface + subtitle layer, drawn without the stock PlayerView controls. */
@OptIn(UnstableApi::class)
class VideoHostView(context: Context) : FrameLayout(context) {
    val aspect = AspectRatioFrameLayout(context)
    val surface = SurfaceView(context)
    val subtitles = SubtitleView(context)

    init {
        setBackgroundColor(AndroidColor.BLACK)
        aspect.setAspectRatio(16f / 9f)
        aspect.addView(
            surface,
            FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        )
        addView(
            aspect,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
                Gravity.CENTER
            )
        )
        subtitles.setStyle(
            CaptionStyleCompat(
                AndroidColor.WHITE,
                AndroidColor.TRANSPARENT,
                AndroidColor.TRANSPARENT,
                CaptionStyleCompat.EDGE_TYPE_OUTLINE,
                AndroidColor.BLACK,
                null
            )
        )
        subtitles.setApplyEmbeddedStyles(false)
        subtitles.setFractionalTextSize(SubtitleView.DEFAULT_TEXT_SIZE_FRACTION * 1.1f)
        addView(
            subtitles,
            FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        )
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun VideoSurface(c: PlayerController) {
    AndroidView(
        modifier = Modifier.fillMaxSize(),
        factory = { ctx ->
            VideoHostView(ctx).also { c.exo.setVideoSurfaceView(it.surface) }
        },
        update = { v ->
            v.aspect.setAspectRatio(c.videoAspect)
            v.subtitles.setCues(c.cues)
        },
        onRelease = { v ->
            if (!c.released) c.exo.clearVideoSurfaceView(v.surface)
        }
    )
}

// ==================================================================== screen

@OptIn(UnstableApi::class)
@Composable
fun PlayerScreen(c: PlayerController) {
    val landscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE

    LaunchedEffect(landscape) { c.setImmersive(landscape) }
    BackHandler(enabled = landscape) { c.exitFullscreen() }
    BackHandler(enabled = c.menu != null) { c.menu = null }

    Box(
        Modifier
            .fillMaxSize()
            .background(if (landscape) OnImage.videoBackdrop else MaterialTheme.colorScheme.background)
    ) {
        Column(Modifier.fillMaxSize()) {
            if (!landscape && !c.inPip) {
                Spacer(
                    Modifier
                        .fillMaxWidth()
                        .windowInsetsTopHeight(WindowInsets.statusBars)
                        .background(OnImage.videoBackdrop)
                )
            }
            val videoModifier =
                if (landscape || c.inPip) Modifier.fillMaxSize()
                else Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
            Box(videoModifier.background(OnImage.videoBackdrop)) {
                VideoSurface(c)
                if (!c.inPip) PlayerOverlay(c, landscape)
            }
            if (!landscape && !c.inPip) {
                EpisodePanel(c, Modifier.weight(1f))
            }
        }

        if (c.menu != null && !c.inPip) {
            Box(
                Modifier
                    .fillMaxSize()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { c.menu = null }
            )
            SettingsMenu(
                c = c,
                modifier = if (landscape) {
                    Modifier
                        .align(Alignment.CenterEnd)
                        .padding(16.dp)
                        .width(300.dp)
                        .heightIn(max = 300.dp)
                } else {
                    Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(12.dp)
                        .heightIn(max = 380.dp)
                }
            )
        }
    }
}

// =================================================================== overlay

private fun formatTime(ms: Long): String {
    val total = (ms / 1000).coerceAtLeast(0L)
    val h = total / 3600
    val m = (total % 3600) / 60
    val s = total % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
}

@Composable
private fun PlayerOverlay(c: PlayerController, landscape: Boolean) {
    var visible by remember { mutableStateOf(true) }
    var tick by remember { mutableIntStateOf(0) }
    var dragging by remember { mutableStateOf<Float?>(null) }
    var flashSide by remember { mutableIntStateOf(0) }
    var flashTick by remember { mutableIntStateOf(0) }
    // Lock: ignores every touch until you tap the little unlock button.
    var locked by remember { mutableStateOf(false) }
    var lockHint by remember { mutableStateOf(false) }
    var lockTick by remember { mutableIntStateOf(0) }
    // When the last press-and-hold (2x speed) ended, so the finger lift is not taken as a tap.
    var holdEndedAt by remember { mutableLongStateOf(0L) }

    // Hide the controls 3.5 s after the last touch while playing.
    LaunchedEffect(visible, c.playing, c.menu, dragging != null, tick) {
        if (visible && c.playing && c.menu == null && dragging == null) {
            delay(3500)
            visible = false
        }
    }
    LaunchedEffect(flashTick) {
        if (flashSide != 0) {
            delay(650)
            flashSide = 0
        }
    }
    // While locked, the unlock button shows after a tap and hides again after 2.5 s.
    LaunchedEffect(lockHint, lockTick) {
        if (lockHint) {
            delay(2500)
            lockHint = false
        }
    }

    Box(Modifier.fillMaxSize()) {
        // Touch layer: tap = show/hide controls, double-tap left/right = seek 10 s,
        // press and hold = 2x speed until you let go.
        Box(
            Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectTapGestures(
                        onPress = {
                            if (AppSettings.holdFor2x && !locked && c.playing && c.menu == null) {
                                // Still pressed after 450 ms? Then it is a hold, not a tap.
                                val letGo = withTimeoutOrNull(450L) { tryAwaitRelease() }
                                if (letGo == null) {
                                    c.startBoost()
                                    try {
                                        tryAwaitRelease()
                                    } finally {
                                        c.endBoost()
                                        holdEndedAt = SystemClock.uptimeMillis()
                                    }
                                }
                            }
                        },
                        onTap = {
                            if (SystemClock.uptimeMillis() - holdEndedAt > 700L) {
                                if (locked) {
                                    lockHint = true
                                    lockTick++
                                } else {
                                    visible = !visible
                                    tick++
                                }
                            }
                        },
                        onDoubleTap = { offset ->
                            if (!locked && SystemClock.uptimeMillis() - holdEndedAt > 700L) {
                                val left = offset.x < size.width / 2f
                                c.seekBy(if (left) -10_000L else 10_000L)
                                flashSide = if (left) -1 else 1
                                flashTick++
                            }
                        }
                    )
                }
        )

        // BitChord look (step 5b): the same fade (in 200 ms, out 300 ms) and the same
        // top-to-bottom gradient as BitChord's own full-screen video player, in place of
        // one flat dark veil.
        AnimatedVisibility(
            visible = visible && c.error == null && !locked,
            enter = fadeIn(tween(200)),
            exit = fadeOut(tween(300))
        ) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0f to Color.Black.copy(alpha = 0.62f),
                            0.30f to Color.Transparent,
                            0.55f to Color.Transparent,
                            1f to Color.Black.copy(alpha = 0.78f)
                        )
                    )
            ) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .then(if (landscape) Modifier.displayCutoutPadding() else Modifier)
                        .padding(
                            horizontal = if (landscape) 24.dp else 16.dp,
                            vertical = if (landscape) 16.dp else 8.dp
                        )
                ) {
                    TopBar(
                        c = c,
                        landscape = landscape,
                        onTouch = { tick++ },
                        onLock = {
                            locked = true
                            visible = false
                            lockHint = true
                            lockTick++
                        }
                    )
                    CenterControls(c, landscape = landscape, onTouch = { tick++ })
                    BottomBar(
                        c = c,
                        dragging = dragging,
                        onDrag = { dragging = it; tick++ },
                        onDragEnd = {
                            dragging?.let { c.seekTo(it.toLong()) }
                            dragging = null
                        }
                    )
                }
            }
        }

        // Shown while you hold the screen for 2x speed.
        if (c.boosting) {
            // BitChord's small glass label (as its video quality box): 38 % black, rounded 8,
            // bold 11 sp type with a little letter spacing.
            Box(
                Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = if (visible) 56.dp else 16.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color.Black.copy(alpha = 0.38f))
                    .padding(horizontal = 12.dp, vertical = 7.dp)
            ) {
                Text(
                    "2× speed",
                    color = Color.White.copy(alpha = 0.85f),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.4.sp
                )
            }
        }

        // The only touchable thing while locked.
        AnimatedVisibility(
            visible = locked && lockHint,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = 24.dp)
        ) {
            // Same glass as the corner buttons, larger because it is the only touch target.
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color.Black.copy(alpha = 0.38f))
                    .clickable {
                        locked = false
                        lockHint = false
                        visible = true
                        tick++
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painterResource(R.drawable.megu_ic_lock_open),
                    contentDescription = "Unlock controls",
                    tint = Color.White,
                    modifier = Modifier.size(26.dp)
                )
            }
        }

        // Spinner while the controls are hidden.
        if ((c.loading || c.buffering) && !(visible && c.error == null) && c.error == null) {
            // BitChord's video spinner: white, 3 dp stroke, 36 dp.
            CircularProgressIndicator(
                Modifier
                    .align(Alignment.Center)
                    .size(36.dp),
                color = Color.White,
                strokeWidth = 3.dp
            )
        }

        // "Skip intro" / "Skip ending": a glass pill (38 % black, hairline rim) in BitChord's
        // type, in place of the stock filled button. It rides above the scrubber while the
        // controls are up.
        val skip = c.skipInfo()
        if (skip != null && c.error == null && !locked) {
            val pill = RoundedCornerShape(50)
            Box(
                Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 24.dp, bottom = if (visible) 84.dp else 16.dp)
                    .clip(pill)
                    .background(Color.Black.copy(alpha = 0.38f))
                    .border(1.dp, Color.White.copy(alpha = 0.28f), pill)
                    .clickable { c.seekTo(skip.toMs) }
                    .padding(horizontal = 18.dp, vertical = 9.dp)
            ) {
                Text(
                    skip.label,
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
            }
        }

        // Double-tap flash, in the same glass.
        if (flashSide != 0) {
            Box(
                Modifier
                    .align(if (flashSide < 0) Alignment.CenterStart else Alignment.CenterEnd)
                    .padding(horizontal = 40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color.Black.copy(alpha = 0.38f))
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                Text(
                    if (flashSide < 0) "−10 s" else "+10 s",
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        // Diagnostics: one small line, only while something loads, buffers or has failed.
        if (c.diag.isNotEmpty() && (c.loading || c.buffering || c.error != null)) {
            val server = c.servers.getOrNull(c.serverIndex)?.label ?: "-"
            val ahead = c.exo.totalBufferedDuration / 1000
            Text(
                "$server | ${ahead}s buffered | ${c.diag}",
                color = OnImage.contentMuted,
                fontSize = 10.sp,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 12.dp, bottom = 4.dp)
            )
        }

        // Error
        val err = c.error
        if (err != null) {
            Column(
                Modifier
                    .align(Alignment.Center)
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(err, color = OnImage.content, textAlign = TextAlign.Center)
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Button(onClick = { c.retry() }) { Text("Try again") }
                    if (c.tvMode) {
                        OutlinedButton(onClick = { c.tvNextSource() }) { Text("Change source") }
                    } else {
                        OutlinedButton(onClick = { c.activity.finish() }) { Text("Close") }
                    }
                }
                if (c.tvMode) {
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(onClick = { c.activity.finish() }) { Text("Close") }
                }
            }
        }
    }
}

/** BitChord's corner button (as in its full-screen video player): 30 dp, rounded 8, 38 % black. */
@Composable
private fun CornerButton(painter: Painter, contentDescription: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(30.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(Color.Black.copy(alpha = 0.38f))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painter = painter,
            contentDescription = contentDescription,
            tint = Color.White,
            modifier = Modifier.size(22.dp)
        )
    }
}

@Composable
private fun androidx.compose.foundation.layout.BoxScope.TopBar(
    c: PlayerController,
    landscape: Boolean,
    onTouch: () -> Unit,
    onLock: () -> Unit
) {
    val epTitle = c.epMeta[c.episode]?.title
    val line = "Episode ${c.episode}" +
        (if (epTitle != null) " · $epTitle" else "") +
        (if (c.dub) " · Dub" else "") +
        (if (c.offline) " · Downloaded" else "")
    Row(
        Modifier
            .align(Alignment.TopStart)
            .fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        CornerButton(
            painter = rememberVectorPainter(Icons.AutoMirrored.Filled.ArrowBack),
            contentDescription = "Back",
            onClick = { c.activity.onBackPressedDispatcher.onBackPressed() }
        )
        // Title and subtitle in BitChord's video-player type: 18 / 14 sp, white and 70 % white.
        // A little smaller in the short portrait box so two lines still fit.
        Column(
            Modifier
                .weight(1f)
                .padding(horizontal = 6.dp)
        ) {
            Text(
                c.anime?.title ?: "",
                color = Color.White,
                fontSize = if (landscape) 18.sp else 15.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                line,
                color = Color.White.copy(alpha = 0.7f),
                fontSize = if (landscape) 14.sp else 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        CornerButton(
            painter = painterResource(R.drawable.megu_ic_lock),
            contentDescription = "Lock controls",
            onClick = onLock
        )
        if (c.pipSupported) {
            CornerButton(
                painter = painterResource(R.drawable.megu_ic_pip),
                contentDescription = "Picture in picture",
                onClick = { c.enterPip(force = true) }
            )
        }
        // Full screen sits up here with the other corner buttons, as in BitChord's player.
        CornerButton(
            painter = painterResource(
                if (landscape) R.drawable.megu_ic_fullscreen_exit else R.drawable.megu_ic_fullscreen
            ),
            contentDescription = "Fullscreen",
            onClick = {
                if (landscape) c.exitFullscreen() else c.enterFullscreen()
                onTouch()
            }
        )
        CornerButton(
            painter = rememberVectorPainter(Icons.Filled.Settings),
            contentDescription = "Settings",
            onClick = {
                c.menu = MenuPage.Main
                onTouch()
            }
        )
    }
}

/**
 * BitChord's own transport (previous, the play/pause morph, next), in the middle of the
 * picture and no wider than 420 dp, as BitChord's full-screen video player places it.
 * The glyphs, springs, press discs and haptics are BitChord's `TransportRow`.
 */
@Composable
private fun androidx.compose.foundation.layout.BoxScope.CenterControls(
    c: PlayerController,
    landscape: Boolean,
    onTouch: () -> Unit
) {
    Box(
        Modifier
            .align(Alignment.Center)
            .widthIn(max = 420.dp)
    ) {
        MeguTransportRow(
            isPlaying = c.playing,
            isLoading = c.loading || c.buffering,
            previousEnabled = c.prevEpisode() != null,
            nextEnabled = c.nextEpisode() != null,
            onPrevious = { c.playPrevious(); onTouch() },
            onPlayPause = { c.togglePlay(); onTouch() },
            onNext = { c.playNext(); onTouch() },
            // The portrait picture is only about 200 dp tall: BitChord's smaller transport.
            compact = !landscape
        )
    }
}

/**
 * BitChord's scrubber: the hairline bar with no knob that thickens under the finger
 * (`ThinSlider`), with the elapsed time under its left end and the time left under its
 * right end, in BitChord's label type and 55 % white.
 */
@Composable
private fun androidx.compose.foundation.layout.BoxScope.BottomBar(
    c: PlayerController,
    dragging: Float?,
    onDrag: (Float) -> Unit,
    onDragEnd: () -> Unit
) {
    val duration = maxOf(c.durationMs, 1L).toFloat()
    val shown = (dragging ?: c.positionMs.toFloat()).coerceIn(0f, duration)
    Column(
        Modifier
            .align(Alignment.BottomCenter)
            .fillMaxWidth()
    ) {
        // ThinSlider speaks in fractions (0 to 1); the player speaks in milliseconds.
        ThinSlider(
            value = shown / duration,
            onValueChange = { onDrag(it * duration) },
            onValueChangeFinished = onDragEnd
        )
        // The slider's touch box reaches well past the drawn bar, so the times are
        // pulled back up under it (BitChord lifts its own by 9 dp).
        Row(
            Modifier
                .fillMaxWidth()
                .offset(y = (-9).dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                formatTime(shown.toLong()),
                color = Color.White.copy(alpha = 0.55f),
                style = MaterialTheme.typography.labelMedium
            )
            Text(
                "-" + formatTime((duration - shown).toLong()),
                color = Color.White.copy(alpha = 0.55f),
                style = MaterialTheme.typography.labelMedium
            )
        }
    }
}

// ===================================================================== menu

@Composable
private fun SettingsMenu(c: PlayerController, modifier: Modifier) {
    val page = c.menu ?: return
    Surface(
        modifier = modifier,
        color = MaterialTheme.megu.elevated.copy(alpha = 0.97f),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(
            Modifier
                .padding(vertical = 8.dp)
                .verticalScroll(rememberScrollState())
        ) {
            if (page != MenuPage.Main) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clickable { c.menu = MenuPage.Main }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = MaterialTheme.megu.textPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        when (page) {
                            MenuPage.Quality -> "Quality"
                            MenuPage.Speed -> "Speed"
                            MenuPage.Subtitles -> "Subtitles"
                            MenuPage.Audio -> "Audio"
                            MenuPage.Server -> if (c.tvMode) "Source" else "Server"
                            MenuPage.Main -> ""
                        },
                        color = MaterialTheme.megu.textPrimary,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            when (page) {
                MenuPage.Main -> {
                    MenuRow("Quality", c.qualityLabel()) { c.menu = MenuPage.Quality }
                    MenuRow("Speed", speedLabel(c.speed)) { c.menu = MenuPage.Speed }
                    MenuRow("Subtitles", c.subtitleLabel()) { c.menu = MenuPage.Subtitles }
                    MenuRow("Audio", c.audioLabel()) { c.menu = MenuPage.Audio }
                    if (c.tvMode) {
                        MenuRow("Source", c.tvSourceLabel()) { c.menu = MenuPage.Server }
                    } else if (c.servers.size > 1) {
                        val s = c.servers.getOrNull(c.serverIndex)
                        MenuRow("Server", s?.label ?: "") { c.menu = MenuPage.Server }
                    }
                    // MeguAnimes change: the engine switch lives here, where a frozen video is.
                    MenuRow("Player", if (c.tvMode) "Current" else "Old") { c.switchEngine() }
                }
                MenuPage.Quality -> {
                    if (c.videoOptions.size <= 1) {
                        InfoText("This stream only offers automatic quality.")
                    }
                    c.videoOptions.forEach { o ->
                        OptionRow(o.label, o.selected) {
                            c.selectVideo(o)
                            c.menu = null
                        }
                    }
                }
                MenuPage.Speed -> {
                    listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f).forEach { v ->
                        OptionRow(speedLabel(v), c.speed == v) {
                            c.changeSpeed(v)
                            c.menu = null
                        }
                    }
                }
                MenuPage.Subtitles -> {
                    val server = c.servers.getOrNull(c.serverIndex)
                    if (c.textOptions.size <= 1) {
                        InfoText(
                            if (server != null && server.hardsub)
                                "This server has subtitles built into the video."
                            else
                                "No subtitle tracks for this stream."
                        )
                    }
                    c.textOptions.forEach { o ->
                        OptionRow(o.label, o.selected) {
                            c.selectText(o)
                            c.menu = null
                        }
                    }
                }
                MenuPage.Audio -> {
                    val canDub = c.dubAvailable()
                    OptionRow("Japanese (Sub)", !c.dub) {
                        c.switchLanguage(false)
                        c.menu = null
                    }
                    if (canDub || c.dub) {
                        OptionRow("English (Dub)", c.dub) {
                            c.switchLanguage(true)
                            c.menu = null
                        }
                    } else {
                        InfoText("No English dub for this episode.")
                    }
                    if (c.audioOptions.size > 1) {
                        InfoText("Audio tracks in this stream")
                        c.audioOptions.forEach { o ->
                            OptionRow(o.label, o.selected) {
                                c.selectAudio(o)
                                c.menu = null
                            }
                        }
                    }
                }
                MenuPage.Server -> if (c.tvMode) {
                    OptionRow("Auto", c.tvSourceKey == null) {
                        c.tvPickSource(null)
                        c.menu = null
                    }
                    OptionRow("Next source", false) {
                        c.tvNextSource()
                        c.menu = null
                    }
                    c.tvSources().forEach { (key, label) ->
                        OptionRow(label, c.tvSourceKey == key) {
                            c.tvPickSource(key)
                            c.menu = null
                        }
                    }
                } else {
                    c.servers.forEachIndexed { i, s ->
                        OptionRow(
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

private fun speedLabel(v: Float): String =
    if (v == 1f) "Normal" else v.toString().removeSuffix(".0") + "x"

@Composable
private fun MenuRow(title: String, value: String, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, color = MaterialTheme.megu.textPrimary, modifier = Modifier.weight(1f))
        Text(value, color = MaterialTheme.megu.textSecondary, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun OptionRow(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(24.dp)) {
            if (selected) {
                Icon(
                    Icons.Filled.Check,
                    contentDescription = "Selected",
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Text(
            label,
            color = if (selected) MaterialTheme.megu.accentText else MaterialTheme.megu.textPrimary
        )
    }
}

@Composable
private fun InfoText(text: String) {
    Text(
        text,
        color = MaterialTheme.megu.textSecondary,
        style = MaterialTheme.typography.bodySmall,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
    )
}

// ============================================================ episode panel

@Composable
private fun EpisodePanel(c: PlayerController, modifier: Modifier) {
    val palette = MaterialTheme.megu
    val listState = rememberLazyListState()
    val index = c.episodes.indexOf(c.episode)
    // Two items (details, "Episodes" header) sit above the first episode.
    LaunchedEffect(c.episode, c.episodes.size) {
        if (index >= 0) listState.animateScrollToItem(index + 2)
    }
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val askNotifications = rememberNotificationAsker()

    val progressByEpisode = remember(c.animeId, c.episode, c.dub, c.episodes) {
        c.episodes.associateWith { Progress.fraction(c.animeId, it, c.dub) }
    }
    val watched = remember(c.animeId, c.episode, c.episodes) {
        c.episodes.filter { Progress.isWatched(c.animeId, it) }.toSet()
    }

    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        state = listState,
        contentPadding = PaddingValues(bottom = navBottom + 16.dp)
    ) {
        item(key = "info") {
            val meta = c.epMeta[c.episode]
            val details = listOfNotNull(
                "Episode ${c.episode}",
                meta?.runtime?.let { "$it min" },
                if (c.dub) "Dub" else "Sub",
                if (c.offline) "Downloaded" else null
            ).joinToString(" • ")
            Column(Modifier.padding(horizontal = MeguDims.ScreenPadding, vertical = 12.dp)) {
                Text(
                    c.anime?.title ?: "",
                    color = palette.textPrimary,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    details,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.textPrimary
                )
                if (!meta?.title.isNullOrBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        meta?.title ?: "",
                        color = palette.textPrimary,
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                val overview = meta?.overview
                if (overview != null) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        overview,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (c.lang?.hasDub == true) {
                    Spacer(Modifier.height(12.dp))
                    SegmentedSelector(
                        options = listOf("Sub", "Dub"),
                        selected = if (c.dub) 1 else 0,
                        onSelect = { c.switchLanguage(it == 1) },
                        isEnabled = { it == 0 || c.dubAvailable() || c.dub }
                    )
                }
            }
        }
        item(key = "episodes-header") {
            Column {
                HorizontalDivider(
                    Modifier.padding(horizontal = MeguDims.ScreenPadding),
                    color = palette.elevated
                )
                Text(
                    "Episodes",
                    color = palette.textPrimary,
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.padding(
                        horizontal = MeguDims.ScreenPadding,
                        vertical = 12.dp
                    )
                )
            }
        }
        items(c.episodes, key = { it }) { n ->
            val meta = c.epMeta[n]
            val show = c.anime
            val download: (@Composable () -> Unit)? = if (show != null) {
                {
                    EpisodeDownloadButton(
                        anime = show,
                        episode = n,
                        dub = c.dub,
                        info = meta,
                        onBeforeStart = askNotifications
                    )
                }
            } else {
                null
            }
            PlayerEpisodeRow(
                number = n,
                title = meta?.title,
                subtitle = listOfNotNull(
                    meta?.runtime?.let { "$it min" },
                    if (c.dub) "Dub" else "Sub"
                ).joinToString(" • "),
                image = meta?.image,
                progress = progressByEpisode[n] ?: 0f,
                watched = n in watched,
                current = n == c.episode,
                currentLabel = "Now Playing",
                playing = n == c.episode,
                onClick = { if (n != c.episode) c.load(n, c.dub) },
                trailing = download
            )
        }
    }
}
