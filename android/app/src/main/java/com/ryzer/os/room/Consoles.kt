package com.ryzer.os.room

import kotlin.math.PI

/*
 * What a game is put into, and the game itself without its case. Every shape here is our own simplification:
 * sizes are approximate, and there are no names, logos or exact copies.
 */

/** How the game goes in. */
enum class Way { TOP, FRONT, BACK, LID, TRAY, UMD, COIN }
enum class ConsoleShape { BOX, HANDHELD, FOLDING, UPRIGHT, CABINET }

/** Millimetres. [look]: whose details it gets. [yaw]: how it stands to the viewer. */
class ConsoleSpec(val w: Float, val h: Float, val d: Float, val color: Int, val trim: Int, val way: Way, val shape: ConsoleShape, val yaw: Float, val look: String)

/** A cartridge, card or disc standing upright, its label to the front. */
class MediaSpec(val kind: Media, val w: Float, val h: Float, val d: Float, val color: Int, val look: String)

object Consoles {
    private const val SOLID = 0xFF shl 24
    private const val DARK = 0x1B1C20
    private const val AWAY = 2.62f      // turned far enough to show its back

    private fun spec(id: String, w: Int, h: Int, d: Int, rgb: Int, way: Way, shape: ConsoleShape = ConsoleShape.BOX, trim: Int = DARK, yaw: Float = .42f) =
        id to ConsoleSpec(w.toFloat(), h.toFloat(), d.toFloat(), rgb or SOLID, trim or SOLID, way, shape, yaw, id)

    private val table = mapOf(
        spec("nes", 256, 90, 203, 0xC9C6C0, Way.FRONT, trim = 0x4A4A4E),
        spec("snes", 200, 72, 242, 0xC4C2C6, Way.TOP, trim = 0x7C7A8C),
        spec("n64", 260, 73, 190, 0x3A3B3F, Way.TOP),
        spec("genesis", 280, 62, 212, 0x2C2D33, Way.TOP, trim = 0x3A3B40),
        spec("mastersystem", 340, 66, 170, 0x2C2D33, Way.TOP, trim = 0x8E2B2B),
        spec("atari2600", 345, 88, 230, 0x302B27, Way.TOP, trim = 0x7A4E2C),
        spec("pce", 230, 50, 140, 0xE8E6E0, Way.FRONT, trim = 0x8C8A84),
        spec("gb", 90, 148, 32, 0xC8C6BE, Way.TOP, ConsoleShape.HANDHELD, 0x5B5966, .3f),
        spec("gbc", 78, 134, 28, 0x5E7F8C, Way.TOP, ConsoleShape.HANDHELD, 0x24262B, .3f),
        spec("gba", 145, 82, 25, 0x4B4A78, Way.TOP, ConsoleShape.HANDHELD, 0x23242A, .3f),
        spec("gamegear", 210, 113, 38, 0x2C2E35, Way.TOP, ConsoleShape.HANDHELD, 0x45474E, .3f),
        spec("ngpc", 125, 80, 24, 0x6B7078, Way.TOP, ConsoleShape.HANDHELD, 0x25272C, .3f),
        spec("psvita", 183, 84, 19, 0x24262C, Way.TOP, ConsoleShape.HANDHELD, 0x3A3C42, .3f),
        spec("switch", 240, 102, 14, 0x3B3D42, Way.TOP, ConsoleShape.HANDHELD, 0x8C9097, .3f),
        spec("nds", 135, 86, 90, 0xD5D8DC, Way.BACK, ConsoleShape.FOLDING, 0x5E636B, AWAY),
        spec("3ds", 135, 86, 90, 0x2B4C5E, Way.BACK, ConsoleShape.FOLDING, 0x16181C, AWAY),
        spec("psp", 170, 74, 23, 0x282A30, Way.UMD, ConsoleShape.HANDHELD, 0x8B8F96, AWAY),
        spec("psx", 270, 60, 188, 0xBDBBB6, Way.LID, trim = 0x77757A),
        spec("dreamcast", 190, 78, 195, 0xE9E8E4, Way.LID, trim = 0x9A9A9C),
        spec("saturn", 260, 83, 230, 0x383A41, Way.LID, trim = 0x55575D),
        spec("gc", 150, 110, 160, 0x4A4670, Way.LID, trim = 0x24232E),
        spec("ps2", 300, 78, 182, 0x292B32, Way.TRAY, trim = 0x2E3138),
        spec("segacd", 300, 70, 212, 0x2C2D33, Way.TRAY, trim = 0x44464C),
        spec("wii", 60, 157, 215, 0xF0F0EE, Way.FRONT, ConsoleShape.UPRIGHT, 0x8E969C, .6f),
        spec("wiiu", 172, 46, 268, 0x2A2C32, Way.FRONT, trim = 0x3C3E44),
        spec("arcade", 90, 250, 110, 0x20222A, Way.COIN, ConsoleShape.CABINET, 0x3D4150, .36f),
        spec("dos", 360, 110, 380, 0xD8D1BC, Way.FRONT, trim = 0x57534A),
    )
    private val plain = spec("", 240, 70, 200, 0x8D9096, Way.TOP).second
    private val pceDisc = spec("pcecd", 260, 60, 150, 0xE8E6E0, Way.LID, trim = 0x8C8A84).second

    fun known(system: String) = system in table
    /** [ext]: the game file's ending; the same console family can take cards and discs. */
    fun of(system: String, ext: String = ""): ConsoleSpec = if (system == "pce" && disc(ext)) pceDisc else table[system] ?: plain

    private fun disc(ext: String) = ext.lowercase() in setOf("cue", "chd", "ccd")
    private fun game(kind: Media, w: Int, h: Int, d: Int, rgb: Int, id: String) = MediaSpec(kind, w.toFloat(), h.toFloat(), d.toFloat(), rgb or SOLID, id)
    private val big = game(Media.DISC, 120, 120, 2, 0xC9CDD3, "disc")

    fun media(system: String, ext: String): MediaSpec = when (system) {
        "nes" -> game(Media.CARTRIDGE, 120, 134, 17, 0x8A8A8E, system)
        "snes" -> game(Media.CARTRIDGE, 130, 88, 20, 0xB9B7BC, system)
        "n64" -> game(Media.CARTRIDGE, 116, 76, 19, 0x6A6B70, system)
        "genesis" -> game(Media.CARTRIDGE, 108, 70, 17, 0x1B1B1D, system)
        "mastersystem" -> game(Media.CARTRIDGE, 108, 68, 16, 0x242427, system)
        "atari2600" -> game(Media.CARTRIDGE, 81, 98, 20, 0x23211F, system)
        "gb" -> game(Media.CARTRIDGE, 57, 65, 8, 0xA9A9A5, system)
        "gbc" -> game(Media.CARTRIDGE, 57, 65, 8, 0x4F5F7A, system)
        "gba" -> game(Media.CARTRIDGE, 57, 35, 7, 0x3C3D44, system)
        "gamegear" -> game(Media.CARTRIDGE, 66, 68, 10, 0x2B2C30, system)
        "ngpc" -> game(Media.CARTRIDGE, 47, 52, 7, 0x5A5D63, system)
        "nds" -> game(Media.CARD, 33, 35, 4, 0x26272B, system)
        "3ds" -> game(Media.CARD, 33, 36, 4, 0xE2E3E5, system)
        "switch" -> game(Media.CARD, 21, 31, 3, 0x2A2B2F, system)
        "psvita" -> game(Media.CARD, 22, 30, 3, 0x22252B, system)
        "psp" -> game(Media.UMD, 65, 64, 5, 0xD5D8DC, system)
        "arcade" -> game(Media.COIN, 24, 24, 3, 0xC9A24B, system)
        "dos" -> game(Media.FLOPPY, 90, 94, 4, 0x2B3550, system)
        "gc" -> game(Media.MINI_DISC, 80, 80, 2, 0xC9CDD3, "disc")
        "pce" -> if (disc(ext)) big else game(Media.CARD, 54, 85, 2, 0xE9E6DC, system)
        "psx", "ps2", "dreamcast", "saturn", "segacd", "wii", "wiiu" -> big
        else -> game(Media.CARTRIDGE, 100, 80, 16, 0x5C5F66, "")
    }
}

private val QUARTER = (PI / 2).toFloat()

/** Collects shapes in millimetres, each standing on its own y. */
internal class Kit {
    val parts = ArrayList<MeshData>()
    fun box(w: Float, h: Float, d: Float, x: Float = 0f, y: Float = 0f, z: Float = 0f, r: Float = 3f, steps: Int = 1) {
        parts += CaseMesh.box(w / 100, h / 100, d / 100, r / 100, steps, x / 100, y / 100, z / 100) }
    /** Standing upright. */
    fun round(r: Float, h: Float, x: Float, y: Float, z: Float, sides: Int = 24) { parts += CaseMesh.cylinder(r / 100, h / 100, sides).moved(Mat4.translate(x / 100, y / 100, z / 100)) }
    /** A round button on a front at depth [z]. */
    fun button(r: Float, x: Float, y: Float, z: Float, out: Float = 2.5f) { parts += CaseMesh.cylinder(r / 100, out / 100, 16).moved(Mat4.translate(x / 100, y / 100, z / 100) * Mat4.rotateX(QUARTER)) }
    fun add(m: MeshData) { parts += m }
}

/** Where a console's moving parts and its slot are. What it looks like: [ConsoleModels]. */
object ConsoleMesh {
    internal const val DOOR = 6f         // how thick the rear door of a handheld is
    internal const val FOLD = 76f        // a folding handheld's halves, front to back
    internal const val HALF = 10.5f      // and how thick each is

    private fun lidHeight(s: ConsoleSpec) = s.h * if (s.look == "gc") .1f else .17f
    /** Where the lid begins. */
    internal fun seam(s: ConsoleSpec) = s.h - lidHeight(s)
    internal fun lidSize(s: ConsoleSpec) = if (s.look == "gc") 104f else 136f
    internal fun lidZ(s: ConsoleSpec) = (s.d - lidSize(s)) / 2 * .5f - 6f
    internal fun trayY(s: ConsoleSpec) = s.h * if (s.look == "segacd") .28f else .74f
    internal fun coinY(s: ConsoleSpec) = s.h * .33f
    private fun topY(s: ConsoleSpec) = when (s.look) { "snes" -> s.h + 3.5f; "genesis" -> s.h + 4f; "atari2600" -> s.h * .98f; else -> s.h }
    internal fun topZ(s: ConsoleSpec) = when { s.shape == ConsoleShape.HANDHELD -> -s.d * .18f; s.look == "atari2600" -> -s.d * .17f; s.look == "snes" -> -14f; else -> -s.d * .08f }
    internal fun frontY(s: ConsoleSpec) = when (s.look) { "nes" -> s.h * .62f; "dos" -> s.h * .73f; else -> s.h * .6f }

    fun build(s: ConsoleSpec): List<Piece> = ConsoleModels.make(s).pieces()

    /** Where the game is once it is in. */
    fun slot(s: ConsoleSpec, m: MediaSpec): Mat4 {
        val lying = Mat4.rotateX(-QUARTER)
        fun at(x: Float, y: Float, z: Float) = Mat4.translate(x / 100, y / 100, z / 100)
        return when (s.way) {
            Way.TOP -> at(0f, topY(s) - m.h * if (s.shape == ConsoleShape.HANDHELD) .62f else .45f, topZ(s))
            Way.FRONT -> if (s.shape == ConsoleShape.UPRIGHT) at(0f, s.h / 2, s.d / 2 + m.h * .12f) * Mat4.rotateZ(QUARTER) * lying else at(if (s.look == "nes") 34f else 0f, frontY(s), s.d / 2 + m.h * .12f) * lying
            Way.BACK -> at(0f, 5.2f, s.d / 2 - FOLD - m.h * .2f) * Mat4.rotateY(2 * QUARTER) * lying
            Way.LID -> at(0f, s.h - lidHeight(s) + 1.4f + m.d / 2, lidZ(s) + m.h / 2) * lying
            Way.TRAY -> at(0f, trayY(s) + .4f + m.d / 2, s.d / 2 - 64f + m.h / 2) * lying
            Way.UMD -> at(0f, (s.h - m.h) / 2, -s.d / 2 + DOOR / 2) * Mat4.rotateY(2 * QUARTER)
            Way.COIN -> at(0f, coinY(s) - 6, s.d / 2) * Mat4.rotateY(-QUARTER)
        }
    }

    /** Which way the game comes from, seen from the console: one unit long. */
    fun from(s: ConsoleSpec): FloatArray = when (s.way) {
        Way.TOP, Way.LID, Way.TRAY -> floatArrayOf(0f, 1f, 0f)
        Way.FRONT, Way.COIN -> floatArrayOf(0f, 0f, 1f)
        Way.BACK, Way.UMD -> floatArrayOf(0f, 0f, -1f)
    }

    /** Moves the lid, tray or door: 0 shut, 1 open. */
    fun moving(s: ConsoleSpec, open: Float): Mat4 {
        fun hinge(y: Float, z: Float, a: Float) = Mat4.translate(0f, y / 100, z / 100) * Mat4.rotateX(a * open) * Mat4.translate(0f, -y / 100, -z / 100)
        return when (s.way) {
            Way.LID -> hinge(s.h - lidHeight(s), lidZ(s) - lidSize(s) / 2, -1.25f)
            Way.TRAY -> Mat4.translate(0f, 0f, 1.24f * open)
            Way.UMD -> hinge(s.h / 2 + 37, -s.d / 2 + DOOR, 1.3f)
            else -> Mat4.identity()
        }
    }
}

/** A flat picture facing forward, showing part of a texture. */
internal fun picture(x0: Float, x1: Float, y0: Float, y1: Float, z: Float, u0: Float, v0: Float, u1: Float, v1: Float) =
    MeshData(floatArrayOf(x0, y0, z, 0f, 0f, 1f, u0, v1, x1, y0, z, 0f, 0f, 1f, u1, v1, x1, y1, z, 0f, 0f, 1f, u1, v0, x0, y1, z, 0f, 0f, 1f, u0, v0), shortArrayOf(0, 1, 2, 0, 2, 3))

object MediaMesh {
    /** The middle of a picture of shape [art] (width over height) that fills a label of shape [label]: how much of its width and height. */
    private fun part(label: Float, art: Float) = if (label > art) 1f to art / label else label / art to 1f

    /** [art]: width over height of the cover its label is cut from. */
    fun build(m: MediaSpec, art: Float): Map<Surface, MeshData> {
        val w = m.w; val h = m.h; val d = m.d; val body = Kit()
        val label: MeshData
        fun flat(x: Float, y0: Float, y1: Float): MeshData {   // the shares of the front that the label covers
            val lw = w * x; val lh = h * (y1 - y0); val (u, v) = part(lw / lh, art)
            return picture(-lw / 200, lw / 200, h * y0 / 100, h * y1 / 100, d / 200 + .003f, .5f - u / 2, .5f - v / 2, .5f + u / 2, .5f + v / 2)
        }
        /** A ring or a round plate standing upright, its picture the right way up. */
        fun round(r: Float, hole: Float, thick: Float, z: Float) = CaseMesh.cylinder(r / 100, thick / 100, 48, hole / 100).moved(Mat4.translate(0f, h / 200, z / 100) * Mat4.rotateX(QUARTER))
        fun printed(r: Float, hole: Float, z: Float): MeshData {
            val (u, v) = part(1f, art); val c = round(r, hole, .3f, z).let { MeshData(it.vertices.copyOf(), it.indices) }
            for (i in c.vertices.indices step 8) { c.vertices[i + 6] = .5f + c.vertices[i] / (r / 100) / 2 * u; c.vertices[i + 7] = .5f - (c.vertices[i + 1] - h / 200) / (r / 100) / 2 * v }
            return c
        }
        when (m.kind) {
            Media.DISC, Media.MINI_DISC -> { body.add(round(w / 2, 7.5f, d, -d / 2)); label = printed(w / 2 * .97f, w * .16f, d / 2 - .1f) }
            Media.COIN -> { body.add(round(w / 2, 0f, d, -d / 2)); label = printed(w / 2 * .8f, 0f, d / 2 - .1f) }
            Media.UMD -> { body.add(CaseMesh.slab(w / 100, h / 100, d / 100, .2f)); label = printed(w * .4f, 5f, d / 2 - .1f) }
            Media.FLOPPY -> { body.box(w, h, d, r = 1.5f); label = flat(.78f, .08f, .62f) }
            Media.CARD -> { body.box(w, h, d, r = .8f, steps = 2); label = if (m.look == "pce") flat(.9f, .3f, .97f) else flat(.84f, .22f, .92f) }
            Media.CARTRIDGE -> {
                when (m.look) {
                    "snes" -> { body.box(w, h * .8f, d * .86f, r = 3f, steps = 2); body.box(w * .72f, h, d, r = 3f, steps = 2) }
                    "n64" -> body.add(CaseMesh.slab(w / 100, h / 100, d / 100, .2f))
                    "nes" -> { body.box(w, h, d, r = 2.5f, steps = 2); for (i in 0..4) body.box(w * .16f, 2f, 1.4f, -w * .38f, h * .3f + i * 9f, d / 2, .4f) }
                    "genesis" -> { body.box(w, h * .86f, d, r = 4f, steps = 2); body.box(w * .84f, h, d * .9f, r = 6f, steps = 2) }
                    else -> body.box(w, h, d, r = 2.5f, steps = 2)
                }
                label = when (m.look) { "snes" -> flat(.64f, .3f, .9f); "nes" -> flat(.6f, .18f, .94f).moved(Mat4.translate(w * .0012f, 0f, 0f)); "atari2600" -> flat(.84f, .3f, .92f); "gb", "gbc" -> flat(.74f, .14f, .74f); else -> flat(.8f, .2f, .84f) }
            }
        }
        return linkedMapOf(Surface.BODY to CaseMesh.merge(body.parts), Surface.FRONT to label)
    }
}

private val shapes = java.util.concurrent.ConcurrentHashMap<String, Map<*, MeshData>>()
/** Shapes are worked out once. */
@Suppress("UNCHECKED_CAST")
internal fun <K> kept(key: String, make: () -> Map<K, MeshData>) = shapes.getOrPut(key, make) as Map<K, MeshData>

private class Built(val pieces: List<Piece>, val screen: ScreenAt?)
private val built = java.util.concurrent.ConcurrentHashMap<String, Built>()

/** The console: [open] 0..1 is its lid, tray or door; [lit] 0..1 its lights, and the game on its screen or marquee. */
fun consoleSolids(s: ConsoleSpec, item: Item, open: Float, lit: Float, at: Mat4): List<Solid> {
    val b = built.getOrPut(s.look) { ConsoleModels.make(s).let { Built(it.pieces(), it.screen) } }
    val out = b.pieces.mapTo(ArrayList(b.pieces.size + 1)) { p ->
        Solid("console:${s.look}:${p.key}", { p.mesh }, Paint(color = p.look.color, rough = p.look.rough, coat = p.look.coat, glow = if (p.look.led) .15f + 1.3f * lit else 0f),
            if (p.moving) at * ConsoleMesh.moving(s, open) else at)
    }
    val art = Cases.printed(item.spec)
    val shot = if (s.way == Way.COIN) ScreenAt(-s.w * .43f, s.w * .43f, s.h * .872f, s.h * .978f, s.d * .3f + .5f) else b.screen
    if (shot != null && (lit > 0f || s.way == Way.COIN)) out += Solid("console:${s.look}:SHOT:$art", { kept("shot:${s.look}:$art") { mapOf(0 to shown(shot, art)) }.getValue(0) },
        Paint("front:${item.id}", color = item.base, rough = .3f, coat = .4f, glow = .9f * lit), at)
    return out
}

/** The middle of a cover of shape [art] on a screen. */
private fun shown(a: ScreenAt, art: Float): MeshData { val shape = (a.x1 - a.x0) / (a.y1 - a.y0); val u = if (shape > art) .5f else .5f * shape / art; val v = if (shape > art) .5f * art / shape else .5f
    return picture(a.x0 / 100, a.x1 / 100, a.y0 / 100, a.y1 / 100, a.z / 100, .5f - u, .5f - v, .5f + u, .5f + v) }

/** A cartridge, card or disc with a piece of the game's cover on its label. */
fun mediaSolids(m: MediaSpec, item: Item, at: Mat4): List<Solid> {
    val art = Cases.printed(item.spec); val key = "media:${m.look}:${m.w}:${art}"
    val (body, label) = kept(key) { MediaMesh.build(m, art) }.let { it.getValue(Surface.BODY) to it.getValue(Surface.FRONT) }
    val shiny = m.kind == Media.DISC || m.kind == Media.MINI_DISC || m.kind == Media.COIN
    return listOf(
        Solid("$key:BODY", { body }, Paint(color = m.color, rough = if (shiny) .2f else .45f, coat = if (shiny) .6f else .15f), at),
        if (m.kind == Media.COIN) Solid("$key:FRONT", { label }, Paint(color = 0xFFE0BE6A.toInt(), rough = .3f, coat = .5f), at)
        else Solid("$key:FRONT", { label }, Paint("front:${item.id}", color = item.base, rough = .4f, coat = .3f), at))
}
