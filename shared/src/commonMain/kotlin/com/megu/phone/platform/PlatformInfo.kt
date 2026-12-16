package com.megu.phone.platform

/*
 * Values the data layer needs that are different on each platform. Android reads them from the
 * build and the device; desktop from the system it runs on.
 */

/** The app's version name, as shown in the User-Agent ("MeguAnimes/<version>"). */
expect val platformAppVersion: String

/**
 * The value of the X-Megu-App header that tells meguanime.com this is the app and not a scraper.
 * Empty means the header is not sent.
 */
expect val platformAppKey: String

/** The device name meguanime.com lists when you link this device (at most 40 characters). */
expect fun platformDeviceName(): String

/** The "Android <x>" part of the User-Agent. */
expect fun platformUserAgentOsVersion(): String

/** What video hosts get as User-Agent: the plain agent of the platform's own HTTP stack. */
expect fun platformPlainUserAgent(): String
