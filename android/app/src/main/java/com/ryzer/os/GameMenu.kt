package com.ryzer.os

import android.accessibilityservice.AccessibilityService
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.RectF
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.view.accessibility.AccessibilityEvent
import com.ryzer.os.room.BESIDE
import com.ryzer.os.room.ShelfInk
import java.util.concurrent.Executors
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/** The game that is running or paused. [inFront]: still on the screen; false once you are back in Ryzer. */
class Running(val game: Game, val emu: String?, val pkg: String?, val inFront: Boolean, val since: Long)

/** The menu that is the same in every game. */
object GameMenu {
    private val worker = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())
    private var linkedSince = -1L       // the start of the game in which RetroArch answered

    fun running(app: Ryzer): Running? {
        val st = app.state
        st.pendingKey?.let { k -> return Library.find(app.systems, k)?.let { Running(it, st.pendingEmu, st.pendingPkg, true, st.pendingStart) } }
        return app.suspendedGame()?.let { Running(it, st.suspendedEmu, st.suspendedPkg, false, st.suspendedAt) }
    }

    /** Opens it over the game, on the game's screen. */
    fun open(app: Ryzer, from: Context = app.ctx): Boolean {
        if (running(app)?.inFront != true) return false
        val i = Intent(from, GameMenuActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION)
        return runCatching { from.startActivity(i, if (DualPlay.gameDisplay >= 0) DualPlay.optionsFor(DualPlay.gameDisplay) else null) }
            .onFailure { Crash.log(from, RuntimeException("Couldn't open the menu", it)) }.isSuccess
    }

    /** Opens it in Ryzer, for a game you left with Home. */
    fun show(app: Ryzer) {
        val run = running(app) ?: return
        val home = app.stack.firstOrNull() as? ShelfHome
        app.goHome()
        app.push(if (home != null && !RoomHost.failed) ShelfGameMenu(app, run, home) else GameMenuScreen(app, run))
    }

    fun linked(run: Running) = linkedSince == run.since

    /** Asks RetroArch whether it takes commands. It only answers while it runs, so this is asked as early as possible. */
    fun probe(run: Running, yes: () -> Unit = {}) {
        if (!MenuRules.isRetro(run.emu, run.pkg)) return
        if (linked(run)) { yes(); return }
        worker.execute { if (RetroLink().alive()) main.post { linkedSince = run.since; yes() } }
    }

    fun command(name: String, then: () -> Unit) = worker.execute { RetroLink().send(name); main.post(then) }

    /** Only RetroArch can be asked to close. [done] gets whether it was. */
    fun askToClose(run: Running, done: (Boolean) -> Unit) {
        if (!MenuRules.isRetro(run.emu, run.pkg)) { done(false); return }
        worker.execute { val asked = RetroLink().quit(); main.post { done(asked) } }
    }
}

/** Where the menu is shown: over the game, or in Ryzer. */
interface MenuHost {
    fun refresh()
    /** Back to the game; [after] runs when the game is in front again. */
    fun resume(after: (() -> Unit)? = null)
    /** To the shelf; [after] runs when Ryzer is in front. */
    fun ryzer(after: ((Ryzer) -> Unit)? = null)
}

class GameMenuPanel(private val app: Ryzer, val run: Running, private val host: MenuHost) {
    private val audio = app.ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val rows = ArrayList<Pair<RectF, Int>>()
    private var edge = 0f
    private var note = ""
    private var busy = false
    private var page = ""
    private var pick = 0
    var linked = GameMenu.linked(run)
        set(v) { val id = items.getOrNull(sel); field = v; sel = items.indexOf(id).coerceAtLeast(0) }
    var sel = 0
    /** The item that wants a second press. */
    var asking: String? = null
        private set
    /** 0 closed .. 1 open. */
    var shown = 0f

    val others: List<Game> = app.state.recent.filter { it != run.game.key }.mapNotNull { Library.find(app.systems, it) }.take(6)
    private val notes = app.state.notes[run.game.key].orEmpty().trim()

    val items: List<String> get() = MenuRules.items(MenuFacts(run.emu, run.inFront, linked, MenuButtonService.current != null, Build.VERSION.SDK_INT,
        DualPlay.canSwap() && NowPlayingActivity.current != null, others.size, notes.isNotEmpty()))

    init { android.util.Log.i("RyzerRoom", "MENU ${if (run.inFront) "over" else "after"} ${run.game.key}"); GameMenu.probe(run) { if (!linked) { linked = true; host.refresh() } } }

    private fun label(id: String) = when (id) {
        "resume" -> "Resume"; "ryzer" -> if (run.inFront) "Back to Ryzer" else "To the shelf"; "switch" -> "Switch game"
        "save" -> "Save state"; "load" -> "Load state"; "fast" -> "Fast forward on / off"; "restart" -> "Restart game"
        "options" -> "Emulator options"; "shot" -> "Screenshot"; "swap" -> "Swap screens"
        "volume" -> "Volume"; "brightness" -> "Brightness"; "notes" -> "Notes"; else -> "Quit game"
    }

    private fun help(id: String?) = when (id) {
        "resume" -> "Go on where you left off."
        "ryzer" -> "The game stays paused; its case lies open on the shelf."
        "switch" -> "Starts another game. This one is closed: save first."
        "save" -> "Into RetroArch's current slot."; "load" -> "From RetroArch's current slot."
        "options" -> "Opens ${Launcher.label(app, run.emu)}'s own menu."
        "shot" -> "Of the game, without this menu."
        "volume", "brightness" -> "Left and right change it."
        "quit" -> "Save in the game first."
        else -> ""
    }

    private fun volume() = audio.getStreamVolume(AudioManager.STREAM_MUSIC) / max(1, audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC)).toFloat()
    private fun level(id: String): Float? = when (id) { "volume" -> volume(); "brightness" -> systemBrightness(app) / 255f; else -> null }

    private fun change(id: String?, d: Int) {
        when (id) {
            "volume" -> audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, if (d > 0) AudioManager.ADJUST_RAISE else AudioManager.ADJUST_LOWER, 0)
            "brightness" -> { if (!Settings.System.canWrite(app.ctx)) note = "Allow it for Ryzer OS on the page that opens, then try again."; setSystemBrightness(app, d) }
            else -> return
        }
        app.sounds.play("move")
    }

    fun handle(a: String) {
        if (busy) return
        when (page) {
            "switch" -> when (a) {
                "up", "down" -> { pick = (pick + (if (a == "up") -1 else 1) + others.size) % others.size; app.sounds.play("move") }
                "a" -> { val g = others[pick]; go { host.ryzer { it.launch(g) } } }
                "b" -> back()
            }
            "notes" -> if (a == "a" || a == "b") back()
            else -> when (a) {
                "up", "down" -> { asking = null; note = ""; sel = (sel + (if (a == "up") -1 else 1) + items.size) % items.size; app.sounds.play("move") }
                "left", "right" -> change(items.getOrNull(sel), if (a == "right") 1 else -1)
                "a" -> items.getOrNull(sel)?.let { choose(it) }
                "b" -> if (asking != null) back() else go { host.resume() }
            }
        }
        host.refresh()
    }

    private fun back() { page = ""; asking = null; app.sounds.play("back") }
    private fun go(what: () -> Unit) { busy = true; app.sounds.play("select"); what() }

    private fun choose(id: String) {
        if (id in ASK && asking != id) { asking = id; app.sounds.play("move"); return }
        when (id) {
            "resume" -> go { host.resume() }
            "ryzer" -> go { host.ryzer() }
            "switch", "notes" -> { page = id; pick = 0; app.sounds.play("select") }
            "save" -> tell("SAVE_STATE"); "load" -> tell("LOAD_STATE"); "fast" -> tell("FAST_FORWARD"); "restart" -> tell("RESET")
            "options" -> if (linked) tell("MENU_TOGGLE") else go { host.resume { MenuButtonService.current?.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK) } }
            "shot" -> go { host.resume { if (Build.VERSION.SDK_INT >= 28) MenuButtonService.current?.performGlobalAction(AccessibilityService.GLOBAL_ACTION_TAKE_SCREENSHOT) } }
            "swap" -> go { host.resume { NowPlayingActivity.current?.let { DualPlay.swap(app, it) } } }
            "quit" -> go { GameMenu.askToClose(run) { asked -> host.ryzer { it.endSuspended(run, asked) } } }
        }
    }

    /** RetroArch reads it as soon as it goes on. */
    private fun tell(command: String) = go { GameMenu.command(command) { host.resume() } }

    fun tap(x: Float, y: Float) {
        if (busy) return
        val hit = rows.firstOrNull { it.first.contains(x, y) }
        when {
            hit == null -> if (x > edge || page.isNotEmpty()) handle("b")
            page == "switch" -> { pick = hit.second; handle("a") }
            page.isEmpty() -> {
                if (sel != hit.second) asking = null
                sel = hit.second; val id = items[sel]
                if (level(id) != null) { change(id, if (x > hit.first.centerX()) 1 else -1); host.refresh() } else handle("a")
            }
        }
    }

    fun draw(c: Canvas, w: Float, h: Float) {
        rows.clear()
        val ease = 1f - (1f - shown) * (1f - shown)
        val beside = w / h >= BESIDE
        val pw = if (beside) min(w * .46f, 430f) else w
        edge = pw
        G.rect(c, RectF(0f, 0f, w, h), withAlpha(BLACK, (if (run.inFront) .58f else .76f) * ease))
        c.save(); c.translate(-(1f - ease) * pw * .35f, 0f)
        G.rect(c, RectF(0f, 0f, pw, h), withAlpha(PAPER, .95f * ease))
        if (ease > .4f) {
            val accent = app.activeTheme.c("accent")
            G.rect(c, RectF(pw - 3f, 0f, pw, h), withAlpha(accent, ease))
            val top = head(c, pw, beside)
            when (page) { "switch" -> list(c, pw, top, h, accent, others.map { app.title(it) to it.system.short }, pick); "notes" -> text(c, notes, 22f, top + 6, pw - 44, h - 40)
                else -> main(c, pw, top, h, accent) }
            G.text(c, foot(), 22f, h - 27, 17f, DIM, maxW = pw - 44)
        }
        c.restore()
        if (beside && ease > .4f) game(c, pw, w, h)
    }

    private fun foot() = when { note.isNotEmpty() -> note; page == "switch" -> "A: start it   B: back"; page == "notes" -> "B: back"
        asking != null -> "Anything not saved is lost."; else -> help(items.getOrNull(sel)) }

    private fun head(c: Canvas, pw: Float, beside: Boolean): Float {
        val title = when (page) { "switch" -> "Switch game"; "notes" -> "Notes"; else -> if (beside) "Paused" else app.title(run.game) }
        Skin.text(c, title, 22f, 12f, 34f, INK, maxW = pw - if (beside) 44f else 140f)
        if (!beside) G.text(c, TimeText.clock(h24 = app.cfg.clock24), pw - 22, 20f, 22f, DIM, align = 'r')
        return 62f
    }

    private fun main(c: Canvas, pw: Float, top: Float, h: Float, accent: Int) =
        list(c, pw, top, h, accent, items.map { (if (it == asking) "Press A again: ${label(it).lowercase()}" else label(it)) to "" }, sel)

    private fun list(c: Canvas, pw: Float, top: Float, h: Float, accent: Int, lines: List<Pair<String, String>>, on: Int) {
        val rh = min(40f, (h - top - 36f) / lines.size)
        lines.forEachIndexed { i, (l, right) ->
            val r = RectF(10f, top + i * rh, pw - 13, top + (i + 1) * rh - 2)
            val lit = i == on; val fill = if (page.isEmpty() && asking != null) app.activeTheme.c("bad") else accent
            if (lit) G.rect(c, r, fill, 6f)
            val ink = if (lit) ShelfInk.textOn(fill) else INK
            val size = min(23f, rh * .8f); val y = r.centerY() - size * .5f
            val value = if (page.isEmpty()) level(items[i]) else null
            G.text(c, l, r.left + 12, y, size, ink, isBold = lit, maxW = if (value != null) pw * .42f else r.width() - 24 - if (right.isEmpty()) 0f else 80f)
            if (right.isNotEmpty()) G.text(c, right, r.right - 12, y, size * .85f, if (lit) ink else DIM, align = 'r')
            if (value != null) {
                val bar = RectF(r.left + pw * .48f, r.centerY() - 3, r.right - 14, r.centerY() + 3)
                G.rect(c, bar, withAlpha(ink, .3f), 3f); G.rect(c, RectF(bar.left, bar.top, bar.left + bar.width() * value.coerceIn(0f, 1f), bar.bottom), ink, 3f)
            }
            rows += r to i
        }
    }

    private fun text(c: Canvas, s: String, x: Float, y: Float, w: Float, bottom: Float) {
        val n = ((bottom - y) / 26).toInt().coerceAtLeast(1)
        G.wrap(s, 21f, w).take(n).forEachIndexed { i, l -> G.text(c, l, x, y + i * 26, 21f, INK) }
    }

    /** Which game it is, beside the list. */
    private fun game(c: Canvas, left: Float, w: Float, h: Float) {
        val x = left + 34; val room = w - x - 24
        val (bat, charging) = app.battery()
        G.text(c, TimeText.clock(h24 = app.cfg.clock24) + if (bat >= 0) "   $bat%" + (if (charging) " +" else "") else "", w - 24, 18f, 22f, INK, align = 'r')
        val side = min(room, h * .42f); val box = RectF(x, h * .16f, x + side, h * .16f + side)
        val art = G.image(run.game.image())
        if (art != null) {
            val s = min(side / art.width, side / art.height); val aw = art.width * s; val ah = art.height * s
            c.drawBitmap(art, null, RectF(x, box.bottom - ah, x + aw, box.bottom), G.bitmapPaint)
        } else SystemIcons.draw(c, run.game.system.id, run.game.system.color, box)
        var y = box.bottom + 14
        G.wrap(app.title(run.game), 32f, room).take(2).forEach { Skin.text(c, it, x, y, 34f, INK, maxW = room); y += 34 }
        G.text(c, "${run.game.system.name}  ·  ${Launcher.label(app, run.emu)}", x, y + 6, 19f, SOFT, maxW = room)
        val now = if (run.inFront) (System.currentTimeMillis() - run.since) / 1000 else 0
        G.text(c, (if (run.inFront) "This time ${formatDuration(now)}  ·  " else "") + "Total ${formatDuration(app.state.playtime(run.game.key) + now)}", x, y + 32, 19f, SOFT, maxW = room)
    }

    private companion object {
        val ASK = setOf("quit", "load", "restart")
        const val BLACK = 0xFF000000.toInt(); const val PAPER = 0xFF1B1511.toInt()
        const val INK = 0xFFF6EADB.toInt(); const val DIM = 0xFFB3A08D.toInt(); const val SOFT = 0xFFE0D2C2.toInt()
    }
}

/** The menu over a game. Being in front of the emulator is what makes it pause; closing shows the game at once. */
class GameMenuActivity : Activity(), MenuHost {
    companion object { var current: GameMenuActivity? = null; private const val OPEN_MS = 170f; private const val CLOSE_MS = 120f }

    var panel: GameMenuPanel? = null
        private set
    private lateinit var view: View
    private val handler = Handler(Looper.getMainLooper())
    private val pressed = HashSet<Int>()
    private val began = SystemClock.uptimeMillis()
    private var closing = 0L
    private var black = false
    private var stick: String? = null
    private val tick = object : Runnable { override fun run() { view.invalidate(); handler.postDelayed(this, 1000) } }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val app = Ryzer.instance; val run = app?.let { GameMenu.running(it) }
        if (app == null || run == null || !run.inFront) { finish(); return }
        current = this
        val p = GameMenuPanel(app, run, this); panel = p
        view = object : View(this) {
            override fun onDraw(c: Canvas) {
                val now = SystemClock.uptimeMillis()
                p.shown = (if (closing > 0) 1f - (now - closing) / CLOSE_MS else (now - began) / OPEN_MS).coerceIn(0f, 1f)
                val s = height / app.logicalH; c.save(); c.scale(s, s)
                try { p.draw(c, width / s, app.logicalH) } catch (e: Throwable) { Crash.log(context, e) }
                c.restore()
                if (black) c.drawColor(withAlpha(0xFF000000.toInt(), 1f - p.shown))
                if (if (closing > 0) p.shown > 0f else p.shown < 1f) postInvalidateOnAnimation()
            }
            override fun onTouchEvent(e: MotionEvent): Boolean {
                if (e.actionMasked == MotionEvent.ACTION_UP && closing == 0L) { val s = height / app.logicalH; p.tap(e.x / s, e.y / s) }
                return true
            }
        }
        setContentView(view)
        if (Build.VERSION.SDK_INT >= 30) window.insetsController?.let {
            it.hide(WindowInsets.Type.systemBars()); it.systemBarsBehavior = WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        } else @Suppress("DEPRECATION") {
            window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
                View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or View.SYSTEM_UI_FLAG_LAYOUT_STABLE
        }
    }

    override fun onResume() { super.onResume(); if (panel != null) { handler.removeCallbacks(tick); handler.post(tick) } }
    override fun onPause() { super.onPause(); handler.removeCallbacks(tick) }
    /** Something else covers it (Ryzer, another app, the screen went off): next time you get the game itself. */
    override fun onStop() { super.onStop(); end() }
    override fun onDestroy() { super.onDestroy(); if (current === this) current = null }

    private fun end() { if (!isFinishing) { finish(); @Suppress("DEPRECATION") overridePendingTransition(0, 0) } }

    override fun refresh() { if (panel != null) view.invalidate() }

    override fun resume(after: (() -> Unit)?) = close(toBlack = false) {
        DualPlay.hold(1500)
        end()
        if (after != null) Handler(Looper.getMainLooper()).postDelayed({ runCatching(after).onFailure { Crash.log(applicationContext, it) } }, 450)
    }

    override fun ryzer(after: ((Ryzer) -> Unit)?) = close(toBlack = true) {
        Ryzer.instance?.onReturn = after
        runCatching { startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT or Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION)) }
            .onFailure { Crash.log(this, it) }
        handler.postDelayed({ end() }, 1200)       // stays, black, until Ryzer covers it (onStop)
    }

    private fun close(toBlack: Boolean, then: () -> Unit) {
        if (closing > 0) return
        closing = SystemClock.uptimeMillis(); black = toBlack; view.invalidate()
        handler.postDelayed(then, CLOSE_MS.toLong() + 16)
    }

    override fun dispatchKeyEvent(e: KeyEvent): Boolean {
        val p = panel ?: return super.dispatchKeyEvent(e)
        val a = Ryzer.instance?.ctx?.button(e.keyCode) ?: return super.dispatchKeyEvent(e)
        if (e.action == KeyEvent.ACTION_UP) { pressed.remove(e.keyCode); return true }
        if (e.repeatCount == 0) pressed.add(e.keyCode)
        // Buttons still held from the game (or from opening the menu) do nothing here
        if (closing > 0 || e.keyCode !in pressed || e.repeatCount > 0 && a !in MOVES) return true
        p.handle(a)
        return true
    }

    override fun dispatchGenericMotionEvent(e: MotionEvent): Boolean {
        val p = panel
        if (p == null || !e.isFromSource(InputDevice.SOURCE_JOYSTICK) || e.action != MotionEvent.ACTION_MOVE) return super.dispatchGenericMotionEvent(e)
        fun axis(stick: Int, hat: Int) = e.getAxisValue(stick).let { if (abs(it) > .5f) it else e.getAxisValue(hat) }
        val x = axis(MotionEvent.AXIS_X, MotionEvent.AXIS_HAT_X); val y = axis(MotionEvent.AXIS_Y, MotionEvent.AXIS_HAT_Y)
        val dir = if (y < -.5f) "up" else if (y > .5f) "down" else if (x < -.5f) "left" else if (x > .5f) "right" else null
        if (dir != stick) { stick = dir; handler.removeCallbacks(again); if (dir != null && closing == 0L) { p.handle(dir); handler.postDelayed(again, 380) } }
        return true
    }
    private val again = object : Runnable { override fun run() { val d = stick ?: return; if (closing == 0L && !isFinishing) { panel?.handle(d); handler.postDelayed(this, 110) } } }
    private val MOVES = setOf("up", "down", "left", "right")
}

/** The same menu in Ryzer itself, after Home was pressed in a game. */
open class GameMenuScreen(app: Ryzer, run: Running) : Screen(app), MenuHost {
    override val title = "Paused"
    private val began = SystemClock.uptimeMillis()
    val panel = GameMenuPanel(app, run, this)
    override fun hints() = emptyList<Pair<String, String>>()
    override fun handle(a: String) = panel.handle(a)
    override fun onTap(x: Float, y: Float, w: Float, h: Float) = panel.tap(x, y)
    override fun draw(c: Canvas, w: Float, h: Float) { panel.shown = ((SystemClock.uptimeMillis() - began) / 170f).coerceIn(0f, 1f); panel.draw(c, w, h) }
    override fun refresh() = app.ctx.redraw()
    override fun resume(after: (() -> Unit)?) { app.stack.remove(this); app.resumeSuspended() }
    override fun ryzer(after: ((Ryzer) -> Unit)?) { if (app.stack.remove(this)) app.current?.onResume(); after?.invoke(app); app.ctx.redraw() }
}

class ShelfGameMenu(app: Ryzer, run: Running, private val home: ShelfHome) : GameMenuScreen(app, run), RoomScreen {
    override fun roomState() = home.roomState()
    override val isNight get() = home.isNight
    override fun drawTop(c: Canvas, w: Float, h: Float) = home.drawTop(c, w, h)
    override fun update(dt: Float) = home.update(dt)
}

/** Black while a paused game comes back to the front. Goes away by itself, whatever happens. */
class ResumeCover(app: Ryzer) : Screen(app) {
    override val title = ""
    private val began = SystemClock.uptimeMillis()
    override fun hints() = emptyList<Pair<String, String>>()
    override fun draw(c: Canvas, w: Float, h: Float) = G.rect(c, RectF(0f, 0f, w, h), 0xFF000000.toInt())
    override fun update(dt: Float) { if (SystemClock.uptimeMillis() - began > 3000) gone() }
    override fun onResume() = gone()
    private fun gone() { if (app.stack.remove(this)) app.ctx.redraw() }
}

/**
 * Opens the menu when two buttons are held together in a game. It only looks for that pair: every button goes on to the
 * game, and it asks Android for no events and no window content.
 */
class MenuButtonService : AccessibilityService() {
    companion object { var current: MenuButtonService? = null; var seen = false }

    private val handler = Handler(Looper.getMainLooper())
    private val watch = ComboWatch(Combos.keys(""))
    private val due = Runnable { if (watch.due(SystemClock.uptimeMillis())) held() }

    override fun onServiceConnected() { current = this; Ryzer.instance?.ctx?.redraw() }
    override fun onUnbind(intent: Intent?): Boolean { current = null; handler.removeCallbacks(due); Ryzer.instance?.ctx?.redraw(); return super.onUnbind(intent) }
    override fun onDestroy() { if (current === this) current = null; super.onDestroy() }
    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}
    override fun onInterrupt() {}

    override fun onKeyEvent(event: KeyEvent): Boolean {
        runCatching {
            val app = Ryzer.instance ?: return false
            watch.combo = Combos.keys(app.cfg.menuCombo); watch.hold = app.cfg.menuHold.toLong()
            if (watch.key(event.keyCode, event.action == KeyEvent.ACTION_DOWN, SystemClock.uptimeMillis())) {
                handler.removeCallbacks(due); handler.postDelayed(due, watch.hold)
                GameMenu.running(app)?.let { if (it.inFront) GameMenu.probe(it) }      // answered by the time the menu opens
            }
        }
        return false
    }

    private fun held() {
        val app = Ryzer.instance ?: return
        seen = true
        if (app.current is MenuSetup && app.state.pendingKey == null) { app.sounds.play("fav"); app.notify("It works! Hold it like this in any game", 3f); app.ctx.redraw(); return }
        if (GameMenuActivity.current == null && GameMenu.open(app, this) && app.cfg.haptics) app.ctx.buzz()
    }
}

/** Settings > Ryzer menu in games. */
class MenuSetup(app: Ryzer) : Menu(app, "Ryzer menu in games", items(app)) {
    companion object {
        private val HOLDS = listOf(300, 500, 800, 1200)

        private fun page(app: Ryzer, action: String, data: Uri? = null, orElse: String) {
            runCatching { app.ctx.startActivity(Intent(action, data).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.onFailure { app.notify(orElse, 4f) }
        }

        private fun items(app: Ryzer): List<Item> {
            val cfg = app.cfg
            fun <T> next(l: List<T>, now: T, d: Int) = l[(l.indexOf(now).coerceAtLeast(0) + d + l.size) % l.size]
            return listOfNotNull(
                Item("Menu button", "Opens the menu when you hold two buttons in a game. Switch on 'Ryzer menu button' on the page that opens. It only looks for those two buttons and can't read the screen.",
                    value = { if (MenuButtonService.current != null) if (MenuButtonService.seen) "On, works" else "On" else "Off" },
                    select = { page(app, Settings.ACTION_ACCESSIBILITY_SETTINGS, orElse = "Open Android Settings > Accessibility > Ryzer menu button") }),
                Item("Buttons", "Hold them together. Try it here once the menu button is on.", value = { Combos.label(cfg.menuCombo) },
                    change = { d -> cfg.menuCombo = next(Combos.names, cfg.menuCombo, d); cfg.save() }),
                Item("Hold for", "Longer if it opens by accident.", value = { "%.1f s".format(cfg.menuHold / 1000f) }, change = { d -> cfg.menuHold = next(HOLDS, cfg.menuHold, d); cfg.save() }),
                if (Build.VERSION.SDK_INT >= 33) Item("The switch is greyed out?", "Android blocks it for apps that didn't come from a store, until you allow it.", select = {
                    app.push(Message(app, "Allow the menu button", "1. Try the switch once in Accessibility, so that Android shows its 'Restricted setting' message.\n" +
                        "2. Open Ryzer OS's App info (OK opens it).\n3. Tap the three dots at the top right, then 'Allow restricted settings'.\n4. Go back and switch on 'Ryzer menu button'.",
                        onClose = { page(app, Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${app.ctx.packageName}"), "Open Android Settings > Apps > Ryzer OS") })) }) else null,
                Item("Home opens the menu", "When Ryzer is your home app: Home in a game opens the menu, Home again goes to the shelf.",
                    value = { if (cfg.homeMenu) "On" else "Off" }, change = { cfg.homeMenu = !cfg.homeMenu; cfg.save() }),
                Item("Save states in RetroArch", select = { app.push(Message(app, "Save states in RetroArch", "RetroArch can take commands from this menu: save state, load state, fast forward, restart and a clean quit.\n\n" +
                    "In RetroArch: Settings > Network > Network Commands: On (port 55355). Then Main Menu > Configuration File > Save Current Configuration.\n\nThe items appear once RetroArch answers. " +
                    "Other emulators don't offer this; 'Emulator options' opens their own menu instead.")) }),
            )
        }
    }
}
