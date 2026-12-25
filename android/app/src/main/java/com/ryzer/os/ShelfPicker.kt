package com.ryzer.os

import android.graphics.Canvas
import android.graphics.RectF
import com.ryzer.os.room.ShelfInk
import com.ryzer.os.room.gridMove
import kotlin.math.max

/** One shelf in the list of all of them. */
class ShelfPlace(val row: Int, val name: String, val count: Int, val system: GameSystem?, val glyph: String)

/** Every system and collection at once, over the dimmed shelf: pick one to go there (L2 or R2, or a tap on the shelf's name). */
class ShelfPicker(app: Ryzer, private val home: ShelfHome) : Screen(app), RoomScreen {
    private val places = home.places()
    private var sel = places.indexOfFirst { it.row == home.row }.coerceAtLeast(0)
    private var cols = 4
    private var first = 0       // the row at the top
    override val title = "Go to"
    override val needsRedraw get() = false
    override val isNight get() = home.isNight
    override fun roomState() = home.roomState()
    override fun hints() = listOf("B" to "Back", "A" to "Go there")
    override fun drawTop(c: Canvas, w: Float, h: Float) = home.drawTop(c, w, h)

    private fun choose(i: Int) { val p = places.getOrNull(i) ?: return; app.sounds.play("select"); app.pop(); home.goToShelf(p.row) }

    override fun handle(a: String) {
        when (a) {
            "a" -> choose(sel)
            "b" -> { app.sounds.play("back"); app.pop() }
            else -> { val to = gridMove(sel, places.size, cols, when (a) { "l" -> "up"; "r" -> "down"; else -> a }); if (to != sel) { sel = to; app.sounds.play("move") } }
        }
    }

    override fun draw(c: Canvas, w: Float, h: Float) {
        val night = if (isNight) 1f else 0f; val bar = ShelfInk.bar(night); val ink = ShelfInk.textOn(bar); val dim = ShelfInk.dimOn(bar); val accent = ShelfInk.accentOn(th.rawAccent, bar)
        G.rect(c, RectF(0f, 0f, w, h), withAlpha(bar, .93f))
        Skin.text(c, "Go to", 20f, 10f, 32f, ink); G.text(c, "${sel + 1} of ${places.size}", w - 20, 18f, 20f, dim, align = 'r')
        val top = 56f; val high = 84f; val gap = 10f; cols = max(2, ((w - 30) / 142).toInt())
        val wide = (w - 40 - gap * (cols - 1)) / cols; val rows = max(1, ((h - top - 44 + gap) / (high + gap)).toInt())
        first = first.coerceIn((sel / cols - rows + 1).coerceAtLeast(0), sel / cols)
        for (i in first * cols until minOf(places.size, (first + rows) * cols)) {
            val p = places[i]; val x = 20 + i % cols * (wide + gap); val y = top + (i / cols - first) * (high + gap); val r = RectF(x, y, x + wide, y + high)
            G.rect(c, r, withAlpha(ink, if (i == sel) .18f else .07f), 6f)
            if (i == sel) G.outline(c, r, accent, 3f, 6f)
            val at = RectF(r.centerX() - 19, y + 5, r.centerX() + 19, y + 43)
            if (p.system != null) SystemIcons.draw(c, p.system.id, p.system.color, at) else drawIcon(c, p.glyph, at.centerX(), at.centerY(), 15f, if (i == sel) accent else ink)
            G.text(c, p.name, r.centerX(), y + 43, 19f, ink, align = 'c', isBold = i == sel, maxW = wide - 12)
            G.text(c, plural(p.count, "game"), r.centerX(), y + 62, 16f, dim, align = 'c')
            app.hit(r) { if (sel == i) choose(i) else sel = i }
        }
        val all = (places.size + cols - 1) / cols
        if (all > rows) { val run = h - top - 48; val k = run * rows / all; G.rect(c, RectF(w - 11, top + (run - k) * first / (all - rows), w - 7, top + (run - k) * first / (all - rows) + k), accent, 2f) }
        home.drawHints(c, w, h, hints())
    }
}
