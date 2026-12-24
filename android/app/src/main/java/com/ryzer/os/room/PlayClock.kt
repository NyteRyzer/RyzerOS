package com.ryzer.os.room

/** Decides when a game is started, once at most, however its scene ends. Times are seconds since the scene began. */
class PlayClock(private val length: Float) {
    enum class Phase { RUNNING, STARTED, BACK, DONE }
    var phase = Phase.RUNNING; private set
    private var until = 0f
    /** The game was started, but nothing came to cover Ryzer. */
    var gaveUp = false; private set

    private fun begin(t: Float): Boolean { phase = Phase.STARTED; until = t + WAIT; return true }

    /** Returns true when the game has to be started now. */
    fun tick(t: Float): Boolean {
        if (phase == Phase.RUNNING) return if (t >= length) begin(t) else false
        if (phase != Phase.DONE && t >= until) { gaveUp = phase == Phase.STARTED; phase = Phase.DONE }
        return false
    }

    /** The same: true when the game has to be started now. */
    fun skip(t: Float): Boolean = phase == Phase.RUNNING && begin(t)

    private fun back(t: Float) { phase = Phase.BACK; until = t + t.coerceAtMost(length) / PlayTiming.BACK }
    /** Back to the shelf without starting. Returns false if the game was started already. */
    fun cancel(t: Float): Boolean { if (phase != Phase.RUNNING) return false; back(t); return true }
    /** Android wouldn't start the emulator. */
    fun refused(t: Float) { if (phase == Phase.STARTED) back(t) }
    /** Ryzer isn't in front any more. */
    fun left() { if (phase != Phase.STARTED) phase = Phase.DONE }
    /** The emulator is there, or was. */
    fun covered() { phase = Phase.DONE }

    private companion object { const val WAIT = 6f }      // seconds of black before giving up
}
