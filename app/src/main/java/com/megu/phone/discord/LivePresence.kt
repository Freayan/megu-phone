package com.megu.phone.discord

import android.app.Activity
import android.content.Context
import android.os.SystemClock
import android.util.Log
import com.music.bitchord.data.discord.DiscordRPC
import com.music.bitchord.data.settings.AppSettings as BitChordSettings
import com.my.kizzy.rpc.KizzyRPC
import com.my.kizzy.rpc.RpcImage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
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
 * MeguAnimes change (step 5c): Discord status for the video player, through BitChord's own
 * Discord code. It replaces the earlier no-op stand-in; the player's two calls ([attach] and
 * [detach]) are unchanged.
 *
 * **What is BitChord's:** the connection and the account are BitChord's ([DiscordRPC], the same
 * gateway presence the music player uses), and so are the switches the owner kept in Settings >
 * Account & integrations > Discord: the signed-in account (`discordToken`), the master switch
 * (`discordRpcEnabled`), the status (online / idle / do not disturb), the card name, "show
 * details in the status" and the two buttons (their text and their on/off). **What is this
 * file's:** the card's wording for an episode, and the timing: it reads the player (through the
 * snapshot function) a few times a second and decides when something worth sending changed, so
 * the player itself needs no hooks. This part is the old MeguAnimes status logic, kept as it
 * was: first send 2.5 s after the player opens, never more than one send every 4 s, a seek is
 * noticed, a pause shows a still card and removes it after 5 minutes, loading / finished /
 * failed for 30 s removes it, and after three failures it stops trying until the next video.
 *
 * Nothing at all happens (no connection is made) while no Discord account is signed in or the
 * master switch is off. The connection is opened when the player opens and closed when it closes.
 */
object LivePresence {
    private const val TAG = "MeguDiscord"
    private const val TICK_MS = 250L

    /**
     * The Discord application "MeguAnimes" (the id the old status used). It is what Discord shows
     * as the card's name and icon when the name is not set in Settings. BitChord's own music
     * presence keeps using BitChord's application.
     */
    private const val APP_ID = "1581650700352622717"
    private const val APP_NAME = "MeguAnimes"
    internal const val SITE = "https://meguanime.com" // internal: the Discord settings preview opens it

    private const val START_DELAY_MS = 2_500L
    private const val MIN_GAP_MS = 4_000L
    private const val DRIFT_MS = 3_000L
    private const val PAUSE_CLEAR_MS = 5 * 60_000L
    private const val IDLE_CLEAR_MS = 30_000L
    private const val MAX_FAILURES = 3

    /** Waiting for the socket to say goodbye must never hang the player's closing. */
    private const val TEARDOWN_TIMEOUT_MS = 3_000L

    /** Discord drops a whole card whose button label is not 1 to 32 characters. */
    private const val BUTTON_LABEL_MAX = 32

    /** Discord drops text lines that are too long, so they are cut to this. */
    private const val LINE_MAX = 128

    // internal: the Discord settings screen shows them as the buttons' defaults
    internal const val DEFAULT_BUTTON_1 = "Watch now"
    internal const val DEFAULT_BUTTON_2 = "Visit MeguAnimes"

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var job: Job? = null
    private var owner: Any? = null
    private var session: Session? = null

    private class Sent(
        val key: String,
        val at: Long,
        val positionMs: Long,
        val speed: Float,
        val paused: Boolean
    )

    private class Session(val context: Context, val snapshot: () -> LiveSnapshot?) {
        val attachedAt: Long = SystemClock.elapsedRealtime()
        var gaveUp = false
        var failures = 0
        var lastSendAt = 0L
        var sent: Sent? = null
        var lastMode: LiveMode? = null
        var modeSince = 0L

        /** The open connection and the account token it was made for. Main thread only. */
        var rpc: DiscordRPC? = null
        var rpcToken: String? = null

        /** True while a card of ours may be showing on Discord. */
        var showing = false
    }

    /** Called when a player opens. [owner] is the same object later passed to [detach]. */
    fun attach(owner: Any, activity: Activity, snapshot: () -> LiveSnapshot?) {
        try {
            this.owner = owner
            job?.cancel()
            session?.let { shutdown(it) }
            val s = Session(activity.applicationContext, snapshot)
            session = s
            job = scope.launch { loop(s) }
        } catch (t: Throwable) {
            Log.e(TAG, "attach failed", t)
        }
    }

    /** Called when the player is closed: stops watching, removes the card and closes Discord. */
    fun detach(owner: Any) {
        try {
            if (this.owner !== owner) return
            this.owner = null
            job?.cancel()
            job = null
            val s = session
            session = null
            if (s != null) shutdown(s)
        } catch (t: Throwable) {
            Log.e(TAG, "detach failed", t)
        }
    }

    /** Takes the card down (if it is up) and closes the connection, off the main thread. */
    private fun shutdown(s: Session) {
        val rpc = s.rpc ?: return
        val clear = s.showing
        s.rpc = null
        s.rpcToken = null
        s.showing = false
        s.sent = null
        scope.launch(Dispatchers.IO) { withContext(NonCancellable) { teardown(rpc, clear) } }
    }

    private suspend fun teardown(rpc: DiscordRPC, clear: Boolean) {
        withTimeoutOrNull(TEARDOWN_TIMEOUT_MS) {
            if (clear) runCatching { rpc.close() }
        }
        runCatching { rpc.closeRPC() }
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
        val now = SystemClock.elapsedRealtime()
        if (now - s.attachedAt < START_DELAY_MS) return

        // The account and the master switch decide whether there is a connection at all.
        val token = BitChordSettings.discordToken.value
            .takeIf { BitChordSettings.discordRpcEnabled.value && it.isNotBlank() }
        if (token != s.rpcToken) {
            // Torn down before anything is built, so switching accounts cannot leave the old
            // one publishing under a profile that has just been disconnected.
            val old = s.rpc
            val wasShowing = s.showing
            s.rpc = null
            s.rpcToken = null
            s.showing = false
            s.sent = null
            if (old != null) withContext(Dispatchers.IO) { withContext(NonCancellable) { teardown(old, wasShowing) } }
            if (token != null) {
                s.rpc = DiscordRPC(s.context, token)
                s.rpcToken = token
            }
        }
        val rpc = s.rpc ?: return

        val snap = s.snapshot()
        val mode = snap?.mode ?: LiveMode.Idle
        if (mode != s.lastMode) {
            s.lastMode = mode
            s.modeSince = now
        }

        if (snap == null || mode == LiveMode.Idle) {
            if (s.showing && now - s.modeSince >= IDLE_CLEAR_MS) clear(s, rpc)
            return
        }

        val paused = mode == LiveMode.Paused
        if (paused && now - s.modeSince >= PAUSE_CLEAR_MS) {
            if (s.showing) clear(s, rpc)
            return
        }

        val rate = snap.speed.coerceIn(0.25f, 4f)
        val episode = "Episode " + snap.episode
        val title = snap.title.trim()
        // BitChord's own habit: a speed other than 1x is tagged on the first line.
        val details = fit(
            if (rate != 1f) title + " [" + String.format(Locale.ROOT, "%.2fx", rate) + "]" else title
        )
        val state = fit(
            listOfNotNull(
                episode,
                if (snap.dub) "Dub" else "Sub",
                if (snap.heightPx > 0) snap.heightPx.toString() + "p" else null,
                "Paused".takeIf { paused }
            ).joinToString(" \u00B7 ")
        )
        val imageUrl = snap.cover?.takeIf { it.startsWith("https://") && it.length <= 300 }
        val watchUrl = PresenceLinks.watchUrl(snap.animeId, snap.romaji)?.takeIf { it.length <= 512 }
        val buttons = buildList {
            if (BitChordSettings.discordButton1Visible.value && watchUrl != null) {
                add(buttonLabel(BitChordSettings.discordButton1Text.value, DEFAULT_BUTTON_1, title, episode) to watchUrl)
            }
            if (BitChordSettings.discordButton2Visible.value) {
                add(buttonLabel(BitChordSettings.discordButton2Text.value, DEFAULT_BUTTON_2, title, episode) to SITE)
            }
        }
        val name = BitChordSettings.discordActivityName.value.trim().ifEmpty { APP_NAME }
        val useDetails = BitChordSettings.discordUseDetails.value
        val status = BitChordSettings.discordStatus.value.ifEmpty { "online" }

        val key = listOf(
            details, state, imageUrl ?: "", buttons.joinToString(","), name, useDetails, status, paused
        ).joinToString("|")

        val prev = s.sent
        val changed = prev == null || prev.key != key
        val seeked = !paused && prev != null && !prev.paused &&
            abs(snap.positionMs - (prev.positionMs + ((now - prev.at) * prev.speed).toLong())) > DRIFT_MS
        if (!changed && !seeked) return
        if (now - s.lastSendAt < MIN_GAP_MS) return

        // Discord counts the bar on its own clock from two instants, so a card stays right on
        // its own while the video plays; the playback rate is divided out of both.
        var startMs: Long? = null
        var endMs: Long? = null
        if (!paused) {
            val wall = System.currentTimeMillis()
            startMs = wall - (snap.positionMs / rate).toLong()
            if (snap.durationMs > snap.positionMs) {
                endMs = wall + ((snap.durationMs - snap.positionMs) / rate).toLong()
            }
        }

        s.lastSendAt = now
        val sentOk = withContext(Dispatchers.IO) {
            runCatching {
                rpc.setActivity(
                    name = name,
                    state = state.takeIf { it.isNotEmpty() },
                    details = details.takeIf { it.isNotEmpty() },
                    detailsUrl = watchUrl,
                    largeImage = imageUrl?.let { RpcImage.ExternalImage(it) },
                    smallImage = null,
                    buttons = buttons.takeIf { it.isNotEmpty() },
                    startTime = startMs,
                    endTime = endMs,
                    type = KizzyRPC.Type.WATCHING,
                    statusDisplayType = if (useDetails) {
                        KizzyRPC.StatusDisplayType.DETAILS
                    } else {
                        KizzyRPC.StatusDisplayType.STATE
                    },
                    applicationId = APP_ID,
                    status = status,
                    since = System.currentTimeMillis()
                )
            }.onFailure { Log.w(TAG, "Discord presence failed: ${it.message}") }.isSuccess
        }
        if (sentOk) {
            s.failures = 0
            s.sent = Sent(key, now, snap.positionMs, if (paused) 0f else rate, paused)
            s.showing = true
        } else if (++s.failures >= MAX_FAILURES) {
            s.gaveUp = true
        }
    }

    /** Takes the card down but leaves the connection up, so resuming costs no reconnect. */
    private suspend fun clear(s: Session, rpc: DiscordRPC) {
        s.showing = false
        s.sent = null
        withContext(Dispatchers.IO) { runCatching { rpc.close() } }
    }

    /** Cut to what Discord accepts, by code point so an emoji is never cut in half. */
    private fun fit(text: String): String {
        val t = text.trim()
        if (t.codePointCount(0, t.length) <= LINE_MAX) return t
        val end = t.offsetByCodePoints(0, LINE_MAX - 1)
        return t.substring(0, end).trimEnd() + "\u2026"
    }

    /**
     * A button's label from the text set in Settings (or [fallback] when it is empty), kept to
     * what Discord accepts. BitChord's variables still work: {song_name} is the anime's title,
     * {artist_name} the episode ("Episode 5"), {album_name} is empty.
     */
    internal fun buttonLabel(text: String, fallback: String, title: String, episode: String): String {
        val label = text.ifEmpty { fallback }
            .replace("{song_name}", title)
            .replace("{artist_name}", episode)
            .replace("{album_name}", "")
            .trim()
        if (label.isEmpty()) return fallback
        if (label.codePointCount(0, label.length) <= BUTTON_LABEL_MAX) return label
        val end = label.offsetByCodePoints(0, BUTTON_LABEL_MAX - 1)
        return label.substring(0, end).trimEnd() + "\u2026"
    }
}

/** The "Watch now" button: it opens the anime's page on meguanime.com. */
object PresenceLinks {
    private const val SITE = "https://meguanime.com/anime/"

    /** "Temppal: Item no Chikara" -> "temppal-item-no-chikara". Empty when nothing is left. */
    fun slug(title: String): String {
        val plain = java.text.Normalizer.normalize(title, java.text.Normalizer.Form.NFD)
            .replace(Regex("\\p{Mn}+"), "")
            .lowercase()
        return plain.replace(Regex("[^a-z0-9]+"), "-").trim('-')
    }

    /** The anime's page: /anime/<AniList id>/<romaji slug>. Null when there is no usable id. */
    fun watchUrl(animeId: Int, romaji: String): String? {
        if (animeId <= 0) return null
        val name = slug(romaji)
        return if (name.isEmpty()) SITE + animeId else SITE + animeId + "/" + name
    }
}
