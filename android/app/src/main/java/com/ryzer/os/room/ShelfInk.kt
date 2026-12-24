package com.ryzer.os.room

import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/** Colours of the flat words and marks over the room: dark on the day wall, light on the night one. */
object ShelfInk {
    const val DAY_WALL = 0xFFE6E1D8.toInt()
    const val NIGHT_WALL = 0xFF3A2114.toInt()

    fun wall(night: Float) = if (night > .5f) NIGHT_WALL else DAY_WALL
    fun text(night: Float) = textOn(wall(night))
    fun dim(night: Float) = dimOn(wall(night))
    private const val LIGHT = 0xFFF6EADB.toInt()
    private const val DARK = 0xFF241D18.toInt()
    /** The same on any wall, see [Decor.lit]. */
    fun textOn(wall: Int): Int {
        val best = listOf(LIGHT, DARK).maxByOrNull { contrast(it, wall) }!!
        return if (contrast(best, wall) >= 4.5f) best else if (contrast(-1, wall) > contrast(BLACK, wall)) -1 else BLACK
    }
    fun dimOn(wall: Int) = (if (onDark(wall)) 0xFFCDB9A4.toInt() else 0xFF6B5D50.toInt()).let { if (contrast(it, wall) >= 4f) it else textOn(wall) }
    private const val BLACK = 0xFF000000.toInt()
    private fun onDark(wall: Int) = contrast(textOn(wall), -1) < contrast(textOn(wall), BLACK)
    /** The dark bar behind the tabs and the button hints. */
    fun bar(night: Float) = if (night > .5f) 0xFF140C07.toInt() else 0xFF2A221D.toInt()

    private fun light(c: Int): Double {
        fun ch(s: Int): Double { val v = ((c shr s) and 255) / 255.0; return if (v <= .03928) v / 12.92 else ((v + .055) / 1.055).pow(2.4) }
        return .2126 * ch(16) + .7152 * ch(8) + .0722 * ch(0)
    }

    fun contrast(a: Int, b: Int): Float { val x = light(a); val y = light(b); return ((max(x, y) + .05) / (min(x, y) + .05)).toFloat() }

    /** The theme's accent, darkened by day or lightened by night until it stands out from the wall. */
    fun accent(theme: Int, night: Float) = accentOn(theme, wall(night))
    fun accentOn(theme: Int, wall: Int): Int {
        val to = if (onDark(wall)) 255 else 0
        for (i in 0..20) {
            fun ch(s: Int) = ((theme shr s) and 255).let { it + (to - it) * i / 20 } shl s
            val c = (0xFF shl 24) or ch(16) or ch(8) or ch(0)
            if (contrast(c, wall) >= 2f) return c
        }
        return textOn(wall)
    }

    /** Words on top of the accent. */
    fun onAccent(accent: Int) = if (contrast(-1, accent) >= 3f) -1 else 0xFF1A1512.toInt()
}
