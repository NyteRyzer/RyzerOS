package com.ryzer.os.room

import kotlin.math.ceil
import kotlin.math.roundToInt

enum class Tier(val label: String, val shadow: Int, val samples: Int, val scale: Float, val textureMb: Int) {
    LOW("Low", 0, 0, .75f, 24), MEDIUM("Medium", 1024, 2, 1f, 48), HIGH("High", 2048, 4, 1f, 48)
}

/** What to start with. [setting] is what you chose, [remembered] where automatic ended last time: it tries one step better again. */
fun startTier(setting: String, remembered: String, batterySaver: Boolean): Tier {
    fun named(s: String) = Tier.entries.firstOrNull { it.name.equals(s, true) }
    return if (batterySaver) Tier.LOW else named(setting) ?: named(remembered)?.let { Tier.entries[(it.ordinal + 1).coerceAtMost(Tier.HIGH.ordinal)] } ?: Tier.HIGH
}

private fun median(v: List<Float>) = v.sorted()[v.size / 2]

/** Steps the quality down when a full second of frames is slow. It never steps back up while running. */
class QualityGovernor(start: Tier) {
    var tier = start; private set
    private val second = ArrayList<Float>()
    private var sum = 0f

    fun frame(ms: Float) {
        second.add(ms); sum += ms
        if (sum < 1000f) return
        if (median(second) > SLOW_MS && tier != Tier.LOW) tier = Tier.entries[tier.ordinal - 1]
        second.clear(); sum = 0f
    }

    private companion object { const val SLOW_MS = 34f }
}

/** Frame times of one run. */
class FrameStats {
    private val ms = ArrayList<Float>()
    fun add(ms: Float) { this.ms.add(ms) }
    val count get() = ms.size
    private fun fps(ms: Float) = (1000 / ms.coerceAtLeast(.1f)).roundToInt()
    /** Frames shown per second over the whole run. This is the number to judge by. */
    val averageFps get() = if (ms.isEmpty()) 0 else fps(ms.sum() / ms.size)
    /** What most frames manage; on a 60 Hz screen it can only be 60, 30, 20... */
    val medianFps get() = if (ms.isEmpty()) 0 else fps(median(ms))
    /** The speed that all but the slowest 5% of frames beat. */
    val slowFps get() = if (ms.isEmpty()) 0 else fps(ms.sorted()[(ceil(ms.size * .95).toInt()).coerceAtMost(ms.size - 1)])
}

fun reportLine(tier: Tier, s: FrameStats, screenHz: Int) = "${tier.label}: ${s.averageFps} fps average, ${s.medianFps} typical, slowest ${s.slowFps} (screen $screenHz Hz)"
