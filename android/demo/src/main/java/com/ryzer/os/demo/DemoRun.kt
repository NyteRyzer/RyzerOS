package com.ryzer.os.demo

import com.ryzer.os.room.*

class Step(val tier: Tier, val night: Boolean, val shelf: Int, val index: Int, val secondsLeft: Int, val done: Boolean)

/** The 90-second test: every quality for 30 s, by day and by night, up and down the shelves. */
class DemoRun {
    private var at = 0f
    private val stats = LinkedHashMap<Tier, FrameStats>()
    val results: Map<Tier, FrameStats> get() = stats

    fun restart() { at = 0f; stats.clear() }

    /** [dtMs] is how long the last frame took. */
    fun tick(dtMs: Float): Step {
        val n = (at / PART_MS).toInt()
        if (n >= ORDER.size) return Step(ORDER.last(), true, 0, 0, 0, true)
        val tier = ORDER[n]; val t = at - n * PART_MS
        val s = stats.getOrPut(tier) { FrameStats() }
        if (t >= SETTLE_MS) s.add(dtMs)
        // Setting a quality up can take one very long frame; it may not use up the settling time
        at += if (t < SETTLE_MS) dtMs.coerceAtMost(100f) else dtMs
        val shelves = DemoLibrary.shelves
        val stay = PART_MS / 2 / shelves.size
        val shelf = (t / stay).toInt() % shelves.size
        val index = ((t % stay) / PER_GAME_MS).toInt().coerceAtMost(shelves[shelf].items.size - 1)
        return Step(tier, t >= PART_MS / 2, shelf, index, ((PART_MS - t) / 1000).toInt() + 1, false)
    }

    private companion object {
        val ORDER = listOf(Tier.HIGH, Tier.MEDIUM, Tier.LOW)
        const val PART_MS = 30_000f
        const val SETTLE_MS = 1_000f
        const val PER_GAME_MS = 420f
    }
}
