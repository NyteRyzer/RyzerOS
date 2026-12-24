package com.ryzer.os.room

import kotlin.math.max
import kotlin.math.min

/** A wood, or a paint you can still see the grain through. [light] and [deep]: its colours. */
class Wood(val id: String, val name: String, val light: Int, val deep: Int)
/**
 * A plastered wall in a colour, or panels when [wood] says of what. [day] and [night]: how it looks on the screen in
 * that light, measured from pictures of the room.
 */
class WallKind(val id: String, val name: String, val light: Int, val deep: Int, val day: Int, val night: Int, val wood: String? = null)
class RoomChoice(val name: String, val decor: Decor)

/** What your room is made of. "auto": oak and plaster by day, walnut by lamplight. */
data class Decor(val wood: String = "auto", val wall: String = "auto") {
    private fun wood(id: String, night: Boolean) = WOODS.first { it.id == if (id == "auto") if (night) "walnut" else "oak" else id }
    private fun tex(w: Wood) = if (w.id == "oak" || w.id == "walnut") w.id else "wood-${w.id}"
    private fun shelf(night: Boolean) = wood(if (WOODS.any { it.id == wood }) wood else "auto", night)
    private val kind get() = WALLS.firstOrNull { it.id == wall } ?: WALLS[0]
    private fun panel(night: Boolean) = if (kind.id == "auto") (if (night) wood("walnut", true) else null) else kind.wood?.let { wood(it, night) }

    fun woodTex(night: Boolean) = tex(shelf(night))
    fun wallTex(night: Boolean) = panel(night)?.let { tex(it) } ?: if (kind.id == "auto") "plaster" else "plaster-${kind.id}"
    fun woodColor() = between(shelf(false).light, shelf(false).deep, .4f)

    /** How the wall looks with the light on it: words on top have to stand out from this. */
    fun lit(night: Float) = (0xFF shl 24) or if (night > .5f) kind.night else kind.day

    companion object {
        /** What the drawing thread builds the room of. */
        @Volatile var now = Decor()

        val WOODS = listOf(
            Wood("auto", "Oak by day, walnut by night", 0xCBAE88, 0x99754E), Wood("oak", "Oak", 0xCBAE88, 0x99754E), Wood("walnut", "Walnut", 0x5E4532, 0x2A1C13),
            Wood("birch", "Birch", 0xEBDCC0, 0xCDB48E), Wood("cherry", "Cherry", 0x9A6248, 0x633827), Wood("ash", "Black ash", 0x57524E, 0x2C2927),
            Wood("white", "White", 0xF3F0EA, 0xD9D4CA), Wood("red", "Red", 0xBC4030, 0x8E2B20), Wood("navy", "Navy", 0x2F4870, 0x1E3152),
            Wood("sage", "Sage", 0x93A78D, 0x71876D), Wood("mustard", "Mustard", 0xDCA743, 0xB4812A))
        val WALLS = listOf(
            WallKind("auto", "Plaster by day, walnut by night", 0xF0E8DA, 0xD8CDBB, 0xE6E1D8, 0x3A2114), WallKind("cream", "Cream", 0xF0E8DA, 0xD8CDBB, 0xE6E2D9, 0xD9C9AB), WallKind("white", "White", 0xF7F6F3, 0xE2E0DB, 0xE8E6E3, 0xDCD0BC),
            WallKind("sage", "Sage", 0xB9C7B0, 0x9DAE94, 0xD1D6C4, 0xBCB78C), WallKind("sky", "Sky", 0xB6CCD8, 0x98B2C1, 0xCFD8DA, 0xB9BAAD), WallKind("rose", "Rose", 0xE6C3BB, 0xCFA59C, 0xE4D3CA, 0xD6B294),
            WallKind("clay", "Clay", 0x92452F, 0x783624, 0xB54B29, 0x9B3015), WallKind("forest", "Forest", 0x42634F, 0x324F3E, 0x497955, 0x36522C), WallKind("navy", "Navy", 0x3E557A, 0x2E4264, 0x426393, 0x304157),
            WallKind("slate", "Slate", 0x4F565E, 0x3C4148, 0x5D6369, 0x454139), WallKind("oak", "Oak panels", 0, 0, 0xD6BF91, 0xC29959, "oak"), WallKind("walnut", "Walnut panels", 0, 0, 0x5F3921, 0x492513, "walnut"))
        val ROOMS = listOf(RoomChoice("Classic", Decor()), RoomChoice("Gallery", Decor("white", "white")), RoomChoice("Study", Decor("cherry", "forest")),
            RoomChoice("Den", Decor("walnut", "clay")), RoomChoice("Beach house", Decor("birch", "sky")), RoomChoice("Midnight", Decor("ash", "navy")))
        fun roomName(d: Decor) = ROOMS.firstOrNull { it.decor == d }?.name ?: "My own"

        private fun between(a: Int, b: Int, k: Float): Int {
            fun ch(s: Int) = (((a shr s) and 255) * (1 - k) + ((b shr s) and 255) * k).toInt() shl s
            return (0xFF shl 24) or ch(16) or ch(8) or ch(0)
        }

        /** The pixels of a wood or a wall, or null if [tex] is something else. */
        fun picture(tex: String, size: Int): IntArray? {
            val id = tex.substringAfter('-')
            return when {
                tex == "plaster" -> Surfaces.plaster(size)
                tex.startsWith("plaster-") -> WALLS.firstOrNull { it.id == id }?.let { Surfaces.plaster(size, it.light, it.deep) }
                tex == "oak" || tex == "walnut" || tex.startsWith("wood-") -> WOODS.firstOrNull { it.id == id }?.let { Surfaces.wood(size, it.light, it.deep) }
                else -> null
            }
        }
    }
}

/** The ways to put a system's games in order. */
val ORDERS = linkedMapOf("name" to "Name", "last" to "Last played", "most" to "Most played", "rating" to "Rating", "colour" to "Cover colour")

/** [number]: when it was last played, how long, or its stars; the most comes first. */
fun <T> arrange(games: List<T>, by: String, title: (T) -> String, number: (T) -> Long, color: (T) -> Int): List<T> {
    val named = games.map { it to title(it).lowercase() }.sortedBy { it.second }.map { it.first }
    return when (by) {
        "last", "most", "rating" -> named.map { it to number(it) }.sortedByDescending { it.second }.map { it.first }
        "colour" -> named.map { it to rainbow(color(it)) }.sortedBy { it.second }.map { it.first }
        else -> named
    }
}

/** Its place in the rainbow, red first; greys come after it, the light ones first. In each stretch of colour the light ones come first too. */
internal fun rainbow(c: Int): Float {
    val r = ((c shr 16) and 255) / 255f; val g = ((c shr 8) and 255) / 255f; val b = (c and 255) / 255f
    val hi = max(r, max(g, b)); val d = hi - min(r, min(g, b))
    if (hi < .14f || d / hi < .16f) return 100f + (1 - hi)
    val hue = when (hi) { r -> (g - b) / d; g -> 2 + (b - r) / d; else -> 4 + (r - g) / d } / 6
    return kotlin.math.floor((hue + 1 + 1 / 24f) % 1f * 12) + (1 - hi) * .99f
}

private const val STRETCH = 25
/** Where a held button stops: at each letter, or every few cases when the order has nothing to do with the name. */
fun jumpMarks(titles: List<String>, by: String): List<Char> =
    if (by == "name") titles.map { t -> t.firstOrNull()?.uppercaseChar()?.takeIf { it.isLetter() } ?: '#' } else titles.indices.map { (it / STRETCH).toChar() }
