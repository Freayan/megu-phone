package com.megu.phone.data

import java.time.LocalDate

/*
 * MeguAnimes change: a made-up year of watching, so the December recap can be tried from the
 * developer page before there is enough real watching to fill it. Never saved, never counted.
 * New file.
 */

private class SampleShow(val id: Int, val title: String, val genres: List<String>, val studio: String)

/** Five well-known shows by their AniList ids, most watched first. */
private val SAMPLE_SHOWS = listOf(
    SampleShow(9253, "Steins;Gate", listOf("Sci-Fi", "Thriller"), "White Fox"),
    SampleShow(16498, "Attack on Titan", listOf("Action", "Drama"), "Wit Studio"),
    SampleShow(1535, "Death Note", listOf("Mystery", "Thriller"), "Madhouse"),
    SampleShow(5114, "Fullmetal Alchemist: Brotherhood", listOf("Action", "Adventure"), "bones"),
    SampleShow(101922, "Demon Slayer", listOf("Action", "Fantasy"), "ufotable"),
)

val SAMPLE_IDS: List<Int> = SAMPLE_SHOWS.map { it.id }

private const val MINUTE_MS = 60_000L

/** The sample year. [details] supplies real titles and covers when they could be fetched. */
fun sampleYear(year: Int, details: Map<Int, Anime> = emptyMap()): WatchSummary {
    val shows = SAMPLE_SHOWS.mapIndexed { place, show ->
        val known = details[show.id]
        // Each place is watched on two days fewer than the one above, which keeps the order.
        val days = (0 until 12 - place * 2).associate { month ->
            val minutes = if (place == 0 && month == 2) 200L else 70L
            LocalDate.of(year, month + 1, 3 + place * 4) to AnimeDay(minutes * MINUTE_MS, 0L, 3)
        }
        AnimeWatch(
            id = show.id,
            title = known?.title?.takeIf { it.isNotBlank() } ?: show.title,
            cover = known?.cover,
            genres = known?.genres?.takeIf { it.isNotEmpty() } ?: show.genres,
            studios = known?.studios?.takeIf { it.isNotEmpty() } ?: listOf(show.studio),
            isAdult = false,
            subMs = days.values.sumOf { it.subMs },
            dubMs = 0L,
            episodes = days.values.sumOf { it.episodes },
            completed = if (place < 2) days.keys.max() else null,
            days = days,
        )
    }
    val watched = java.util.TreeMap<LocalDate, DayWatch>()
    for (show in shows) {
        for ((date, day) in show.days) {
            // All of it late at night, so the clock card has something to say.
            watched[date] = DayWatch(day.ms, day.episodes, List(24) { if (it == 22) day.ms else 0L })
        }
    }
    return WatchSummary(shows, watched)
}
