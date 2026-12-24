package com.ryzer.os

/*
 * Console styles (3.4): the decisions and maths behind them, without Android so the JVM tests can check them.
 */

/** Everything a console style sets, and everything "Restore my previous look" puts back. */
data class Look(
    val home: String, val theme: String, val boot: String, val sounds: String,
    val themeMode: String = "fixed", val dayNight: Boolean = false, val mix: Map<String, String> = emptyMap(),
)

data class ConsoleStyle(val id: String, val name: String, val help: String, val look: Look)

/** Lamps or daylight on the 3D shelf; [light] is the setting. The same hours as day / night themes. */
fun nightNow(light: String, hour: Int): Boolean = when (light) { "day" -> false; "night" -> true; else -> hour !in 7..18 }

object Styles {
    val ALL = listOf(
        ConsoleStyle("shelf", "Game shelf (default)", "Your games in their boxes on a 3D shelf, with daylight and lamps.", Look("shelf", "ryzer-strike", "strike", "classic")),
        ConsoleStyle("blades", "Blades", "Tall slanted cards in tabs, with a big hero on top.", Look("blades", "ryzer-strike", "strike", "classic")),
        ConsoleStyle("pocketwave", "Pocket Wave", "A row of categories over a rippling wave that changes with the time of day.", Look("pocketwave", "pocket-wave", "wave", "glass")),
        ConsoleStyle("twinlens", "Twin Lens", "Rounded icons you can zoom, with a layered banner that has depth.", Look("3ds", "twin-lens-light", "layers", "soft")),
        ConsoleStyle("snaprow", "Snap Row", "One big row of square icons that slides, with a clock and calendar on top.", Look("snaprow", "snap-row", "pop", "pip")),
        ConsoleStyle("classicduo", "Classic Duo", "Big crisp buttons made for touch, and a pad for your own doodles.", Look("classicduo", "classic-duo", "type", "chiptune")),
        ConsoleStyle("arcade", "Arcade Stick", "Neon marquee cards, with your high scores on top.", Look("arcade", "arcade-stick", "coin", "arcade")),
    )

    fun byId(id: String): ConsoleStyle = ALL.firstOrNull { it.id == id } ?: ALL.first { it.id == "blades" }

    /** The style a look belongs to, going by its Home. */
    fun of(look: Look): String = ALL.firstOrNull { it.look.home == look.home }?.id ?: "blades"

    /** After updating to 4.0 you are asked once whether you want the 3D shelf. */
    fun offersShelf(asked: Boolean, lastVersion: String, home: String, kid: Boolean): Boolean = !asked && lastVersion.isNotEmpty() && home != "shelf" && !kid

    /** True once any piece differs from what the style set. Twin Lens comes in light and dark: both are its own. */
    fun isCustom(id: String, now: Look): Boolean {
        val want = byId(id).look
        val theme = if (want.theme == "twin-lens-light" && now.theme == "twin-lens-dark") want.theme else now.theme
        return now.copy(theme = theme) != want
    }

    fun label(id: String, now: Look): String = byId(id).name + if (isCustom(id, now)) " (custom)" else ""

    /** The look to come back to: the one from before the first style, however many you try after it (plain Blades included). */
    fun previousToKeep(saved: Look?, currentId: String, now: Look): Look? =
        if (saved == null || byId(currentId).id == "blades" && isCustom("blades", now)) now else saved
}

val BOOT_STYLES = listOf("strike", "classic", "glitch", "minimal", "wave", "layers", "pop", "type", "coin")
val SOUND_PACKS = listOf("classic", "chiptune", "soft", "glass", "pip", "arcade")

/** Timelines of the five console-style boot animations, in seconds. */
object BootTimeline {
    private const val NAME = "RYZER"

    fun duration(style: String): Float = when (style) { "wave" -> 2.2f; "layers", "pop" -> 1.9f; "type" -> 2.0f; "coin" -> 2.3f; else -> 2.4f }

    fun progress(t: Float, start: Float, end: Float): Float = ((t - start) / (end - start)).coerceIn(0f, 1f)

    /** What the "type" boot has typed so far: one letter every 0.2 s after a first blink of the cursor. */
    fun typed(t: Float): String = NAME.take(((t - 0.3f) / 0.2f).toInt().coerceIn(0, NAME.length))

    /** How many of [count] icons have popped into the row. */
    fun popped(t: Float, count: Int): Int = (t / 0.14f).toInt().coerceIn(0, count)
}

/** Keeps the selection on the same tile when Home's list changes (a scan finished, a game was paused). */
object TileMemory {
    fun find(ids: List<String>, old: String?, fallback: Int): Int {
        val i = if (old == null) -1 else ids.indexOf(old)
        return if (i >= 0) i else fallback.coerceIn(0, maxOf(0, ids.size - 1))
    }
}

/** Pocket Wave's selection: a category, and in each category the item you left it on (by id). */
class WaveNav {
    private var groups: List<List<String>> = emptyList()
    private val items = ArrayList<Int>()
    var cat = 0
        private set
    val item: Int get() = items.getOrElse(cat) { 0 }

    fun update(new: List<List<String>>) {
        val old = groups; val oldItems = items.toList()
        groups = new; items.clear()
        new.forEachIndexed { c, ids -> items += TileMemory.find(ids, old.getOrNull(c)?.getOrNull(oldItems.getOrElse(c) { 0 }), oldItems.getOrElse(c) { 0 }) }
        cat = cat.coerceIn(0, maxOf(0, new.size - 1))
        if (new.isNotEmpty() && new[cat].isEmpty()) cat = BladeTabs.next(new.map { it.indices.toList() }, cat, 1)
    }

    private fun side(dir: Int) { if (groups.isNotEmpty()) cat = BladeTabs.next(groups.map { it.indices.toList() }, cat, dir) }
    fun left() = side(-1)
    fun right() = side(1)
    fun go(c: Int) { if (groups.getOrNull(c)?.isNotEmpty() == true) cat = c }
    private fun step(dir: Int) { val n = groups.getOrNull(cat)?.size ?: 0; if (n > 0) items[cat] = (items[cat] + dir).coerceIn(0, n - 1) }
    fun up() = step(-1)
    fun down() = step(1)

    fun select(c: Int, i: Int) {
        val n = groups.getOrNull(c)?.size ?: return
        if (n == 0) return
        cat = c; items[c] = i.coerceIn(0, n - 1)
    }
}

object WaveTint {
    enum class Part { DAWN, DAY, DUSK, NIGHT }
    fun part(hour: Int): Part = when (hour) { in 5..7 -> Part.DAWN; in 8..16 -> Part.DAY; in 17..19 -> Part.DUSK; else -> Part.NIGHT }
}

/** Snap Row's sliding: holding a direction skips further, and the row glides to a stop on the selected icon. */
object SnapMotion {
    fun step(heldRepeats: Int): Int = when { heldRepeats >= 12 -> 4; heldRepeats >= 5 -> 2; else -> 1 }
    fun target(sel: Int, dir: Int, heldRepeats: Int, size: Int): Int = (sel + dir * step(heldRepeats)).coerceIn(0, maxOf(0, size - 1))
    fun ease(pos: Float, target: Float, dt: Float): Float = pos + (target - pos) * (1f - kotlin.math.exp(-11f * dt))
}

object MonthGrid {
    /** The month as weeks of seven, with nulls before the 1st ([firstWeekday] blanks) and after the last day. */
    fun cells(firstWeekday: Int, days: Int): List<Int?> {
        val n = firstWeekday + days
        return List((n + 6) / 7 * 7) { i -> (i - firstWeekday + 1).takeIf { it in 1..days } }
    }
}

/** Classic Duo's two columns of big buttons. */
object DuoGrid {
    const val ROW = 72

    fun move(sel: Int, a: String, size: Int): Int = when (a) {
        "left" -> if (sel % 2 == 1) sel - 1 else sel
        "right" -> if (sel % 2 == 0 && sel + 1 < size) sel + 1 else sel
        "up" -> if (sel >= 2) sel - 2 else sel
        // From above a half-filled last row, down lands on its only button
        "down" -> if (sel + 2 < size) sel + 2 else if (sel / 2 < (size - 1) / 2) size - 1 else sel
        else -> sel
    }

    /** The first row to show, keeping the selected one near the middle. */
    fun scroll(sel: Int, visibleRows: Int, size: Int): Int = (sel / 2 - visibleRows / 2).coerceIn(0, maxOf(0, (size + 1) / 2 - visibleRows))
}

/** A doodle: lines of points, each 0..1 across the pad. Holds at most [max] points; a full pad ignores more ink. */
class Strokes(private val max: Int = 8000) {
    private val all = ArrayList<ArrayList<Pair<Float, Float>>>()
    val lines: List<List<Pair<Float, Float>>> get() = all
    private var count = 0

    fun begin(x: Float, y: Float) { if (count < max) { all.add(arrayListOf(point(x, y))); count++ } }
    /** More of the current line. A pen that has hardly moved adds nothing, so fast touch screens don't fill the pad. */
    fun add(x: Float, y: Float) {
        val line = all.lastOrNull() ?: return
        val p = point(x, y); val last = line.last()
        if (count < max && kotlin.math.hypot(p.first - last.first, p.second - last.second) >= STEP) { line.add(p); count++ }
    }
    val full: Boolean get() = count >= max
    fun undo() { if (all.isNotEmpty()) count -= all.removeAt(all.size - 1).size }
    fun clear() { all.clear(); count = 0 }
    private fun point(x: Float, y: Float) = short(x) to short(y)
    private fun short(v: Float) = Math.round(v.coerceIn(0f, 1f) * 10_000) / 10_000f   // keeps the file small

    /** Lines split by ";", points by spaces: "0.1,0.2 0.3,0.4;0.5,0.5". */
    fun encode(): String = all.joinToString(";") { l -> l.joinToString(" ") { (x, y) -> "$x,$y" } }

    companion object {
        private const val STEP = 0.004f

        fun decode(s: String): Strokes {
            val out = Strokes()
            for (line in s.split(";")) {
                val pts = line.trim().split(" ").map { p -> p.split(",").map { it.toFloatOrNull()?.takeIf { v -> v.isFinite() } } }
                if (pts.isEmpty() || pts.any { it.size != 2 || it[0] == null || it[1] == null }) continue
                pts.forEachIndexed { i, (x, y) -> if (i == 0) out.begin(x!!, y!!) else out.add(x!!, y!!) }
            }
            return out
        }
    }
}

/** Arcade Stick's attract mode: after a while without input a glint runs across the lit card, again and again. */
object Attract {
    const val IDLE_MS = 6000L
    private const val LOOP_MS = 2400L
    fun shimmer(idleMs: Long): Float? = if (idleMs < IDLE_MS) null else ((idleMs - IDLE_MS) % LOOP_MS) / LOOP_MS.toFloat()
}

object HighScore {
    fun lines(seconds: Long, launches: Int, rating: Int): List<Pair<String, String>> = listOf(
        "TIME" to "${seconds / 3600}H ${(seconds % 3600 / 60).toString().padStart(2, '0')}M",
        "PLAYS" to "$launches",
        "RATING" to if (rating > 0) "$rating/5" else "-")
}

/** Twin Lens's depth: while the selection settles, near layers slide further than far ones. */
object Parallax {
    const val MAX = 18f
    private val DEPTH = floatArrayOf(0.25f, 0.6f, 1f)   // background, art, title
    fun offset(position: Float, layer: Int, animations: Boolean): Float =
        if (!animations) 0f else position.coerceIn(-1f, 1f) * MAX * DEPTH[layer.coerceIn(0, 2)]
}

/** L and R zoom Twin Lens, but pressed together they open the quick menu: that takes the first press's zoom back. */
class ZoomKeys {
    private var before: Int? = null
    fun press(rows: Int, zoomIn: Boolean): Int { before = rows; return Zoom.rows(rows, zoomIn) }
    fun undo(): Int? = before.also { before = null }
}

/** Remembers answers, "nothing found" included, and looks again after [ttlMs]. */
class TimedCache<K, V>(private val ttlMs: Long) {
    private val map = HashMap<K, V>()
    private var since = Long.MIN_VALUE

    @Suppress("UNCHECKED_CAST")
    fun get(key: K, now: Long, make: () -> V): V {
        if (since == Long.MIN_VALUE || now - since > ttlMs) { map.clear(); since = now }
        if (key !in map) map[key] = make()
        return map[key] as V
    }
}

/** Rows of icons on Twin Lens: fewer rows means bigger icons. */
object Zoom {
    fun rows(now: Int, zoomIn: Boolean): Int = (now.coerceIn(2, 4) + if (zoomIn) -1 else 1).coerceIn(2, 4)
}

/** How many lines of text go under the pictures on a back, when the pictures need [need] of the [room]. 0: there isn't enough for both. */
fun backLines(room: Float, gap: Float, line: Float, need: Float): Int = ((room - gap - need) / line).toInt().coerceIn(0, 6)

/** Pictures of the back of a game's box that you put there yourself: next to its cover, then in ES-DE's folder for the system, [media]. */
fun backFiles(cover: java.io.File?, rom: java.io.File, media: java.io.File): List<java.io.File> {
    val kinds = listOf("png", "jpg", "webp")
    return (kinds.mapNotNull { e -> cover?.let { java.io.File(it.parentFile, "${it.nameWithoutExtension}-back.$e") } } +
        kinds.map { java.io.File(media, "backcovers/${rom.nameWithoutExtension}.$it") }).filter { it.isFile }
}

/** What a stick means: nothing near its middle, then softly up to -1 or 1. */
fun stickTurn(raw: Float): Float { val a = kotlin.math.abs(raw).coerceAtMost(1f); return if (a < .15f) 0f else (if (raw < 0) -1 else 1) * (a - .15f) / .85f }
