package com.megu.phone.player

import android.app.PictureInPictureParams
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import android.provider.Settings
import android.util.Rational
import android.view.OrientationEventListener
import androidx.annotation.OptIn
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.TrackSelectionParameters
import androidx.media3.common.Tracks
import androidx.media3.common.VideoSize
import androidx.media3.common.text.Cue
import androidx.media3.common.text.CueGroup
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.HttpDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.SeekParameters
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.LoadEventInfo
import androidx.media3.exoplayer.source.MediaLoadData
import com.megu.phone.data.Anime
import com.megu.phone.data.AppSettings
import com.megu.phone.data.Downloads
import com.megu.phone.data.EpisodeMeta
import com.megu.phone.data.OfflineSource
import com.megu.phone.data.LangInfo
import com.megu.phone.data.NetworkMonitor
import com.megu.phone.data.Progress
import com.megu.phone.data.Repo
import com.megu.phone.data.StreamServer
import com.megu.phone.data.SubtitleTrack
import com.megu.phone.data.TimeRange
import com.megu.phone.data.TvResolver
import com.megu.phone.data.TvResult
import com.megu.phone.data.WatchStats // MeguAnimes change
import com.megu.phone.data.episodeList
import com.megu.phone.discord.LiveMode
import com.megu.phone.discord.LivePresence
import com.megu.phone.discord.LiveSnapshot
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import java.io.IOException
import java.net.URLDecoder
import java.util.Locale

enum class MenuPage { Main, Quality, Speed, Subtitles, Audio, Server }

/** How long the player may sit in "buffering" before it is restarted on a fresh link. */
private const val STALL_LIMIT_MS = 15_000L

/** One row in the quality / subtitle / audio pickers. */
data class TrackChoice(
    val label: String,
    val selected: Boolean,
    val group: Tracks.Group?,
    val index: Int
)

data class SkipInfo(val label: String, val toMs: Long)

/**
 * Everything the player screen needs: the ExoPlayer, what is playing, and all the
 * actions the controls trigger. State fields are Compose state, so the UI updates itself.
 */
@OptIn(UnstableApi::class)
class PlayerController(
    val activity: PlayerActivity,
    private val scope: CoroutineScope
) {
    /**
     * True when "Experimental video player" is on: this screen then plays the way the TV app
     * does (see the TV section below). Decided once, when the screen opens, because the player
     * itself is built differently.
     */
    val tvMode: Boolean = AppSettings.experimentalPlayer

    val exo: ExoPlayer = buildPlayer()

    private fun buildPlayer(): ExoPlayer {
        val sources = if (tvMode) {
            // The TV app's own setup: ExoPlayer's plain HTTP source (15 s connect, 15 s read,
            // redirects between http and https allowed) with nothing added to the requests.
            DefaultMediaSourceFactory(
                DefaultHttpDataSource.Factory()
                    .setConnectTimeoutMs(15_000)
                    .setReadTimeoutMs(15_000)
                    .setAllowCrossProtocolRedirects(true)
            )
        } else {
            // Plain agent for video hosts (see Repo.playerAgent).
            DefaultMediaSourceFactory(
                DefaultDataSource.Factory(activity, OkHttpDataSource.Factory(Repo.playerClient))
            )
        }
        val player = ExoPlayer.Builder(activity)
            // The TV app's retry rules: 6 tries per load, 500 ms apart after a 429 or 5xx.
            .setMediaSourceFactory(sources.setLoadErrorHandlingPolicy(MeguRetryPolicy()))
            // The TV app's buffer values: keep 15-50 s ahead, start after 1 s, and start again
            // after running dry as soon as 1.5 s is loaded, so a hiccup is a short pause rather
            // than a long wait.
            .setLoadControl(
                DefaultLoadControl.Builder()
                    .setBufferDurationsMs(15_000, 50_000, 1_000, 1_500)
                    .build()
            )
            .setSeekBackIncrementMs(10_000)
            .setSeekForwardIncrementMs(10_000)
            .setHandleAudioBecomingNoisy(true)
            .build()
        // The TV app seeks to the keyframe before the target, which starts faster and is
        // gentler on hosts that are slow to answer a range request.
        if (tvMode) player.setSeekParameters(SeekParameters.PREVIOUS_SYNC)
        return player
    }

    var released = false
        private set

    // MeguAnimes change: this screen's clock for the watch recorder. Declared above the init
    // block, whose ticker uses it at once.
    private val watch = WatchStats.Recorder()

    /** Keeps the screen on while a video is playing (or loading more of it). */
    private fun keepAwake() {
        val flag = android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
        if (playing || buffering) activity.window.addFlags(flag) else activity.window.clearFlags(flag)
    }

    // ---- what is playing
    var animeId = 0
    var anime by mutableStateOf<Anime?>(null)
    var lang by mutableStateOf<LangInfo?>(null)
    var epMeta by mutableStateOf<Map<Int, EpisodeMeta>>(emptyMap())
    var episodes by mutableStateOf<List<Int>>(emptyList())
    var episode by mutableIntStateOf(1)
    var dub by mutableStateOf(false)

    // ---- stream
    var servers by mutableStateOf<List<StreamServer>>(emptyList())
    var serverIndex by mutableIntStateOf(0)
    var loading by mutableStateOf(true)
    var error by mutableStateOf<String?>(null)

    /** True while the episode being played comes from a download on this phone. */
    var offline by mutableStateOf(false)
        private set

    /** Downloads that failed to play; these are streamed instead of retried from the phone. */
    private val skipLocal = HashSet<String>()

    // ---- playback state
    var playing by mutableStateOf(false)
    var buffering by mutableStateOf(false)
    var positionMs by mutableLongStateOf(0L)
    var durationMs by mutableLongStateOf(0L)
    var speed by mutableFloatStateOf(1f)

    /** True while the screen is being held down for the temporary 2x speed. */
    var boosting by mutableStateOf(false)
        private set
    private var speedBeforeBoost = 1f
    var videoAspect by mutableFloatStateOf(16f / 9f)
    var cues by mutableStateOf<List<Cue>>(emptyList())

    // ---- pickers
    var videoOptions by mutableStateOf<List<TrackChoice>>(emptyList())
    var textOptions by mutableStateOf<List<TrackChoice>>(emptyList())
    var audioOptions by mutableStateOf<List<TrackChoice>>(emptyList())
    var menu by mutableStateOf<MenuPage?>(null)

    var inPip by mutableStateOf(false)

    val pipSupported: Boolean =
        Build.VERSION.SDK_INT >= 26 &&
            activity.packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)

    private var loadJob: Job? = null
    private var retries = 0

    // ---- stall recovery
    /** When set, the next load() plays this server instead of the one that just failed. */
    private var pendingServerId: String? = null
    private var bufferingSince = 0L
    private var stallCount = 0
    private var lastStallAt = 0L

    // ---- TV engine state (only used when [tvMode] is on)
    /** What is playing now, as the TV app's source finder returned it. */
    var tvResult by mutableStateOf<TvResult?>(null)
        private set

    /** A source picked by hand from the Source menu; null means Auto. */
    var tvSourceKey by mutableStateOf<String?>(null)
        private set

    /** True while the "Playback stopped" prompt is showing. */
    var tvStopped by mutableStateOf(false)
        private set

    private var tvRecoveries = 0
    private var tvLastRecoveryAt = 0L
    private var tvLastPos = -1L
    private var tvStallMs = 0
    private var tvFrozenMs = 0
    private var tvProgressTicks = 0
    private var tvStarted = false
    private var tvPlaySent = false

    // ---- diagnostics (a small line on the player while it loads, buffers or fails)
    var diag by mutableStateOf("")
        private set
    private var loadErrors = 0

    // ------------------------------------------------------------- listener

    private val listener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            playing = isPlaying
            keepAwake()
            if (!isPlaying) {
                saveProgress()
                watch.stopped() // MeguAnimes change: a pause or buffering is never counted
            }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            buffering = playbackState == Player.STATE_BUFFERING
            keepAwake()
            if (playbackState == Player.STATE_READY) {
                retries = 0
                if (tvMode) tvClearStopped()
                val d = exo.duration
                if (d > 0) durationMs = d
            }
            if (playbackState == Player.STATE_ENDED) handleEnded()
        }

        override fun onPlayerError(error: PlaybackException) {
            handleError(error)
        }

        override fun onPlaybackParametersChanged(playbackParameters: PlaybackParameters) {
            speed = playbackParameters.speed
        }

        override fun onTracksChanged(tracks: Tracks) {
            rebuildTrackOptions()
        }

        override fun onTrackSelectionParametersChanged(parameters: TrackSelectionParameters) {
            rebuildTrackOptions()
        }

        override fun onCues(cueGroup: CueGroup) {
            cues = cueGroup.cues
        }

        override fun onVideoSizeChanged(videoSize: VideoSize) {
            if (videoSize.width > 0 && videoSize.height > 0) {
                videoAspect = videoSize.width * videoSize.pixelWidthHeightRatio / videoSize.height
            }
        }
    }

    // ------------------------------------------------------------ rotation

    private enum class Lock { None, Portrait, Landscape }

    private var lock = Lock.None

    private val orientationListener = object : OrientationEventListener(activity) {
        override fun onOrientationChanged(orientation: Int) {
            if (orientation == ORIENTATION_UNKNOWN || lock == Lock.None) return
            val autoRotate = Settings.System.getInt(
                activity.contentResolver, Settings.System.ACCELEROMETER_ROTATION, 0
            ) == 1
            if (!autoRotate) return
            val portrait = orientation <= 30 || orientation >= 330
            val landscape = orientation in 60..120 || orientation in 240..300
            if ((lock == Lock.Portrait && portrait) || (lock == Lock.Landscape && landscape)) {
                // The phone is now held the way we forced it: hand rotation back to the sensor.
                lock = Lock.None
                activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_USER
            }
        }
    }

    init {
        exo.setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(C.USAGE_MEDIA)
                .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                .build(),
            true
        )
        exo.addListener(listener)
        // Every failed segment or playlist download, even the ones the retry policy quietly
        // absorbs, so it is visible what the host is doing.
        exo.addAnalyticsListener(object : AnalyticsListener {
            override fun onLoadError(
                eventTime: AnalyticsListener.EventTime,
                loadEventInfo: LoadEventInfo,
                mediaLoadData: MediaLoadData,
                error: IOException,
                wasCanceled: Boolean
            ) {
                if (wasCanceled) return
                loadErrors++
                val http = error as? HttpDataSource.InvalidResponseCodeException
                val what = if (http != null) "HTTP ${http.responseCode}" else error.javaClass.simpleName
                diag = "load error #$loadErrors: $what from ${loadEventInfo.uri.host ?: "?"}"
            }
        })
        if (orientationListener.canDetectOrientation()) orientationListener.enable()

        // Position / progress ticker.
        scope.launch {
            var ticks = 0
            while (isActive) {
                if (!released && exo.playbackState != Player.STATE_IDLE) {
                    positionMs = exo.currentPosition.coerceAtLeast(0L)
                    val d = exo.duration
                    if (d > 0) durationMs = d
                    ticks++
                    if (exo.isPlaying && ticks % 20 == 0) saveProgress()
                }
                recordWatch() // MeguAnimes change
                delay(250)
            }
        }

        // Stall watchdog: if the player sits in "buffering" for too long, recover on its own
        // instead of leaving a spinner on the screen.
        scope.launch {
            while (isActive) {
                delay(1000)
                if (!released) checkStall()
            }
        }

        // The TV app's freeze watchdog (only in the experimental player).
        if (tvMode) {
            scope.launch {
                while (isActive) {
                    delay(1000)
                    if (!released) tvWatchdogTick()
                }
            }
        }
    }

    private fun checkStall() {
        if (tvMode) return // the experimental player has its own watchdog (tvWatchdogTick)
        val waiting = !loading && error == null && !offline &&
            exo.playWhenReady && exo.playbackState == Player.STATE_BUFFERING &&
            NetworkMonitor.online
        if (!waiting) {
            bufferingSince = 0L
            return
        }
        val now = SystemClock.elapsedRealtime()
        if (bufferingSince == 0L) {
            bufferingSince = now
            return
        }
        if (now - bufferingSince < STALL_LIMIT_MS) return
        bufferingSince = 0L
        recoverFromStall(now)
    }

    /**
     * First stall: a fresh link from the same server (links expire and can get throttled).
     * Stalls again within 90 s: the next server. After four, stop and show the error screen.
     */
    private fun recoverFromStall(now: Long) {
        stallCount = if (now - lastStallAt < 90_000L) stallCount + 1 else 1
        lastStallAt = now
        diag = "stalled ${STALL_LIMIT_MS / 1000} s (stall $stallCount of 4)"
        if (stallCount > 4) {
            error = "Playback keeps stalling. Check your connection and try again."
            exo.pause()
            return
        }
        if (stallCount >= 2) pendingServerId = nextServerId()
        load(episode, dub, resumeAt = exo.currentPosition.takeIf { it > 5_000 }, isRetry = true)
    }

    /** The id of the server after the current one, or null when there is no other server. */
    private fun nextServerId(): String? {
        if (servers.size < 2) return null
        return servers[(serverIndex + 1) % servers.size].id
    }

    // ------------------------------------------------------------ Discord

    /**
     * What the Discord status needs to know about the player. [LivePresence] reads this a few
     * times a second, and only does anything when "Discord presence" is switched on.
     */
    private fun liveSnapshot(): LiveSnapshot? {
        if (released) return null
        val a = anime ?: return null
        val state = exo.playbackState
        val mode = when {
            loading || error != null -> LiveMode.Idle
            state == Player.STATE_IDLE || state == Player.STATE_ENDED -> LiveMode.Idle
            exo.playWhenReady -> LiveMode.Playing
            else -> LiveMode.Paused
        }
        val d = exo.duration
        return LiveSnapshot(
            title = a.title,
            episode = episode,
            dub = dub,
            heightPx = exo.videoSize.height,
            mode = mode,
            positionMs = exo.currentPosition.coerceAtLeast(0L),
            durationMs = if (d > 0) d else durationMs,
            speed = speed,
            cover = a.cover,
            animeId = a.id,
            romaji = a.romaji
        )
    }

    init {
        LivePresence.attach(this, activity) { liveSnapshot() }
    }

    // ---------------------------------------------------------- loading

    fun start(id: Int, ep: Int, dubMode: Boolean) {
        if (id != animeId) {
            animeId = id
            anime = null
            lang = null
            epMeta = emptyMap()
            episodes = emptyList()
            // A downloaded show can be played with no internet, so its title is known right away.
            anime = Downloads.stub(id)
            scope.launch {
                val fetched = try {
                    Repo.details(id)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    null
                }
                anime = fetched ?: anime ?: Downloads.stub(id)
                refreshEpisodes()
            }
            scope.launch {
                lang = Repo.langInfo(id)
                refreshEpisodes()
            }
            scope.launch { epMeta = Repo.episodeMeta(id) }
        }
        load(ep, dubMode)
    }

    private fun refreshEpisodes() {
        val list = episodeList(anime, lang, dub)
        episodes = if (list.isEmpty()) {
            // No episode list (for example no internet): next / previous move between downloads.
            val saved = Downloads.downloadedEpisodes(animeId, dub)
            if (saved.isEmpty()) listOf(episode) else (saved + episode).distinct().sorted()
        } else {
            list
        }
    }

    /** Loads one episode. Links expire quickly, so a fresh one is always fetched. */
    fun load(
        ep: Int,
        dubMode: Boolean,
        resumeAt: Long? = null,
        isRetry: Boolean = false,
        tvPrev: TvResult? = null
    ) {
        // A source picked by hand only holds for the episode and language it was picked for.
        if (ep != episode || dubMode != dub) tvSourceKey = null
        if (!isRetry) {
            saveProgress()
            retries = 0
            stallCount = 0
            lastStallAt = 0L
            loadErrors = 0
        }
        loadJob?.cancel()
        val keepServerId = pendingServerId
            ?: if (isRetry || resumeAt != null) servers.getOrNull(serverIndex)?.id else null
        pendingServerId = null
        bufferingSince = 0L

        episode = ep
        dub = dubMode
        refreshEpisodes()
        watch.newVideo() // MeguAnimes change
        loading = true
        error = null
        tvStopped = false
        tvResult = null
        positionMs = 0L
        durationMs = 0L
        servers = emptyList()
        exo.stop()
        exo.clearMediaItems()

        loadJob = scope.launch {
            // A finished download is played from the phone: no stream link, no internet needed.
            val saved = if (skipLocal.contains(Downloads.keyOf(animeId, ep, dubMode))) {
                null
            } else {
                Downloads.offlineSource(animeId, ep, dubMode)
            }
            if (saved != null) {
                val start = resumeAt ?: Progress.positionFor(animeId, ep, dubMode)
                if (playOffline(saved, start)) return@launch
            }
            offline = false
            if (tvMode) {
                loadTv(ep, dubMode, resumeAt ?: Progress.positionFor(animeId, ep, dubMode), tvPrev)
                return@launch
            }
            val found = Repo.resolveStream(animeId, ep, dubMode)
            diag = Repo.lastLookupNote
            if (found.isEmpty()) {
                loading = false
                error = "No stream found for episode $ep (" + (if (dubMode) "dub" else "sub") +
                    "). Try the other language, or try again later." +
                    (if (diag.isNotEmpty()) "\n($diag)" else "")
                return@launch
            }
            servers = found
            val wanted = found.indexOfFirst { it.id == keepServerId }
            val start = resumeAt ?: Progress.positionFor(animeId, ep, dubMode)
            playServer(if (wanted >= 0) wanted else 0, start)
        }
    }

    fun retry() {
        if (tvMode && tvStopped) {
            tvRetryPlayback()
            return
        }
        load(episode, dub, resumeAt = positionMs.takeIf { it > 5_000 })
    }

    private fun playServer(index: Int, startMs: Long) {
        val s = servers.getOrNull(index) ?: return
        serverIndex = index

        offline = false
        resetTrackChoices()

        val subs = s.subtitles.map { t ->
            MediaItem.SubtitleConfiguration.Builder(Uri.parse(t.url))
                .setMimeType(subtitleMime(t.url))
                .setLanguage(languageCode(t.label))
                .setLabel(t.label)
                .setSelectionFlags(if (t.isDefault) C.SELECTION_FLAG_DEFAULT else 0)
                .build()
        }
        val item = MediaItem.Builder()
            .setUri(s.url)
            .setMimeType(streamMime(s.url))
            .setSubtitleConfigurations(subs)
            .build()

        exo.setMediaItem(item, if (startMs > 5_000) startMs else 0L)
        exo.prepare()
        exo.playWhenReady = true
        loading = false
    }

    /** Reset track choices for a new stream: subtitles on for sub, off for dub. */
    private fun resetTrackChoices() {
        exo.trackSelectionParameters = exo.trackSelectionParameters.buildUpon()
            .clearOverrides()
            .setMaxVideoSize(Int.MAX_VALUE, qualityCap())
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, dub)
            .setPreferredTextLanguage("en")
            .build()
    }

    /**
     * Plays a finished download. The media comes only from the downloads folder, and the
     * subtitle files from the phone's storage, so nothing here touches the network.
     * Returns false when it can't be set up, and the caller then streams instead.
     */
    private fun playOffline(source: OfflineSource, startMs: Long): Boolean {
        return try {
            servers = listOf(source.server)
            serverIndex = 0
            offline = true
            resetTrackChoices()

            val subs = source.subs.map { t ->
                MediaItem.SubtitleConfiguration.Builder(Uri.fromFile(File(t.path)))
                    .setMimeType(subtitleMime(t.path))
                    .setLanguage(languageCode(t.label))
                    .setLabel(t.label)
                    .setSelectionFlags(if (t.isDefault) C.SELECTION_FLAG_DEFAULT else 0)
                    .build()
            }
            val item = MediaItem.Builder()
                .setUri(source.url)
                .setMimeType(source.mime)
                // The same quality variant that was downloaded, so the player can't pick one
                // that isn't on the phone.
                .setStreamKeys(source.streamKeys)
                .setSubtitleConfigurations(subs)
                .build()
            val mediaSource = DefaultMediaSourceFactory(Downloads.offlineDataSourceFactory())
                .createMediaSource(item)

            exo.setMediaSource(mediaSource, if (startMs > 5_000) startMs else 0L)
            exo.prepare()
            exo.playWhenReady = true
            loading = false
            true
        } catch (e: Exception) {
            offline = false
            servers = emptyList()
            false
        }
    }

    fun switchServer(index: Int) {
        if (index == serverIndex) return
        playServer(index, exo.currentPosition)
    }

    /**
     * MeguAnimes change: flips between the TV-style engine and the original one, and reopens this
     * screen on the same episode (the engine is chosen once, when the screen opens). The place
     * in the episode is saved by [saveProgress] and read back by [load].
     */
    fun switchEngine() {
        saveProgress()
        AppSettings.changeExperimentalPlayer(!tvMode)
        activity.reopenWith(animeId, episode, dub)
    }

    fun switchLanguage(toDub: Boolean) {
        if (toDub == dub) return
        load(episode, toDub, resumeAt = exo.currentPosition.takeIf { it > 5_000 })
    }

    fun dubAvailable(): Boolean {
        val l = lang ?: return false
        if (!l.hasDub) return false
        return if (l.dubEps.isNotEmpty()) l.dubEps.contains(episode) else l.dub >= episode
    }

    fun nextEpisode(): Int? {
        val i = episodes.indexOf(episode)
        return if (i >= 0 && i + 1 < episodes.size) episodes[i + 1] else null
    }

    fun prevEpisode(): Int? {
        val i = episodes.indexOf(episode)
        return if (i > 0) episodes[i - 1] else null
    }

    fun playNext() {
        val n = nextEpisode() ?: return
        load(n, dub)
    }

    fun playPrevious() {
        val p = prevEpisode() ?: return
        load(p, dub)
    }

    // ------------------------------------------------------- errors / end

    private fun handleEnded() {
        saveProgress()
        val next = nextEpisode()
        if (next != null) load(next, dub)
    }

    private fun handleError(e: PlaybackException) {
        if (released) return
        if (offline) {
            // The saved copy won't play: stream this episode instead of failing.
            skipLocal.add(Downloads.keyOf(animeId, episode, dub))
            load(episode, dub, resumeAt = exo.currentPosition.takeIf { it > 5_000 }, isRetry = true)
            return
        }
        if (tvMode) {
            tvHandleError(e)
            return
        }
        diag = "player error: ${describeError(e)}"
        if (retries < 3) {
            retries++
            // First retry: a fresh link on the same server. After that: try the next server.
            if (retries >= 2) pendingServerId = nextServerId()
            load(episode, dub, resumeAt = exo.currentPosition.takeIf { it > 5_000 }, isRetry = true)
        } else {
            loading = false
            error = "Playback failed (${describeError(e)}). Check your connection and try again."
        }
    }

    /**
     * The error's name, plus the server's actual answer when there was one (for example
     * "HTTP 403 from meguanime.com"), so it's clear whether a link expired, the site refused,
     * or the server was busy or down.
     */
    private fun describeError(e: PlaybackException): String {
        var cause: Throwable? = e
        while (cause != null) {
            val c = cause
            if (c is HttpDataSource.InvalidResponseCodeException) {
                val host = c.dataSpec.uri.host ?: "server"
                return "${e.errorCodeName}: HTTP ${c.responseCode} from $host"
            }
            cause = c.cause
        }
        return e.errorCodeName
    }

    // ------------------------------------------------------------ TV engine
    //
    // The experimental player. Everything here only runs when [tvMode] is on; the normal player
    // above is not touched. It follows the TV app: its source finder (TvResolver), a MediaItem
    // built from the answer, a freeze watchdog that re-prepares the player, and the same
    // "Playback stopped" prompt once that stops helping.

    /** Find a link the TV app's way and play it. Runs inside the load job. */
    private suspend fun loadTv(ep: Int, dubMode: Boolean, startMs: Long, prev: TvResult?) {
        // The finder needs the show's names and MyAnimeList id, so the details come first.
        val show: Anime? = try {
            Repo.details(animeId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            anime ?: Downloads.stub(animeId)
        }
        if (show == null) {
            loading = false
            error = "Couldn't load this show's details. Check your connection and try again."
            return
        }
        val langName = if (dubMode) "dub" else "sub"
        val picked = tvSourceKey
        val began = SystemClock.elapsedRealtime()
        val result: TvResult? = if (picked == null) {
            TvResolver.resolveAuto(show, ep, langName, prev) { stage ->
                diag = "trying ${TvResolver.displayName(stage)}"
            }
        } else {
            diag = "trying ${TvResolver.displayName(picked)}"
            TvResolver.resolveSource(picked, show, ep, langName)
        }
        val took = SystemClock.elapsedRealtime() - began
        if (result == null) {
            loading = false
            diag = "lookup found nothing, $took ms"
            error = when {
                picked != null ->
                    "${TvResolver.displayName(picked)} has nothing for this one. Try Auto or another source."
                prev != null ->
                    "No other source has episode $ep ($langName). Try again to start over from the first source."
                else ->
                    "No stream found for episode $ep ($langName). Try the other language, or try again later."
            }
            return
        }
        diag = "lookup ok via ${TvResolver.displayName(result.resolver)}, $took ms"
        playTv(result, startMs)
    }

    private fun tvLabel(r: TvResult): String {
        val name = TvResolver.displayName(r.resolver)
        return if (tvSourceKey == null) "Auto \u00b7 $name" else name
    }

    private fun playTv(r: TvResult, startMs: Long) {
        tvResult = r
        offline = false
        // One entry, so the player's menus, intro/outro skip and diagnostics line work as usual.
        servers = listOf(
            StreamServer(
                id = r.stage + "#" + r.alt,
                label = tvLabel(r),
                url = r.source,
                subtitles = r.tracks.map { SubtitleTrack(it.url, it.label, it.isDefault) },
                intro = r.intro?.let { TimeRange(it.start, it.end) },
                outro = r.outro?.let { TimeRange(it.start, it.end) },
                hardsub = r.tracks.none { it.kind == "subtitles" || it.kind == "captions" }
            )
        )
        serverIndex = 0
        resetTrackChoices()

        // Only real subtitle tracks, always read as WebVTT, as the TV app does.
        val subs = r.tracks
            .filter { it.kind == "subtitles" || it.kind == "captions" }
            .map { t ->
                MediaItem.SubtitleConfiguration.Builder(Uri.parse(t.url))
                    .setMimeType(MimeTypes.TEXT_VTT)
                    .setLanguage(t.lang)
                    .setLabel(t.label)
                    .setSelectionFlags(if (t.isDefault && !dub) C.SELECTION_FLAG_DEFAULT else 0)
                    .build()
            }
        val item = MediaItem.Builder()
            .setUri(r.source)
            .setMimeType(if (r.isMp4) MimeTypes.VIDEO_MP4 else MimeTypes.APPLICATION_M3U8)
            .setSubtitleConfigurations(subs)
            .build()

        // A fresh result starts with a fresh watchdog and a fresh recovery budget.
        tvRecoveries = 0
        tvLastRecoveryAt = 0L
        tvLastPos = -1L
        tvStallMs = 0
        tvFrozenMs = 0
        tvProgressTicks = 0
        tvStarted = false
        tvPlaySent = false

        exo.setMediaItem(item, if (startMs > 5_000) startMs else 0L)
        exo.prepare()
        exo.playWhenReady = true
        loading = false
    }

    /**
     * The TV app's freeze watchdog, once a second. Moving video is "progress"; a player that
     * wants to play but does not move for 3.5 s is prepared again (at most 3 times in a row, and
     * not more often than every 2 s); after that, or after 30 s without moving, the
     * "Playback stopped" prompt appears.
     */
    private fun tvWatchdogTick() {
        if (offline || loading || (error != null && !tvStopped)) return
        val r = tvResult ?: return
        val state = exo.playbackState
        val pos = exo.currentPosition
        if (!exo.playWhenReady || state == Player.STATE_ENDED) return

        if (tvLastPos >= 0 && pos > tvLastPos + 300 && state == Player.STATE_READY) {
            if (!tvPlaySent) {
                tvPlaySent = true
                TvResolver.reportStat(r.resolver, "play")
            }
            tvClearStopped()
            tvProgressTicks++
            if (tvProgressTicks >= 10) {
                tvRecoveries = 0
                tvProgressTicks = 0
            }
            tvStarted = true
            tvStallMs = 0
            tvFrozenMs = 0
            tvLastPos = pos
        } else if (!tvStarted) {
            tvLastPos = pos
        } else {
            tvStallMs += 1000
            tvFrozenMs += 1000
            if (tvStallMs >= 3500) {
                val now = SystemClock.elapsedRealtime()
                if (now - tvLastRecoveryAt >= 2000) {
                    tvLastRecoveryAt = now
                    tvRecoveries++
                    if (tvRecoveries <= 3) {
                        diag = "freeze watchdog reload #$tvRecoveries"
                        exo.prepare()
                        exo.playWhenReady = true
                    } else {
                        tvShowStopped()
                    }
                }
                tvStallMs = 0
            }
            if (tvFrozenMs >= 30_000) {
                tvShowStopped()
                TvResolver.reportStat(r.resolver, "break")
                tvFrozenMs = 0
                tvProgressTicks = 0
            }
            tvLastPos = pos
        }
    }

    /**
     * A playback error in the experimental player: wait 300 ms, then prepare again and play
     * (at most 3 times in a row, and errors within 2 s of the last recovery are ignored: the
     * watchdog picks the player up if it stays stuck).
     */
    private fun tvHandleError(e: PlaybackException) {
        val now = SystemClock.elapsedRealtime()
        if (now - tvLastRecoveryAt < 2000) return
        tvLastRecoveryAt = now
        tvRecoveries++
        if (tvRecoveries <= 3) {
            diag = "reload (error ${e.errorCodeName}) #$tvRecoveries"
            scope.launch {
                delay(300)
                if (!released && tvResult != null && !tvStopped) {
                    exo.prepare()
                    exo.play()
                }
            }
        } else {
            tvShowStopped()
        }
    }

    private fun tvShowStopped() {
        tvStopped = true
        loading = false
        error = "Playback stopped\nThis source keeps stalling. Retry, or switch to another source."
    }

    private fun tvClearStopped() {
        if (!tvStopped) return
        tvStopped = false
        error = null
    }

    /** The prompt's "Retry": a fresh recovery budget and prepare the same link again. */
    private fun tvRetryPlayback() {
        tvRecoveries = 0
        tvStallMs = 0
        tvFrozenMs = 0
        tvClearStopped()
        exo.prepare()
        exo.play()
    }

    /** "Change source": carry on down the Auto list from the source that just failed. */
    fun tvNextSource() {
        if (!tvMode) return
        val failed = tvResult
        tvSourceKey = null
        load(
            episode,
            dub,
            resumeAt = exo.currentPosition.takeIf { it > 5_000 } ?: positionMs.takeIf { it > 5_000 },
            tvPrev = failed
        )
    }

    /** Source menu: a source picked by hand, or null for Auto. */
    fun tvPickSource(key: String?) {
        if (!tvMode || key == tvSourceKey) return
        tvSourceKey = key
        load(
            episode,
            dub,
            resumeAt = exo.currentPosition.takeIf { it > 5_000 } ?: positionMs.takeIf { it > 5_000 }
        )
    }

    /** The sources the Source menu offers: Auto's own list, with the TV app's names. */
    fun tvSources(): List<Pair<String, String>> {
        val a = anime ?: return emptyList()
        return TvResolver.autoStages(a, if (dub) "dub" else "sub")
            .map { it to TvResolver.displayName(it) }
    }

    fun tvSourceLabel(): String {
        val key = tvSourceKey
        if (key != null) return TvResolver.displayName(key)
        val r = tvResult ?: return "Auto"
        return "Auto \u00b7 " + TvResolver.displayName(r.resolver)
    }

    // ------------------------------------------------------ transport

    fun togglePlay() {
        if (exo.playbackState == Player.STATE_ENDED) exo.seekTo(0)
        if (exo.playWhenReady && exo.playbackState != Player.STATE_ENDED) exo.pause() else exo.play()
    }

    fun seekTo(ms: Long) {
        val target = ms.coerceAtLeast(0L)
        exo.seekTo(target)
        positionMs = target
    }

    fun seekBy(deltaMs: Long) {
        val d = if (durationMs > 0) durationMs else Long.MAX_VALUE
        seekTo((exo.currentPosition + deltaMs).coerceIn(0L, d))
    }

    fun changeSpeed(value: Float) {
        exo.setPlaybackSpeed(value)
    }

    /** Press and hold: play at 2x until [endBoost]. */
    fun startBoost() {
        if (boosting || released) return
        speedBeforeBoost = speed
        boosting = true
        exo.setPlaybackSpeed(2f)
    }

    /** Let go: back to the speed that was set before the hold. */
    fun endBoost() {
        if (!boosting) return
        boosting = false
        if (!released) exo.setPlaybackSpeed(speedBeforeBoost)
    }

    /** The highest video height chosen in Profile > Settings, or no limit. */
    private fun qualityCap(): Int {
        val chosen = AppSettings.maxQuality
        if (chosen > 0) return chosen
        // Auto on mobile data or another metered network: stop at 720p, so a weak signal
        // doesn't stall on 1080p. Picking a quality in Settings still wins.
        return if (NetworkMonitor.isMetered()) 720 else Int.MAX_VALUE
    }

    fun skipInfo(): SkipInfo? {
        val s = servers.getOrNull(serverIndex) ?: return null
        val sec = positionMs / 1000.0
        s.intro?.let {
            if (sec >= it.start && sec < it.end - 1) return SkipInfo("Skip intro", (it.end * 1000).toLong())
        }
        s.outro?.let {
            if (sec >= it.start && sec < it.end - 1) return SkipInfo("Skip ending", (it.end * 1000).toLong())
        }
        return null
    }

    // ------------------------------------------------------ track pickers

    private fun rebuildTrackOptions() {
        if (released) return
        val tracks = exo.currentTracks
        val params = exo.trackSelectionParameters

        // Video quality: one entry per height, keeping the best bitrate for that height.
        val hasVideoOverride = params.overrides.values.any { it.type == C.TRACK_TYPE_VIDEO }
        val best = HashMap<Int, Triple<Tracks.Group, Int, Int>>()
        for (g in tracks.groups) {
            if (g.type != C.TRACK_TYPE_VIDEO) continue
            for (i in 0 until g.length) {
                if (!g.isTrackSupported(i)) continue
                val f = g.getTrackFormat(i)
                if (f.height <= 0) continue
                val cur = best[f.height]
                if (cur == null || f.bitrate > cur.third) best[f.height] = Triple(g, i, f.bitrate)
            }
        }
        val video = ArrayList<TrackChoice>()
        video.add(TrackChoice("Auto", !hasVideoOverride, null, 0))
        for (h in best.keys.sortedDescending()) {
            val entry = best.getValue(h)
            video.add(TrackChoice("${h}p", hasVideoOverride && entry.first.isTrackSelected(entry.second), entry.first, entry.second))
        }
        videoOptions = video

        // Subtitles
        val textDisabled = params.disabledTrackTypes.contains(C.TRACK_TYPE_TEXT)
        val text = ArrayList<TrackChoice>()
        for (g in tracks.groups) {
            if (g.type != C.TRACK_TYPE_TEXT || g.length == 0) continue
            val f = g.getTrackFormat(0)
            text.add(
                TrackChoice(
                    f.label ?: f.language ?: "Subtitles ${text.size + 1}",
                    !textDisabled && g.isSelected,
                    g,
                    0
                )
            )
        }
        val anySelected = text.any { it.selected }
        text.add(0, TrackChoice("Off", textDisabled || !anySelected, null, 0))
        textOptions = text

        // Audio tracks inside the stream
        val audio = ArrayList<TrackChoice>()
        for (g in tracks.groups) {
            if (g.type != C.TRACK_TYPE_AUDIO) continue
            for (i in 0 until g.length) {
                if (!g.isTrackSupported(i)) continue
                val f = g.getTrackFormat(i)
                val fromLang = f.language
                    ?.let { Locale.forLanguageTag(it).displayLanguage }
                    ?.takeIf { it.isNotBlank() }
                audio.add(
                    TrackChoice(
                        f.label ?: fromLang ?: "Track ${audio.size + 1}",
                        g.isTrackSelected(i),
                        g,
                        i
                    )
                )
            }
        }
        audioOptions = audio
    }

    fun selectVideo(choice: TrackChoice) {
        val b = exo.trackSelectionParameters.buildUpon()
        val g = choice.group
        if (g == null) {
            b.clearOverridesOfType(C.TRACK_TYPE_VIDEO)
        } else {
            b.setOverrideForType(TrackSelectionOverride(g.mediaTrackGroup, choice.index))
        }
        exo.trackSelectionParameters = b.build()
    }

    fun selectText(choice: TrackChoice) {
        val b = exo.trackSelectionParameters.buildUpon()
        val g = choice.group
        if (g == null) {
            b.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
        } else {
            b.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
            b.setOverrideForType(TrackSelectionOverride(g.mediaTrackGroup, 0))
        }
        exo.trackSelectionParameters = b.build()
    }

    fun selectAudio(choice: TrackChoice) {
        val g = choice.group ?: return
        exo.trackSelectionParameters = exo.trackSelectionParameters.buildUpon()
            .setOverrideForType(TrackSelectionOverride(g.mediaTrackGroup, choice.index))
            .build()
    }

    fun qualityLabel(): String = videoOptions.firstOrNull { it.selected }?.label ?: "Auto"
    fun subtitleLabel(): String = textOptions.firstOrNull { it.selected }?.label ?: "Off"
    fun audioLabel(): String {
        val inStream = audioOptions.firstOrNull { it.selected }?.label
        val base = if (dub) "English (Dub)" else "Japanese (Sub)"
        return if (audioOptions.size > 1 && inStream != null) "$base · $inStream" else base
    }

    // ----------------------------------------------- fullscreen / PiP

    fun enterFullscreen() {
        lock = Lock.Landscape
        activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
    }

    fun exitFullscreen() {
        lock = Lock.Portrait
        activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
    }

    fun setImmersive(on: Boolean) {
        val w = activity.window
        val ctl = WindowCompat.getInsetsController(w, w.decorView)
        if (on) {
            ctl.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            ctl.hide(WindowInsetsCompat.Type.systemBars())
        } else {
            ctl.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    fun enterPip(force: Boolean = false) {
        if (!pipSupported || released) return
        if (!force && !exo.isPlaying) return
        try {
            val vs = exo.videoSize
            var w = 16
            var h = 9
            if (vs.width > 0 && vs.height > 0) {
                w = vs.width
                h = vs.height
            }
            val ratio = w.toFloat() / h
            if (ratio < 0.5f || ratio > 2.3f) {
                w = 16
                h = 9
            }
            val params = PictureInPictureParams.Builder()
                .setAspectRatio(Rational(w, h))
                .build()
            activity.enterPictureInPictureMode(params)
        } catch (e: Exception) {
            // PiP not available right now; ignore.
        }
    }

    // ------------------------------------------------------ lifecycle

    fun saveProgress() {
        if (released) return
        val a = anime ?: return
        val state = exo.playbackState
        if (state == Player.STATE_IDLE) return
        val exoDur = exo.duration
        val dur = if (exoDur > 0) exoDur else durationMs
        if (dur <= 0) return
        val pos = if (state == Player.STATE_ENDED) dur else exo.currentPosition
        watch.checkFinished(pos, dur) // MeguAnimes change: also catches "Skip ending" to the very end
        Progress.record(animeId, a.title, a.cover, episode, dub, pos, dur, nextEpisode())
    }

    /**
     * MeguAnimes change: one tick of the watch recorder, for both engines. Only real playback
     * counts: ExoPlayer's isPlaying is false while paused, buffering, seeking or ended.
     */
    private fun recordWatch() {
        if (released || !exo.isPlaying) {
            watch.stopped()
            return
        }
        val d = exo.duration
        watch.sample(
            animeId = animeId,
            // Right after switching shows, [anime] can still be the previous one.
            anime = anime?.takeIf { it.id == animeId },
            episode = episode,
            dub = dub,
            positionMs = exo.currentPosition.coerceAtLeast(0L),
            durationMs = if (d > 0) d else durationMs
        )
    }

    fun onActivityStop() {
        endBoost()
        saveProgress()
        if (!activity.isInPictureInPictureMode) exo.pause()
    }

    fun release() {
        if (released) return
        saveProgress()
        // MeguAnimes change: save the watch time. Reopening for the other engine is not an exit.
        watch.stopped()
        if (activity.isFinishing) WatchStats.endSitting()
        boosting = false
        released = true
        LivePresence.detach(this)
        orientationListener.disable()
        exo.removeListener(listener)
        exo.release()
    }

    // ------------------------------------------------------- helpers

    private fun decoded(url: String): String =
        try {
            URLDecoder.decode(url, "UTF-8").lowercase()
        } catch (e: Exception) {
            url.lowercase()
        }

    private fun streamMime(url: String): String? {
        val d = decoded(url)
        return when {
            d.contains(".mpd") -> MimeTypes.APPLICATION_MPD
            d.contains(".mp4") && !d.contains(".m3u8") -> null
            else -> MimeTypes.APPLICATION_M3U8
        }
    }

    private fun subtitleMime(url: String): String {
        val d = decoded(url)
        return when {
            d.contains(".srt") -> MimeTypes.APPLICATION_SUBRIP
            d.contains(".ass") || d.contains(".ssa") -> MimeTypes.TEXT_SSA
            else -> MimeTypes.TEXT_VTT
        }
    }

    private fun languageCode(label: String): String? {
        val l = label.lowercase()
        return when {
            l.startsWith("english") -> "en"
            l.startsWith("arabic") -> "ar"
            l.startsWith("french") -> "fr"
            l.startsWith("german") -> "de"
            l.startsWith("italian") -> "it"
            l.startsWith("portuguese") -> "pt"
            l.startsWith("russian") -> "ru"
            l.startsWith("spanish") -> "es"
            l.startsWith("indonesian") || l.startsWith("bahasa") -> "id"
            else -> null
        }
    }
}
