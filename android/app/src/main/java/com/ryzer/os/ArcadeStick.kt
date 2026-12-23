package com.ryzer.os

import android.graphics.Canvas
import android.graphics.Path
import android.graphics.RectF
import android.os.SystemClock
import kotlin.math.max
import kotlin.math.min

/** "Arcade Stick" (3.4): a stack of marquee cards; the chosen one lights up in neon, and shimmers when left alone. */
class ArcadeHome(app: Ryzer) : StyleHome(app) {
    private var pos = 0f     // where the reel is, eased towards [at]
    private var at = 0       // the selected card's place on the reel, which has no ends: tile = at mod size
    private val r = RectF()
    private val glint = Path()

    init { rebuild() }

    /** With enough cards the reel goes round; a short one just has ends. */
    private val round get() = tiles.size >= 8

    override fun onTiles() { if (tiles.isNotEmpty() && moved && at.mod(tiles.size) == sel && (round || at in tiles.indices)) return; at = sel; pos = sel.toFloat() }

    override fun move(a: String): Boolean {
        val last = max(0, tiles.size - 1)
        val to = when (a) {
            "up" -> if (sel > 0 || round) at - 1 else return true
            "down" -> if (sel < last || round) at + 1 else return true
            "left", "l" -> at - min(sel, 5)
            "right", "r" -> at + min(last - sel, 5)
            else -> return false
        }
        go(to)
        return true
    }

    private fun go(to: Int) { at = to; sel = if (tiles.isEmpty()) 0 else at.mod(tiles.size) }

    override fun update(dt: Float) {
        super.update(dt)
        pos = if (app.animationsOn) SnapMotion.ease(pos, at.toFloat(), dt) else at.toFloat()
    }

    override fun draw(c: Canvas, w: Float, h: Float) {
        if (app.cfg.systemAccent) app.accentOverride = tile?.system?.color
        val one = !topVisible()
        if (one) { r.set(16f, 8f, w - 16, 66f); strip(c, r) }
        val top = if (one) 74f else 0f; val bottom = h - 40
        val cardH = 84f; val step = cardH + 14
        val cy = (top + bottom) / 2
        val half = min(w / 2 - 22, 360f)
        c.save(); c.clipRect(0f, top, w, bottom)
        val around = ((bottom - top) / 2 / step).toInt() + 2
        // the lit card last, so its glow lies over its neighbours
        val mid = Math.round(pos)
        for (k in mid - around..mid + around) if (k != at && (round || k in tiles.indices)) card(c, k, w, cy + (k - pos) * step, cardH, half)
        if (tiles.isNotEmpty()) card(c, at, w, cy + (at - pos) * step, cardH, half)
        c.restore()
    }

    private fun card(c: Canvas, k: Int, w: Float, y: Float, cardH: Float, half: Float) {
        val tile = tiles[k.mod(tiles.size)]; val on = k == at
        val hw = if (on) half else half - 26
        r.set(w / 2 - hw, y - cardH / 2, w / 2 + hw, y + cardH / 2)
        val col = tile.color ?: th.c("accent")
        val a = th.c("accent"); val b = th.c("accent2")
        if (on) for (n in 3 downTo 1) { val g = RectF(r).apply { inset(-n * 3f, -n * 3f) }; G.outline(c, g, withAlpha(a, 0.13f * (4 - n)), 4f, 8f) }
        G.rect(c, r, if (on) mix(th.c("panel"), col, 0.32f) else mix(th.c("panel"), col, 0.08f), 5f)
        val box = RectF(r.left + 7, r.top + 7, r.left + 7 + (cardH - 14) * 1.35f, r.bottom - 7)
        G.rect(c, box, mix(th.c("bg_top"), col, if (on) 0.5f else 0.25f)); picture(c, tile, box, if (on) th.c("text") else withAlpha(th.c("text"), 0.6f))
        if (!on) G.rect(c, r, withAlpha(th.c("bg_top"), 0.55f), 5f)
        val ink = if (on) th.c("text") else withAlpha(th.c("text"), 0.62f)
        val tx = box.right + 18; val tw = r.right - tx - 18
        val name = titleOf(tile).uppercase()
        if (on) G.text(c, name, tx + 2, r.top + 13, 37f, withAlpha(a, 0.85f), isBold = true, maxW = tw)   // neon ghost behind the letters
        G.text(c, name, tx, r.top + if (on) 11f else 15f, if (on) 37f else 29f, ink, isBold = true, maxW = tw)
        G.text(c, subOf(tile).uppercase(), tx, r.top + if (on) 49f else 47f, 18f, if (tile.kind == "suspended") th.c("warn") else if (on) b else withAlpha(b, 0.5f), isBold = true, maxW = tw)
        if (on) {
            val shine = if (app.animationsOn) Attract.shimmer(SystemClock.uptimeMillis() - app.lastInput) else null
            if (shine != null) {
                val x = r.left - 120 + (r.width() + 180) * shine
                glint.reset(); glint.moveTo(x + 40, r.top); glint.lineTo(x + 100, r.top); glint.lineTo(x + 60, r.bottom); glint.lineTo(x, r.bottom); glint.close()
                c.save(); c.clipRect(r); G.path(c, glint, 0x3CFFFFFF); c.restore()
            }
            G.outline(c, r, a, 4f, 5f)
            r.inset(5f, 5f); G.outline(c, r, b, 1.5f, 3f); r.inset(-5f, -5f)
        } else G.outline(c, r, withAlpha(th.c("panel_border"), 0.7f), 2f, 5f)
        app.hit(r) { moved = true; if (on) open() else { go(k); app.sounds.play("move") } }
    }

    override fun drawStyleTop(c: Canvas, w: Float, h: Float) {
        statusBar(c, w)
        val tile = tile ?: return
        val a = th.c("accent"); val b = th.c("accent2")
        // the marquee sign
        val sw = min(w - 56, 900f); val x0 = w / 2 - sw / 2
        r.set(x0, 58f, x0 + sw, 146f)
        G.rect(c, r, mix(th.c("panel"), a, 0.24f), 6f)
        Marquee.bulbs(c, r, b, withAlpha(b, 0.25f), 1f, if (app.animationsOn) t + 0.01f else 0f)
        val name = titleOf(tile).uppercase()
        var size = 58f
        while (size > 30f && G.measure(name, size, true) > sw - 50) size -= 4f
        G.text(c, name, w / 2 + 2.5f, 102 - size * 0.42f + 2.5f, size, withAlpha(a, 0.9f), align = 'c', isBold = true, maxW = sw - 44)
        G.text(c, name, w / 2, 102 - size * 0.42f, size, th.c("text"), align = 'c', isBold = true, maxW = sw - 44)
        // the picture, lit from behind
        val side = min(h - 236, sw * 0.46f)
        val pic = RectF(x0 + 6, 170f, x0 + 6 + side, 170f + side)
        for (k in 3 downTo 1) G.outline(c, RectF(pic).apply { inset(-k * 3f, -k * 3f) }, withAlpha(a, 0.13f * (4 - k)), 4f, 8f)
        G.rect(c, pic, mix(th.c("bg_top"), tile.color ?: a, 0.4f), 5f)
        val bmp = art(tile, systemCover = true)
        if (bmp != null) { fillCover(c, bmp, pic); if (tile.kind == "system") { G.rect(c, pic, 0x99000000.toInt()); picture(c, tile, pic, th.c("text")) } } else picture(c, tile, pic, th.c("text"))
        G.outline(c, pic, a, 4f, 5f)
        // high score
        val sx = pic.right + 26; r.set(sx, 170f, x0 + sw - 6, 170f + side)
        G.rect(c, r, withAlpha(th.c("panel"), 0.92f), 5f); G.outline(c, r, b, 2f, 5f)
        val g = tile.game
        G.text(c, if (g != null) "HIGH SCORE" else subOf(tile).uppercase().ifEmpty { "INSERT COIN" }, r.centerX(), r.top + 14, 27f, b, align = 'c', isBold = true, maxW = r.width() - 24)
        G.line(c, r.left + 16, r.top + 46, r.right - 16, r.top + 46, withAlpha(b, 0.5f), 2f)
        if (g != null) {
            val rowH = (r.height() - 58) / 3
            HighScore.lines(app.state.playtime(g.key), app.state.launches[g.key] ?: 0, app.state.ratings[g.key] ?: 0).forEachIndexed { i, (k, v) ->
                val y = r.top + 52 + rowH * (i + 0.5f) - 14
                G.text(c, k, r.left + 18, y + 3, 22f, th.c("text_dim"), isBold = true)
                G.text(c, v, r.right - 18, y - 2, 33f, th.c("text"), align = 'r', isBold = true)
            }
        } else G.wrap(tile.note, 20f, r.width() - 36).take(((r.height() - 64) / 25).toInt()).forEachIndexed { i, l -> G.text(c, l, r.left + 18, r.top + 58 + i * 25, 20f, th.c("text")) }
        val foot = when { tile.kind == "suspended" -> "PAUSED: PRESS A TO RESUME"; tile.game != null -> "PRESS A TO START"; else -> "PRESS A TO OPEN" }
        if (!app.animationsOn || (t * 1.6f).toInt() % 2 == 0) G.text(c, foot, w / 2, h - 44, 23f, th.c("warn"), align = 'c', isBold = true)
    }
}
