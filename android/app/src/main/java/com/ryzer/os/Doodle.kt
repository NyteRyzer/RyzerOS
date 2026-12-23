package com.ryzer.os

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import java.io.File
import kotlin.math.min

/** Your doodle (3.4), kept in RyzerOS/notes/doodle.txt and shown on Classic Duo's top screen. */
object Doodle {
    const val ASPECT = 16f / 9f
    private const val SHEET = 1600f
    private var strokes: Strokes? = null
    private var home: File? = null
    private val path = Path()
    private var dirty = true
    private val pen = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND }

    private fun file(app: Ryzer) = File(app.home, "notes/doodle.txt")

    fun strokes(app: Ryzer): Strokes {
        strokes?.let { if (home == app.home) return it }
        home = app.home; dirty = true
        return Strokes.decode(runCatching { file(app).takeIf { it.isFile }?.readText() }.getOrNull().orEmpty()).also { strokes = it }
    }

    /** The drawing changed: redraw it, and with [save] write it to disk. */
    fun changed(app: Ryzer, save: Boolean) {
        dirty = true
        if (!save) return
        val text = strokes(app).encode()
        val f = file(app)
        app.runInBackground({ f.parentFile?.mkdirs(); f.writeText(text) }) { e -> if (e != null) app.notify("Couldn't save your doodle") }
    }

    fun draw(c: Canvas, app: Ryzer, r: RectF, color: Int) {
        val s = strokes(app)
        if (dirty) {   // one path for the whole drawing, on a 1600 x 900 sheet, rebuilt only when it changed
            dirty = false; path.reset()
            for (l in s.lines) {
                l.forEachIndexed { i, (x, y) -> if (i == 0) path.moveTo(x * SHEET, y * SHEET / ASPECT) else path.lineTo(x * SHEET, y * SHEET / ASPECT) }
                if (l.size == 1) path.rLineTo(1f, 1f)   // a dot
            }
        }
        pen.color = color; pen.strokeWidth = SHEET / 130
        c.save(); c.clipRect(r); c.translate(r.left, r.top); c.scale(r.width() / SHEET, r.width() / SHEET); c.drawPath(path, pen); c.restore()
    }
}

/** The pad itself: draw with a finger or stylus. */
class DoodleScreen(app: Ryzer) : Screen(app) {
    override val title = "Notes"
    private val pad = RectF()

    override fun onDrag(x: Float, y: Float, phase: Int): Boolean {
        if (phase == 0 && !pad.contains(x, y)) return false
        val s = Doodle.strokes(app)
        val px = (x - pad.left) / pad.width(); val py = (y - pad.top) / pad.height()
        val had = s.full
        if (phase == 0) s.begin(px, py) else s.add(px, py)
        if (s.full && (!had || phase == 0)) app.notify("Your pad is full. X undoes a line, Y clears it.")
        Doodle.changed(app, save = phase == 2)
        return true
    }

    override fun handle(a: String) {
        when (a) {
            "x" -> { Doodle.strokes(app).undo(); Doodle.changed(app, save = true); app.sounds.play("back") }
            "y" -> if (Doodle.strokes(app).lines.isNotEmpty()) app.push(Confirm(app, "Clear your doodle?", yes = "Clear") { Doodle.strokes(app).clear(); Doodle.changed(app, save = true) })
            "b" -> { app.sounds.play("back"); app.pop() }
        }
    }

    override fun draw(c: Canvas, w: Float, h: Float) {
        G.topBar(c, app, th, title, w)
        val pw = min(w - 32, (h - 104) * Doodle.ASPECT); val ph = pw / Doodle.ASPECT
        pad.set(w / 2 - pw / 2, 54 + (h - 104 - ph) / 2, w / 2 + pw / 2, 54 + (h - 104 - ph) / 2 + ph)
        frame(c, pad)
        if (Doodle.strokes(app).lines.isEmpty()) G.text(c, "Draw with your finger or a stylus.", w / 2, h / 2 - 14, 24f, th.c("text_dim"), align = 'c')
    }

    private fun frame(c: Canvas, r: RectF) { ClassicFrame.draw(c, r, th.c("panel"), th.c("panel_border"), 2f); Doodle.draw(c, app, r, th.c("text")) }

    override fun drawTop(c: Canvas, w: Float, h: Float) {
        val pw = min(w - 60, (h - 100) * Doodle.ASPECT); val ph = pw / Doodle.ASPECT
        G.topBar(c, app, th, "Your doodle", w)
        frame(c, RectF(w / 2 - pw / 2, 64f, w / 2 + pw / 2, 64 + ph))
    }

    override fun hints() = listOf("X" to "Undo", "Y" to "Clear", "B" to "Done")
}
