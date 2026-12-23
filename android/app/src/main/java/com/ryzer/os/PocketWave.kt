package com.ryzer.os

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import android.graphics.Shader
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/** Three slow, see-through ribbons across the screen. */
object Ribbon {
    private val path = Path()

    fun draw(c: Canvas, w: Float, h: Float, t: Float, y0: Float, a: Int, b: Int, strength: Float = 1f) {
        for (k in 0 until 3) {
            path.reset()
            var x = 0f
            while (x <= w + 24) {
                val y = y0 + k * 18 + sin(x / 120 + t * (0.5f + k * 0.12f) + k * 0.8f) * (36 - k * 7) + sin(x / 47 + t * 0.3f) * 5
                if (x == 0f) path.moveTo(x, y) else path.lineTo(x, y)
                x += 24
            }
            path.lineTo(w + 24, h); path.lineTo(0f, h); path.close()
            G.path(c, path, withAlpha(if (k == 1) b else a, (0.13f + k * 0.05f) * strength))
        }
    }
}

/**
 * "Pocket Wave" (3.4): a row of categories floating over a ribbon whose colour follows the time of day,
 * with the chosen category's items dropping down beneath it as glassy rows.
 */
class PocketWaveHome(app: Ryzer) : StyleHome(app) {
    private class Cat(val name: String, val icon: String)
    private val cats = listOf(Cat("Continue", "recent"), Cat("Systems", "controller"), Cat("Collections", "favorites"), Cat("Tools", "tools"), Cat("Settings", "settings"))
    private var nav = WaveNav()
    private var groups: List<List<Int>> = emptyList()   // tile indices per category
    private var scroll = 0f
    private var catX = -1f   // where the glow under the category row is, eased
    private val r = RectF()

    override fun onTiles() {
        val g = BladeTabs.group(tiles.map { it.kind })
        val set = g[3].filter { tiles[it].kind in SETTINGS }
        groups = listOf(g[0], g[1], g[2], g[3] - set.toSet(), set)
        if (!moved) nav = WaveNav()
        nav.update(groups.map { ids -> ids.map { id(tiles[it]) } })
        sync()
    }

    init { rebuild() }

    private fun sync() { sel = groups.getOrNull(nav.cat)?.getOrNull(nav.item) ?: 0 }

    override fun move(a: String): Boolean {
        val n = nav
        val cat = n.cat
        when (a) { "left", "l" -> n.left(); "right", "r" -> n.right(); "up" -> n.up(); "down" -> n.down(); else -> return false }
        if (n.cat != cat) scroll = first(n.item).toFloat()
        sync()
        return true
    }

    /** The first row shown, so the selected one always has a row above it (when there is one) and room below. */
    private fun first(item: Int) = max(0, item - 1)

    private var tintAt = 0L
    private var part = WaveTint.Part.DAY

    private fun tint(col: Int): Int {
        val now = System.currentTimeMillis()
        if (now - tintAt > 60_000) { tintAt = now; part = WaveTint.part(java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)) }
        return when (part) {
            WaveTint.Part.DAWN -> mix(col, 0xFFFF9A3D.toInt(), 0.35f)
            WaveTint.Part.DAY -> col
            WaveTint.Part.DUSK -> mix(col, 0xFFFF4FA3.toInt(), 0.35f)
            WaveTint.Part.NIGHT -> mix(col, 0xFF0A1240.toInt(), 0.35f)
        }
    }

    private fun wave(c: Canvas, w: Float, h: Float, y: Float) =
        Ribbon.draw(c, w, h, if (app.animationsOn) t else 0f, y, tint(th.c("accent")), tint(th.c("accent2")))

    override fun draw(c: Canvas, w: Float, h: Float) {
        val n = nav
        if (app.cfg.systemAccent) app.accentOverride = tile?.system?.color
        wave(c, w, h, h * 0.5f)
        val one = !topVisible()
        if (one) { r.set(16f, 8f, w - 16, 66f); strip(c, r) }
        val catY = if (one) 104f else 58f
        val step = min(w / cats.size, 150f); val left = w / 2 - step * (cats.size - 1) / 2
        val target = left + n.cat * step
        catX = if (catX < 0 || !app.animationsOn) target else catX + (target - catX) * 0.25f
        G.circle(c, catX, catY, 33f, withAlpha(th.c("accent"), 0.22f)); G.ring(c, catX, catY, 33f, withAlpha(th.c("text"), 0.7f), 2f)
        cats.forEachIndexed { i, cat ->
            val x = left + i * step; val on = i == n.cat; val empty = groups[i].isEmpty()
            val ink = if (on) th.c("text") else withAlpha(th.c("text"), if (empty) 0.2f else 0.6f)
            drawIcon(c, cat.icon, x, catY, if (on) 16f else 12f, ink)
            G.text(c, cat.name, x, catY + 38, if (on) 20f else 17f, ink, align = 'c', isBold = on, maxW = step - 6)
            r.set(x - step / 2, catY - 36, x + step / 2, catY + 60)
            if (!empty) app.hit(r) { moved = true; if (!on) { n.go(i); scroll = first(n.item).toFloat(); sync(); app.sounds.play("move") } }
        }
        drawList(c, w, catY + 72, h - 42)
    }

    private fun drawList(c: Canvas, w: Float, top: Float, bottom: Float) {
        val n = nav
        val ids = groups.getOrNull(n.cat) ?: return
        val rowH = 42f; val big = 70f
        val visible = (bottom - top - big) / rowH + 1
        val last = max(0f, ids.size - visible)
        val target = min(first(n.item).toFloat(), last)
        scroll = if (app.animationsOn) scroll + (target - scroll) * 0.3f else target
        val half = min(w / 2 - 24, 330f)
        c.save(); c.clipRect(0f, top - 4, w, bottom)
        ids.forEachIndexed { k, i ->
            val on = k == n.item
            val y = top + (k - scroll) * rowH + if (k > n.item) big - rowH else 0f
            if (y > bottom || y + big < top) return@forEachIndexed
            val tl = tiles[i]
            r.set(w / 2 - half + if (on) 0f else 26f, y, w / 2 + half - if (on) 0f else 26f, y + (if (on) big else rowH) - 6)
            if (on) {
                G.rect(c, r, withAlpha(mix(th.c("panel"), th.c("accent"), 0.3f), 0.82f), th.radius)
                G.rect(c, RectF(r.left + 2, r.top + 1, r.right - 2, r.centerY()), withAlpha(0xFFFFFFFF.toInt(), 0.09f), th.radius)   // the glass
                G.outline(c, r, withAlpha(th.c("text"), 0.75f), 1.5f, th.radius)
                val box = RectF(r.left + 10, r.top + 6, r.left + 62, r.bottom - 6)
                picture(c, tl, box, th.c("text"))
                G.text(c, titleOf(tl), box.right + 14, r.top + 6, 32f, th.c("text"), isBold = true, maxW = r.right - box.right - 28)
                G.text(c, subOf(tl), box.right + 14, r.top + 37, 19f, mix(th.c("text"), th.c("accent"), 0.4f), maxW = r.right - box.right - 28)
            } else {
                G.rect(c, r, withAlpha(th.c("panel"), 0.35f), th.radius)
                G.text(c, titleOf(tl), r.left + 16, r.top + 8, 22f, withAlpha(th.c("text"), 0.72f), maxW = r.width() * 0.62f)
                G.text(c, subOf(tl), r.right - 14, r.top + 10, 17f, withAlpha(th.c("text"), 0.5f), align = 'r', maxW = r.width() * 0.3f)
            }
            if (y >= top - 8) app.hit(r) { moved = true; if (on) open() else { n.select(n.cat, k); sync(); app.sounds.play("move") } }
        }
        c.restore()
    }

    private var meltedOf: Bitmap? = null
    private var meltedBmp: Bitmap? = null

    /** [src] cropped to size and fading out towards its left edge; made once per picture. */
    private fun melted(src: Bitmap, bw: Int, bh: Int): Bitmap {
        meltedBmp?.let { if (meltedOf === src && it.width == bw && it.height == bh) return it }
        val out = Bitmap.createBitmap(max(1, bw), max(1, bh), Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        r.set(0f, 0f, bw.toFloat(), bh.toFloat()); fillCover(c, src, r)
        val p = Paint()
        p.shader = LinearGradient(0f, 0f, bw * 0.85f, 0f, 0x00000000, 0xE6000000.toInt(), Shader.TileMode.CLAMP)
        p.xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN)
        c.drawRect(r, p)
        meltedOf = src; meltedBmp = out
        return out
    }

    override fun drawStyleTop(c: Canvas, w: Float, h: Float) {
        val tile = tile
        val bmp = tile?.let { art(it, systemCover = true) }
        if (bmp != null) {   // the picture, large, melting into the background towards the text
            val aw = min(w * 0.56f, h * 1.1f)
            c.drawBitmap(melted(bmp, aw.toInt(), (h - 44).toInt()), w - aw, 44f, null)
        }
        wave(c, w, h, h * 0.66f)
        statusBar(c, w)
        if (tile == null) { G.text(c, "Ryzer OS", w / 2, h / 2 - 40, 60f, th.c("text"), align = 'c'); return }
        val tw = min(w * 0.6f, 620f)
        r.set(36f, 84f, 116f, 164f)
        if (tile.system != null) SystemIcons.draw(c, tile.system.id, tile.system.color, r) else drawIcon(c, tile.kind, r.centerX(), r.centerY(), 28f, th.c("text"))
        var y = 184f
        SkinMath.twoLines(titleOf(tile), tw) { G.measure(it, 48f, true) }.forEach { l -> G.text(c, l, 36f, y, 48f, th.c("text"), isBold = true, maxW = tw); y += 44 }
        G.text(c, subOf(tile), 38f, y + 4, 23f, mix(th.c("text"), th.c("accent"), 0.5f), maxW = tw); y += 40
        val g = tile.game
        if (g != null) G.text(c, "Played ${formatDuration(app.state.playtime(g.key))}", 38f, y, 21f, withAlpha(th.c("text"), 0.8f), maxW = tw)
        else G.wrap(tile.note, 19f, tw).take(3).forEach { l -> G.text(c, l, 38f, y, 19f, withAlpha(th.c("text"), 0.75f)); y += 23 }
        G.text(c, if (tile.kind == "suspended") "A: resume   START: quit the game" else Notifs.list.firstOrNull()?.let { "${it.app}: ${it.title}" } ?: "", w / 2, h - 40, 18f, withAlpha(th.c("text"), 0.8f), align = 'c', maxW = w - 60)
    }

    private companion object { val SETTINGS = setOf("settings", "themes", "device") }
}
