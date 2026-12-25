package com.megu.phone.data

import java.time.LocalDate

/*
 * MeguAnimes change: what the anime Replay's story cards and shared pictures are made from.
 * Plain Kotlin, nothing from Android.
 */

/** The story cards, in the order they are shown. */
enum class AnimeStoryPage { INTRO, TIME, TOP_ANIME, GENRES, STUDIOS, COMPLETED, HABITS, SUMMARY }

/**
 * The same period with every 18+ show left out. Everything that can be shared is drawn from this.
 *
 * The hour of day is only kept for the day as a whole, so on a day with both kinds it still holds
 * all of that day; it is only used to say when most watching happens.
 */
fun WatchSummary.withoutAdult(): WatchSummary {
    val shows = anime.filter { !it.isAdult }
    if (shows.size == anime.size) return this
    val kept = LinkedHashMap<LocalDate, DayWatch>()
    for ((date, day) in days) {
        val ms = shows.sumOf { it.days[date]?.ms ?: 0L }
        val episodes = shows.sumOf { it.days[date]?.episodes ?: 0 }
        if (ms > 0L || episodes > 0) kept[date] = DayWatch(ms, episodes, day.hours)
    }
    return WatchSummary(shows, kept)
}

/** Shows that can be named, most watched first: one played before its details arrived has none. */
fun WatchSummary.namedAnime(): List<AnimeWatch> = anime.filter { it.title.isNotBlank() }

/** Shows completed in the period that can be named, newest first. */
fun WatchSummary.namedCompleted(): List<AnimeWatch> =
    completed.filter { it.title.isNotBlank() }.sortedByDescending { it.completed }

/** The cards there is something to say on. */
fun WatchSummary.storyPages(): List<AnimeStoryPage> = AnimeStoryPage.entries.filter { page ->
    when (page) {
        AnimeStoryPage.TOP_ANIME -> namedAnime().isNotEmpty()
        AnimeStoryPage.GENRES -> topGenres().isNotEmpty()
        AnimeStoryPage.STUDIOS -> topStudios().isNotEmpty()
        AnimeStoryPage.COMPLETED -> namedCompleted().isNotEmpty()
        else -> true
    }
}

/** The cover a card is washed in: the one belonging to what the card is about. */
fun WatchSummary.storyCover(page: AnimeStoryPage): String? {
    fun first(shows: List<AnimeWatch>, matches: (AnimeWatch) -> Boolean): String? =
        shows.firstOrNull { !it.cover.isNullOrEmpty() && matches(it) }?.cover
    return when (page) {
        AnimeStoryPage.GENRES -> {
            val top = topGenres().firstOrNull()?.name
            first(anime) { top in it.genres }
        }
        AnimeStoryPage.STUDIOS -> {
            val top = topStudios().firstOrNull()?.name
            first(anime) { top in it.studios }
        }
        AnimeStoryPage.COMPLETED -> first(namedCompleted()) { true }
        else -> first(namedAnime()) { true }
    }
}
