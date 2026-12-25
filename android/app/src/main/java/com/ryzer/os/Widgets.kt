package com.ryzer.os

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.RectF
import android.os.SystemClock
import java.io.File
import kotlin.math.max
import kotlin.math.min

/**
 * The top screen's widget dashboard (3.3): clock, last played, a random pick, your pinned picture, today's play,
 * weather and this week's challenge. In "auto" it appears after 10 s without input; the first press after that
 * just brings the hero back (A on the random card plays it).
 */
object Widgets {
    val ALL = listOf("clock", "last", "random", "picture", "today", "weather", "challenge")
    val NAMES = mapOf("clock" to "Clock", "last" to "Last played", "random" to "Random game", "picture" to "Pinned picture",
        "today" to "Today's play", "weather" to "Weather", "challenge" to "Weekly challenge")

    /** True while the dashboard is on screen in auto mode, so the next press only wakes it. */
    @Volatile var showing = false
    @Volatile private var shownAt = 0L
    /** The random game on the card; a new pick each time the dashboard appears. */
    var randomPick: Game? = null

    fun pictureFile(app: Ryzer) = File(app.home, "pinned.jpg")

    /** Should the top screen show the dashboard now? */
    fun active(app: Ryzer): Boolean {
        val on = TopScreenMode.showWidgets(app.cfg.topScreen, SystemClock.uptimeMillis() - app.lastInput)
        if (on && !showing && app.cfg.topScreen == "auto") randomPick = app.allGames().randomOrNull()
        if (on && randomPick == null) randomPick = app.allGames().randomOrNull()
        showing = on && app.cfg.topScreen == "auto"
        if (showing) shownAt = SystemClock.uptimeMillis()
        return on
    }

    /** Called for every button press: true when the press only woke the dashboard (or played the random card). */
    fun consumeWake(app: Ryzer, action: String): Boolean {
        if (!showing) return false
        showing = false
        if (SystemClock.uptimeMillis() - shownAt > 1000) return false   // drawn on an earlier screen, not this one
        if (action == "a") randomPick?.let { app.launch(it); return true }
        app.ctx.redraw()
        return true
    }

    /** Which cards to show and the last-played game, worked out every 2 s rather than every frame (file checks, library walks). */
    private var cachedAt = 0L
    private var cached = emptyList<String>()
    private var lastGame: Game? = null

    private fun list(app: Ryzer): List<String> {
        val now = SystemClock.uptimeMillis()
        if (now - cachedAt < 2000) return cached
        val st = app.state
        cachedAt = now
        lastGame = st.recent.firstNotNullOfOrNull { Library.find(app.systems, it) }
        cached = TopScreenMode.usefulWidgets(app.cfg.widgets, hasGames = app.systems.any { it.games.isNotEmpty() }, hasPlayed = lastGame != null,
            weatherSet = Weather.line(app) != null, hasPicture = pictureFile(app).isFile, goalOn = app.cfg.dailyGoal > 0)
        return cached
    }

    /** Settings changed (widget list, picture): show it at once. */
    fun invalidate() { cachedAt = 0L }

    /** On the 3D shelf: plain square cards instead of slanted ones. */
    private var flat = false

    fun drawFlat(c: Canvas, app: Ryzer, th: Theme, w: Float, h: Float) {
        if (randomPick == null) randomPick = app.allGames().randomOrNull()
        flat = true
        try { draw(c, app, th, w, h) } finally { flat = false }
    }

    private fun card(c: Canvas, th: Theme, r: RectF, label: String) {
        if (flat) { if (th.isRoom) RoomSkin.panel(c, r, th, false, null) else G.rect(c, r, withAlpha(th.c("panel"), 0.97f), 4f); Skin.text(c, label, r.left + 18, r.top + 8, 15f, th.c("accent")); return }
        Skin.parallelogram(c, r, withAlpha(th.c("panel"), 0.9f * G.panelAlpha), 12f)
        Skin.outlinePara(c, r, th.c("panel_border"), 1f, 12f)
        Skin.text(c, label, r.left + 18, r.top + 8, 15f, th.c("accent"))
    }

    private fun cover(c: Canvas, g: Game, r: RectF) {
        val bmp = G.image(g.image())
        if (bmp != null) G.drawImageFit(c, bmp, r) else SystemIcons.draw(c, g.system.id, g.system.color, r)
    }

    /** The dashboard, filling the top screen. */
    fun draw(c: Canvas, app: Ryzer, th: Theme, w: Float, h: Float) {
        val items = list(app)
        val top = 52f
        val gap = 12f
        val colW = (w - 32 - gap) / 2
        // The clock takes a full row; the rest go two to a row
        val rows = ArrayList<List<String>>()
        var pending = ArrayList<String>()
        for (id in items) {
            if (id == "clock") { rows += listOf(id); continue }
            pending += id
            if (pending.size == 2) { rows += pending; pending = ArrayList() }
        }
        if (pending.isNotEmpty()) rows += pending
        if (rows.isEmpty()) return
        val rowH = min(150f, (h - top - 16 - gap * (rows.size - 1)) / rows.size)
        rows.forEachIndexed { ri, row ->
            val y = top + ri * (rowH + gap)
            row.forEachIndexed { ci, id ->
                val r = if (row.size == 1) RectF(16f, y, w - 16, y + rowH) else RectF(16 + ci * (colW + gap), y, 16 + ci * (colW + gap) + colW, y + rowH)
                drawOne(c, app, th, id, r)
            }
        }
    }

    private fun drawOne(c: Canvas, app: Ryzer, th: Theme, id: String, r: RectF) {
        val st = app.state
        val now = System.currentTimeMillis()
        when (id) {
            "clock" -> {
                card(c, th, r, "TODAY")
                Skin.text(c, TimeText.clock(now, app.cfg.clock24), r.centerX(), r.top + r.height() * 0.18f, min(90f, r.height() * 0.62f),
                    th.c("text"), align = 'c')
                G.text(c, TimeText.format(now, "EEEE, MMMM d"), r.centerX(), r.bottom - 30, 20f, th.c("text_dim"), align = 'c')
            }
            "last" -> {
                card(c, th, r, "LAST PLAYED")
                val g = lastGame ?: return
                val art = RectF(r.left + 16, r.top + 30, r.left + 16 + (r.height() - 42) * 0.75f, r.bottom - 12)
                cover(c, g, art)
                Skin.text(c, app.title(g), art.right + 12, r.top + 34, 22f, th.c("text"), maxW = r.right - art.right - 26)
                G.text(c, st.lastPlayed[g.key]?.let { agoText(it) } ?: "", art.right + 12, r.top + 62, 17f, th.c("text_dim"))
                app.hit(r) { app.launch(g) }
            }
            "random" -> {
                card(c, th, r, "RANDOM PICK")
                val g = randomPick ?: return
                val art = RectF(r.left + 16, r.top + 30, r.left + 16 + (r.height() - 42) * 0.75f, r.bottom - 12)
                cover(c, g, art)
                Skin.text(c, app.title(g), art.right + 12, r.top + 34, 22f, th.c("text"), maxW = r.right - art.right - 26)
                G.text(c, if (flat) "Tap to play" else "A: play it", art.right + 12, r.top + 62, 17f, th.c("accent"))
                app.hit(r) { app.launch(g) }
            }
            "picture" -> {
                val bmp = G.image(pictureFile(app)) ?: return
                c.save(); Skin.clip(c, r, 12f)
                val sc = max(r.width() / bmp.width, r.height() / bmp.height)
                val dw = bmp.width * sc; val dh = bmp.height * sc
                c.drawBitmap(bmp, null, RectF(r.centerX() - dw / 2, r.centerY() - dh / 2, r.centerX() + dw / 2, r.centerY() + dh / 2), G.bitmapPaint)
                c.restore()
                Skin.outlinePara(c, r, th.c("panel_border"), 1f, 12f)
            }
            "today" -> {
                card(c, th, r, "TODAY'S PLAY")
                val secs = st.playedToday()
                Skin.text(c, formatDuration(secs), r.left + 20, r.top + 36, 38f, th.c("text"))
                val goal = app.cfg.dailyGoal
                if (goal > 0) {
                    Skin.segments(c, r.left + 20, r.bottom - 30, r.width() - 50, 10f, SkinMath.segmentsOn(secs / 60.0, goal.toDouble()), 16,
                        th.c("accent"), withAlpha(th.c("text_dim"), 0.25f))
                    G.text(c, "Goal $goal min", r.right - 26, r.top + 10, 15f, th.c("text_dim"), align = 'r')
                }
            }
            "weather" -> {
                card(c, th, r, "WEATHER")
                Skin.text(c, Weather.line(app) ?: return, r.left + 20, r.top + 36, 30f, th.c("text"), maxW = r.width() - 40)
                G.text(c, app.cfg.weatherCity, r.left + 20, r.bottom - 30, 17f, th.c("text_dim"), maxW = r.width() - 40)
            }
            "challenge" -> {
                card(c, th, r, "THIS WEEK")
                val (ch, n) = WeeklyChallenge.progress(app)
                G.text(c, ch.title, r.left + 20, r.top + 34, 20f, th.c("text"), maxW = r.width() - 40, theme = th)
                Skin.segments(c, r.left + 20, r.bottom - 30, r.width() - 50, 10f, SkinMath.segmentsOn(n.toDouble(), ch.target.toDouble()), 16,
                    th.c("accent"), withAlpha(th.c("text_dim"), 0.25f))
                G.text(c, "$n / ${ch.target}", r.right - 26, r.top + 10, 15f, th.c("text_dim"), align = 'r')
            }
        }
    }

    /** One line for one-screen devices, in place of the compact hero while idle. */
    fun strip(c: Canvas, app: Ryzer, th: Theme, r: RectF) {
        G.panel(c, r, th)
        val now = System.currentTimeMillis()
        Skin.text(c, TimeText.clock(now, app.cfg.clock24), r.left + 18, r.top + 8, 34f, th.c("text"))
        val parts = listOfNotNull(Weather.line(app), WeeklyChallenge.line(app))
        G.text(c, parts.joinToString("  ·  "), r.right - 18, r.top + 20, 18f, th.c("text_dim"), align = 'r', maxW = r.width() * 0.6f)
    }
}

fun widgetsMenu(app: Ryzer): Menu {
    val cfg = app.cfg
    val items = mutableListOf(
        Item("Top screen", "Auto: the selected item, switching to your widgets after 10 s without a press. Hero: always the selected item. Widgets: always widgets.",
            value = { mapOf("auto" to "Auto", "hero" to "Hero", "widgets" to "Widgets")[cfg.topScreen] ?: cfg.topScreen },
            change = { d -> val o = listOf("auto", "hero", "widgets"); cfg.topScreen = o[(o.indexOf(cfg.topScreen).coerceAtLeast(0) + d + o.size) % o.size]; cfg.save() }),
        Item("Pinned picture", "A picture from your gallery for the picture widget.", value = { if (Widgets.pictureFile(app).isFile) "Set" else "None" }, select = {
            app.ctx.pickPhoto { uri ->
                app.runInBackground({
                    val bmp = app.ctx.contentResolver.openInputStream(uri).use { BitmapFactory.decodeStream(it) } ?: error("not a picture")
                    val sc = min(1f, 800f / max(bmp.width, bmp.height))
                    val small = if (sc < 1f) Bitmap.createScaledBitmap(bmp, (bmp.width * sc).toInt(), (bmp.height * sc).toInt(), true) else bmp
                    Widgets.pictureFile(app).outputStream().use { small.compress(Bitmap.CompressFormat.JPEG, 90, it) }
                    G.forget(Widgets.pictureFile(app)); Widgets.invalidate()
                }) { e -> app.notify(if (e == null) "Picture pinned" else "Couldn't use that picture") }
            } }),
    )
    // Each widget: on/off, and LEFT/RIGHT moves it earlier/later
    for (id in Widgets.ALL) items += Item(Widgets.NAMES[id] ?: id, "A: show or hide. Left / Right: move it earlier or later.",
        value = { if (id in cfg.widgets) "#${cfg.widgets.indexOf(id) + 1}" else "Off" },
        select = { if (!cfg.widgets.remove(id)) cfg.widgets.add(id); cfg.save(); Widgets.invalidate() },
        change = { d -> if (id in cfg.widgets) { val l = ListOps.move(cfg.widgets.toList(), id, d); cfg.widgets.clear(); cfg.widgets += l; cfg.save(); Widgets.invalidate() } })
    return Menu(app, "Widgets", items)
}
