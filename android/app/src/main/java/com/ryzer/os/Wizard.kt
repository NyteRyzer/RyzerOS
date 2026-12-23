package com.ryzer.os

import android.graphics.Canvas
import android.graphics.RectF
import android.os.Environment
import kotlin.math.min

/**
 * First-start setup (3.3): your name, where your games are, which emulators to use, the Home layout and a theme.
 * B goes back a step, START skips to the end. Shown once on new installs; Settings > "Run setup again" reopens it.
 */
class SetupWizard(app: Ryzer) : Menu(app, "Welcome to Ryzer OS", emptyList()) {
    private val steps = listOf("NAME", "FOLDERS", "EMULATORS", "LAYOUT", "THEME", "DONE")
    private var step = 0
    private val cfg = app.cfg

    init { load() }

    override fun onResume() {
        if (cfg.setupDone && step == 0 && app.current === this && !rerun) app.pop()   // config reloaded as an existing user
        else load()
    }

    /** Opened from Settings: don't close just because setup was done before. */
    var rerun = false

    private fun go(d: Int) {
        step = (step + d).coerceIn(0, steps.size - 1); sel = 0; load(); app.sounds.play(if (d > 0) "select" else "back")
    }

    private fun next() = Item("Next", "On to the next step.", select = { go(1) })

    private fun load() {
        items = when (steps[step]) {
            "NAME" -> listOf(
                Item("Your name", "Shown on Home and in your profile.", value = { cfg.userName.ifEmpty { "Not set" } }, select = {
                    app.push(Keyboard(app, "Your name", cfg.userName, 20) { cfg.userName = it; cfg.save() }) }),
                next())
            "FOLDERS" -> {
                val dirs = cfg.romDirs.ifEmpty { Library.defaultRomDirs() }
                dirs.map { d -> Item(d, if (cfg.romDirs.isEmpty()) "Found automatically." else "A folder you added. A: remove it.", select = {
                    if (cfg.romDirs.isNotEmpty()) { cfg.romDirs.remove(d); cfg.save(); load() } }) } +
                    Item("+ Add a folder", "Pick the folder that holds your games (one subfolder per system, like ROMs/gba).", select = {
                        app.push(FolderPicker(app, Environment.getExternalStorageDirectory()) { f ->
                            if (cfg.romDirs.isEmpty()) cfg.romDirs.addAll(Library.defaultRomDirs())
                            if (f.path !in cfg.romDirs) cfg.romDirs.add(f.path)
                            cfg.save(); app.rescan { load() }
                        }) }) +
                    next()
            }
            "EMULATORS" -> {
                val systems = app.systems.filter { it.games.isNotEmpty() }
                val rows = systems.map { s ->
                    val installed = Launcher.choices(app, s).filter { it.second }
                    if (installed.isNotEmpty()) Item(s.name, "A: choose which emulator plays ${s.short} games.",
                        value = { Launcher.label(app, Launcher.chosen(app, s)) }, select = { app.push(EmulatorPicker(app, s)) })
                    else {
                        val pkg = s.emulators.firstNotNullOfOrNull { Launcher.emulator(app, it)?.components?.firstOrNull()?.substringBefore('/') }
                        Item(s.name, "No ${s.short} emulator installed. A: get one from the store.", value = { "Get one" },
                            select = { pkg?.let { openStore(app, it) } ?: app.notify("No store link for ${s.short}") })
                    }
                }
                (if (rows.isEmpty()) listOf(Item("No games found yet", "Add your games to a folder from the last step, then come back here from Settings > Run setup again."))
                else rows) + next()
            }
            "LAYOUT" -> (if (rerun) listOf(Item("Keep my current look", "Your Home, theme, boot animation and sounds stay as they are.", select = { go(1) })) else emptyList()) +
                Styles.ALL.map { s ->   // a first setup has no look of your own to keep yet; a later one does
                Item(s.name, s.help, value = { if (cfg.consoleStyle == s.id) "Chosen" else "" }, select = { app.applyStyle(s.id, keep = rerun); go(1) })
            }
            "THEME" -> listOf(
                Item("Theme", "Colours, wallpaper and style. A: browse them all.", value = { app.theme.name }, select = { app.push(ThemePicker(app)) }),
                next())
            else -> listOf(Item("Start playing", "All set. You can change any of this later in Settings.", select = { finish() }))
        }
        sel = sel.coerceIn(0, (items.size - 1).coerceAtLeast(0))
    }

    private fun finish() {
        cfg.setupDone = true; cfg.save()
        app.notify("Welcome, ${cfg.userName.ifEmpty { "player" }}!")
        app.applyHomeLayout()
        app.rescan()
        if (app.current === this) app.pop()
    }

    override fun handle(a: String) {
        when (a) {
            "b" -> if (step > 0) go(-1)
            "start" -> if (steps[step] != "DONE") { step = steps.size - 1; sel = 0; load() } else finish()
            else -> super.handle(a)
        }
    }

    override fun drawTop(c: Canvas, w: Float, h: Float) {
        G.topBar(c, app, th, "Setup", w)
        val shown = steps.size - 1   // DONE isn't counted
        val label = if (steps[step] == "DONE") "All set" else "Step ${step + 1} of $shown"
        Skin.text(c, label.uppercase(), w / 2, 70f, 22f, th.c("accent"), align = 'c')
        Skin.segments(c, w * 0.2f, 104f, w * 0.6f, 10f, step.coerceAtMost(shown), shown, th.c("accent"), withAlpha(th.c("text_dim"), 0.25f))
        val style = if (steps[step] == "LAYOUT") Styles.ALL.firstOrNull { it.name == current()?.label } else null
        if (style != null) {   // see each style before you pick it
            val ph = h - 262; val pw = min(w - 80, ph * 1.6f)
            StylePreview.draw(c, app, RectF(w / 2 - pw / 2, 126f, w / 2 + pw / 2, 126f + ph), style)
            Skin.text(c, style.name.uppercase(), w / 2, h - 124, 36f, th.c("text"), align = 'c', maxW = w - 40)
            current()?.let { G.wrap(it.help, 20f, w - 60).take(1).forEach { l -> G.text(c, l, w / 2, h - 74, 20f, th.c("text_dim"), align = 'c') } }
            G.text(c, "B: back  ·  START: skip setup", w / 2, h - 40, 18f, th.c("text_dim"), align = 'c')
            return
        }
        val head = mapOf("NAME" to "WHO'S PLAYING?", "FOLDERS" to "WHERE ARE YOUR GAMES?", "EMULATORS" to "PICK YOUR EMULATORS",
            "LAYOUT" to "CHOOSE YOUR HOME", "THEME" to "MAKE IT YOURS", "DONE" to "READY")[steps[step]] ?: ""
        Skin.text(c, head, w / 2, h / 2 - 50, 46f, th.c("text"), align = 'c', maxW = w - 40)
        current()?.let { G.wrap(it.help, 22f, w - 80).take(3).forEachIndexed { i, l -> G.text(c, l, w / 2, h / 2 + 14 + i * 26, 22f, th.c("text_dim"), align = 'c') } }
        G.text(c, "B: back  ·  START: skip setup", w / 2, h - 40, 18f, th.c("text_dim"), align = 'c')
    }

    override fun hints() = listOf("START" to "Skip", "B" to "Back", "A" to "Select")
}
