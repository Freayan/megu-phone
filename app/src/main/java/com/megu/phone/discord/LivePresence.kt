package com.megu.phone.discord

import android.app.Activity

/**
 * MeguAnimes change: a STAND-IN for Megu's Discord status code (old `discord/LivePresence.kt`,
 * which needs Discord's native SDK and is not in this repo yet). The player calls [attach] and
 * [detach]; here they do nothing. BitChord has its own Discord code in `data/discord`; decide
 * later whether to connect the player to that instead.
 */
enum class LiveMode { Playing, Paused, Idle }

class LiveSnapshot(
    val title: String,
    val episode: Int,
    val dub: Boolean,
    val heightPx: Int,
    val mode: LiveMode,
    val positionMs: Long,
    val durationMs: Long,
    val speed: Float,
    val cover: String? = null,
    val animeId: Int = 0,
    val romaji: String = ""
)

object LivePresence {
    fun attach(owner: Any, activity: Activity, snapshot: () -> LiveSnapshot?) {}
    fun detach(owner: Any) {}
}
