package com.megu.phone.data

import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi

/**
 * Decodes base64url text (the URL-safe alphabet, "-" and "_") into UTF-8 text. The "=" padding may
 * be there or not: login tokens (JWTs) leave it out. This is what android.util.Base64.decode did
 * with URL_SAFE | NO_PADDING | NO_WRAP. Throws IllegalArgumentException on text that is not base64.
 */
@OptIn(ExperimentalEncodingApi::class)
fun decodeBase64UrlToString(text: String): String =
    Base64.UrlSafe.withPadding(Base64.PaddingOption.PRESENT_OPTIONAL).decode(text).decodeToString()
