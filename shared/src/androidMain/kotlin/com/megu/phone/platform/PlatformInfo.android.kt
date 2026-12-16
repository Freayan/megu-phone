package com.megu.phone.platform

import android.os.Build
import com.megu.phone.BuildConfig
import java.util.Locale
import android.util.Log as AndroidLog

actual val platformAppVersion: String get() = BuildConfig.VERSION_NAME

actual val platformAppKey: String get() = BuildConfig.MEGU_APP_KEY

actual fun platformDeviceName(): String {
    val maker = Build.MANUFACTURER.orEmpty().replaceFirstChar { it.titlecase(Locale.ROOT) }
    return listOf(maker, Build.MODEL.orEmpty())
        .filter { it.isNotBlank() }
        .distinctBy { it.lowercase() }
        .joinToString(" ")
        .ifBlank { "Android phone" }
        .take(40)
}

actual fun platformUserAgentOsVersion(): String =
    (Build.VERSION.RELEASE ?: "")
        .filter { it.isLetterOrDigit() || it == '.' }
        .ifBlank { "14" }

actual fun platformPlainUserAgent(): String =
    System.getProperty("http.agent")?.takeIf { it.isNotBlank() }
        ?: "Dalvik/2.1.0 (Linux; U; Android ${Build.VERSION.RELEASE})"

internal actual fun platformLog(level: Int, tag: String, message: String, error: Throwable?) {
    when (level) {
        LEVEL_DEBUG -> AndroidLog.d(tag, message)
        LEVEL_WARN -> if (error != null) AndroidLog.w(tag, message, error) else AndroidLog.w(tag, message)
        else -> if (error != null) AndroidLog.e(tag, message, error) else AndroidLog.e(tag, message)
    }
}
