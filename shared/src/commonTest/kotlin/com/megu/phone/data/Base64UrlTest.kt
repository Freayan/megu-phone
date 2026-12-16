package com.megu.phone.data

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class Base64UrlTest {
    @Test
    fun decodesWithoutPadding() {
        // How a JWT part looks: no "=" at the end.
        assertEquals("{\"sub\":\"u-42\"}", decodeBase64UrlToString("eyJzdWIiOiJ1LTQyIn0"))
    }

    @Test
    fun decodesWithPaddingToo() {
        assertEquals("{\"sub\":\"u-42\"}", decodeBase64UrlToString("eyJzdWIiOiJ1LTQyIn0="))
    }

    @Test
    fun decodesUrlSafeCharactersAndUtf8() {
        // This text needs "-" in base64url (where plain base64 has "+" or "/"), and has a non-ASCII letter.
        val text = "{\"sub\":\"user-\u00e9>?~\",\"n\":1}"
        assertEquals(text, decodeBase64UrlToString("eyJzdWIiOiJ1c2VyLcOpPj9-IiwibiI6MX0"))
    }

    @Test
    fun rejectsTextThatIsNotBase64() {
        assertFailsWith<IllegalArgumentException> { decodeBase64UrlToString("not base64!") }
    }
}
