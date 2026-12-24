package com.ryzer.os

import android.content.Intent
import android.graphics.Canvas
import android.graphics.Path
import android.graphics.RectF
import android.provider.Settings
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

internal fun plural(n: Int, w: String) = "$n $w${if (n == 1) "" else "s"}"

/** Smart collection tile label -> id, filled in by homeTiles. */
private val smartIds = HashMap<String, String>()

class Tile(val kind: String, val label: String, val sub: String = "", val color: Int? = null,
           val system: GameSystem? = null, val game: Game? = null, val note: String = "")

fun drawIcon(c: Canvas, kind: String, cx: Float, cy: Float, s: Float, color: Int) {
    when (kind) {
        "favorites" -> { val p = Path(); for (k in 0 until 10) { val r = if (k % 2 == 0) s else s * 0.45f
            val a = Math.toRadians(-90.0 + k * 36); val x = cx + r * cos(a).toFloat(); val y = cy + r * sin(a).toFloat()
            if (k == 0) p.moveTo(x, y) else p.lineTo(x, y) }; p.close(); G.path(c, p, color) }
        "recent" -> { G.ring(c, cx, cy, s, color, 4f); G.line(c, cx, cy, cx, cy - s * 0.6f, color, 4f); G.line(c, cx, cy, cx + s * 0.45f, cy, color, 4f) }
        "search" -> { G.ring(c, cx - s * 0.2f, cy - s * 0.2f, s * 0.6f, color, 4f); G.line(c, cx + s * 0.22f, cy + s * 0.22f, cx + s * 0.8f, cy + s * 0.8f, color, 6f) }
        "settings" -> { for (k in 0 until 8) { val a = Math.toRadians(k * 45.0)
            G.line(c, cx, cy, cx + s * cos(a).toFloat(), cy + s * sin(a).toFloat(), color, 7f) }
            G.circle(c, cx, cy, s * 0.7f, color); G.circle(c, cx, cy, s * 0.3f, 0xFF000000.toInt()) }
        "themes" -> { G.ring(c, cx, cy, s, color, 4f)
            listOf(0xFFFF5050, 0xFF50C8FF, 0xFFFFD23C, 0xFF78E678).forEachIndexed { k, col -> val a = Math.toRadians(-135.0 + k * 70)
                G.circle(c, cx + s * 0.5f * cos(a).toFloat(), cy + s * 0.5f * sin(a).toFloat(), s * 0.2f, col.toInt()) } }
        "apps" -> for (i in 0 until 3) for (j in 0 until 3) G.rect(c, RectF(cx - s + i * s * 0.7f, cy - s + j * s * 0.7f,
            cx - s + i * s * 0.7f + s * 0.5f, cy - s + j * s * 0.7f + s * 0.5f), color, 3f)
        "device" -> { val r = RectF(cx - s * 0.6f, cy - s, cx + s * 0.6f, cy + s); G.outline(c, r, color, 4f, 6f); G.circle(c, cx, cy + s * 0.7f, 3f, color) }
        "random" -> { val r = RectF(cx - s * 0.8f, cy - s * 0.8f, cx + s * 0.8f, cy + s * 0.8f); G.outline(c, r, color, 4f, 8f)
            listOf(-0.4f to -0.4f, 0.4f to 0.4f, 0f to 0f, 0.4f to -0.4f, -0.4f to 0.4f).forEach { (dx, dy) -> G.circle(c, cx + dx * s, cy + dy * s, 4f, color) } }
        "continue" -> { val p = Path(); p.moveTo(cx - s * 0.5f, cy - s * 0.8f); p.lineTo(cx - s * 0.5f, cy + s * 0.8f); p.lineTo(cx + s * 0.8f, cy); p.close(); G.path(c, p, color) }
        "played", "stats" -> for (i in 0 until 3) { val bh = s * (0.6f + 0.5f * i); G.rect(c, RectF(cx - s + i * s * 0.7f, cy + s - bh, cx - s + i * s * 0.7f + s * 0.5f, cy + s), color, 2f) }
        "added" -> { G.ring(c, cx, cy, s, color, 4f); G.line(c, cx - s * 0.5f, cy, cx + s * 0.5f, cy, color, 5f); G.line(c, cx, cy - s * 0.5f, cx, cy + s * 0.5f, color, 5f) }
        "gotd" -> { G.ring(c, cx, cy, s, color, 4f); G.text(c, "1", cx, cy - s * 0.7f, s * 1.6f, color, align = 'c', isBold = true) }
        "foryou" -> { val p = Path(); p.moveTo(cx, cy + s * 0.8f)
            p.cubicTo(cx - s * 1.4f, cy - s * 0.2f, cx - s * 0.5f, cy - s * 1.2f, cx, cy - s * 0.35f)
            p.cubicTo(cx + s * 0.5f, cy - s * 1.2f, cx + s * 1.4f, cy - s * 0.2f, cx, cy + s * 0.8f); G.path(c, p, color) }
        "smart" -> { G.outline(c, RectF(cx - s, cy - s * 0.7f, cx + s, cy + s * 0.7f), color, 4f, 6f)
            G.line(c, cx - s * 0.5f, cy, cx - s * 0.1f, cy + s * 0.35f, color, 4f); G.line(c, cx - s * 0.1f, cy + s * 0.35f, cx + s * 0.6f, cy - s * 0.35f, color, 4f) }
        "tools" -> { G.line(c, cx - s * 0.7f, cy + s * 0.7f, cx + s * 0.4f, cy - s * 0.4f, color, 7f); G.ring(c, cx + s * 0.5f, cy - s * 0.5f, s * 0.4f, color, 4f) }
        "collection" -> for (i in 0 until 3) G.outline(c, RectF(cx - s + i * 6, cy - s * 0.7f + i * 6, cx + s * 0.6f + i * 6, cy + s * 0.5f + i * 6), color, 3f, 4f)
        // 3.3 menu glyphs
        "star" -> drawIcon(c, "favorites", cx, cy, s, color)
        "gear" -> drawIcon(c, "settings", cx, cy, s, color)
        "palette" -> drawIcon(c, "themes", cx, cy, s, color)
        "chart" -> drawIcon(c, "stats", cx, cy, s, color)
        "grid" -> drawIcon(c, "apps", cx, cy, s, color)
        "wifi" -> { val w = max(2f, s * 0.22f)
            for (k in 1..3) { val rr = s * 0.4f * k; c.drawArc(RectF(cx - rr, cy + s * 0.6f - rr, cx + rr, cy + s * 0.6f + rr), 225f, 90f, false, G.strokePaint(color, w)) }
            G.circle(c, cx, cy + s * 0.6f, w, color) }
        "bluetooth" -> { val w = max(2f, s * 0.2f); val p = Path()
            p.moveTo(cx - s * 0.5f, cy - s * 0.45f); p.lineTo(cx + s * 0.45f, cy + s * 0.45f); p.lineTo(cx, cy + s * 0.9f); p.lineTo(cx, cy - s * 0.9f)
            p.lineTo(cx + s * 0.45f, cy - s * 0.45f); p.lineTo(cx - s * 0.5f, cy + s * 0.45f); G.path(c, p, color, filled = false, w = w) }
        "moon" -> { val p = Path(); p.addCircle(cx, cy, s * 0.85f, Path.Direction.CW)
            val cut = Path(); cut.addCircle(cx + s * 0.45f, cy - s * 0.3f, s * 0.7f, Path.Direction.CW); p.op(cut, Path.Op.DIFFERENCE); G.path(c, p, color) }
        "sun" -> { G.circle(c, cx, cy, s * 0.45f, color)
            for (k in 0 until 8) { val a = Math.toRadians(k * 45.0); G.line(c, cx + s * 0.65f * cos(a).toFloat(), cy + s * 0.65f * sin(a).toFloat(),
                cx + s * cos(a).toFloat(), cy + s * sin(a).toFloat(), color, max(2f, s * 0.15f)) } }
        "controller" -> { val r = RectF(cx - s, cy - s * 0.5f, cx + s, cy + s * 0.55f); G.rect(c, r, color, s * 0.45f)
            val ink = 0xFF000000.toInt(); G.rect(c, RectF(cx - s * 0.7f, cy - s * 0.08f, cx - s * 0.25f, cy + s * 0.08f), ink)
            G.rect(c, RectF(cx - s * 0.55f, cy - s * 0.23f, cx - s * 0.4f, cy + s * 0.23f), ink)
            G.circle(c, cx + s * 0.45f, cy - s * 0.1f, s * 0.11f, ink); G.circle(c, cx + s * 0.65f, cy + s * 0.1f, s * 0.11f, ink) }
        "folder" -> { val p = Path(); p.moveTo(cx - s, cy - s * 0.6f); p.lineTo(cx - s * 0.2f, cy - s * 0.6f); p.lineTo(cx, cy - s * 0.35f)
            p.lineTo(cx + s, cy - s * 0.35f); p.lineTo(cx + s, cy + s * 0.7f); p.lineTo(cx - s, cy + s * 0.7f); p.close(); G.path(c, p, color) }
        "bell" -> { val p = Path(); p.moveTo(cx - s * 0.75f, cy + s * 0.5f); p.quadTo(cx - s * 0.6f, cy - s * 0.9f, cx, cy - s * 0.85f)
            p.quadTo(cx + s * 0.6f, cy - s * 0.9f, cx + s * 0.75f, cy + s * 0.5f); p.close(); G.path(c, p, color); G.circle(c, cx, cy + s * 0.72f, s * 0.2f, color) }
        "info" -> { G.ring(c, cx, cy, s, color, max(2f, s * 0.18f)); G.circle(c, cx, cy - s * 0.45f, s * 0.13f, color)
            G.line(c, cx, cy - s * 0.15f, cx, cy + s * 0.55f, color, max(2f, s * 0.22f)) }
        "camera" -> { G.rect(c, RectF(cx - s, cy - s * 0.5f, cx + s, cy + s * 0.7f), color, s * 0.2f)
            G.rect(c, RectF(cx - s * 0.35f, cy - s * 0.75f, cx + s * 0.35f, cy - s * 0.4f), color, 2f); G.circle(c, cx, cy + s * 0.1f, s * 0.38f, 0xFF000000.toInt()) }
        "music" -> { G.circle(c, cx - s * 0.45f, cy + s * 0.55f, s * 0.3f, color); G.circle(c, cx + s * 0.55f, cy + s * 0.4f, s * 0.3f, color)
            val w = max(2f, s * 0.18f); G.line(c, cx - s * 0.17f, cy + s * 0.55f, cx - s * 0.17f, cy - s * 0.7f, color, w)
            G.line(c, cx + s * 0.83f, cy + s * 0.4f, cx + s * 0.83f, cy - s * 0.85f, color, w); G.line(c, cx - s * 0.17f, cy - s * 0.7f, cx + s * 0.83f, cy - s * 0.85f, color, w * 1.6f) }
        "volume" -> { val p = Path(); p.moveTo(cx - s, cy - s * 0.3f); p.lineTo(cx - s * 0.5f, cy - s * 0.3f); p.lineTo(cx, cy - s * 0.8f)
            p.lineTo(cx, cy + s * 0.8f); p.lineTo(cx - s * 0.5f, cy + s * 0.3f); p.lineTo(cx - s, cy + s * 0.3f); p.close(); G.path(c, p, color)
            c.drawArc(RectF(cx - s * 0.2f, cy - s * 0.6f, cx + s * 0.8f, cy + s * 0.6f), -50f, 100f, false, G.strokePaint(color, max(2f, s * 0.15f))) }
        "power" -> { val w = max(2f, s * 0.2f); c.drawArc(RectF(cx - s * 0.8f, cy - s * 0.7f, cx + s * 0.8f, cy + s * 0.9f), -60f, 300f, false, G.strokePaint(color, w))
            G.line(c, cx, cy - s, cx, cy, color, w) }
        "display" -> { G.outline(c, RectF(cx - s, cy - s * 0.65f, cx + s, cy + s * 0.45f), color, max(2f, s * 0.18f), 3f)
            G.line(c, cx - s * 0.4f, cy + s * 0.8f, cx + s * 0.4f, cy + s * 0.8f, color, max(2f, s * 0.18f)) }
        "battery" -> { G.outline(c, RectF(cx - s, cy - s * 0.45f, cx + s * 0.75f, cy + s * 0.45f), color, max(2f, s * 0.15f), 3f)
            G.rect(c, RectF(cx + s * 0.8f, cy - s * 0.2f, cx + s, cy + s * 0.2f), color); G.rect(c, RectF(cx - s * 0.8f, cy - s * 0.27f, cx + s * 0.2f, cy + s * 0.27f), color) }
        "person" -> { G.circle(c, cx, cy - s * 0.4f, s * 0.42f, color); val p = Path(); p.addArc(RectF(cx - s * 0.85f, cy + s * 0.1f, cx + s * 0.85f, cy + s * 1.5f), 180f, 180f); G.path(c, p, color) }
        "home" -> { val p = Path(); p.moveTo(cx, cy - s); p.lineTo(cx + s, cy); p.lineTo(cx + s * 0.65f, cy); p.lineTo(cx + s * 0.65f, cy + s * 0.8f)
            p.lineTo(cx - s * 0.65f, cy + s * 0.8f); p.lineTo(cx - s * 0.65f, cy); p.lineTo(cx - s, cy); p.close(); G.path(c, p, color) }
        "notes" -> { G.outline(c, RectF(cx - s * 0.75f, cy - s, cx + s * 0.75f, cy + s), color, max(2f, s * 0.16f), 3f)
            for (k in -1..1) G.line(c, cx - s * 0.4f, cy + k * s * 0.45f, cx + s * (if (k == 1) 0.05f else 0.4f), cy + k * s * 0.45f, color, max(2f, s * 0.14f)) }
        "clock" -> drawIcon(c, "recent", cx, cy, s, color)
        "refresh" -> { val w = max(2f, s * 0.2f); c.drawArc(RectF(cx - s * 0.8f, cy - s * 0.8f, cx + s * 0.8f, cy + s * 0.8f), 30f, 290f, false, G.strokePaint(color, w))
            val p = Path(); p.moveTo(cx + s * 0.95f, cy - s * 0.15f); p.lineTo(cx + s * 0.4f, cy - s * 0.25f); p.lineTo(cx + s * 0.8f, cy - s * 0.75f); p.close(); G.path(c, p, color) }
        "brightness" -> drawIcon(c, "sun", cx, cy, s, color)
    }
}

/** Today's pick: the same game all day, favouring ones you haven't played yet. */
fun gameOfTheDay(app: Ryzer): Game? {
    val all = app.allGames()
    if (all.isEmpty()) return null
    val fresh = all.filter { (app.state.launches[it.key] ?: 0) == 0 }.ifEmpty { all }
    return fresh.sortedBy { it.key }[(today().hashCode() and 0x7fffffff) % fresh.size]
}

fun greeting(app: Ryzer): String {
    val hour = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)
    val part = when (hour) { in 5..11 -> "Good morning"; in 12..17 -> "Good afternoon"; in 18..22 -> "Good evening"; else -> "Up late" }
    return if (app.cfg.userName.isNotBlank()) "$part, ${app.cfg.userName}" else part
}

/**
 * Recommendations: unplayed games from the systems you play most and rate highest,
 * plus well-rated games you haven't opened in a while.
 */
fun forYou(app: Ryzer): List<Game> {
    val st = app.state
    val sysScore = HashMap<String, Double>()
    for ((k, secs) in st.times) Library.find(app.systems, k)?.let { g -> sysScore[g.system.id] = (sysScore[g.system.id] ?: 0.0) + secs / 3600.0 + 1 }
    for ((k, r) in st.ratings) Library.find(app.systems, k)?.let { g -> sysScore[g.system.id] = (sysScore[g.system.id] ?: 0.0) + r }
    val week = 7 * 86_400_000L
    val day = today()
    var shift = 1; repeat(day.length) { shift *= 31 }     // (key + day).hashCode() without joining thousands of texts
    val lastPlayed = HashMap<String, Long>()
    for ((k, t, _) in st.sessions) if (k !in lastPlayed) lastPlayed[k] = t
    return app.allGames().map { g ->
        val played = (st.launches[g.key] ?: 0) > 0
        var score = sysScore[g.system.id] ?: 0.0
        if (!played) score += 3
        if (g.key in st.favorites) score += 2
        st.ratings[g.key]?.let { if (it >= 4 && System.currentTimeMillis() - (lastPlayed[g.key] ?: 0) > 2 * week) score += it }
        if (st.status[g.key] == "beaten" || st.status[g.key] == "completed") score -= 6
        // A stable daily shuffle so the list changes a little every day
        score += ((g.key.hashCode() * shift + day.hashCode()) and 0xff) / 255.0 * 2
        g to score
    }.sortedByDescending { it.second }.take(30).map { it.first }
}

/** Built-in smart collections: id, name, games. Empty ones are left out. */
fun smartCollections(app: Ryzer): List<Triple<String, String, List<Game>>> {
    val st = app.state
    val all = app.allGames()
    return listOf(
        Triple("playing", "Now Playing", all.filter { st.status[it.key] == "playing" }),
        Triple("backlog", "Backlog", all.filter { st.status[it.key] == "backlog" }),
        Triple("top", "Top Rated", all.filter { (st.ratings[it.key] ?: 0) >= 4 }.sortedByDescending { st.ratings[it.key] ?: 0 }),
        Triple("unplayed", "Never Played", all.filter { (st.launches[it.key] ?: 0) == 0 }),
        Triple("new", "New This Week", all.filter { st.isNew(it.key) }),
        Triple("forgotten", "Forgotten Favorites", ListOps.forgotten(st.favorites, st.lastPlayed, System.currentTimeMillis(), 60)
            .mapNotNull { Library.find(app.systems, it) }.let { app.visible(it) }),
    ).filter { it.third.isNotEmpty() }
}

/** Tiles the Home tile editor can switch off. */
val EDITABLE_TILES = listOf("continue" to "Continue", "gotd" to "Game of the Day", "foryou" to "For You", "smart" to "Smart collections",
    "favorites" to "Favorites", "recent" to "Recent", "played" to "Most Played", "added" to "New", "collection" to "Your collections",
    "apps" to "Apps", "random" to "Surprise", "search" to "Search", "stats" to "Stats", "tools" to "Tools", "themes" to "Themes",
    "settings" to "Settings", "device" to "Device")

fun tileEditor(app: Ryzer) = Menu(app, "Home tiles", EDITABLE_TILES.map { (k, name) ->
    Item(name, value = { if (k in app.cfg.hiddenTiles) "Hidden" else "Shown" }, change = {
        if (k == "settings") app.notify("Settings stays on Home (it's how you get back here)")
        else { if (!app.cfg.hiddenTiles.remove(k)) app.cfg.hiddenTiles += k; app.cfg.save() }
    })
}, "Choose which tiles appear on Home. Systems are shown or hidden in Settings > Library.")

/** Everything Home shows, in order. Shared by the 3DS, ribbon and grid layouts. */
fun homeTiles(app: Ryzer): List<Tile> = buildTiles(app).filter { it.kind == "system" || it.kind == "pinned" || it.kind == "suspended" || it.kind !in app.cfg.hiddenTiles }

private fun buildTiles(app: Ryzer): List<Tile> {
    val st = app.state
    val out = ArrayList<Tile>()
    val recent = app.visible(st.recent.mapNotNull { Library.find(app.systems, it) })
    // The game you left open comes first, as a paused card: A resumes it, START quits it
    val paused = app.suspendedGame()
    paused?.let { g ->
        out += Tile("suspended", app.title(g), app.title(g), g.system.color, g.system, g,
            note = "${Suspend.label(st.suspendedAt, System.currentTimeMillis())}. A: resume  ·  START: quit the game.")
    }
    recent.firstOrNull()?.takeIf { it != paused }?.let { g ->
        out += Tile("continue", "Continue", app.title(g), game = g, system = g.system,
            note = "Resume ${app.title(g)} (${g.system.short}). Played ${formatDuration(st.playtime(g.key))}.")
    }
    for (g in st.pins.mapNotNull { Library.find(app.systems, it) }) {
        out += Tile("pinned", app.title(g), g.system.short, g.system.color, g.system, g,
            note = "Pinned to Home. ${g.system.name}, played ${formatDuration(st.playtime(g.key))}. Unpin it in the game's options (START).")
    }
    gameOfTheDay(app)?.let { g ->
        out += Tile("gotd", "Game of the Day", app.title(g), g.system.color, g.system, g,
            note = "Today's pick: ${app.title(g)} (${g.system.name}). A new suggestion every day, favouring games you haven't tried.")
    }
    if (app.allGames().size >= 3) out += Tile("foryou", "For You", "Picked for you", note = "Recommendations from the systems you play most and the games you rate highest.")
    for ((id, name, games) in smartCollections(app)) out += Tile("smart", name, plural(games.size, "game"), note = "Smart collection: fills itself from your ratings, status and play history.").also { smartIds[name] = id }
    val favs = app.visible(st.favorites.mapNotNull { Library.find(app.systems, it) }).size
    out += Tile("favorites", "Favorites", plural(favs, "game"), note = "Games you starred with X.")
    out += Tile("recent", "Recent", plural(recent.size, "game"), note = "Your recently played games.")
    val played = st.times.count { it.value > 0 }
    if (played > 0) out += Tile("played", "Most Played", plural(played, "game"), note = "Your games ranked by play time.")
    if (app.allGames().isNotEmpty()) out += Tile("added", "New", "Recently added", note = "The newest games on your storage.")
    for ((name, keys) in st.collections) out += Tile("collection", name, plural(keys.size, "game"), note = "Your collection. Add games from any game's options (START).")
    for (s in sortedSystems(app)) {
        if (s.games.isEmpty() && app.cfg.hideEmpty) continue
        out += Tile("system", s.short, plural(app.visible(s.games).size, "game"), s.color, s,
            note = listOf(s.demand, s.note, "Emulator: " + Launcher.label(app, Launcher.chosen(app, s))).filter { it.isNotEmpty() }.joinToString(". "))
    }
    return out + toolTiles(app)
}

/** The tiles that don't depend on the library. */
fun toolTiles(app: Ryzer): List<Tile> {
    val kid = app.cfg.kidMode; val st = app.state; val out = ArrayList<Tile>()
    if (app.cfg.showApps && !kid) out += Tile("apps", "Apps", "Android apps", note = "Launch any app on your device, like a console home screen.")
    out += Tile("random", "Surprise", "Random game", note = "Can't decide? Launch a random game from your library.")
    out += Tile("search", "Search", "All systems", note = "Find any game by name.")
    out += Tile("stats", "Stats", "${st.streak()} day streak", note = "Play time, a 7-day activity chart, session history, top games and milestones.")
    out += Tile("tools", "Tools", "Games & gadgets", note = "Snake, 2048, Game Roulette, play calendar, stats card, screenshots, timer, controller test and battery info.")
    if (!kid) {
        out += Tile("themes", "Themes", "${app.themes.size} themes", note = "Pick a theme, design your own, or turn any photo into a theme.")
        out += Tile("settings", "Settings", "Ryzer", note = "Emulators, ROM folders, dual screen, display, sound and controls.")
        out += Tile("device", "Device", "Android settings", note = "Open the Android settings app (Wi-Fi, Bluetooth, performance mode).")
    }
    return out
}

/** What happens when a Home tile is chosen (any layout). */
fun openTile(app: Ryzer, t: Tile) {
    when (t.kind) {
        "continue", "pinned", "gotd" -> t.game?.let { app.launch(it) }
        "suspended" -> app.resumeSuspended()
        "system" -> t.system?.let { app.push(GameList(app, it.name, it.games, it)) }
        "favorites" -> app.push(GameList(app, "Favorites", null, source = "favorites"))
        "recent" -> app.push(GameList(app, "Recently Played", null, source = "recent"))
        "played" -> app.push(GameList(app, "Most Played", null, source = "played"))
        "added" -> app.push(GameList(app, "Recently Added", null, source = "added"))
        "collection" -> app.push(GameList(app, t.label, null, source = "collection:${t.label}"))
        "foryou" -> app.push(GameList(app, "For You", null, source = "foryou"))
        "smart" -> app.push(GameList(app, t.label, null, source = "smart:${smartIds[t.label] ?: "top"}"))
        "tools" -> app.push(toolsMenu(app))
        "stats" -> app.push(StatsScreen(app))
        "apps" -> app.push(AppsScreen(app))
        "random" -> app.openRandom()
        "search" -> app.openSearch()
        "themes" -> app.push(ThemePicker(app))
        "settings" -> app.push(settingsMenu(app))
        "device" -> runCatching { app.ctx.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }
}

class HomeScreen(app: Ryzer) : Screen(app) {
    /** Set once you move the selection; until then Home stays on its first tile. */
    private var moved = false
    override val title = "Home"
    private var sel = 0
    private var scroll = 0f
    private var t = 0f
    private var tiles = listOf<Tile>()
    private val tileW = 132f; private val tileH = 150f; private val selW = 160f; private val selH = 180f; private val gap = 16f
    private val kid get() = app.cfg.kidMode
    private val grid get() = app.cfg.homeLayout == "grid"
    private var cols = 5
    private var gridOffset = 0

    init { rebuild() }

    fun rebuild() {
        val old = tiles.getOrNull(sel)?.let { it.kind + it.label }
        val out = homeTiles(app)
        tiles = out
        // Until you press something, stay on the first tile: Home is first built before the
        // library scan finishes, and Continue only appears once it has.
        if (!moved && sel != 0) moved = true   // a tap picked a tile
        if (!moved) { sel = 0; return }
        val i = tiles.indexOfFirst { it.kind + it.label == old }
        sel = if (i >= 0) i else min(sel, tiles.size - 1)
    }

    override fun onResume() = rebuild()

    override fun handle(a: String) {
        moved = true
        val n = tiles.size
        val rowStep = if (grid) cols else 4
        when (a) {
            "left", "right" -> { sel = if (grid) (sel + if (a == "right") 1 else -1).coerceIn(0, n - 1) else (sel + (if (a == "right") 1 else -1) + n) % n; app.sounds.play("move") }
            "up" -> { sel = (sel - rowStep).coerceAtLeast(0); app.sounds.play("move") }
            "down" -> { sel = (sel + rowStep).coerceAtMost(n - 1); app.sounds.play("move") }
            "l", "r" -> { sel = (sel + if (a == "r") 4 else -4).coerceIn(0, n - 1); app.sounds.play("move") }
            "a" -> { app.sounds.play("select"); open(tiles[sel]) }
            "y" -> app.openSearch()
            "x" -> app.openRandom()
            "start" -> if (tiles.getOrNull(sel)?.kind == "suspended") app.quitSuspended() else if (kid) KidMode.unlock(app) else app.push(settingsMenu(app))
            "select" -> if (!kid) app.push(ThemePicker(app))
        }
    }

    private fun open(t: Tile) = openTile(app, t)

    override fun update(dt: Float) {
        t += dt
        scroll = if (app.animationsOn) scroll + (sel - scroll) * min(1f, dt * 12) else sel.toFloat()
    }

    /** A custom picture for a system tile: RyzerOS/tiles/<system id>.png (or .jpg). */
    private fun tileArt(tile: Tile): android.graphics.Bitmap? {
        tile.game?.let { if (tile.kind == "pinned" || tile.kind == "gotd") return G.image(it.image()) }
        val s = tile.system ?: return null
        if (tile.kind != "system") return null
        val dir = java.io.File(app.home, "tiles")
        return listOf("png", "jpg", "webp").firstNotNullOfOrNull { ext -> java.io.File(dir, "${s.id}.$ext").takeIf { it.isFile } }?.let { G.image(it) }
    }

    private fun drawTile(c: Canvas, tile: Tile, r: RectF, selected: Boolean) {
        val pulse = if (selected && app.animationsOn) ((sin(t * 4) + 1) / 2) else 0f
        G.panel(c, r, th, selected, pulse)
        val band = RectF(r.left + 6, r.top + 6, r.right - 6, r.top + 6 + r.height() * 0.55f)
        G.rect(c, band, mix(th.c("panel"), tile.color ?: th.c("accent"), if (selected) 0.75f else 0.5f), max(0f, th.radius - 4))
        val iconCol = if (selected) th.c("highlight_text") else mix(th.c("highlight_text"), th.c("panel"), 0.3f)
        val art = tileArt(tile)
        when {
            art != null -> { c.save(); c.clipRect(band); G.drawImageFit(c, art, band); c.restore() }
            tile.kind == "system" && tile.system != null -> SystemIcons.draw(c, tile.system.id, tile.system.color, RectF(band).apply { inset(4f, 4f) })
            tile.kind == "pinned" || tile.kind == "gotd" -> G.text(c, tile.system?.short ?: "", band.centerX(), band.centerY() - 20, 38f, iconCol, align = 'c', isBold = true)
            else -> drawIcon(c, tile.kind, band.centerX(), band.centerY(), if (selected) 26f else 22f, iconCol)
        }
        if (tile.kind == "pinned") G.text(c, "PIN", band.right - 6, band.top + 4, 15f, th.c("highlight_text"), align = 'r', isBold = true)
        G.text(c, tile.label, r.centerX(), band.bottom + 10, if (selected) 24f else 22f, th.c("text"), align = 'c', isBold = selected, maxW = r.width() - 12, theme = th)
        G.text(c, tile.sub, r.centerX(), band.bottom + 36, 18f, th.c("text_dim"), align = 'c', maxW = r.width() - 12)
    }

    override fun draw(c: Canvas, w: Float, h: Float) {
        val tile = tiles[sel]
        if (app.cfg.systemAccent) app.accentOverride = tile.system?.color
        G.topBar(c, app, th, if (kid) "RYZER  |  KID MODE" else "RYZER", w)
        if (grid) { drawGrid(c, w, h); return }
        val cy = 70 + selH / 2
        val order = tiles.indices.sortedBy { it == sel }
        for (i in order) {
            var dx = (i - scroll) * (tileW + gap)
            if (i != sel) dx += (selW - tileW) / 2 * (if (i > sel) 1 else -1)
            val cx = w / 2 + dx
            if (cx < -selW || cx > w + selW) continue
            val s = i == sel
            val tw = if (s) selW else tileW; val tht = if (s) selH else tileH
            val r = RectF(cx - tw / 2, cy - tht / 2, cx + tw / 2, cy + tht / 2)
            drawTile(c, tiles[i], r, s)
            app.hit(r) { if (sel == i) handle("a") else { sel = i; app.sounds.play("move") } }
        }
        val info = RectF(16f, cy + selH / 2 + 16, w - 16, h - 46)
        val tint = tile.game?.image()?.let { G.image(it) }?.takeIf { app.cfg.artTint }?.let { G.dominant(it) }
        G.panel(c, info, th, fillColor = tint?.let { withAlpha(mix(th.c("panel"), it, 0.3f), G.panelAlpha) })
        val title = when (tile.kind) { "system" -> tile.system!!.name; "continue", "gotd", "suspended" -> tile.sub; else -> tile.label }
        G.text(c, title, info.left + 14, info.top + 10, 28f, th.c("text"), isBold = true, maxW = info.width() - 40, theme = th)
        G.wrap(tile.note, 20f, info.width() - 28).take(max(1, ((info.height() - 46) / 21).toInt())).forEachIndexed { i, l ->
            G.text(c, l, info.left + 14, info.top + 42 + i * 21, 20f, th.c("text_dim")) }
        val n = tiles.size
        for (i in 0 until n) {
            val x = w / 2 + (i - (n - 1) / 2f) * 10
            G.circle(c, x, info.top - 8, if (i == sel) 3f else 2f, if (i == sel) th.c("accent") else th.c("panel_border"))
        }
    }

    /** Grid layout: every tile at once, like a dashboard. */
    private fun drawGrid(c: Canvas, w: Float, h: Float) {
        cols = max(4, (w / 125).toInt())
        val gp = 10f
        val cw = (w - 32 - (cols - 1) * gp) / cols
        val ch = 118f
        val top = 52f
        val rowsVisible = max(1, ((h - top - 80) / (ch + gp)).toInt())
        val row = sel / cols
        if (row < gridOffset) gridOffset = row else if (row >= gridOffset + rowsVisible) gridOffset = row - rowsVisible + 1
        tiles.forEachIndexed { i, tile ->
            val rr = i / cols - gridOffset; val cc = i % cols
            if (rr < 0 || rr >= rowsVisible) return@forEachIndexed
            val r = RectF(16 + cc * (cw + gp), top + rr * (ch + gp), 16 + cc * (cw + gp) + cw, top + rr * (ch + gp) + ch)
            drawTile(c, tile, r, i == sel)
            app.hit(r) { if (sel == i) handle("a") else { sel = i; app.sounds.play("move") } }
        }
        val tile = tiles[sel]
        G.text(c, tile.note, 20f, h - 72, 19f, th.c("text_dim"), maxW = w - 40)
    }

    override fun drawTop(c: Canvas, w: Float, h: Float) {
        G.topBar(c, app, th, greeting(app), w)
        app.drawBigClock(c, w, h / 2 - 120)
        val tile = tiles.getOrNull(sel) ?: return
        G.image(tile.game?.image())?.let { G.drawImageFit(c, it, RectF(40f, h / 2 - 10, w - 40, h - 20)); return }
        G.text(c, "Total play time  ${formatDuration(app.state.total())}  |  ${app.state.streak()} day streak", w / 2, h / 2 + 10, 22f,
            th.c("text_dim"), align = 'c', maxW = w - 30)
        // Recently played shelf
        val recent = app.visible(app.state.recent.mapNotNull { Library.find(app.systems, it) }).take(5)
        if (recent.isEmpty()) return
        val bw = min(110f, (w - 40 - 4 * 12) / 5)
        val startX = w / 2 - (recent.size * bw + (recent.size - 1) * 12) / 2
        G.text(c, "Recently played", w / 2, h / 2 + 44, 18f, th.c("accent"), align = 'c', isBold = true)
        recent.forEachIndexed { i, g ->
            val r = RectF(startX + i * (bw + 12), h / 2 + 70, startX + i * (bw + 12) + bw, h / 2 + 70 + bw)
            val bmp = G.image(g.image())
            if (bmp != null) G.drawImageFit(c, bmp, r) else {
                G.rect(c, r, mix(th.c("panel"), g.system.color, 0.6f), 8f)
                SystemIcons.draw(c, g.system.id, g.system.color, RectF(r).apply { inset(6f, 6f) })
            }
            G.text(c, app.title(g), r.centerX(), r.bottom + 4, 15f, th.c("text_dim"), align = 'c', maxW = bw)
            app.hit(r) { app.launch(g) }
        }
    }

    override fun hints() = if (kid) listOf("START" to "Unlock", "X" to "Random", "A" to "Open")
        else listOf("SELECT" to "Themes", "X" to "Random", "Y" to "Search", "A" to "Open")
}

private val VIEW_NAMES = mapOf("list" to "List", "grid" to "Grid", "coverflow" to "Cover Flow")

class GameList(app: Ryzer, override val title: String, private val initial: List<Game>?, private val system: GameSystem? = null,
               private val source: String? = null) : Screen(app) {
    private var games = listOf<Game>()
    private var sel = 0
    private var offset = 0
    private val rowH = 46f   // 3.3: room for a cover thumbnail
    private var cols = 4
    private val collection = source?.takeIf { it.startsWith("collection:") }?.removePrefix("collection:")
    /** Show only games with this tag (list options > Tag); not saved. */
    private var tagFilter: String? = null

    init { refresh() }

    private fun refresh() {
        val st = app.state
        val keep = current()?.key
        games = when {
            source == "favorites" -> ListView.apply(app, st.favorites.mapNotNull { Library.find(app.systems, it) })
            source == "recent" -> ListView.apply(app, st.recent.mapNotNull { Library.find(app.systems, it) }, sortIt = false)
            source == "played" -> ListView.apply(app, st.times.entries.filter { it.value > 0 }.sortedByDescending { it.value }
                .mapNotNull { Library.find(app.systems, it.key) }, sortIt = false)
            source == "added" -> ListView.apply(app, app.systems.flatMap { it.games }.sortedByDescending { it.file.lastModified() }.take(60), sortIt = false)
            collection != null -> ListView.apply(app, collectionGames(app, collection))
            source == "foryou" -> ListView.apply(app, forYou(app), sortIt = false)
            source?.startsWith("smart:") == true -> ListView.apply(app, smartCollections(app).firstOrNull { it.first == source.orEmpty().removePrefix("smart:") }?.third ?: emptyList(),
                sortIt = source == "smart:unplayed" || source == "smart:new")
            else -> ListView.apply(app, system?.games ?: initial ?: emptyList())
        }
        tagFilter?.let { t -> games = games.filter { st.tags[it.key]?.contains(t) == true } }
        sel = games.indexOfFirst { it.key == keep }.let { if (it >= 0) it else sel.coerceIn(0, max(0, games.size - 1)) }
    }

    override fun onResume() { maxPlayFor = null; refresh() }   // play times may have changed while you played
    fun current() = games.getOrNull(sel)
    private val grid get() = app.cfg.listView == "grid"
    private val flow get() = app.cfg.listView == "coverflow"
    /** Select mode (3.3): A ticks, X all/none, START acts on the ticked games, B leaves. */
    private var bulk: BulkSelection? = null
    private var flowScroll = 0f

    private fun letterJump(dir: Int) {
        if (games.isEmpty()) return
        fun first(i: Int) = app.title(games[i]).take(1).lowercase()
        val letter = first(sel)
        val idx = if (dir > 0) (sel + 1 until games.size) else (sel - 1 downTo 0)
        for (i in idx) {
            val f = first(i)
            if (f != letter) {
                var j = i
                if (dir < 0) while (j > 0 && first(j - 1) == f) j--
                sel = j; return
            }
        }
        sel = if (dir > 0) games.size - 1 else 0
    }

    override fun handle(a: String) {
        val n = games.size
        bulk?.let { b ->
            when (a) {
                "a" -> { current()?.let { b.toggle(it.key) }; app.sounds.play("move"); return }
                "x" -> { b.all(games.map { it.key }); app.sounds.play("move"); return }
                "start" -> { if (b.keys.isEmpty()) app.notify("Tick some games with A first") else app.push(bulkMenu(app, b) { bulk = null; refresh() }); return }
                "b" -> { bulk = null; app.sounds.play("back"); return }
                "select", "y" -> return
            }
        }
        when (a) {
            "up", "down" -> if (n > 0) {
                val step = if (grid) cols else 1
                sel = if (grid) (sel + if (a == "down") step else -step).coerceIn(0, n - 1) else (sel + (if (a == "down") 1 else -1) + n) % n
                app.sounds.play("move")
            }
            "left", "right" -> if (n > 0) {
                sel = (sel + (if (a == "right") 1 else -1) * (if (grid || flow) 1 else 10)).coerceIn(0, n - 1); app.sounds.play("move")
            }
            "l", "r" -> { letterJump(if (a == "r") 1 else -1); app.sounds.play("move") }
            "a" -> current()?.let { app.sounds.play("select"); app.launch(it) }
            "x" -> current()?.let {
                val fav = app.state.toggleFavorite(it.key)
                app.sounds.play("fav"); app.notify(if (fav) "Added to favorites" else "Removed from favorites")
                Milestones.check(app)
                if (source == "favorites") refresh()
            }
            "select" -> { cycleView(1); app.notify(VIEW_NAMES[app.cfg.listView] + " view") }
            "start" -> current()?.let { options(it) } ?: listOptions()
            "y" -> app.openSearch()
            "b" -> { app.sounds.play("back"); app.pop() }
        }
    }


    private fun viewItems(): List<Item> = listOf(
        Item("Sort by", value = { ListView.label(app.cfg.sort) }, change = { d -> app.cfg.sort = cycleCfg(ListView.SORTS, app.cfg.sort, d); app.cfg.save() }),
        Item("Filter", value = { ListView.label(app.cfg.filter) }, change = { d -> app.cfg.filter = cycleCfg(ListView.FILTERS, app.cfg.filter, d); app.cfg.save() }),
        Item("View", "List, a grid of covers, or Cover Flow. SELECT switches too.", value = { VIEW_NAMES[app.cfg.listView] ?: "List" }, change = { d -> cycleView(d) }),
        Item("Grid size", "Covers per row in the grid view.", value = { if (app.cfg.gridCols == 0) "Auto" else "${app.cfg.gridCols}" },
            change = { d -> val o = listOf(0, 3, 4, 5, 6, 7); app.cfg.gridCols = o[(o.indexOf(app.cfg.gridCols).coerceAtLeast(0) + d + o.size) % o.size]; app.cfg.save() }),
        Item("Get artwork for this list", "Downloads pictures for the games here that don't have one.",
            select = { app.pop(); Scraper.start(app, games, auto = false, onlyMissing = true, retryMisses = true) }),
        Item("Show hidden games", value = { if (app.cfg.showHidden) "On" else "Off" }, change = { app.cfg.showHidden = !app.cfg.showHidden; app.cfg.save() }),
        Item("Random game from this list", select = { app.pop(); app.randomFrom(games) }),
        Item("Search this list", "Finds games in this list only. Typos are fine.", select = {
            val here = games
            app.push(Keyboard(app, "Search $title", "", 30) { q ->
                if (q.isNotBlank()) { app.pop(); app.push(GameList(app, "\"$q\" in $title", fuzzyFilter(app, here, q))) } }) }),
        Item("Tag", "Show only games with one of your tags.", value = { tagFilter ?: "All" }, change = { d ->
            val all = listOf<String?>(null) + app.state.tags.values.flatten().distinct().sorted()
            tagFilter = all[((all.indexOf(tagFilter).coerceAtLeast(0) + d) % all.size + all.size) % all.size]; refresh() }),
    ) + (system?.let { s -> listOf(
        Item("Position on Home", "Moves ${s.short} left or right among the systems on Home.",
            value = { "${sortedSystems(app).indexOf(s) + 1} of ${sortedSystems(app).size}" }, change = { d ->
                val order = sortedSystems(app).map { it.id }
                app.cfg.systemOrder.clear(); app.cfg.systemOrder += ListOps.move(order, s.id, d)
                app.cfg.systemSort = "default"; app.cfg.save() }),
        Item("Rescan ${s.short}", "Looks for new or removed ${s.short} games without rescanning everything.", select = { app.pop(); app.rescanSystem(s) }),
    ) } ?: emptyList())

    private fun listOptions() = app.push(Menu(app, title, viewItems()))

    private fun options(g: Game) = gameOptions(app, g, collection, viewItems(), Item("Select several", "Tick games with A, then START to favorite, tag, hide, queue or delete them all at once.",
        select = { app.pop(); bulk = BulkSelection().apply { toggle(g.key) } })) { refresh() }

    private val sysBackground by lazy {
        system?.let { s -> listOf("jpg", "png", "webp").map { java.io.File(app.home, "backgrounds/${s.id}.$it") }.firstOrNull { it.isFile } }?.let { G.image(it) }
    }

    override fun draw(c: Canvas, w: Float, h: Float) {
        sysBackground?.let { G.wallpaper(c, th, it, w, h) }
        val tag = listOfNotNull(ListView.label(app.cfg.sort).takeIf { app.cfg.sort != "name" }, ListView.label(app.cfg.filter).takeIf { app.cfg.filter != "all" })
        G.topBar(c, app, th, bulk?.let { "${it.keys.size} selected" } ?: (title + if (tag.isEmpty()) "" else "  (${tag.joinToString(", ")})"), w)
        if (games.isEmpty()) {
            val msg = when {
                app.cfg.filter != "all" -> "No games match the filter '${ListView.label(app.cfg.filter)}'. Press START to change it."
                source == "favorites" -> "No favorites yet. Press X on any game to add it."
                source == "recent" || source == "played" -> "Nothing played yet."
                collection != null -> "This collection is empty. Use 'Add to collection' in any game's options."
                else -> "No games found. Put ROMs in ROMs/<system> or add a folder in Settings > Library > ROM folders." }
            G.wrap(msg, 24f, w - 60).forEachIndexed { i, l -> G.text(c, l, w / 2, h / 2 - 24 + i * 28, 24f, th.c("text_dim"), align = 'c') }
            return
        }
        when { grid -> drawGrid(c, w, h); flow -> drawFlow(c, w, h); else -> drawList(c, w, h) }
    }

    /** Showcase: select mode with the first [n] games ticked. */
    fun showSelect(n: Int) { bulk = BulkSelection().apply { games.take(n).forEach { toggle(it.key) } }; sel = min(n, games.size - 1).coerceAtLeast(0) }

    /** The select-mode check chip: filled with a tick when [key] is ticked. */
    private fun tick(c: Canvas, x: Float, y: Float, key: String) {
        val on = bulk?.keys?.contains(key) == true
        val r = RectF(x, y, x + 22, y + 20)
        G.rect(c, r, if (on) th.c("accent") else withAlpha(th.c("panel"), 0.9f), 5f)
        G.outline(c, r, if (on) th.c("accent") else th.c("text_dim"), 2f, 5f)
        if (on) { G.line(c, r.left + 5, r.centerY(), r.left + 9, r.bottom - 5, th.c("highlight_text"), 3f); G.line(c, r.left + 9, r.bottom - 5, r.right - 4, r.top + 4, th.c("highlight_text"), 3f) }
    }

    private fun cycleView(d: Int) {
        val views = listOf("list", "grid", "coverflow")
        app.cfg.listView = views[(views.indexOf(app.cfg.listView).coerceAtLeast(0) + d + views.size) % views.size]
        app.cfg.grid = app.cfg.listView == "grid"
        app.cfg.save()
    }

    private fun drawFlow(c: Canvas, w: Float, h: Float) {
        flowScroll = if (!app.animationsOn) sel.toFloat() else flowScroll + (sel - flowScroll) * 0.25f
        if (kotlin.math.abs(flowScroll - sel) > 8) flowScroll = sel.toFloat()
        val ch = min(250f, h - 200); val cw = ch * 0.75f
        CoverFlow.row(c, app, w / 2, 60 + ch, w, cw, ch, games.size, flowScroll, sel, reflect = true,
            item = { cv, i, r, on ->
                val g = games[i]
                val bmp = G.image(g.image())
                if (bmp != null) { cv.save(); cv.clipRect(r); val sc = max(r.width() / bmp.width, r.height() / bmp.height)
                    val dw = bmp.width * sc / 2; val dh = bmp.height * sc / 2
                    cv.drawBitmap(bmp, null, RectF(r.centerX() - dw, r.centerY() - dh, r.centerX() + dw, r.centerY() + dh), G.bitmapPaint); cv.restore() }
                else { G.rect(cv, r, mix(th.c("panel"), g.system.color, 0.6f)); SystemIcons.draw(cv, g.system.id, g.system.color, RectF(r).apply { inset(r.width() * 0.18f, r.width() * 0.18f) }) }
                if (!on) G.rect(cv, r, withAlpha(0xFF000000.toInt(), 0.35f))
                if (on) Skin.outlinePara(cv, r, th.c("accent"), 3f, 0f)
                if (bulk != null) tick(cv, r.right - 30, r.top + 8, g.key)
            },
            tap = { i -> if (sel == i) handle("a") else sel = i })
        val g = games.getOrNull(sel) ?: return
        val y = 60 + ch + ch * 0.25f + 10
        Skin.text(c, app.title(g), w / 2, y, 28f, th.c("text"), align = 'c', maxW = w - 40)
        G.text(c, "${g.system.name}  ·  ${sel + 1}/${games.size}" + (app.state.ratings[g.key]?.let { "  ·  ★$it" } ?: ""), w / 2, y + 32, 19f, th.c("text_dim"), align = 'c', maxW = w - 40)
    }

    private fun drawList(c: Canvas, w: Float, h: Float) {
        val st = app.state
        val detailsW = if (app.dual) 0f else min(220f, w * 0.34f)
        val listW = w - 28 - detailsW - (if (detailsW > 0) 8 else 0)
        val top = 52f
        val visible = ((h - top - 44) / rowH).toInt()
        offset = G.scrollOffset(sel, offset, visible, games.size)
        for (i in offset until min(games.size, offset + visible)) {
            val g = games[i]
            val r = RectF(14f, top + (i - offset) * rowH, 14 + listW, top + (i - offset) * rowH + rowH - 4)
            val s = i == sel
            if (s) G.panel(c, r, th, true)
            else if (Skin.blades) Skin.parallelogram(c, RectF(r.left - 5, r.top, r.right + 5, r.bottom), withAlpha(th.c("panel"), 0.5f * G.panelAlpha), 10f)
            app.hit(r) { if (sel == i) handle("a") else sel = i }
            if (bulk != null) tick(c, r.left + 4, r.top + (r.height() - 20) / 2, g.key)
            else if (st.isFavorite(g.key)) G.text(c, "*", r.left + 12, r.top + 9, 30f, th.c("warn"), isBold = true)
            val thumb = RectF(r.left + 30, r.top + 1, r.left + 62, r.bottom - 1)
            G.image(g.image())?.let { G.drawImageFit(c, it, thumb) } ?: SystemIcons.draw(c, g.system.id, g.system.color, RectF(thumb).apply { inset(2f, 6f) })
            val tx = thumb.right + 10
            val label = (if (system != null) app.title(g) else "${app.title(g)}  [${g.system.short}]") + if (g.key in st.hidden) "  (hidden)" else ""
            val right = (if (app.cfg.newBadges && st.isNew(g.key)) "NEW  " else "") + (st.ratings[g.key]?.let { "★$it" } ?: "")
            if (s) Skin.text(c, label, tx, r.top + 9, 25f, th.c("text"), maxW = r.right - tx - 90)
            else G.text(c, label, tx, r.top + 11, 23f, th.c("text_dim"), maxW = r.right - tx - 90, theme = th)
            var rx = r.right - 10
            if (right.isNotEmpty()) rx = G.text(c, right, rx, r.top + 12, 19f, th.c("warn"), align = 'r').left - 8
            g.region?.let { G.text(c, it, rx, r.top + 13, 16f, th.c("text_dim"), align = 'r') }
        }
        G.scrollbar(c, th, RectF(listW + 18, top, listW + 23, top + visible * rowH - 4), offset, visible, games.size)
        G.text(c, "${sel + 1}/${games.size}", listW + 10, h - 62, 18f, th.c("text_dim"), align = 'r')
        if (detailsW > 0) details(c, RectF(w - detailsW - 14, top, w - 14, h - 46), true)
    }

    private fun drawGrid(c: Canvas, w: Float, h: Float) {
        cols = if (app.cfg.gridCols in 3..7) app.cfg.gridCols else max(3, (w / 150).toInt())
        val gap = 10f
        val cw = (w - 28 - (cols - 1) * gap) / cols
        val ch = cw * 1.15f
        val top = 52f
        val rowsVisible = max(1, ((h - top - 44) / (ch + gap)).toInt())
        val row = sel / cols
        val firstRow = (offset / cols).let { r -> when { row < r -> row; row >= r + rowsVisible -> row - rowsVisible + 1; else -> r } }
        offset = firstRow * cols
        for (i in offset until min(games.size, offset + rowsVisible * cols)) {
            val g = games[i]
            val rr = (i - offset) / cols; val cc = (i - offset) % cols
            val r = RectF(14 + cc * (cw + gap), top + rr * (ch + gap), 14 + cc * (cw + gap) + cw, top + rr * (ch + gap) + ch)
            val s = i == sel
            G.panel(c, r, th, s)
            app.hit(r) { if (sel == i) handle("a") else sel = i }
            val art = RectF(r.left + 6, r.top + 6, r.right - 6, r.bottom - 30)
            val bmp = G.image(g.image())
            if (bmp != null) G.drawImageFit(c, bmp, art)
            else {
                G.rect(c, art, mix(th.c("panel"), g.system.color, 0.6f), max(0f, th.radius - 4))
                SystemIcons.draw(c, g.system.id, g.system.color, RectF(art).apply { inset(6f, 6f) })
            }
            if (bulk != null) tick(c, r.right - 30, r.top + 8, g.key)
            else if (app.state.isFavorite(g.key)) G.text(c, "*", r.right - 16, r.top + 4, 30f, th.c("warn"), isBold = true)
            if (app.cfg.newBadges && app.state.isNew(g.key)) {
                val b = RectF(r.left + 4, r.top + 4, r.left + 46, r.top + 22)
                G.rect(c, b, th.c("accent"), 6f); G.text(c, "NEW", b.centerX(), b.top + 1, 16f, th.c("highlight_text"), align = 'c', isBold = true)
            }
            G.text(c, app.title(g), r.centerX(), r.bottom - 26, 18f, if (s) th.c("text") else th.c("text_dim"), align = 'c', maxW = cw - 10)
        }
    }

    private var maxPlayFor: List<Game>? = null
    private var maxPlay = 0L

    /** Longest play time in this list, for the details play-time bar (recomputed when the list changes). */
    private fun longestPlay(): Long {
        if (maxPlayFor !== games) { maxPlayFor = games; maxPlay = games.maxOfOrNull { app.state.playtime(it.key) } ?: 0L }
        return maxPlay
    }

    /** Blades details: slanted glowing cover, bold title, year · developer · genre and a play-time meter. */
    private fun bladeDetails(c: Canvas, r: RectF, compact: Boolean, g: Game) {
        G.panel(c, r, th)
        val st = app.state
        val coverH = if (compact) r.height() * 0.46f else r.height() - 190
        val cw = min(r.width() - 40, coverH * 0.8f)
        val cover = RectF(r.centerX() - cw / 2, r.top + 12, r.centerX() + cw / 2, r.top + 12 + coverH)
        val skew = SkinMath.skewFor(cover.height())
        Skin.glow(c, cover, withAlpha(g.system.color, 0.7f), skew)
        c.save(); Skin.clip(c, cover, skew)
        val bmp = G.image(g.image())
        if (bmp != null) {
            val sc = max(cover.width() / bmp.width, cover.height() / bmp.height)
            val dw = bmp.width * sc; val dh = bmp.height * sc
            c.drawBitmap(bmp, null, RectF(cover.centerX() - dw / 2, cover.centerY() - dh / 2, cover.centerX() + dw / 2, cover.centerY() + dh / 2),
                G.bitmapPaint)
        } else {
            G.rect(c, cover, mix(th.c("panel"), g.system.color, 0.6f))
            SystemIcons.draw(c, g.system.id, g.system.color, RectF(cover).apply { inset(cover.width() * 0.12f, cover.height() * 0.12f) })
        }
        c.restore()
        Skin.outlinePara(c, cover, th.c("accent"), 2f, skew)
        var y = cover.bottom + 8
        Skin.text(c, app.title(g), r.centerX(), y, if (compact) 24f else 32f, th.c("text"), align = 'c', maxW = r.width() - 20)
        y += if (compact) 26 else 36
        Library.meta[g.key]?.let { m -> listOf(m.year, m.developer, m.genre).filter { it.isNotEmpty() }.joinToString(" · ") }
            ?.takeIf { it.isNotEmpty() }?.let {
                G.text(c, it, r.centerX(), y, if (compact) 18f else 22f, th.c("text_dim"), align = 'c', maxW = r.width() - 20)
                y += if (compact) 22 else 28
            }
        val played = st.playtime(g.key)
        val bw = r.width() - 40
        Skin.segments(c, r.left + 20, y + 2, bw, 10f, SkinMath.segmentsOn(played.toDouble(), longestPlay().toDouble()), 16,
            th.c("accent"), withAlpha(th.c("text_dim"), 0.25f))
        y += 18
        val line = "PLAYED ${formatDuration(played)}".uppercase() + (st.lastPlayed[g.key]?.let { "  ·  ${agoText(it)}" } ?: "")
        G.text(c, line, r.centerX(), y, if (compact) 17f else 20f, th.c("text_dim"), align = 'c', maxW = r.width() - 20)
        y += if (compact) 22 else 28
        if (!compact) listOfNotNull(st.ratings[g.key]?.let { ListView.stars(it) }, st.status[g.key]?.let { ListView.label(it) },
            Launcher.label(app, st.gameEmu[g.key] ?: Launcher.chosen(app, g.system))).forEach {
            if (y < r.bottom - 22) { G.text(c, it, r.centerX(), y, 20f, th.c("text_dim"), align = 'c', maxW = r.width() - 20); y += 26 }
        }
    }

    private fun details(c: Canvas, r: RectF, compact: Boolean) {
        val g = current() ?: return
        if (Skin.blades) return bladeDetails(c, r, compact, g)
        val tint = if (app.cfg.artTint) G.image(g.image())?.let { G.dominant(it) } else null
        G.panel(c, r, th, fillColor = tint?.let { withAlpha(mix(th.c("panel"), it, 0.3f), G.panelAlpha) })
        var y = r.top + 10
        val bmp = G.image(g.image())
        if (bmp != null) {
            y = G.drawImageFit(c, bmp, RectF(r.left + 10, y, r.right - 10, y + if (compact) r.height() / 2 else r.height() - 170)).bottom + 8
        } else {
            val art = RectF(r.left + 10, y, r.right - 10, y + if (compact) 90 else 140)
            G.rect(c, art, mix(th.c("panel"), g.system.color, 0.6f), max(0f, th.radius - 4))
            SystemIcons.draw(c, g.system.id, g.system.color, RectF(art).apply { inset(6f, 6f) })
            y = art.bottom + 8
        }
        G.text(c, app.title(g), r.centerX(), y, if (compact) 22f else 30f, th.c("text"), align = 'c', isBold = true, maxW = r.width() - 16)
        y += if (compact) 26 else 36
        val st = app.state
        val meta = Library.meta[g.key]
        val facts = meta?.let { m -> listOf(m.year, m.developer, m.genre).filter { it.isNotEmpty() }.joinToString("  ·  ") }?.takeIf { it.isNotEmpty() }
        val lines = listOfNotNull(facts, "Played ${formatDuration(st.playtime(g.key))}" + (st.lastPlayed[g.key]?.let { ", ${agoText(it)}" } ?: ""),
            st.ratings[g.key]?.let { ListView.stars(it) }, st.status[g.key]?.let { ListView.label(it) },
            Launcher.label(app, st.gameEmu[g.key] ?: Launcher.chosen(app, g.system)))
        for (line in lines) {
            G.text(c, line, r.centerX(), y, if (compact) 19f else 24f, th.c("text_dim"), align = 'c', maxW = r.width() - 16)
            y += if (compact) 22 else 30
        }
        // The description from your gamelist, where there's room (top screen)
        if (!compact && meta != null && meta.desc.isNotEmpty()) {
            val rows = ((r.bottom - y - 8) / 22).toInt()
            G.wrap(meta.desc.replace('\n', ' '), 18f, r.width() - 30).take(maxOf(0, rows)).forEach { l ->
                G.text(c, l, r.left + 15, y, 18f, th.c("text"), maxW = r.width() - 30); y += 22 }
        }
    }

    override fun drawTop(c: Canvas, w: Float, h: Float) {
        G.topBar(c, app, th, title, w)
        if (games.isNotEmpty()) details(c, RectF(20f, 52f, w - 20, h - 12), false)
    }

    override fun hints() = if (bulk != null) listOf("B" to "Done", "START" to "Actions", "X" to "All", "A" to "Tick")
        else listOf("START" to "Options", "SELECT" to "View", "X" to "Fav", "A" to "Play")
}

/** Everything you can do with one game, as a list of its own. */
fun gameOptions(app: Ryzer, g: Game, collection: String? = null, more: List<Item> = emptyList(), several: Item? = null, changed: () -> Unit) =
    app.push(Menu(app, app.title(g), gameItems(app, g, collection, more, several, changed)))

/**
 * Everything you can do with one game. [collection]: the collection it is shown in. [more]: what the list adds for itself.
 * [changed] is called when the list may have to be made again.
 */
fun gameItems(app: Ryzer, g: Game, collection: String? = null, more: List<Item> = emptyList(), several: Item? = null, changed: () -> Unit): List<Item> {
    val st = app.state
    val kid = app.cfg.kidMode
    val items = mutableListOf(
        Item("Play", select = { app.pop(); app.launch(g) }),
        Item("Favorite", value = { if (st.isFavorite(g.key)) "Yes" else "No" }, change = { st.toggleFavorite(g.key); Milestones.check(app) }),
        Item("Rating", value = { ListView.stars(st.ratings[g.key] ?: 0) }, change = { d ->
            val r = ((st.ratings[g.key] ?: 0) + d).coerceIn(0, 5)
            if (r == 0) st.ratings.remove(g.key) else st.ratings[g.key] = r
            st.save(); Milestones.check(app) }),
        Item("Status", "Track your backlog: Backlog, Playing, Beaten, Completed.", value = { ListView.label(st.status[g.key] ?: "") }, change = { d ->
            val s = cycleCfg(ListView.STATUSES, st.status[g.key] ?: "", d)
            if (s.isEmpty()) st.status.remove(g.key) else st.status[g.key] = s
            st.save(); Milestones.check(app) }),
        Item("Add to collection", select = { app.push(addToCollectionMenu(app, g)) }),
        Item("Pin to Home", "Puts this game on its own Home tile.", value = { if (g.key in st.pins) "Pinned" else "No" }, change = {
            if (!st.pins.remove(g.key)) st.pins.add(g.key); st.save() }),
        Item("Notes", "Codes, passwords, where you left off. Shown on the Now Playing screen too.",
            value = { st.notes[g.key]?.takeIf { it.isNotBlank() }?.let { if (it.length > 18) it.take(18) + "..." else it } ?: "None" },
            select = { app.push(Keyboard(app, "Notes for ${app.title(g)}", st.notes[g.key] ?: "", 120) { text ->
                if (text.isBlank()) st.notes.remove(g.key) else st.notes[g.key] = text
                st.save() }) }),
    )
    several?.let { items.add(1, it) }
    items += gameExtraItems(app, g) { changed() }
    items += listOf(
        Item("Emulator controls", "How to open the emulator's menu, save states and more.", select = {
            app.push(Message(app, "Controls: ${Launcher.label(app, st.gameEmu[g.key] ?: Launcher.chosen(app, g.system))}",
                DualPlay.hotkeys(app, st.gameEmu[g.key] ?: Launcher.chosen(app, g.system)))) }),
    )
    if (collection != null) items += Item("Remove from '$collection'", select = {
        st.collections[collection]?.remove(g.key); st.save(); app.pop(); changed() })
    if (!kid) {
        items += Item("Rename", "Shown everywhere in Ryzer. The file isn't renamed.", value = { app.title(g) }, select = {
            app.push(Keyboard(app, "Rename game", app.title(g), 40) { name ->
                if (name.isEmpty() || name == g.name) st.titles.remove(g.key) else st.titles[g.key] = name
                st.save() })
        })
        items += Item("Hide game", "Hidden games disappear from lists. Turn on 'Show hidden games' to see them.",
            value = { if (g.key in st.hidden) "Hidden" else "Shown" }, change = { st.toggleHidden(g.key) })
        items += Item("Emulator for this game", value = { st.gameEmu[g.key]?.let { Launcher.label(app, it) } ?: "Same as system" },
            select = { app.push(EmulatorPicker(app, g.system, g)) }, help = "Overrides the ${g.system.short} emulator for just this game.")
        items += Item("${g.system.short} emulator", value = { Launcher.label(app, Launcher.chosen(app, g.system)) },
            select = { app.push(EmulatorPicker(app, g.system)) }, help = "Applies to every ${g.system.short} game.")
        items += Item("Open with another app", select = { app.pop(); st.startPlay(g.key)
            runCatching { app.ctx.startActivity(Launcher.anyAppIntent(g, null)) } }, help = "Pick any installed app for just this launch.")
    }
    items += more
    items += Item("Game info", "Details, screenshots and your play history for this game.", select = { app.pop(); app.push(GameInfo(app, g)) })
    items += Item("View cover", "The box art, full screen.", select = { app.push(CoverViewer(app, g)) })
    if (g.system.id !in DualPlay.DUAL_SYSTEMS && app.ctx.secondaryDisplays().isNotEmpty()) items += Item("Opens on (dual screen)",
        "Which screen this game opens on. 'System default' follows the system's setting.",
        value = { when (st.gameScreen[g.key]) { "main" -> "Main screen"; "second" -> "Second screen"; else -> "System default" } },
        change = { d -> val opts = listOf("", "main", "second")
            val next = opts[(opts.indexOf(st.gameScreen[g.key] ?: "") + d + opts.size) % opts.size]
            if (next.isEmpty()) st.gameScreen.remove(g.key) else st.gameScreen[g.key] = next; st.save() })
    if (Scraper.supports(g.system)) items += Item("Find artwork online", "Reads the ROM, finds the game in the libretro database and downloads its picture.",
        select = { app.pop(); Scraper.start(app, listOf(g), auto = false, force = true) })
    items += Item("Check ROM (CRC32)", "Reads the whole file and shows its checksum, to spot a damaged download.", select = { app.pop(); Sharing.checksum(app, g) })
    if (!kid) items += Item("Delete ROM file", "Permanently deletes the file from your storage.", select = {
        app.push(Confirm(app, "Delete ${g.file.name} permanently? This can't be undone.", yes = "Delete") {
            if (g.file.delete()) { st.forget(g.key); app.notify("Deleted ${app.title(g)}"); app.pop(); app.rescan() }
            else app.notify("Couldn't delete (file is read-only?)")
        })
    })
    return items
}

private fun cycleCfg(list: List<String>, cur: String, d: Int) = list[((list.indexOf(cur).coerceAtLeast(0) + d) % list.size + list.size) % list.size]
