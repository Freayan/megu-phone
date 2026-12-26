package com.megu.phone.data

import org.json.JSONArray
import org.json.JSONObject

/*
 * MeguAnimes change: the recap's music without anything from Android: the question asked of
 * AnimeThemes, the reading of its answer, and which song is heard on which card. New file.
 */

/** A show's opening song and where its audio is. [artist] is empty when nobody is credited. */
data class ThemeSong(val title: String, val artist: String, val url: String)

/**
 * One request for every show at once; each show's answer comes back under "s<AniList id>".
 * The field names are those of https://rs.animethemes.moe/graphql.
 */
fun themeQuery(ids: List<Int>): String = buildString {
    append("query {")
    for (id in ids) {
        append(" s$id: filterAnimeByExternalSite(site: ANILIST, id: [$id]) {")
        append(" themes { type sequence slug")
        append(" song { title { romaji native } staff { role alias relevance artist { name { main } } } }")
        append(" entries { version nsfw videos { edges { node { audio { link } } } } } } }")
    }
    append(" }")
}

/** The first opening of each show in the answer's "data". A show with none is left out. */
fun parseThemes(data: JSONObject, ids: List<Int>): Map<Int, ThemeSong> {
    val out = LinkedHashMap<Int, ThemeSong>()
    for (id in ids) {
        val song = data.optJSONArray("s$id").objects()
            .flatMap { it.optJSONArray("themes").objects() }
            .filter { it.text("type") == "OP" }
            // "OP1" before "OP2", and the plain one before a dubbed or special "OP1-EN".
            .sortedWith(compareBy<JSONObject>({ it.number("sequence", 1) }, { it.text("slug").length }))
            .firstNotNullOfOrNull { songOf(it) }
        if (song != null) out[id] = song
    }
    return out
}

private fun songOf(theme: JSONObject): ThemeSong? {
    val url = theme.optJSONArray("entries").objects()
        .filter { !it.optBoolean("nsfw", false) }
        .sortedBy { it.number("version", 1) }
        .flatMap { it.optJSONObject("videos")?.optJSONArray("edges").objects() }
        .firstNotNullOfOrNull { edge ->
            edge.optJSONObject("node")?.optJSONObject("audio")?.text("link")?.takeIf { it.startsWith("http") }
        } ?: return null
    val song = theme.optJSONObject("song")
    val title = song?.optJSONObject("title")
    val name = title?.text("romaji").orEmpty().ifEmpty { title?.text("native").orEmpty() }
    val artists = song?.optJSONArray("staff").objects()
        .filter { it.text("role").contains("perform", ignoreCase = true) }
        .sortedBy { it.number("relevance", 1) }
        .map { staff ->
            staff.text("alias").ifEmpty { staff.optJSONObject("artist")?.optJSONObject("name")?.text("main").orEmpty() }
        }
        .filter { it.isNotEmpty() }
        .distinct()
        .take(3)
    return ThemeSong(name.ifEmpty { "Opening" }, artists.joinToString(", "), url)
}

/** A string that is missing or null reads as empty, never as the word "null". */
private fun JSONObject.text(key: String): String = if (isNull(key)) "" else optString(key)

private fun JSONObject.number(key: String, otherwise: Int): Int = if (isNull(key)) otherwise else optInt(key, otherwise)

private fun JSONArray?.objects(): List<JSONObject> =
    if (this == null) emptyList() else (0 until length()).mapNotNull { optJSONObject(it) }

/**
 * Which show's opening is heard on each card, by show id, or null for quiet.
 *
 * The cards before the reveal count down from number five to number two. The number one's opening is
 * held back for the reveal and then stays to the end; the reveal card is listed with it, and the
 * screen keeps it quiet until the show has been named. [top] is the shows in order, most watched
 * first, and [found] the ones that have a song.
 */
fun yearSoundtrack(cards: List<AnimeYearCard>, top: List<Int>, found: Set<Int>): List<Int?> {
    val reveal = cards.indexOf(AnimeYearCard.REVEAL)
    if (reveal < 0) return List(cards.size) { null }
    val number = top.firstOrNull()?.takeIf { it in found }
    // Lowest place first, so it climbs. Short of cards, the lowest places are the ones left out.
    val countdown = top.drop(1).take(4).filter { it in found }.asReversed().takeLast(reveal)
    return List(cards.size) { card ->
        when {
            card >= reveal -> number
            countdown.isEmpty() -> null
            else -> countdown[card * countdown.size / reveal]
        }
    }
}
