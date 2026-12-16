package com.megu.phone.platform

/**
 * The few log calls the data layer makes (it used android.util.Log). Android forwards them to
 * logcat, desktop writes them to the console.
 */
object Log {
    fun d(tag: String, message: String) = platformLog(LEVEL_DEBUG, tag, message, null)

    fun w(tag: String, message: String, error: Throwable? = null) =
        platformLog(LEVEL_WARN, tag, message, error)

    fun e(tag: String, message: String, error: Throwable? = null) =
        platformLog(LEVEL_ERROR, tag, message, error)
}

internal const val LEVEL_DEBUG = 0
internal const val LEVEL_WARN = 1
internal const val LEVEL_ERROR = 2

internal expect fun platformLog(level: Int, tag: String, message: String, error: Throwable?)
