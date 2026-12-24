package com.megu.phone.data

import java.time.LocalDate

/*
 * MeguAnimes change: the charts and habits worked out from a [WatchSummary], for the anime Replay
 * page (and the story cards and year recap after it). Plain Kotlin, nothing from Android.
 */

/** One line of the genre or studio chart. */
data class ReplayRank(val name: String, val ms: Long, val shows: Int)

/** Nothing was watched or finished in the period. */
val WatchSummary.isEmpty: Boolean get() = totalMs <= 0L && episodes == 0

/** Most watched first. A show's whole time counts for each of its genres. */
fun WatchSummary.topGenres(): List<ReplayRank> = rankBy { it.genres }

/** Most watched first. A show's whole time counts for each of its studios. */
fun WatchSummary.topStudios(): List<ReplayRank> = rankBy { it.studios }

private fun WatchSummary.rankBy(names: (AnimeWatch) -> List<String>): List<ReplayRank> {
    val time = HashMap<String, Long>()
    val shows = HashMap<String, Int>()
    for (show in anime) {
        for (name in names(show).distinct()) {
            if (name.isBlank()) continue
            time[name] = (time[name] ?: 0L) + show.totalMs
            shows[name] = (shows[name] ?: 0) + 1
        }
    }
    return time.map { (name, ms) -> ReplayRank(name, ms, shows.getValue(name)) }
        .filter { it.ms > 0L }
        .sortedWith(compareByDescending<ReplayRank> { it.ms }.thenBy { it.name })
}

/** The hour of the day with the most watching, 0 to 23; null when nothing was watched. */
val WatchSummary.peakHour: Int?
    get() {
        val byHour = hours
        val best = byHour.indices.maxByOrNull { byHour[it] } ?: return null
        return best.takeIf { byHour[it] > 0L }
    }

/** The day with the most watching, and how much that was. */
val WatchSummary.busiestDay: Pair<LocalDate, Long>?
    get() = days.entries
        .filter { it.value.ms > 0L }
        .maxByOrNull { it.value.ms }
        ?.let { it.key to it.value.ms }

/** Days with something watched on them. */
val WatchSummary.daysWatched: Int get() = days.values.count { it.ms > 0L }

/** The longest run of days in a row with something watched. */
val WatchSummary.longestStreak: Int
    get() {
        var best = 0
        var run = 0
        var previous: LocalDate? = null
        for ((date, day) in days) {
            if (day.ms <= 0L) continue
            run = if (previous?.plusDays(1) == date) run + 1 else 1
            previous = date
            best = maxOf(best, run)
        }
        return best
    }

/** The share of the time that was subbed, 0 to 100; null when nothing was watched. */
val WatchSummary.subPercent: Int?
    get() {
        val total = totalMs
        if (total <= 0L) return null
        return ((subMs * 100 + total / 2) / total).toInt()
    }
