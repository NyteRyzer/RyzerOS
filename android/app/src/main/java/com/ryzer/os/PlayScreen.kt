package com.ryzer.os

import android.graphics.Canvas
import android.os.SystemClock
import android.util.Log
import com.ryzer.os.room.*

/**
 * A game being started from the 3D shelf: its case opens and it goes into its console. This screen's own clock starts
 * the emulator, so a slow or broken picture never holds up a game. [freeze] holds one moment, for pictures.
 */
class PlayScreen(app: Ryzer, private val home: ShelfHome, private val game: Game, freeze: Float? = null) : Screen(app), RoomScreen {
    override val title = "Play"
    override val needsRedraw get() = true
    override val isNight get() = home.isNight
    override fun hints() = emptyList<Pair<String, String>>()

    private val began = SystemClock.uptimeMillis()
    private var play = Playing(app.ctx.room.art(app).item(game), game.system.id, game.file.extension.lowercase(), app.cfg.launchScene == "short", began, freeze = freeze)
    private val clock = PlayClock(play.length)
    private val held = freeze != null
    private val now get() = (SystemClock.uptimeMillis() - began) / 1000f
    private var state: RoomState? = null
    private var stateOf: RoomState? = null
    private var snapped = false
    private var clicked = false
    private var failed: (() -> Unit)? = null

    init { if (!held) log("begin") }

    override fun roomState(): RoomState {
        val base = home.roomState()
        state?.let { if (stateOf === base && it.play === play) return it }
        stateOf = base
        return base.with(play = play).also { state = it }
    }

    override fun update(dt: Float) {
        if (held) return
        val t = now
        if (clock.phase == PlayClock.Phase.RUNNING) sounds(t)
        if (clock.tick(t)) start()
        if (clock.phase == PlayClock.Phase.DONE) leave()
    }

    private fun sounds(t: Float) {
        if (!snapped && t >= PlayTiming.SNAP) { snapped = true; app.sounds.play("case") }
        if (!clicked && !play.short && t >= PlayTiming.CLICK) {
            clicked = true
            app.sounds.play(when (Consoles.of(play.system, play.ext).way) { Way.LID, Way.TRAY -> "disc"; Way.COIN -> "coin"; else -> "insert" })
        }
    }

    override fun handle(a: String) {
        if (held) { if (a == "b") app.pop(); return }
        if (a in MOVES) return      // still held from choosing the game
        if (a == "b") { if (clock.cancel(now)) { log("back"); reverse(); app.sounds.play("back") } } else if (clock.skip(now)) start()
    }

    override fun onTap(x: Float, y: Float, w: Float, h: Float) { handle("a") }

    private var turn: Float? = null
    /** The case stays as it is while the scene runs; it turns to where the stick is afterwards. */
    override fun onTurn(x: Float) { turn = x }

    private fun reverse() { play = play.back(now, SystemClock.uptimeMillis()); app.ctx.redraw() }

    private fun start() {
        log("start ${game.key}")
        // Stays on the stack, black, until the emulator covers it: Home would flash up otherwise
        app.launchNow(game) { show ->
            log("refused"); failed = show
            if (clock.phase == PlayClock.Phase.STARTED) { clock.refused(now); reverse() } else leave()
        }
        // A skipped scene goes black at once
        if (play.backFrom == null && now < play.length) play = play.copy(freeze = play.length)
    }

    private fun leave() {
        if (clock.phase != PlayClock.Phase.STARTED) app.playOnceWith = null      // "Play with..." was for this start only
        clock.covered()
        if (!app.stack.remove(this)) return
        turn?.let { home.onTurn(it) }
        val show = failed ?: if (clock.gaveUp) app.neverCame(game) else null; failed = null
        if (show != null) show()
        app.ctx.redraw()
    }

    /** Ryzer went to the background: before the start that means no game, after it that it is there. */
    fun onPause() { if (!held && clock.phase != PlayClock.Phase.STARTED) { clock.left(); log("left"); leave() } }
    /** Ryzer is back in front. */
    fun onReturn() { if (!held) leave() }

    private companion object { val MOVES = setOf("up", "down", "left", "right") }

    private fun log(what: String) { Log.i("RyzerRoom", "PLAY $what") }

    override fun draw(c: Canvas, w: Float, h: Float) {}
    override fun drawTop(c: Canvas, w: Float, h: Float) {}
}
