package com.ryzer.os.room

import kotlin.math.floor

/** Wood and plaster made in code, so the app ships no pictures of them. Every one repeats without a seam. */
object Surfaces {
    private fun mix(x: Int, y: Int, seed: Int): Float {
        var h = x * 374761393 + y * 668265263 + seed * 1274126177
        h = (h xor (h ushr 13)) * 1274126177
        return ((h xor (h ushr 16)) and 0xFFFF) / 65535f
    }

    /** Smooth noise over 0..1 that repeats every [px] x [py] cells. */
    private fun noise(u: Float, v: Float, px: Int, py: Int, seed: Int): Float {
        val x = u * px; val y = v * py
        val fx = floor(x); val fy = floor(y)
        val i = fx.toInt(); val j = fy.toInt()
        val a = (x - fx).let { it * it * (3 - 2 * it) }; val b = (y - fy).let { it * it * (3 - 2 * it) }
        fun at(p: Int, q: Int) = mix(Math.floorMod(p, px), Math.floorMod(q, py), seed)
        val top = at(i, j) + (at(i + 1, j) - at(i, j)) * a
        val low = at(i, j + 1) + (at(i + 1, j + 1) - at(i, j + 1)) * a
        return top + (low - top) * b
    }

    private fun blend(a: Int, b: Int, k: Float): Int {
        val t = k.coerceIn(0f, 1f)
        fun ch(s: Int) = (((a shr s) and 255) + (((b shr s) and 255) - ((a shr s) and 255)) * t).toInt() shl s
        return (0xFF shl 24) or ch(16) or ch(8) or ch(0)
    }

    /** Long grain running left to right. */
    fun wood(size: Int, dark: Boolean) = if (dark) wood(size, 0x5E4532, 0x2A1C13) else wood(size, 0xCBAE88, 0x99754E)
    fun wood(size: Int, light: Int, deep: Int): IntArray {
        return IntArray(size * size) { p ->
            val u = (p % size) / size.toFloat(); val v0 = (p / size) / size.toFloat()
            val v = v0 + .035f * (noise(u, v0, 3, 4, 1) - .5f)                      // the grain wanders a little
            val broad = noise(u, v, 2, 14, 2); val fine = noise(u, v, 5, 70, 3); val pores = noise(u, v, 24, 128, 4)
            blend(light, deep, .1f + broad * .38f + fine * .3f + (if (pores > .72f) (pores - .72f) * .9f else 0f))
        }
    }

    fun plaster(size: Int, light: Int = 0xF0E8DA, deep: Int = 0xD8CDBB): IntArray = IntArray(size * size) { p ->
        val u = (p % size) / size.toFloat(); val v = (p / size) / size.toFloat()
        blend(light, deep, .15f + noise(u, v, 5, 5, 5) * .35f + noise(u, v, 22, 22, 6) * .22f + noise(u, v, 90, 90, 7) * .16f)
    }
}

/** background, shape, second colour (also the title) */
val PALETTES = arrayOf(
    intArrayOf(0xE4572E, 0xF3D9B1, 0x29335C), intArrayOf(0x1F5F5B, 0xF0C808, 0xFFF1D0), intArrayOf(0xF2EFE6, 0xD7263D, 0x1B1B1E),
    intArrayOf(0x26408B, 0xA6CFD5, 0xF2F3AE), intArrayOf(0x5B2333, 0xF7C59F, 0xEFEFD0), intArrayOf(0x0B6E4F, 0xFA9F42, 0xF8F4E3),
    intArrayOf(0xE9C46A, 0x264653, 0xC2452D), intArrayOf(0x2E2E3A, 0xBC5D2E, 0xF0DCC0), intArrayOf(0xC8553D, 0xFFD5C2, 0x2D3047),
    intArrayOf(0xDFE0DC, 0x33658A, 0xF26419),
)

data class PosterStyle(val layout: Int, val palette: Int)

/** The same name always gives the same poster. */
fun posterStyle(name: String): PosterStyle {
    var h = -2128831035
    for (c in name) h = (h xor c.code) * 16777619
    h = h xor (h ushr 15)
    return PosterStyle(Math.floorMod(h, 6), Math.floorMod(h / 6, PALETTES.size))
}

class PosterText(val lines: List<String>, val size: Float)

/** A title in capitals for a poster: a word on each line if there is room, otherwise fuller lines and smaller letters. [measure] (size, text). */
fun posterText(title: String, size: Float, room: Float, height: Float, measure: (Float, String) -> Float): PosterText {
    val words = title.uppercase().split(' '); var s = size
    while (true) {
        val widest = words.maxOf { measure(s, it) }
        if (widest > room) s *= room / widest * .999f
        if (words.size * s * .92f <= height) return PosterText(words, s)
        val full = ArrayList<String>()
        for (w in words) if (full.isNotEmpty() && measure(s, full.last() + " " + w) <= room) full[full.size - 1] += " $w" else full += w
        if (full.size * s * .92f <= height || s < 4f) return PosterText(full, s)
        s *= .94f
    }
}
