package com.ryzer.os

import android.graphics.*
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import com.ryzer.os.room.Posters
import com.ryzer.os.room.ShelfInk
import kotlin.math.max
import kotlin.math.min

/** Prints the back of a box: title, pictures, what the game is about and its system. What isn't known leaves no gap. */
object BackArt {
    private const val GAP = .05f        // of the shorter side
    private val heavy: Typeface = Typeface.create("sans-serif-black", Typeface.NORMAL)

    private fun words(s: String, size: Float, width: Float, lines: Int, ink: Int, bold: Boolean, middle: Boolean = false): StaticLayout {
        val p = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { textSize = size; color = ink; if (bold) typeface = heavy }
        return StaticLayout.Builder.obtain(s, 0, s.length, p, width.toInt().coerceAtLeast(1)).setMaxLines(lines).setEllipsize(TextUtils.TruncateAt.END)
            .setAlignment(if (middle) Layout.Alignment.ALIGN_CENTER else Layout.Alignment.ALIGN_NORMAL).setIncludePad(false).setLineSpacing(0f, 1.06f).build()
    }

    private fun Canvas.put(t: StaticLayout, x: Float, y: Float) { save(); translate(x, y); t.draw(this); restore() }

    /** [pics]: at most two are shown. [known]: [base] is the cover's own colour. [band]: the system's. */
    fun draw(title: String, about: String, pics: List<Bitmap>, system: String, base: Int, known: Boolean, band: Int, w: Int, h: Int): Bitmap {
        val ink = ShelfInk.onAccent(base); val m = min(w, h).toFloat(); val g = m * GAP
        val bmp: Bitmap; val c: Canvas
        val foot = h - m * .12f
        if (about.isBlank() && pics.isEmpty()) {
            // A cover's colour is worth keeping; without one the back matches the poster on the front
            bmp = if (known) Bitmap.createBitmap(w, h, Bitmap.Config.RGB_565) else Posters.front(title, w, h, words = false); c = Canvas(bmp)
            if (known) { c.drawColor(base or (0xFF shl 24)); for (i in 0..2) c.drawCircle(w.toFloat(), h.toFloat(), m * (1.1f - i * .3f), Paint(Paint.ANTI_ALIAS_FLAG).apply { color = if (i % 2 == 0) 0x24FFFFFF else 0x30000000 }) }
            val t = words(title, m * .12f, w - g * 4, 2, -1, bold = true, middle = true); val y = (foot - t.height) / 2
            c.drawRect(0f, y - g, w.toFloat(), y + t.height + g, Paint().apply { color = 0xD9141210.toInt() }); c.put(t, g * 2, y)
        } else {
            bmp = Bitmap.createBitmap(w, h, Bitmap.Config.RGB_565); c = Canvas(bmp); c.drawColor(base or (0xFF shl 24))
            val head = words(title, m * .1f, w - g * 2, 2, ink, bold = true); c.put(head, g, g)
            val top = g + head.height + g; val room = foot - g - top; val text = about.replace(Regex("\\s+"), " ").trim()
            if (text.isEmpty()) photos(c, pics, RectF(g, top, w - g, top + room), stacked = h > w)
            else if (pics.isEmpty()) c.put(words(text, m * .068f, w - g * 2, 6, ink, false), g, top)
            else if (w > h * .95f) {      // a square or wide box: side by side
                photos(c, pics, RectF(g, top, w * .5f, top + room), stacked = pics.size > 1 && room > w * .4f)
                c.put(words(text, m * .062f, w * .5f - g * 2, 6, ink, false), w * .5f + g, top)
            } else {
                val one = words("A", m * .058f, w - g * 2, 1, ink, false).height * 1.06f; val n = backLines(room, g, one, m * .35f)
                val t = words(text, m * .058f, w - g * 2, n.coerceAtLeast(1), ink, false)
                if (n == 0) c.put(t, g, top) else photos(c, pics, RectF(g, top, w - g, top + room - t.height - g)).let { c.put(t, g, it + g) }
            }
        }
        c.drawRect(0f, foot, w.toFloat(), h.toFloat(), Paint().apply { color = band or (0xFF shl 24) })
        val s = words(system, m * .06f, w - g * 2, 1, ShelfInk.onAccent(band or (0xFF shl 24)), true); c.put(s, g, foot + (h - foot - s.height) / 2)
        return bmp
    }

    /** Puts one or two pictures into [r], whole, and returns where they end. */
    private fun photos(c: Canvas, pics: List<Bitmap>, r: RectF, stacked: Boolean = false): Float {
        val two = pics.take(2); val gap = r.width() * .04f; val n = two.size
        val cw = if (stacked) r.width() else (r.width() - gap * (n - 1)) / n; val ch = if (stacked) (r.height() - gap * (n - 1)) / n else r.height()
        var end = r.top
        two.forEachIndexed { i, b ->
            val k = min(cw / b.width, ch / b.height); val pw = b.width * k; val ph = b.height * k
            val x = r.left + (if (stacked) 0f else i * (cw + gap)) + (cw - pw) / 2; val y = r.top + if (stacked) i * (ch + gap) else 0f
            c.drawRect(x - 2, y - 2, x + pw + 2, y + ph + 2, Paint().apply { color = 0xFF141210.toInt() })
            c.drawBitmap(b, null, RectF(x, y, x + pw, y + ph), Paint(Paint.FILTER_BITMAP_FLAG)); end = max(end, y + ph)
        }
        return end
    }
}
