package com.megu.phone.data

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The rules in JsonCompat.kt, one by one. They are the rules org.json had. */
class JsonCompatTest {
    private fun obj(text: String) = parseJsonObject(text)

    @Test
    fun parsingRejectsTextThatIsNotTheRightKindOfJson() {
        assertFailsWith<JsonException> { parseJsonObject("") }
        assertFailsWith<JsonException> { parseJsonObject("<html>502 Bad Gateway</html>") }
        assertFailsWith<JsonException> { parseJsonObject("[1,2]") }
        assertFailsWith<JsonException> { parseJsonArray("{\"a\":1}") }
        assertEquals(2, parseJsonArray("[1,2]").length())
    }

    @Test
    fun missingAndNullFieldsGiveTheFallback() {
        val o = obj("""{"a":null,"b":"x"}""")
        assertEquals("", o.optString("missing"))
        assertEquals("fallback", o.optString("missing", "fallback"))
        assertEquals(7, o.optInt("missing", 7))
        assertEquals(7, o.optInt("a", 7))
        assertEquals(9L, o.optLong("a", 9L))
        assertTrue(o.optBoolean("missing", true))
        assertEquals(-1.0, o.optDouble("missing", -1.0))
        assertNull(o.optJSONObject("a"))
        assertNull(o.optJSONArray("b"))
    }

    @Test
    fun hasAndIsNullTellAbsentFromNull() {
        val o = obj("""{"a":null,"b":0}""")
        assertTrue(o.has("a"))
        assertTrue(o.isNull("a"))
        assertTrue(o.has("b"))
        assertFalse(o.isNull("b"))
        assertFalse(o.has("c"))
        assertTrue(o.isNull("c"))
    }

    @Test
    fun optStringTurnsNumbersAndBooleansIntoText_andJsonNullIntoTheWordNull() {
        val o = obj("""{"n":123,"f":1.5,"t":true,"z":null,"o":{"k":1}}""")
        assertEquals("123", o.optString("n"))
        assertEquals("1.5", o.optString("f"))
        assertEquals("true", o.optString("t"))
        assertEquals("null", o.optString("z"))
        assertEquals("""{"k":1}""", o.optString("o"))
        // This is what Sync relies on when the site stores anime_id as a number.
        assertEquals(123, o.optString("n").toIntOrNull())
    }

    @Test
    fun numbersConvertLikeOrgJson() {
        val o = obj("""{"i":12,"d":3.9,"s":"42","bad":"abc","big":1700000000000,"t":true,"neg":-4}""")
        assertEquals(12, o.optInt("i"))
        assertEquals(3, o.optInt("d"))
        assertEquals(42, o.optInt("s"))
        assertEquals(0, o.optInt("bad"))
        assertEquals(5, o.optInt("bad", 5))
        assertEquals(1700000000000L, o.optLong("big"))
        assertEquals(0L, o.optLong("t"))
        assertEquals(-4, o.optInt("neg"))
        assertEquals(3.9, o.optDouble("d", -1.0))
        assertEquals(12.0, o.optDouble("i", -1.0))
        assertEquals(42.0, o.optDouble("s", -1.0))
    }

    @Test
    fun booleansAcceptTheStringsTrueAndFalseInAnyCase() {
        val o = obj("""{"a":true,"b":false,"c":"TRUE","d":"False","e":"yes","f":1}""")
        assertTrue(o.optBoolean("a"))
        assertFalse(o.optBoolean("b", true))
        assertTrue(o.optBoolean("c"))
        assertFalse(o.optBoolean("d", true))
        assertTrue(o.optBoolean("e", true))
        assertFalse(o.optBoolean("e", false))
        assertTrue(o.optBoolean("f", true))
    }

    @Test
    fun getCallsThrowWhenTheFieldIsMissingOrTheWrongKind() {
        val o = obj("""{"s":"x","n":5,"z":null,"o":{},"a":[]}""")
        assertEquals(5, o.getInt("n"))
        assertEquals("x", o.getString("s"))
        assertEquals("5", o.getString("n"))
        assertEquals("null", o.getString("z"))
        assertNotNull(o.getJSONObject("o"))
        assertNotNull(o.getJSONArray("a"))
        assertFailsWith<JsonException> { o.getInt("missing") }
        assertFailsWith<JsonException> { o.getInt("s") }
        assertFailsWith<JsonException> { o.getInt("z") }
        assertFailsWith<JsonException> { o.getString("missing") }
        assertFailsWith<JsonException> { o.getJSONObject("a") }
        assertFailsWith<JsonException> { o.getJSONArray("o") }
    }

    @Test
    fun arraysReadLikeJSONArray() {
        val a = parseJsonArray("""[{"id":1},"text",7,null,[1]]""")
        assertEquals(5, a.length())
        assertEquals(1, a.getJSONObject(0).getInt("id"))
        assertNull(a.optJSONObject(1))
        assertNull(a.optJSONObject(99))
        assertFailsWith<JsonException> { a.getJSONObject(1) }
        assertFailsWith<JsonException> { a.getJSONObject(99) }
        assertEquals("text", a.getString(1))
        assertEquals("7", a.getString(2))
        assertEquals("null", a.getString(3))
        assertEquals("fallback", a.optString(99, "fallback"))
        assertEquals("", a.optString(99))
        assertEquals(7, a.getInt(2))
        assertFailsWith<JsonException> { a.getInt(1) }
    }

    @Test
    fun escapedSlashesInTextWrittenByTheAndroidAppAreRead() {
        // org.json wrote every "/" as "\/", so saved data is full of them.
        val o = obj("""{"cover":"https:\/\/s4.anilist.co\/file\/x.jpg","title":"Fate\/Zero"}""")
        assertEquals("https://s4.anilist.co/file/x.jpg", o.optString("cover"))
        assertEquals("Fate/Zero", o.getString("title"))
    }

    @Test
    fun theBuilderKeepsFieldOrderAndWritesNullsAndEscapes() {
        val text = JsonBuilder()
            .put("id", 5)
            .put("ts", 1700000000000L)
            .put("ok", true)
            .put("title", "He said \"hi\"")
            .put("cover", null)
            .toString()
        assertEquals("""{"id":5,"ts":1700000000000,"ok":true,"title":"He said \"hi\"","cover":null}""", text)
        // And what it writes reads back.
        val back = obj(text)
        assertEquals("He said \"hi\"", back.getString("title"))
        assertTrue(back.isNull("cover"))
        assertEquals(1700000000000L, back.optLong("ts"))
        assertTrue(JsonBuilder().isEmpty)
    }

    @Test
    fun arraysOfStringsRoundTrip() {
        val text = jsonArrayOfStrings(listOf("one piece", "a \"b\"")).toString()
        val back = parseJsonArray(text)
        assertEquals(listOf("one piece", "a \"b\""), (0 until back.length()).map { back.getString(it) })
    }
}
