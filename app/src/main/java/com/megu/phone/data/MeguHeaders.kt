package com.megu.phone.data

import com.music.bitchord.BuildConfig
import okhttp3.Interceptor
import okhttp3.Response

/**
 * Adds headers to requests that go to meguanime.com, so the site's anti-scraper check can
 * tell this app apart from a scraper replaying a stolen link.
 *
 * Always (when the build has a key): "X-Megu-App: <MEGU_APP_KEY>".
 *
 * MeguAnimes change: only when "Site compatibility mode" (now in the hidden developer settings)
 * is on, and only with the site owner's agreement: the headers the website's own player would send
 * (Origin, Referer, Sec-Fetch-*, Accept-Language). The User-Agent stays the honest
 * "MeguAnimes/<version>" either way.
 *
 * - Only sent to meguanime.com and its subdomains, never to any other host.
 * - Added as a network interceptor, so it is decided again for every redirect hop and
 *   is never carried along to a different site.
 * - A header the request already carries is left alone.
 * - The key ships inside the APK, so it identifies the app but is not a password.
 * - If the video playlists are served from another domain, add it to HOSTS.
 */
object MeguHeaders : Interceptor {
    const val HEADER = "X-Megu-App"

    private const val SITE_ORIGIN = "https://meguanime.com"
    private val HOSTS = listOf("meguanime.com")

    private fun isSite(host: String) = HOSTS.any { host == it || host.endsWith(".$it") }

    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        if (!isSite(request.url.host)) return chain.proceed(request)

        val key = BuildConfig.MEGU_APP_KEY
        val compat = AppSettings.siteCompatActive
        if (key.isEmpty() && !compat) return chain.proceed(request)

        val b = request.newBuilder()
        if (key.isNotEmpty()) b.header(HEADER, key)
        if (compat) {
            fun missing(name: String) = request.header(name) == null
            if (missing("Origin")) b.header("Origin", SITE_ORIGIN)
            if (missing("Referer")) b.header("Referer", "$SITE_ORIGIN/")
            if (missing("Sec-Fetch-Site")) b.header("Sec-Fetch-Site", "same-origin")
            if (missing("Sec-Fetch-Mode")) b.header("Sec-Fetch-Mode", "cors")
            if (missing("Sec-Fetch-Dest")) b.header("Sec-Fetch-Dest", "empty")
            if (missing("Accept-Language")) b.header("Accept-Language", "en-US,en;q=0.9")
        }
        return chain.proceed(b.build())
    }
}
