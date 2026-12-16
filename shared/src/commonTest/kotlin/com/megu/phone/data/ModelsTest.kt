package com.megu.phone.data

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ModelsTest {
    private fun anime() = Anime(
        id = 1, idMal = null, title = "T", romaji = "R", cover = null, banner = null,
        episodes = null, duration = null, score = null, format = null, year = null,
        genres = emptyList(), description = "", status = null, nextEpisode = null, isAdult = false
    )

    @Test
    fun animeOptionalFieldsDefaultToEmpty() {
        val a = anime()
        assertTrue(a.related.isEmpty())
        assertTrue(a.synonyms.isEmpty())
        assertNull(a.titleEnglish)
        assertNull(a.titleRomaji)
        assertNull(a.titleNative)
    }

    @Test
    fun dataClassesCompareByValue() {
        assertEquals(TimeRange(1.0, 2.0), TimeRange(1.0, 2.0))
        assertEquals(anime(), anime().copy())
    }
}
