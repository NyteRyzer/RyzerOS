package com.ryzer.os

import android.graphics.Canvas
import android.graphics.RectF
import android.os.SystemClock
import kotlin.math.min

/** Settings > Look & feel > Console style: the looks, each previewed before you put it on. */
class StylePicker(app: Ryzer) : Menu(app, "Console style", emptyList()) {
    init { load(); sel = Styles.ALL.indexOfFirst { it.id == Styles.byId(app.cfg.consoleStyle).id } }

    override fun onResume() = load()

    private fun load() {
        items = Styles.ALL.map { s ->
            Item(s.name, value = { if (app.cfg.consoleStyle == s.id) (if (Styles.isCustom(s.id, app.look())) "On (custom)" else "On") else "" }, select = { choose(s) })
        }
    }

    private fun choose(s: ConsoleStyle) {
        if (s.id == "blades" && app.cfg.previousLook != null) {
            app.push(Menu(app, "Back to Blades", listOf(
                Item("Restore my previous look", "The Home, theme, boot animation and sounds you had before your first console style.",
                    select = { app.pop(); app.restoreLook(); app.notify("Your previous look is back") }),
                Item("Use Blades", "Ryzer's own look, fresh: Blades Home, the Ryzer Strike theme and sounds.",
                    select = { app.pop(); app.applyStyle("blades"); app.notify("${s.name} is on") }))))
        } else app.push(Confirm(app, "This changes your Home, theme, boot animation and sounds.", yes = "Use it") {
            app.applyStyle(s.id); app.notify("${s.name} is on")
        })
    }

    override fun handle(a: String) = super.handle(when (a) { "left" -> "up"; "right" -> "down"; else -> a })

    /** The top screen shows the preview; with only one screen it sits beside the list. */
    private val one get() = SystemClock.uptimeMillis() - app.topShownAt >= 600

    override fun listWidth(w: Float) = if (one) w * 0.55f else w

    override fun draw(c: Canvas, w: Float, h: Float) {
        super.draw(c, w, h)
        if (!one) return
        val r = RectF(w * 0.55f, 60f, w - 20, 60f + min((w * 0.45f - 20) * 0.7f, h - 210))
        StylePreview.draw(c, app, r, Styles.ALL[sel])
        G.wrap(Styles.ALL[sel].help, 20f, r.width()).take(3).forEachIndexed { i, l -> G.text(c, l, r.left, r.bottom + 14 + i * 24, 20f, th.c("text")) }
    }

    override fun drawTop(c: Canvas, w: Float, h: Float) {
        val s = Styles.ALL[sel]
        G.topBar(c, app, th, title, w)
        val ph = h - 182; val pw = min(w - 80, ph * 1.6f)
        StylePreview.draw(c, app, RectF(w / 2 - pw / 2, 58f, w / 2 + pw / 2, 58f + ph), s)
        Skin.text(c, s.name.uppercase(), w / 2, h - 112, 40f, th.c("text"), align = 'c', maxW = w - 40)
        G.wrap(s.help, 21f, w - 60).take(2).forEachIndexed { i, l -> G.text(c, l, w / 2, h - 62 + i * 25, 21f, th.c("text_dim"), align = 'c') }
    }

    override fun hints() = listOf("B" to "Back", "A" to "Use it")
}

/** After updating to 4.0, once: the 3D shelf, or the look you have. */
class ShelfOffer(app: Ryzer) : Menu(app, "New: the Game shelf", listOf(
    Item("Try the shelf", "You can go back to your old look any time in Settings.", select = {
        app.pop(); app.applyStyle("shelf"); app.notify("Game shelf is on") }),
    Item("Keep my look", "Nothing changes. The shelf is in Settings if you want it later.", select = { app.pop() }))) {
    private val style = Styles.byId("shelf")
    private val one get() = SystemClock.uptimeMillis() - app.topShownAt >= 600
    init { app.cfg.shelfAsked = true; app.cfg.save() }

    override fun listWidth(w: Float) = if (one) w * 0.55f else w

    override fun draw(c: Canvas, w: Float, h: Float) {
        super.draw(c, w, h)
        if (one) StylePreview.draw(c, app, RectF(w * 0.55f, 60f, w - 20, 60f + min((w * 0.45f - 20) * 0.7f, h - 210)), style)
    }

    override fun drawTop(c: Canvas, w: Float, h: Float) {
        G.topBar(c, app, th, title, w)
        val ph = h - 182; val pw = min(w - 80, ph * 1.6f)
        StylePreview.draw(c, app, RectF(w / 2 - pw / 2, 58f, w / 2 + pw / 2, 58f + ph), style)
        Skin.text(c, "YOUR GAMES, ON A SHELF", w / 2, h - 112, 40f, th.c("text"), align = 'c', maxW = w - 40)
        G.text(c, "Real boxes, daylight and lamps, and cases that open when you play.", w / 2, h - 62, 21f, th.c("text_dim"), align = 'c', maxW = w - 40)
    }
}

/** A little drawing of each console style's Home, in its own theme's colours. */
object StylePreview {
    fun draw(c: Canvas, app: Ryzer, r: RectF, s: ConsoleStyle) {
        val t = app.themes[s.look.theme] ?: app.theme
        val on = t.c("accent"); val off = mix(t.c("panel"), t.c("text"), 0.18f); val ink = t.c("text")
        c.save(); c.clipRect(r); c.translate(r.left, r.top)
        val u = r.height() / 100f; val w = r.width() / u; c.scale(u, u)   // drawn 100 units high
        G.background(c, t, w, 100f, 0f)
        fun box(x: Float, y: Float, bw: Float, bh: Float, color: Int, rad: Float = 0f) = G.rect(c, RectF(x, y, x + bw, y + bh), color, rad)
        fun ring(x: Float, y: Float, bw: Float, bh: Float, rad: Float = 0f) = G.outline(c, RectF(x, y, x + bw, y + bh), on, 2f, rad)
        val m = w / 2
        when (s.id) {
            "pocketwave" -> {
                box(0f, 60f, w, 14f, withAlpha(on, 0.22f), 7f); box(m * 0.7f, 66f, w, 12f, withAlpha(on, 0.22f), 6f)
                for (k in -2..2) G.circle(c, m + k * 24f, 24f, if (k == 0) 8f else 5f, if (k == 0) ink else withAlpha(ink, 0.45f))
                for (k in 0..3) box(m - 16, 42 + k * 13f, if (k == 0) 60f else 44f, if (k == 0) 9f else 6f, if (k == 0) on else withAlpha(ink, 0.4f), 2f)
            }
            "twinlens" -> {
                box(10f, 8f, w - 20, 34f, mix(t.c("panel"), on, 0.35f), 5f); box(16f, 4f, 40f, 40f, on, 5f); box(52f, 14f, w - 58, 14f, t.c("panel"), 4f)
                val n = ((w - 12) / 25).toInt(); val x0 = m - n * 12.5f + 2
                for (y in 0..1) for (x in 0 until n) box(x0 + x * 25, 50f + y * 24, 21f, 20f, if (x == 1 && y == 0) on else off, 6f)
                ring(x0 + 24, 49f, 23f, 22f, 7f)
            }
            "snaprow" -> {
                box(8f, 7f, 34f, 8f, ink, 2f); box(w - 38, 7f, 30f, 20f, off, 3f)
                for (k in -2..2) box(m + k * 40f - 18, 38f, 36f, 36f, if (k == 0) on else off, 7f)
                ring(m - 21, 35f, 42f, 42f, 9f); box(m - 24, 83f, 48f, 6f, ink, 2f)
            }
            "classicduo" -> {
                val bw = (w - 21) / 2
                for (i in 0..7) {
                    val x = 7 + (i % 2) * (bw + 7); val y = 7f + (i / 2) * 22.5f
                    box(x, y, bw, 18f, if (i == 2) mix(t.c("panel"), on, 0.3f) else t.c("panel")); box(x + 3, y + 3, 12f, 12f, if (i == 2) on else off); box(x + 19, y + 5, bw * 0.4f, 4f, ink)
                    if (i == 2) ring(x, y, bw, 18f) else G.outline(c, RectF(x, y, x + bw, y + 18), t.c("panel_border"), 0.8f)
                }
            }
            "arcade" -> for (k in -2..2) {
                val lit = k == 0; val x = if (lit) 10f else 20f
                box(x, 50 + k * 22f - 9, w - 2 * x, 18f, if (lit) mix(t.c("panel"), on, 0.45f) else t.c("panel"), 2f)
                box(x + 3, 50 + k * 22f - 6, 18f, 12f, if (lit) t.c("accent2") else off, 1f); box(x + 26, 50 + k * 22f - 3, w * 0.35f, 6f, if (lit) ink else off, 1f)
                if (lit) ring(x, 41f, w - 2 * x, 18f, 2f)
            }
            "shelf" -> {
                box(0f, 0f, w, 100f, 0xFFE6E1D8.toInt()); box(0f, 0f, w, 9f, 0xFF261E19.toInt()); Skin.parallelogram(c, RectF(6f, 0f, 34f, 9f), on, 3f)
                val cols = intArrayOf(0xFF1F6B4A.toInt(), 0xFFE0662F.toInt(), 0xFF2E4FA8.toInt(), 0xFF8A2036.toInt(), 0xFFE3C04A.toInt(), 0xFF2B2430.toInt(), 0xFF3C86B4.toInt())
                for (y in listOf(64f, 118f)) {
                    box(0f, y, w, 6f, 0xFFD9B87C.toInt()); box(0f, y + 6, w, 2f, 0xFFB08E55.toInt())
                    for (k in -7..7) if (y > 64f || k !in -1..1) { val hh = 30f + ((k * 7 + 50) % 5) * 3; box(m + k * 8f - 3.6f, y - hh, 7.2f, hh, cols[(k + 7) % cols.size], .6f) }
                }
                box(m - 14, 24f, 28f, 41f, 0xFFD8432F.toInt(), 1f); G.circle(c, m, 47f, 8f, 0xFFF2E3C2.toInt())
            }
            else -> {
                box(8f, 8f, w * 0.45f, 9f, ink, 1f); box(8f, 21f, w * 0.3f, 5f, on, 1f)
                for (k in 0..4) { val x = 14 + k * (w - 20) / 5; Skin.parallelogram(c, RectF(x, if (k == 1) 34f else 40f, x + (w - 20) / 5 - 5, 92f), if (k == 1) on else off, 8f) }
            }
        }
        c.restore()
        G.outline(c, r, app.theme.c("panel_border"), 2f)
    }
}

/** Names of the Home layouts, in the order the "Home layout" row goes through them. */
val HOME_LAYOUTS = linkedMapOf("blades" to "Blades", "coverflow" to "Cover Flow", "3ds" to "Twin Lens", "pocketwave" to "Pocket Wave", "snaprow" to "Snap Row",
    "classicduo" to "Classic Duo", "arcade" to "Arcade Stick", "ribbon" to "Ribbon", "grid" to "Grid", "shelf" to "Game shelf")
