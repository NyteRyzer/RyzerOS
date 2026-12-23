package com.ryzer.os.demo

import android.app.Activity
import android.app.Presentation
import android.graphics.Bitmap
import android.graphics.Color
import android.hardware.display.DisplayManager
import android.os.Build
import android.os.Bundle
import android.view.*
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import com.ryzer.os.room.*
import kotlin.math.roundToInt
import kotlin.math.sin

/** Runs the 90-second speed test on every screen the device has, then shows the numbers. */
class DemoActivity : Activity(), RoomSource {
    private val run = DemoRun()
    private val shelf = ShelfScene(DemoLibrary.shelves)
    private var room: RoomThread? = null
    private var second: Presentation? = null
    private lateinit var line: TextView
    private lateinit var report: TextView
    private lateinit var frame: FrameLayout

    // Used on the drawing thread only
    private var step: Step? = null
    private var tier = Tier.HIGH
    private var night = 0f
    private var time = 0f
    private var shown = ""
    @Volatile private var again = true
    @Volatile private var finished = false
    @Volatile private var hasSecond = false
    @Volatile private var failed = false
    private var drawnOn = emptySet<Int>()
    private val smoothing = LinkedHashMap<Tier, Int>()
    private val oak by lazy { Surfaces.wood(512, false) }
    private val walnut by lazy { Surfaces.wood(512, true) }
    private val plaster by lazy { Surfaces.plaster(512) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        line = label(15f).apply { setBackgroundColor(0xB3000000.toInt()) }
        report = label(20f).apply { setBackgroundColor(0xFF17130F.toInt()); gravity = Gravity.CENTER; visibility = View.GONE; setOnClickListener { restart() } }
        frame = FrameLayout(this)
        setContentView(frame)
    }

    private fun label(size: Float) = TextView(this).apply {
        textSize = size; setTextColor(Color.WHITE); val p = (resources.displayMetrics.density * 10).toInt(); setPadding(p * 2, p, p * 2, p)
    }

    private fun picture(id: Int, on: android.content.Context) = SurfaceView(on).apply {
        holder.addCallback(object : SurfaceHolder.Callback {
            override fun surfaceCreated(h: SurfaceHolder) {}
            override fun surfaceChanged(h: SurfaceHolder, f: Int, w: Int, hh: Int) { room?.attach(id, h) }
            override fun surfaceDestroyed(h: SurfaceHolder) { room?.detach(id) }
        })
    }

    private val screens = object : DisplayManager.DisplayListener {
        override fun onDisplayAdded(id: Int) = findSecond()
        override fun onDisplayRemoved(id: Int) = findSecond()
        override fun onDisplayChanged(id: Int) = findSecond()
    }

    /** Shows the close-up on another screen if there is one. */
    private fun findSecond() {
        val dm = getSystemService(DISPLAY_SERVICE) as DisplayManager
        @Suppress("DEPRECATION") val here = windowManager.defaultDisplay.displayId
        val other = dm.displays.firstOrNull { it.displayId != here && it.flags and Display.FLAG_PRIVATE == 0 && it.state != Display.STATE_OFF }
        if (other?.displayId == second?.display?.displayId) return
        second?.dismiss(); second = null
        if (other != null) runCatching {
            second = Presentation(this, other).apply {
                setContentView(picture(1, context)); window?.addFlags(WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE)
                setOnDismissListener { if (second === it) second = null }   // Android closes it when that screen changes size
                show()
            }
        }.onFailure { second = null }
    }

    override fun onResume() {
        super.onResume()
        hideBars()
        // Coming back always starts over: half-measured numbers would mislead
        failed = false; hasSecond = false; drawnOn = emptySet()
        room = RoomThread(this, Tier.HIGH) { why -> runOnUiThread { showFailure(why) } }.also { it.start() }
        frame.removeAllViews()
        frame.addView(picture(0, this))
        frame.addView(line, FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM)); frame.addView(report, FrameLayout.LayoutParams(-1, -1))
        restart()
        (getSystemService(DISPLAY_SERVICE) as DisplayManager).registerDisplayListener(screens, null)
        findSecond()
    }

    override fun onPause() {
        super.onPause()
        (getSystemService(DISPLAY_SERVICE) as DisplayManager).unregisterDisplayListener(screens)
        second?.dismiss(); second = null
        room?.quit(); room = null
        frame.removeAllViews()
    }

    private fun hideBars() {
        @Suppress("DEPRECATION")
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
            View.SYSTEM_UI_FLAG_LAYOUT_STABLE or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
        if (Build.VERSION.SDK_INT >= 28) window.attributes = window.attributes.apply { layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES }
    }

    private fun restart() { if (failed) return; report.visibility = View.GONE; line.visibility = View.VISIBLE; finished = false; again = true; room?.pause(false) }

    override fun onKeyDown(code: Int, e: KeyEvent): Boolean {
        if (code == KeyEvent.KEYCODE_BUTTON_B || code == KeyEvent.KEYCODE_BACK) { finish(); return true }
        if ((code == KeyEvent.KEYCODE_BUTTON_A || code == KeyEvent.KEYCODE_DPAD_CENTER || code == KeyEvent.KEYCODE_ENTER) && finished && e.repeatCount == 0) { restart(); return true }
        return super.onKeyDown(code, e)
    }

    // ----- drawing thread -----

    override fun frame(dtMs: Float): Boolean {
        if (finished) return false
        if (again) { again = false; android.util.Log.i("RyzerDemo", "START"); run.restart(); night = 0f; tier = Tier.HIGH; room?.quality(tier) }
        val s = run.tick(dtMs); step = s
        if (s.secondsLeft < 25) room?.let { smoothing[s.tier] = it.samples }
        if (s.done) { finished = true; room?.pause(true); runOnUiThread { showReport() }; return false }
        if (s.tier != tier) { tier = s.tier; room?.quality(tier); return false }
        val dt = (dtMs / 1000).coerceAtMost(.1f)
        time += dt
        night = (night + if (s.night) dt / 1.2f else -dt / 1.2f).coerceIn(0f, 1f)
        if (s.shelf != shelf.shelf || s.index != shelf.index) { shelf.select(s.shelf, s.index); shelf.open = 0f }
        shelf.open += (1 - shelf.open) * (1 - kotlin.math.exp(-12 * dt))
        shelf.camera.aim(shelf.aimX(), shelf.aimY()); shelf.camera.step(dt)
        val text = "Speed test: ${s.tier.label}, ${s.secondsLeft} s left"
        if (text != shown) { shown = text; runOnUiThread { line.text = text } }
        return true
    }

    private val sizes = HashMap<Int, String>()

    override fun views(surface: Int, w: Int, h: Int): List<RoomView> {
        "$w x $h".let { if (sizes.put(surface, it) != it) android.util.Log.i("RyzerDemo", "SIZE screen $surface: $it") }
        fun close(x: Int, y: Int, w: Int, h: Int) = RoomView(heroScene(shelf.chosen!!, .5f + .35f * sin(time * .8f), w.toFloat() / h, night, time), x, y, w, h)
        fun row(x: Int, y: Int, w: Int, h: Int) = RoomView(shelf.build(w.toFloat() / h, night, time), x, y, w, h)
        return when {
            surface == 1 -> listOf(close(0, 0, w, h))
            !hasSecond && h > w * 1.2f -> listOf(close(0, 0, w, h / 2), row(0, h / 2, w, h - h / 2))   // one tall screen stands in for two
            else -> listOf(row(0, 0, w, h))
        }
    }

    /** A screen came or went: numbers from different set-ups must not be mixed, so the test starts over. */
    override fun screens(ids: Set<Int>) {
        hasSecond = 1 in ids
        if (drawnOn.isNotEmpty() && ids != drawnOn) again = true
        drawnOn = ids
    }

    override fun make(key: String): Bitmap? {
        val name = key.substringAfter(':')
        if (':' !in key) {
            val px = when (key) { "oak" -> oak; "walnut" -> walnut; else -> plaster }
            return Bitmap.createBitmap(px, 512, 512, Bitmap.Config.ARGB_8888)
        }
        if (key.startsWith("spine:")) return Posters.spine(name, 64, 512)
        val c = DemoLibrary.shelves.flatMap { it.items }.first { it.name == name }.spec
        val k = 512 / maxOf(c.w, c.h)
        return Posters.front(name, (c.w * k).toInt(), (c.h * k).toInt())
    }

    // ----- results -----

    private fun showReport() {
        @Suppress("DEPRECATION") val hz = windowManager.defaultDisplay.refreshRate.roundToInt()
        val lines = run.results.entries.joinToString("\n") { (t, s) -> reportLine(t, s, hz) }
        val screens = if (hasSecond) "2 screens" else "1 screen"
        show("$lines\n\n${Build.MANUFACTURER} ${Build.MODEL}, $screens\n${room?.chip}, Android ${Build.VERSION.RELEASE}\nSmoothing: ${smoothing.values.joinToString(", ") { if (it > 1) "${it}x" else "off" }}\n\nPlease send a photo of this screen.\n\nA or tap: run again     B: close")
        android.util.Log.i("RyzerDemo", "RESULT " + lines.replace('\n', '|'))
    }

    private fun showFailure(why: String) {
        failed = true
        android.util.Log.e("RyzerDemo", "FAILED $why")
        show(if (why == RoomThread.NEEDS_ES3) "This device can't show the 3D shelf ($why).\n\nB: close"
        else "The 3D shelf stopped on this device.\n\n${Build.MANUFACTURER} ${Build.MODEL}\n$why\n\nPlease send a photo of this screen.\n\nB: close")
    }

    private fun show(text: String) { line.visibility = View.GONE; report.text = text; report.visibility = View.VISIBLE }
}
