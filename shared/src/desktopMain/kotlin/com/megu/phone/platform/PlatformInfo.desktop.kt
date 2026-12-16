package com.megu.phone.platform

/**
 * The desktop app's version. Keep it equal to appVersionName in gradle/libs.versions.toml (it is not
 * generated yet; packaging, Agent 7, can replace this with a build-time value).
 */
internal const val DESKTOP_APP_VERSION = "0.11.37"

/**
 * The same character set the Android build lets through into BuildConfig.MEGU_APP_KEY. On desktop the
 * key is read when the app starts, from the MEGU_APP_KEY environment variable; without it the header
 * is simply not sent (how the desktop app identifies itself to the site is the owner's decision).
 */
internal fun cleanAppKey(raw: String?): String =
    (raw ?: "").replace(Regex("[^A-Za-z0-9._~+/=-]"), "")

actual val platformAppVersion: String get() = DESKTOP_APP_VERSION

actual val platformAppKey: String by lazy { cleanAppKey(System.getenv("MEGU_APP_KEY")) }

actual fun platformDeviceName(): String {
    val os = System.getProperty("os.name").orEmpty().lowercase()
    return when {
        "mac" in os -> "Mac"
        "win" in os -> "Windows PC"
        "linux" in os -> "Linux PC"
        else -> "Desktop PC"
    }
}

// The first desktop build sends exactly what the phone sends (same text, a fixed Android version), so
// the site and the video hosts see the same shape of agent. Whether they accept it from a PC still has
// to be tried (see the handoff); if they do not, change these two functions only.
actual fun platformUserAgentOsVersion(): String = "14"

actual fun platformPlainUserAgent(): String =
    System.getProperty("http.agent")?.takeIf { it.isNotBlank() }
        ?: "Dalvik/2.1.0 (Linux; U; Android ${platformUserAgentOsVersion()})"

internal actual fun platformLog(level: Int, tag: String, message: String, error: Throwable?) {
    val mark = when (level) {
        LEVEL_DEBUG -> "D"
        LEVEL_WARN -> "W"
        else -> "E"
    }
    System.err.println("$mark/$tag: $message")
    error?.printStackTrace()
}
