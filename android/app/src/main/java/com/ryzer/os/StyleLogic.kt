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

object Styles {
    val ALL = listOf(
        ConsoleStyle("blades", "Blades (default)", "Tall slanted cards in tabs, with a big hero on top.", Look("blades", "ryzer-strike", "strike", "classic")),
        ConsoleStyle("pocketwave", "Pocket Wave", "A row of categories over a rippling wave that changes with the time of day.", Look("pocketwave", "pocket-wave", "wave", "glass")),
        ConsoleStyle("twinlens", "Twin Lens", "Rounded icons you can zoom, with a layered banner that has depth.", Look("3ds", "twin-lens-light", "layers", "soft")),
        ConsoleStyle("snaprow", "Snap Row", "One big row of square icons that slides, with a clock and calendar on top.", Look("snaprow", "snap-row", "pop", "pip")),
        ConsoleStyle("classicduo", "Classic Duo", "Big crisp buttons made for touch, and a pad for your own doodles.", Look("classicduo", "classic-duo", "type", "chiptune")),
        ConsoleStyle("arcade", "Arcade Stick", "Neon marquee cards, with your high scores on top.", Look("arcade", "arcade-stick", "coin", "arcade")),
    )

    fun byId(id: String): ConsoleStyle = ALL.firstOrNull { it.id == id } ?: ALL[0]

    /** True once any piece differs from what the style set. Twin Lens comes in light and dark: both are its own. */
    fun isCustom(id: String, now: Look): Boolean {
        val want = byId(id).look
        val theme = if (want.theme == "twin-lens-light" && now.theme == "twin-lens-dark") want.theme else now.theme
        return now.copy(theme = theme) != want
    }

    fun label(id: String, now: Look): String = byId(id).name + if (isCustom(id, now)) " (custom)" else ""

    /** The look to come back to: the one from before the first style, however many you try after it. */
    fun previousToKeep(saved: Look?, currentId: String, now: Look): Look? = if (byId(currentId).id == "blades") now else saved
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
