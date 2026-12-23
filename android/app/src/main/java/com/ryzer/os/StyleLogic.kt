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
