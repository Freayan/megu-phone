package com.megu.phone.discord

import android.app.Activity
import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import java.lang.ref.WeakReference

/** The native half (src/main/cpp). Only touched through [DiscordPresence]. */
object DiscordBridge {
    @JvmStatic external fun nativeInit(appId: Long): Boolean

    @JvmStatic external fun nativeUpdate(
        type: Int,
        name: ByteArray,
        details: ByteArray?,
        state: ByteArray?,
        startMs: Long,
        endMs: Long,
        statusDisplay: Int,
        image: ByteArray?,
        buttonLabel: ByteArray?,
        buttonUrl: ByteArray?
    ): Boolean

    @JvmStatic external fun nativeClear(): Boolean
    @JvmStatic external fun nativeCheckInstalled()
    @JvmStatic external fun nativeInstalled(): Int
    @JvmStatic external fun nativePump()
    @JvmStatic external fun nativeResult(): ByteArray?

    // Sign in with Discord and the connection that needs it (see DiscordAuth).
    @JvmStatic external fun nativeLoginStart(appId: Long): Boolean
    @JvmStatic external fun nativeLoginAbort()
    @JvmStatic external fun nativeAuthPoll(): ByteArray?
    @JvmStatic external fun nativeRefresh(appId: Long, refreshToken: ByteArray): Boolean
    @JvmStatic external fun nativeRevoke(appId: Long, token: ByteArray): Boolean
    @JvmStatic external fun nativeConnect(accessToken: ByteArray): Boolean
    @JvmStatic external fun nativeDisconnect()
    @JvmStatic external fun nativeStatus(): Int
    @JvmStatic external fun nativeStatusInfo(): ByteArray?
    @JvmStatic external fun nativeProfile(): ByteArray?
}

/**
 * Discord Rich Presence through the official Discord Social SDK. It works through the installed
 * Discord app, or, when the user has signed in with Discord (see [DiscordAuth]), through their
 * own login. The app never sees a Discord password. Everything here is safe to call on a phone
 * where the SDK cannot load: it returns a short message instead of crashing.
 */
object DiscordPresence {
    /** The public application id of "MeguAnimes" in the Discord developer portal. */
    const val APP_ID = 1581650700352622717L

    private const val TAG = "MeguDiscord"
    private const val STATUS_NAME = 0

    private var prepared = false
    private var failure: String? = null
    private var boundActivity: WeakReference<Activity>? = null

    /** Points the SDK at the screen that is open now (the player is a different screen). */
    private fun rebind(activity: Activity?) {
        if (activity == null || boundActivity?.get() === activity) return
        try {
            val init = Class.forName("com.discord.socialsdk.DiscordSocialSdkInit")
            init.getMethod("setEngineActivity", Activity::class.java).invoke(null, activity)
            boundActivity = WeakReference(activity)
        } catch (t: Throwable) {
            Log.w(TAG, "Couldn't point Discord at the current screen", t)
        }
    }

    /** Loads the native parts once. Returns null when ready, otherwise a short reason. */
    @Synchronized
    internal fun prepare(activity: Activity?): String? {
        if (prepared) {
            rebind(activity)
            return null
        }
        failure?.let { return it }
        if (activity == null) return "Couldn't reach the screen. Try again."
        return try {
            System.loadLibrary("megu_discord")
            // The SDK keeps the activity to find the app context and to reach the Discord app.
            val init = Class.forName("com.discord.socialsdk.DiscordSocialSdkInit")
            init.getMethod("setEngineActivity", Activity::class.java).invoke(null, activity)
            boundActivity = WeakReference(activity)
            if (!DiscordBridge.nativeInit(APP_ID)) {
                failure = "Discord didn't start on this phone."
                failure
            } else {
                prepared = true
                null
            }
        } catch (t: Throwable) {
            Log.e(TAG, "Discord SDK not available", t)
            val why = (t.cause ?: t)
            failure = "Discord isn't available on this phone (${why.javaClass.simpleName}: " +
                "${why.message.orEmpty().take(120)})."
            failure
        }
    }

    private fun bytes(text: String): ByteArray = text.toByteArray(Charsets.UTF_8)

    /** Sends [card] once as a test status and says in words what happened. */
    suspend fun showTest(activity: Activity?, card: PresenceCard): String {
        prepare(activity)?.let { return it }
        return try {
            // Signed in: send it through the login. Otherwise through the Discord app.
            val viaLogin = DiscordAuth.ensureConnected(activity)
            if (!viaLogin && !discordAppInstalled()) {
                return if (DiscordAuth.loggedIn) {
                    "Couldn't reach Discord with your login, and the Discord app isn't installed."
                } else {
                    "The Discord app isn't installed on this phone. Log in with Discord " +
                        "above to send the status without it."
                }
            }
            val sent = DiscordBridge.nativeUpdate(
                card.kind.id,
                bytes(PresenceFormat.APP_NAME),
                card.details?.let { bytes(it) },
                card.state?.let { bytes(it) },
                System.currentTimeMillis(),
                0L,
                STATUS_NAME,
                null,
                null,
                null
            )
            if (!sent) return "Couldn't send the status."
            val answer = awaitResult()
            if (answer == "ok") {
                (if (viaLogin) "Sent through your Discord login. " else "Sent. ") +
                    "Look at your Discord profile (it can take a few seconds)."
            } else {
                "Discord answered: $answer"
            }
        } catch (e: CancellationException) {
            throw e
        } catch (t: Throwable) {
            Log.e(TAG, "test status failed", t)
            "Failed: ${t.javaClass.simpleName}: ${t.message.orEmpty().take(120)}"
        }
    }

    // ---- live status from the player (see LivePresence). Quick calls that never throw.

    /** True while the live status goes through the user's Discord login, not the Discord app. */
    @Volatile
    var usingLogin = false
        private set

    /**
     * Loads Discord once and gets ready to send: through the user's Discord login when they are
     * signed in (that works even without the Discord app), otherwise through the Discord app,
     * which has to be installed. False means: don't try again.
     */
    suspend fun liveStart(activity: Activity?): Boolean {
        return try {
            if (prepare(activity) != null) return false
            if (DiscordAuth.ensureConnected(activity)) {
                usingLogin = true
                return true
            }
            usingLogin = false
            discordAppInstalled()
        } catch (e: CancellationException) {
            throw e
        } catch (t: Throwable) {
            Log.e(TAG, "live start failed", t)
            false
        }
    }

    /**
     * Sends the card. [startMs] / [endMs] are wall-clock times, 0 = none. [imageUrl] is the
     * cover's web address, or null to send no picture. [buttonUrl] is the "Watch now" link, or
     * null to send no button.
     */
    fun liveSend(
        card: PresenceCard,
        startMs: Long,
        endMs: Long,
        imageUrl: String?,
        buttonUrl: String? = null
    ): Boolean {
        return try {
            DiscordBridge.nativeUpdate(
                card.kind.id,
                bytes(PresenceFormat.APP_NAME),
                card.details?.let { bytes(it) },
                card.state?.let { bytes(it) },
                startMs,
                endMs,
                STATUS_NAME,
                imageUrl?.let { bytes(it) },
                buttonUrl?.let { bytes(PresenceLinks.BUTTON_LABEL) },
                buttonUrl?.let { bytes(it) }
            )
        } catch (t: Throwable) {
            Log.e(TAG, "live send failed", t)
            false
        }
    }

    fun liveClear(): Boolean {
        return try {
            DiscordBridge.nativeClear()
        } catch (t: Throwable) {
            Log.e(TAG, "live clear failed", t)
            false
        }
    }

    /** Lets the SDK deliver its answers. Called a few times a second while the player is open. */
    fun livePump() {
        try {
            DiscordBridge.nativePump()
        } catch (t: Throwable) {
            Log.e(TAG, "live pump failed", t)
        }
    }

    /** Removes the status again. */
    suspend fun clear(activity: Activity?): String {
        prepare(activity)?.let { return it }
        return try {
            if (!DiscordBridge.nativeClear()) return "Couldn't clear the status."
            repeat(5) {
                DiscordBridge.nativePump()
                delay(100L)
            }
            "Status cleared."
        } catch (e: CancellationException) {
            throw e
        } catch (t: Throwable) {
            Log.e(TAG, "clear failed", t)
            "Failed: ${t.javaClass.simpleName}: ${t.message.orEmpty().take(120)}"
        }
    }

    /** False only when Discord answers that the app is missing; a late answer counts as yes. */
    private suspend fun discordAppInstalled(): Boolean {
        DiscordBridge.nativeCheckInstalled()
        repeat(20) {
            DiscordBridge.nativePump()
            when (DiscordBridge.nativeInstalled()) {
                1 -> return true
                0 -> return false
            }
            delay(100L)
        }
        return true
    }

    private suspend fun awaitResult(): String {
        repeat(60) {
            DiscordBridge.nativePump()
            val text = DiscordBridge.nativeResult()?.toString(Charsets.UTF_8).orEmpty()
            if (text.isNotEmpty()) return text
            delay(100L)
        }
        return "no answer (is the Discord app open and signed in?)"
    }
}
