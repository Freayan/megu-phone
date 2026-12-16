package com.megu.phone.data

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.megu.phone.storage.KeyValueStore
import com.megu.phone.storage.StoreFactory
import com.megu.phone.storage.StoreNames

/**
 * The few things you can change on the Profile screen: how the app looks and what the
 * player does by default. Stored on the phone. The values are Compose state, so changing
 * one redraws whatever is showing it straight away.
 */
object AppSettings {
    private var prefs: KeyValueStore? = null

    /** The colour theme, by id (see MeguThemes in Theme.kt). BitChord is the default. */
    var theme by mutableStateOf("bitchord")
        private set

    /** Pure black background in any theme (saves battery on OLED screens). */
    var amoled by mutableStateOf(false)
        private set

    /**
     * The look of the app: true = Modern (the BitChord-style look, the default), false = Legacy
     * (the look the app had before the overhaul).
     */
    var modernUi by mutableStateOf(true)
        private set

    /** Open shows in Dub by default (only when the show actually has a dub). */
    var defaultDub by mutableStateOf(false)
        private set

    /** Highest video height to start with: 0 = automatic, otherwise 1080 / 720 / 480. */
    var maxQuality by mutableIntStateOf(0)
        private set

    /** Press and hold the video to play at 2x until you let go. On by default. */
    var holdFor2x by mutableStateOf(true)
        private set

    /** Show the My List tab in the bottom bar. On by default; the saved list is kept either way. */
    var showMyList by mutableStateOf(true)
        private set

    /** Show what you are watching on your Discord profile. Off by default. */
    var discordEnabled by mutableStateOf(false)
        private set

    /** Discord activity type: 0 Playing, 2 Listening, 3 Watching (default), 5 Competing. */
    var discordType by mutableIntStateOf(3)
        private set

    /** Put the anime title on the bold line (otherwise the episode line leads). */
    var discordLeadTitle by mutableStateOf(true)
        private set

    /** Leave the anime title out of the status; only "Watching MeguAnimes" and the episode line show. */
    var discordHideTitle by mutableStateOf(false)
        private set

    /** Add Sub / Dub to the episode line. */
    var discordShowAudio by mutableStateOf(true)
        private set

    /** Add the video quality (for example 1080p) to the episode line. */
    var discordShowQuality by mutableStateOf(true)
        private set

    /** Send the anime cover's web address to Discord so it can show the picture. On by default. */
    var discordShowCover by mutableStateOf(true)

    /** Add a "Watch now" button that opens the anime's page on meguanime.com. On by default. */
    var discordShowButton by mutableStateOf(true)
        private set

    /**
     * Site compatibility mode: also send the website's own headers (Origin, Referer, Sec-Fetch-*)
     * to meguanime.com, which the site owner agreed to. On by default. This is the value the
     * Settings screen shows.
     */
    var siteCompat by mutableStateOf(true)
        private set

    /**
     * A plain copy of [siteCompat] for the network thread (see MeguHeaders): one volatile read per
     * request, no Compose state and no disk access, so the switch costs nothing while streaming.
     */
    @Volatile
    var siteCompatActive: Boolean = true
        private set

    /**
     * Experimental video player: play the way the TV app does (its source finder, its player
     * settings and its freeze recovery). Off by default. Read once when the player screen opens,
     * so a change applies to the next video that is opened.
     */
    var experimentalPlayer by mutableStateOf(false)
        private set

    // The accent colours of earlier versions, in their old order.
    private val legacyAccents = listOf("sakura", "sky", "mint", "amber", "lilac")

    fun init(stores: StoreFactory) {
        if (prefs != null) return
        val p = stores.open(StoreNames.SETTINGS)
        prefs = p
        amoled = p.getBoolean("amoled", false)
        modernUi = p.getBoolean("ui_modern", true)
        // Someone who picked an accent colour in an earlier version keeps it as their theme.
        theme = p.getString("theme", null)
            ?: if (p.contains("accent")) legacyAccents.getOrElse(p.getInt("accent", 0)) { "bitchord" } else "bitchord"
        defaultDub = p.getBoolean("dub", false)
        maxQuality = p.getInt("quality", 0)
        holdFor2x = p.getBoolean("hold2x", true)
        showMyList = p.getBoolean("mylist_tab", true)
        discordEnabled = p.getBoolean("discord_on", false)
        discordType = p.getInt("discord_type", 3)
        discordLeadTitle = p.getBoolean("discord_lead_title", true)
        discordHideTitle = p.getBoolean("discord_hide_title", false)
        discordShowAudio = p.getBoolean("discord_audio", true)
        discordShowQuality = p.getBoolean("discord_quality", true)
        discordShowCover = p.getBoolean("discord_cover", true)
        discordShowButton = p.getBoolean("discord_button", true)
        siteCompat = p.getBoolean("site_compat", true)
        siteCompatActive = siteCompat
        experimentalPlayer = p.getBoolean("experimental_player", false)
    }

    fun changeAmoled(value: Boolean) {
        amoled = value
        prefs?.edit()?.putBoolean("amoled", value)?.apply()
    }

    fun changeModernUi(value: Boolean) {
        modernUi = value
        prefs?.edit()?.putBoolean("ui_modern", value)?.apply()
    }

    fun changeTheme(id: String) {
        theme = id
        prefs?.edit()?.putString("theme", id)?.apply()
    }

    fun changeDefaultDub(value: Boolean) {
        defaultDub = value
        prefs?.edit()?.putBoolean("dub", value)?.apply()
    }

    fun changeMaxQuality(height: Int) {
        maxQuality = height
        prefs?.edit()?.putInt("quality", height)?.apply()
    }

    fun changeHoldFor2x(value: Boolean) {
        holdFor2x = value
        prefs?.edit()?.putBoolean("hold2x", value)?.apply()
    }

    fun changeShowMyList(value: Boolean) {
        showMyList = value
        prefs?.edit()?.putBoolean("mylist_tab", value)?.apply()
    }

    fun changeDiscordEnabled(value: Boolean) {
        discordEnabled = value
        prefs?.edit()?.putBoolean("discord_on", value)?.apply()
    }

    fun changeDiscordType(id: Int) {
        discordType = id
        prefs?.edit()?.putInt("discord_type", id)?.apply()
    }

    fun changeDiscordLeadTitle(value: Boolean) {
        discordLeadTitle = value
        prefs?.edit()?.putBoolean("discord_lead_title", value)?.apply()
    }

    fun changeDiscordHideTitle(value: Boolean) {
        discordHideTitle = value
        prefs?.edit()?.putBoolean("discord_hide_title", value)?.apply()
    }

    fun changeDiscordShowAudio(value: Boolean) {
        discordShowAudio = value
        prefs?.edit()?.putBoolean("discord_audio", value)?.apply()
    }

    fun changeDiscordShowQuality(value: Boolean) {
        discordShowQuality = value
        prefs?.edit()?.putBoolean("discord_quality", value)?.apply()
    }

    fun changeDiscordShowButton(value: Boolean) {
        discordShowButton = value
        prefs?.edit()?.putBoolean("discord_button", value)?.apply()
    }

    fun changeDiscordShowCover(value: Boolean) {
        discordShowCover = value
        prefs?.edit()?.putBoolean("discord_cover", value)?.apply()
    }

    fun changeSiteCompat(value: Boolean) {
        siteCompat = value
        siteCompatActive = value
        prefs?.edit()?.putBoolean("site_compat", value)?.apply()
    }

    fun changeExperimentalPlayer(value: Boolean) {
        experimentalPlayer = value
        prefs?.edit()?.putBoolean("experimental_player", value)?.apply()
    }
}
