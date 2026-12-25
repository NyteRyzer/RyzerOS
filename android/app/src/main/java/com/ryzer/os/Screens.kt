package com.ryzer.os

import android.graphics.Canvas
import android.graphics.RectF
import kotlin.math.max
import kotlin.math.min

/** A screen on the stack. draw() paints the main display, drawTop() the second one. */
abstract class Screen(val app: Ryzer) {
    open val title = ""
    val th get() = app.activeTheme
    open fun handle(a: String) {}
    open fun update(dt: Float) {}
    abstract fun draw(c: Canvas, w: Float, h: Float)
    open fun drawTop(c: Canvas, w: Float, h: Float) = app.drawDefaultTop(c, w, h)
    /** False: it only has to be drawn again after a button or a touch, and once a second for the clock. */
    open val needsRedraw get() = true
    open fun hints(): List<Pair<String, String>> = listOf("B" to "Back", "A" to "Select")
    open fun onResume() {}
    /**
     * A finger or stylus on the menu screen: phase 0 down, 1 moved, 2 up. Return true at phase 0 to take the whole
     * touch (drawing); otherwise it stays a tap or a swipe.
     */
    open fun onDrag(x: Float, y: Float, phase: Int): Boolean = false
    /** A tap on the menu screen that hit none of its buttons. */
    open fun onTap(x: Float, y: Float, w: Float, h: Float) {}
    /** A sideways swipe on the menu screen, before it counts as button presses. True when it was used. */
    open fun onSwipe(toRight: Boolean): Boolean = false
    /** The same as [onDrag] for the other screen: [dx] is how far the finger has gone sideways. */
    open fun onTopDrag(dx: Float, phase: Int): Boolean = false
    /** The right stick, sideways: -1..1, 0 when it is let go. */
    open fun onTurn(x: Float) {}
    /** Two fingers moved apart ([zoomIn]) or together on the menu screen; once per pinch. True when it did something. */
    open fun onPinch(zoomIn: Boolean): Boolean = false
    /** L and R are down together (quick menu): undo what the first of the two did here. */
    open fun onShoulderCombo() {}
}

/** A screen that stands in front of the 3D room. */
interface RoomScreen {
    /** What the room shows; the same object as long as nothing changed. */
    fun roomState(): RoomState
    val isNight: Boolean
}

class Item(
    val label: String,
    val help: String = "",
    val value: (() -> String)? = null,
    val change: ((Int) -> Unit)? = null,
    val swatch: (() -> Int)? = null,
    val select: (() -> Unit)? = null,
) {
    var colorKey: String? = null
    /** Blades: a colour stripe at the row's left edge (Settings sections use one each). */
    var stripe: Int? = null
    /** A system: the row shows that console's icon before its label (the Emulators list). */
    var icon: GameSystem? = null
    /** 3.3: a small drawn icon before the label (a drawIcon kind: wifi, moon, palette, gear...). */
    var glyph: String? = null
    /** 3.3: a section label; drawn as a heading and skipped by up/down. */
    var header = false
}

fun Item.glyph(kind: String) = apply { glyph = kind }
fun header(label: String) = Item(label).apply { header = true }

/** 3.3: glyphs by row label, and section headings inserted before the labelled rows. */
fun List<Item>.styled(glyphs: Map<String, String>, headers: Map<String, String> = emptyMap()): List<Item> {
    val out = ArrayList<Item>(size + headers.size)
    for (i in this) { headers[i.label]?.let { out += header(it) }; glyphs[i.label]?.let { i.glyph = it }; out += i }
    return out
}

open class Menu(app: Ryzer, override val title: String, var items: List<Item>, private val subtitle: String = "") : Screen(app) {
    var sel = 0
    private var offset = 0
    private val rowH get() = if (Skin.blades) 52f else 40f   // Blades: 44 px rows with an 8 px gap

    fun current() = items.getOrNull(sel)

    /** How wide the list is; screens with a side panel (Theme Studio's preview) make it narrower. */
    open fun listWidth(w: Float) = w
    /** Where the list begins. */
    open fun listLeft(w: Float) = 0f

    /** Draws what stands above the list and returns where the list can start. */
    protected open fun drawHead(c: Canvas, w: Float): Float {
        G.topBar(c, app, th, title, w)
        if (subtitle.isEmpty()) return 52f
        G.text(c, subtitle, 20f, 52f, 20f, th.c("text_dim"), maxW = w - 40, theme = th)
        return 78f
    }

    override fun handle(a: String) {
        val s = app.sounds
        when (a) {
            "up", "down" -> if (items.isNotEmpty()) { sel = MenuNav.next(items.map { it.header }, sel, if (a == "down") 1 else -1); s.play("move") }
            "l", "r" -> if (items.isNotEmpty()) {
                sel = (sel + if (a == "r") 8 else -8).coerceIn(0, items.size - 1)
                if (items[sel].header) sel = MenuNav.next(items.map { it.header }, sel, if (a == "r") 1 else -1)
                s.play("move") }
            "left", "right" -> current()?.change?.let { it(if (a == "right") 1 else -1); s.play("move") }
            "a" -> current()?.takeIf { !it.header }?.let { it ->
                if (it.select != null) { s.play("select"); it.select.invoke() }
                else it.change?.let { ch -> ch(1); s.play("move") }
            }
            "b" -> { s.play("back"); app.pop() }
        }
    }

    override fun draw(c: Canvas, w: Float, h: Float) {
        if (items.getOrNull(sel)?.header == true) sel = MenuNav.next(items.map { it.header }, sel, 1)
        val top = drawHead(c, w); val x0 = listLeft(w)
        val helpH = 30f
        val lw = listWidth(w)
        val visible = max(1, ((h - top - 40 - helpH) / rowH).toInt())
        offset = G.scrollOffset(sel, offset, visible, items.size)
        for (i in offset until min(items.size, offset + visible)) {
            val it = items[i]
            val y = top + (i - offset) * rowH
            val selected = i == sel
            val blades = Skin.blades
            if (it.header) {
                Skin.text(c, it.label.uppercase(), x0 + 24, y + 16, 17f, th.c("accent"))
                G.line(c, x0 + 24, y + 40, lw - 40, y + 40, withAlpha(th.c("panel_border"), 0.6f))
                continue
            }
            val r = if (blades) RectF(x0 + if (selected) 12f else 20f, y, lw - (if (selected) 36f else 28f), y + 44f)
                else RectF(x0 + 16, y, lw - 28, y + rowH - 6)
            G.panel(c, r, th, selected)
            app.hit(r) { if (sel == i) handle("a") else sel = i }
            val col = if (selected) th.c("text") else mix(th.c("text"), th.c("text_dim"), 0.4f)
            val iconW = it.icon?.let { s ->
                SystemIcons.draw(c, s.id, s.color, RectF(r.left + 12, r.top + 4, r.left + 12 + (r.height() - 8), r.bottom - 4)); r.height()
            } ?: it.glyph?.let { g -> drawIcon(c, g, r.left + 30, r.centerY(), 9f, if (selected) th.c("accent") else col); 30f } ?: 0f
            if (blades) {
                (it.stripe ?: it.colorKey?.let { k -> th.c(k) })?.let { sc ->
                    if (th.isRoom) { G.rect(c, RectF(r.left + 5, r.top + 8, r.left + 9, r.bottom - 8), sc, 2f); return@let }
                    val k = SkinMath.skewFor(r.height())   // same lean as the row, 8 px wide along its left edge
                    Skin.parallelogram(c, RectF(r.left - k / 2, r.top, r.left + k / 2 + 8, r.bottom), sc, k)
                }
                if (selected) Skin.text(c, it.label, r.left + 18 + iconW, r.top + 9, 26f, col, maxW = r.width() / 2 - iconW)
                else G.text(c, it.label, r.left + 18 + iconW, r.top + 10, 24f, col, maxW = r.width() / 2 - iconW, theme = th)
            } else G.text(c, it.label, r.left + 14 + iconW, r.top + 8, 24f, col, maxW = r.width() / 2 - iconW, theme = th)
            var x = r.right - 14
            it.swatch?.let { sw ->
                val sr = RectF(x - 26, r.centerY() - 10, x, r.centerY() + 10)
                G.rect(c, sr, sw(), 4f); G.outline(c, sr, th.c("text"), 1f, 4f)
                x = sr.left - 10
            }
            it.value?.let { v ->
                var s = v()
                if (it.change != null && selected) s = "<  $s  >"
                G.text(c, s, x, r.top + if (Skin.blades) 11 else 9, 22f, if (selected) th.c("accent") else th.c("text_dim"), align = 'r',
                    maxW = r.width() / 2 - 20, theme = th)
            }
        }
        G.scrollbar(c, th, RectF(lw - 20, top, lw - 15, top + visible * rowH - 6), offset, visible, items.size)
        current()?.help?.takeIf { it.isNotEmpty() }?.let { G.text(c, it, x0 + 20, h - 36 - helpH + 4, 20f, th.c("text_dim"), maxW = lw - x0 - 40, theme = th) }
    }

    override fun drawTop(c: Canvas, w: Float, h: Float) {
        G.topBar(c, app, th, title, w)
        current()?.takeIf { !it.header }?.let {
            // 3.3: the highlighted row's icon large, its label, its current value and its help
            var y = h / 2 - 60
            val g = it.glyph
            val sys = it.icon
            if (g != null || sys != null) {
                y = h / 2 - 20
                if (sys != null) SystemIcons.draw(c, sys.id, sys.color, RectF(w / 2 - 44, y - 150, w / 2 + 44, y - 62))
                else drawIcon(c, g!!, w / 2, y - 100, 34f, th.c("accent"))
            }
            if (Skin.blades) Skin.text(c, it.label.uppercase(), w / 2, y, 46f, th.c("text"), align = 'c', maxW = w - 40)
            else G.text(c, it.label, w / 2, y + 4, 40f, th.c("text"), align = 'c', isBold = true, maxW = w - 40)
            y += 56
            it.value?.invoke()?.takeIf { v -> v.isNotEmpty() }?.let { v ->
                Skin.text(c, v, w / 2, y, 30f, th.c("accent"), align = 'c', maxW = w - 60); y += 44 }
            G.wrap(it.help, 22f, w - 60).take(4).forEachIndexed { i, line ->
                G.text(c, line, w / 2, y + i * 26, 22f, th.c("text_dim"), align = 'c')
            }
        }
    }
}

class Message(app: Ryzer, override val title: String, private val body: String, private val onClose: (() -> Unit)? = null,
              private val okLabel: String = "OK") : Screen(app) {
    private var offset = 0
    override fun handle(a: String) {
        when (a) {
            "a", "b", "start" -> { app.sounds.play("back"); app.pop(); if (a != "b") onClose?.invoke() }
            "down" -> offset++
            "up" -> offset = max(0, offset - 1)
        }
    }

    override fun draw(c: Canvas, w: Float, h: Float) {
        G.topBar(c, app, th, title, w)
        val box = RectF(20f, 56f, w - 20, h - 46)
        G.panel(c, box, th)
        val lines = G.wrap(body, 22f, box.width() - 28)
        val rows = ((box.height() - 20) / 24).toInt()
        offset = min(offset, max(0, lines.size - rows))
        lines.drop(offset).take(rows).forEachIndexed { i, l -> G.text(c, l, box.left + 14, box.top + 12 + i * 24, 22f, th.c("text")) }
    }

    override fun hints() = listOf("A" to okLabel)
}

class Confirm(app: Ryzer, private val question: String, private val yes: String = "Yes", private val no: String = "Cancel",
              private val onYes: () -> Unit) : Screen(app) {
    private var choice = 1
    override fun handle(a: String) {
        when (a) {
            "left", "right" -> { choice = 1 - choice; app.sounds.play("move") }
            "a" -> { app.sounds.play("select"); app.pop(); if (choice == 0) onYes() }
            "b" -> { app.sounds.play("back"); app.pop() }
        }
    }

    override fun draw(c: Canvas, w: Float, h: Float) {
        G.topBar(c, app, th, "Confirm", w)
        val box = RectF(40f, h / 2 - 90, w - 40, h / 2 + 90)
        G.panel(c, box, th)
        G.wrap(question, 24f, box.width() - 40).take(3).forEachIndexed { i, l ->
            G.text(c, l, w / 2, box.top + 24 + i * 28, 24f, th.c("text"), align = 'c')
        }
        listOf(yes, no).forEachIndexed { i, label ->
            val cx = w / 2 + if (i == 0) -90 else 90
            val r = RectF(cx - 75, box.bottom - 58, cx + 75, box.bottom - 18)
            G.panel(c, r, th, choice == i)
            app.hit(r) { choice = i; handle("a") }
            G.text(c, label, r.centerX(), r.top + 10, 24f, th.c("text"), align = 'c')
        }
    }

    override fun hints() = listOf("B" to "Cancel", "A" to "Choose")
}

/** On-screen keyboard for search and naming themes. Touch or gamepad. */
class Keyboard(app: Ryzer, override val title: String, initial: String = "", private val maxLen: Int = 32,
               private val onDone: (String) -> Unit) : Screen(app) {
    private val rowsBase = listOf("1234567890", "QWERTYUIOP", "ASDFGHJKL-", "ZXCVBNM.'&")
    private var value = initial
    private var row = 1
    private var col = 0
    private var lower = true

    private fun rows(): List<List<String>> =
        rowsBase.mapIndexed { i, r -> (if (lower && i > 0) r.lowercase() else r).map { it.toString() } } + listOf(listOf("SPACE", "DEL", "DONE"))

    private fun type(s: String) { if (value.length < maxLen) value += s }

    private fun press(key: String) {
        when (key) {
            "SPACE" -> type(" ")
            "DEL" -> value = value.dropLast(1)
            "DONE" -> { done(); return }
            else -> type(key)
        }
        app.sounds.play("select")
    }

    private fun done() { app.sounds.play("select"); app.pop(); onDone(value.trim()) }

    override fun handle(a: String) {
        val rs = rows()
        when (a) {
            "up", "down" -> { row = (row + (if (a == "down") 1 else -1) + rs.size) % rs.size; col = min(col, rs[row].size - 1); app.sounds.play("move") }
            "left", "right" -> { col = (col + (if (a == "right") 1 else -1) + rs[row].size) % rs[row].size; app.sounds.play("move") }
            "a" -> press(rs[row][col])
            "x" -> { value = value.dropLast(1); app.sounds.play("back") }
            "y" -> type(" ")
            "l" -> lower = !lower
            "start" -> done()
            "b" -> { app.sounds.play("back"); app.pop() }
        }
    }

    override fun draw(c: Canvas, w: Float, h: Float) {
        G.topBar(c, app, th, title, w)
        val field = RectF(20f, 54f, w - 20, 98f)
        G.panel(c, field, th, true)
        G.text(c, "${value}_", field.left + 14, field.top + 11, 28f, th.c("text"), maxW = field.width() - 28)
        val rs = rows()
        val gap = 6f
        val keyW = (w - 40 - 9 * gap) / 10
        var y = 112f
        rs.forEachIndexed { r, keys ->
            val widths = if (r == rs.size - 1) List(3) { (w - 40 - 2 * gap) / 3 } else List(keys.size) { keyW }
            var x = 20f
            keys.forEachIndexed { k, key ->
                val rect = RectF(x, y, x + widths[k], y + 46)
                val sel = r == row && k == col
                G.panel(c, rect, th, sel)
                app.hit(rect) { row = r; col = k; press(key) }
                G.text(c, key, rect.centerX(), rect.top + 13, 24f, if (sel) th.c("text") else th.c("text_dim"), align = 'c')
                x += widths[k] + gap
            }
            y += 46 + gap
        }
    }

    override fun hints() = listOf("L" to "Shift", "X" to "Del", "START" to "Done", "A" to "Type")
}

/** [frozenAt] holds the animation at one moment (the screenshot workflow uses it). */
class BootScreen(app: Ryzer, private val next: Screen, private val frozenAt: Float? = null) : Screen(app) {
    private var t = frozenAt ?: 0f
    private val strike = app.cfg.bootStyle == "strike"
    private val duration = if (strike) StrikeBoot.duration else BootTimeline.duration(app.cfg.bootStyle)
    init { app.sounds.play("boot") }

    override fun handle(a: String) { if (frozenAt == null) finish() else app.pop() }
    private fun finish() { if (app.current === this) app.replace(next) }
    override fun update(dt: Float) { if (frozenAt != null) return; t += dt; if (t >= duration) finish() }
    override fun hints() = emptyList<Pair<String, String>>()

    override fun draw(c: Canvas, w: Float, h: Float) {
        val p = min(1f, t / (duration * 0.85f))
        val cx = w / 2; val cy = h / 2 - 20
        if (app.cfg.bootMessage.isNotBlank() && p > 0.5f)
            G.text(c, app.cfg.bootMessage, cx, h - 60, 24f, withAlpha(th.c("accent"), min(1f, (p - 0.5f) * 3)), align = 'c', maxW = w - 40)
        if (app.cfg.bootStyle in StyleBoots.IDS) return StyleBoots.draw(c, app, app.cfg.bootStyle, t, w, h)
        when (app.cfg.bootStyle) {
            "strike" -> return drawStrike(c, w, h, cx, cy)
            "minimal" -> {   // a quiet fade-in
                val a = min(1f, p * 1.5f)
                c.saveLayerAlpha(0f, 0f, w, h, (a * 255).toInt())
                G.emblem(c, th, cx, cy, 46f)
                G.text(c, "RYZER OS", cx, cy + 62, 46f, th.c("text"), align = 'c', isBold = true)
                c.restore()
                return
            }
            "glitch" -> {   // RGB-split title with jittering slices and scanlines
                val jitter = if (p < 0.8f) ((t * 37).toInt() % 7 - 3).toFloat() * 2 else 0f
                G.emblem(c, th, cx + jitter, cy, 46f)
                G.text(c, "RYZER OS", cx - 3 + jitter, cy + 62, 54f, withAlpha(0xFFFF0040.toInt(), 0.7f), align = 'c', isBold = true)
                G.text(c, "RYZER OS", cx + 3 - jitter, cy + 62, 54f, withAlpha(0xFF00E5FF.toInt(), 0.7f), align = 'c', isBold = true)
                G.text(c, "RYZER OS", cx, cy + 62, 54f, th.c("text"), align = 'c', isBold = true)
                var y = 0f
                while (y < h) { G.line(c, 0f, y, w, y, 0x22000000, 1f); y += 3 }
                if (p < 0.8f) {
                    val sy = (t * 211 % h)
                    G.rect(c, RectF(0f, sy, w, sy + 6), withAlpha(th.c("accent"), 0.25f))
                }
                if (p > 0.6f) G.text(c, "v${BuildInfo.version}  |  ${BuildInfo.device}", cx, cy + 128, 22f, th.c("text_dim"), align = 'c', maxW = w - 40)
                return
            }
        }
        for (i in 0 until 3) {
            val q = p * 1.4f - i * 0.18f
            if (q in 0f..1f) G.ring(c, cx, cy, 40 + q * 200, mix(th.c("bg_bottom"), th.c("accent"), 1 - q), 3f)
        }
        G.emblem(c, th, cx, cy, 46 * (0.6f + 0.4f * min(1f, p * 2)))
        if (p > 0.35f) {
            val reveal = min(1f, (p - 0.35f) / 0.35f)
            c.save()
            val tw = G.measure("RYZER OS", 54f, true)
            c.clipRect(cx - tw / 2, 0f, cx - tw / 2 + tw * reveal, h)
            G.text(c, "RYZER OS", cx, cy + 62, 54f, th.c("text"), align = 'c', isBold = true)
            c.restore()
            G.line(c, cx - tw / 2, cy + 108, cx - tw / 2 + tw * reveal, cy + 108, th.c("accent"), 3f)
        }
        if (p > 0.7f) G.text(c, "v${BuildInfo.version}  |  ${BuildInfo.device}", cx, cy + 128, 22f, th.c("text_dim"), align = 'c', maxW = w - 40)
    }

    private fun ease(x: Float) = 1 - (1 - x) * (1 - x) * (1 - x)

    /** "Strike": blades slash in, the mark lands with a glow, RYZER OS cuts in, blades leave. */
    private fun drawStrike(c: Canvas, w: Float, h: Float, cx: Float, cy: Float) {
        val inP = StrikeBoot.bladesIn(t); val outP = StrikeBoot.bladesOut(t)
        for (i in 0 until 5) {
            val local = ease(((inP * 1.6f) - i * 0.15f).coerceIn(0f, 1f))
            if (local <= 0f) continue
            val bw = 46f + (i % 2) * 30
            val fx = w * 0.06f + i * w * 0.2f
            val x = -w * 0.6f + (fx + w * 0.6f) * local + ease(outP) * (w + 400)
            Skin.parallelogram(c, RectF(x - 200, -20f, x + bw, h + 20), withAlpha(th.c("accent"), 0.16f + 0.06f * (i % 3)), 200f)
        }
        val m = StrikeBoot.mark(t)
        if (m > 0f) {
            val sc = StrikeBoot.markScale(t)
            val r = RectF(cx - 44 * sc, cy - 56 * sc, cx + 44 * sc, cy + 56 * sc)
            Skin.glow(c, r, withAlpha(th.c("accent"), 0.7f * m), 30 * sc)
            Skin.parallelogram(c, r, withAlpha(th.c("accent"), m), 30 * sc)
            Skin.text(c, "R", cx - 4 * sc, cy - 46 * sc, 120 * sc, withAlpha(th.c("highlight_text"), m), align = 'c')
        }
        val tp = StrikeBoot.title(t)
        if (tp > 0f) {
            val ty = cy + 74
            val tw = Skin.measure("RYZER OS", 64f)
            c.save()
            c.clipRect(cx - tw / 2 - 10, 0f, cx - tw / 2 + (tw + 20) * ease(tp), h)
            if (tp < 1f && (t * 30).toInt() % 2 == 0) {   // red/cyan split while it cuts in
                Skin.text(c, "RYZER OS", cx - 4, ty, 64f, withAlpha(0xFFFF2A3D.toInt(), 0.8f), align = 'c')
                Skin.text(c, "RYZER OS", cx + 4, ty, 64f, withAlpha(0xFF00E5FF.toInt(), 0.8f), align = 'c')
            }
            Skin.text(c, "RYZER OS", cx, ty, 64f, th.c("text"), align = 'c')
            c.restore()
            Skin.parallelogram(c, RectF(cx - tw / 2, ty + 54, cx - tw / 2 + tw * ease(tp), ty + 60), th.c("accent"), 4f)
            if (tp >= 1f) G.text(c, "v${BuildInfo.version}  |  ${BuildInfo.device}", cx, ty + 72, 22f, th.c("text_dim"), align = 'c', maxW = w - 40)
        }
    }

    override fun drawTop(c: Canvas, w: Float, h: Float) {
        val p = min(1f, t / duration)
        if (strike) {
            Skin.text(c, (app.cfg.bootMessage.ifBlank { "Starting up" }).uppercase(), w / 2, h / 2 - 40, 32f, th.c("text"), align = 'c', maxW = w - 40)
            Skin.segments(c, w / 4, h / 2 + 10, w / 2, 14f, SkinMath.segmentsOn(t.toDouble(), duration.toDouble()), 16,
                th.c("accent"), withAlpha(th.c("text_dim"), 0.25f))
            G.text(c, "v${BuildInfo.version}  ·  ${BuildInfo.device}", w / 2, h / 2 + 40, 20f, th.c("text_dim"), align = 'c', maxW = w - 40)
            return
        }
        G.text(c, app.cfg.bootMessage.ifBlank { "Starting up" }, w / 2, h / 2 - 30, 30f, th.c("text_dim"), align = 'c', maxW = w - 40)
        val bar = RectF(w / 4, h / 2 + 10, w * 3 / 4, h / 2 + 18)
        G.rect(c, bar, th.c("panel"), 4f)
        G.rect(c, RectF(bar.left, bar.top, bar.left + bar.width() * p, bar.bottom), th.c("accent"), 4f)
    }
}

class PermissionScreen(app: Ryzer) : Screen(app) {
    override val title = "Welcome to Ryzer OS"
    override fun handle(a: String) {
        when (a) {
            "a" -> app.ctx.requestStorage()
            "b" -> app.pop()
        }
    }

    override fun onResume() { if (hasStorageAccess(app.ctx)) app.ctx.restart() }

    override fun draw(c: Canvas, w: Float, h: Float) {
        G.topBar(c, app, th, title, w)
        val box = RectF(20f, 60f, w - 20, h - 50)
        G.panel(c, box, th)
        G.emblem(c, th, box.left + 60, box.top + 70, 34f)
        val text = "Ryzer needs \"All files access\" to find the games on your storage and SD card, " +
            "and to keep your themes and settings in the RyzerOS folder.\n\n" +
            "Press A, then switch on \"Allow access to manage all files\" and come back."
        G.wrap(text, 22f, box.width() - 150).forEachIndexed { i, l -> G.text(c, l, box.left + 120, box.top + 24 + i * 26, 22f, th.c("text")) }
        val btn = RectF(w / 2 - 110, box.bottom - 64, w / 2 + 110, box.bottom - 20)
        G.panel(c, btn, th, true)
        app.hit(btn) { handle("a") }
        G.text(c, "Grant access", btn.centerX(), btn.top + 11, 26f, th.c("text"), align = 'c', isBold = true)
    }

    override fun hints() = listOf("B" to "Later", "A" to "Grant")
}

object BuildInfo {
    val version: String get() = runCatching {
        val ctx = currentContext ?: return@runCatching "?"
        ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName ?: "?"
    }.getOrDefault("?")
    val device: String get() = "${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL}".trim()
    val chip: String get() = if (android.os.Build.VERSION.SDK_INT >= 31) "${android.os.Build.SOC_MANUFACTURER} ${android.os.Build.SOC_MODEL}" else android.os.Build.HARDWARE
    var currentContext: android.content.Context? = null
}
