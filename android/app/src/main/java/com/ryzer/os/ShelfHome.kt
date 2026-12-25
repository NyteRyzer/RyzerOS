package com.ryzer.os

import android.graphics.Canvas
import android.graphics.RectF
import android.os.Environment
import android.os.SystemClock
import android.util.Log
import com.ryzer.os.room.*
import kotlin.math.max

/**
 * The 4.0 Home: your games stand in their cases on 3D shelves. The room itself is drawn by [ShelfRoom] on a layer
 * underneath; this decides what stands where, handles the buttons and draws the flat words on top.
 */
class ShelfHome(app: Ryzer) : Screen(app), RoomScreen {
    companion object {
        val TABS = listOf("CONTINUE", "SYSTEMS", "COLLECTIONS", "ANDROID", "TOOLS")
        private const val ANDROID = 3
        const val TOOLS = 4
        private const val ARRIVE = 550L     // the camera needs this long to reach a phone or tablet
        private const val BAR = 42f         // the tabs
        private const val HINTS = 38f
    }

    override val title = "Home"
    override val needsRedraw get() = false
    private val kid get() = app.cfg.kidMode
    private val art get() = app.ctx.room.art(app)
    private val ui = android.os.Handler(android.os.Looper.getMainLooper())

    /** One shelf: games, or tools. Without either it is the empty shelf of a new library. */
    private class Shelf(val id: String, val tab: Int, val name: String, val games: List<Game>, val tools: List<Tile>, val faceOut: Boolean)
    private var shelves = emptyList<Shelf>()
    private lateinit var nav: ShelfNav
    private var largest = 1
    /** Set once you press something; until then Home stays on its first shelf while the library is still being read. */
    private var moved = false
    private var paused: Game? = null

    private var items = emptyList<ShelfItems>()
    private var version = 0
    private var stale = false       // covers were looked at since the shelves were last filled
    private var filledAt = 0L
    private var news = false        // the bell carries a tag

    override var isNight = false; private set
    private var yaw = 0f
    private var beforeApp = -1      // the app L or R was pressed on, inside a device
    private var beforeTab = -1      // the shelf L or R was pressed on
    private var state: RoomState? = null
    private var stateOf = emptyList<Any?>()

    private val shelf get() = shelves[nav.row]
    private val game: Game? get() = shelf.games.getOrNull(nav.index)
    /** The phone or tablet whose screen is open, up close. */
    private var inside = false
    private var insideAt = 0L
    private val onTablet get() = tool?.kind == "tablet"
    private val onDevice get() = tool?.let { it.kind == "tablet" || it.kind == "phone" } ?: false
    private val tablet = art.deviceGrid(true, 0)
    private val phone = art.deviceGrid(false, 0)
    private val grid get() = if (onTablet) tablet else phone
    private var deviceApps = mapOf<Boolean, List<AndroidApp>>()
    private var deviceTurn = -1
    private val apps get() = deviceApps[onTablet].orEmpty()
    private val chosenApp get() = if (inside) apps.getOrNull(grid.index) else null

    private val tool: Tile? get() = shelf.tools.getOrNull(nav.index)
    private val empty get() = shelf.games.isEmpty() && shelf.tools.isEmpty()

    // ----- what stands where -----

    private var counted = -1
    private val order get() = app.cfg.shelfOrder
    private fun inOrder(games: List<Game>): List<Game> {
        val st = app.state
        return arrange(games, order, { app.title(it) }, { g -> when (order) { "last" -> st.lastPlayed[g.key] ?: 0L; "most" -> st.playtime(g.key); else -> (st.ratings[g.key] ?: 0).toLong() } }, { art.item(it).base })
    }

    /** [look]: also look for covers that changed. */
    fun rebuild(look: Boolean = true) {
        // Its box is turned around: the same game stays there until it is turned back, see onResume
        if (::nav.isInitialized && app.stack.any { it is BoxBack }) { fill(); return }
        val began = SystemClock.uptimeMillis()
        val st = app.state
        paused = app.suspendedGame()
        val out = ArrayList<Shelf>()
        fun find(keys: Iterable<String>) = app.visible(keys.mapNotNull { Library.find(app.systems, it) })
        fun add(id: String, tab: Int, name: String, games: List<Game>, faceOut: Boolean = false) {
            // Two of the same can only come from your own lists, which are short
            if (games.isNotEmpty()) out += Shelf(id, tab, name, if (games.size > 500) games else games.distinctBy { it.key }, emptyList(), faceOut)
        }
        fun shown(tile: String) = tile !in app.cfg.hiddenTiles
        val all = app.allGames()

        val recent = if (shown("continue")) recentKeys(paused?.key, find(st.upNext).map { it.key }, find(st.recent).map { it.key }) else listOfNotNull(paused?.key)
        add("recent", 0, "Recently played", recent.mapNotNull { Library.find(app.systems, it) }, true)
        add("pinned", 0, "Pinned", find(st.pins), true)
        for (s in sortedSystems(app)) add("system:${s.id}", 1, s.name, inOrder(app.visible(s.games)))
        if (shown("favorites")) add("favorites", 2, "Favorites", find(st.favorites))
        if (shown("foryou") && all.size >= 3) add("foryou", 2, "For You", listOfNotNull(if (shown("gotd")) gameOfTheDay(app) else null) + forYou(app), true)
        if (shown("smart")) for ((id, name, games) in smartCollections(app)) add("smart:$id", 2, name, games)
        if (shown("collection")) for (name in st.collections.keys) add("collection:$name", 2, name, app.visible(collectionGames(app, name)))
        if (shown("played")) add("played", 2, "Most played", find(st.times.entries.filter { it.value > 0 }.sortedByDescending { it.value }.map { it.key }))
        if (shown("added")) { add("added", 2, "New", find(newest)); findNewest(all) }
        if (all.isEmpty()) for (t in 0..2) out += Shelf("empty$t", t, "Add your games", emptyList(), emptyList(), true)
        val android = app.cfg.showApps && !kid && shown("apps")
        if (android) out += Shelf("android", ANDROID, "Android", emptyList(), listOf(Tile("tablet", "Android games"), Tile("phone", "Android apps")), true)
        val tools = toolTiles(app).filter { it.kind != "apps" && (it.kind == "settings" || shown(it.kind)) } + listOf(Tile("notifications", "Alerts"), Tile("wrapped", "Wrapped"), Tile("profile", "Profile"))
        out += Shelf("tools", TOOLS, "Tools", emptyList(), tools, true)

        shelves = out
        largest = app.systems.maxOfOrNull { it.games.size }?.coerceAtLeast(1) ?: 1
        val rows = out.map { s -> ShelfRow(s.id, s.tab, s.name, if (s.tools.isEmpty()) s.games.map { it.key } else s.tools.map { "tool:" + it.kind + it.label },
            jumpMarks(s.games.map { app.title(it) }, if (s.tab == 1) order else "name"), s.faceOut) }
        if (!::nav.isInitialized || !moved) nav = ShelfNav(rows) else nav.update(rows)
        if (!onDevice) inside = false
        fill()
        if (look) art.prepare(out.map { it.games }, nav.row) { stale = true }
        if (all.size != counted) { counted = all.size; Log.i("RyzerRoom", "SHELVES ${all.size} games ${SystemClock.uptimeMillis() - began} ms") }
    }

    private var newest = emptyList<String>()
    private var newestOf = 0

    /** File dates come from the storage, which is slow for thousands of games: they are read in the background. */
    private fun findNewest(all: List<Game>) {
        val of = System.identityHashCode(all.firstOrNull()) * 31 + all.size
        if (all.isEmpty() || of == newestOf) return
        newestOf = of
        var found = emptyList<String>()
        app.runInBackground({ found = all.map { it to it.file.lastModified() }.sortedByDescending { it.second }.take(60).map { it.first.key } }) {
            newest = found; rebuild(); app.ctx.redraw()
        }
    }

    /** Puts the cases on the shelves, with what is known about their covers by now. */
    private fun fill() {
        news = Notifs.unread() > 0
        stale = false; filledAt = SystemClock.uptimeMillis(); version++
        val a = art
        deviceTurn = AndroidApps.turn; deviceApps = listOf(true, false).associateWith { AndroidApps.list(app, it) }
        tablet.update(deviceApps[true]!!.map { it.key }); phone.update(deviceApps[false]!!.map { it.key })
        items = shelves.map { s -> ShelfItems(s.name, if (s.tools.isEmpty()) s.games.map { g -> a.item(g).let { if (s.id == "recent" && g == paused) it.opened() else it } } else s.tools.map { if (s.tab == ANDROID) a.device(it.kind == "tablet", deviceTurn, it.label) else a.tool(it.kind, it.label, it.kind == "notifications" && news) }, s.faceOut,
            if (app.cfg.shelfConsoles) s.id.removePrefix("system:").takeIf { it != s.id } else null, if (app.cfg.shelfLabels && s.games.isNotEmpty()) labelOf(s) else null) }
    }

    /** Long names would be tiny on the card. */
    private fun labelOf(s: Shelf) = if (s.name.length <= 15) s.name else app.systems.firstOrNull { "system:${it.id}" == s.id }?.short ?: s.name

    override fun onResume() { yaw = 0f; rebuild(); lightNow(); findApps() }

    private fun findApps() { if (shelves.any { it.tab == ANDROID }) AndroidApps.load(app) { fill(); app.ctx.redraw() } }

    private fun lightNow() { isNight = nightNow(app.cfg.shelfLight, java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)) }

    override fun update(dt: Float) {
        lightNow()
        lookForArt()
        if (deviceTurn != AndroidApps.turn && shelves.any { it.tab == ANDROID }) stale = true
        if (news != Notifs.unread() > 0) stale = true
        if (stale && SystemClock.uptimeMillis() - filledAt > 700) { if (order == "colour") rebuild(look = false) else fill(); app.ctx.redraw() }
    }

    private var wasScraping = false
    private var lookedAt = 0L

    /** New artwork appears while you watch it being downloaded. */
    private fun lookForArt() {
        val now = SystemClock.uptimeMillis()
        if (Scraper.running == wasScraping && !(wasScraping && now - lookedAt > 5000)) return
        wasScraping = Scraper.running; lookedAt = now
        art.prepare(shelves.map { it.games }, nav.row) { stale = true }
    }

    /** The only screen shows the shelf, so what the top screen would say goes in a strip. */
    private val single get() = !app.ctx.dualActive && !app.ctx.splitScreen() && SystemClock.uptimeMillis() - app.topShownAt > 1500
    private val widgets get() = shelf.tab == TOOLS || app.cfg.topScreen == "widgets"
    private val headerEnd get() = if (single) 112f else 80f

    private val decor get() = Decor(app.cfg.shelfWood, app.cfg.shelfWall)
    /** The colour behind the words. */
    val wall get() = decor.lit(night)

    override fun roomState(): RoomState {
        val h = app.logicalH; val hero = if (widgets) null else items[nav.row].items.getOrNull(nav.index)
        val back = if (yaw != 0f) game?.let { art.backId(it) } else null
        val now = listOf(version, nav.row, nav.index, hero, yaw, isNight, headerEnd, h, app.ctx.splitScreen(), app.cfg.swapScreens, app.animationsOn, inside, back, decor)
        state?.let { if (now == stateOf) return it }
        stateOf = now
        return RoomState(version, items, nav.row, nav.index, hero, yaw, if (isNight) 1f else 0f, headerEnd / h, HINTS / h, inside,
            app.ctx.splitScreen(), app.cfg.swapScreens, !app.animationsOn, back = back, decor = decor).also { state = it }
    }

    // ----- buttons and touch -----

    fun showTab(n: Int) { moved = true; inside = false; if (!nav.showTab(n)) app.sounds.play("error") else app.sounds.play("move") }

    /** Ryzer went to the background. */
    fun onPause() { surprise = null }

    override fun onShoulderCombo() {
        if (inside) { if (beforeApp >= 0) grid.select(beforeApp); beforeApp = -1; return }
        if (beforeTab in shelves.indices) nav.select(beforeTab, nav.placeOn(beforeTab)); beforeTab = -1
    }

    override fun handle(a: String) {
        moved = true; surprise = null
        if (inside) { handleInside(a); return }
        when (a) {
            "left", "right", "up", "down", "l", "r" -> {
                if (a == "l" || a == "r") beforeTab = nav.row
                if (nav.move(a, SystemClock.uptimeMillis())) app.sounds.play("move")
            }
            "a" -> open()
            "start" -> game.let { g -> when {
                g != null && g == paused && shelf.id == "recent" -> app.quitSuspended()
                kid -> KidMode.unlock(app)
                onDevice -> deviceOptions()
                g != null -> { app.sounds.play("select"); app.push(BoxBack(app, this, g, shelf.id.takeIf { it.startsWith("collection:") }?.removePrefix("collection:"))) }
                else -> app.push(settingsMenu(app))
            } }
            "select" -> if (!kid) app.push(settingsMenu(app))
            "x" -> random()
            "y" -> app.openSearch()
            "jump" -> pickShelf()
        }
    }

    // ----- every shelf at once -----

    val row get() = nav.row
    val canJump get() = !inside && places().size > 1
    fun places() = shelves.mapIndexedNotNull { i, s -> if (s.games.isEmpty() || s.tab !in 1..2) null else
        ShelfPlace(i, s.name, s.games.size, app.systems.firstOrNull { "system:${it.id}" == s.id }, when { s.id == "favorites" -> "star"; s.id == "added" -> "recent"; s.id == "played" -> "controller"; else -> "folder" }) }
    fun goToShelf(i: Int) { if (i in shelves.indices) { moved = true; inside = false; nav.select(i, nav.placeOn(i)) } }
    private fun pickShelf() { if (canJump) { app.sounds.play("select"); app.push(ShelfPicker(app, this)) } }

    private fun open() {
        app.sounds.play("select")
        val g = game; val t = tool
        when {
            g != null && g == paused -> app.resumeSuspended()
            g != null -> app.launch(g)
            t == null -> addGames()
            onDevice -> enter()
            t.kind == "notifications" -> app.push(NotificationsScreen(app))
            t.kind == "wrapped" -> app.push(WrappedScreen(app))
            t.kind == "profile" -> if (kid) KidMode.unlock(app) else app.push(profileMenu(app))
            t.kind == "random" -> random()
            else -> openTile(app, t)
        }
    }

    private fun enter() {
        inside = true; insideAt = SystemClock.uptimeMillis()
        if (app.animationsOn) ui.postDelayed({ app.ctx.redraw() }, ARRIVE + 20)
    }

    /** Buttons while a device's own screen is open. */
    private fun handleInside(a: String) {
        when (a) {
            "b" -> { inside = false; app.sounds.play("back") }
            "a" -> chosenApp?.let { app.sounds.play("select"); AndroidApps.open(app, it) }
            "start" -> chosenApp?.let { appOptions(it) } ?: deviceOptions()
            "select" -> app.push(settingsMenu(app))
            "y" -> app.openSearch()
            else -> { if (a == "l" || a == "r") beforeApp = grid.index; if (grid.move(a)) app.sounds.play("move") }
        }
    }

    private fun appOptions(a: AndroidApp) {
        val games = onTablet
        fun put(place: String?, said: String) { app.pop(); AndroidApps.put(app, a, place); fill(); app.notify(said) }
        app.push(Menu(app, a.label, listOf(
            Item("Open", select = { app.pop(); AndroidApps.open(app, a) }),
            if (games) Item("Move to the phone", "Shows it with your apps instead of your games.", select = { put("app", "${a.label} is on the phone now") })
            else Item("Move to the tablet", "Shows it with your games instead of your apps.", select = { put("game", "${a.label} is on the tablet now") }),
            Item("Hide here", "It stays installed. Bring it back with START on the phone or tablet.", select = { put("hidden", "${a.label} is hidden") }),
            Item("App info", "Android's own page: storage, permissions, uninstall.", select = { app.pop(); runCatching {
                app.ctx.startActivity(android.content.Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, android.net.Uri.parse("package:${a.pkg}"))) } }))))
    }

    private fun deviceOptions() {
        val hidden = AndroidApps.hidden(app)
        app.push(Menu(app, tool?.label ?: "Android", listOf(Item("Open", select = { app.pop(); if (!inside) enter() })) +
            hidden.map { a -> Item("Show ${a.label} again", "You hid this app from the shelf.", select = { app.pop(); AndroidApps.put(app, a, null); fill(); app.notify("${a.label} is back") }) }))
    }

    override fun onSwipe(toRight: Boolean): Boolean {
        if (!inside) return false
        if (grid.move(if (toRight) "l" else "r")) app.sounds.play("move")
        return true
    }

    private fun addGames() {
        if (kid) { KidMode.unlock(app); return }
        app.push(FolderPicker(app, Environment.getExternalStorageDirectory()) { f ->
            if (app.cfg.romDirs.isEmpty()) app.cfg.romDirs.addAll(Library.defaultRomDirs())
            if (f.path !in app.cfg.romDirs) app.cfg.romDirs.add(f.path)
            app.cfg.save(); app.rescan()
        })
    }

    private var surprise: Game? = null

    /** Chooses [g] on its system's shelf. Returns false if it isn't there. */
    fun goTo(g: Game): Boolean {
        val row = shelves.indexOfFirst { it.id == "system:${g.system.id}" }; val i = shelves.getOrNull(row)?.games?.indexOf(g) ?: -1
        if (i < 0) return false
        moved = true; inside = false; nav.select(row, i)
        return true
    }

    /** The camera travels to a random game first; any button on the way there keeps you on the shelf. */
    private fun random() {
        val g = app.allGames().randomOrNull() ?: run { app.sounds.play("error"); app.notify("No games found yet"); return }
        app.notify("Surprise! ${app.title(g)}")
        if (!app.animationsOn || !goTo(g)) { app.launch(g); return }
        surprise = g
        ui.postDelayed({ if (surprise === g && app.current === this) { surprise = null; app.launch(g) } }, 1100)
    }

    override fun onTap(x: Float, y: Float, w: Float, h: Float) {
        moved = true; surprise = null
        if (y < headerEnd || y > h - HINTS) return
        if (inside) { val r = screen(w, h); if (!r.contains(x, y)) { inside = false; app.sounds.play("back") }; return }
        val (row, i) = app.ctx.room.pick(x / w, y / h) ?: run { if (empty) open(); return }
        if (row !in shelves.indices || i >= max(shelves[row].games.size, shelves[row].tools.size)) return
        if (row == nav.row && i == nav.index) open() else { nav.select(row, i); app.sounds.play("move") }
    }

    override fun onTopDrag(dx: Float, phase: Int): Boolean {
        if (widgets || empty) return false
        yaw = if (phase == 2) 0f else dx * .012f
        return true
    }

    /** All the way over shows the back, or nearly. */
    override fun onTurn(x: Float) { if (!empty) { yaw = x * 2.967f; app.ctx.redraw() } }

    // ----- flat words on top -----

    private val night get() = if (isNight) 1f else 0f
    private val ink get() = ShelfInk.textOn(wall)
    private val dim get() = ShelfInk.dimOn(wall)
    private val accent get() = ShelfInk.accentOn(th.rawAccent, wall)
    /** On the dark bars, which are dark by day too. */
    private val barAccent get() = ShelfInk.accent(th.rawAccent, 1f)
    private val onBar = 0xFFF2E9DE.toInt()

    override fun hints(): List<Pair<String, String>> = when {
        inside -> listOf("L/R" to "Page", "B" to "Back", "START" to "Options", "A" to "Open")
        empty -> listOf("L/R" to "Tabs", "A" to "Add games")
        tool != null -> listOf("L/R" to "Tabs", "X" to "Random", "Y" to "Search", "A" to "Open")
        else -> listOf("L/R" to "Tabs", "START" to if (paused != null && game == paused && shelf.id == "recent") "Quit" else if (kid) "Unlock" else "Options",
            "X" to "Random", "Y" to "Search", "A" to if (game != null && game == paused) "Resume" else "Play")
    }

    override fun draw(c: Canvas, w: Float, h: Float) {
        drawTabs(c, w)
        val n = if (inside) apps.size else max(shelf.games.size, shelf.tools.size)
        val status = when {
            app.scanning -> "Scanning..."
            Scraper.running -> "Artwork ${Scraper.checked}/${Scraper.total}"
            n == 0 -> ""
            inside -> "${grid.index + 1} of $n"
            else -> "${nav.index + 1} of $n"
        }
        if (canJump) app.hit(RectF(0f, BAR + 2, w * .6f, headerEnd)) { pickShelf() }
        val y = if (single) 80f else 46f; val soft = withAlpha(onBar, .7f)
        var right = if (status.isEmpty()) w - 18 else G.text(c, status, w - 18, y + 3, 20f, soft, align = 'r').left - 12
        if (canJump && nav.tab in 0..2) {   // the way to the list of all shelves
            val words = Skin.text(c, "GO TO", right - 6, y + 2, 18f, soft, align = 'r'); val key = RectF(words.left - 39, y + 4, words.left - 7, y + 24)
            Skin.parallelogram(c, key, withAlpha(onBar, .2f), 5f); Skin.text(c, "L2", key.centerX(), y + 4, 17f, onBar, align = 'c')
            app.hit(RectF(key.left - 8, y - 4, right, y + 32)) { pickShelf() }; right = key.left - 14
        }
        if (single && !empty) {
            val name = chosenApp?.label ?: game?.let { app.title(it) } ?: tool?.label ?: ""
            val lw = label(c, game?.system?.short ?: TABS[shelf.tab], 16f, 50f, 20f, w * .4f, barAccent)
            Skin.text(c, name, lw + 12, 44f, 34f, onBar, maxW = RoomSkin.battery(c, app, w - 18, 49f, onBar, ShelfInk.bar(night)) - lw - 12)
            G.text(c, shelf.name + (game?.let { "  ·  " + lineFor(it) } ?: ""), 18f, y + 3, 20f, soft, maxW = right - 18)
        } else G.text(c, chosenApp?.label ?: if (onDevice) tool!!.label else shelf.name, 18f, y, 26f, onBar, isBold = true, maxW = right - 18)
        if (empty) {
            val lines = G.wrap(if (kid) "No games yet. Ask a grown-up to add some." else "Put games in ROMs/<system>, or press A to pick the folder they are in.", 26f, w * .8f)
            lines.forEachIndexed { i, l -> G.text(c, l, w / 2, h * .36f + i * 30, 26f, ink, align = 'c') }
        }
        if (inside && (!app.animationsOn || SystemClock.uptimeMillis() - insideAt >= ARRIVE)) {
            val r = screen(w, h); val g = grid
            AndroidApps.drawScreen(c, app, r, onTablet, apps, g, true, barAccent)
            AndroidApps.cells(r, g).forEachIndexed { k, cell ->
                val i = g.page * g.size + k
                if (i < apps.size) app.hit(cell) { if (g.index == i) handle("a") else { g.select(i); app.sounds.play("move") } }
            }
        }
        drawHints(c, w, h)
    }

    /** Where the device's screen is once the camera is close to it. */
    private fun screen(w: Float, h: Float) = deviceScreen(if (onTablet) Cases.TABLET else Cases.PHONE, w / h, headerEnd / h, HINTS / h)
        .let { RectF(it.left * w, it.top * h, it.right * w, it.bottom * h) }

    /** A slanted label in the accent colour. Returns its right edge. */
    private fun label(c: Canvas, s: String, x: Float, y: Float, size: Float, room: Float, col: Int = accent): Float {
        val tw = Skin.measure(s.uppercase(), size).coerceAtMost(room - 28)
        val r = RectF(x, y, x + tw + 28, y + size * 1.3f)
        Skin.parallelogram(c, r, col, 7f)
        Skin.text(c, s.uppercase(), x + 14, y + size * .1f, size, ShelfInk.onAccent(col), maxW = tw + 1)
        return r.right
    }

    private fun drawTabs(c: Canvas, w: Float) {
        G.rect(c, RectF(0f, 0f, w, headerEnd - 4), ShelfInk.bar(night))
        val there = shelves.map { it.tab }.distinct().sorted()
        var size = 23f; var pad = 0f
        fun widths() = there.map { Skin.measure(TABS[it], size) }
        while (size > 13f && widths().sum() + there.size * 26 > w - 12) size -= .5f
        val ws = widths(); pad = ((w - 12 - ws.sum()) / there.size).coerceAtMost(90f)
        var x = (w - ws.sum() - pad * there.size) / 2
        for ((i, t) in there.withIndex()) {
            val r = RectF(x, 0f, x + ws[i] + pad, BAR); val on = t == nav.tab
            if (on) Skin.parallelogram(c, r, barAccent, 10f)
            Skin.text(c, TABS[t], r.centerX(), BAR / 2 - size * .54f, size, if (on) ShelfInk.onAccent(barAccent) else withAlpha(onBar, .78f), align = 'c')
            app.hit(r) { if (t != nav.tab) showTab(t) }
            x = r.right
        }
    }

    internal fun drawHints(c: Canvas, w: Float, h: Float, hints: List<Pair<String, String>> = hints()) {
        G.rect(c, RectF(0f, h - HINTS, w, h), ShelfInk.bar(night))
        var x = w - 14
        for ((key, what) in hints.reversed()) {
            val r = Skin.text(c, what.uppercase(), x, h - 30, 20f, onBar, align = 'r')
            val kw = max(24f, Skin.measure(key, 18f) + 16)
            val k = RectF(r.left - 7 - kw, h - 29, r.left - 7, h - 9)
            if (k.left < 4) break
            Skin.parallelogram(c, k, barAccent, 6f)
            Skin.text(c, key, k.centerX(), h - 29, 18f, ShelfInk.onAccent(barAccent), align = 'c')
            app.hit(RectF(k.left - 4, h - HINTS, r.right + 4, h)) { app.handle(if (key == "L/R") "r" else key.lowercase()) }
            x = k.left - 14
        }
    }

    private fun lineFor(g: Game): String {
        val last = app.state.lastPlayed[g.key]
        return when {
            g == paused -> Suspend.label(app.state.suspendedAt, System.currentTimeMillis())
            g.key in app.state.upNext -> "Up next in your queue"
            shelf.id == "foryou" && nav.index == 0 && "gotd" !in app.cfg.hiddenTiles -> "Game of the day"
            last != null -> "Last played ${agoText(last)}" + if (single) ", ${formatDuration(app.state.playtime(g.key))} in all" else ""
            else -> "Not played yet"
        }
    }

    override fun drawTop(c: Canvas, w: Float, h: Float) {
        drawAvatar(c, app, th, 32f, 30f, 16f)
        val now = System.currentTimeMillis()
        var x = Skin.text(c, TimeText.clock(now, app.cfg.clock24), w - 18, 13f, 30f, ink, align = 'r').left - 14
        x = RoomSkin.battery(c, app, x, 17f, ink, wall)
        val news = Notifs.unread()
        if (news > 0) x = Skin.text(c, "$news NEW", x, 18f, 22f, accent, align = 'r').left - 14
        Skin.text(c, greeting(app), 57f, 14f, 27f, ink, maxW = x - 67)
        if (widgets) { Widgets.drawFlat(c, app, th, w, h); return }
        if (onDevice) { deviceTop(c, w, h); return }
        val g = game ?: return
        if (w < h * 1.2f) {   // the case fills a narrow screen, so only its name fits
            val lw = label(c, g.system.short, 16f, 54f, 20f, w * .4f)
            Skin.text(c, app.title(g), lw + 12, 48f, 34f, ink, maxW = w - lw - 30)
            return
        }
        val left = w * .54f; val room = w - left - 20
        label(c, g.system.name, left, 88f, 20f, room)
        var size = 46f; val name = app.title(g).uppercase()
        fun lines() = SkinMath.twoLines(name, room) { Skin.measure(it, size) }
        while (size > 32f && (lines().size > 2 || lines().any { Skin.measure(it, size) > room })) size -= 2f
        var y = 122f
        for (l in lines().take(2)) { Skin.text(c, l, left, y, size, ink, maxW = room); y += size * .88f }
        y += 12
        G.text(c, lineFor(g), left + 2, y, 22f, dim, maxW = room); y += 38
        for ((what, value, on) in meters(g)) {
            Skin.text(c, what, left, y, 19f, ink); Skin.text(c, value, left + room, y, 19f, ink, align = 'r')
            val sw = room / 16   // slants that fit into each other
            for (i in 0 until 16) Skin.parallelogram(c, RectF(left + i * sw, y + 24, left + (i + 1) * sw + 2, y + 34), if (i < on) accent else withAlpha(ink, .18f), 5f)
            y += 48
        }
    }

    /** The top screen next to the phone or tablet. */
    private fun deviceTop(c: Canvas, w: Float, h: Float) {
        val a = chosenApp; val narrow = w < h * 1.2f
        val left = if (narrow) 16f else w * .56f; val room = w - left - 20; var y = if (narrow) 54f else 88f
        label(c, "Android", left, y, 20f, room); y += 34
        var size = 42f; val name = (a?.label ?: tool!!.label).uppercase()
        fun lines() = SkinMath.twoLines(name, room) { Skin.measure(it, size) }
        while (size > 28f && (lines().size > 2 || lines().any { Skin.measure(it, size) > room })) size -= 2f
        for (l in lines().take(2)) { Skin.text(c, l, left, y, size, ink, maxW = room); y += size * .88f }
        y += 12
        G.text(c, if (!AndroidApps.loaded) "Looking for apps..." else if (a != null) (if (onTablet) "Game" else "App") else plural(apps.size, if (onTablet) "game" else "app"), left + 2, y, 22f, dim)
        if (a != null && !narrow) AndroidApps.icon(app, a)?.let { c.drawBitmap(it, null, RectF(left + 2, y + 40, left + 98, y + 136), G.bitmapPaint) }
    }

    private fun meters(g: Game): List<Triple<String, String, Int>> {
        val st = app.state; val time = st.playtime(g.key)
        if (time > 0) {
            val stars = st.ratings[g.key] ?: 0
            return listOf(Triple("PLAYED", formatDuration(time), SkinMath.segmentsOn(time.toDouble(), (st.times.values.maxOrNull() ?: 0L).toDouble())),
                Triple("RATING", if (stars > 0) "$stars / 5" else "Not rated", SkinMath.segmentsOn(stars.toDouble(), 5.0)))
        }
        val n = shelf.games.size; val played = shelf.games.count { st.playtime(it.key) > 0 }
        return listOf(Triple("GAMES ON THIS SHELF", "$n", SkinMath.segmentsOn(n.toDouble(), max(n, largest).toDouble())),
            Triple("PLAYED", "$played / $n", SkinMath.segmentsOn(played.toDouble(), n.toDouble())))
    }

    init { lightNow(); rebuild(); findApps() }   // last, so everything above is set
}
