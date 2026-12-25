package com.megu.phone.ui

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.graphics.ColorUtils
import com.megu.phone.data.AnimeStoryPage
import com.megu.phone.data.ReplayRank
import com.megu.phone.data.WatchSummary
import com.megu.phone.data.namedAnime
import com.megu.phone.data.namedCompleted
import com.megu.phone.data.storyCover
import com.megu.phone.data.topGenres
import com.megu.phone.data.topStudios
import com.music.bitchord.R
import com.music.bitchord.data.stats.ReplayPeriod
import com.music.bitchord.ui.replay.Fonts
import com.music.bitchord.ui.replay.HeadlineRun
import com.music.bitchord.ui.replay.drawBackdrop
import com.music.bitchord.ui.replay.ellipsised
import com.music.bitchord.ui.replay.loadBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext

/*
 * MeguAnimes change: the anime Replay as one picture, 1080 by 1920, drawn by hand on a canvas like
 * the music Replay's ReplayPoster, whose background, fonts and helpers it uses. It is given a
 * summary that already has the 18+ shows taken out. New file; no BitChord file is changed by it.
 */

private const val WIDTH = 1080
private const val HEIGHT = 1920
private const val EDGE = 72f
private const val INNER = WIDTH - EDGE * 2

private const val SOFT = 0x99FFFFFF.toInt()
private const val FAINT = 0x73FFFFFF
private const val ACCENT = 0xFFFA2D48.toInt()

/** The card [page] as a picture, or the whole Replay when it is null. */
internal suspend fun renderAnimeReplayPoster(
    context: Context,
    summary: WatchSummary,
    period: ReplayPeriod,
    page: AnimeStoryPage?,
): Bitmap = coroutineScope {
    val lit = summary.storyCover(page ?: AnimeStoryPage.INTRO)
    val wanted = (summary.namedAnime().take(5) + summary.namedCompleted().take(6))
        .mapNotNull { show -> show.cover?.takeIf { it.isNotEmpty() } } + listOfNotNull(lit)
    val covers: Map<String, Bitmap?> = wanted.distinct()
        .associateWith { url -> async(Dispatchers.IO) { loadBitmap(context, url) } }
        .mapValues { it.value.await() }

    withContext(Dispatchers.Default) {
        val bitmap = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val type = Fonts(context)
        drawBackdrop(canvas, lit?.let { covers[it] }, page?.let { hueOf(it) } ?: 0f)
        header(canvas, context, type, period)
        if (page == null) {
            whole(canvas, context, type, summary, period, covers)
        } else {
            card(canvas, context, type, summary, period, page, covers)
        }
        canvas.drawText(
            "COUNTED ON THIS PHONE BY MEGUANIMES",
            EDGE,
            HEIGHT - 64f,
            type.label(24f, FAINT, tracking = 0.08f),
        )
        bitmap
    }
}

private fun header(canvas: Canvas, context: Context, type: Fonts, period: ReplayPeriod) {
    canvas.drawText("Replay · ${periodLabel(period)}", EDGE, 132f, type.heading(44f, Color.WHITE))
    val brand = type.heading(44f, Color.WHITE).apply { textAlign = Paint.Align.RIGHT }
    canvas.drawText("MeguAnimes", WIDTH - EDGE, 132f, brand)
    val logo = BitmapFactory.decodeResource(context.resources, R.drawable.megu_logo) ?: return
    val tall = 62f
    val wide = tall * logo.width / logo.height
    val right = WIDTH - EDGE - brand.measureText("MeguAnimes") - 16f
    canvas.drawBitmap(
        logo,
        null,
        RectF(right - wide, 140f - tall, right, 140f),
        Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG),
    )
}

// ── The whole Replay ────────────────────────────────────────────────────────

private fun whole(
    canvas: Canvas,
    context: Context,
    type: Fonts,
    summary: WatchSummary,
    period: ReplayPeriod,
    covers: Map<String, Bitmap?>,
) {
    canvas.drawText(watchTime(context, summary.totalMs), EDGE, 330f, type.heading(150f, Color.WHITE))
    val facts = "of anime ${periodPhrase(period)} · ${countOf(summary.anime.size, "show")} · " +
        countOf(summary.episodes, "episode")
    val factPaint = type.body(40f, SOFT)
    canvas.drawText(ellipsised(facts, factPaint, INNER), EDGE, 396f, factPaint)

    canvas.drawText("TOP ANIME", EDGE, 488f, type.label(28f, FAINT))
    summary.namedAnime().take(5).forEachIndexed { index, show ->
        val top = 516f + index * 168f
        canvas.drawText((index + 1).toString(), EDGE, top + 86f, type.heading(44f, ACCENT))
        poster(canvas, show.cover?.let { covers[it] }, show.title, EDGE + 62f, top, 96f, 144f)
        val textX = EDGE + 62f + 96f + 32f
        val name = type.body(46f, Color.WHITE, bold = true)
        canvas.drawText(ellipsised(show.title, name, WIDTH - EDGE - textX), textX, top + 68f, name)
        canvas.drawText(watchTime(context, show.totalMs), textX, top + 118f, type.body(36f, SOFT))
    }

    val genres = summary.topGenres().take(4)
    if (genres.isNotEmpty()) {
        canvas.drawText("TOP GENRES", EDGE, 1442f, type.label(28f, FAINT))
        val text = type.body(36f, Color.WHITE, bold = true)
        val chip = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x2EFFFFFF }
        var x = EDGE
        for (genre in genres) {
            val wide = text.measureText(genre.name) + 52f
            if (x + wide > WIDTH - EDGE) break
            canvas.drawRoundRect(RectF(x, 1472f, x + wide, 1540f), 34f, 34f, chip)
            canvas.drawText(genre.name, x + 26f, 1518f, text)
            x += wide + 14f
        }
    }
    val studios = summary.topStudios().take(3)
    if (studios.isNotEmpty()) {
        canvas.drawText("TOP STUDIOS", EDGE, 1632f, type.label(28f, FAINT))
        val text = type.body(44f, Color.WHITE, bold = true)
        canvas.drawText(ellipsised(studios.joinToString(" · ") { it.name }, text, INNER), EDGE, 1696f, text)
    }
}

// ── One card ────────────────────────────────────────────────────────────────

private fun card(
    canvas: Canvas,
    context: Context,
    type: Fonts,
    summary: WatchSummary,
    period: ReplayPeriod,
    page: AnimeStoryPage,
    covers: Map<String, Bitmap?>,
) {
    val top = sentence(canvas, type, animeHeadline(context, summary, page, period), 190f) + 64f
    when (page) {
        AnimeStoryPage.INTRO -> collage(canvas, summary, covers, top)
        AnimeStoryPage.TIME, AnimeStoryPage.HABITS -> {
            var y = top + 96f
            for ((value, label) in cardStats(context, summary, page)) {
                val figure = type.heading(96f, Color.WHITE)
                canvas.drawText(ellipsised(value, figure, INNER), EDGE, y, figure)
                canvas.drawText(label, EDGE, y + 60f, type.body(42f, SOFT))
                y += 200f
            }
        }
        AnimeStoryPage.TOP_ANIME -> topShows(canvas, context, type, summary, covers, top)
        AnimeStoryPage.GENRES -> names(canvas, context, type, summary.topGenres().take(5), top)
        AnimeStoryPage.STUDIOS -> names(canvas, context, type, summary.topStudios().take(5), top)
        AnimeStoryPage.COMPLETED -> finished(canvas, type, summary, covers, top)
        AnimeStoryPage.SUMMARY -> {
            var y = top + 60f
            for ((label, value) in recapLines(context, summary)) {
                canvas.drawText(label, EDGE, y, type.body(42f, SOFT))
                val answer = type.body(52f, Color.WHITE, bold = true)
                canvas.drawText(ellipsised(value, answer, INNER - 300f), EDGE + 300f, y, answer)
                y += 112f
            }
        }
    }
}

/** A headline of two weights, wrapped by hand. Returns the baseline of its last line. */
private fun sentence(canvas: Canvas, type: Fonts, runs: List<HeadlineRun>, top: Float): Float {
    val bold = type.heading(80f, Color.WHITE)
    val plain = type.body(80f, SOFT, bold = true)
    // One string with a weight per character, so no space appears where two runs meet.
    val text = runs.joinToString("") { it.text }
    val weights = runs.flatMap { run -> List(run.text.length) { run.bold } }
    var x = EDGE
    var y = top + 80f
    var index = 0
    while (index < text.length) {
        if (text[index].isWhitespace()) {
            index++
            continue
        }
        var end = index
        while (end < text.length && !text[end].isWhitespace()) end++
        val word = text.substring(index, end)
        val paint = if (weights[index]) bold else plain
        val wide = paint.measureText("$word ")
        if (x + wide - EDGE > INNER && x > EDGE) {
            x = EDGE
            y += 100f
        }
        canvas.drawText(word, x, y, paint)
        x += wide
        index = end
    }
    return y
}

/** [text] in at most [lines] lines of [width]; what does not fit ends the last one with an ellipsis. */
private fun wrapped(text: String, paint: Paint, width: Float, lines: Int): List<String> {
    val out = ArrayList<String>()
    var line = ""
    val words = text.split(' ').filter { it.isNotEmpty() }
    for ((index, word) in words.withIndex()) {
        val longer = if (line.isEmpty()) word else "$line $word"
        if (line.isEmpty() || paint.measureText(longer) <= width) {
            line = longer
            continue
        }
        if (out.size == lines - 1) {
            line = "$line ${words.drop(index).joinToString(" ")}"
            break
        }
        out.add(line)
        line = word
    }
    if (line.isNotEmpty()) out.add(ellipsised(line, paint, width))
    return out
}

private fun collage(canvas: Canvas, summary: WatchSummary, covers: Map<String, Bitmap?>, top: Float) {
    val shows = summary.namedAnime().filter { !it.cover.isNullOrEmpty() }.take(COLLAGE.size)
    val scale = INNER / 320f
    // Last first, so the most watched lies on top.
    for (index in shows.indices.reversed()) {
        val show = shows[index]
        val spot = COLLAGE[index]
        val x = EDGE + spot.x * scale
        val y = top + spot.y * scale
        val wide = spot.width * scale
        val tall = wide * 1.5f
        canvas.save()
        canvas.rotate(spot.tilt, x + wide / 2f, y + tall / 2f)
        poster(canvas, show.cover?.let { covers[it] }, show.title, x, y, wide, tall)
        canvas.restore()
    }
}

private fun topShows(
    canvas: Canvas,
    context: Context,
    type: Fonts,
    summary: WatchSummary,
    covers: Map<String, Bitmap?>,
    top: Float,
) {
    val shows = summary.namedAnime().take(5)
    val lead = shows.firstOrNull() ?: return
    poster(canvas, lead.cover?.let { covers[it] }, lead.title, EDGE, top, 320f, 480f)
    val textX = EDGE + 320f + 44f
    val textWidth = WIDTH - EDGE - textX
    val name = type.heading(62f, Color.WHITE)
    var y = top + 90f
    for (line in wrapped(lead.title, name, textWidth, 4)) {
        canvas.drawText(line, textX, y, name)
        y += 74f
    }
    canvas.drawText(watchTime(context, lead.totalMs), textX, y + 10f, type.body(44f, SOFT))
    canvas.drawText(countOf(lead.episodes, "episode"), textX, y + 70f, type.body(44f, SOFT))

    var rowTop = top + 480f + 60f
    shows.drop(1).forEachIndexed { index, show ->
        canvas.drawText((index + 2).toString(), EDGE, rowTop + 68f, type.heading(44f, ACCENT))
        poster(canvas, show.cover?.let { covers[it] }, show.title, EDGE + 62f, rowTop, 72f, 108f)
        val figure = type.body(38f, SOFT)
        val figureText = watchTime(context, show.totalMs)
        val nameX = EDGE + 62f + 72f + 28f
        val title = type.body(46f, Color.WHITE, bold = true)
        val room = WIDTH - EDGE - nameX - figure.measureText(figureText) - 32f
        canvas.drawText(ellipsised(show.title, title, room), nameX, rowTop + 68f, title)
        figure.textAlign = Paint.Align.RIGHT
        canvas.drawText(figureText, WIDTH - EDGE, rowTop + 68f, figure)
        rowTop += 136f
    }
}

private fun names(canvas: Canvas, context: Context, type: Fonts, ranks: List<ReplayRank>, top: Float) {
    val lead = ranks.firstOrNull() ?: return
    val word = type.heading(150f, Color.WHITE)
    canvas.drawText(ellipsised(lead.name, word, INNER), EDGE, top + 140f, word)
    canvas.drawText(
        "${watchTime(context, lead.ms)} · ${countOf(lead.shows, "show")}",
        EDGE,
        top + 212f,
        type.body(46f, SOFT),
    )
    var y = top + 340f
    ranks.drop(1).forEachIndexed { index, line ->
        canvas.drawText((index + 2).toString(), EDGE, y, type.heading(48f, ACCENT))
        val figureText = watchTime(context, line.ms)
        val figure = type.body(38f, SOFT)
        val name = type.body(52f, Color.WHITE, bold = true)
        val room = INNER - 80f - figure.measureText(figureText) - 32f
        canvas.drawText(ellipsised(line.name, name, room), EDGE + 80f, y, name)
        figure.textAlign = Paint.Align.RIGHT
        canvas.drawText(figureText, WIDTH - EDGE, y, figure)
        y += 106f
    }
}

private fun finished(canvas: Canvas, type: Fonts, summary: WatchSummary, covers: Map<String, Bitmap?>, top: Float) {
    val gap = 24f
    val wide = (INNER - gap * 2) / 3f
    val tall = wide * 1.5f
    summary.namedCompleted().take(6).forEachIndexed { index, show ->
        val x = EDGE + (index % 3) * (wide + gap)
        val y = top + (index / 3) * (tall + 80f)
        poster(canvas, show.cover?.let { covers[it] }, show.title, x, y, wide, tall)
        val name = type.body(32f, Color.WHITE, bold = true)
        canvas.drawText(ellipsised(show.title, name, wide), x, y + tall + 44f, name)
    }
}

/** A cover cropped to the box, with rounded corners; a plain coloured tile when it never loaded. */
private fun poster(canvas: Canvas, cover: Bitmap?, title: String, x: Float, y: Float, wide: Float, tall: Float) {
    val bounds = RectF(x, y, x + wide, y + tall)
    val radius = wide * 0.08f
    val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    if (cover != null) {
        val scale = maxOf(wide / cover.width, tall / cover.height)
        val matrix = Matrix().apply {
            setScale(scale, scale)
            postTranslate(x - (cover.width * scale - wide) / 2f, y - (cover.height * scale - tall) / 2f)
        }
        paint.shader = BitmapShader(cover, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
            .apply { setLocalMatrix(matrix) }
    } else {
        val hue = (title.hashCode().toFloat() % 360f + 360f) % 360f
        paint.color = ColorUtils.HSLToColor(floatArrayOf(hue, 0.55f, 0.45f))
    }
    canvas.drawRoundRect(bounds, radius, radius, paint)
}

/** Saves the picture to the phone's Pictures, in a MeguAnimes folder. False when it can't. */
internal suspend fun saveReplayPicture(context: Context, bitmap: Bitmap, name: String): Boolean =
    withContext(Dispatchers.IO) {
        runCatching {
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, "$name.png")
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/MeguAnimes")
                }
            }
            val uri = context.contentResolver
                .insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: error("no row")
            context.contentResolver.openOutputStream(uri)?.use {
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
            } ?: error("no stream")
            true
        }.getOrDefault(false)
    }
