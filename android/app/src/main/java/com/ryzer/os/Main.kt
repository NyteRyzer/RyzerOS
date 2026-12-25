package com.ryzer.os

import android.Manifest
import android.app.Activity
import android.app.Presentation
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.graphics.Canvas
import android.graphics.RectF
import android.hardware.display.DisplayManager
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.view.Display
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.view.WindowManager
import java.io.File
import java.util.concurrent.Executors
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.sin

enum class Role { MAIN, TOP }

/** App-wide state and actions shared by every screen. */
class Ryzer(val ctx: MainActivity) {
    companion object {
        /** The running instance, so the Now Playing panel (its own activity) can reach it. */
        var instance: Ryzer? = null
    }

    val home: File = pickHome()
    val cfg = Config(File(home, "config.json"))
    val state = PlayState(File(home, "state.json"))
    var themes = Themes.loadAll(this)
    var theme: Theme = themes[cfg.theme] ?: themes.values.first()
    private var preview: Theme? = null
    val previewing get() = preview != null
    /** The theme chosen by the user (or being previewed), before live effects. */
    val baseTheme get() = preview ?: withMix(theme)
    private var mixedFrom: Theme? = null
    private var mixed: Theme? = null

    /** Mix-and-match (3.3): the theme with each part the user mixed in taken from another theme. */
    private fun withMix(t: Theme): Theme {
        if (cfg.themeMix.isEmpty()) return t
        if (mixedFrom === t) mixed?.let { return it }
        fun from(part: String) = themes[ThemeMix.source(part, cfg.themeMix, t.id, themes.keys)] ?: t
        val colors = t.colors.toMutableMap()
        from("colors").let { src -> for (k in Theme.COLOR_KEYS) colors[k] = src.c(k) }
        val style = t.style.toMutableMap()
        fun take(part: String, vararg keys: String) {
            val src = from(part)
            if (src === t) return
            for (k in keys) { val v = src.style[k]; if (v != null) style[k] = v else style.remove(k) }
        }
        take("background", "background")
        take("wallpaper", "wallpaper", "wallpaper_dim")
        take("sounds", "sounds")
        take("icons", "icon_shape")
        return Theme(t.id + "+mix", t.name, colors, style, t.builtin, t.author).also { mixedFrom = t; mixed = it }
    }
    private var frameTheme: Theme? = null
    /** The theme to draw with this frame: base theme plus RGB / system-colour effects. */
    val activeTheme: Theme get() = frameTheme ?: baseTheme
    /** Set by Home to the selected system's colour when "System colours" is on. */
    var accentOverride: Int? = null
    private var appliedFont = ""
    /** Last time the top screen (second display or split half) was drawn. */
    var topShownAt = 0L
    var emulators: Map<String, Emulator> = Library.loadEmulators(this)
    var systems: List<GameSystem> = Library.loadSystems(this)
    val stack = ArrayList<Screen>()
    val current get() = stack.lastOrNull()
    var scanning = false
    private var toastMsg = ""
    private var toastUntil = 0L
    private var toastAt = 0L
    val sounds = Sounds(cfg.sound, cfg.volume, cfg.soundPack)
    val music = MenuMusic(this)
    private val particles = Particles()
    private val io = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())
    val dual get() = ctx.dualActive
    var focusTheme: String? = null
    var lastInput = SystemClock.uptimeMillis()
    private var checkTimer = 99f
    var batteryLow = false; private set
    private var warned15 = false
    private var warned5 = false
    private var timeTheme: String? = null
    private var bedtimeShown = ""

    init {
        instance = this
        Skin.display(ctx)   // load the display font now, so the first frame measures titles with it
        Library.coversDir = Scraper.coversDir(this)
        G.setFont(cfg.font)
        applyThemeMode()
    }

    /** Theme of the day / random theme on every start; also lets the day/night check pick again. */
    fun applyThemeMode() {
        timeTheme = null
        when (cfg.themeMode) {
            "daily" -> themes.keys.sorted().let { ids -> setTheme(ids[(today().hashCode() and 0x7fffffff) % ids.size], save = false) }
            "random" -> setTheme(themes.keys.random(), save = false)
        }
    }

    /** The game's display name: your custom title if you renamed it. */
    fun title(g: Game) = state.titles[g.key] ?: g.name

    /** Drops hidden games unless "Show hidden games" is on. */
    fun visible(list: List<Game>) = if (cfg.showHidden) list else list.filter { it.key !in state.hidden }

    fun allGames() = visible(systems.flatMap { it.games })

    val logicalH get() = when (cfg.uiSize) { "small" -> 540f; "large" -> 420f; else -> 480f }
    val animationsOn get() = cfg.animations && !batteryLow
    fun effectiveFps() = if (batteryLow) 20 else cfg.fps

    private fun pickHome(): File {
        val shared = File(Environment.getExternalStorageDirectory(), "RyzerOS")
        if (hasStorageAccess(ctx) && (shared.isDirectory || shared.mkdirs())) return shared
        return ctx.getExternalFilesDir(null) ?: ctx.filesDir
    }

    fun userThemesDir() = File(home, "themes").apply { mkdirs() }

    fun romRoots(): List<File> = (cfg.romDirs.ifEmpty { Library.defaultRomDirs() }).map { File(it) }

    // ----- screen stack -----
    fun push(s: Screen) { stack.add(s); ctx.redraw() }
    fun pop() { if (stack.size > 1) { stack.removeAt(stack.size - 1); current?.onResume() } ; ctx.redraw() }
    fun replace(s: Screen) { if (stack.isNotEmpty()) stack.removeAt(stack.size - 1); stack.add(s) }
    fun goHome() { while (stack.size > 1) stack.removeAt(stack.size - 1); current?.onResume() }

    /** Switches Home between the 3DS, ribbon and grid layouts right away. */
    fun applyHomeLayout() {
        if (stack.isEmpty()) return
        stack[0] = homeFor(this)
        if (stack[0] !is RoomScreen) ctx.room.quit()   // the 3D shelf isn't used any more: give its memory back
    }

    /** Something on top of a still screen moves or counts, so it has to be drawn again and again. */
    fun needsRedraw(): Boolean {
        val now = SystemClock.uptimeMillis(); val scr = current ?: return true
        return scr !is RoomScreen || scr.needsRedraw || now < toastUntil + 100 || Notifs.bannerShowing() || scanning || Scraper.running ||
            scr !== lastDrawn || now - transitionAt < 250
    }

    // ----- themes -----
    fun setTheme(id: String, save: Boolean = true) {
        themes[id]?.let { theme = it; preview = null; if (save) { cfg.theme = id; cfg.save() }; if (save) applyMixSideEffects() }
    }
    fun previewTheme(t: Theme) { preview = t }

    /** Sound pack and icon shape can come from a theme (or a mix); menu sounds follow at once. */
    fun applyMixSideEffects() {
        mixed = null; mixedFrom = null   // the mix changed: rebuild it
        val pack = (baseTheme.style["sounds"] as? String)?.takeIf { it in SOUND_PACKS } ?: cfg.soundPack
        sounds.setPack(pack)
    }

    private var contrastFor: Theme? = null
    private var contrastTheme: Theme? = null

    /** High-contrast mode: pure white or black text and strong borders, whatever the theme. */
    private fun highContrast(base: Theme): Theme {
        if (contrastFor === base) return contrastTheme!!
        fun lum(c: Int) = (0.299 * ((c shr 16) and 255) + 0.587 * ((c shr 8) and 255) + 0.114 * (c and 255)) / 255
        val dark = lum(base.c("panel")) < 0.5
        val ink = if (dark) 0xFFFFFFFF.toInt() else 0xFF000000.toInt()
        val colors = base.colors.toMutableMap()
        colors["text"] = ink
        colors["text_dim"] = mix(ink, base.c("panel"), 0.15f)
        colors["panel_border"] = ink
        colors["panel"] = if (dark) mix(base.c("panel"), 0xFF000000.toInt(), 0.5f) else mix(base.c("panel"), 0xFFFFFFFF.toInt(), 0.6f)
        return Theme(base.id, base.name, colors, base.style, base.builtin, base.author).also { contrastFor = base; contrastTheme = it }
    }

    private fun decorate(theme: Theme, now: Float): Theme {
        val base = if (cfg.highContrast) highContrast(theme) else theme
        val hue = (now * 40f) % 360f
        val accent = when {
            cfg.rgb -> android.graphics.Color.HSVToColor(floatArrayOf(hue, 0.75f, 1f))
            cfg.systemAccent -> accentOverride
            else -> null
        } ?: return base
        val colors = base.colors.toMutableMap()
        colors["accent"] = accent
        if (cfg.rgb) colors["accent2"] = android.graphics.Color.HSVToColor(floatArrayOf((hue + 120f) % 360f, 0.6f, 1f))
        return Theme(base.id, base.name, colors, base.style, base.builtin, base.author)
    }

    fun runInBackground(work: () -> Unit, done: (Throwable?) -> Unit) {
        io.execute { val e = runCatching(work).exceptionOrNull(); main.post { done(e) } }
    }
    fun endPreview() { preview = null }

    // ----- library -----
    /** Logical size of the main screen as last drawn (the launch splash spans both screens with it). */
    var lastMainW = 0f
    var lastMainH = 0f

    /** The paused game, when Home should offer it (see [Suspend]). */
    fun suspendedGame(): Game? {
        val k = state.suspendedKey ?: return null
        val g = Library.find(systems, k)
        return if (Suspend.shows(k, state.suspendedAt, System.currentTimeMillis(), g != null)) g else null
    }

    fun resumeSuspended() {
        val g = suspendedGame() ?: return
        sounds.play("select")
        // No splash: you're going back, not starting. Black until the emulator is in front, so the shelf doesn't flash by
        val cover = ResumeCover(this)
        push(cover)
        launchNow(g, resume = true) { show -> stack.remove(cover); show() }
        if (current !== cover) stack.remove(cover)      // told why it can't: that's what you see now
    }

    /** Asks, then closes the paused game's emulator (it's in the background, so Android lets Ryzer stop it). */
    fun quitSuspended() {
        val g = suspendedGame() ?: return
        push(Confirm(this, "Quit ${title(g)}? Unsaved progress will be lost.", yes = "Quit game") {
            val run = GameMenu.running(this) ?: return@Confirm
            GameMenu.askToClose(run) { asked -> endSuspended(run, asked) }
        })
    }

    /** What to do when Ryzer is in front again, set by the menu over a game. */
    var onReturn: ((Ryzer) -> Unit)? = null
    var menuAfterScan = false

    /** The paused game is over. [asked]: its emulator took the request to close itself. */
    fun endSuspended(run: Running, asked: Boolean) {
        if (state.suspendedKey == run.game.key) { state.clearSuspended(); state.save() }
        // A moment later: right after Ryzer came to the front Android doesn't see the emulator as background yet
        if (run.pkg != null) main.postDelayed({
            if (state.pendingKey == null && state.suspendedKey == null) runCatching {
                (ctx.getSystemService(Context.ACTIVITY_SERVICE) as android.app.ActivityManager).killBackgroundProcesses(run.pkg) }
        }, 1200)
        notify(MenuRules.quitMessage(title(run.game), Launcher.label(this, run.emu), asked, Build.VERSION.SDK_INT), 4f)
        safely { current?.onResume() }
        ctx.redraw()
    }

    /** Emulator id for the next launch only (game options > Play with...). */
    var playOnceWith: String? = null

    /** Rescans just one system's folders (its options), keeping everything else as it is. */
    fun rescanSystem(sys: GameSystem) {
        if (scanning) return
        scanning = true
        val roots = romRoots()
        io.execute {
            val error = runCatching {
                val before = Library.lastScan
                Library.scan(listOf(sys), roots, cfg.cleanNames, cfg.groupDiscs, cfg.hideBios)
                Library.lastScan = before
                Library.reindex(systems)
            }.exceptionOrNull()
            main.post {
                scanning = false
                notify(if (error == null) "${sys.short}: ${plural(visible(sys.games).size, "game")}" else "Scan problem: ${error.javaClass.simpleName}")
                if (error == null && state.noteSeen(sys.games.map { it.key })) state.save()
                safely { current?.onResume() }
                ctx.redraw()
            }
        }
    }

    fun rescan(done: (() -> Unit)? = null) {
        if (scanning) return
        scanning = true
        val roots = romRoots()
        val list = systems
        io.execute {
            val error = runCatching {
                Library.scan(list, roots, cfg.cleanNames, cfg.groupDiscs, cfg.hideBios)
                Library.loadMeta(list)   // descriptions, years, developers from ES-DE / EmulationStation gamelists
            }.exceptionOrNull()
            main.post {
                scanning = false
                if (error != null) notify("Scan problem: ${error.javaClass.simpleName}", 4f)
                else if (state.noteSeen(systems.flatMap { s -> s.games.map { it.key } })) state.save()
                safely { current?.onResume(); done?.invoke() }
                if (error == null && cfg.autoArt && !cfg.kidMode) safely { Scraper.start(this, allGames(), auto = true, onlyMissing = true) }
                safely { Updater.maybeCheck(this) }
                safely { Weather.maybeRefresh(this) }
                ctx.redraw()
            }
        }
    }

    fun reloadData() {
        emulators = Library.loadEmulators(this)
        systems = Library.loadSystems(this)
        rescan()
    }

    /** Starts a game, with the launch animation first when it's on. */
    fun launch(game: Game) {
        val shelf = stack.firstOrNull() as? ShelfHome
        when {
            current is PlayScreen || current is LaunchSplash -> return      // one is being started already
            !cfg.launchAnim || !animationsOn -> launchNow(game)
            shelf == null || RoomHost.failed -> push(LaunchSplash(this, game))
            cannotStart(game) -> launchNow(game)       // says why at once
            else -> push(PlayScreen(this, shelf, game))
        }
    }

    private fun intentsFor(game: Game, choice: String?, fresh: Boolean): List<Intent> = when {
        choice == null -> emptyList()
        choice == Launcher.CHOOSER -> listOf(Launcher.anyAppIntent(game, null))
        choice.startsWith(Launcher.ANY_APP_PREFIX) -> listOf(Launcher.anyAppIntent(game, choice.removePrefix(Launcher.ANY_APP_PREFIX), fresh))
        else -> Launcher.emulator(this, choice)?.let { Launcher.candidates(this, it, game, fresh) } ?: emptyList()
    }

    private val timeIsUp get() = cfg.kidMode && cfg.dailyLimit > 0 && state.playedToday() >= cfg.dailyLimit * 60L

    /** It is clear beforehand that [game] won't start: no emulator, or Kid mode's time is up. */
    fun cannotStart(game: Game) = timeIsUp || intentsFor(game, playOnceWith ?: state.gameEmu[game.key] ?: Launcher.chosen(this, game.system), true).isEmpty()

    /** The game being started isn't running after all: no session, no panel, and Ryzer has its second screen and music again. */
    private fun notStarted() {
        DualPlay.close(); state.pendingKey = null; state.save()
        if (!ctx.dualActive) ctx.updateDisplays()
        music.resume()
    }

    /** Android took the start of [game], but no emulator appeared. What shows the message; null if the game is on the other screen. */
    fun neverCame(game: Game): (() -> Unit)? {
        val on = DualPlay.gameDisplay
        if (on >= 0 && on != ctx.mainDisplayId()) return null
        val name = Launcher.label(this, state.pendingEmu); notStarted()
        return {
            sounds.play("error")
            push(Message(this, "$name didn't open", "Ryzer asked $name to start ${title(game)}, but nothing appeared.\n\nTry this:\n" +
                "1. Open $name once by itself and give it access to your ROM folder (${game.file.parent}).\n" +
                "2. Update $name to its newest version.\n" +
                "3. In this game's options (START), pick another emulator."))
        }
    }

    /**
     * Starts [game]. With [resume] it goes back to the paused game instead: the same emulator and the game's own
     * intent without the "start fresh" flags, so a running emulator returns exactly where you left it.
     * If Android won't start the emulator, [refused] gets what shows the message, to call when it is ready for it.
     */
    fun launchNow(game: Game, resume: Boolean = false, refused: ((show: () -> Unit) -> Unit)? = null) {
        val sys = game.system
        // "Play with..." picks an emulator for this one launch only
        val choice = (if (resume) state.suspendedEmu else null)
            ?: playOnceWith?.also { playOnceWith = null } ?: state.gameEmu[game.key] ?: Launcher.chosen(this, sys)
        val fresh = !resume
        val intents = intentsFor(game, choice, fresh)
        if (intents.isEmpty()) {
            sounds.play("error")
            notify("No ${sys.short} emulator installed - pick one")
            push(EmulatorPicker(this, sys))
            return
        }
        if (cfg.dailyLimit > 0 && state.playedToday() >= cfg.dailyLimit * 60L) {
            if (cfg.kidMode) {
                sounds.play("error")
                push(Message(this, "Time's up for today", "Today's play time limit (${formatDuration(cfg.dailyLimit * 60L)}) has been reached. " +
                    "See you tomorrow!"))
                return
            }
            notify("Over today's ${formatDuration(cfg.dailyLimit * 60L)} play limit", 3f)
        }
        val first = intents.first()
        val target = first.component?.packageName ?: first.`package` ?: ""
        val name = Launcher.label(this, choice)
        // Dual-screen devices: single-screen systems get the game on one display and the
        // Now Playing panel on the other. DS / 3DS keep both screens for the emulator.
        val screens = if (DualPlay.wanted(this, game)) DualPlay.displays(this, game) else null
        val start = Runnable {
            var lastError: Throwable? = null
            state.startPlay(game.key)
            state.pendingEmu = choice; state.pendingPkg = target
            state.clearSuspended()   // you're playing it (again), or another game took its place
            state.save()
            if (state.upNext.remove(game.key)) state.save()   // played: off the Up Next list
            music.pause()
            var gameOptions: android.os.Bundle? = null
            if (screens != null) {
                // The panel is already drawn behind Ryzer's top screen (see below): uncover it as the game starts
                ctx.releaseSecondScreen()
                val gameDisplay = screens.first
                if (gameDisplay != ctx.mainDisplayId()) gameOptions = DualPlay.optionsFor(gameDisplay)
            }
            for (intent in intents) {
                try {
                    var shownOn = screens?.first
                    try {
                        ctx.startActivity(intent, gameOptions)
                    } catch (e: SecurityException) {
                        if (gameOptions == null) throw e
                        ctx.startActivity(intent)   // this device won't open apps on that screen: use the default one
                        shownOn = ctx.mainDisplayId()
                    }
                    // Remember which emulator and screen actually took the game, for "Swap screens"
                    if (screens != null && shownOn != null) {
                        val pkg = intent.component?.packageName ?: intent.`package` ?: target
                        DualPlay.begin(game, pkg, shownOn, screens.second)
                    }
                    return@Runnable
                } catch (e: Exception) {   // ActivityNotFound, SecurityException, FileUriExposed...
                    lastError = e
                    Crash.log(ctx, RuntimeException("Launch attempt failed for $name: ${intent.toUri(0)}", e))
                }
            }
            notStarted()
            val why = lastError?.message?.take(80) ?: "unknown error"
            val show = {
                sounds.play("error")
                notify("$name couldn't start: $why", 6f)
                push(Message(this, "Couldn't start $name",
                    "Ryzer tried ${intents.size} ways to open ${title(game)} in $name and Android refused all of them.\n\n" +
                    "Last error: $why\n\nTry this:\n" +
                    "1. Open $name once by itself and give it access to your ROM folder (${game.file.parent}).\n" +
                    "2. Update $name to its newest version.\n" +
                    "3. In this game's options (START), pick 'Open with another app' or another emulator.\n\n" +
                    "The full error was saved to ${Crash.file(ctx).path}."))
            }
            if (refused != null) refused(show) else show()
        }
        if (refused == null) notify("Launching ${title(game)}")
        // Freeing memory used to happen before the game started (a few seconds on slow chips); it now runs
        // alongside, while the emulator is loading. The emulator's own package is never touched.
        if (cfg.boost && Launcher.isHeavy(sys)) io.execute { Launcher.boost(ctx, target) }
        if (screens == null) { start.run(); return }
        // Dual screen: open the Now Playing panel first, behind Ryzer's top screen, and start the game once
        // it has drawn. The second screen goes straight from Ryzer to the panel, never blank. The game
        // still starts last, so it gets the controller.
        DualPlay.begin(game, target, screens.first, screens.second)
        val once = java.util.concurrent.atomic.AtomicBoolean(false)
        val go = Runnable { if (once.compareAndSet(false, true)) safely { start.run() } }
        if (DualPlay.open(this, game, screens.second, onReady = { main.post(go) })) main.postDelayed(go, 900)   // in case it never reports
        else go.run()
    }

    fun openSearch() {
        val ask = {
            push(Keyboard(this, "Search games, apps & settings") { q -> if (q.isNotEmpty()) search(q) })
        }
        if (cfg.recentSearches.isEmpty()) { ask(); return }
        push(Menu(this, "Search", listOf(Item("New search", "Type a game, app or setting.", select = { pop(); ask() })) +
            cfg.recentSearches.map { q -> Item("Recent: $q", select = { pop(); search(q) }) } +
            Item("Clear recent searches", select = { cfg.recentSearches.clear(); cfg.save(); pop(); notify("Recent searches cleared") })))
    }

    fun search(q: String) {
        cfg.recentSearches.remove(q); cfg.recentSearches.add(0, q)
        while (cfg.recentSearches.size > 6) cfg.recentSearches.removeAt(cfg.recentSearches.size - 1)
        cfg.save()
        push(universalSearch(this, q))
    }

    fun openRandom() {
        randomFrom(allGames())
    }

    fun randomFrom(games: List<Game>) {
        if (games.isEmpty()) { sounds.play("error"); notify("No games found yet"); return }
        val g = games.random()
        notify("Surprise! ${title(g)}")
        launch(g)
    }

    fun notify(msg: String, seconds: Float = 2.2f) {
        if (toastMsg != msg || SystemClock.uptimeMillis() > toastUntil) toastAt = SystemClock.uptimeMillis()
        toastMsg = msg; toastUntil = SystemClock.uptimeMillis() + (seconds * 1000).toLong(); ctx.redraw()
    }

    // ----- device status -----
    // Battery and Wi-Fi are read at most every few seconds: both are system calls and the
    // top bar is drawn every frame on both screens, which is too slow on RK3568-class chips.
    private var batteryCache = -1 to false
    private var batteryAt = 0L
    private var wifiCache = false
    private var wifiAt = 0L

    fun battery(): Pair<Int, Boolean> {
        val now = SystemClock.uptimeMillis()
        if (now - batteryAt > 5000) {
            batteryAt = now
            batteryCache = runCatching { readBattery() }.getOrDefault(-1 to false)
            noteBattery(batteryCache.first, batteryCache.second, now)
        }
        return batteryCache
    }

    // Battery drain samples since the charger was last unplugged: (uptime ms, percent)
    private val drain = ArrayList<Pair<Long, Int>>()
    private var chargeAlerted = false

    private fun noteBattery(pct: Int, charging: Boolean, now: Long) {
        if (pct < 0) return
        if (charging) {
            drain.clear()
            if (cfg.chargeAlert > 0 && pct >= cfg.chargeAlert && !chargeAlerted) {
                chargeAlerted = true
                sounds.play("fav")
                Notifs.ryzer("Battery at $pct%", "Unplug now to help the battery last longer (Settings > Goals & reminders).")
            }
            return
        }
        chargeAlerted = false
        if (drain.isEmpty() || drain.last().second != pct) drain.add(now to pct)
        while (drain.size > 60) drain.removeAt(0)
    }

    /** Roughly how long the battery will last at the current rate, or null until there's enough data. */
    fun batteryLeft(): Long? {
        val (pct, charging) = battery()
        if (charging || drain.size < 2) return null
        val (t0, p0) = drain.first(); val (t1, p1) = drain.last()
        val used = p0 - p1
        val hours = (t1 - t0) / 3_600_000.0
        if (used < 2 || hours < 0.15) return null
        return (pct / (used / hours) * 3600).toLong()
    }

    fun wifiConnected(): Boolean {
        val now = SystemClock.uptimeMillis()
        if (now - wifiAt > 5000) { wifiAt = now; wifiCache = runCatching { readWifi() }.getOrDefault(false) }
        return wifiCache
    }

    private fun readBattery(): Pair<Int, Boolean> {
        val i = ctx.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED)) ?: return -1 to false
        val level = i.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = i.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
        val status = i.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
        if (level < 0) return -1 to false
        return level * 100 / scale to (status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL)
    }

    private fun readWifi(): Boolean {
        val cm = ctx.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return false
        return caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
    }

    // ----- drawing -----
    val hits = HashMap<Role, MutableList<Pair<RectF, () -> Unit>>>()
    private var hitRole = Role.MAIN

    /** Screens call this while drawing to make a region tappable. */
    fun hit(r: RectF, action: () -> Unit) { hits.getOrPut(hitRole) { mutableListOf() }.add(RectF(r) to action) }

    fun tap(role: Role, x: Float, y: Float, w: Float) {
        lastInput = SystemClock.uptimeMillis()
        val list = hits[role] ?: return
        for ((r, action) in list.reversed()) if (r.contains(x, y)) { action(); ctx.redraw(); return }
        if (current is PlayScreen) { handle("a"); return }
        if (role == Role.MAIN) { safely { current?.onTap(x, y, w, logicalH) }; ctx.redraw() }
    }

    private var wallpaperName = ""
    private var wallpaperBmp: android.graphics.Bitmap? = null
    fun wallpaperDir() = File(home, "wallpapers").apply { mkdirs() }
    /** A photo theme's own picture wins over the wallpaper setting. */
    private var slideFiles: List<String> = emptyList()
    private var slideListedAt = 0L

    /** Wallpaper slideshow: the next picture from RyzerOS/wallpapers every few minutes. */
    private fun slideshowName(): String {
        val now = System.currentTimeMillis()
        if (now - slideListedAt > 60_000) {
            slideListedAt = now
            slideFiles = wallpaperDir().listFiles { f -> f.extension.lowercase() in setOf("png", "jpg", "jpeg", "webp") }?.map { it.name }?.sorted().orEmpty()
        }
        if (slideFiles.isEmpty()) return cfg.wallpaper
        return slideFiles[((now / (cfg.slideshow * 60_000L)) % slideFiles.size).toInt()]
    }

    fun wallpaper(): android.graphics.Bitmap? {
        val name = baseTheme.wallpaper.ifEmpty { if (cfg.slideshow > 0) slideshowName() else cfg.wallpaper }
        if (name.isEmpty()) return null
        if (name != wallpaperName) {
            wallpaperName = name
            wallpaperBmp = G.image(File(wallpaperDir(), name))
        }
        return wallpaperBmp
    }

    fun drawBigClock(c: Canvas, w: Float, y: Float) {
        val th = activeTheme
        if (cfg.clockStyle == "analog") { G.analogClock(c, th, w / 2, y + 60, 70f); return }
        if (cfg.clockStyle == "binary") { drawBinaryClock(c, th, w, y); return }
        if (cfg.clockStyle == "words") {
            val lines = G.wrap(wordTime(), 40f, w - 60)
            lines.forEachIndexed { i, l -> G.text(c, l, w / 2, y + 10 + i * 42, 40f, th.c("text"), align = 'c', isBold = true) }
            G.text(c, TimeText.format(System.currentTimeMillis(), "EEEE, MMMM d"), w / 2, y + 20 + lines.size * 42, 24f,
                th.c("accent"), align = 'c')
            return
        }
        val now = System.currentTimeMillis()
        G.text(c, TimeText.clock(now, cfg.clock24, amPm = false), w / 2, y, 110f, th.c("text"), align = 'c', isBold = true)
        G.text(c, TimeText.format(now, "EEEE, MMMM d"), w / 2, y + 92, 28f,
            th.c("accent"), align = 'c')
    }

    /** Hours, minutes and seconds as columns of lit dots (binary-coded decimal). */
    private fun drawBinaryClock(c: Canvas, th: Theme, w: Float, y: Float) {
        val cal = java.util.Calendar.getInstance()
        val hour = cal.get(java.util.Calendar.HOUR_OF_DAY).let { if (cfg.clock24) it else (it + 11) % 12 + 1 }
        val digits = "%02d%02d%02d".format(hour, cal.get(java.util.Calendar.MINUTE), cal.get(java.util.Calendar.SECOND))
        val r = 11f; val gap = 34f
        val left = w / 2 - (6 * gap + 20) / 2 + gap / 2
        digits.forEachIndexed { i, ch ->
            val v = ch - '0'
            val x = left + i * gap + (i / 2) * 10
            for (bit in 0 until 4) {
                val cy = y + 120 - bit * gap
                if (v and (1 shl bit) != 0) G.circle(c, x, cy, r, th.c("accent")) else G.ring(c, x, cy, r, withAlpha(th.c("text_dim"), 0.5f), 2f)
            }
        }
        G.text(c, "%s:%s:%s".format(digits.substring(0, 2), digits.substring(2, 4), digits.substring(4)), w / 2, y + 146, 24f, th.c("text_dim"), align = 'c')
    }

    /** "quarter past seven", "twenty to nine"... */
    fun wordTime(): String {
        val n = listOf("twelve", "one", "two", "three", "four", "five", "six", "seven", "eight", "nine", "ten", "eleven", "twelve")
        val cal = java.util.Calendar.getInstance()
        val m = (cal.get(java.util.Calendar.MINUTE) + 2) / 5 * 5
        val h = cal.get(java.util.Calendar.HOUR) + if (m > 30) 1 else 0
        val hour = n[h % 12]
        val fives = mapOf(5 to "five", 10 to "ten", 20 to "twenty", 25 to "twenty-five")
        return when (m) {
            0, 60 -> "$hour o'clock"
            15 -> "quarter past $hour"
            30 -> "half past $hour"
            45 -> "quarter to $hour"
            in 1..29 -> "${fives[m]} past $hour"
            else -> "${fives[60 - m]} to $hour"
        }
    }

    fun drawDefaultTop(c: Canvas, w: Float, h: Float) {
        G.topBar(c, this, activeTheme, "", w)
        drawBigClock(c, w, h / 2 - 80)
        Weather.line(this)?.let { G.text(c, it, w / 2, h / 2 + 70, 24f, activeTheme.c("text_dim"), align = 'c') }
    }

    /** Everything behind a flat screen: the theme's background, your wallpaper, live effects. */
    private fun scenery(c: Canvas, role: Role, th: Theme, wp: android.graphics.Bitmap?, w: Float, h: Float, t: Float) {
        G.background(c, th, w, h, t)
        if (wp != null) G.wallpaper(c, th, wp, w, h)
        val liveKind = (baseTheme.style["live"] as? String)?.takeIf { it != "off" } ?: cfg.live
        if (liveKind != "off" && animationsOn) Live.draw(c, th, liveKind, w, h, t, cfg.liveSpeed / 100f)
        if (cfg.seasonal && animationsOn && liveKind == "off" && (role == Role.TOP || SystemClock.uptimeMillis() - topShownAt > 1000)) Live.draw(c, th, Live.seasonal(), w, h, t, 0.8f)
    }

    fun render(c: Canvas, role: Role, w: Float, h: Float, dt: Float, t: Float) {
        if (current !is HomeScreen && current !is HomeShell && current !is BladesHome && current !is StyleHome && current !is RoomScreen) accentOverride = null
        if (role == Role.TOP) topShownAt = SystemClock.uptimeMillis()
        frameTheme = RoomSkin.theme(this, role, decorate(baseTheme, t))
        val th = activeTheme
        hitRole = role
        hits[role] = mutableListOf()
        val room = current as? RoomScreen
        val wp = if (room == null && !th.isRoom) wallpaper() else null
        if (room == null && th.isRoom) RoomSkin.wall(c, this, w, h)
        else if (room == null) scenery(c, role, th, wp, w, h, t)
        else if (!ctx.room.ready(role, this)) G.rect(c, RectF(0f, 0f, w, h), (stack.firstOrNull() as? ShelfHome)?.wall ?: RoomHost.WALL_NIGHT)
        G.neon = cfg.neon && room == null && !th.isRoom
        val font = (baseTheme.style["font"] as? String)?.takeIf { it != "default" } ?: cfg.font
        if (font != appliedFont) { appliedFont = font; G.setFont(font) }
        G.panelAlpha = if (wp != null && cfg.glass) min(th.panelAlpha, 0.8f) else th.panelAlpha
        try { renderContent(c, role, th, w, h, dt) } finally {
            if (cfg.nightLight > 0) G.rect(c, RectF(0f, 0f, w, h), withAlpha(0xFFFF8A00.toInt(), cfg.nightLight / 100f * 0.5f))
        }
    }

    private var lastDrawn: Screen? = null
    private var transitionAt = 0L

    private fun renderContent(c: Canvas, role: Role, th: Theme, w: Float, h: Float, dt: Float) {
        if (role == Role.MAIN && animationsOn && current !is RoomScreen) particles.draw(c, th, dt, w, h)
        val scr = current ?: return
        if (role == Role.MAIN) {
            if (scr !== lastDrawn) { lastDrawn = scr; transitionAt = SystemClock.uptimeMillis() }
            val age = SystemClock.uptimeMillis() - transitionAt
            val slide = if (cfg.transitions && animationsOn && age < 180) (1f - age / 180f).let { it * it } * 40f else 0f
            try {
                c.save(); c.translate(slide, 0f)
                try { scr.draw(c, w, h) } finally { c.restore() }
            } catch (e: Throwable) {
                Crash.log(ctx, e)
                G.text(c, "This screen hit an error and was closed.", w / 2, h / 2, 24f, th.c("bad"), align = 'c')
                if (stack.size > 1 && stack.last() === scr) { stack.removeAt(stack.size - 1); main.post { ctx.redraw() } }
                return
            }
            if (scr !is RoomScreen) G.hints(c, th, scr.hints(), w, h) { r, action -> hit(r) { handle(action) } }
            val now = SystemClock.uptimeMillis()
            if (now < toastUntil) {   // 3.3: slides up 150 ms in, down 150 ms out
                val inP = ((now - toastAt) / 150f).coerceIn(0f, 1f); val outP = ((toastUntil - now) / 150f).coerceIn(0f, 1f)
                val rise = if (animationsOn) (1 - minOf(inP, outP)) * 28f else 0f
                G.toast(c, th, toastMsg, ((toastUntil - now) / 330f).coerceAtMost(1f), w, h, rise)
            }
            Notifs.drawBanner(c, this, th, w)
            if (scr is RoomScreen) return   // it shows this in its own place
            if (scanning) G.text(c, "Scanning...", w - 16, 46f, 18f, th.c("accent"), align = 'r')
            else if (Scraper.running && scr !is ScrapeScreen) G.text(c, "Artwork ${Scraper.checked}/${Scraper.total}", w - 16, 46f, 18f, th.c("accent"), align = 'r')
        } else {
            runCatching { scr.drawTop(c, w, h) }.onFailure { Crash.log(ctx, it) }
        }
    }

    fun handle(action: String) {
        lastInput = SystemClock.uptimeMillis()
        if (cfg.haptics) ctx.buzz()
        if (Widgets.consumeWake(this, action)) return
        safely { current?.handle(action) }
        ctx.redraw()
    }

    /**
     * Runs UI code so that a bug in one screen can't close the whole app: the error is
     * logged to crash.txt, the broken screen is closed and a message is shown instead.
     */
    fun safely(block: () -> Unit) {
        try {
            block()
        } catch (e: Throwable) {
            Crash.log(ctx, e)
            val bad = current
            if (stack.size > 1) stack.removeAt(stack.size - 1)
            notify("Something went wrong in ${bad?.javaClass?.simpleName ?: "Ryzer"} - it was closed", 4f)
        }
    }

    /** A finished game session: show a summary and check milestones. */
    fun onSession(session: Pair<String, Long>?) {
        session ?: return
        val g = Library.find(systems, session.first)
        if (session.second >= 60) notify("You played ${g?.let { title(it) } ?: "a game"} for ${formatDuration(session.second)}", 3.5f)
        Milestones.check(this)
        WeeklyChallenge.check(this)
        if (cfg.dailyGoal > 0 && state.playedToday() >= cfg.dailyGoal * 60L && cfg.goalDay != today()) {
            cfg.goalDay = today(); cfg.save()
            sounds.play("fav")
            Notifs.ryzer("Daily goal reached!", "${formatDuration(state.playedToday())} played today. Nice.")
        }
    }

    fun update(dt: Float) {
        safely { current?.update(dt) }
        checkTimer += dt
        if (checkTimer < 30f) return
        checkTimer = 0f
        Weather.maybeRefresh(this)   // at most hourly, on Wi-Fi, when it's turned on
        // Battery: warnings and automatic power saving
        val (pct, charging) = battery()
        batteryLow = cfg.batterySaver && pct in 0..19 && !charging
        if (pct in 0..5 && !charging && !warned5) {
            warned5 = true; sounds.play("error"); notify("Battery at $pct% - plug in soon!", 4f)
            if (cfg.ryzerNotices) Notifs.ryzer("Battery at $pct%", "Plug in soon - Ryzer will keep your place.", banner = false)
        } else if (pct in 0..15 && !charging && !warned15) {
            warned15 = true; notify("Battery low ($pct%)", 3f)
            if (cfg.ryzerNotices) Notifs.ryzer("Battery low", "$pct% left.", banner = false)
        }
        if (charging) { warned5 = false; warned15 = false }
        // Day / night theme
        if (cfg.dayNight) {
            val hour = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)
            val want = if (hour in 7..18) cfg.dayTheme else cfg.nightTheme
            if (want != timeTheme && themes.containsKey(want)) { timeTheme = want; setTheme(want, save = false) }
        }
        reminders()
        // Bedtime reminder, once per night
        if (cfg.bedtime >= 0) {
            val hour = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)
            if (hour == cfg.bedtime && bedtimeShown != today()) {
                bedtimeShown = today()
                sounds.play("boot")
                Notifs.ryzer("It's bedtime", "Time to save your game and get some rest. Good night${if (cfg.userName.isNotBlank()) ", ${cfg.userName}" else ""}!")
            }
        }
        // Screensaver
        val idle = (SystemClock.uptimeMillis() - lastInput) / 60000f
        if (cfg.screensaver > 0 && idle >= cfg.screensaver && current !is Screensaver && current !is BootScreen) push(Screensaver(this))
    }

    fun checkSoon() { checkTimer = 99f }

    /** Weekly report (Mondays) and streak reminder (evenings). Checked every 30 seconds. */
    private fun reminders() {
        val cal = java.util.Calendar.getInstance()
        if (cfg.weeklyReport && cal.get(java.util.Calendar.DAY_OF_WEEK) == java.util.Calendar.MONDAY && cfg.lastWeeklyReport != today()) {
            cfg.lastWeeklyReport = today(); cfg.save()
            val secs = (1..7).sumOf { state.daily[today(-it)] ?: 0L }
            if (secs > 0) {
                val days = (1..7).count { (state.daily[today(-it)] ?: 0L) > 0 }
                val from = System.currentTimeMillis() - 7 * 86_400_000L
                val top = state.sessions.filter { it.second >= from }.groupBy { it.first }.mapValues { e -> e.value.sumOf { it.third } }
                    .maxByOrNull { it.value }?.key?.let { k -> Library.find(systems, k)?.let { title(it) } }
                Notifs.ryzer("Your week in games", "${formatDuration(secs)} over $days day${if (days == 1) "" else "s"}" +
                    (top?.let { ". Most played: $it." } ?: "."))
            }
        }
        val streak = state.streak()
        if (cfg.streakReminder && streak >= 2 && state.playedToday() == 0L && cal.get(java.util.Calendar.HOUR_OF_DAY) >= 19 &&
            cfg.lastStreakReminder != today()) {
            cfg.lastStreakReminder = today(); cfg.save()
            Notifs.ryzer("Keep your $streak-day streak", "Play anything today to keep it going.")
        }
    }

    /** "Continue playing X?" once at startup, after the boot animation. */
    fun offerResume(tries: Int = 0) {
        if (current is BootScreen) { if (tries < 20) main.postDelayed({ offerResume(tries + 1) }, 400); return }
        if (stack.size != 1) return
        val g = visible(state.recent.mapNotNull { Library.find(systems, it) }).firstOrNull() ?: return
        push(ResumePrompt(this, g))
    }
}

/** One drawing surface: the main screen, the top screen, or both stacked on a tall single display. */
class RyzerView(context: Context, private val app: () -> Ryzer?, var role: Role) : View(context) {
    private var last = SystemClock.uptimeMillis()

    init { isFocusable = role == Role.MAIN; isFocusableInTouchMode = role == Role.MAIN }

    /** One tall screen that shows both halves. */
    fun split() = app()?.let { a -> role == Role.MAIN && !a.dual && a.cfg.dual != "off" && width > 0 && height >= width * 1.5f } ?: false

    private fun regions(): List<Pair<Role, RectF>> {
        val w = width.toFloat(); val h = height.toFloat()
        val a = app() ?: return emptyList()
        val upper = RectF(0f, 0f, w, h / 2); val lower = RectF(0f, h / 2, w, h)
        return if (split()) (if (a.cfg.swapScreens) listOf(Role.MAIN to upper, Role.TOP to lower) else listOf(Role.TOP to upper, Role.MAIN to lower))
        else listOf(role to RectF(0f, 0f, w, h))
    }

    override fun onDraw(canvas: Canvas) {
        val a = app() ?: return
        val now = SystemClock.uptimeMillis()
        val dt = ((now - last) / 1000f).coerceIn(0f, 0.1f)
        last = now
        for ((r, rect) in regions()) {
            val lh = a.logicalH
            val scale = rect.height() / lh
            canvas.save()
            canvas.translate(rect.left, rect.top)
            canvas.clipRect(0f, 0f, rect.width(), rect.height())
            canvas.scale(scale, scale)
            try {
                a.render(canvas, r, rect.width() / scale, lh, dt, now / 1000f)
            } catch (e: Throwable) {
                Crash.log(context, e)
            }
            canvas.restore()
        }
    }

    private var downX = 0f
    private var downY = 0f

    private var dragging: Screen? = null

    /** Hands the touch to the menu screen when it wants to be drawn on ([Screen.onDrag]); then it's no tap or swipe. */
    private fun drag(a: Ryzer, e: MotionEvent): Boolean {
        val down = e.actionMasked == MotionEvent.ACTION_DOWN
        if (down) dragging = null
        val scr = (if (down) a.current else dragging) ?: return false
        val rect = regions().firstOrNull { it.first == Role.MAIN }?.second ?: return false
        if (down && !rect.contains(e.x, e.y)) return false
        val k = a.logicalH / rect.height()
        fun send(x: Float, y: Float, phase: Int) = scr.onDrag((x - rect.left) * k, (y - rect.top) * k, phase)
        var mine = false
        a.safely {
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> if (send(e.x, e.y, 0)) dragging = scr
                MotionEvent.ACTION_MOVE -> { for (i in 0 until e.historySize) send(e.getHistoricalX(i), e.getHistoricalY(i), 1); send(e.x, e.y, 1) }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> { send(e.x, e.y, 2); dragging = null; mine = true }
            }
        }
        mine = mine || dragging != null
        if (mine) { a.lastInput = SystemClock.uptimeMillis(); a.ctx.redraw() }
        return mine
    }

    private var turning: Screen? = null
    private var turnedFrom = 0f

    /** A finger on the screen without the menu, for screens that have something there to turn. */
    private fun topDrag(a: Ryzer, e: MotionEvent): Boolean {
        val rect = regions().firstOrNull { it.first == Role.TOP }?.second ?: return false
        val k = a.logicalH / rect.height()
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                turning = null; turnedFrom = e.x
                val s = a.current ?: return false
                if (!rect.contains(e.x, e.y)) return false
                a.safely { if (s.onTopDrag(0f, 0)) turning = s }
            }
            MotionEvent.ACTION_MOVE -> turning?.let { s -> a.safely { s.onTopDrag((e.x - turnedFrom) * k, 1) } }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> turning?.let { s -> a.safely { s.onTopDrag((e.x - turnedFrom) * k, 2) }; turning = null; a.ctx.redraw(); return true }
        }
        if (turning != null) { a.lastInput = SystemClock.uptimeMillis(); a.ctx.redraw() }
        return turning != null
    }

    private var pinchSpan = 0f
    private var pinched = false   // this touch had two fingers, so lifting them is no tap or swipe

    private fun pinch(a: Ryzer, e: MotionEvent): Boolean {
        fun span() = kotlin.math.hypot(e.getX(0) - e.getX(1), e.getY(0) - e.getY(1))
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> { pinched = false; pinchSpan = 0f; return false }
            MotionEvent.ACTION_POINTER_DOWN -> { pinched = true; pinchSpan = if (e.pointerCount == 2) span() else 0f }
            MotionEvent.ACTION_MOVE -> if (pinchSpan > 0f && e.pointerCount == 2) {
                val k = span() / pinchSpan
                if (k > 1.25f || k < 0.8f) {
                    pinchSpan = 0f
                    if (regions().any { it.first == Role.MAIN && it.second.contains(downX, downY) }) {
                        a.lastInput = SystemClock.uptimeMillis(); a.safely { a.current?.onPinch(k > 1f) }; a.ctx.redraw()
                    }
                }
            }
        }
        return pinched
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        val a = app() ?: return false
        if (topDrag(a, e) || drag(a, e) || pinch(a, e)) return true
        if (e.actionMasked == MotionEvent.ACTION_DOWN) { downX = e.x; downY = e.y; return true }
        if (e.actionMasked != MotionEvent.ACTION_UP) return true
        // Swipes: sideways moves through Home / pages, up-down scrolls lists
        val dx = e.x - downX; val dy = e.y - downY
        val step = 48 * resources.displayMetrics.density
        if (abs(dx) > step && abs(dx) > abs(dy)) {
            var used = false
            a.safely { used = a.current?.onSwipe(dx > 0) == true }
            if (used) { a.lastInput = SystemClock.uptimeMillis(); a.ctx.redraw(); return true }
            repeat((abs(dx) / (step * 2)).toInt().coerceIn(1, 5)) { a.handle(if (dx < 0) "right" else "left") }
            return true
        }
        if (abs(dy) > step && abs(dy) > abs(dx)) {
            repeat(if (a.current is RoomScreen) 1 else (abs(dy) / (step / 1.5f)).toInt().coerceIn(1, 10)) { a.handle(if (dy < 0) "down" else "up") }
            return true
        }
        for ((r, rect) in regions()) if (rect.contains(e.x, e.y)) {
            val scale = rect.height() / a.logicalH
            a.tap(r, (e.x - rect.left) / scale, (e.y - rect.top) / scale, rect.width() / scale)
        }
        return true
    }
}

/** Shows Ryzer on a second physical display (AYN Thor, RG DS, AYANEO Pocket DS, Retroid Dual...). */
class SecondScreen(ctx: Context, display: Display, app: () -> Ryzer?, role: Role) : Presentation(ctx, display) {
    val view = RyzerView(ctx, app, role)
    val under = android.view.SurfaceView(ctx)
    init {
        setContentView(android.widget.FrameLayout(ctx).apply { addView(under); addView(view) })
        window?.addFlags(WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE)
    }
}

class MainActivity : Activity() {
    private var app: Ryzer? = null
    private lateinit var mainView: RyzerView
    private var second: SecondScreen? = null
    var dualActive = false
        private set
    private val handler = Handler(Looper.getMainLooper())
    private var resumed = false
    private val held = HashSet<String>()
    private var axisDir: String? = null
    private var axisRepeatAt = 0L

    /** The 3D picture under [mainView] and under the second screen. */
    val room = RoomHost(this)
    private var drawnAt = 0L

    private val tick = object : Runnable {
        override fun run() {
            val a = app ?: return
            if (!resumed) return
            val now = SystemClock.uptimeMillis()
            axisDir?.let { if (now >= axisRepeatAt) { a.handle(it); axisRepeatAt = now + 75 } }
            a.update(1f / a.effectiveFps())
            if (a.needsRedraw() || now - drawnAt >= 1000) redraw()
            handler.postDelayed(this, (1000 / a.effectiveFps()).toLong())
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        BuildInfo.currentContext = applicationContext
        Crash.install(this)
        mainView = RyzerView(this, { app }, Role.MAIN)
        val under = android.view.SurfaceView(this)
        setContentView(android.widget.FrameLayout(this).apply { addView(under); addView(mainView) })
        room.attach(0, under)
        mainView.requestFocus()
        start()
        openShowcase(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.action == Updater.ACTION_STATUS) { app?.let { Updater.onStatus(it, intent) }; return }
        if (intent.hasCategory(Intent.CATEGORY_HOME)) app?.let { a ->
            if (a.current is GameMenuScreen) a.pop()        // Home in the menu: the shelf
            else if (a.cfg.homeMenu && a.state.pendingKey != null) {
                // Just restarted: the game is only known once the library is read
                if (a.scanning && a.allGames().isEmpty()) a.menuAfterScan = true else a.onReturn = { GameMenu.show(it) }
            }
        }
        openShowcase(intent)
    }

    /** `am start ... --es showcase stats` opens a screen directly; used to take the README screenshots. */
    private fun openShowcase(i: Intent?) {
        val spec = i?.getStringExtra("showcase") ?: return
        handler.postDelayed({ app?.let { a -> a.safely { Showcase.open(a, spec) }; redraw() } }, 2500)
    }

    private fun start() {
        room.quit()
        val a = try {
            Ryzer(this)
        } catch (e: Throwable) {
            // Last resort: show the error instead of closing, so it can be reported.
            Crash.log(this, e)
            setContentView(android.widget.TextView(this).apply {
                setPadding(40, 40, 40, 40); textSize = 14f; setTextColor(0xFFFFFFFF.toInt()); setBackgroundColor(0xFF1A0508.toInt())
                text = "Ryzer OS couldn't start on this device.\n\n${Crash.describe(e)}\n\n" +
                    "A copy was saved to ${Crash.file(this@MainActivity).path}. Please send it to the developer."
            })
            return
        }
        app = a
        val homeScreen: Screen = homeFor(a)
        a.stack.clear()
        // Home in a game, but Ryzer had been cleared from memory (or this is Android's own copy of it as the home app)
        val fromGame = intent?.hasCategory(Intent.CATEGORY_HOME) == true && a.cfg.homeMenu && a.state.pendingKey != null &&
            MenuRules.stillThere(a.state.pendingStart, System.currentTimeMillis() - SystemClock.elapsedRealtime())
        a.menuAfterScan = fromGame
        a.stack.add(if (a.cfg.boot && !fromGame) BootScreen(a, homeScreen) else homeScreen)
        if (!hasStorageAccess(this)) a.push(PermissionScreen(a))
        else if (SetupRules.needsWizard(configExisted = true, setupDone = a.cfg.setupDone)) a.push(SetupWizard(a))
        Crash.pending(this)?.let { report ->
            a.cfg.boot = false   // skip the boot animation after a crash, to get to Home faster
            a.push(Message(a, "Ryzer closed unexpectedly", "Sorry about that. The error is below and saved in crash.txt; " +
                "send it to the developer and it can be fixed.\n\n$report"))
        }
        // First start after an update: show what's new, and drop the downloaded installer
        val now = BuildInfo.version
        if (a.cfg.lastVersion != now) {
            if (a.cfg.lastVersion.isNotEmpty()) a.push(Message(a, "Updated to Ryzer OS $now", WHATS_NEW))
            if (a.cfg.lastVersion.isEmpty()) a.cfg.shelfAsked = true       // a new install starts on the shelf or picks a style itself
            else if (Styles.offersShelf(a.cfg.shelfAsked, a.cfg.lastVersion, a.cfg.homeLayout, a.cfg.kidMode)) a.push(ShelfOffer(a))
            a.cfg.lastVersion = now; a.cfg.save()
            java.io.File(cacheDir, "update").deleteRecursively()
        }
        if (a.cfg.justMigrated) {   // first start of 3.0 over an older config
            a.cfg.justMigrated = false; a.cfg.save()
            a.notify("New look! Switch back in Settings → Look & feel.", 5f)
        }
        val offer = a.cfg.resumePrompt && a.stack.size == 1
        val bootGame = a.cfg.bootLastGame && a.stack.size == 1 && !a.cfg.kidMode
        a.rescan {
            if (a.menuAfterScan) {
                a.menuAfterScan = false
                if (a.stack.size == 1) { a.stack[0] = homeScreen; GameMenu.show(a) }      // the boot animation can go
                return@rescan
            }
            // "Start with my last game": straight into it, Home stays underneath for when you come back
            val last = if (bootGame) a.state.recent.firstNotNullOfOrNull { Library.find(a.systems, it) } else null
            if (last != null) a.launch(last) else if (offer) a.offerResume()
        }
    }

    /** Called by the permission screen once access is granted, so data moves to /RyzerOS. */
    fun restart() { second?.dismiss(); second = null; start(); updateDisplays() }

    override fun onResume() {
        super.onResume()
        // Mid-swap the game leaves this screen for a moment before the panel covers it: the game
        // is still running, so don't end the session or grab the second screen.
        if (DualPlay.swapping()) return
        DualPlay.close()   // a game just ended (or never started): the panel's job is done
        resumed = true
        hideSystemBars()
        app?.let { a ->
            a.safely { a.onSession(a.state.finishPlay()) }
            a.lastInput = SystemClock.uptimeMillis()
            a.safely { (a.current as? PlayScreen)?.onReturn() }
            a.safely { a.current?.onResume() }
            a.onReturn?.let { a.onReturn = null; a.safely { it(a) } }
        }
        updateDisplays()
        room.pause(false)
        app?.music?.resume()
        handler.removeCallbacks(tick)
        handler.post(tick)
    }

    override fun onPause() {
        super.onPause()
        resumed = false
        // Buttons let go while something else is in front are never reported here
        held.clear(); axisDir = null; stick = 0f
        app?.let { a -> a.safely { (a.current as? PlayScreen)?.onPause(); (a.stack.firstOrNull() as? ShelfHome)?.onPause() } }
        // Free the second screen so dual-screen emulators (DraStic, Azahar, melonDS) can use it.
        releaseSecondScreen()
        room.pause(true)
        app?.music?.pause()
    }

    override fun onDestroy() { room.quit(); super.onDestroy() }

    fun releaseSecondScreen() {
        second?.dismiss()
        second = null
        dualActive = false
    }

    fun mainDisplayId(): Int = mainView.display?.displayId ?: Display.DEFAULT_DISPLAY

    // ----- photo themes -----
    private var onPhoto: ((Uri) -> Unit)? = null

    fun pickPhoto(done: (Uri) -> Unit) {
        onPhoto = done
        val i = Intent(Intent.ACTION_GET_CONTENT).setType("image/*").addCategory(Intent.CATEGORY_OPENABLE)
        runCatching { startActivityForResult(Intent.createChooser(i, "Pick a picture for your theme"), 42) }
            .onFailure { app?.notify("No gallery app found") }
    }

    @Deprecated("Uses the platform API on purpose: Ryzer has no AndroidX dependency")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        val uri = data?.data
        if (requestCode == 42 && resultCode == RESULT_OK && uri != null) onPhoto?.invoke(uri)
        onPhoto = null
    }

    private fun hideSystemBars() {
        if (Build.VERSION.SDK_INT >= 30) {
            window.insetsController?.let {
                it.hide(WindowInsets.Type.systemBars())
                it.systemBarsBehavior = WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            }
        } else {
            @Suppress("DEPRECATION")
            window.decorView.systemUiVisibility = (View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or View.SYSTEM_UI_FLAG_LAYOUT_STABLE)
        }
    }

    fun secondaryDisplays(): List<Display> {
        val dm = getSystemService(Context.DISPLAY_SERVICE) as DisplayManager
        val mine = mainView.display?.displayId ?: Display.DEFAULT_DISPLAY
        return dm.getDisplays(DisplayManager.DISPLAY_CATEGORY_PRESENTATION).filter { it.displayId != mine }
    }

    fun updateDisplays() {
        val a = app ?: return
        second?.dismiss(); second = null; dualActive = false
        val disp = secondaryDisplays().firstOrNull()
        if (disp != null && !a.cfg.swapChosen) {
            // AYN Thor, AYANEO Pocket DS: a big screen on top and a small touch screen below get the 3DS layout
            fun size(d: Display) = android.util.DisplayMetrics().also { @Suppress("DEPRECATION") d.getRealMetrics(it) }
            val m = mainView.display?.let { size(it) }
            val s2 = size(disp)
            if (m != null) a.cfg.swapScreens = ScreenRoles.menusOnSecond(m.widthPixels, m.heightPixels, s2.widthPixels, s2.heightPixels, chosen = null)
        }
        if (disp != null && a.cfg.dual != "off" && resumed) {
            runCatching {
                val p = SecondScreen(this, disp, { app }, if (a.cfg.swapScreens) Role.MAIN else Role.TOP)
                room.attach(1, p.under)
                p.show()
                second = p
                dualActive = true
            }
        }
        mainView.role = if (dualActive && a.cfg.swapScreens) Role.TOP else Role.MAIN
        redraw()
    }

    fun redraw() {
        drawnAt = SystemClock.uptimeMillis()
        if (resumed) app?.let { a -> room.show(a, (a.current as? RoomScreen)?.roomState()) }
        mainView.invalidate(); second?.view?.invalidate()
    }
    fun splitScreen() = mainView.split()

    /** Draws the main screen into a PNG. */
    fun captureScreen(f: File): File? = runCatching {
        val w = mainView.width; val h = mainView.height
        if (w <= 0 || h <= 0) return null
        val bmp = android.graphics.Bitmap.createBitmap(w, h, android.graphics.Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        room.copy(0)?.let { canvas.drawBitmap(it, 0f, 0f, null) }   // the 3D picture is on a layer of its own
        mainView.draw(canvas)
        f.outputStream().use { bmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
        bmp.recycle()
        f
    }.getOrNull()

    /** Takes the screenshot a moment later, once the menu that asked for it has closed. */
    fun postScreenshot() { handler.postDelayed({ app?.let { Sharing.screenshot(it) } }, 350) }

    private val vibrator by lazy { getSystemService(Context.VIBRATOR_SERVICE) as? android.os.Vibrator }

    /** A tiny tick of rumble on button presses, for handhelds with a vibration motor. */
    fun buzz() {
        val v = vibrator ?: return
        if (!v.hasVibrator()) return
        val (ms, amp) = when (app?.cfg?.haptic) { "off" -> return; "medium" -> 20L to 140; "strong" -> 32L to 255; else -> 12L to 60 }
        runCatching {
            if (Build.VERSION.SDK_INT >= 26) v.vibrate(android.os.VibrationEffect.createOneShot(ms, amp))
            else @Suppress("DEPRECATION") v.vibrate(ms)
        }
    }

    /** Ryzer's own screen brightness (does not change the system setting). */
    fun setMenuBrightness(level: Float) {
        window.attributes = window.attributes.apply { screenBrightness = level }
    }

    // ----- input -----
    private fun action(code: Int): String? = when (code) {
        KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_W -> "up"
        KeyEvent.KEYCODE_DPAD_DOWN -> "down"
        KeyEvent.KEYCODE_DPAD_LEFT -> "left"
        KeyEvent.KEYCODE_DPAD_RIGHT -> "right"
        KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_Z -> "a"
        KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_BACK, KeyEvent.KEYCODE_ESCAPE, KeyEvent.KEYCODE_X -> "b"
        KeyEvent.KEYCODE_BUTTON_X, KeyEvent.KEYCODE_C -> "x"
        KeyEvent.KEYCODE_BUTTON_Y, KeyEvent.KEYCODE_V -> "y"
        KeyEvent.KEYCODE_BUTTON_L1, KeyEvent.KEYCODE_BUTTON_L2, KeyEvent.KEYCODE_PAGE_UP, KeyEvent.KEYCODE_Q -> "l"
        KeyEvent.KEYCODE_BUTTON_R1, KeyEvent.KEYCODE_BUTTON_R2, KeyEvent.KEYCODE_PAGE_DOWN, KeyEvent.KEYCODE_E -> "r"
        KeyEvent.KEYCODE_BUTTON_START, KeyEvent.KEYCODE_MENU, KeyEvent.KEYCODE_S -> "start"
        KeyEvent.KEYCODE_BUTTON_SELECT, KeyEvent.KEYCODE_A -> "select"
        else -> null
    }

    /** What a button does in Ryzer, or null. */
    fun button(code: Int): String? = action(code)?.let { swap(it) }

    private fun swap(a: String) = if (app?.cfg?.swapAB == true) when (a) { "a" -> "b"; "b" -> "a"; else -> a } else a

    /** Set while Settings waits for "press the button you want to use for swapping". */
    var learningSwapKey: ((Int) -> Unit)? = null

    /** Swaps what the two screens show (menu <-> info), instantly. */
    fun toggleSwap() {
        val a = app ?: return
        a.cfg.swapScreens = !a.cfg.swapScreens
        a.cfg.swapChosen = true
        a.cfg.save()
        updateDisplays()
        a.sounds.play("select")
        a.notify(if (a.cfg.swapScreens) "Screens swapped" else "Screens back to normal", 1.4f)
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        val a = app ?: return super.onKeyDown(keyCode, event)
        (a.current as? ControllerTest)?.let { it.key(keyCode, true); redraw(); return true }
        learningSwapKey?.let { learn ->
            if (keyCode != KeyEvent.KEYCODE_BACK) { learningSwapKey = null; learn(keyCode); return true }
        }
        if (event.repeatCount == 0 && (keyCode == KeyEvent.KEYCODE_BUTTON_THUMBL || keyCode == KeyEvent.KEYCODE_BUTTON_THUMBR ||
                (a.cfg.swapKey > 0 && keyCode == a.cfg.swapKey))) {
            if (a.current is PlayScreen) a.handle("a") else toggleSwap()
            return true
        }
        if (keyCode == KeyEvent.KEYCODE_BUTTON_L2 || keyCode == KeyEvent.KEYCODE_BUTTON_R2) {
            // The list itself takes neither: a trigger that is also an axis opened it a moment ago
            if (a.current is ShelfPicker) return true
            if ((a.current as? ShelfHome)?.canJump == true) { if (event.repeatCount == 0) a.handle("jump"); return true }
        }
        val act = action(keyCode)?.let { swap(it) } ?: return super.onKeyDown(keyCode, event)
        if (event.repeatCount > 0 && act !in setOf("up", "down", "left", "right")) return true
        held.add(act)
        if ("l" in held && "r" in held && act in setOf("l", "r")) {   // L + R together: quick menu
            if (a.current is PlayScreen) a.handle(act)
            else if (a.current !is QuickMenu) { a.current?.onShoulderCombo(); a.push(QuickMenu(a)) }
            return true
        }
        a.handle(act)
        return true
    }

    override fun onKeyUp(keyCode: Int, event: KeyEvent): Boolean {
        (app?.current as? ControllerTest)?.let { it.key(keyCode, false); redraw(); return true }
        val act = action(keyCode)?.let { swap(it) } ?: return super.onKeyUp(keyCode, event)
        held.remove(act)
        return true
    }

    private var stick = 0f
    private val leftTrigger = com.ryzer.os.room.Trigger(); private val rightTrigger = com.ryzer.os.room.Trigger()

    /** The right stick is Z on most pads and RX on some. */
    private fun turnStick(a: Ryzer, ev: MotionEvent) {
        val axis = if (ev.device?.getMotionRange(MotionEvent.AXIS_Z, ev.source) != null) MotionEvent.AXIS_Z else MotionEvent.AXIS_RX
        val v = stickTurn(ev.getAxisValue(axis))
        if (v == stick) return
        stick = v; a.lastInput = SystemClock.uptimeMillis()
        a.safely { a.current?.onTurn(v) }
    }

    override fun dispatchGenericMotionEvent(ev: MotionEvent): Boolean {
        val a = app
        if (a != null && ev.isFromSource(InputDevice.SOURCE_JOYSTICK) && ev.action == MotionEvent.ACTION_MOVE) {
            (a.current as? ControllerTest)?.let { t ->
                t.axes = floatArrayOf(ev.getAxisValue(MotionEvent.AXIS_X), ev.getAxisValue(MotionEvent.AXIS_Y),
                    ev.getAxisValue(MotionEvent.AXIS_Z), ev.getAxisValue(MotionEvent.AXIS_RZ),
                    maxOf(ev.getAxisValue(MotionEvent.AXIS_LTRIGGER), ev.getAxisValue(MotionEvent.AXIS_BRAKE)),
                    maxOf(ev.getAxisValue(MotionEvent.AXIS_RTRIGGER), ev.getAxisValue(MotionEvent.AXIS_GAS)))
                redraw()
                return true
            }
            turnStick(a, ev)
            // Many pads send L2 and R2 only as axes. Both are asked every time, so each knows when it was let go
            val l2 = leftTrigger.pulled(maxOf(ev.getAxisValue(MotionEvent.AXIS_LTRIGGER), ev.getAxisValue(MotionEvent.AXIS_BRAKE)))
            val r2 = rightTrigger.pulled(maxOf(ev.getAxisValue(MotionEvent.AXIS_RTRIGGER), ev.getAxisValue(MotionEvent.AXIS_GAS)))
            if ((l2 || r2) && (a.current as? ShelfHome)?.canJump == true) a.handle("jump")
            val x = ev.getAxisValue(MotionEvent.AXIS_X).let { if (abs(it) > 0.5f) it else ev.getAxisValue(MotionEvent.AXIS_HAT_X) }
            val y = ev.getAxisValue(MotionEvent.AXIS_Y).let { if (abs(it) > 0.5f) it else ev.getAxisValue(MotionEvent.AXIS_HAT_Y) }
            val dir = when {
                y < -0.5f -> "up"; y > 0.5f -> "down"; x < -0.5f -> "left"; x > 0.5f -> "right"; else -> null
            }
            if (dir != axisDir) {
                axisDir = dir
                if (dir != null) { a.handle(dir); axisRepeatAt = SystemClock.uptimeMillis() + 350 }
            }
            return true
        }
        return super.dispatchGenericMotionEvent(ev)
    }

    @Deprecated("Back is handled as the B button")
    override fun onBackPressed() { app?.handle("b") }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 1 && hasStorageAccess(this)) restart()   // 7 = Bluetooth (quick menu): nothing to restart
    }

    fun requestStorage() {
        if (Build.VERSION.SDK_INT >= 30) {
            try {
                startActivity(Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:$packageName")))
            } catch (e: ActivityNotFoundException) {
                startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION))
            }
        } else {
            requestPermissions(arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE, Manifest.permission.WRITE_EXTERNAL_STORAGE), 1)
        }
    }
}

fun hasStorageAccess(ctx: Context): Boolean =
    if (Build.VERSION.SDK_INT >= 30) Environment.isExternalStorageManager()
    else ctx.checkSelfPermission(Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED

/** UI sound effects synthesised at startup, so the APK ships no audio files. */
class Sounds(var enabled: Boolean, volume: Int, pack: String = "classic") {
    private val rate = 22050
    private val tracks = HashMap<String, AudioTrack>()
    private var vol = volume / 100f
    private var pack = pack

    init { build() }

    /** How a pack changes the classic tones: pitch, length, loudness, and square (8-bit) or clean waves. */
    private class Voice(val pitch: Float, val length: Float, val volume: Float, val square: Boolean = false)
    private val voice get() = when (pack) {
        "chiptune" -> Voice(1f, 0.8f, 1f, square = true)
        "soft" -> Voice(0.85f, 1f, 0.6f)
        "glass" -> Voice(1.5f, 0.7f, 0.5f)                  // short and airy
        "pip" -> Voice(2f, 0.5f, 0.7f)                      // tiny high pips
        "arcade" -> Voice(1.25f, 1f, 0.9f, square = true)   // punchy blips
        else -> Voice(1f, 1f, 1f)
    }

    /** Sound packs: see SOUND_PACKS. */
    fun setPack(p: String) {
        pack = p
        tracks.values.forEach { runCatching { it.release() } }
        tracks.clear()
        build()
    }

    private fun build() {
        runCatching { for (k in listOf("case", "insert", "disc", "coin")) tracks[k] = track(clickWave(k, rate).let { w -> ShortArray(w.size) { (w[it] * .5f * 32767).toInt().toShort() } }) }
        runCatching {
            mapOf(
                "move" to Triple(floatArrayOf(880f), 25, 0.12f), "select" to Triple(floatArrayOf(660f, 990f), 70, 0.2f),
                "back" to Triple(floatArrayOf(600f, 400f), 70, 0.18f), "error" to Triple(floatArrayOf(220f, 180f), 140, 0.2f),
                "boot" to Triple(floatArrayOf(220f, 330f, 440f, 660f, 880f), 700, 0.22f), "fav" to Triple(floatArrayOf(990f, 1320f), 90, 0.18f),
            ).forEach { (name, spec) ->
                val v = voice
                val f = FloatArray(spec.first.size) { spec.first[it] * v.pitch }
                tracks[name] = tone(f, (spec.second * if (name == "boot") 1f else v.length).toInt(), spec.third * v.volume, v.square)
            }
        }
    }

    private fun tone(freqs: FloatArray, ms: Int, volume: Float, square: Boolean): AudioTrack {
        val n = rate * ms / 1000
        val buf = ShortArray(n) { i ->
            val f = freqs[minOf(freqs.size - 1, i * freqs.size / n)]
            val env = minOf(1f, i / 200f) * (1 - i.toFloat() / n).let { it * it }
            val wave = sin(2 * PI * f * i / rate)
            val sample = if (square) (if (wave >= 0) 0.6 else -0.6) else wave
            (sample * env * volume * 32767).toInt().toShort()
        }
        return track(buf)
    }

    private fun track(buf: ShortArray): AudioTrack {
        val n = buf.size
        val t = AudioTrack.Builder()
            .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
            .setAudioFormat(AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT).setSampleRate(rate)
                .setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
            .setTransferMode(AudioTrack.MODE_STATIC).setBufferSizeInBytes(n * 2).build()
        t.write(buf, 0, n)
        return t
    }

    fun setVolume(v: Int) { vol = v / 100f }

    fun play(name: String) {
        if (!enabled) return
        val t = tracks[name] ?: return
        runCatching { t.stop(); t.reloadStaticData(); t.setVolume(vol); t.play() }
    }
}

/** The Home screen for the chosen layout. */
fun homeFor(app: Ryzer): Screen = when (app.cfg.homeLayout) {
    "blades" -> BladesHome(app)
    "coverflow" -> BladesHome(app, flow = true)
    "3ds" -> HomeShell(app)
    "pocketwave" -> PocketWaveHome(app)
    "snaprow" -> SnapRowHome(app)
    "classicduo" -> ClassicDuoHome(app)
    "arcade" -> ArcadeHome(app)
    "shelf" -> if (RoomHost.failed) BladesHome(app) else ShelfHome(app)
    else -> HomeScreen(app)
}
