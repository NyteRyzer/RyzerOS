package com.ryzer.os

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.RectF
import android.os.SystemClock
import java.io.File
import kotlin.math.max
import kotlin.math.min

/**
 * What every console-style Home (3.4) shares: the tiles and which one is selected, the buttons that mean the same
 * everywhere, art lookups, widgets, and one-screen devices. Each style draws itself and decides how the D-pad moves.
 */
abstract class StyleHome(app: Ryzer) : Screen(app) {
    override val title = "Home"
    protected var tiles: List<Tile> = emptyList()
    protected var sel = 0
    protected var t = 0f
    /** Until you press something Home stays on its first tile: Continue only appears once the library scan is done. */
    protected var moved = false
    protected val tile: Tile? get() = tiles.getOrNull(sel)
    protected val kid get() = app.cfg.kidMode
    private var artFiles = TimedCache<String, File?>(5000)   // new artwork shows up within 5 s

    protected fun id(tile: Tile) = tile.kind + tile.label

    /** Tiles only this Home adds (Classic Duo's Notes). */
    protected open fun buildTiles(): List<Tile> = homeTiles(app)

    /** Reads the tiles again. Each style calls it once from its own init, when its fields exist. */
    fun rebuild() {
        val old = tile?.let { id(it) }
        tiles = buildTiles()
        artFiles = TimedCache(5000)
        sel = if (moved) TileMemory.find(tiles.map { id(it) }, old, sel) else 0
        onTiles()
    }

    /** The list changed. */
    protected open fun onTiles() {}

    override fun onResume() = rebuild()
    override fun update(dt: Float) { t += dt }

    /** Moves the selection for [a]; true when the press was this Home's to handle. */
    protected abstract fun move(a: String): Boolean

    override fun handle(a: String) {
        moved = true
        if (move(a)) { app.sounds.play("move"); return }
        when (a) {
            "a" -> open()
            "x" -> app.openRandom()
            "y" -> app.openSearch()
            "start" -> if (tile?.kind == "suspended") app.quitSuspended() else if (kid) KidMode.unlock(app) else app.push(settingsMenu(app))
            "select" -> if (!kid) app.push(ThemePicker(app))
        }
    }

    protected open fun openTile(tile: Tile) = openTile(app, tile)
    protected fun open() { tile?.let { app.sounds.play("select"); openTile(it) } }

    /** A tap: selects the tile, or opens it when it already is. */
    protected fun tapped(i: Int) { moved = true; if (sel == i) open() else { sel = i; app.sounds.play("move") } }

    // ----- drawing helpers -----

    protected fun titleOf(tile: Tile) = when (tile.kind) {
        "system" -> tile.system!!.name
        "continue", "gotd", "suspended" -> tile.sub
        else -> tile.label
    }

    /** The small line that goes with [titleOf]. */
    protected fun subOf(tile: Tile) = when (tile.kind) {
        "suspended" -> Suspend.label(app.state.suspendedAt, System.currentTimeMillis())
        "continue", "gotd" -> "${tile.label}  ·  ${tile.system?.short.orEmpty()}"
        else -> tile.sub
    }

    /** Box art for games; for systems your own tile picture, or the cover of the game you play most there. */
    protected fun art(tile: Tile, systemCover: Boolean = false): Bitmap? =
        artFiles.get(id(tile) + systemCover, SystemClock.uptimeMillis()) { findArt(tile, systemCover) }?.let { G.image(it) }

    private fun findArt(tile: Tile, systemCover: Boolean): File? {
        tile.game?.let { return it.image() }
        val s = tile.system ?: return null
        val dir = File(app.home, "tiles")
        listOf("png", "jpg", "webp").map { File(dir, "${s.id}.$it") }.firstOrNull { it.isFile }?.let { return it }
        if (!systemCover) return null
        return app.visible(s.games).maxByOrNull { app.state.playtime(it.key) }?.takeIf { app.state.playtime(it.key) > 0 }?.image()
    }

    private val cover = RectF()

    /** Fills [r] with [bmp], cropped. */
    protected fun fillCover(c: Canvas, bmp: Bitmap, r: RectF) {
        val sc = max(r.width() / bmp.width, r.height() / bmp.height)
        val dw = bmp.width * sc / 2; val dh = bmp.height * sc / 2
        cover.set(r.centerX() - dw, r.centerY() - dh, r.centerX() + dw, r.centerY() + dh)
        c.save(); c.clipRect(r); c.drawBitmap(bmp, null, cover, G.bitmapPaint); c.restore()
    }

    private val icon = RectF()

    /** The picture for a tile inside [r]: cover, console icon or glyph (in [ink]). */
    protected fun picture(c: Canvas, tile: Tile, r: RectF, ink: Int) {
        val bmp = art(tile)
        val s = tile.system
        when {
            bmp != null -> fillCover(c, bmp, r)
            s != null -> {
                val side = min(r.width(), r.height()) * 0.86f
                icon.set(r.centerX() - side / 2, r.centerY() - side / 2, r.centerX() + side / 2, r.centerY() + side / 2)
                SystemIcons.draw(c, s.id, s.color, icon)
            }
            else -> drawIcon(c, tile.kind, r.centerX(), r.centerY(), min(r.width(), r.height()) * 0.26f, ink)
        }
    }

    /** False on a one-screen device: then Home itself has to show what the top screen would. */
    protected fun topVisible() = SystemClock.uptimeMillis() - app.topShownAt < 600

    /** One-screen devices: a strip with the selected item, or the widgets line while idle. */
    protected fun strip(c: Canvas, r: RectF) {
        if (Widgets.active(app)) { Widgets.strip(c, app, th, r); return }
        val tile = tile ?: return
        G.rect(c, r, withAlpha(th.c("panel"), 0.85f * G.panelAlpha), th.radius)
        G.outline(c, r, th.c("panel_border"), 1f, th.radius)
        val box = RectF(r.left + 10, r.top + 6, r.left + 10 + r.height() - 12, r.bottom - 6)
        picture(c, tile, box, th.c("accent"))
        G.text(c, titleOf(tile), box.right + 12, r.top + 6, 25f, th.c("text"), isBold = true, maxW = r.right - box.right - 110)
        G.text(c, tile.note, box.right + 12, r.top + 33, 17f, th.c("text_dim"), maxW = r.right - box.right - 24)
        G.text(c, TimeText.clock(System.currentTimeMillis(), app.cfg.clock24, amPm = false), r.right - 12, r.top + 6, 24f, th.c("text"), align = 'r', isBold = true)
    }

    /** Greeting, goal ring, weather, unread notes, battery and clock along the top. */
    protected fun statusBar(c: Canvas, w: Float) {
        drawAvatar(c, app, th, 26f, 22f, 15f)
        val gr = G.text(c, greeting(app), 50f, 10f, 22f, th.c("text"), isBold = true, maxW = w * 0.42f)
        drawGoalRing(c, app, th, gr.right + 22, 22f, 13f)
        Weather.line(app)?.let { G.text(c, it, gr.right + if (app.cfg.dailyGoal > 0) 44 else 14, 12f, 18f, th.c("text_dim"), maxW = w * 0.22f) }
        var x = G.text(c, TimeText.clock(System.currentTimeMillis(), app.cfg.clock24), w - 14, 9f, 24f, th.c("text"), align = 'r', isBold = true).left - 14
        x = battery(c, x, 12f)
        val n = Notifs.unread()
        if (n > 0) G.text(c, "$n new", x, 12f, 18f, th.c("accent"), align = 'r', isBold = true)
    }

    /** A small battery ending at [right]; returns where the next thing can end. */
    protected fun battery(c: Canvas, right: Float, y: Float): Float {
        if (!app.cfg.showBattery) return right
        val (pct, charging) = app.battery()
        if (pct < 0) return right
        val br = RectF(right - 30, y + 3, right - 3, y + 17)
        G.outline(c, br, th.c("text_dim"), 2f, 3f)
        G.rect(c, RectF(br.right, br.top + 4, br.right + 3, br.bottom - 4), th.c("text_dim"))
        val col = when { charging -> th.c("accent2"); pct <= 15 -> th.c("bad"); pct <= 30 -> th.c("warn"); else -> th.c("good") }
        G.rect(c, RectF(br.left + 3, br.top + 3, br.left + 3 + (br.width() - 6) * pct / 100f, br.bottom - 3), col)
        return br.left - 12
    }

    // ----- top screen -----

    /** The style's own top screen, for the selected tile. */
    protected abstract fun drawStyleTop(c: Canvas, w: Float, h: Float)

    override fun drawTop(c: Canvas, w: Float, h: Float) {
        if (Widgets.active(app)) { statusBar(c, w); Widgets.draw(c, app, th, w, h) } else drawStyleTop(c, w, h)
    }

    override fun hints(): List<Pair<String, String>> = when {
        tile?.kind == "suspended" -> listOf("START" to "Quit game", "X" to "Random", "A" to "Resume")
        kid -> listOf("START" to "Unlock", "X" to "Random", "A" to "Open")
        else -> listOf("SELECT" to "Themes", "X" to "Random", "Y" to "Search", "A" to "Open")
    }
}
