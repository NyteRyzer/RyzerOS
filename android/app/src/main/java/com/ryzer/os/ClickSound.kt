package com.ryzer.os

import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.sin

/** The sounds of plastic, cartridges, lids and coins, made in code: -1..1 at [rate] samples a second. */
fun clickWave(kind: String, rate: Int): FloatArray {
    val seconds = when (kind) { "case" -> .11f; "insert" -> .2f; "disc" -> .62f; else -> .45f }
    val n = (seconds * rate).toInt(); val out = FloatArray(n)
    var seed = 12345; var low = 0f
    /** Hiss, duller the smaller [k] is. */
    fun hiss(k: Float): Float { seed = seed * 1103515245 + 12345; low += ((seed ushr 16 and 0x7FFF) / 16384f - 1 - low) * k; return low }
    fun ring(t: Float, hz: Float, fade: Float) = if (t < 0) 0f else (sin(2 * PI * hz * t) * exp(-t * fade)).toFloat()
    fun knock(t: Float, fade: Float, k: Float) = if (t < 0) 0f else hiss(k) * exp(-t * fade)
    for (i in 0 until n) {
        val t = i / rate.toFloat()
        val v = when (kind) {
            "case" -> knock(t, 160f, .7f) * .8f + ring(t, 1450f, 190f) * .3f + knock(t - .035f, 120f, .5f) * .7f + ring(t - .035f, 900f, 140f) * .3f
            "insert" -> knock(t, 90f, .35f) * .7f + ring(t, 170f, 38f) * .55f + knock(t - .045f, 140f, .8f) * .8f + ring(t - .045f, 320f, 60f) * .3f
            "disc" -> knock(t, 110f, .5f) * .9f + ring(t, 240f, 50f) * .4f + hiss(.12f) * .35f * min(1f, t * 4) + ring(t, 90f + 190f * t, 1f) * .06f * min(1f, t * 5)
            else -> ring(t, 2150f, 14f) * .35f + ring(t, 3420f, 20f) * .25f + knock(t, 200f, .9f) * .4f + ring(t - .13f, 2480f, 16f) * .3f + ring(t - .13f, 3900f, 24f) * .15f
        }
        val end = min(1f, (n - 1 - i) / (rate * .03f))
        out[i] = (v * min(1f, i / (rate * .001f)) * end).coerceIn(-1f, 1f)
    }
    return out
}

/** Full, short or off. [animation] is the older on/off setting, which an older Ryzer may have changed since. */
fun launchScene(saved: String?, animation: Boolean): String = when {
    !animation -> "off"
    saved == "short" -> "short"
    else -> "full"
}
