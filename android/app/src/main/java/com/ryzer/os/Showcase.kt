package com.ryzer.os

/**
 * Opens screens by name, so the screenshot workflow (tools/screenshots) can show each part of
 * Ryzer without tapping through menus. Steps are separated by commas: "notices,notifications".
 */
object Showcase {
    fun open(app: Ryzer, spec: String) {
        for (step in spec.split(',').map { it.trim() }.filter { it.isNotEmpty() }) {
            val name = step.substringBefore(':')
            val arg = step.substringAfter(':', "")
            val sys = app.systems.firstOrNull { it.id == arg }
            when (name) {
                "home" -> app.goHome()
                "games" -> sys?.let { app.push(GameList(app, it.name, it.games, it)) }
                "foryou" -> app.push(GameList(app, "For You", null, source = "foryou"))
                "themes" -> app.push(ThemePicker(app))
                "studio" -> app.push(ThemeStudio(app, app.theme))
                "stats" -> app.push(StatsScreen(app))
                "notifications" -> app.push(NotificationsScreen(app))
                "tools" -> app.push(toolsMenu(app))
                "settings" -> app.push(settingsMenu(app))
                "quick" -> app.push(QuickMenu(app))
                "calendar" -> app.push(PlayCalendar(app))
                "snake" -> app.push(SnakeGame(app))
                "2048" -> app.push(Game2048(app))
                "roulette" -> app.push(Roulette(app, app.allGames()))
                "battery" -> app.push(BatteryInfo(app))
                "profile" -> app.push(profileMenu(app))
                "whatsnew" -> app.push(Message(app, "What's new in Ryzer OS ${BuildInfo.version}", WHATS_NEW))
                "notices" -> {
                    Notifs.ryzer("Library updated", "Found 4 new games.", banner = false)
                    Notifs.ryzer("Theme unlocked: Gold Trophy", "Find it in Themes. Earned with your milestones.", banner = false)
                    Notifs.ryzer("Timer done", "Your 30 minute timer finished.", banner = false)
                    Notifs.ryzer("Milestone unlocked: On a Roll", "Play 7 days in a row", banner = false)
                }
                "clearsystem" -> {   // the emulator's own notifications ("Configure keyboard"...)
                    Notifs.list.filter { !it.fromRyzer }.forEach { Notifs.dismiss(it) }
                }
                "playtest" -> {   // a stand-in "emulator" (any app) on one screen, Now Playing on the other
                    val game = app.allGames().firstOrNull { it.system.id !in DualPlay.DUAL_SYSTEMS } ?: return
                    val (gameD, panelD) = DualPlay.displays(app, game) ?: return
                    app.ctx.releaseSecondScreen()
                    DualPlay.begin(game, arg, gameD, panelD)
                    DualPlay.open(app, game, panelD)
                    app.ctx.packageManager.getLaunchIntentForPackage(arg)?.let {
                        app.ctx.startActivity(it.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK), DualPlay.optionsFor(gameD))
                    }
                }
                "updatetest" -> Updater.check(app, manual = true, force = true)
                "wrapped" -> app.push(WrappedScreen(app))
                "checkup" -> app.push(Message(app, "Library check-up", libraryCheckup(app)))
                "cover" -> sys?.games?.firstOrNull()?.let { app.push(CoverViewer(app, it)) }
                "banner" -> Notifs.ryzer("Milestone unlocked: Marathon", "Play 3 hours in one day")
                "boot" -> app.current?.let { app.push(BootScreen(app, it, arg.toFloatOrNull() ?: 1f)) }
                "perf" -> perf(app)
                "icons" -> app.push(IconSheet(app))
                "info" -> sys?.games?.firstOrNull()?.let { app.push(GameInfo(app, it)) }
                "album" -> app.push(AlbumScreen(app))
                "wizard" -> app.push(SetupWizard(app).apply { rerun = true })
                "bulk" -> (app.current as? GameList)?.showSelect(arg.toIntOrNull() ?: 3)
                "style" -> app.push(StylePicker(app).apply { sel = arg.toIntOrNull() ?: 0 })
                "paused" -> app.allGames().firstOrNull()?.let {   // as if you had left this game a moment ago
                    app.state.suspendedKey = it.key; app.state.suspendedAt = System.currentTimeMillis(); app.applyHomeLayout() }
                "menu" -> GameMenu.show(app)            // after "paused": as if you had pressed Home in that game
                "menusetup" -> app.push(MenuSetup(app))
                "doodlepad" -> { sampleDoodle(app); app.push(DoodleScreen(app)) }
                "doodled" -> sampleDoodle(app)
                "widgets" -> { app.cfg.topScreen = "widgets"; Widgets.randomPick = app.allGames().firstOrNull() }
                "thor" -> thorShots(app, arg.ifEmpty { "screen" })
                "search" -> app.push(universalSearch(app, arg))
                "tab" -> when (val home = app.stack.firstOrNull()) {
                    is BladesHome -> { home.rebuild(); home.showTab(arg.toIntOrNull() ?: 0) }
                    is ShelfHome -> { home.rebuild(); home.showTab(arg.toIntOrNull() ?: 0) }
                }
                "play" -> {     // play:snes:1.4 holds the start of a game at that moment; the game isn't started
                    val home = app.stack.firstOrNull() as? ShelfHome; val g = app.systems.firstOrNull { it.id == arg.substringBefore(':') }?.games?.firstOrNull()
                    if (home != null && g != null) { home.goTo(g); app.push(PlayScreen(app, home, g, arg.substringAfter(':').toFloatOrNull() ?: 1.4f)) }
                }
                "back" -> (app.stack.firstOrNull() as? ShelfHome)?.let { home -> sys?.games?.firstOrNull()?.let { g -> home.goTo(g); app.push(BoxBack(app, home, g, null)) } }
                "offer" -> app.push(ShelfOffer(app))
                "room" -> com.ryzer.os.room.Decor.ROOMS.getOrNull(arg.toIntOrNull() ?: 0)?.decor?.let { app.cfg.shelfWood = it.wood; app.cfg.shelfWall = it.wall }
                "myshelf" -> if (app.stack.firstOrNull() is ShelfHome) app.push(ShelfEditor(app))
                "shelves" -> (app.stack.firstOrNull() as? ShelfHome)?.let { app.push(ShelfPicker(app, it)) }
                "marks" -> { app.state.favorites.addAll(app.allGames().take(3).map { it.key }.filter { it !in app.state.favorites }); app.allGames().drop(1).take(2).forEach { app.state.status[it.key] = "beaten" }; app.stack.firstOrNull()?.onResume() }
                "roomfail" -> app.ctx.room.fail(app, "asked for by a test")
                "light" -> { app.cfg.shelfLight = arg; app.stack.firstOrNull()?.onResume() }
            }
        }
    }

    /** A little house under the sun, for the doodle pad's screenshots. */
    private fun sampleDoodle(app: Ryzer) {
        val s = Doodle.strokes(app); s.clear()
        fun line(vararg p: Float) { s.begin(p[0], p[1]); for (i in 2 until p.size step 2) s.add(p[i], p[i + 1]) }
        fun ring(x: Float, y: Float, r: Float) = line(*FloatArray(50) { i -> val a = (i / 2) * 6.2832f / 24
            if (i % 2 == 0) x + r * kotlin.math.cos(a) else y + r * 1.78f * kotlin.math.sin(a) })
        line(0.05f, 0.85f, 0.95f, 0.85f); line(0.3f, 0.85f, 0.3f, 0.5f, 0.55f, 0.5f, 0.55f, 0.85f); line(0.26f, 0.53f, 0.425f, 0.24f, 0.59f, 0.53f)
        line(0.39f, 0.85f, 0.39f, 0.66f, 0.46f, 0.66f, 0.46f, 0.85f); ring(0.8f, 0.25f, 0.06f)
        for (k in 0 until 8) { val a = k * 0.7854f; val cx = kotlin.math.cos(a); val cy = kotlin.math.sin(a) * 1.78f
            line(0.8f + cx * 0.075f, 0.25f + cy * 0.075f, 0.8f + cx * 0.1f, 0.25f + cy * 0.1f) }
        Doodle.changed(app, save = true)
    }

    /**
     * Times Home: draws both screens of Blades, of the Classic 3DS Home and of each console style (in its own theme)
     * 120 times each into an off-screen 640x480 canvas and writes the average ms per frame to RyzerOS/perf.txt.
     */
    private fun perf(app: Ryzer) {
        val cfg = app.cfg
        val out = java.io.File(app.home, "perf.txt")
        // render() draws the top of the stack: time Home only when nothing is open over it
        if (app.stack.size != 1) { out.writeText("PERF skipped: a screen is open over Home\n"); return }
        val saved = Triple(cfg.uiStyle, cfg.homeLayout, app.theme)
        val home = app.stack[0]
        val c = android.graphics.Canvas(android.graphics.Bitmap.createBitmap(640, 480, android.graphics.Bitmap.Config.ARGB_8888))
        fun time(style: String, layout: String, theme: Theme = saved.third): Double {
            cfg.uiStyle = style; cfg.homeLayout = layout; app.theme = theme; app.applyHomeLayout()
            var t = 0f
            // update() too, so pulses, glints and easing run as they do on a device
            fun frame() { t += 1 / 30f; app.stack.firstOrNull()?.update(1 / 30f); app.render(c, Role.TOP, 640f, 480f, 1 / 30f, t); app.render(c, Role.MAIN, 640f, 480f, 1 / 30f, t) }
            repeat(10) { frame() }   // warm the caches
            val start = System.nanoTime()
            repeat(120) { frame() }
            return (System.nanoTime() - start) / 1e6 / 120
        }
        val times = LinkedHashMap<String, Double>()
        try {
            times["blades"] = time("blades", "blades"); times["classic"] = time("classic", "3ds")
            for (id in listOf("pocketwave", "snaprow", "classicduo", "arcade", "twinlens")) Styles.byId(id).look.let { times[id] = time("blades", it.home, app.themes[it.theme] ?: saved.third) }
        } finally {   // put back the settings and the very same Home (its tab and selection), even if drawing failed
            cfg.uiStyle = saved.first; cfg.homeLayout = saved.second; app.theme = saved.third
            app.stack[0] = home
        }
        out.writeText("PERF " + times.entries.joinToString(" ") { (k, v) -> "%s=%.2f".format(java.util.Locale.US, k, v) } + "\n")
    }

    /**
     * Draws the current screen at the AYN Thor's sizes, off-screen: the menu on its 1240x1080 bottom screen and the
     * top-screen view on its 1920x1080 main screen (Ryzer's 3DS layout there). Saved to RyzerOS/thor/<name>-*.png.
     */
    private fun thorShots(app: Ryzer, name: String) {
        val dir = java.io.File(app.home, "thor").apply { mkdirs() }
        fun shot(role: Role, pw: Int, ph: Int, file: String) {
            val bmp = android.graphics.Bitmap.createBitmap(pw, ph, android.graphics.Bitmap.Config.ARGB_8888)
            val c = android.graphics.Canvas(bmp)
            val lh = app.logicalH
            val scale = ph / lh
            c.scale(scale, scale)
            app.render(c, role, pw / scale, lh, 1 / 30f, 1f)
            java.io.File(dir, file).outputStream().use { bmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
            bmp.recycle()
        }
        shot(Role.MAIN, 1240, 1080, "$name-bottom.png")
        shot(Role.TOP, 1920, 1080, "$name-top.png")
    }
}
