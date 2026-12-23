package com.ryzer.os

import android.graphics.Canvas
import android.graphics.Path
import android.graphics.RectF
import android.os.SystemClock
import java.util.Calendar
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/** "Snap Row" (3.4): one row of big square icons gliding under a fixed frame, with a clock and calendar on the top screen. */
class SnapRowHome(app: Ryzer) : StyleHome(app) {
    private var pos = 0f          // the icon under the frame, in icons
    private var lastDir = 0
    private var lastAt = 0L
    private var held = 0
    private val r = RectF()
    private val arrow = Path()

    init { rebuild() }

    override fun onTiles() { if (!moved) pos = 0f; pos = pos.coerceIn(0f, max(0, tiles.size - 1).toFloat()) }

    override fun move(a: String): Boolean {
        val dir = when (a) { "left" -> -1; "right" -> 1; "l", "up" -> -5; "r", "down" -> 5; else -> return false }
        val now = SystemClock.uptimeMillis()
        held = if (dir == lastDir && now - lastAt < 180) held + 1 else 0
        lastDir = dir; lastAt = now
        sel = if (abs(dir) == 1) SnapMotion.target(sel, dir, held, tiles.size) else (sel + dir).coerceIn(0, max(0, tiles.size - 1))
        return true
    }

    override fun update(dt: Float) {
        super.update(dt)
        pos = if (app.animationsOn) SnapMotion.ease(pos, sel.toFloat(), dt) else sel.toFloat()
    }

    override fun draw(c: Canvas, w: Float, h: Float) {
        val tile = tile
        if (app.cfg.systemAccent) app.accentOverride = tile?.system?.color
        val one = !topVisible()
        if (one) { r.set(16f, 8f, w - 16, 66f); strip(c, r) }
        val size = if (one) 140f else 176f; val step = size + 20
        val cy = if (one) 226f else 184f
        // a bright shelf across the screen
        r.set(0f, cy - size / 2 - 34, w, cy + size / 2 + 34)
        G.rect(c, r, withAlpha(th.c("accent"), 0.13f)); G.rect(c, RectF(0f, r.top, w, r.top + 5), th.c("accent")); G.rect(c, RectF(0f, r.bottom - 5, w, r.bottom), th.c("accent"))
        val around = (w / 2 / step).toInt() + 1
        for (i in max(0, pos.toInt() - around)..min(tiles.size - 1, pos.toInt() + around + 1)) {
            val off = i - pos
            val x = w / 2 + off * step
            val near = (1 - abs(off)).coerceIn(0f, 1f)
            val s = size / 2 * (0.84f + 0.16f * near)
            r.set(x - s, cy - s, x + s, cy + s)
            iconTile(c, tiles[i], r)
            app.hit(r) { tapped(i) }
        }
        // the frame everything snaps to
        val f = size / 2 + 9
        r.set(w / 2 - f, cy - f, w / 2 + f, cy + f)
        G.outline(c, r, th.c("accent"), 7f, 16f); G.outline(c, r, 0xFFFFFFFF.toInt(), 1.5f, 16f)
        arrow.reset(); arrow.moveTo(w / 2 - 13, r.top - 20); arrow.lineTo(w / 2 + 13, r.top - 20); arrow.lineTo(w / 2, r.top - 5); arrow.close()
        G.path(c, arrow, th.c("accent2"))
        if (tile != null) {
            val y = cy + size / 2 + 48
            G.text(c, titleOf(tile), w / 2, y, 32f, th.c("text"), align = 'c', isBold = true, maxW = w - 50)
            G.text(c, subOf(tile), w / 2, y + 34, 20f, th.c("text_dim"), align = 'c', maxW = w - 50)
        }
        scrollBar(c, w, h - 62)
    }

    private fun iconTile(c: Canvas, tile: Tile, r: RectF) {
        G.rect(c, RectF(r.left + 3, r.top + 5, r.right + 3, r.bottom + 5), 0x26000000, 10f)
        val col = tile.color ?: th.c("accent")
        G.rect(c, r, mix(th.c("panel"), col, 0.24f), 10f)
        val band = r.height() * 0.2f
        val pic = RectF(r.left + 5, r.top + 5, r.right - 5, r.bottom - band)
        picture(c, tile, pic, mix(th.c("text"), col, 0.35f))
        G.text(c, tile.label, r.centerX(), r.bottom - band + 3, band * 0.95f, th.c("text"), align = 'c', isBold = true, maxW = r.width() - 12)
        G.outline(c, r, if (tile.kind == "suspended") th.c("warn") else th.c("panel_border"), if (tile.kind == "suspended") 4f else 2f, 10f)
    }

    private fun scrollBar(c: Canvas, w: Float, y: Float) {
        if (tiles.size < 2) return
        val left = 48f; val width = w - 96
        G.rect(c, RectF(left, y, left + width, y + 10), withAlpha(th.c("text"), 0.14f), 5f)
        val knob = max(26f, width / tiles.size)
        val x = left + (width - knob) * pos / (tiles.size - 1)
        G.rect(c, RectF(x, y - 2, x + knob, y + 12), th.c("accent"), 7f)
    }

    // ----- top screen: clock, month, and the selected item -----

    private class Month(val day: Int, val name: String, val cells: List<Int?>, val weekdays: List<String>)
    private var month: Month? = null
    private var monthAt = 0L

    /** This month, looked at again once a minute. */
    private fun month(): Month {
        val now = System.currentTimeMillis()
        month?.let { if (now - monthAt < 60_000) return it }
        monthAt = now
        val cal = Calendar.getInstance(); val day = cal.get(Calendar.DAY_OF_MONTH); val first = cal.firstDayOfWeek
        val days = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
        cal.set(Calendar.DAY_OF_MONTH, 1)
        val blanks = (cal.get(Calendar.DAY_OF_WEEK) - first + 7) % 7
        val names = java.text.DateFormatSymbols.getInstance().shortWeekdays
        return Month(day, TimeText.format(now, "MMMM yyyy"), MonthGrid.cells(blanks, days),
            List(7) { names[(first - 1 + it) % 7 + 1].take(2) }).also { month = it }
    }

    override fun drawStyleTop(c: Canvas, w: Float, h: Float) {
        G.rect(c, RectF(0f, 0f, w, 44f), th.c("accent"))
        val ink = th.c("highlight_text")
        G.text(c, greeting(app), 18f, 10f, 24f, ink, isBold = true, maxW = w * 0.5f)
        val n = Notifs.unread()
        val (pct, chg) = app.battery()
        G.text(c, listOfNotNull(if (n > 0) "$n new" else null, Weather.line(app), if (pct >= 0 && app.cfg.showBattery) "$pct%" + (if (chg) "+" else "") else null).joinToString("   "), w - 18, 12f, 20f, ink, align = 'r', maxW = w * 0.45f)

        val m = month()
        val lw = min(w * 0.5f, 420f) - 24; val left = 24f + max(0f, (w * 0.5f - 24 - lw) / 2)
        G.text(c, TimeText.clock(System.currentTimeMillis(), app.cfg.clock24, amPm = false), left + lw / 2, 50f, 96f, th.c("text"), align = 'c', isBold = true)
        G.text(c, m.name, left + lw / 2, 138f, 24f, th.c("accent"), align = 'c', isBold = true)
        val cw = lw / 7; val rows = m.cells.size / 7; val ch = min(36f, (h - 214) / rows)
        r.set(left - 8, 168f, left + lw + 8, 200f + rows * ch); G.rect(c, r, withAlpha(th.c("panel"), 0.9f), 10f); G.outline(c, r, th.c("panel_border"), 2f, 10f)
        m.weekdays.forEachIndexed { i, d -> G.text(c, d, left + cw * (i + 0.5f), 174f, 17f, th.c("text_dim"), align = 'c', isBold = true) }
        m.cells.forEachIndexed { i, d ->
            if (d == null) return@forEachIndexed
            val x = left + cw * (i % 7 + 0.5f); val y = 197f + (i / 7) * ch
            val today = d == m.day
            if (today) { r.set(x - cw / 2 + 3, y - 1, x + cw / 2 - 3, y + ch - 5); G.rect(c, r, th.c("accent"), 7f) }
            G.text(c, "$d", x, y + (ch - 6) / 2 - 11, 21f, if (today) ink else th.c("text"), align = 'c', isBold = today)
        }

        val tile = tile ?: return
        val rx = w * 0.5f + 24; val rw = min(w - rx - 24, 460f)
        val side = min(rw, h - 236)
        val cx = rx + rw / 2
        r.set(cx - side / 2, 66f, cx + side / 2, 66f + side)
        G.rect(c, RectF(r.left + 4, r.top + 6, r.right + 4, r.bottom + 6), 0x22000000, 12f)
        G.rect(c, r, mix(th.c("panel"), tile.color ?: th.c("accent"), 0.24f), 12f)
        picture(c, tile, RectF(r.left + 7, r.top + 7, r.right - 7, r.bottom - 7), th.c("accent"))
        G.outline(c, r, th.c("accent"), 4f, 12f)
        var y = r.bottom + 14
        SkinMath.twoLines(titleOf(tile), rw) { G.measure(it, 32f, true) }.forEach { l -> G.text(c, l, cx, y, 32f, th.c("text"), align = 'c', isBold = true, maxW = rw); y += 31 }
        G.text(c, subOf(tile), cx, y + 3, 20f, th.c("accent"), align = 'c', isBold = true, maxW = rw); y += 30
        val g = tile.game
        val note = if (g != null) listOf("Played ${formatDuration(app.state.playtime(g.key))}") else G.wrap(tile.note, 17f, rw).take(2)
        note.forEach { l -> G.text(c, l, cx, y, 17f, th.c("text_dim"), align = 'c'); y += 20 }
    }
}
