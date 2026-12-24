package com.ryzer.os.room

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint as Ink
import android.graphics.Path
import android.graphics.Typeface

/** Covers for games that have none: six plain poster layouts in ten colour sets. */
object Posters {
    private val black: Typeface = Typeface.create("sans-serif-black", Typeface.NORMAL)

    private fun ink(rgb: Int) = Ink(Ink.ANTI_ALIAS_FLAG).apply { color = rgb or (0xFF shl 24) }

    fun front(name: String, w: Int, h: Int, words: Boolean = true): Bitmap {
        val st = posterStyle(name); val (a, b, c) = PALETTES[st.palette]
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.RGB_565); val g = Canvas(bmp)
        g.drawColor(a or (0xFF shl 24))
        val fw = w.toFloat(); val fh = h.toFloat(); val m = minOf(fw, fh)
        fun poly(p: Ink, vararg q: Float) = g.drawPath(Path().apply { moveTo(q[0] * fw, q[1] * fh); for (i in 2 until q.size step 2) lineTo(q[i] * fw, q[i + 1] * fh); close() }, p)
        val shape = ink(b); val second = ink(c)
        when (st.layout) {
            0 -> { g.drawCircle(fw * .5f, fh * .62f, m * .32f, shape); poly(second, 0f, 1f, 0f, .98f, .35f, .56f, .6f, .8f, .78f, .64f, 1f, .87f, 1f, 1f) }
            1 -> for (i in 0 until 6) g.drawCircle(fw, fh, m * (1.02f - i * .17f), if (i % 2 == 0) shape else second)
            2 -> { g.save(); g.translate(fw * .5f, fh * .64f); g.rotate(28f); m.let { g.drawRect(-it * .29f, -it * .29f, it * .29f, it * .29f, shape); g.rotate(26f); g.drawRect(-it * .16f, -it * .16f, it * .16f, it * .16f, second) }; g.restore() }
            3 -> for (i in 0 until 9) (.42f + i * .062f).let { y -> g.drawRect(0f, fh * y, fw * (.25f + (i * 37 % 70) / 100f), fh * (y + .042f), if (i % 2 == 0) second else shape) }
            4 -> { poly(shape, .5f, .36f, .84f, .93f, .16f, .93f); g.drawCircle(fw * .5f, fh * .72f, m * .11f, second) }
            else -> for (y in 0 until 4) for (x in 0 until 4) g.drawCircle(fw * (.17f + x * .22f), fh * .47f + y * fh * .14f, minOf(fw * .085f, fh * .062f), if ((x * y + x) % 3 == 0) second else shape)
        }
        if (!words) return bmp
        val t = ink(c).apply { typeface = black; letterSpacing = -.02f }
        val text = posterText(name, m * .155f, fw * .86f, fh * .36f) { size, line -> t.textSize = size; t.measureText(line) }
        t.textSize = text.size
        text.lines.forEachIndexed { i, line -> g.drawText(line, fw * .065f, fh * .045f + t.textSize * (.8f + i * .92f), t) }
        return bmp
    }

    /** Reads downwards, like most boxes; a band of the second colour sits at the top. */
    fun spine(name: String, w: Int, h: Int): Bitmap { val (a, b, c) = PALETTES[posterStyle(name).palette]; return spine(name, w, h, a, b, c) }

    fun spine(name: String, w: Int, h: Int, base: Int, band: Int, words: Int): Bitmap {
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.RGB_565); val g = Canvas(bmp)
        g.drawColor(base or (0xFF shl 24)); g.drawRect(0f, 0f, w.toFloat(), h * .07f, ink(band))
        val t = ink(words).apply { typeface = black; textSize = minOf(w * .62f, h * .075f) }
        val room = h * .84f; var line = name
        t.measureText(name).let { if (it > room) t.textSize *= (room / it).coerceAtLeast(.6f) }   // smaller than that can't be read
        if (t.measureText(line) > room) { while (line.length > 1 && t.measureText("$line...") > room) line = line.dropLast(1); line = line.trimEnd() + "..." }
        g.save(); g.translate(w / 2f, h * .105f); g.rotate(90f)
        g.drawText(line, 0f, t.textSize * .36f, t); g.restore()
        return bmp
    }
}
