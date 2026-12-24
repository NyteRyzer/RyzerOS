package com.ryzer.os

import android.view.SurfaceHolder
import android.view.SurfaceView
import android.view.View
import com.ryzer.os.room.*

/**
 * The 3D picture under Ryzer's own drawing. The activity's screen is number 0, the second one number 1.
 * Everything here runs on the app's main thread; the drawing has its own.
 */
class RoomHost(private val act: MainActivity) {
    companion object {
        /** 3D doesn't work here. Remembered until Ryzer is started afresh. */
        var failed = false
        val WALL_NIGHT = 0xFF26150C.toInt()
    }

    private val views = HashMap<Int, SurfaceView>()
    private val live = HashMap<Int, SurfaceHolder>()
    private val drawn = BooleanArray(2)
    private var thread: RoomThread? = null
    private var room: ShelfRoom? = null
    private var pictures: ShelfArt? = null
    private var shown: RoomState? = null
    private val ui = android.os.Handler(android.os.Looper.getMainLooper())

    fun art(app: Ryzer) = pictures ?: ShelfArt(app).also { pictures = it }

    fun attach(id: Int, v: SurfaceView) {
        views[id] = v; v.visibility = if (shown == null) View.INVISIBLE else View.VISIBLE
        v.holder.addCallback(object : SurfaceHolder.Callback {
            override fun surfaceCreated(h: SurfaceHolder) {}
            override fun surfaceChanged(h: SurfaceHolder, f: Int, w: Int, hh: Int) { live[id] = h; thread?.attach(id, h) }
            override fun surfaceDestroyed(h: SurfaceHolder) {
                if (live[id] !== h) return   // a newer screen took its place already
                live.remove(id); thread?.detach(id); drawn[id] = false
            }
        })
    }

    /** Shows [state], or hides the 3D picture. Cheap when nothing changed. */
    fun show(app: Ryzer, state: RoomState?) {
        if (failed) return
        if (state != null) {
            if (thread == null) start(app)
            room?.mainOn = idOf(Role.MAIN, app)
            if (state !== shown) { room?.state = state; thread?.wake() }
        }
        if ((state == null) != (shown == null)) for (v in views.values) v.visibility = if (state == null) View.INVISIBLE else View.VISIBLE
        shown = state
    }

    private fun start(app: Ryzer) {
        val tier = startTier(app.cfg.quality3d, app.cfg.tier3d, app.batteryLow)
        art(app).quality(tier)
        val r = ShelfRoom(art(app), tier, app.cfg.quality3d == "auto",
            onSlower = { t -> ui.post { art(app).quality(t); thread?.quality(t); app.cfg.tier3d = t.name.lowercase(); app.cfg.save() } },
            onShown = { id -> ui.postDelayed({ if (id in live && !drawn[id]) { drawn[id] = true; act.redraw(); android.util.Log.i("RyzerRoom", "SHOWN $id") } }, 40) })   // by then it is really on the screen
        room = r
        val t = RoomThread(r, tier) { why -> ui.post { fail(app, why) } }
        thread = t; t.start()
        for ((id, h) in live) t.attach(id, h)
    }

    fun fail(app: Ryzer, why: String) {
        if (failed) return
        failed = true
        android.util.Log.e("RyzerRoom", "FAILED $why")
        Crash.log(act, IllegalStateException("The 3D shelf stopped: $why"))
        for (v in views.values) v.visibility = View.INVISIBLE
        quit()
        app.applyHomeLayout()
        app.notify("The 3D shelf can't run on this device, so Blades is on for now.", 5f)
    }

    /** Which screen a part of Ryzer is on. */
    private fun idOf(role: Role, app: Ryzer) = if (act.dualActive && (role == Role.MAIN) == app.cfg.swapScreens) 1 else 0

    /** Whether there is a 3D picture behind [role], so nothing else has to fill it. */
    fun ready(role: Role, app: Ryzer) = drawn[idOf(role, app)]

    fun pick(x: Float, y: Float) = room?.pick(x, y)
    fun pause(p: Boolean) { thread?.pause(p) }
    /** The quality was changed in Settings: start again with it. */
    fun restart() { val s = shown; stop(); if (s != null) act.redraw() }

    private fun stop() { thread?.quit(); thread = null; room = null; shown = null; drawn.fill(false) }

    fun quit() {
        stop()
        pictures?.quit(); pictures = null
    }

    /** The 3D picture of screen [id] as it is now, or null. */
    fun copy(id: Int): android.graphics.Bitmap? {
        val v = views[id] ?: return null
        if (android.os.Build.VERSION.SDK_INT < 24 || shown == null || !drawn[id] || v.width <= 0) return null
        val b = android.graphics.Bitmap.createBitmap(v.width, v.height, android.graphics.Bitmap.Config.ARGB_8888)
        val done = java.util.concurrent.CountDownLatch(1); var ok = false
        val t = android.os.HandlerThread("room-copy").apply { start() }
        runCatching { android.view.PixelCopy.request(v, b, { r -> ok = r == android.view.PixelCopy.SUCCESS; done.countDown() }, android.os.Handler(t.looper)); done.await(1, java.util.concurrent.TimeUnit.SECONDS) }
        t.quitSafely()
        return if (ok) b else null
    }
}
