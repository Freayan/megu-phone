package com.megu.phone.discord

import android.app.Activity
import android.content.Context
import android.os.SystemClock
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** Who is signed in, for showing on the Discord screen. */
class DiscordProfile(
    val id: String,
    val username: String,
    val displayName: String,
    val avatarUrl: String
)

/** How the app is connected to Discord right now. */
enum class DiscordConnection { Off, Connecting, Connected, Failed }

/**
 * "Log in with Discord": the official OAuth2 sign-in through the browser. The user types their
 * password on Discord's own page; the app only receives a limited token for MeguAnimes (name,
 * avatar and presence, nothing else) and keeps it encrypted on the phone. Logging out deletes it
 * and tells Discord to forget it.
 *
 * Everything here is guarded: a problem becomes a short message on the screen, never a crash.
 */
object DiscordAuth {
    private const val TAG = "MeguDiscord"
    private const val READY = 3

    /** Refresh the access token when it has less than a day left. */
    private const val REFRESH_BEFORE_MS = 24L * 60 * 60 * 1000

    /** True while a login is stored on this phone. */
    var loggedIn by mutableStateOf(false)
        private set

    /** True while the browser sign-in is open. */
    var loggingIn by mutableStateOf(false)
        private set

    var connection by mutableStateOf(DiscordConnection.Off)
        private set

    /** The last thing worth telling the user, empty when there is nothing. */
    var message by mutableStateOf("")
        private set

    var profile by mutableStateOf<DiscordProfile?>(null)
        private set

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val lock = Mutex()
    private var job: Job? = null
    private var restored = false

    /** Reads what is stored (fast, does not load Discord). Call when the screen opens. */
    fun restore(context: Context) {
        if (restored) return
        restored = true
        try {
            val app = context.applicationContext
            loggedIn = TokenStore.load(app) != null
            profile = if (loggedIn) TokenStore.loadProfile(app) else null
        } catch (t: Throwable) {
            Log.e(TAG, "restore failed", t)
        }
    }

    /** Opens Discord's login page in the browser. */
    fun startLogin(activity: Activity) {
        if (loggingIn) return
        loggingIn = true
        message = "Opening Discord\u2026"
        job = scope.launch {
            lock.withLock {
                try {
                    login(activity)
                } catch (e: CancellationException) {
                    throw e
                } catch (t: Throwable) {
                    Log.e(TAG, "login failed", t)
                    message = "The Discord login failed: ${t.javaClass.simpleName}."
                } finally {
                    loggingIn = false
                }
            }
        }
    }

    /** Gives up waiting for the browser sign-in. */
    fun cancelLogin() {
        try {
            job?.cancel()
            if (loggingIn) DiscordBridge.nativeLoginAbort()
        } catch (t: Throwable) {
            Log.e(TAG, "cancel failed", t)
        }
        loggingIn = false
        message = "Login cancelled."
    }

    /** Logs out: forgets the login on this phone and tells Discord to do the same. */
    fun logout(activity: Activity?) {
        val app = activity?.applicationContext ?: return
        job?.cancel()
        scope.launch {
            try {
                val tokens = TokenStore.load(app)
                TokenStore.clear(app)
                loggedIn = false
                loggingIn = false
                profile = null
                connection = DiscordConnection.Off
                message = ""
                if (tokens != null && DiscordPresence.prepare(activity) == null) {
                    DiscordBridge.nativeDisconnect()
                    DiscordBridge.nativeRevoke(DiscordPresence.APP_ID, bytes(tokens.refresh))
                    // Let the request leave before the screen goes away.
                    repeat(10) {
                        DiscordBridge.nativePump()
                        delay(100L)
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                Log.e(TAG, "logout failed", t)
            }
        }
    }

    /** Connects now, from the screen (does nothing when already connected). */
    fun connect(activity: Activity) {
        scope.launch { ensureConnected(activity) }
    }

    /**
     * True when the app is signed in and connected to Discord, connecting first when needed.
     * False when there is no login or Discord can't be reached; the caller then falls back to
     * the Discord app.
     */
    suspend fun ensureConnected(activity: Activity?): Boolean {
        val app = activity?.applicationContext ?: return false
        return try {
            lock.withLock {
                if (TokenStore.load(app) == null) return@withLock false
                if (DiscordPresence.prepare(activity) != null) return@withLock false
                if (DiscordBridge.nativeStatus() == READY) {
                    connection = DiscordConnection.Connected
                    return@withLock true
                }
                connectLocked(app)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (t: Throwable) {
            Log.e(TAG, "connect failed", t)
            connection = DiscordConnection.Failed
            false
        }
    }

    // ---- the pieces below run with [lock] held

    private suspend fun login(activity: Activity) {
        val app = activity.applicationContext
        DiscordPresence.prepare(activity)?.let {
            message = it
            return
        }
        if (!DiscordBridge.nativeLoginStart(DiscordPresence.APP_ID)) {
            message = "Couldn't start the Discord login."
            return
        }
        message = "Waiting for you to log in on Discord\u2026"
        val answer = awaitAuth(5 * 60_000L)
        val parts = answer.split("\n")
        if (parts[0] != "token" || parts.size < 3) {
            message = parts.getOrNull(1)?.takeIf { it.isNotBlank() } ?: "The Discord login failed."
            return
        }
        val seconds = parts.getOrNull(3)?.toLongOrNull() ?: 604_800L
        val tokens = Tokens(parts[1], parts[2], System.currentTimeMillis() + seconds * 1000L)
        if (!TokenStore.save(app, tokens)) {
            message = "Couldn't keep the login safely on this phone."
            return
        }
        loggedIn = true
        message = ""
        connectLocked(app)
    }

    private suspend fun connectLocked(app: Context): Boolean {
        connection = DiscordConnection.Connecting
        message = ""
        var tokens: Tokens = TokenStore.load(app) ?: run {
            connection = DiscordConnection.Off
            return false
        }
        if (tokens.expiresAtMs - System.currentTimeMillis() < REFRESH_BEFORE_MS) {
            tokens = refreshLocked(app, tokens) ?: tokens
        }
        var refreshed = false
        while (true) {
            if (!DiscordBridge.nativeConnect(bytes(tokens.access))) {
                fail("Couldn't connect to Discord.")
                return false
            }
            val problem = awaitReady(20_000L)
            if (problem == null) {
                readProfile(app)
                connection = DiscordConnection.Connected
                return true
            }
            // 4004 is Discord saying the access token is no good: get a new one and try once more.
            if (problem.detail == 4004 && !refreshed) {
                refreshed = true
                val fresh = refreshLocked(app, tokens)
                if (fresh != null) {
                    tokens = fresh
                    continue
                }
                fail("Couldn't renew your Discord login. Try again later, or log out and in.")
                return false
            }
            fail(problem.text)
            return false
        }
    }

    /** Swaps the refresh token for new tokens and stores them. Null when that didn't work. */
    private suspend fun refreshLocked(app: Context, old: Tokens): Tokens? {
        if (!DiscordBridge.nativeRefresh(DiscordPresence.APP_ID, bytes(old.refresh))) return null
        val parts = awaitAuth(20_000L).split("\n")
        if (parts[0] != "token" || parts.size < 3) {
            Log.w(TAG, "refresh refused")
            return null
        }
        val seconds = parts.getOrNull(3)?.toLongOrNull() ?: 604_800L
        val fresh = Tokens(parts[1], parts[2], System.currentTimeMillis() + seconds * 1000L)
        // The old tokens no longer work, so the new ones must be saved or the login is lost.
        return if (TokenStore.save(app, fresh)) fresh else null
    }

    private class Problem(val text: String, val detail: Int)

    /** Waits for the connection to become ready. Null = ready, otherwise what went wrong. */
    private suspend fun awaitReady(timeoutMs: Long): Problem? {
        val end = SystemClock.elapsedRealtime() + timeoutMs
        while (SystemClock.elapsedRealtime() < end) {
            DiscordBridge.nativePump()
            if (DiscordBridge.nativeStatus() == READY) return null
            val info = DiscordBridge.nativeStatusInfo()?.toString(Charsets.UTF_8).orEmpty()
            val parts = info.split("\n")
            val error = parts.getOrNull(0)?.toIntOrNull() ?: 0
            val detail = parts.getOrNull(1)?.toIntOrNull() ?: 0
            val note = parts.getOrNull(2).orEmpty()
            if (note.isNotBlank()) return Problem(note, detail)
            if (error != 0 && DiscordBridge.nativeStatus() == 0) {
                return Problem("Couldn't connect to Discord (code $detail).", detail)
            }
            delay(200L)
        }
        return Problem("Discord didn't answer in time.", 0)
    }

    /** Waits for the answer of the running login or token call. */
    private suspend fun awaitAuth(timeoutMs: Long): String {
        val end = SystemClock.elapsedRealtime() + timeoutMs
        while (SystemClock.elapsedRealtime() < end) {
            currentCoroutineContext().ensureActive()
            DiscordBridge.nativePump()
            val line = DiscordBridge.nativeAuthPoll()?.toString(Charsets.UTF_8).orEmpty()
            if (line.startsWith("token") || line.startsWith("error")) return line
            delay(200L)
        }
        return "error\nDiscord didn't answer in time."
    }

    private fun readProfile(app: Context) {
        try {
            val raw = DiscordBridge.nativeProfile()?.toString(Charsets.UTF_8) ?: return
            val parts = raw.split("\n")
            if (parts.size < 4) return
            val found = DiscordProfile(
                id = parts[0],
                username = parts[1],
                displayName = parts[2].ifBlank { parts[1] },
                avatarUrl = parts[3]
            )
            profile = found
            TokenStore.saveProfile(app, found)
        } catch (t: Throwable) {
            Log.e(TAG, "profile failed", t)
        }
    }

    private fun fail(text: String) {
        connection = DiscordConnection.Failed
        message = text
    }

    private fun bytes(text: String): ByteArray = text.toByteArray(Charsets.UTF_8)
}

private class Tokens(val access: String, val refresh: String, val expiresAtMs: Long)

/**
 * Keeps the login on the phone. The tokens are encrypted with a key that never leaves the phone's
 * secure key store; if that key is lost (new phone, restored backup) the login simply reads as
 * "not logged in".
 */
private object TokenStore {
    private const val TAG = "MeguDiscord"
    private const val PREFS = "megu_discord_auth"
    private const val ALIAS = "megu_discord_tokens"
    private const val KEY_BLOB = "login"

    private fun key(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore")
        store.load(null)
        (store.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(
            KeyGenParameterSpec.Builder(
                ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
        )
        return generator.generateKey()
    }

    fun save(context: Context, tokens: Tokens): Boolean {
        return try {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, key())
            val plain = listOf(tokens.access, tokens.refresh, tokens.expiresAtMs.toString())
                .joinToString("\n")
            val sealed = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
            val blob = Base64.encodeToString(cipher.iv, Base64.NO_WRAP) + ":" +
                Base64.encodeToString(sealed, Base64.NO_WRAP)
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit().putString(KEY_BLOB, blob).commit()
        } catch (t: Throwable) {
            Log.e(TAG, "saving the login failed", t)
            false
        }
    }

    fun load(context: Context): Tokens? {
        return try {
            val blob = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .getString(KEY_BLOB, null) ?: return null
            val pieces = blob.split(":")
            if (pieces.size != 2) return null
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(
                Cipher.DECRYPT_MODE,
                key(),
                GCMParameterSpec(128, Base64.decode(pieces[0], Base64.NO_WRAP))
            )
            val plain = String(cipher.doFinal(Base64.decode(pieces[1], Base64.NO_WRAP)), Charsets.UTF_8)
            val parts = plain.split("\n")
            if (parts.size < 3) return null
            Tokens(parts[0], parts[1], parts[2].toLongOrNull() ?: 0L)
        } catch (t: Throwable) {
            Log.w(TAG, "reading the login failed", t)
            null
        }
    }

    fun clear(context: Context) {
        try {
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().clear().commit()
        } catch (t: Throwable) {
            Log.e(TAG, "clearing the login failed", t)
        }
    }

    // The name and picture are not secret; they are kept so the screen can show them at once.
    fun saveProfile(context: Context, profile: DiscordProfile) {
        try {
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putString("p_id", profile.id)
                .putString("p_user", profile.username)
                .putString("p_name", profile.displayName)
                .putString("p_avatar", profile.avatarUrl)
                .apply()
        } catch (t: Throwable) {
            Log.e(TAG, "saving the profile failed", t)
        }
    }

    fun loadProfile(context: Context): DiscordProfile? {
        return try {
            val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            val user = prefs.getString("p_user", null) ?: return null
            DiscordProfile(
                id = prefs.getString("p_id", "").orEmpty(),
                username = user,
                displayName = prefs.getString("p_name", user).orEmpty(),
                avatarUrl = prefs.getString("p_avatar", "").orEmpty()
            )
        } catch (t: Throwable) {
            null
        }
    }
}
