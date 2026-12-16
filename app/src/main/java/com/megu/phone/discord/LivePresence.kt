package com.megu.phone.discord

import android.app.Activity
import android.os.SystemClock
import android.util.Log
import com.megu.phone.data.AppSettings
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs

/** What the player is doing right now, as far as Discord is concerned. */
enum class LiveMode {
    /** Playing, or about to play (buffering). */
    Playing,

    /** The user paused it. */
    Paused,

    /** Nothing to show: loading, finished, or an error. */
    Idle
}

class LiveSnapshot(
    val title: String,
    val episode: Int,
    val dub: Boolean,
    /** Height of the video being shown, 0 when unknown. */
    val heightPx: Int,
    val mode: LiveMode,
    val positionMs: Long,
    val durationMs: Long,
    val speed: Float,
    /** The anime cover's web address, if it has one. */
    val cover: String? = null,
    /** The AniList id and romaji title, used to build the "Watch now" link. */
    val animeId: Int = 0,
    val romaji: String = ""
)

/**
 * Keeps the Discord status in step with the player. It only reads the player (through the
 * snapshot function), a few times a second, and decides when something worth sending changed.
 * That way the player itself needs no hooks, and nothing here can slow it down or break it:
 * every call is guarded, and after three failures it stops trying until the next video.
 *
 * Nothing at all happens (Discord isn't even loaded) while "Discord presence" is off.
 */
object LivePresence {
    private const val TAG = "MeguDiscord"
    private const val TICK_MS = 250L

    /** Wait this long after the player opens before the first send. */
    private const val START_DELAY_MS = 2_500L

    /** Never send more often than this (Discord limits how fast a status may change). */
    private const val MIN_GAP_MS = 4_000L

    /** A jump of the playback position bigger than this counts as a seek. */
    private const val DRIFT_MS = 3_000L

    /** A pause longer than this removes the status. */
    private const val PAUSE_CLEAR_MS = 5 * 60_000L

    /** Loading, finished or failed for this long removes the status. */
    private const val IDLE_CLEAR_MS = 30_000L
    private const val MAX_FAILURES = 3

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var job: Job? = null
    private var owner: Any? = null

    /** True while a status of ours may be showing on Discord. Main thread only. */
    private var showing = false

    private class Sent(
        val key: String,
        val at: Long,
        val positionMs: Long,
        val speed: Float,
        val paused: Boolean
    )

    private class Session(val activity: Activity, val snapshot: () -> LiveSnapshot?) {
        val attachedAt: Long = SystemClock.elapsedRealtime()
        var ready = false
        var gaveUp = false
        var failures = 0
        var lastSendAt = 0L
        var sent: Sent? = null
        var lastMode: LiveMode? = null
        var modeSince = 0L
    }

    /** Called when a player opens. [owner] is the same object later passed to [detach]. */
    fun attach(owner: Any, activity: Activity, snapshot: () -> LiveSnapshot?) {
        try {
            this.owner = owner
            job?.cancel()
            val session = Session(activity, snapshot)
            job = scope.launch { loop(session) }
        } catch (t: Throwable) {
            Log.e(TAG, "attach failed", t)
        }
    }

    /** Called when the player is closed: stops watching and removes the status. */
    fun detach(owner: Any) {
        try {
            if (this.owner !== owner) return
            this.owner = null
            job?.cancel()
            job = null
            if (showing) scope.launch { clearNow() }
        } catch (t: Throwable) {
            Log.e(TAG, "detach failed", t)
        }
    }

    private suspend fun loop(s: Session) {
        while (!s.gaveUp) {
            delay(TICK_MS)
            try {
                tick(s)
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                Log.e(TAG, "live update failed", t)
                if (++s.failures >= MAX_FAILURES) s.gaveUp = true
            }
        }
    }

    private suspend fun tick(s: Session) {
        if (s.ready) DiscordPresence.livePump()
        val now = SystemClock.elapsedRealtime()
        if (now - s.attachedAt < START_DELAY_MS) return

        if (!AppSettings.discordEnabled) {
            if (showing) {
                s.sent = null
                clearNow()
            }
            return
        }

        val snap = s.snapshot()
        val mode = snap?.mode ?: LiveMode.Idle
        if (mode != s.lastMode) {
            s.lastMode = mode
            s.modeSince = now
        }

        if (snap == null || mode == LiveMode.Idle) {
            if (showing && now - s.modeSince >= IDLE_CLEAR_MS) {
                s.sent = null
                clearNow()
            }
            return
        }

        val paused = mode == LiveMode.Paused
        if (paused && now - s.modeSince >= PAUSE_CLEAR_MS) {
            if (showing) {
                s.sent = null
                clearNow()
            }
            return
        }

        val speed = if (paused) 0f else snap.speed.coerceIn(0.25f, 4f)
        val height = if (AppSettings.discordShowQuality) snap.heightPx else 0
        // The cover goes to Discord only when its switch is on and the title isn't hidden.
        val imageUrl = snap.cover?.takeIf {
            AppSettings.discordShowCover && !AppSettings.discordHideTitle &&
                it.startsWith("https://") && it.length <= 300
        }
        // Same for the button: only when its switch is on and the title isn't hidden.
        val buttonUrl = if (AppSettings.discordShowButton && !AppSettings.discordHideTitle) {
            PresenceLinks.watchUrl(snap.animeId, snap.romaji)?.takeIf { it.length <= 512 }
        } else {
            null
        }
        val key = listOf(
            snap.title, snap.episode, snap.dub, height, paused, (speed * 100).toInt(), imageUrl ?: "",
            buttonUrl ?: "",
            AppSettings.discordType, AppSettings.discordLeadTitle, AppSettings.discordHideTitle,
            AppSettings.discordShowAudio, AppSettings.discordShowQuality
        ).joinToString("|")

        val prev = s.sent
        val changed = prev == null || prev.key != key
        val seeked = !paused && prev != null && !prev.paused &&
            abs(snap.positionMs - (prev.positionMs + ((now - prev.at) * prev.speed).toLong())) > DRIFT_MS
        if (!changed && !seeked) return
        if (now - s.lastSendAt < MIN_GAP_MS) return

        if (!s.ready) {
            s.ready = DiscordPresence.liveStart(s.activity)
            if (!s.ready) {
                s.gaveUp = true
                return
            }
        }

        if (DiscordPresence.usingLogin && DiscordBridge.nativeStatus() != 3) {
            // The connection dropped (network change, sleep): bring it back before sending.
            DiscordAuth.ensureConnected(s.activity)
        }

        val card = PresenceFormat.build(
            title = snap.title,
            episode = "Episode " + snap.episode,
            audio = if (snap.dub) "Dub" else "Sub",
            quality = if (snap.heightPx > 0) snap.heightPx.toString() + "p" else null,
            paused = paused
        )
        var startMs = 0L
        var endMs = 0L
        if (!paused) {
            val wall = System.currentTimeMillis()
            startMs = wall - (snap.positionMs / speed).toLong()
            if (snap.durationMs > snap.positionMs) {
                endMs = wall + ((snap.durationMs - snap.positionMs) / speed).toLong()
            }
        }
        s.lastSendAt = now
        if (DiscordPresence.liveSend(card, startMs, endMs, imageUrl, buttonUrl)) {
            s.failures = 0
            s.sent = Sent(key, now, snap.positionMs, speed, paused)
            showing = true
        } else if (++s.failures >= MAX_FAILURES) {
            s.gaveUp = true
        }
    }

    private suspend fun clearNow() {
        showing = false
        DiscordPresence.liveClear()
        repeat(4) {
            DiscordPresence.livePump()
            delay(100L)
        }
    }
}
