package com.megu.phone.data

import androidx.annotation.OptIn
import androidx.media3.common.StreamKey
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource

/**
 * MeguAnimes change: a STAND-IN for Megu's real Downloads layer (old `data/Downloads.kt`, 1,143
 * lines), which has not been copied into this repo yet. It has only the calls the player makes,
 * and says "nothing is downloaded", so the player always streams. When the real Downloads.kt is
 * brought over (with the Downloads screen), delete this file.
 */
data class LocalSub(val label: String, val path: String, val isDefault: Boolean)

@OptIn(UnstableApi::class)
class OfflineSource(
    val url: String,
    val mime: String?,
    val streamKeys: List<StreamKey>,
    val subs: List<LocalSub>,
    val server: StreamServer
)

@OptIn(UnstableApi::class)
object Downloads {
    fun keyOf(animeId: Int, episode: Int, dub: Boolean): String =
        "$animeId:$episode:" + (if (dub) "dub" else "sub")

    fun offlineSource(animeId: Int, episode: Int, dub: Boolean): OfflineSource? = null

    fun downloadedEpisodes(animeId: Int, dub: Boolean): List<Int> = emptyList()

    fun stub(animeId: Int): Anime? = null

    fun offlineDataSourceFactory(): DataSource.Factory =
        throw IllegalStateException("Downloads are not available in this build")
}
