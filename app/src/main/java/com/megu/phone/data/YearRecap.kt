package com.megu.phone.data

import java.time.LocalDate
import java.time.Month

/*
 * MeguAnimes change: what the December year recap is made from. Plain Kotlin, nothing from
 * Android. New file.
 */

/** The recap is a December thing, about the year that is ending; null the rest of the year. */
fun recapYear(today: LocalDate): Int? = if (today.month == Month.DECEMBER) today.year else null

/** The recap's cards, in order. [share] is the Replay story card whose picture stands for it. */
enum class AnimeYearCard(val share: AnimeStoryPage) {
    OPENER(AnimeStoryPage.INTRO),
    TIME(AnimeStoryPage.TIME),
    BUSIEST_DAY(AnimeStoryPage.HABITS),
    CLOCK(AnimeStoryPage.HABITS),
    GENRES(AnimeStoryPage.GENRES),
    STUDIOS(AnimeStoryPage.STUDIOS),
    REVEAL(AnimeStoryPage.TOP_ANIME),
    TOP_ANIME(AnimeStoryPage.TOP_ANIME),
    MONTHS(AnimeStoryPage.TIME),
    COMPLETED(AnimeStoryPage.COMPLETED),
    SUMMARY(AnimeStoryPage.SUMMARY),
}

/** Time watched in each month, January first. */
val WatchSummary.monthTotals: List<Long>
    get() {
        val months = LongArray(12)
        for ((date, day) in days) months[date.monthValue - 1] += day.ms
        return months.toList()
    }

/** The cards there is something to say on. */
fun WatchSummary.yearCards(): List<AnimeYearCard> = AnimeYearCard.entries.filter { card ->
    when (card) {
        AnimeYearCard.BUSIEST_DAY -> busiestDay != null
        AnimeYearCard.CLOCK -> peakHour != null
        AnimeYearCard.GENRES -> topGenres().isNotEmpty()
        AnimeYearCard.STUDIOS -> topStudios().isNotEmpty()
        AnimeYearCard.REVEAL -> namedAnime().isNotEmpty()
        // The reveal has already named the only one.
        AnimeYearCard.TOP_ANIME -> namedAnime().size > 1
        // One month is nothing to compare.
        AnimeYearCard.MONTHS -> monthTotals.count { it > 0L } > 1
        AnimeYearCard.COMPLETED -> namedCompleted().isNotEmpty()
        else -> true
    }
}

/** What someone who watches the most at [hour] is. */
fun watcherName(hour: Int): String = when (hour) {
    in 5..10 -> "an early bird"
    in 11..16 -> "a daytime watcher"
    in 17..21 -> "an evening watcher"
    else -> "a night owl"
}
