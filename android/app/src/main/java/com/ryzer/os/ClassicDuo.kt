package com.ryzer.os

import android.graphics.Canvas
import android.graphics.RectF
import kotlin.math.max
import kotlin.math.min

/** "Classic Duo" (3.4): two columns of big, crisp, pixel-edged buttons made for a stylus, and a pad for doodles. */
class ClassicDuoHome(app: Ryzer) : StyleHome(app) {
    private var scroll = 0f
    private val r = RectF()

    init { rebuild() }

    override fun buildTiles() = homeTiles(app) + Tile("notes", "Notes", "Doodle pad", note = "Draw something: it shows on the top screen.")
    override fun openTile(tile: Tile) { if (tile.kind == "notes") app.push(DoodleScreen(app)) else super.openTile(tile) }

    override fun move(a: String): Boolean {
        sel = when (a) {
            "up", "down", "left", "right" -> DuoGrid.move(sel, a, tiles.size)
            "l" -> max(0, sel - 8)
            "r" -> min(max(0, tiles.size - 1), sel + 8)
            else -> return false
        }
        return true
    }

    override fun draw(c: Canvas, w: Float, h: Float) {
        if (app.cfg.systemAccent) app.accentOverride = tile?.system?.color
        val one = !topVisible()
        if (one) { r.set(14f, 8f, w - 14, 66f); strip(c, r) }
        val top = if (one) 76f else 12f; val bottom = h - 42
        val gap = 8f; val rowH = DuoGrid.ROW + gap
        val rows = max(1, ((bottom - top + gap) / rowH).toInt())
        val first = DuoGrid.scroll(sel, rows, tiles.size).toFloat()
        scroll = if (app.animationsOn && kotlin.math.abs(first - scroll) > 0.01f) scroll + (first - scroll) * 0.35f else first
        val total = (tiles.size + 1) / 2
        val bar = if (total > rows) 16f else 0f
        val cw = (w - 28 - gap - bar) / 2
        c.save(); c.clipRect(0f, top - 5, w, bottom)
        for (i in max(0, scroll.toInt() * 2)..min(tiles.size - 1, (scroll.toInt() + rows + 2) * 2)) {
            val x = 14 + (i % 2) * (cw + gap); val y = top + (i / 2 - scroll) * rowH
            if (y > bottom) continue
            r.set(x, y, x + cw, y + DuoGrid.ROW)
            button(c, tiles[i], r, i == sel)
            if (y >= top - rowH / 2) app.hit(r) { tapped(i) }
        }
        c.restore()
        if (bar > 0) {
            val hgt = rows * rowH - gap
            r.set(w - 20, top, w - 10, top + hgt); G.rect(c, r, withAlpha(th.c("text"), 0.12f))
            val k = hgt * rows / total; val y = top + (hgt - k) * scroll / (total - rows)
            r.set(w - 20, y, w - 10, y + k); G.rect(c, r, th.c("accent"))
        }
    }

    private fun button(c: Canvas, tile: Tile, r: RectF, on: Boolean) {
        val col = tile.color ?: th.c("accent")
        val fill = if (on) mix(th.c("panel"), th.c("accent"), 0.2f) else th.c("panel")
        ClassicFrame.draw(c, r, fill, if (on) th.c("accent") else th.c("panel_border"), if (on) 3f else 1f)
        // light from above: a crisp highlight and shade, one pixel each
        G.line(c, r.left + 9, r.top + 3, r.right - 9, r.top + 3, withAlpha(0xFFFFFFFF.toInt(), 0.7f)); G.line(c, r.left + 9, r.bottom - 3, r.right - 9, r.bottom - 3, 0x30000000)
        val box = RectF(r.left + 10, r.top + 9, r.left + 64, r.bottom - 9)
        G.rect(c, box, mix(th.c("panel"), col, 0.28f)); picture(c, tile, box, mix(th.c("text"), col, 0.3f)); G.outline(c, box, withAlpha(th.c("text"), 0.55f), 1f)
        val tx = box.right + 11; val tw = r.right - tx - 10
        val name = if (tile.kind == "system") tile.system!!.name else titleOf(tile)
        G.text(c, name, tx, r.top + 12, 25f, th.c("text"), isBold = true, maxW = tw)
        G.text(c, subOf(tile), tx, r.top + 40, 18f, if (tile.kind == "suspended") th.c("bad") else th.c("text_dim"), maxW = tw)
    }

    override fun drawStyleTop(c: Canvas, w: Float, h: Float) {
        val m = 14f; val gap = 10f
        val lw = min(w * 0.46f, 380f); val left = m
        val now = System.currentTimeMillis()
        // clock, date, battery
        r.set(left, m, left + lw, 152f); ClassicFrame.draw(c, r, th.c("panel"), th.c("panel_border"), 1f)
        G.text(c, TimeText.clock(now, app.cfg.clock24, amPm = false), left + lw / 2, 16f, 92f, th.c("text"), align = 'c', isBold = true)
        G.text(c, TimeText.format(now, "EEE, MMMM d"), left + 16, 116f, 21f, th.c("accent"), isBold = true, maxW = lw - 90)
        battery(c, left + lw - 14, 115f)
        // the doodle pad
        val pw = lw - 20; val ph = pw / Doodle.ASPECT
        r.set(left, 152f + gap, left + lw, 152f + gap + ph + 42); ClassicFrame.draw(c, r, mix(th.c("panel"), th.c("accent"), 0.12f), th.c("panel_border"), 1f)
        val boxBottom = r.bottom
        G.text(c, "NOTES", left + 14, r.top + 6, 18f, th.c("accent"), isBold = true)
        r.set(left + 10, r.top + 30, left + 10 + pw, r.top + 30 + ph); G.rect(c, r, th.c("panel")); G.outline(c, r, th.c("panel_border"), 1f)
        if (Doodle.strokes(app).lines.isEmpty()) G.text(c, "Open Notes to draw here", r.centerX(), r.centerY() - 10, 18f, th.c("text_dim"), align = 'c') else Doodle.draw(c, app, r, th.c("text"))
        val n = Notifs.unread()
        val line = listOfNotNull(Weather.line(app), if (n > 0) "$n new notification${if (n == 1) "" else "s"}" else null).joinToString("   ").ifEmpty { greeting(app) }
        r.set(left, boxBottom + gap, left + lw, h - m)
        if (r.height() > 34) { ClassicFrame.draw(c, r, th.c("panel"), th.c("panel_border"), 1f); G.text(c, line, left + lw / 2, r.centerY() - 10, 19f, th.c("text"), align = 'c', maxW = lw - 24) }
        // the selected item
        val x = left + lw + gap; r.set(x, m, w - m, h - m)
        ClassicFrame.draw(c, r, th.c("panel"), th.c("panel_border"), 1f)
        val tile = tile ?: return
        val rw = r.width(); val cx = r.centerX()
        G.rect(c, RectF(x + 8, m + 8, w - m - 8, m + 40), th.c("accent"))
        G.text(c, when (tile.kind) { "suspended" -> "PAUSED"; "system" -> "SYSTEM"; else -> tile.system?.short ?: "HOME" }, cx, m + 13, 21f, th.c("highlight_text"), align = 'c', isBold = true, maxW = rw - 30)
        val side = min(rw - 40, h - 236)
        val art = RectF(cx - side / 2, m + 54, cx + side / 2, m + 54 + side)
        G.rect(c, art, mix(th.c("panel"), tile.color ?: th.c("accent"), 0.24f)); picture(c, tile, art, th.c("accent")); G.outline(c, art, th.c("text"), 1f)
        var y = art.bottom + 12
        SkinMath.twoLines(titleOf(tile), rw - 30) { G.measure(it, 31f, true) }.forEach { l -> G.text(c, l, cx, y, 31f, th.c("text"), align = 'c', isBold = true, maxW = rw - 30); y += 30 }
        G.text(c, subOf(tile), cx, y + 2, 20f, th.c("accent"), align = 'c', isBold = true, maxW = rw - 30); y += 28
        val g = tile.game
        (if (g != null) listOf("Played ${formatDuration(app.state.playtime(g.key))}") else G.wrap(tile.note, 17f, rw - 36).take(3)).forEach { l ->
            if (y < h - 34) G.text(c, l, cx, y, 17f, th.c("text_dim"), align = 'c'); y += 20 }
    }
}
