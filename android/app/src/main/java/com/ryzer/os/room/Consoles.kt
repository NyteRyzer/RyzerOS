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

enum class ConsolePart { BODY, TRIM, SCREEN, MOVING }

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
        spec("genesis", 280, 62, 212, 0x1E1E21, Way.TOP, trim = 0x3A3B40),
        spec("mastersystem", 340, 66, 170, 0x1E1E21, Way.TOP, trim = 0x8E2B2B),
        spec("atari2600", 345, 88, 230, 0x201D1B, Way.TOP, trim = 0x7A4E2C),
        spec("pce", 230, 50, 140, 0xE8E6E0, Way.FRONT, trim = 0x8C8A84),
        spec("gb", 90, 148, 32, 0xC8C6BE, Way.TOP, ConsoleShape.HANDHELD, 0x5B5966, .3f),
        spec("gbc", 78, 134, 28, 0x5E7F8C, Way.TOP, ConsoleShape.HANDHELD, 0x24262B, .3f),
        spec("gba", 145, 82, 25, 0x4B4A78, Way.TOP, ConsoleShape.HANDHELD, 0x23242A, .3f),
        spec("gamegear", 210, 113, 38, 0x1C1D20, Way.TOP, ConsoleShape.HANDHELD, 0x45474E, .3f),
        spec("ngpc", 125, 80, 24, 0x6B7078, Way.TOP, ConsoleShape.HANDHELD, 0x25272C, .3f),
        spec("psvita", 183, 84, 19, 0x17181B, Way.TOP, ConsoleShape.HANDHELD, 0x3A3C42, .3f),
        spec("switch", 240, 102, 14, 0x3B3D42, Way.TOP, ConsoleShape.HANDHELD, 0x8C9097, .3f),
        spec("nds", 135, 86, 90, 0xD5D8DC, Way.BACK, ConsoleShape.FOLDING, 0x5E636B, AWAY),
        spec("3ds", 135, 86, 90, 0x2B4C5E, Way.BACK, ConsoleShape.FOLDING, 0x16181C, AWAY),
        spec("psp", 170, 74, 23, 0x1A1B1E, Way.UMD, ConsoleShape.HANDHELD, 0x8B8F96, AWAY),
        spec("psx", 270, 60, 188, 0xBDBBB6, Way.LID, trim = 0x77757A),
        spec("dreamcast", 190, 78, 195, 0xE9E8E4, Way.LID, trim = 0x9A9A9C),
        spec("saturn", 260, 83, 230, 0x2A2B2E, Way.LID, trim = 0x55575D),
        spec("gc", 150, 110, 160, 0x4A4670, Way.LID, trim = 0x24232E),
        spec("ps2", 300, 78, 182, 0x17181C, Way.TRAY, trim = 0x2E3138),
        spec("segacd", 300, 70, 212, 0x1E1E21, Way.TRAY, trim = 0x44464C),
        spec("wii", 60, 157, 215, 0xF0F0EE, Way.FRONT, ConsoleShape.UPRIGHT, 0x8E969C, .6f),
        spec("wiiu", 172, 46, 268, 0x1B1C1F, Way.FRONT, trim = 0x3C3E44),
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
    fun cross(size: Float, x: Float, y: Float, z: Float) { box(size, size / 3, 4f, x, y - size / 6, z, 1f); box(size / 3, size, 4f, x, y - size / 2, z, 1f) }
    fun add(m: MeshData) { parts += m }
}

object ConsoleMesh {
    private const val DOOR = 6f         // how thick the rear door of a handheld is
    private const val FOLD = 76f        // a folding handheld's halves, front to back
    private const val HALF = 10.5f      // and how thick each is

    private fun lidHeight(s: ConsoleSpec) = s.h * .24f
    private fun lidSize(s: ConsoleSpec) = if (s.look == "gc") 104f else 136f
    private fun lidX(s: ConsoleSpec) = 0f
    private fun lidZ(s: ConsoleSpec) = (s.d - lidSize(s)) / 2 * .5f - 6f
    private fun trayY(s: ConsoleSpec) = s.h * .56f
    private fun coinY(s: ConsoleSpec) = s.h * .33f

    fun build(s: ConsoleSpec): Map<ConsolePart, MeshData> {
        val body = Kit(); val trim = Kit(); val screen = Kit(); val moving = Kit()
        val w = s.w; val h = s.h; val d = s.d; val f = d / 2
        when (s.shape) {
            ConsoleShape.BOX, ConsoleShape.UPRIGHT -> {
                if (s.way == Way.LID) { body.box(w, h - lidHeight(s), d, r = 7f, steps = 2); lid(s, moving) } else if (s.look !in setOf("nes", "ps2", "atari2600")) body.box(w, h, d, r = 7f, steps = 2)
                boxDetails(s, body, trim, screen)
                if (s.way == Way.TRAY) { moving.box(130f, 5f, 128f, 0f, trayY(s) - 5, f - 64f, 2f); moving.box(136f, 13f, 4f, 0f, trayY(s) - 8, f - .5f, 1.5f) }
            }
            ConsoleShape.HANDHELD -> handheld(s, body, trim, screen, moving)
            ConsoleShape.FOLDING -> {
                val back = f - FOLD
                body.box(w, HALF, FOLD, z = f - FOLD / 2, r = 4f, steps = 2)
                val lean = Mat4.translate(0f, HALF / 100, (back + HALF / 2) / 100) * Mat4.rotateX(-.17f)
                body.add(CaseMesh.box(w / 100, FOLD / 100, HALF / 100, .04f, 2).moved(lean))
                screen.add(CaseMesh.box(.66f, .46f, .02f, .006f, 1).moved(lean * Mat4.translate(0f, .15f, HALF / 200)))
                screen.box(62f, 1.5f, 46f, y = HALF - .6f, z = f - FOLD / 2, r = .5f)
                for (x in listOf(-1, 1)) trim.add(CaseMesh.cylinder(.055f, .34f, 16).moved(Mat4.translate(x * w / 270 + .17f, HALF / 100, (back + 4) / 100) * Mat4.rotateZ(QUARTER)))
                trim.round(4f, 2f, w * .38f, HALF - .5f, f - 26f, 14); trim.round(4f, 2f, w * .38f, HALF - .5f, f - 46f, 14)
                trim.box(40f, 6.5f, 2f, y = 2f, z = back - .4f, r = .5f)
            }
            ConsoleShape.CABINET -> {
                body.box(w, h * .48f, d, r = 3f); body.box(w, h * .46f, d * .52f, y = h * .46f, z = -d * .24f, r = 3f)
                body.box(w, h * .15f, d * .82f, y = h * .85f, z = -d * .09f, r = 3f)
                for (x in listOf(-1, 1)) body.box(5f, h * .42f, d * .74f, x * (w / 2 - 2.5f), h * .46f, -d * .13f, 2f)
                trim.box(w * .98f, 7f, d * .4f, y = h * .475f, z = d * .28f, r = 2f)
                trim.round(1.6f, 14f, -w * .2f, h * .5f, d * .3f, 10); trim.round(5f, 9f, -w * .2f, h * .54f, d * .3f, 14)
                for (x in listOf(.06f, .2f, .34f)) trim.round(4.4f, 3f, w * x, h * .5f, d * .3f, 14)
                trim.box(30f, 46f, 2f, y = h * .19f, z = f, r = 1f)
                screen.add(CaseMesh.box(w * .0084f, h * .0033f, .04f, .01f, 1).moved(Mat4.translate(0f, h * .0051f, d * .0008f) * Mat4.rotateX(-.2f)))
                screen.box(3f, 14f, 1.4f, y = coinY(s) - 1, z = f + 1f, r = .4f)
                moving.add(front(-w * .0046f, w * .0046f, h * .00857f, h * .00857f + w * .00345f, d * .0032f + .004f))
            }
        }
        return linkedMapOf(ConsolePart.BODY to body, ConsolePart.TRIM to trim, ConsolePart.SCREEN to screen, ConsolePart.MOVING to moving)
            .filterValues { it.parts.isNotEmpty() }.mapValues { CaseMesh.merge(it.value.parts) }
    }

    private fun lid(s: ConsoleSpec, k: Kit) {
        val t = lidHeight(s); val y = s.h - t; val r = lidSize(s) / 2
        if (s.look == "saturn" || s.look == "pcecd") k.box(lidSize(s), t, lidSize(s), lidX(s), y, lidZ(s), 6f, 2) else { k.round(r, t * .8f, lidX(s), y, lidZ(s), 40); k.round(r * .92f, t, lidX(s), y, lidZ(s), 40) }
    }

    private fun boxDetails(s: ConsoleSpec, body: Kit, trim: Kit, screen: Kit) {
        val w = s.w; val h = s.h; val d = s.d; val f = d / 2
        when (s.look) {
            "nes" -> {
                body.box(w, h * .52f, d, y = h * .48f, r = 4f, steps = 2); trim.box(w - 8, h * .5f, d - 8, r = 4f, steps = 2)
                screen.box(150f, 23f, 3f, 34f, h * .5f, f - .6f, 1f)
                for (x in listOf(-108f, -84f)) body.box(18f, 9f, 5f, x, h * .16f, f - 4f, 1.5f)
            }
            "snes" -> {
                body.box(w * .62f, 5f, d * .52f, y = h - 1.5f, z = -10f, r = 2f)
                for (x in listOf(-1, 1)) trim.box(20f, 7f, 44f, x * w * .36f, h - 1f, 34f, 2f)
                for (x in listOf(-1, 1)) screen.box(34f, 17f, 3f, x * w * .22f, h * .2f, f - 1f, 2f)
            }
            "n64" -> {
                for (x in listOf(-1, 1)) body.box(30f, 9f, d * .74f, x * w * .39f, h - 5f, 4f, 4f, 2)
                for (i in 0..3) screen.box(28f, 15f, 3f, (i - 1.5f) * 48f, h * .22f, f - 1f, 3f)
                for (x in listOf(-1, 1)) trim.box(15f, 6f, 24f, x * w * .39f, h + 1.5f, f - 40f, 2f)
            }
            "genesis" -> {
                trim.round(78f, 3f, -w * .12f, h - .5f, -4f, 48); body.round(70f, 4.5f, -w * .12f, h - .5f, -4f, 48)
                trim.box(14f, 7f, 26f, w * .3f, h - 2f, 50f, 2f); trim.box(24f, 5f, 12f, w * .4f, h - 2f, 54f, 2f)
                for (x in listOf(-.3f, -.18f)) screen.box(26f, 13f, 3f, w * x, h * .22f, f - 1f, 2f)
            }
            "mastersystem" -> {
                trim.box(w * .3f, 3f, 5f, -w * .28f, h - 1f, f - 36f, 1f); trim.box(w * .92f, 3.5f, 2.5f, y = h * .5f, z = f, r = 1f)
                for (x in listOf(.28f, .38f)) trim.box(20f, 5f, 14f, w * x, h - 2f, f - 34f, 2f)
                for (x in listOf(-.36f, -.24f)) screen.box(26f, 13f, 3f, w * x, h * .18f, f - 1f, 2f)
            }
            "atari2600" -> {
                body.box(w, h * .62f, d - 14, z = -7f, r = 4f, steps = 2); body.box(w * .97f, h * .4f, d * .56f, y = h * .58f, z = -d * .2f, r = 4f, steps = 2)
                trim.box(w * .985f, h * .56f, 13f, y = 2f, z = f - 7f, r = 2f)
                for (x in listOf(-.38f, -.28f, -.18f, .18f, .28f, .38f)) { screen.round(2.4f, 12f, w * x, h * .62f, 34f, 10); body.round(4f, 5f, w * x, h * .74f, 34f, 12) }
                for (i in 0..8) body.box(w * .9f, 1.6f, 3f, y = h * .615f, z = 52f + i * 5f, r = .5f)
            }
            "pce", "pcecd" -> {
                trim.box(w * .96f, 2.5f, 2.5f, y = h * .3f, z = f - .4f, r = .8f); trim.box(26f, 6f, 3f, -w * .36f, h * .55f, f - .6f, 1.5f)
                screen.round(8f, 2f, w * .36f, h * (if (s.look == "pce") 1f else .76f) - 1f, f - 24f, 16)
                if (s.look == "pce") for (i in 0..4) trim.box(w * .4f, 1.6f, 4f, y = h - .6f, z = -14f - i * 9f, r = .5f)
            }
            "psx" -> {
                for ((x, r) in listOf(-.36f to 13f, .36f to 13f)) trim.round(r, 5f, w * x, h * .76f - 1f, f - 30f, 24)
                for (x in listOf(-.17f, .17f)) { screen.box(48f, 14f, 3f, w * x, h * .16f, f - 1f, 2f); trim.box(48f, 5f, 3f, w * x, h * .46f, f - 1f, 1f) }
            }
            "dreamcast" -> {
                trim.box(26f, 4f, 12f, -w * .34f, h * .76f - 1.5f, f - 18f, 3f); trim.box(18f, 4f, 12f, w * .36f, h * .76f - 1.5f, f - 18f, 3f)
                for (i in 0..3) screen.box(30f, 15f, 3f, (i - 1.5f) * 42f, h * .2f, f - 1f, 2f)
            }
            "saturn" -> {
                for (x in listOf(-.38f, -.29f)) trim.round(9f, 4f, w * x, h * .76f - 1f, f - 24f, 20); trim.round(12f, 4f, w * .37f, h * .76f - 1f, f - 26f, 20)
                for (x in listOf(-.16f, .16f)) screen.box(50f, 12f, 3f, w * x, h * .18f, f - 1f, 2f)
            }
            "gc" -> {
                trim.box(w * .56f, 9f, 5f, y = h * .5f, z = -f - 3f, r = 2f)
                for (i in 0..3) screen.button(9f, (i - 1.5f) * 31f, h * .27f, f - 1f); for (x in listOf(-1, 1)) trim.round(7f, 4f, x * w * .4f, h * .76f - 1f, f - 14f, 18)
            }
            "ps2" -> {
                body.box(w, h * .46f, d, y = h * .54f, r = 2.5f); body.box(w * .97f, h * .56f, d * .96f, r = 2f)
                for (i in 0..5) trim.box(w * .55f, 2f, 2f, -w * .2f, 5f + i * 6f, f - 4f, .6f)
                for (x in listOf(.2f, .36f)) screen.box(36f, 12f, 3f, w * x, h * .2f, f - 4.5f, 1f)
            }
            "segacd" -> { trim.box(w * .96f, 2.5f, 2.5f, y = h * .34f, z = f - .4f, r = .8f); for (x in listOf(-.4f, -.33f)) screen.box(13f, 5f, 3f, w * x, h * .66f, f - 1f, 1f) }
            "wii" -> { trim.box(1.5f, h * .8f, 2f, w * .36f, h * .1f, f - .2f, .5f); for (y in listOf(.12f, .2f, .84f)) trim.button(3.6f, -w * .3f, h * y, f - 1f)
                trim.box(w + 6, 9f, d * .7f, r = 2f) }
            "wiiu" -> { trim.box(w * .3f, 9f, 2.5f, w * .28f, h * .3f, f - .6f, 1f); trim.button(4f, -w * .42f, h * .4f, f - 1f) }
            "dos" -> {
                trim.box(w * .97f, 2f, 2.5f, y = h * .5f, z = f - .4f, r = .6f); trim.box(130f, 26f, 3f, w * .22f, h * .15f, f - 1f, 2f)
                for (i in 0..5) trim.box(110f, 2.5f, 2.5f, -w * .28f, h * .1f + i * 6f, f - .5f, .6f); trim.box(22f, 14f, 4f, -w * .42f, h * .68f, f - 1f, 2f)
            }
            else -> for (x in listOf(-.2f, .2f)) screen.box(34f, 14f, 3f, w * x, h * .2f, f - 1f, 2f)
        }
        val m = Consoles.media(if (s.look == "pcecd") "psx" else s.look, "bin")
        when (s.way) {
            Way.TOP -> { val y = topY(s); screen.box(m.w + 9, 2f, m.d + 8, y = y - 1f, z = topZ(s), r = .6f)
                trim.box(m.w + 20, 1.6f, m.d + 19, y = y - 1f, z = topZ(s), r = .6f) }
            Way.FRONT -> if (s.shape == ConsoleShape.UPRIGHT) screen.box(5f, m.w + 5, 2f, y = h * .5f - m.w / 2 - 2.5f, z = f, r = .8f)
                else if (s.look != "nes") screen.box(m.w + 6, m.d + 4, 2f, y = frontY(s) - m.d / 2 - 2, z = f, r = .8f)
            Way.LID -> { val r = lidSize(s) / 2; screen.round(r * .93f, 1.4f, lidX(s), h - lidHeight(s) - .6f, lidZ(s), 36); trim.round(8f, 3.4f, lidX(s), h - lidHeight(s), lidZ(s), 16) }
            Way.TRAY -> screen.box(140f, 16f, 2f, y = trayY(s) - 9.5f, z = f - .6f, r = .8f)
            else -> {}
        }
    }

    private fun topY(s: ConsoleSpec) = when (s.look) { "snes" -> s.h + 3.5f; "genesis" -> s.h + 4f; "atari2600" -> s.h * .98f; else -> s.h }
    private fun topZ(s: ConsoleSpec) = when { s.shape == ConsoleShape.HANDHELD -> -s.d * .18f; s.look == "atari2600" -> -s.d * .17f; s.look == "snes" -> -14f; else -> -s.d * .08f }
    private fun frontY(s: ConsoleSpec) = when (s.look) { "nes" -> s.h * .62f; "dos" -> s.h * .73f; else -> s.h * .6f }

    private fun handheld(s: ConsoleSpec, body: Kit, trim: Kit, screen: Kit, moving: Kit) {
        val w = s.w; val h = s.h; val umd = s.way == Way.UMD; val d = if (umd) s.d - DOOR else s.d; val z = if (umd) DOOR / 2 else 0f; val f = z + d / 2
        body.add(CaseMesh.slab(w / 100, h / 100, d / 100, minOf(w, h) * (if (s.look == "psp" || s.look == "psvita") .0042f else .0015f)).moved(Mat4.translate(0f, 0f, z / 100)))
        if (h > w) {
            trim.box(w * .86f, h * .42f, 2f, y = h * .52f, z = f - .4f, r = .8f); screen.box(w * .56f, h * .32f, 2f, y = h * .57f, z = f + .5f, r = .5f)
            trim.cross(w * .26f, -w * .27f, h * .33f, f + .4f); trim.button(w * .06f, w * .16f, h * .29f, f - .5f); trim.button(w * .06f, w * .34f, h * .35f, f - .5f)
            for (x in listOf(-.1f, .08f)) trim.box(w * .13f, 3f, 2f, w * x, h * .13f, f, .8f)
        } else {
            val sw = when (s.look) { "switch" -> .62f; "psvita", "psp" -> .58f; else -> .46f }; val sh = if (s.look in setOf("switch", "psvita", "psp")) .8f else .62f
            screen.box(w * sw, h * sh, 2f, y = h * (1 - sh) / 2, z = f, r = .6f)
            trim.cross(h * .22f, -w * .37f, h * .56f, f + .4f)
            val r = h * .05f; for ((x, y) in listOf(0f to 1f, 1f to 0f, 0f to -1f, -1f to 0f)) trim.button(r, w * .37f + x * r * 1.9f, h * .56f + y * r * 1.9f, f - .5f)
            if (s.look == "switch") for (x in listOf(-1, 1)) trim.box(1.4f, h * .98f, s.d + 1, x * w * .33f, h * .01f, 0f, .4f)
            for (x in listOf(-1, 1)) trim.box(w * .15f, 3f, d * .5f, x * w * .36f, h - 1.6f, z, 1f)
        }
        if (umd) {
            moving.round(37f, DOOR, 0f, 0f, 0f, 40); val m = moving.parts.removeAt(0).moved(Mat4.translate(0f, h / 200, (z - d / 2) / 100) * Mat4.rotateX(-QUARTER))
            moving.add(m); screen.add(CaseMesh.cylinder(.345f, .012f, 36).moved(Mat4.translate(0f, h / 200, (z - d / 2) / 100 + .004f) * Mat4.rotateX(-QUARTER)))
        } else {
            val m = Consoles.media(s.look, "bin"); screen.box(m.w + 5, 1.6f, m.d + 4, y = h - .8f, z = topZ(s), r = .5f)
        }
    }

    /** Where the game is once it is in. */
    fun slot(s: ConsoleSpec, m: MediaSpec): Mat4 {
        val lying = Mat4.rotateX(-QUARTER)
        fun at(x: Float, y: Float, z: Float) = Mat4.translate(x / 100, y / 100, z / 100)
        return when (s.way) {
            Way.TOP -> at(0f, topY(s) - m.h * if (s.shape == ConsoleShape.HANDHELD) .62f else .45f, topZ(s))
            Way.FRONT -> if (s.shape == ConsoleShape.UPRIGHT) at(0f, s.h / 2, s.d / 2 + m.h * .12f) * Mat4.rotateZ(QUARTER) * lying else at(if (s.look == "nes") 34f else 0f, frontY(s), s.d / 2 + m.h * .12f) * lying
            Way.BACK -> at(0f, 5.2f, s.d / 2 - FOLD - m.h * .2f) * Mat4.rotateY(2 * QUARTER) * lying
            Way.LID -> at(lidX(s), s.h - lidHeight(s) + 1.4f + m.d / 2, lidZ(s) + m.h / 2) * lying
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

    private fun front(x0: Float, x1: Float, y0: Float, y1: Float, z: Float) = picture(x0, x1, y0, y1, z, 0f, 0f, 1f, 1f)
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

/** The console: [open] 0..1 is its lid, tray or door; [lit] 0..1 its marquee. */
fun consoleSolids(s: ConsoleSpec, item: Item, open: Float, lit: Float, at: Mat4): List<Solid> = kept("console:${s.look}") { ConsoleMesh.build(s) }.map { (part, shape) ->
    val key = "console:${s.look}:$part"
    val paint = when (part) {
        ConsolePart.BODY -> Paint(color = s.color, rough = .42f, coat = .15f)
        ConsolePart.TRIM -> Paint(color = s.trim, rough = .5f)
        ConsolePart.SCREEN -> Paint(color = 0xFF101216.toInt(), rough = .3f, coat = .25f)
        ConsolePart.MOVING -> if (s.way == Way.COIN) Paint("front:${item.id}", color = item.base, rough = .4f, coat = .3f, glow = .9f * lit)
            else Paint(color = s.color, rough = .4f, coat = .2f)
    }
    Solid(key, { shape }, paint, if (part == ConsolePart.MOVING) at * ConsoleMesh.moving(s, open) else at)
}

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
