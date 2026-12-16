package com.megu.phone.discord

import com.megu.phone.data.AppSettings

/**
 * The activity types that make sense for this app. [id] is the number Discord uses
 * (0 Playing, 2 Listening, 3 Watching, 5 Competing); [heading] starts the card's first line.
 */
enum class PresenceKind(val id: Int, val label: String, val heading: String) {
    Watching(3, "Watching", "Watching"),
    Playing(0, "Playing", "Playing"),
    Listening(2, "Listening", "Listening to"),
    Competing(5, "Competing", "Competing in");

    companion object {
        fun fromId(id: Int): PresenceKind = values().firstOrNull { it.id == id } ?: Watching
    }
}

/** What the Discord card says: [details] is the bold line, [state] the line under it. */
class PresenceCard(val kind: PresenceKind, val details: String?, val state: String?) {
    /** The small first line of the card, for example "Watching MeguAnimes". */
    val heading: String get() = kind.heading + " " + PresenceFormat.APP_NAME
}

/** Turns what is playing plus the Discord settings into the card. Pure text, no Discord calls. */
object PresenceFormat {
    /** The name Discord shows after the activity type. It comes from the Discord application. */
    const val APP_NAME = "MeguAnimes"

    private const val DOT = " \u00B7 "

    /**
     * [episode] is a short label such as "Episode 5". [audio] is "Sub" or "Dub" and [quality] is
     * something like "1080p"; either may be null when unknown. The settings decide what is kept.
     */
    fun build(
        title: String,
        episode: String,
        audio: String?,
        quality: String?,
        paused: Boolean = false
    ): PresenceCard {
        val kind = PresenceKind.fromId(AppSettings.discordType)
        val episodeLine = listOfNotNull(
            episode,
            audio.takeIf { AppSettings.discordShowAudio },
            quality.takeIf { AppSettings.discordShowQuality },
            "Paused".takeIf { paused }
        ).filter { it.isNotBlank() }.joinToString(DOT)
        val titleLine = title.takeIf { !AppSettings.discordHideTitle && it.isNotBlank() }
        val ordered = if (AppSettings.discordLeadTitle) {
            listOf(titleLine, episodeLine)
        } else {
            listOf(episodeLine, titleLine)
        }
        val lines = ordered.filterNotNull().filter { it.isNotBlank() }
        return PresenceCard(kind, lines.getOrNull(0), lines.getOrNull(1))
    }

    /** A made-up episode, used for the preview and the test status. */
    fun sample(): PresenceCard = build("Frieren: Beyond Journey's End", "Episode 5", "Sub", "1080p")
}

/** The "Watch now" button: it opens the anime's page on meguanime.com. */
object PresenceLinks {
    const val BUTTON_LABEL = "Watch now"
    private const val SITE = "https://meguanime.com/anime/"

    /** "Temppal: Item no Chikara" -> "temppal-item-no-chikara". Empty when nothing is left. */
    fun slug(title: String): String {
        val plain = java.text.Normalizer.normalize(title, java.text.Normalizer.Form.NFD)
            .replace(Regex("\\p{Mn}+"), "")
            .lowercase()
        return plain.replace(Regex("[^a-z0-9]+"), "-").trim('-')
    }

    /** The anime's page: /anime/<AniList id>/<romaji slug>. Null when there is no usable id. */
    fun watchUrl(animeId: Int, romaji: String): String? {
        if (animeId <= 0) return null
        val name = slug(romaji)
        return if (name.isEmpty()) SITE + animeId else SITE + animeId + "/" + name
    }
}
