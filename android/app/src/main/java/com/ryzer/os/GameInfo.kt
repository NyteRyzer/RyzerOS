package com.ryzer.os

import android.graphics.Canvas
import android.graphics.RectF
import android.os.Environment
import java.io.File
import kotlin.math.max
import kotlin.math.min

// 3.3: a page per game (Info / Screenshots / Activity) and the screenshot album behind it.

/** Your in-game screenshots, filed under the game you were playing when each was saved (see [ShotMatch]). */
object ShotAlbum {
    private val FOLDERS = listOf("DCIM/Screenshots", "Pictures/Screenshots", "RetroArch/screenshots", "PSP/SCREENSHOT",
        "dolphin-emu/ScreenShots", "duckstation/screenshots", "azahar/screenshots", "citra-emu/screenshots")
    private val EXT = setOf("png", "jpg", "jpeg", "webp")
    @Volatile private var byGame: Map<String, List<File>> = emptyMap()
    @Volatile private var scannedAt = 0L
    @Volatile private var scanning = false

    private fun collect(dir: File, depth: Int, out: MutableList<File>) {
        val list = dir.listFiles() ?: return
        for (f in list) {
            if (f.isDirectory) { if (depth < 2) collect(f, depth + 1, out) }
            else if (f.extension.lowercase() in EXT) out += f
        }
    }

    /** Rescans (on Ryzer's worker thread) when the last scan is over 5 minutes old; never while a game runs. */
    fun refresh(app: Ryzer, force: Boolean = false, done: (() -> Unit)? = null) {
        if (scanning || app.state.pendingKey != null) return
        if (!force && System.currentTimeMillis() - scannedAt < 300_000L) { done?.invoke(); return }
        scanning = true
        val sessions = synchronized(app.state.sessions) { app.state.sessions.toList() }
        app.runInBackground({
            val root = Environment.getExternalStorageDirectory()
            val files = ArrayList<File>()
            for (d in FOLDERS) collect(File(root, d), 0, files)
            val map = HashMap<String, MutableList<File>>()
            for (f in files) ShotMatch.gameFor(f.lastModified(), sessions)?.let { map.getOrPut(it) { ArrayList() } += f }
            byGame = map.mapValues { (_, v) -> v.sortedByDescending { it.lastModified() } }
            scannedAt = System.currentTimeMillis()
        }) { scanning = false; done?.invoke() }
    }

    fun forGame(key: String): List<File> = byGame[key].orEmpty()

    /** Games with screenshots, the one with the newest shot first. */
    fun games(): List<Pair<String, Int>> =
        byGame.entries.sortedByDescending { it.value.firstOrNull()?.lastModified() ?: 0L }.map { it.key to it.value.size }
}

/** A picture full screen: A / B close, left / right step through [files]. */
class PictureViewer(app: Ryzer, private val files: List<File>, private var index: Int, override val title: String) : Screen(app) {
    override fun handle(a: String) {
        when (a) {
            "left" -> if (index > 0) { index--; app.sounds.play("move") }
            "right" -> if (index < files.size - 1) { index++; app.sounds.play("move") }
            "a", "b" -> { app.sounds.play("back"); app.pop() }
        }
    }

    private fun picture(c: Canvas, w: Float, h: Float, bottom: Float) {
        G.rect(c, RectF(0f, 0f, w, h), 0xFF000000.toInt())
        val bmp = G.image(files.getOrNull(index)) ?: return
        val sc = min(w / bmp.width, (bottom - 10) / bmp.height)
        val dw = bmp.width * sc; val dh = bmp.height * sc
        c.drawBitmap(bmp, null, RectF((w - dw) / 2, (bottom - dh) / 2, (w + dw) / 2, (bottom + dh) / 2), G.bitmapPaint)
    }

    override fun draw(c: Canvas, w: Float, h: Float) {
        picture(c, w, h, h - 40)
        G.text(c, "${index + 1} / ${files.size}", w / 2, h - 30, 18f, th.c("text_dim"), align = 'c')
    }

    override fun drawTop(c: Canvas, w: Float, h: Float) = picture(c, w, h, h)
    override fun hints() = listOf("B" to "Back")
}

/** Info / Screenshots / Activity for one game. L / R switch tabs. */
class GameInfo(app: Ryzer, private val game: Game, startTab: Int = 0) : Screen(app) {
    override val title get() = app.title(game)
    private val tabs = listOf("INFO", "SCREENSHOTS", "ACTIVITY")
    private var tab = startTab
    private var sel = 0
    private var scroll = 0
    private var snap: File? = null
    private var titleShot: File? = null

    init {
        Scraper.extraFile(app, game, "snap").takeIf { it.isFile }?.let { snap = it }
        Scraper.extraFile(app, game, "title").takeIf { it.isFile }?.let { titleShot = it }
        ShotAlbum.refresh(app) { app.ctx.redraw() }
    }

    /** Pictures for the Screenshots tab: the downloaded gameplay and title shots, then yours. */
    private fun shots(): List<File> = listOfNotNull(snap, titleShot) + ShotAlbum.forGame(game.key)

    private fun facts(): List<Pair<String, String>> {
        val st = app.state
        val m = Library.meta[game.key]
        return listOfNotNull(
            "System" to game.system.name,
            m?.year?.takeIf { it.isNotEmpty() }?.let { "Released" to it },
            m?.developer?.takeIf { it.isNotEmpty() }?.let { "Developer" to it },
            m?.publisher?.takeIf { it.isNotEmpty() }?.let { "Publisher" to it },
            m?.genre?.takeIf { it.isNotEmpty() }?.let { "Genre" to it },
            m?.players?.takeIf { it.isNotEmpty() }?.let { "Players" to it },
            game.region?.let { "Region" to it },
            "Play time" to formatDuration(st.playtime(game.key)),
            "Last played" to (st.lastPlayed[game.key]?.let { agoText(it) } ?: "Never"),
            "Rating" to ListView.stars(st.ratings[game.key] ?: 0),
            "Status" to ListView.label(st.status[game.key] ?: "").ifEmpty { "None" },
            "Emulator" to Launcher.label(app, st.gameEmu[game.key] ?: Launcher.chosen(app, game.system)),
            "File" to game.file.name,
            "Size" to "%.1f MB".format(game.file.length() / 1e6),
        )
    }

    override fun handle(a: String) {
        when (a) {
            "l", "r" -> {
                tab = (tab + if (a == "r") 1 else -1 + tabs.size) % tabs.size; sel = 0; scroll = 0; app.sounds.play("move")
                if (tab == 1) loadExtras()
            }
            "left", "right" -> if (tab == 1) { sel = (sel + if (a == "right") 1 else -1).coerceIn(0, max(0, shots().size - 1)); app.sounds.play("move") }
            "up" -> scroll = max(0, scroll - 1)
            "down" -> scroll++
            "a" -> if (tab == 1) shots().takeIf { it.isNotEmpty() }?.let { app.push(PictureViewer(app, it, sel.coerceIn(0, it.size - 1), app.title(game))) }
                else { app.sounds.play("select"); app.launch(game) }
            "b" -> { app.sounds.play("back"); app.pop() }
        }
    }

    private fun loadExtras() {
        if (snap == null) Scraper.fetchExtra(app, game, "snap") { f -> if (f != null) { snap = f; app.ctx.redraw() } }
        if (titleShot == null) Scraper.fetchExtra(app, game, "title") { f -> if (f != null) { titleShot = f; app.ctx.redraw() } }
    }

    private fun drawTabs(c: Canvas, w: Float) {
        val tw = (w - 40) / tabs.size
        tabs.forEachIndexed { i, name ->
            val r = RectF(20 + i * tw + 4, 52f, 20 + (i + 1) * tw - 4, 82f)
            val on = i == tab
            Skin.parallelogram(c, r, if (on) th.c("accent") else withAlpha(th.c("panel"), 0.8f * G.panelAlpha), 10f)
            Skin.text(c, name, r.centerX(), r.top + 4, 19f, if (on) th.c("highlight_text") else th.c("text_dim"), align = 'c', maxW = r.width() - 12)
            app.hit(r) { if (tab != i) { tab = i; sel = 0; scroll = 0; if (i == 1) loadExtras() } }
        }
    }

    /** Bars of minutes per day, with the day count's first and last labels. */
    private fun bars(c: Canvas, r: RectF, mins: IntArray, label: String) {
        G.panel(c, r, th)
        Skin.text(c, label, r.left + 16, r.top + 8, 19f, th.c("text"))
        val total = mins.sum()
        G.text(c, if (total == 0) "No play" else formatDuration(total * 60L), r.right - 16, r.top + 8, 18f, th.c("text_dim"), align = 'r')
        val peak = max(1, mins.maxOrNull() ?: 1)
        val area = RectF(r.left + 16, r.top + 40, r.right - 16, r.bottom - 14)
        val bw = area.width() / mins.size
        mins.forEachIndexed { i, m ->
            val bh = area.height() * m / peak
            val x = area.left + i * bw
            G.rect(c, RectF(x + bw * 0.15f, area.bottom - max(2f, bh), x + bw * 0.85f, area.bottom),
                if (m > 0) th.c("accent") else withAlpha(th.c("text_dim"), 0.25f), 2f)
        }
    }

    override fun draw(c: Canvas, w: Float, h: Float) {
        G.topBar(c, app, th, app.title(game), w)
        drawTabs(c, w)
        val body = RectF(16f, 92f, w - 16, h - 46)
        when (tab) {
            0 -> {
                val rows = facts()
                val visible = ((body.height() - 8) / 30).toInt()
                scroll = scroll.coerceIn(0, max(0, rows.size - visible))
                G.panel(c, body, th)
                rows.drop(scroll).take(visible).forEachIndexed { i, (k, v) ->
                    val y = body.top + 8 + i * 30
                    G.text(c, k, body.left + 16, y, 20f, th.c("text_dim"), theme = th)
                    G.text(c, v, body.right - 16, y, 20f, th.c("text"), align = 'r', maxW = body.width() * 0.62f, theme = th)
                }
            }
            1 -> {
                val list = shots()
                if (list.isEmpty()) {
                    G.text(c, if (Scraper.supports(game.system)) "Looking for screenshots..." else "No screenshots yet",
                        w / 2, body.centerY() - 30, 24f, th.c("text_dim"), align = 'c')
                    G.text(c, "Your own screenshots taken while playing show up here too.", w / 2, body.centerY() + 6, 18f,
                        th.c("text_dim"), align = 'c', maxW = w - 60)
                    return
                }
                sel = sel.coerceIn(0, list.size - 1)
                val th2 = body.height() - 40
                val tw = th2 * 4 / 3
                val x0 = w / 2 - tw / 2 - sel * (tw + 14)
                list.forEachIndexed { i, f ->
                    val r = RectF(x0 + i * (tw + 14), body.top + 10, x0 + i * (tw + 14) + tw, body.top + 10 + th2)
                    if (r.right < 0 || r.left > w) return@forEachIndexed
                    if (i == sel) Skin.glow(c, r, withAlpha(th.c("accent"), 0.5f), 0f)
                    G.rect(c, r, th.c("panel"))
                    G.image(f)?.let { G.drawImageFit(c, it, r) }
                    G.outline(c, r, if (i == sel) th.c("accent") else th.c("panel_border"), if (i == sel) 3f else 1f)
                    app.hit(r) { if (sel == i) handle("a") else sel = i }
                }
                val kind = when { list[sel] == snap -> "Gameplay"; list[sel] == titleShot -> "Title screen"; else -> "Your screenshot · ${agoText(list[sel].lastModified())}" }
                G.text(c, "$kind  ·  ${sel + 1} / ${list.size}", w / 2, body.bottom - 22, 18f, th.c("text_dim"), align = 'c')
            }
            else -> {
                val now = System.currentTimeMillis()
                bars(c, RectF(body.left, body.top, body.right, body.top + 150), Activity.daily(app.state.sessions, game.key, now, 7), "LAST 7 DAYS")
                val sessions = app.state.sessions.filter { it.first == game.key }
                val y0 = body.top + 162
                val rows = ((body.bottom - y0) / 26).toInt()
                scroll = scroll.coerceIn(0, max(0, sessions.size - rows))
                if (sessions.isEmpty()) G.text(c, "Not played yet", w / 2, y0 + 10, 20f, th.c("text_dim"), align = 'c')
                sessions.drop(scroll).take(rows).forEachIndexed { i, (_, start, secs) ->
                    val y = y0 + i * 26
                    G.text(c, TimeText.format(start, "EEE MMM d, h:mm a"), body.left + 8, y, 18f, th.c("text_dim"))
                    G.text(c, formatDuration(secs), body.right - 8, y, 18f, th.c("text"), align = 'r')
                }
            }
        }
    }

    override fun drawTop(c: Canvas, w: Float, h: Float) {
        G.topBar(c, app, th, tabs[tab], w)
        when (tab) {
            0 -> {
                val box = RectF(30f, 60f, 30f + min(260f, w * 0.36f), h - 30)
                val art = G.image(game.image())
                if (art != null) G.drawImageFit(c, art, box) else SystemIcons.draw(c, game.system.id, game.system.color, box)
                val tx = box.right + 30; val tw = w - tx - 30
                var y = 66f
                SkinMath.twoLines(app.title(game).uppercase(), tw) { Skin.measure(it, 40f) }.forEach { Skin.text(c, it, tx, y, 40f, th.c("text"), maxW = tw); y += 38 }
                y += 10
                val desc = Library.meta[game.key]?.desc?.replace('\n', ' ')?.takeIf { it.isNotBlank() }
                    ?: "No description yet. Ryzer reads descriptions from ES-DE / EmulationStation gamelist files."
                G.wrap(desc, 19f, tw).take(((h - y - 20) / 23).toInt()).forEach { G.text(c, it, tx, y, 19f, th.c("text_dim"), theme = th); y += 23 }
            }
            1 -> {
                val f = shots().getOrNull(sel) ?: return
                val bmp = G.image(f) ?: return
                val sc = min((w - 40) / bmp.width, (h - 70) / bmp.height)
                val dw = bmp.width * sc; val dh = bmp.height * sc
                c.drawBitmap(bmp, null, RectF((w - dw) / 2, 56 + (h - 70 - dh) / 2, (w + dw) / 2, 56 + (h - 70 + dh) / 2), G.bitmapPaint)
            }
            else -> bars(c, RectF(30f, 60f, w - 30, h - 30), Activity.daily(app.state.sessions, game.key, System.currentTimeMillis(), 30), "LAST 30 DAYS")
        }
    }

    override fun hints() = when (tab) {
        1 -> listOf("L/R" to "Tabs", "B" to "Back", "A" to "View")
        else -> listOf("L/R" to "Tabs", "B" to "Back", "A" to "Play")
    }
}

/** Tools > Screenshot album: every game you took screenshots in. */
class AlbumScreen(app: Ryzer) : Screen(app) {
    override val title = "Screenshot album"
    private var sel = 0

    init { ShotAlbum.refresh(app, force = true) { app.ctx.redraw() } }

    private fun rows() = ShotAlbum.games().mapNotNull { (k, n) -> Library.find(app.systems, k)?.let { it to n } }

    override fun handle(a: String) {
        val n = rows().size
        when (a) {
            "up", "left" -> if (n > 0) { sel = (sel - 1 + n) % n; app.sounds.play("move") }
            "down", "right" -> if (n > 0) { sel = (sel + 1) % n; app.sounds.play("move") }
            "a" -> rows().getOrNull(sel)?.let { (g, _) -> app.push(GameInfo(app, g, startTab = 1)) }
            "b" -> { app.sounds.play("back"); app.pop() }
        }
    }

    override fun draw(c: Canvas, w: Float, h: Float) {
        G.topBar(c, app, th, title, w)
        val list = rows()
        if (list.isEmpty()) {
            G.text(c, "No screenshots yet", w / 2, h / 2 - 40, 26f, th.c("text"), align = 'c')
            G.text(c, "Take one in any emulator (or with Android's screenshot) while playing, and it shows up here, filed under that game.",
                w / 2, h / 2, 19f, th.c("text_dim"), align = 'c', maxW = w - 60)
            return
        }
        sel = sel.coerceIn(0, list.size - 1)
        val cols = 3
        val cw = (w - 32 - (cols - 1) * 12) / cols
        val ch = cw * 0.72f
        val first = max(0, (sel / cols - 1)) * cols
        list.drop(first).take(cols * 3).forEachIndexed { j, (g, n) ->
            val i = first + j
            val r = RectF(16 + (j % cols) * (cw + 12), 54 + (j / cols) * (ch + 34), 16 + (j % cols) * (cw + 12) + cw, 54 + (j / cols) * (ch + 34) + ch)
            if (r.bottom > h - 46) return@forEachIndexed
            if (i == sel) Skin.glow(c, r, withAlpha(th.c("accent"), 0.5f), 0f)
            G.rect(c, r, th.c("panel"))
            ShotAlbum.forGame(g.key).firstOrNull()?.let { f -> G.image(f)?.let { G.drawImageFit(c, it, r) } }
            G.outline(c, r, if (i == sel) th.c("accent") else th.c("panel_border"), if (i == sel) 3f else 1f)
            G.text(c, "${app.title(g)}  ($n)", r.centerX(), r.bottom + 4, 17f, if (i == sel) th.c("text") else th.c("text_dim"), align = 'c', maxW = cw)
            app.hit(r) { if (sel == i) handle("a") else sel = i }
        }
    }

    override fun hints() = listOf("B" to "Back", "A" to "Open")
}
