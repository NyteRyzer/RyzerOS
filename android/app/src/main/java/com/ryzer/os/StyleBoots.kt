package com.ryzer.os

import android.graphics.Canvas
import android.graphics.Path
import android.graphics.RectF
import kotlin.math.PI
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/** The boot animations that come with the console styles (3.4). Each one ends on the RYZER OS title. */
object StyleBoots {
    val IDS = setOf("wave", "layers", "pop", "type", "coin")
    private val path = Path()
    private val r = RectF()

    fun draw(c: Canvas, app: Ryzer, style: String, t: Float, w: Float, h: Float) {
        val th = app.activeTheme
        when (style) {
            "wave" -> wave(c, th, t, w, h)
            "layers" -> layers(c, th, t, w, h)
            "pop" -> pop(c, th, t, w, h)
            "type" -> type(c, th, t, w, h)
            "coin" -> coin(c, th, t, w, h)
        }
    }

    private fun p(t: Float, a: Float, b: Float) = BootTimeline.progress(t, a, b)
    private fun ease(x: Float) = 1 - (1 - x) * (1 - x) * (1 - x)
    /** Overshoots a little, like something springy landing. */
    private fun spring(x: Float) = if (x <= 0f) 0f else 1 + 1.7f * (x - 1) * (x - 1) * (x - 1) + 0.7f * (x - 1) * (x - 1)

    private fun title(c: Canvas, th: Theme, cx: Float, y: Float, a: Float, size: Float = 50f) {
        if (a > 0f) G.text(c, "RYZER OS", cx, y, size, withAlpha(th.c("text"), a), align = 'c', isBold = true)
    }

    private fun version(c: Canvas, th: Theme, cx: Float, y: Float, w: Float, a: Float) {
        if (a > 0f) G.text(c, "v${BuildInfo.version}", cx, y, 20f, withAlpha(th.c("text_dim"), a), align = 'c', maxW = w - 40)
    }

    /** Pocket Wave: a ribbon flows in from the left, then the mark fades up over it. */
    private fun wave(c: Canvas, th: Theme, t: Float, w: Float, h: Float) {
        val inP = ease(p(t, 0f, 1.1f))
        c.save(); c.clipRect(0f, 0f, w * inP, h)
        for (k in 0 until 3) {
            path.reset()
            var x = 0f
            while (x <= w + 20) {
                val y = h * 0.52f + k * 16 + sin(x / 110 + t * 1.6f + k * 0.7f) * (34 - k * 6)
                if (x == 0f) path.moveTo(x, y) else path.lineTo(x, y)
                x += 20
            }
            path.lineTo(w + 20, h); path.lineTo(0f, h); path.close()
            G.path(c, path, withAlpha(if (k == 1) th.c("accent2") else th.c("accent"), 0.16f + k * 0.06f))
        }
        c.restore()
        val a = p(t, 0.8f, 1.5f)
        if (a > 0f) {
            c.saveLayerAlpha(0f, 0f, w, h, (a * 255).toInt())
            G.emblem(c, th, w / 2, h * 0.34f, 46f)
            c.restore()
        }
        title(c, th, w / 2, h * 0.34f + 66, a)
        version(c, th, w / 2, h - 96, w, p(t, 1.5f, 1.9f))
    }

    /** Twin Lens: three panels slide in from both sides and stack into depth. */
    private fun layers(c: Canvas, th: Theme, t: Float, w: Float, h: Float) {
        val cx = w / 2; val cy = h * 0.42f
        for (k in 0 until 3) {
            val q = ease(p(t, k * 0.18f, 0.7f + k * 0.18f))
            if (q <= 0f) continue
            val side = if (k % 2 == 0) -1 else 1
            val hw = 170f - k * 26; val hh = 100f - k * 16
            val x = cx + side * (1 - q) * (w / 2 + hw); val y = cy - k * 5f
            r.set(x - hw + 5, y - hh + 8, x + hw + 5, y + hh + 8); G.rect(c, r, 0x26000000, 26f)
            r.set(x - hw, y - hh, x + hw, y + hh)
            G.rect(c, r, listOf(mix(th.c("panel"), th.c("accent2"), 0.45f), mix(th.c("panel"), th.c("accent"), 0.45f), th.c("panel"))[k], 26f)
            G.outline(c, r, withAlpha(th.c("panel_border"), 0.8f), 2f, 26f)
        }
        val a = p(t, 0.95f, 1.3f)
        if (a > 0f) { c.saveLayerAlpha(0f, 0f, w, h, (a * 255).toInt()); G.emblem(c, th, cx, cy - 10, 44f); c.restore() }
        title(c, th, cx, cy + 116, a)
        version(c, th, cx, cy + 162, w, p(t, 1.3f, 1.6f))
    }

    /** Snap Row: icons pop into the row one by one. */
    private fun pop(c: Canvas, th: Theme, t: Float, w: Float, h: Float) {
        val n = 7; val size = min(64f, (w - 80) / n - 12); val gap = 12f
        val left = w / 2 - (n * size + (n - 1) * gap) / 2; val cy = h * 0.38f
        val icons = listOf("favorites", "recent", "search", "controller", "stats", "random", "settings")
        for (i in 0 until BootTimeline.popped(t, n)) {
            val q = spring(p(t, (i + 1) * 0.14f, (i + 1) * 0.14f + 0.28f)).coerceAtLeast(0.05f)
            val x = left + i * (size + gap) + size / 2; val s = size / 2 * q
            r.set(x - s, cy - s, x + s, cy + s)
            val mid = i == n / 2
            G.rect(c, r, if (mid) th.c("accent") else th.c("panel"), 8f); G.outline(c, r, if (mid) th.c("accent2") else th.c("panel_border"), 2f, 8f)
            drawIcon(c, icons[i], x, cy, s * 0.5f, if (mid) th.c("highlight_text") else th.c("accent"))
        }
        val a = p(t, 1.1f, 1.45f)
        title(c, th, w / 2, cy + size / 2 + 34 + (1 - ease(a)) * 14, a)
        version(c, th, w / 2, cy + size / 2 + 84, w, p(t, 1.4f, 1.7f))
    }

    /** Classic Duo: a block cursor types the name. */
    private fun type(c: Canvas, th: Theme, t: Float, w: Float, h: Float) {
        val s = BootTimeline.typed(t); val size = 84f; val cy = h * 0.4f
        val full = G.measure("RYZER", size, true)
        val x = w / 2 - full / 2
        r.set(x - 34, cy - 30, x + full + 58, cy + 92); ClassicFrame.draw(c, r, th.c("panel"), th.c("panel_border"), 2f)
        G.text(c, s, x, cy, size, th.c("text"), isBold = true)
        val cur = x + G.measure(s, size, true) + 6
        if ((t * 4).toInt() % 2 == 0 || (s.isNotEmpty() && s.length < 5)) { r.set(cur, cy + 8, cur + 20, cy + 64); G.rect(c, r, th.c("accent")) }
        version(c, th, w / 2, cy + 112, w, p(t, 1.4f, 1.6f))
    }

    /** Arcade Stick: a coin drops, the screen flashes and the marquee bulbs light up around the name. */
    private fun coin(c: Canvas, th: Theme, t: Float, w: Float, h: Float) {
        val cx = w / 2; val cy = h * 0.42f
        val drop = p(t, 0f, 0.45f)
        if (drop < 1f) {
            val squash = kotlin.math.abs(sin(drop * PI * 3)).toFloat().coerceAtLeast(0.15f)
            val y = cy - 160 + drop * drop * 160
            r.set(cx - 22 * squash, y - 22, cx + 22 * squash, y + 22)
            G.rect(c, r, 0xFFFFC23D.toInt(), 22f); G.outline(c, r, 0xFFFFE9A8.toInt(), 3f, 22f)
            return
        }
        val hw = min(230f, w / 2 - 30); val hh = 74f
        val lit = p(t, 0.55f, 1.6f)
        r.set(cx - hw, cy - hh, cx + hw, cy + hh)
        G.rect(c, r, mix(th.c("panel"), th.c("accent"), 0.22f * lit), 10f)
        Marquee.bulbs(c, r, th.c("accent2"), withAlpha(th.c("accent2"), 0.18f), lit, 0f)
        val a = p(t, 0.7f, 1.0f)
        if (a > 0f) {
            G.text(c, "RYZER OS", cx + 3, cy - 32, 72f, withAlpha(th.c("accent"), a * 0.8f), align = 'c', isBold = true)
            title(c, th, cx, cy - 35, a, 72f)
        }
        version(c, th, cx, cy + hh + 22, w, p(t, 1.5f, 1.8f))
        val flash = 1 - p(t, 0.45f, 0.8f)
        if (flash > 0f) { r.set(0f, 0f, w, h); G.rect(c, r, withAlpha(0xFFFFFFFF.toInt(), 0.8f * max(0f, flash))) }
    }
}

/** A stepped, pixel-edged box: Classic Duo's buttons and frames. */
object ClassicFrame {
    private val path = Path()

    fun draw(c: Canvas, r: RectF, fill: Int, line: Int, width: Float, step: Float = 4f) {
        path.reset()
        val s = step
        path.moveTo(r.left + 2 * s, r.top); path.lineTo(r.right - 2 * s, r.top); path.lineTo(r.right - 2 * s, r.top + s); path.lineTo(r.right - s, r.top + s)
        path.lineTo(r.right - s, r.top + 2 * s); path.lineTo(r.right, r.top + 2 * s); path.lineTo(r.right, r.bottom - 2 * s); path.lineTo(r.right - s, r.bottom - 2 * s)
        path.lineTo(r.right - s, r.bottom - s); path.lineTo(r.right - 2 * s, r.bottom - s); path.lineTo(r.right - 2 * s, r.bottom); path.lineTo(r.left + 2 * s, r.bottom)
        path.lineTo(r.left + 2 * s, r.bottom - s); path.lineTo(r.left + s, r.bottom - s); path.lineTo(r.left + s, r.bottom - 2 * s); path.lineTo(r.left, r.bottom - 2 * s)
        path.lineTo(r.left, r.top + 2 * s); path.lineTo(r.left + s, r.top + 2 * s); path.lineTo(r.left + s, r.top + s); path.lineTo(r.left + 2 * s, r.top + s); path.close()
        G.path(c, path, fill)
        G.path(c, path, line, filled = false, w = width)
    }
}

/** Light bulbs around a sign: Arcade Stick's marquees. */
object Marquee {
    /** [lit] 0..1 lights them in order round the frame; [phase] (seconds) makes them chase, 0 = steady. */
    fun bulbs(c: Canvas, r: RectF, on: Int, off: Int, lit: Float, phase: Float, gap: Float = 22f) {
        val nx = max(2, (r.width() / gap).toInt()); val ny = max(2, (r.height() / gap).toInt())
        val total = 2 * (nx + ny)
        for (i in 0 until total) {
            val x: Float; val y: Float
            when {
                i < nx -> { x = r.left + r.width() * i / nx; y = r.top }
                i < nx + ny -> { x = r.right; y = r.top + r.height() * (i - nx) / ny }
                i < 2 * nx + ny -> { x = r.right - r.width() * (i - nx - ny) / nx; y = r.bottom }
                else -> { x = r.left; y = r.bottom - r.height() * (i - 2 * nx - ny) / ny }
            }
            val isOn = i < lit * total && (phase == 0f || (i + (phase * 6).toInt()) % 3 != 0)
            if (isOn) G.circle(c, x, y, 5.5f, withAlpha(on, 0.3f))
            G.circle(c, x, y, 3f, if (isOn) on else off)
        }
    }
}
