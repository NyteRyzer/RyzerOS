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
                "widgets" -> { app.cfg.topScreen = "widgets"; Widgets.randomPick = app.allGames().firstOrNull() }
                "thor" -> thorShots(app, arg.ifEmpty { "screen" })
                "search" -> app.push(universalSearch(app, arg))
                "tab" -> (app.stack.firstOrNull() as? BladesHome)?.let { it.rebuild(); it.showTab(arg.toIntOrNull() ?: 0) }
            }
        }
    }

    /**
     * Times Home: draws both screens of Blades Home and of the Classic 3DS Home 120 times each
     * into an off-screen 640x480 canvas and writes the average ms per frame to RyzerOS/perf.txt.
     */
    private fun perf(app: Ryzer) {
        val cfg = app.cfg
        val out = java.io.File(app.home, "perf.txt")
        // render() draws the top of the stack: time Home only when nothing is open over it
        if (app.stack.size != 1) { out.writeText("PERF skipped: a screen is open over Home\n"); return }
        val saved = cfg.uiStyle to cfg.homeLayout
        val home = app.stack[0]
        val c = android.graphics.Canvas(android.graphics.Bitmap.createBitmap(640, 480, android.graphics.Bitmap.Config.ARGB_8888))
        fun time(style: String, layout: String): Double {
            cfg.uiStyle = style; cfg.homeLayout = layout; app.applyHomeLayout()
            var t = 0f
            // update() too, so pulses, glints and easing run as they do on a device
            fun frame() { t += 1 / 30f; app.stack.firstOrNull()?.update(1 / 30f); app.render(c, Role.TOP, 640f, 480f, 1 / 30f, t); app.render(c, Role.MAIN, 640f, 480f, 1 / 30f, t) }
            repeat(10) { frame() }   // warm the caches
            val start = System.nanoTime()
            repeat(120) { frame() }
            return (System.nanoTime() - start) / 1e6 / 120
        }
        val (blades, classic) = try {
            time("blades", "blades") to time("classic", "3ds")
        } finally {   // put back the settings and the very same Home (its tab and selection), even if drawing failed
            cfg.uiStyle = saved.first; cfg.homeLayout = saved.second
            app.stack[0] = home
        }
        out.writeText("PERF blades=%.2f classic=%.2f\n".format(java.util.Locale.US, blades, classic))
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
