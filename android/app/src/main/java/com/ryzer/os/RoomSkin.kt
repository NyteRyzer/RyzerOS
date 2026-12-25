package com.ryzer.os

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import com.ryzer.os.room.Decor
import com.ryzer.os.room.ShelfInk
import com.ryzer.os.room.roomColors
import kotlin.math.max

/** The theme's own accent, before it was made readable on a wall. */
val Theme.rawAccent get() = colors["accent_raw"] ?: c("accent")
/** Drawn by [RoomSkin]: menus that stand in the room of the 3D shelf. */
val Theme.isRoom get() = background == "room"

/** The menus of the 3D shelf: your own wall behind them, and cards in its colours (Settings > Look & feel > My shelf). */
object RoomSkin {
    private var from: Theme? = null
    private var back = 0
    private var made: Theme? = null

    /** [t] in the colours of the room, or [t] itself where the room isn't behind the menus. */
    fun theme(app: Ryzer, role: Role, t: Theme): Theme {
        val home = app.stack.firstOrNull() as? ShelfHome ?: return t
        val scr = app.current
        if (!app.cfg.roomMenus || app.cfg.highContrast || app.previewing || scr is ThemePicker || scr is ThemeStudio || scr is BootScreen) return t
        // The lists beside the shelves lie on the dark bar
        val behind = if (role == Role.MAIN && scr is RoomScreen && scr !is ShelfHome) ShelfInk.bar(if (home.isNight) 1f else 0f) else home.wall
        if (from === t && back == behind) return made!!
        val style = t.style.toMutableMap().apply { put("background", "room"); put("particles", false); put("panel_alpha", 1f); put("corner_radius", 6); remove("wallpaper"); remove("live") }
        return Theme(t.id, t.name, roomColors(t.colors, behind).toMutableMap(), style, t.builtin, t.author).also { from = t; back = behind; made = it }
    }

    // ----- the wall -----

    private val pictures = HashMap<String, Bitmap>()
    private val asked = HashSet<String>()
    private val walls = LinkedHashMap<String, Bitmap>()

    /** The wall's own picture; read in the background, so until then the wall is plain. */
    private fun picture(app: Ryzer, name: String): Bitmap? {
        pictures[name]?.let { return it }
        if (asked.add(name)) {
            val art = app.ctx.room.art(app); var b: Bitmap? = null
            app.runInBackground({ b = art.make(name) }) { b?.let { pictures.clear(); asked.clear(); asked += name; pictures[name] = it; walls.clear(); app.ctx.redraw() } }
        }
        return null
    }

    fun wall(c: Canvas, app: Ryzer, w: Float, h: Float) {
        val home = app.stack.firstOrNull() as? ShelfHome ?: return
        val tex = Decor(app.cfg.shelfWood, app.cfg.shelfWall).wallTex(home.isNight); val pic = picture(app, tex)
        val key = "$tex|${home.wall}|${pic != null}|${w.toInt()}x${h.toInt()}"
        val b = walls[key] ?: paint(pic, home.wall, max(1, w.toInt()), max(1, h.toInt())).also { if (walls.size > 3) walls.clear(); walls[key] = it }
        c.drawBitmap(b, null, RectF(0f, 0f, w, h), G.bitmapPaint)
    }

    private fun paint(pic: Bitmap?, color: Int, w: Int, h: Int): Bitmap {
        val b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888); val c = Canvas(b); c.drawColor(color)
        if (pic != null) {
            // The picture without light on it, brought to the colour the wall has in the room
            val dot = Bitmap.createScaledBitmap(Bitmap.createScaledBitmap(pic, 32, 32, true), 1, 1, true).getPixel(0, 0)
            fun k(s: Int) = ((color shr s) and 255) / max(1, (dot shr s) and 255).toFloat()
            val p = Paint(Paint.FILTER_BITMAP_FLAG)
            p.shader = BitmapShader(pic, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
            p.colorFilter = ColorMatrixColorFilter(ColorMatrix().apply { setScale(k(16), k(8), k(0), 1f) })
            c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), p)
        }
        val light = Paint().apply { shader = LinearGradient(0f, 0f, w * .5f, h.toFloat(), intArrayOf(0x1CFFFFFF, 0, 0x24000000), null, Shader.TileMode.CLAMP) }
        c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), light)
        return b
    }

    // ----- cards and bars -----

    fun panel(c: Canvas, r: RectF, th: Theme, selected: Boolean, fill: Int?) {
        val lift = if (selected) 4f else 2f
        G.rect(c, RectF(r.left + 1, r.top + lift, r.right + 1, r.bottom + lift), 0x38000000, 6f)
        G.rect(c, r, fill ?: if (selected) mix(th.c("panel"), th.c("accent"), .1f) else th.c("panel"), 6f)
        G.outline(c, r, if (selected) th.c("accent") else th.c("panel_border"), if (selected) 2.5f else 1f, 6f)
    }

    private val onBar = 0xFFF2E9DE.toInt()
    private fun bar(app: Ryzer) = ShelfInk.bar(if ((app.stack.firstOrNull() as? ShelfHome)?.isNight == true) 1f else 0f)

    /** The same dark bar as on the shelf, with the screen's name where the tabs are. */
    fun topBar(c: Canvas, app: Ryzer, th: Theme, title: String, w: Float) {
        val b = bar(app); G.rect(c, RectF(0f, 0f, w, 44f), b)
        val col = ShelfInk.accentOn(th.rawAccent, b); val label = title.uppercase()
        if (label.isNotEmpty()) {
            Skin.parallelogram(c, RectF(-14f, 0f, Skin.measure(label, 26f).coerceAtMost(w * .5f) + 40f, 44f), col, 12f)
            Skin.text(c, label, 14f, 8f, 26f, ShelfInk.onAccent(col), maxW = w * .5f)
        }
        val x = Skin.text(c, TimeText.clock(System.currentTimeMillis(), app.cfg.clock24), w - 16, 10f, 26f, onBar, align = 'r').left - 14
        battery(c, app, x, 11f, onBar, b)
    }

    fun hints(c: Canvas, app: Ryzer, th: Theme, items: List<Pair<String, String>>, w: Float, h: Float, hit: (RectF, String) -> Unit) {
        val b = bar(app); G.rect(c, RectF(0f, h - 36, w, h), b)
        val col = ShelfInk.accentOn(th.rawAccent, b); var x = w - 14
        for ((key, what) in items.reversed()) {
            val r = Skin.text(c, what.uppercase(), x, h - 29, 20f, onBar, align = 'r')
            val k = RectF(r.left - 7 - max(24f, Skin.measure(key, 18f) + 16), h - 28, r.left - 7, h - 8)
            Skin.parallelogram(c, k, col, 6f); Skin.text(c, key, k.centerX(), h - 28, 18f, ShelfInk.onAccent(col), align = 'c')
            hit(RectF(k.left - 4, h - 36, r.right + 4, h), key.lowercase().substringBefore("/"))
            x = k.left - 14
        }
    }

    private val bolt = Path().apply { moveTo(7f, 0f); lineTo(0f, 11f); lineTo(5f, 11f); lineTo(3f, 20f); lineTo(11f, 8f); lineTo(6f, 8f); close() }

    /** Five bars and the percentage, ending at [right]; red when low, a bolt while charging. Returns where the next thing may end. */
    fun battery(c: Canvas, app: Ryzer, right: Float, y: Float, ink: Int, back: Int): Float {
        val (pct, charging) = app.battery()
        if (!app.cfg.showBattery || pct < 0) return right
        val col = if (pct > 20 || charging) ink else listOf(0xFFFF9A7A.toInt(), 0xFFB3261E.toInt()).maxBy { ShelfInk.contrast(it, back) }
        val x = Skin.text(c, "$pct%", right, y, 24f, col, align = 'r').left - 9
        val r = RectF(x - 46, y + 3, x - 2, y + 23)
        G.outline(c, r, col, 2f, 4f); G.rect(c, RectF(r.right + 1, r.centerY() - 4, r.right + 4, r.centerY() + 4), col, 1f)
        val lit = SkinMath.batteryBars(pct)
        for (i in 0 until 5) G.rect(c, RectF(r.left + 4 + i * 7.5f, r.top + 4, r.left + 10 + i * 7.5f, r.bottom - 4), if (i < lit) col else withAlpha(col, .2f), 1f)
        if (!charging) return r.left - 14
        c.save(); c.translate(r.left - 17, r.top); G.path(c, bolt, col); c.restore()
        return r.left - 29
    }
}
