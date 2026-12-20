package com.music.bitchord.ui.player

import androidx.compose.runtime.Composable

/*
 * MeguAnimes change (step 5b). A NEW file; no BitChord file was edited for it.
 *
 * BitChord's expanded transport ([TransportRow]: previous, the play/pause morph,
 * next, with the skip conveyor motion, the press discs and the haptics) is
 * `internal` to this module, so the app module, where MeguAnimes' video player
 * lives, cannot call it. This is the one public door to it. It only forwards:
 * every size, spring and colour stays BitChord's own, nothing is restyled here.
 */
@Composable
fun MeguTransportRow(
    isPlaying: Boolean,
    /** While the stream resolves or buffers, BitChord shows its spinner in the play slot. */
    isLoading: Boolean,
    previousEnabled: Boolean,
    nextEnabled: Boolean,
    onPrevious: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    /** BitChord's smaller transport, for a short picture (the portrait video box). */
    compact: Boolean = false,
    animationsActive: Boolean = true,
) {
    TransportRow(
        isPlaying = isPlaying,
        isLoading = isLoading,
        previousEnabled = previousEnabled,
        nextEnabled = nextEnabled,
        onPrevious = onPrevious,
        onPlayPause = onPlayPause,
        onNext = onNext,
        compact = compact,
        animationsActive = animationsActive,
    )
}
