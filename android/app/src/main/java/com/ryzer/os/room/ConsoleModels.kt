package com.ryzer.os.room

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/*
 * What every console looks like. They are our own designs in the spirit of each machine: the kind of shape, buttons and
 * colours you would expect, but no names, no logos and no exact copies. Everything in millimetres, standing on y = 0.
 */

/** A material. [led]: lights up when the console is switched on. */
internal data class Look(val color: Int, val rough: Float = .42f, val coat: Float = .15f, val led: Boolean = false)

/** All of a console that is made of one material. [casts]: big enough to throw a shadow. */
class Piece internal constructor(val key: String, val mesh: MeshData, internal val look: Look, val moving: Boolean, val casts: Boolean)

/** Where a handheld's screen is, to show the game on: x0, x1, y0, y1 and how far forward. */
class ScreenAt(val x0: Float, val x1: Float, val y0: Float, val y1: Float, val z: Float)

private const val Q = (PI / 2).toFloat()
private fun rgb(c: Int, rough: Float = .42f, coat: Float = .15f) = Look(c or (0xFF shl 24), rough, coat)
private fun led(c: Int) = Look(c or (0xFF shl 24), .3f, .4f, true)
private fun shade(c: Int, k: Float): Int { fun ch(s: Int) = ((((c shr s) and 255) * k).toInt().coerceIn(0, 255)) shl s
    return (0xFF shl 24) or ch(16) or ch(8) or ch(0) }
private val HOLE = rgb(0x0B0C0E, .7f, 0f)
private val INSIDE = rgb(0x17181B, .55f, .05f)
private val GLASS = rgb(0x0C0E13, .16f, .8f)
private val STEEL = rgb(0xB9BDC4, .25f, .5f)
private val GOLD = rgb(0xC9A24B, .3f, .4f)
private val RUBBER = rgb(0x2A2B2F, .75f, .02f)
private val RED = led(0xE8342C); private val GREEN = led(0x3FD46A); private val BLUE = led(0x3C9BFF); private val AMBER = led(0xFF9A2E)
private val YELLOW_KEY = rgb(0xE9B824, .35f, .3f); private val RED_KEY = rgb(0xCF3A34, .35f, .3f); private val BLUE_KEY = rgb(0x3E6FC4, .35f, .3f); private val GREEN_KEY = rgb(0x2F9E62, .35f, .3f)

/** Collects a console's shapes by material. */
internal class Model(private val s: ConsoleSpec) {
    private class Heap { val still = ArrayList<MeshData>(); val moving = ArrayList<MeshData>(); var big = false }
    private val heaps = LinkedHashMap<Look, Heap>()
    private val turns = ArrayDeque<Mat4>()
    private var moves = false
    var screen: ScreenAt? = null
    val body = Look(s.color); val low = Look(shade(s.color, .74f), .5f, .08f); val trim = Look(s.trim, .5f, .08f)
    init { heaps[body] = Heap() }

    fun add(l: Look, m: MeshData, big: Boolean = false) { val h = heaps.getOrPut(l) { Heap() }; (if (moves) h.moving else h.still) += turns.foldRight(m) { t, x -> x.moved(t) }; h.big = h.big || big }
    /** What is made in here stands at x, y, z and is tilted back by [back], turned round itself by [roll]. */
    fun on(x: Float, y: Float, z: Float, back: Float = 0f, roll: Float = 0f, make: () -> Unit) { turns.addLast(Mat4.translate(x / 100, y / 100, z / 100) * Mat4.rotateX(-back) * Mat4.rotateZ(roll)); make(); turns.removeLast() }
    fun moving(make: () -> Unit) { moves = true; make(); moves = false }

    /** Standing on the ground plan [o], from y0 to y1. */
    fun up(l: Look, o: Outline, y0: Float, y1: Float, low: Float = 1f, high: Float = 2.5f, narrow: Float = 1f, big: Boolean = false) = add(l, Shapes.push(o, Axis.UP, Shapes.edge(y0, y1, low, high, narrow)), big)
    /** A ground plan rectangle in the middle of x, z. */
    fun plan(w: Float, d: Float, r: Float, x: Float = 0f, z: Float = 0f) = Outline.rect(w, d, r).at(x, -z)
    fun slabUp(l: Look, w: Float, d: Float, y0: Float, y1: Float, r: Float = 6f, x: Float = 0f, z: Float = 0f, low: Float = 1f, high: Float = 2.5f, narrow: Float = 1f, big: Boolean = false) = up(l, plan(w, d, r, x, z), y0, y1, low, high, narrow, big)
    /** Facing the viewer, from z0 to z1. */
    fun out(l: Look, o: Outline, z0: Float, z1: Float, back: Float = 0f, edge: Float = .8f, big: Boolean = false) = add(l, Shapes.push(o, Axis.FRONT, Shapes.edge(z0, z1, back, edge)), big)
    /** A flat thing on a front at depth [z]: x, y are its middle. */
    fun tile(l: Look, w: Float, h: Float, x: Float, y: Float, z: Float, thick: Float = 1.2f, r: Float = 1.5f, edge: Float = .4f) = out(l, Outline.rect(w, h, r).at(x, y), z - 1f, z + thick, 0f, edge)
    fun disc(l: Look, r: Float, x: Float, y: Float, z: Float, thick: Float = 2.5f, edge: Float = .8f, sides: Int = if (r < 3) 10 else if (r < 10) 16 else 28) = out(l, Outline.circle(r, sides).at(x, y), z - 1f, z + thick, 0f, edge)
    /** Between x0 and x1, its side seen from the right: [o] runs over z and y. */
    fun across(l: Look, o: Outline, x0: Float, x1: Float, edge: Float = 2f, big: Boolean = false) = add(l, Shapes.push(o, Axis.SIDE, Shapes.edge(x0, x1, edge, edge)), big)
    fun frame(l: Look, w: Float, h: Float, x: Float, y: Float, z: Float, wide: Float = 2f, thick: Float = 1.6f, r: Float = 2f) = add(l, Shapes.ring(Outline.rect(w, h, r).at(x, y), wide, Axis.FRONT, z - .5f, z + thick))
    fun hoop(l: Look, r: Float, wide: Float, x: Float, y: Float, z: Float, thick: Float = 1.6f) = add(l, Shapes.ring(Outline.circle(r, if (r < 12) 18 else 36).at(x, y), wide, Axis.FRONT, z - .5f, z + thick))
    fun hoopUp(l: Look, r: Float, wide: Float, x: Float, y: Float, z: Float, thick: Float = 1.6f) = add(l, Shapes.ring(Outline.circle(r, 40).at(x, -z), wide, Axis.UP, y - .5f, y + thick))
    fun post(l: Look, r: Float, y0: Float, y1: Float, x: Float, z: Float, edge: Float = .8f) = up(l, Outline.circle(r, if (r < 3) 10 else if (r < 12) 18 else 40).at(x, -z), y0, y1, 0f, edge)
    fun ball(l: Look, r: Float, x: Float, y: Float, z: Float) = add(l, Shapes.push(Outline.circle(r, 16).at(x, -z), Axis.UP, (0..6).map { val a = Q * (it - 3) / 3.2f; floatArrayOf(y + r * sin(a), r * (1 - cos(a)), 1f) }))

    fun cross(l: Look, size: Float, x: Float, y: Float, z: Float, thick: Float = 3.5f) { val a = size / 2; val b = size / 6
        out(l, Outline.of(-b, -a, 1.2f, b, -a, 1.2f, b, -b, .4f, a, -b, 1.2f, a, b, 1.2f, b, b, .4f, b, a, 1.2f, -b, a, 1.2f, -b, b, .4f, -a, b, 1.2f, -a, -b, 1.2f, -b, -b, .4f).at(x, y), z - 1f, z + thick, 0f, .7f) }
    /** A thumb stick. */
    fun stick(l: Look, r: Float, x: Float, y: Float, z: Float) { hoop(INSIDE, r * 1.12f, r * .14f, x, y, z, .8f); disc(HOLE, r * 1.12f, x, y, z, .1f, 0f); disc(l, r * .5f, x, y, z, 1.8f); disc(l, r, x, y, z + 2.2f, 1.3f, .8f); hoop(l, r * .55f, r * .12f, x, y, z + 3.4f, .4f) }
    /** Four buttons in a diamond, [reach] from its middle: top, right, bottom, left. */
    fun four(x: Float, y: Float, z: Float, r: Float, reach: Float, a: Look, b: Look = a, c: Look = a, d: Look = a, thick: Float = 2.6f) {
        disc(a, r, x, y + reach, z, thick); disc(b, r, x + reach, y, z, thick); disc(c, r, x, y - reach, z, thick); disc(d, r, x - reach, y, z, thick) }
    /** A grid of small holes for a loudspeaker. */
    fun holes(cols: Int, rows: Int, step: Float, x: Float, y: Float, z: Float, r: Float = .8f) { for (i in 0 until cols) for (j in 0 until rows) if (cols < 4 || rows < 4 || (i % (cols - 1) != 0 || j % (rows - 1) != 0))
        out(HOLE, Outline.circle(r, 6).at(x + (i - (cols - 1) / 2f) * step, y + (j - (rows - 1) / 2f) * step), z - .5f, z + .12f, 0f, 0f) }
    /** Slits side by side on a front. */
    fun slits(n: Int, w: Float, h: Float, step: Float, x: Float, y: Float, z: Float, lean: Float = 0f, l: Look = HOLE) { for (i in 0 until n) out(l, Outline.rect(w, h, minOf(w, h) * .45f).turned(lean).at(x + (i - (n - 1) / 2f) * step, y), z - .5f, z + .15f, 0f, 0f) }
    /** Slits on a top, running front to back or across. */
    fun slitsUp(n: Int, w: Float, d: Float, step: Float, x: Float, y: Float, z: Float, across: Boolean = false, l: Look = HOLE) { for (i in 0 until n) { val o = (i - (n - 1) / 2f) * step
        up(l, plan(w, d, minOf(w, d) * .45f, x + if (across) 0f else o, z + if (across) o else 0f), y - .5f, y + .15f, 0f, 0f) } }
    fun feet(w: Float, d: Float, r: Float = 7f) { for (x in listOf(-1, 1)) for (z in listOf(-1, 1)) post(RUBBER, r, 0f, 3f, x * w / 2, z * d / 2, 0f) }

    /** A controller socket with a wide plug: a frame, a dark hole and rows of pins. */
    fun socket(w: Float, h: Float, x: Float, y: Float, z: Float, pins: Int, rim: Look, r: Float = 2f, metal: Look = GOLD, rows: Int = 1) {
        tile(HOLE, w, h, x, y, z, .2f, r, 0f); frame(rim, w, h, x, y, z, 2f, 1.8f, r)
        for (j in 0 until rows) { val k = if (rows > 1 && j == 0) pins - 1 else pins
            for (i in 0 until k) disc(metal, 1f, x + (i - (k - 1) / 2f) * (w * .8f / pins), y + (j - (rows - 1) / 2f) * h * .42f, z, .9f, 0f, 6) } }
    /** A round controller socket. */
    fun jack(r: Float, x: Float, y: Float, z: Float, rim: Look, metal: Look = GOLD, flat: Boolean = true) {
        disc(HOLE, r, x, y, z, .2f, 0f); hoop(rim, r, r * .28f, x, y, z, 2f); if (flat) tile(INSIDE, r * 1.05f, r * .5f, x, y - r * .1f, z, .8f, 1f)
        for (i in -1..1) disc(metal, .9f, x + i * r * .36f, y + r * .5f, z, .9f, 0f, 6) }
    fun usb(x: Float, y: Float, z: Float, w: Float = 14f, h: Float = 6.5f, upright: Boolean = false) { val a = if (upright) h else w; val b = if (upright) w else h
        tile(HOLE, a, b, x, y, z, .2f, .6f, 0f); frame(STEEL, a, b, x, y, z, 1f, .9f, .6f); if (upright) tile(INSIDE, a * .3f, b * .8f, x, y, z, .7f, .3f) else tile(INSIDE, a * .8f, b * .3f, x, y, z, .7f, .3f) }

    /** Where the game goes in from above: a frame with two flaps. [w], [d]: of the game. */
    fun slotUp(w: Float, d: Float, y: Float, z: Float, rim: Look = trim, flaps: Look = INSIDE) {
        add(rim, Shapes.ring(plan(w + 9, d + 8, 3f, 0f, z), 5f, Axis.UP, y - 3f, y + .8f)); slabUp(HOLE, w + 9, d + 8, y - 2f, y + .1f, 2f, 0f, z, 0f, 0f)
        for (k in listOf(-1, 1)) slabUp(flaps, w + 7, d / 2 + 2.6f, y - 1f, y + .5f, 1f, 0f, z + k * (d / 4 + 2f), 0f, .3f) }

    fun pieces(): List<Piece> = heaps.entries.flatMapIndexed { i, (l, h) -> listOf(h.still to false, h.moving to true).mapNotNull { (m, moves) ->
        if (m.isEmpty()) null else Piece("${if (moves) "MOVING" else "PART"}$i${if (i == 0 || h.big) ":BODY" else ""}", CaseMesh.merge(m), l, moves, i == 0 || h.big) } }
}

/** Draws each console with a [Model]. The numbers that say where a game goes come from [ConsoleMesh]. */
internal object ConsoleModels {
    fun make(s: ConsoleSpec): Model = Model(s).apply {
        when (s.look) {
            "nes" -> flapDeck(s); "snes" -> purpleDeck(s); "n64" -> fourPort(s); "genesis" -> discDeck(s, false); "segacd" -> discDeck(s, true); "mastersystem" -> redLine(s)
            "atari2600" -> woodDeck(s); "pce" -> smallWhite(s); "pcecd" -> smallWhiteDisc(s)
            "gb" -> brick(s); "gbc" -> colourBrick(s); "gba" -> wideIndigo(s); "gamegear" -> wideBlack(s); "ngpc" -> clickStick(s); "psvita" -> glassOval(s); "psp" -> silverOval(s); "switch" -> twoGrips(s)
            "nds", "3ds" -> folding(s); "psx" -> greyDisc(s); "dreamcast" -> whiteDisc(s); "saturn" -> darkDisc(s); "gc" -> cube(s)
            "ps2" -> tower(s); "wii" -> slimStand(s); "wiiu" -> longGloss(s); "arcade" -> cabinet(s); "dos" -> desktop(s); else -> plain(s)
        }
    }

    // ----- cartridge consoles -----

    private fun Model.flapDeck(s: ConsoleSpec) { val w = s.w; val h = s.h; val d = s.d; val f = d / 2; val dark = trim; val red = rgb(0xB23A32, .4f, .2f)
        feet(w - 50, d - 50)
        slabUp(dark, w - 10, d - 10, 2f, h * .46f, 3f, high = 0f, big = true)
        slabUp(INSIDE, w - 14, d - 14, h * .45f, h * .5f, 3f, low = 0f, high = 0f)
        // The upper half leans a little over the lower one
        across(body, Outline.of(-f, h * .48f, 2f, f - 5, h * .48f, 2f, f, h * .56f, 2f, f - 1, h, 4f, -f, h, 4f), -w / 2, w / 2, 2.5f, big = true)
        val y = h * .62f; val x = 34f
        tile(HOLE, 144f, 31f, x, y, f, .3f, 2f, 0f); frame(low, 144f, 31f, x, y, f, 3f, 1.6f, 2f); tile(INSIDE, 128f, 3f, x, y - 12f, f, 1.6f, 1f)
        across(low, Outline.of(f - 24, h - 1f, .5f, f + 1.5f, h - 1f, .5f, f + 1.5f, h + 1.2f, 1f, f - 24, h + 1.2f, 1f), x - 72, x + 72, 1f)     // the flap, open and lying on top
        tile(dark, 44f, h * .4f, -w * .36f, h * .75f, f - 1, 1.2f, 1.5f); for (i in 0..3) tile(red, 38f, 1.6f, -w * .36f, h * .66f + i * 4f, f, .6f, .4f)
        for ((i, bx) in listOf(-104f, -78f).withIndex()) { tile(low, 20f, 11f, bx, h * .22f, f - 6, 1.4f, 1.5f); tile(if (i == 0) red else body, 16f, 7.5f, bx, h * .22f, f - 5, 3f, 1.5f) }
        disc(RED, 1.8f, -118f, h * .22f, f - 5, 1.2f, .4f)
        for (px in listOf(46f, 88f)) socket(26f, 17f, px, h * .23f, f - 5f, 4, body, 3f, rows = 2)
        slitsUp(9, 4f, 58f, 8f, 78f, h, -44f); slitsUp(1, w * .96f, 1.2f, 1f, 0f, h, 20f, l = low)
    }

    private fun Model.purpleDeck(s: ConsoleSpec) { val w = s.w; val h = s.h; val d = s.d; val f = d / 2; val lilac = rgb(0x6E63A8, .4f, .25f); val mid = rgb(0x8E8C98, .45f, .1f)
        feet(w - 50, d - 60)
        slabUp(low, w - 6, d - 6, 2f, h * .5f, 14f, high = 0f, big = true); slabUp(INSIDE, w - 10, d - 10, h * .49f, h * .54f, 13f, low = 0f, high = 0f)
        slabUp(body, w, d, h * .53f, h * .93f, 16f, high = 5f, big = true)
        // Two shoulders and a raised middle that the game stands in
        for (k in listOf(-1, 1)) slabUp(body, 34f, d - 34, h * .9f, h, 9f, k * (w / 2 - 22), 4f, 0f, 3.5f)
        slabUp(body, w - 84, d * .66f, h * .9f, h + 2.8f, 10f, 0f, -16f, 0f, 3f, big = true); slotUp(130f, 20f, h + 3.5f, -14f, mid)
        for (k in listOf(-1, 1)) { slabUp(mid, 26f, 50f, h * .9f, h * .935f, 6f, k * 40f, 84f, 0f, .4f); slabUp(lilac, 18f, 26f, h * .92f, h * 1.02f, 4f, k * 40f, if (k < 0) 78f else 90f, 0f, 2f); slitsUp(3, 14f, 1.2f, 4f, k * 40f, h * 1.02f, if (k < 0) 78f else 90f, true, rgb(0x4F4680)) }
        slabUp(mid, 34f, 18f, h * .9f, h * .96f, 5f, 0f, 92f, 0f, 1.6f)
        tile(mid, w - 44, h * .32f, 0f, h * .29f, f - 3.6f, 1.6f, 5f, .8f)
        for (k in listOf(-1, 1)) { tile(low, 54f, 17f, k * 42f, h * .29f, f - 2f, .8f, 8f); tile(HOLE, 48f, 11f, k * 42f, h * .29f, f - 1.2f, .25f, 5f, 0f)
            for (i in 0..6) disc(GOLD, 1.3f, k * 42f + (i - 3) * 5.6f + if (i > 3) 3f else -1f, h * .29f, f - 1.1f, 1.2f, 0f, 8) }
        disc(RED, 1.8f, 0f, h * .29f, f - 2f, 1.4f, .4f); slitsUp(7, 4f, 34f, 9f, 0f, h * .935f, -98f)
    }

    private fun Model.fourPort(s: ConsoleSpec) { val w = s.w; val h = s.h; val d = s.d; val f = d / 2; val mid = rgb(0x55575E, .5f, .1f)
        // A long curve from the top down to the front, twice: the body, and higher at the two sides
        val lean = .42f
        across(body, Outline.of(-f, 5f, 4f, f - 8, 5f, 6f, f - 6, h * .42f, 14f, f - 44, h * .86f, 40f, -f, h * .86f, 8f), -w / 2 + 14, w / 2 - 14, 3f, big = true)
        for (k in listOf(-1, 1)) { val x = k * (w / 2 - 25)
            across(body, Outline.of(-f + 8, 0f, 5f, f, 0f, 8f, f + 1, h * .36f, 20f, f - 48, h + 1, 50f, -f + 8, h + 1, 16f), x - 25, x + 25, 9f, big = true) }
        across(low, Outline.of(-f + 14, 1f, 2f, f - 22, 1f, 2f, f - 22, 9f, 1f, -f + 14, 9f, 1f), -w / 2 + 44, w / 2 - 44, 1f)
        // The ports sit in the slope
        for (i in 0..3) { val x = (i - 1.5f) * 42f; on(x, h * .29f, f - 6.4f) { disc(low, 17f, 0f, 0f, 0f, 1.6f, .8f); jack(10.5f, 0f, 0f, 1.6f, mid) } }
        val top = h * .86f; slabUp(mid, 142f, 62f, top - 2, top + 5, 12f, 0f, -18f, 0f, 3f, big = true); slotUp(116f, 19f, h - 2.6f, -s.d * .08f, low)
        slabUp(low, 92f, 26f, top - 2, top + 1.2f, 5f, 0f, 30f, 0f, .8f); slitsUp(3, 30f, 1.2f, 4f, 0f, top + 1.2f, 30f, true)
        for (k in listOf(-1, 1)) { slabUp(mid, 24f, 34f, h - 2, h + 1.8f, 7f, k * (w / 2 - 25), 14f, 0f, .8f); slabUp(if (k < 0) RED_KEY else rgb(0x8A8D95, .4f, .2f), 14f, 17f, h, h + 6f, 4f, k * (w / 2 - 25), if (k < 0) 9f else 18f, 0f, 2f) }
        on(0f, h * .6f, f - 24.5f, .84f) { tile(low, 22f, 11f, 0f, 0f, 0f, .8f, 5f); tile(RED, 9f, 2.4f, 0f, 0f, .8f, .8f, 1.1f, .3f) }
        slitsUp(6, 3f, 24f, 8f, -52f, top, -76f); slitsUp(6, 3f, 24f, 8f, 52f, top, -76f)
    }

    private fun Model.discDeck(s: ConsoleSpec, cd: Boolean) { val w = s.w; val h = s.h; val d = s.d; val f = d / 2; val mid = rgb(0x35363C, .5f, .1f); val gloss = rgb(0x101114, .18f, .8f); val base = if (cd) h * .5f else 0f
        feet(w - 60, d - 60)
        if (cd) {      // the drive below, the console on it
            slabUp(mid, w, d, 2f, base - 2, 5f, high = 2f, big = true); slabUp(HOLE, w - 8, d - 8, base - 3, base + 1, 5f, 0f, 0f, 0f, 0f)
            val ty = ConsoleMesh.trayY(s); tile(HOLE, 142f, 17f, 0f, ty - 1.5f, f, .2f, 1.5f, 0f); frame(body, 142f, 17f, 0f, ty - 1.5f, f, 1.4f, 1f, 1.5f)
            moving { tile(rgb(0x2C2D33, .3f, .4f), 136f, 13f, 0f, ty - 1.5f, f + .6f, 1.6f, 1.2f, .6f); drawer(s, rgb(0x3A3C43, .45f, .15f)) }
            for ((i, c) in listOf(GREEN, RED).withIndex()) tile(c, 7f, 2.6f, -w * .43f + i * 11, base * .5f, f + .5f, .7f, 1f, .2f)
            for (i in 0..2) tile(rgb(0x5C5E66), 11f, 5f, w * .36f + i * 14 - 6, base * .5f, f + .4f, 1.8f, 1.5f)
        }
        val b = if (cd) base + 1 else 2f
        across(body, Outline.of(-f, b, 3f, f - 1, b, 3f, f, b + (h - b) * .45f, 5f, f - 20, h, 18f, -f, h, 6f), -w / 2, w / 2, 4f, big = true)
        val x = if (cd) 0f else -w * .02f
        up(mid, Outline.circle(92f, 44).at(x, 6f), h - 2, h + 1.2f, 0f, 1f); hoopUp(gloss, 74f, 13f, x, h + 1.2f, -6f, 2.2f); up(body, Outline.circle(72f, 40).at(x, 6f), h, h + 3.4f, 0f, 1.2f)
        slotUp(108f, 17f, h + 4f, -d * .08f, mid)
        if (!cd) { slabUp(mid, 24f, 96f, h - 1, h + .6f, 5f, -w * .43f + 2, 10f, 0f, .4f); slabUp(HOLE, 4f, 60f, h, h + .8f, 1.8f, -w * .43f + 2, 0f, 0f, 0f); slabUp(rgb(0x8B8E96, .3f, .4f), 13f, 9f, h, h + 5f, 2f, -w * .43f + 2, 12f, 0f, 1.5f)
            slabUp(rgb(0xD9DBDF, .4f, .2f), 11f, 24f, h - 1, h + 4f, 3f, w * .37f, 8f, 0f, 1.5f); slabUp(BLUE_KEY, 17f, 12f, h - 1, h + 3.4f, 4f, w * .37f, 38f, 0f, 1.4f)
            tile(HOLE, 7f, 7f, w * .4f, h * .32f, f - .6f, .3f, 3.4f, 0f); hoop(mid, 3.6f, 1.6f, w * .4f, h * .32f, f - .6f, 1.4f) }
        on(0f, (h - 4), f - 14.5f, .95f) { tile(rgb(0xC03A34, .35f, .3f), if (cd) 44f else 60f, 2f, -w * .2f, 0f, 0f, .7f, .8f); tile(RED, 6f, 2.6f, w * .34f, 0f, 0f, 1f, 1f, .3f) }
        val py = if (cd) b + (h - b) * .34f else h * .3f
        for (px in listOf(-.34f, -.19f)) { tile(mid, 37f, 17f, w * px, py, f - 1.2f, 1.4f, 5f); socket(27f, 9.5f, w * px, py, f + .2f, 5, STEEL, 4.5f, rows = 2) }
        for (i in 0..4) for (k in listOf(-1, 1)) on(k * (w * .33f), h + .1f, -76f) { slitsUp(1, 3f, 34f, 1f, (i - 2) * 9f, 0f, 0f) }
    }

    private fun Model.redLine(s: ConsoleSpec) { val w = s.w; val h = s.h; val d = s.d; val f = d / 2; val red = rgb(0xD23B32, .4f, .25f); val mid = rgb(0x34353B, .5f, .1f)
        feet(w - 70, d - 50)
        across(low, Outline.of(-f, 2f, 2f, f - 7, 2f, 2f, f - 3, h * .4f, 3f, -f, h * .4f, 1f), -w / 2 + 3, w / 2 - 3, 1.5f, big = true); slabUp(red, w - 5, d - 5, h * .395f, h * .44f, 3f, low = 0f, high = 0f)
        across(body, Outline.of(-f, h * .435f, 1f, f, h * .435f, 2f, f - 1, h * .58f, 6f, f - 60, h * .93f, 30f, -f, h * .93f, 5f), -w / 2, w / 2, 3f, big = true)
        slabUp(mid, 176f, 74f, h * .9f, h - 1f, 6f, 0f, -s.d * .08f - 4, 0f, 2.4f, big = true); slotUp(108f, 16f, h, -s.d * .08f, low)
        // Thin red lines over the slope
        on(-w * .29f, h * .775f, f - 29f, 1.03f) { for (i in 0..5) tile(red, 90f - i * 9, 1.5f, i * -4.5f, 14f - i * 5.4f, 0f, .4f, .5f, 0f) }
        on(w * .3f, h * .775f, f - 29f, 1.03f) { for (k in 0..1) { tile(mid, 25f, 17f, k * 32f - 16, 0f, 0f, .8f, 3f); tile(if (k == 0) rgb(0xE3E4E6) else red, 18f, 10f, k * 32f - 16, 0f, .6f, 3f, 2.5f, 1f) } }
        tile(GLASS, 58f, 8f, w * .12f, h * .22f, f - 6.4f, 1.2f, 1.5f); for (i in 0..2) tile(if (i == 0) RED else mid, 8f, 2.4f, w * .12f + (i - 1) * 16, h * .22f, f - 5.2f, .6f, .8f, .2f)
        for (px in listOf(-.38f, -.26f)) { tile(mid, 35f, 15f, w * px, h * .22f, f - 6.6f, 1.6f, 4f); socket(26f, 9f, w * px, h * .22f, f - 5f, 5, STEEL, 4f, rows = 2) }
        tile(HOLE, 74f, 4.4f, w * .34f, h * .22f, f - 6.2f, .5f, 1f, 0f); frame(mid, 74f, 4.4f, w * .34f, h * .22f, f - 6.2f, 1.6f, 1.6f, 1f)
        slitsUp(12, 3.4f, 40f, 8f, -w * .33f, h * .93f, -48f); slitsUp(12, 3.4f, 40f, 8f, w * .33f, h * .93f, -48f)
    }

    private fun Model.woodDeck(s: ConsoleSpec) { val w = s.w; val h = s.h; val d = s.d; val f = d / 2; val wood = rgb(0x74482B, .5f, .3f); val dark = rgb(0x54331C, .55f, .2f)
        feet(w - 70, d - 60)
        across(body, Outline.of(-f + 2, 2f, 3f, f - 6, 2f, 3f, f - 18, h * .56f, 5f, f - 92, h * .64f, 4f, f - 104, h * .97f, 7f, -f + 2, h * .97f, 7f), -w / 2, w / 2, 2.5f, big = true)
        // The wooden front, a little tilted, with its grain
        on(0f, h * .3f, f - 9.6f, .2f) { out(wood, Outline.rect(w - 14, h * .5f, 2.5f), -2f, 4f, 0f, 1.4f, big = true)
            for ((i, g) in listOf(-.34f, -.2f, -.05f, .1f, .22f, .36f).withIndex()) tile(dark, (w - 24) * (1 - (i % 3) * .12f), .9f, (i % 3 - 1) * 14f, h * .5f * g, 4f, .12f, .4f, 0f) }
        // Ribs over the flat part
        val slope = .127f; on(0f, h * .6f, f - 55f, Q - slope) { for (i in 0..14) out(if (i % 2 == 0) low else body, Outline.rect(w * .93f, 2.4f, .8f).at(0f, (i - 7) * 4.3f), -1f, 1.6f, 0f, .6f) }
        // The panel with six levers in front of the slot
        val y = h * .97f; slabUp(rgb(0x37322E, .5f, .1f), w * .94f, 78f, y - 1, y + .8f, 5f, 0f, -s.d * .17f - 6, 0f, .5f); slotUp(81f, 20f, h * .98f, -s.d * .17f, low)
        for (x in listOf(-.4f, -.3f, -.2f, .2f, .3f, .4f)) { val z = -s.d * .17f + 8; hoopUp(STEEL, 4.4f, 2f, w * x, y + .8f, z, 1f); on(w * x, y, z, .35f) { post(STEEL, 2f, 0f, 11f, 0f, 0f, 1f); ball(STEEL, 2.8f, 0f, 11f, 0f) } }
        for (x in listOf(-.4f, -.3f, -.2f, .2f, .3f, .4f)) slitsUp(1, 22f, 1.2f, 1f, w * x, y + .8f, -s.d * .17f + 23, l = rgb(0xD9853B)); disc(RED, 1.6f, w * .45f, h * .5f, f - 13f, 1.6f, .4f)
    }

    private fun Model.smallWhite(s: ConsoleSpec) { val w = s.w; val h = s.h; val d = s.d; val f = d / 2; val red = rgb(0xD2452F, .4f, .2f); val y = h * .6f
        feet(w - 50, d - 45)
        slabUp(low, w - 5, d - 5, 2f, h * .3f, 5f, high = 0f, big = true); slabUp(INSIDE, w - 8, d - 8, h * .29f, h * .34f, 5f, low = 0f, high = 0f); slabUp(body, w, d, h * .33f, h, 6f, high = 3f, big = true)
        tile(low, w * .5f, 19f, 0f, y, f, .8f, 3f); tile(HOLE, 60f, 5.6f, 0f, y, f + .8f, .2f, 1f, 0f); frame(trim, 60f, 5.6f, 0f, y, f + .8f, 1.6f, 1.2f, 1f)
        jack(8f, -w * .37f, y, f, trim, flat = false); disc(GREEN, 1.7f, w * .43f, y, f, 1.2f, .4f); tile(red, w * .1f, 2.4f, w * .34f, y, f, .5f, .8f); tile(red, w * .97f, 1.6f, 0f, h * .4f, f, .3f, .4f)
        slabUp(low, w * .62f, d * .56f, h - 1, h + .7f, 5f, w * .02f, -16f, 0f, .5f); for (i in 0..6) slabUp(body, w * .54f, 4.4f, h, h + 1.8f, 1.6f, w * .02f, -42f + i * 9, 0f, .8f)
        slabUp(trim, 26f, 14f, h - 1, h + .8f, 3f, -w * .37f, 36f, 0f, .5f); slabUp(rgb(0xF4F2EC), 13f, 10f, h, h + 5f, 2.5f, -w * .37f - 5, 36f, 0f, 1.6f)
    }

    private fun Model.smallWhiteDisc(s: ConsoleSpec) { val w = s.w; val h = s.h; val d = s.d; val f = d / 2; val seam = ConsoleMesh.seam(s); val red = rgb(0xD2452F, .4f, .2f)
        feet(w - 50, d - 45); slabUp(low, w - 5, d - 5, 2f, h * .24f, 5f, high = 0f, big = true); slabUp(body, w, d, h * .26f, seam, 7f, high = 3f, big = true); slabUp(INSIDE, w - 8, d - 8, h * .23f, h * .27f, 5f, low = 0f, high = 0f)
        well(s); lidPlate(s, rgb(0xDAD7CF, .3f, .3f)); jack(8f, -w * .38f, h * .5f, f, trim, flat = false); tile(red, w * .97f, 1.6f, 0f, h * .32f, f, .3f, .4f)
        tile(GLASS, 56f, 9f, w * .1f, h * .54f, f, .8f, 2f); for (i in 0..2) tile(if (i == 0) GREEN else trim, 9f, 2f, w * .1f + (i - 1) * 15, h * .54f, f + .8f, .5f, .7f, .2f)
        for (k in 0..2) slabUp(if (k == 0) red else trim, 13f, 9f, seam - 1, seam + 2.6f, 2.5f, w * .36f, -20f + k * 18, 0f, 1f)
    }

    // ----- disc consoles -----

    /** What is under a lid: the round hollow with its spindle and lens. */
    private fun Model.well(s: ConsoleSpec) { val r = ConsoleMesh.lidSize(s) / 2; val y = ConsoleMesh.seam(s); val z = ConsoleMesh.lidZ(s)
        post(INSIDE, r * .95f, y - 1, y + .4f, 0f, z, 0f); hoopUp(low, r * .9f, r * .05f, 0f, y + .3f, z, .8f); hoopUp(rgb(0x3A3C42), 13f, 5f, 0f, y + .3f, z, .5f); post(STEEL, 8f, y, y + 3.2f, 0f, z, 1.6f); hoopUp(rgb(0x3A3C42), 3.4f, 1.6f, 0f, y + 3f, z, .8f)
        slabUp(rgb(0x2C2E34), 13f, r * .46f, y, y + .7f, 3f, r * .5f, z, 0f, .2f); post(rgb(0x6A4BC0, .1f, .9f), 3f, y, y + 1.2f, r * .5f, z, .5f) }

    /** The lid itself, a round or square plate with an inner step. */
    private fun Model.lidPlate(s: ConsoleSpec, inner: Look, square: Boolean = true) = moving { val a = ConsoleMesh.lidSize(s); val t = s.h - ConsoleMesh.seam(s); val y = ConsoleMesh.seam(s); val z = ConsoleMesh.lidZ(s)
        // Underneath: a hollow and the clamp that holds the disc
        up(low, Outline.circle(a * .42f, 40).at(0f, -z), y - .4f, y + 1, .3f, 0f); up(HOLE, Outline.circle(16f).at(0f, -z), y - .7f, y, .2f, 0f); up(STEEL, Outline.circle(11f).at(0f, -z), y - 1.1f, y, .3f, 0f)
        if (square) { slabUp(body, a, a, y, y + t * .86f, 16f, 0f, z, .6f, 2.4f, big = true); slabUp(inner, a * .84f, a * .84f, y + t * .8f, y + t, 14f, 0f, z, 0f, 1f) }
        else { up(body, Outline.circle(a / 2, 44).at(0f, -z), y, y + t * .84f, .6f, 2.4f, big = true); up(inner, Outline.circle(a * .43f, 40).at(0f, -z), y + t * .8f, y + t, 0f, 1.2f) } }

    private fun Model.greyDisc(s: ConsoleSpec) { val w = s.w; val h = s.h; val d = s.d; val f = d / 2; val seam = ConsoleMesh.seam(s); val lz = ConsoleMesh.lidZ(s); val mid = rgb(0x8F8D8C, .5f, .08f)
        feet(w - 60, d - 50); slabUp(low, w - 6, d - 6, 2f, h * .3f, 4f, high = 0f, big = true); slabUp(INSIDE, w - 9, d - 9, h * .29f, h * .33f, 4f, low = 0f, high = 0f); slabUp(body, w, d, h * .32f, seam, 5f, high = 2.5f, big = true)
        hoopUp(low, 69f, 3f, 0f, seam, lz, 1.4f); well(s); lidPlate(s, rgb(0xC9C7C2, .36f, .25f), false); moving { hoopUp(low, 30f, 1f, 0f, h, lz, .3f) }
        // Two round keys, one bigger than the other, each in its hollow
        for ((k, r) in listOf(-1 to 14f, 1 to 14f)) { hoopUp(mid, r + 1, 3f, k * w * .385f, seam, f - 34, 1f); post(rgb(0xA9A7A3), r, seam - 1, seam + 4.4f, k * w * .385f, f - 34, 1.8f) }
        disc(GREEN, 1.8f, -w * .385f, h * .6f, f, 1.2f, .4f)
        for (k in listOf(-1, 1)) { val x = k * 38f; tile(mid, 68f, h * .42f, x, h * .47f, f, 1f, 3f); tile(HOLE, 52f, 5f, x, h * .58f, f + 1, .3f, 1f, 0f); frame(low, 52f, 5f, x, h * .58f, f + 1, 1.2f, 1f, 1f); socket(48f, 9f, x, h * .39f, f + 1, 9, low, 3f) }
        slitsUp(10, 3f, 46f, 7f, -w * .37f, seam, -46f); slitsUp(10, 3f, 46f, 7f, w * .37f, seam, -46f); slits(9, 3f, 12f, 6f, w * .4f, h * .52f, f)
    }

    private fun Model.whiteDisc(s: ConsoleSpec) { val w = s.w; val h = s.h; val d = s.d; val f = d / 2; val seam = ConsoleMesh.seam(s); val lz = ConsoleMesh.lidZ(s); val grey = rgb(0xB4B6BA, .4f, .2f)
        feet(w - 50, d - 50); slabUp(low, w - 8, d - 8, 2f, h * .2f, 14f, high = 0f, big = true); slabUp(grey, w - 3, d - 3, h * .18f, h * .24f, 16f, low = 0f, high = 0f); slabUp(body, w, d, h * .23f, seam, 18f, low = 1.5f, high = 6f, big = true)
        hoopUp(grey, 69f, 2f, 0f, seam, lz, 1f); well(s); lidPlate(s, rgb(0xF6F5F2, .25f, .5f), false); moving { hoopUp(grey, 40f, 1.4f, 0f, h, lz, .35f) }
        up(AMBER, Outline.of(-6f, -4f, 1.5f, 6f, -4f, 1.5f, 0f, 6f, 1.5f).at(0f, -(f - 13)), seam - 1, seam + .9f, 0f, .4f)
        slabUp(grey, 26f, 13f, seam - 1, seam + 2.6f, 6f, -w * .34f, f - 17, 0f, 1.2f); post(grey, 7.5f, seam - 1, seam + 2.6f, w * .35f, f - 17, 1.2f)
        tile(grey, w - 26, h * .34f, 0f, h * .46f, f - .2f, .8f, 9f)
        for (i in 0..3) { val x = (i - 1.5f) * 40f; out(HOLE, Outline.of(-14f, -7f, 2f, 14f, -7f, 2f, 14f, 3f, 4f, 9f, 7f, 3f, -9f, 7f, 3f, -14f, 3f, 4f).at(x, h * .46f), f, f + 1f, 0f, 0f)
            add(body, Shapes.ring(Outline.of(-14f, -7f, 2f, 14f, -7f, 2f, 14f, 3f, 4f, 9f, 7f, 3f, -9f, 7f, 3f, -14f, 3f, 4f).at(x, h * .46f), 2.2f, Axis.FRONT, f, f + 2.4f)); for (p in 0..4) disc(GOLD, 1f, x + (p - 2) * 4.6f, h * .46f - 1, f + 1, .8f, 0f, 6)
            for (p in 0..i) disc(low, 1f, x + (p - i / 2f) * 4, h * .46f - 11, f + .5f, .4f, 0f, 6) }
        for (k in listOf(-1, 1)) for (i in 0..5) on(k * w / 2f, h * .5f, -20f + i * 11f) { add(HOLE, Shapes.push(Outline.rect(4f, 26f, 1.8f), Axis.SIDE, Shapes.edge(-.4f, .2f, 0f, 0f))) }
    }

    private fun Model.darkDisc(s: ConsoleSpec) { val w = s.w; val h = s.h; val d = s.d; val f = d / 2; val seam = ConsoleMesh.seam(s); val lz = ConsoleMesh.lidZ(s); val mid = rgb(0x45474E, .45f, .15f); val key = rgb(0x7E86A6, .4f, .25f)
        feet(w - 60, d - 60); slabUp(low, w - 8, d - 8, 2f, h * .32f, 8f, high = 0f, big = true); slabUp(HOLE, w - 12, d - 12, h * .31f, h * .35f, 8f, low = 0f, high = 0f)
        across(body, Outline.of(-f, h * .34f, 2f, f - 4, h * .34f, 2f, f, h * .5f, 8f, f - 12, seam, 12f, -f, seam, 5f), -w / 2, w / 2, 6f, big = true)
        add(mid, Shapes.ring(plan(138f, 138f, 17f, 0f, lz), 4f, Axis.UP, seam - 1, seam + 1.6f)); well(s); lidPlate(s, mid); moving { slabUp(GLASS, 58f, 12f, h - 1, h + .4f, 5f, 0f, lz + 38, 0f, .3f) }
        slabUp(mid, 36f, 24f, seam - 1, seam + .8f, 8f, -w * .37f, f - 34, 0f, .5f); post(key, 9f, seam, seam + 4f, -w * .37f, f - 34, 1.6f); slabUp(mid, 36f, 24f, seam - 1, seam + .8f, 8f, w * .37f, f - 34, 0f, .5f); post(key, 7f, seam, seam + 3.4f, w * .37f - 7, f - 34, 1.4f); post(key, 5f, seam, seam + 3.4f, w * .37f + 9, f - 34, 1.4f)
        for ((i, c) in listOf(GREEN, RED).withIndex()) slabUp(c, 10f, 3f, seam - 1, seam + 1f, 1.2f, -w * .37f + (i - .5f) * 14, f - 58, 0f, .4f)
        for (k in listOf(-1, 1)) { tile(mid, 74f, h * .22f, k * 44f, h * .19f, f - 4.6f, 1.4f, 4f); socket(56f, 8f, k * 44f, h * .19f, f - 3.2f, 9, STEEL, 2f) }
        slitsUp(8, 3.4f, 70f, 7f, -w * .37f, seam, -44f); slitsUp(8, 3.4f, 70f, 7f, w * .37f, seam, -44f)
    }

    private fun Model.cube(s: ConsoleSpec) { val w = s.w; val h = s.h; val d = s.d; val f = d / 2; val seam = ConsoleMesh.seam(s); val lz = ConsoleMesh.lidZ(s); val grey = rgb(0x8F909C, .35f, .3f); val dark = trim
        feet(w - 36, d - 40); slabUp(low, w - 6, d - 6, 2f, 10f, 9f, high = 0f, big = true); slabUp(body, w, d, 9f, seam, 10f, low = 1f, high = 4f, big = true)
        // The handle at the back
        for (k in listOf(-1, 1)) across(dark, Outline.of(-f - 14, h * .3f, 5f, -f + 4, h * .3f, 2f, -f + 4, h * .52f, 2f, -f - 14, h * .74f, 6f), k * w * .33f - 5, k * w * .33f + 5, 1.5f); slab(this, dark, w * .72f, 17f, h * .6f, h * .72f, -f - 6f)
        hoopUp(dark, 53f, 3.4f, 0f, seam, lz, 1.8f); well(s); lidPlate(s, rgb(0x3E3A60, .3f, .4f), false)
        moving { hoopUp(grey, 27f, 4f, 0f, h - .4f, lz, 1.2f); up(rgb(0x26243A, .15f, .9f), Outline.circle(27f, 32).at(0f, -lz), h - 1, h + .4f, 0f, 0f) }
        for ((k, r) in listOf(-1 to 9f, 1 to 9f)) { hoopUp(dark, r + 1, 2f, k * w * .38f, seam, f - 18, 1f); post(grey, r, seam - 1, seam + 4f, k * w * .38f, f - 18, 1.6f) }
        slabUp(AMBER, 13f, 3.4f, seam - 1, seam + 1f, 1.5f, 0f, f - 9, 0f, .4f)
        tile(dark, w - 22, h * .34f, 0f, h * .54f, f - .2f, 1.2f, 13f, .8f); for (i in 0..3) jack(9.4f, (i - 1.5f) * 30.5f, h * .54f, f + 1, grey)
        for (k in listOf(-1, 1)) { tile(dark, 50f, 13f, k * 30f, h * .23f, f - .2f, 1f, 3f); tile(HOLE, 42f, 5f, k * 30f, h * .23f, f + .8f, .3f, 1f, 0f); frame(grey, 42f, 5f, k * 30f, h * .23f, f + .8f, 1.2f, 1f, 1f) }
        for (k in listOf(-1, 1)) for (i in 0..6) on(k * w / 2f, h * .42f, (i - 3) * 11f) { add(HOLE, Shapes.push(Outline.rect(4.4f, h * .4f, 2f), Axis.SIDE, Shapes.edge(-.4f, .2f, 0f, 0f))) }
    }
    private fun slab(m: Model, l: Look, w: Float, d: Float, y0: Float, y1: Float, z: Float) = m.slabUp(l, w, d, y0, y1, 6f, 0f, z, 2f, 2f)

    private fun Model.tower(s: ConsoleSpec) { val w = s.w; val h = s.h; val d = s.d; val f = d / 2; val ty = ConsoleMesh.trayY(s); val mid = rgb(0x26282F, .45f, .2f); val rib = rgb(0x30333B, .4f, .25f); val blue = rgb(0x3D6FD0, .3f, .4f)
        feet(w - 60, d - 50); slabUp(mid, w - 14, d - 12, 2f, h * .5f, 3f, high = 0f, big = true); slabUp(body, w, d, h * .49f, h, 3f, low = 1.5f, high = 2f, big = true)
        // Ribs all along the lower half
        for (i in 0..4) tile(rib, w - 20, 3f, 0f, 7f + i * 6.4f, f - 6, 2f, 1f, .7f); for (k in listOf(-1, 1)) for (i in 0..4) on(k * (w / 2 - 7f), 7f + i * 6.4f, 0f) { add(rib, Shapes.push(Outline.rect(d - 24, 3f, 1f), Axis.SIDE, Shapes.edge(if (k > 0) -1f else -1.6f, if (k > 0) 1.6f else 1f, .3f, .3f))) }
        tile(HOLE, 142f, 18f, 0f, ty - 1.5f, f, .2f, 1.5f, 0f)
        for (k in 0..1) { val x = -w * .41f + k * 35f; tile(INSIDE, 33f, 15f, x, h * .76f, f, .8f, 1.5f); tile(HOLE, 26f, 4f, x, h * .8f, f + .8f, .2f, .8f, 0f); frame(rib, 26f, 4f, x, h * .8f, f + .8f, 1f, .8f, .8f); socket(26f, 5.6f, x, h * .7f, f + .8f, 7, rib, 1.4f) }
        for ((i, c) in listOf(GREEN, BLUE).withIndex()) { tile(rib, 17f, 8f, w * .42f, h * (.86f - i * .19f), f, 2f, 1.5f); tile(c, 6f, 2f, w * .42f, h * (.86f - i * .19f), f + 2, .5f, .7f, .2f) }
        for (i in 0..1) usb(w * .33f, h * (.84f - i * .16f), f)
        for (i in 0..11) slabUp(mid, 3f, d * .86f, h - 1, h + 1.2f, 1.2f, w * .22f + i * 7f - 6, 0f, 0f, .5f); slabUp(blue, 3f, d * .86f, h - 1, h + 1.2f, 1.2f, w * .22f - 14, 0f, 0f, .5f)
        moving { tile(rgb(0x23252B, .3f, .4f), 136f, 13f, 0f, ty - 1.5f, f + 1.4f, 1.8f, 1.2f, .6f); tile(blue, 24f, 1.4f, 0f, ty - 5.5f, f + 3.1f, .3f, .5f, 0f); drawer(s, rgb(0x2B2D34, .45f, .15f)) }
    }

    /** A drawer that slides out, with a hollow for the disc. */
    fun Model.drawer(s: ConsoleSpec, l: Look) { val y = ConsoleMesh.trayY(s); val z = s.d / 2 - 64f; slabUp(l, 130f, 126f, y - 5, y - .6f, 3f, 0f, z, .4f, 0f, big = true); add(l, Shapes.ring(Outline.circle(61.5f, 44).at(0f, -z), 2.4f, Axis.UP, y - 1, y + .5f)); post(HOLE, 20f, y - 1, y - .4f, 0f, z, 0f); slabUp(HOLE, 24f, 40f, y - 1, y - .45f, 4f, 0f, z - 34, 0f, 0f) }

    private fun Model.slimStand(s: ConsoleSpec) { val w = s.w; val h = s.h; val d = s.d; val f = d / 2; val silver = rgb(0xA9AEB5, .3f, .4f); val grey = rgb(0xC9CCD0, .35f, .3f)
        slabUp(silver, w + 6, d * .74f, 0f, 9f, 5f, 0f, 0f, 1f, 3f, big = true)
        slabUp(body, w, d - 2, 7f, h, 3.5f, low = 2f, high = 2.5f, big = true); out(rgb(0xFAFAF8, .22f, .6f), Outline.rect(w - 5, h - 14, 3f).at(0f, 6 + h / 2 - 2), f - 4, f + .6f, 0f, .8f)
        // The slot, with light all round it
        tile(HOLE, 5.4f, 126f, 0f, h * .5f, f + .5f, .3f, 2.4f, 0f); frame(BLUE, 5.4f, 126f, 0f, h * .5f, f + .3f, 1.7f, .9f, 2.4f)
        disc(grey, 4.4f, -w * .32f, h * .88f, f + .5f, 1.6f); disc(GREEN, 1.4f, -w * .32f, h * .81f, f + .5f, .8f, .2f); disc(grey, 3.2f, -w * .32f, h * .36f, f + .5f, 1.4f); disc(grey, 4f, -w * .32f, h * .15f, f + .5f, 1.6f)
        tile(grey, 11f, 40f, w * .3f, h * .3f, f + .5f, .6f, 2f); tile(HOLE, 1.4f, 26f, w * .3f, h * .3f, f + 1.1f, .2f, .6f, 0f)
        for (k in listOf(-1, 1)) for (i in 0..7) on(k * w / 2f, 26f, -60f + i * 9f) { add(HOLE, Shapes.push(Outline.rect(4f, 18f, 1.8f), Axis.SIDE, Shapes.edge(-.4f, .2f, 0f, 0f))) }
        slitsUp(12, w * .5f, 3f, 8f, 0f, h, -50f, true)
    }

    private fun Model.longGloss(s: ConsoleSpec) { val w = s.w; val h = s.h; val d = s.d; val f = d / 2; val gloss = rgb(0x202227, .16f, .85f); val mid = rgb(0x34363D, .4f, .3f)
        feet(w - 40, d - 60); across(body, Outline.of(-f, 3f, 12f, f - 3, 3f, 16f, f - 3, h - 2, 18f, -f, h - 2, 12f), -w / 2, w / 2, 7f, big = true)
        slabUp(gloss, w - 14, d - 34, h - 3, h, 10f, 0f, -4f, 0f, 1.6f); tile(gloss, w - 18, h * .56f, 0f, h * .52f, f - 4.2f, 3.4f, 8f, 1.6f)
        tile(HOLE, 128f, 5.4f, 0f, h * .6f, f - .9f, .5f, 2.2f, 0f); frame(mid, 128f, 5.4f, 0f, h * .6f, f - .9f, 1.3f, 1.3f, 2.2f)
        disc(mid, 5f, -w * .4f, h * .42f, f - .8f, 1.4f); tile(BLUE, 4f, 1.6f, -w * .4f, h * .27f, f - .8f, .6f, .6f, .2f); disc(mid, 3f, -w * .32f, h * .42f, f - .8f, 1.2f); disc(mid, 3f, w * .4f, h * .42f, f - .8f, 1.2f)
        tile(mid, 52f, 9f, w * .16f, h * .36f, f - .8f, .6f, 3f); for (i in 0..1) usb(w * .16f - 12 + i * 24, h * .36f, f - .2f, 12f, 4.6f)
        for (k in listOf(-1, 1)) for (i in 0..9) on(k * w / 2f, h * .5f, -86f + i * 9f) { add(HOLE, Shapes.push(Outline.rect(4f, 18f, 1.8f), Axis.SIDE, Shapes.edge(-.4f, .2f, 0f, 0f))) }
    }

    // ----- handhelds -----

    /** Front and back shells with a seam between them; returns how far forward its front is. */
    private fun Model.shells(s: ConsoleSpec, o: Outline, back: Look = low, edge: Float = 5f): Float { val door = if (s.way == Way.UMD) ConsoleMesh.DOOR else 0f; val d = s.d - door; val z = door / 2; val f = z + d / 2
        val e = minOf(edge, d * .3f, o.tight * .9f)
        out(back, o, z - d / 2, z - .5f, e, 0f, true); out(INSIDE, o.grown(-.9f), z - 1f, z + 1f, 0f, 0f); out(body, o, z + .5f, f, 0f, e, true); return f }

    private fun Model.display(w: Float, h: Float, x: Float, y: Float, z: Float, l: Look = GLASS, r: Float = 1.5f) { tile(l, w, h, x, y, z, .5f, r, .2f); screen = ScreenAt(x - w / 2 + 1, x + w / 2 - 1, y - h / 2 + 1, y + h / 2 - 1, z + .7f) }
    private val PEA = rgb(0x7E8B3A, .3f, .35f)

    private fun Model.brick(s: ConsoleSpec) { val w = s.w; val h = s.h; val plum = rgb(0xA8325E, .35f, .3f); val dark = rgb(0x2B2C38, .5f, .1f)
        val f = shells(s, Outline.of(-w / 2, 0f, 6f, w / 2, 0f, 30f, w / 2, h, 6f, -w / 2, h, 6f), rgb(0xB3B1AA, .5f, .08f))
        out(trim, Outline.of(-39f, h * .515f, 5f, 39f, h * .515f, 17f, 39f, h * .91f, 5f, -39f, h * .91f, 5f), f - 1, f + 1f, 0f, .5f)
        display(48f, 43f, 0f, h * .715f, f + 1, PEA); frame(dark, 48f, 43f, 0f, h * .715f, f + 1, 1.4f, .6f, 1.5f); for (k in listOf(-1, 1)) { tile(if (k < 0) plum else BLUE_KEY, 24f, 1f, k * 25f, h * .888f, f + 1, .2f, .3f, 0f) }; disc(RED, 1.6f, -32.5f, h * .76f, f + 1, .8f, .3f)
        tile(low, w - 4, 1f, 0f, h * .945f, f, .2f, .4f, 0f); for (k in listOf(-1, 1)) tile(low, 1f, h * .05f, k * 36f, h * .972f, f, .2f, .4f, 0f)
        disc(low, 15f, -24f, h * .33f, f, .4f); cross(dark, 25f, -24f, h * .33f, f)
        on(24f, h * .335f, 0f, 0f, .42f) { tile(low, 42f, 17f, 0f, 0f, f, .5f, 8.4f); for (k in listOf(-1, 1)) disc(plum, 6.4f, k * 9.6f, 0f, f + .3f, 3.2f, 1.2f) }
        for (i in 0..1) on(-10f + i * 17, h * .15f, 0f, 0f, .42f) { tile(low, 14.5f, 6f, 0f, 0f, f, .4f, 2.9f); tile(rgb(0x77767F, .55f, .05f), 11.5f, 3.4f, 0f, 0f, f + .3f, 1.8f, 1.6f, .7f) }
        slits(6, 2.2f, 19f, 4.8f, 25f, h * .115f, f, -.5f)
        for (k in listOf(-1, 1)) on(k * (w / 2 - 1.4f), h * .62f, 0f) { add(dark, Shapes.push(Outline.circle(8f, 20), Axis.SIDE, Shapes.edge(-2f, 2f, .5f, .5f))) }; top(s)
    }
    /** The mouth of a handheld's slot, at its top. */
    private fun Model.top(s: ConsoleSpec) { val m = Consoles.media(s.look, "bin"); slabUp(HOLE, m.w + 5, m.d + 3, s.h - 1, s.h + .12f, 1f, 0f, ConsoleMesh.topZ(s), 0f, 0f) }

    private fun Model.colourBrick(s: ConsoleSpec) { val w = s.w; val h = s.h; val dark = rgb(0x22242C, .5f, .1f)
        val f = shells(s, Outline.of(-w / 2 + 2, 0f, 16f, 0f, -.1f, 60f, w / 2 - 2, 0f, 16f, w / 2, h * .5f, 80f, w / 2 - 1, h, 9f, -w / 2 + 1, h, 9f, -w / 2, h * .5f, 80f), edge = 6f)
        out(rgb(0x1A1C22, .2f, .7f), Outline.of(-34f, h * .5f, 10f, 0f, h * .475f, 60f, 34f, h * .5f, 10f, 34f, h * .93f, 7f, -34f, h * .93f, 7f), f - 1, f + 1.2f, 0f, .7f)
        display(44f, 40f, 0f, h * .735f, f + 1.2f, rgb(0x3E4A44, .2f, .6f)); disc(RED, 1.5f, -28.5f, h * .78f, f + 1.2f, .7f, .3f)
        for ((i, c) in listOf(RED_KEY, BLUE_KEY, GREEN_KEY, YELLOW_KEY, rgb(0x8A4FB0, .35f, .3f)).withIndex()) disc(c, 1.7f, (i - 2) * 5.4f, h * .525f, f + 1.2f, .5f, .2f, 10)
        disc(low, 13.5f, -20f, h * .31f, f, .4f); cross(dark, 22f, -20f, h * .31f, f)
        for ((x, y) in listOf(11.5f to .275f, 26.5f to .345f)) { hoop(low, 6.6f, 1.2f, x, h * y, f, .6f); disc(dark, 6.2f, x, h * y, f, 3f, 1.2f) }
        for (i in 0..1) { tile(dark, 9.5f, 3.4f, -8f + i * 15, h * .13f, f, 1.8f, 1.6f, .7f) }
        holes(4, 4, 3.4f, 25f, h * .13f, f, 1f); tile(low, 4f, 13f, w / 2 - 2.5f, h * .87f, 0f, 1f, 1f); top(s)
    }

    private fun Model.wideIndigo(s: ConsoleSpec) { val w = s.w; val h = s.h; val pale = rgb(0xB9B7CE, .35f, .3f); val dark = rgb(0x1B1C24, .2f, .7f)
        val f = shells(s, Outline.of(-w / 2 + 12, -2.7f, 18f, -w * .2f, 3.4f, 30f, w * .2f, 3.4f, 30f, w / 2 - 12, -2.7f, 18f, w / 2, h * .42f, 34f, w / 2 - 6, h * .93f, 14f, w * .3f, h, 26f, -w * .3f, h, 26f, -w / 2 + 6, h * .93f, 14f, -w / 2, h * .42f, 34f), edge = 7f)
        out(dark, Outline.of(-39f, 15f, 8f, 39f, 15f, 8f, 41f, h - 11, 8f, -41f, h - 11, 8f), f - 1, f + 1.2f, 0f, .7f); display(62f, 42f, 0f, h * .55f, f + 1.2f, rgb(0x2C3338, .2f, .6f)); disc(GREEN, 1.4f, 36f, h * .72f, f + 1.2f, .6f, .2f)
        disc(low, 12.5f, -w * .385f, h * .57f, f, .4f); cross(pale, 20f, -w * .385f, h * .57f, f, 3f)
        on(w * .362f, h * .57f, 0f, 0f, .4f) { tile(low, 28f, 14f, 0f, 0f, f, .4f, 7f); for (k in listOf(-1, 1)) disc(pale, 5.2f, k * 6.6f, 0f, f + .3f, 2.8f, 1.1f) }
        for (i in 0..1) tile(pale, 7f, 3f, -w * .345f, h * (.33f - i * .09f), f, 1.6f, 1.4f, .6f); for (i in 0..3) on(w * .37f + i * 3.6f - 4, h * .25f + i * 1.1f, 0f, 0f, .35f) { tile(HOLE, 1.6f, 10f, 0f, 0f, f, .15f, .7f, 0f) }
        for (k in listOf(-1, 1)) on(k * w * .37f, h - 4.6f, 0f, 0f, -k * .2f) { slabUp(pale, 34f, s.d * .55f, -3f, 3.6f, 5f, 0f, 0f, 1f, 2f) }; top(s)
    }

    private fun Model.wideBlack(s: ConsoleSpec) { val w = s.w; val h = s.h; val mid = rgb(0x33353C, .5f, .1f); val grey = rgb(0x6B6E77, .45f, .15f)
        val f = shells(s, Outline.of(-w / 2 + 6, 0f, 24f, w / 2 - 6, 0f, 24f, w / 2, h * .5f, 90f, w / 2 - 6, h, 24f, -w / 2 + 6, h, 24f, -w / 2, h * .5f, 90f), edge = 8f)
        out(mid, Outline.of(-55f, 15f, 12f, 55f, 15f, 12f, 55f, h - 9, 12f, -55f, h - 9, 12f), f - 1, f + 2.6f, 0f, 1.6f); out(GLASS, Outline.rect(98f, 76f, 7f).at(0f, h * .54f), f + 1, f + 3f, 0f, .4f)
        display(66f, 50f, 0f, h * .55f, f + 3f, rgb(0x20262B, .2f, .6f)); for ((i, c) in listOf(RED_KEY, GREEN_KEY, BLUE_KEY).withIndex()) tile(c, 9f, 1.6f, 22f + i * 10f, h * .245f, f + 3f, .2f, .5f, 0f); disc(RED, 1.6f, -40f, h * .72f, f + 3, .7f, .2f)
        disc(mid, 19f, -w * .375f, h * .56f, f, 1.2f, .8f); disc(grey, 15.5f, -w * .375f, h * .56f, f + 1, 2f, 1.2f); cross(body, 24f, -w * .375f, h * .56f, f + 2.6f, 1.4f)
        for ((x, y) in listOf(.31f to .46f, .392f to .61f)) { hoop(mid, 8.4f, 1.6f, w * x, h * y, f, .9f); disc(grey, 8f, w * x, h * y, f, 3.4f, 1.6f) }
        tile(BLUE_KEY, 14f, 6f, w * .375f, h * .82f, f, 2f, 2.6f, .8f); for (i in 0..4) tile(HOLE, 26f - (i % 2) * 5, 2f, -w * .375f, h * .2f + i * 4.2f, f, .15f, .9f, 0f); top(s)
        slabUp(mid, 90f, 20f, h - 1, h + 1.4f, 3f, 0f, ConsoleMesh.topZ(s), 0f, .5f); top(s)
    }

    private fun Model.clickStick(s: ConsoleSpec) { val w = s.w; val h = s.h; val dark = rgb(0x23252B, .45f, .15f); val pale = rgb(0xD7DADF, .3f, .4f)
        val f = shells(s, Outline.of(-w / 2 + 3, 0f, 13f, w / 2 - 3, 0f, 13f, w / 2, h * .5f, 70f, w / 2 - 3, h, 13f, -w / 2 + 3, h, 13f, -w / 2, h * .5f, 70f), rgb(0x3F434B, .5f, .1f), 6f)
        out(rgb(0x1C1E24, .2f, .7f), Outline.rect(62f, 60f, 6f).at(0f, h * .52f), f - 1, f + 1.2f, 0f, .7f); display(46f, 42f, 0f, h * .55f, f + 1.2f, rgb(0x2B343A, .2f, .6f)); tile(RED_KEY, 18f, 1.6f, 0f, h * .205f, f + 1.2f, .2f, .5f, 0f)
        hoop(dark, 11.5f, 1.8f, -w * .37f, h * .56f, f, 1f); disc(dark, 11.5f, -w * .37f, h * .56f, f, .3f, 0f); disc(pale, 6f, -w * .37f, h * .56f, f, 2f, 0f); disc(pale, 8.6f, -w * .37f, h * .56f, f + 1.6f, 2f, 1.3f); hoop(dark, 4.6f, .9f, -w * .37f, h * .56f, f + 3.5f, .3f)
        for ((x, y, c) in listOf(Triple(.3f, .47f, RED_KEY), Triple(.385f, .63f, BLUE_KEY))) { hoop(dark, 5.6f, 1.2f, w * x, h * y, f, .8f); disc(c, 5.3f, w * x, h * y, f, 3f, 1.2f) }
        tile(dark, 8f, 3.4f, w * .37f, h * .85f, f, 1.6f, 1.6f, .6f); tile(dark, 8f, 3.4f, -w * .37f, h * .85f, f, 1.6f, 1.6f, .6f); holes(5, 3, 3f, w * .37f, h * .2f, f, .8f); holes(5, 3, 3f, -w * .37f, h * .2f, f, .8f); top(s)
    }

    private fun Model.glassOval(s: ConsoleSpec) { val w = s.w; val h = s.h; val silver = rgb(0x9A9EA6, .25f, .5f); val key = rgb(0x3B3E46, .35f, .3f)
        val o = Outline.rect(w, h, h * .46f).at(0f, h / 2); val f = shells(s, o, silver, 3.5f); out(GLASS, o.grown(-3.4f), f - 1, f + .5f, 0f, .4f)
        display(110f, 62f, 0f, h * .52f, f + .5f, rgb(0x14181F, .12f, .9f)); cross(key, 16f, -w * .405f, h * .64f, f + .4f, 2f); four(w * .405f, h * .64f, f + .4f, 3.7f, 6.8f, GREEN_KEY, RED_KEY, BLUE_KEY, rgb(0xC96BA8, .35f, .3f), 1.8f)
        for (k in listOf(-1, 1)) { stick(key, 6f, k * w * .39f, h * .36f, f); tile(key, 7f, 2.4f, k * w * .39f + if (k > 0) 4 else -2, h * .17f, f + .4f, .8f, 1.1f, .3f); holes(4, 2, 2.2f, k * w * .345f, h * .115f, f + .4f, .6f) }
        disc(key, 2.6f, -w * .345f, h * .2f, f + .4f, .8f); shoulders(s, silver, f); top(s)
    }
    private fun Model.shoulders(s: ConsoleSpec, l: Look, f: Float) { val z = f - s.d * .4f; for (k in listOf(-1, 1)) on(k * s.w * .36f, s.h - 3.8f, z, 0f, -k * .16f) { slabUp(l, s.w * .17f, s.d * .5f, -3f, 3f, 4f, 0f, 0f, .6f, 1.6f) } }

    private fun Model.silverOval(s: ConsoleSpec) { val w = s.w; val h = s.h; val silver = rgb(0xA6AAB2, .22f, .6f); val key = rgb(0x42454E, .35f, .3f)
        val o = Outline.rect(w, h, h * .44f).at(0f, h / 2); val f = shells(s, o, body, 3.5f); val b = f - (s.d - ConsoleMesh.DOOR); out(rgb(0x14151A, .16f, .85f), o.grown(-3f), f - 1, f + .5f, 0f, .4f)
        display(97f, 56f, 0f, h * .55f, f + .5f, rgb(0x141920, .12f, .9f)); frame(silver, 99f, 58f, 0f, h * .55f, f + .3f, .9f, .5f, 1.5f)
        cross(key, 16f, -w * .405f, h * .62f, f + .4f, 2f); four(w * .405f, h * .62f, f + .4f, 3.7f, 6.8f, GREEN_KEY, RED_KEY, BLUE_KEY, rgb(0xC96BA8, .35f, .3f), 1.8f); disc(key, 5.4f, -w * .37f, h * .27f, f + .4f, 1.6f, 1f); holes(3, 3, 2.4f, -w * .37f, h * .27f, f + 1.9f, .5f)
        for (i in 0..6) tile(key, 7.5f, 2.6f, (i - 3) * 12f, h * .105f, f + .4f, .9f, 1.2f, .3f); shoulders(s, silver, f)
        // The back: a bright ring round the door
        on(0f, h / 2, b) { add(silver, Shapes.ring(Outline.circle(34f, 44), 2.8f, Axis.FRONT, -DOOR_RING, 1f)); add(HOLE, CaseMesh.cylinder(.345f, .012f, 36).moved(Mat4.translate(0f, 0f, .004f) * Mat4.rotateX(-Q))) }
        for (k in listOf(-1, 1)) on(k * w * .4f, h * .5f, b) { add(rgb(0x2A2C33, .5f, .1f), Shapes.push(Outline.rect(13f, h * .5f, 6f), Axis.FRONT, Shapes.edge(-1.2f, 1f, .8f, 0f))) }
        moving { on(0f, h / 2, b) { add(body, CaseMesh.cylinder(.355f, ConsoleMesh.DOOR / 100, 44).moved(Mat4.rotateX(-Q)), true); add(silver, Shapes.ring(Outline.circle(24f, 36), 2f, Axis.FRONT, -ConsoleMesh.DOOR - .5f, -ConsoleMesh.DOOR + 1)); add(key, Shapes.push(Outline.circle(24f, 36), Axis.FRONT, Shapes.edge(-ConsoleMesh.DOOR - .3f, -1f, .2f, 0f))) } }
    }
    private const val DOOR_RING = 1.6f

    private fun Model.twoGrips(s: ConsoleSpec) { val w = s.w; val h = s.h; val d = s.d; val f = d / 2; val teal = rgb(0x1FA8A0, .4f, .25f); val coral = rgb(0xE8674A, .4f, .25f); val key = rgb(0x202227, .4f, .25f); val g = w * .165f
        out(body, Outline.rect(w - 2 * g + 1, h, 2.5f).at(0f, h / 2), -f, f, 1.4f, 1.4f, true); out(GLASS, Outline.rect(w - 2 * g - 3, h - 5, 2f).at(0f, h / 2), f - 1, f + .4f, 0f, .3f); display(w - 2 * g - 16, h * .84f, 0f, h / 2, f + .4f, rgb(0x14171C, .12f, .9f))
        for (k in listOf(-1, 1)) { val a = w / 2 - g + .6f; val r = h * .27f; val o = if (k > 0) Outline.of(a, 0f, .8f, w / 2, 0f, r, w / 2, h, r, a, h, .8f) else Outline.of(-a, 0f, .8f, -a, h, .8f, -w / 2, h, r, -w / 2, 0f, r)
            out(if (k < 0) teal else coral, o, -f, f, 3f, 3f, true); val x = k * (w / 2 - g / 2 + .5f); stick(key, 7f, x, h * if (k < 0) .7f else .4f, f)
            if (k < 0) four(x, h * .42f, f, 3.8f, 7.6f, key) else four(x, h * .7f, f, 3.8f, 7.6f, key)
            val sx = k * (w / 2 - g + 7f); tile(key, 6f, 1.7f, sx, h * .88f, f, 1f, .5f, .2f); if (k > 0) tile(key, 1.7f, 6f, sx, h * .88f, f, 1f, .5f, .2f)
            if (k < 0) tile(key, 5f, 5f, x + 6, h * .22f, f, 1f, 1.2f, .3f) else { disc(key, 3.2f, x - 6, h * .2f, f, 1f, .4f) }
            slabUp(key, g * .72f, d * .5f, h - 2, h + 2.2f, 3f, k * (w / 2 - g * .52f), 0f, 0f, 1.2f) }
        top(s)
    }

    private fun Model.folding(s: ConsoleSpec) { val w = s.w; val d = s.d; val f = d / 2; val three = s.look == "3ds"; val half = ConsoleMesh.HALF; val fold = ConsoleMesh.FOLD; val back = f - fold; val mid = f - fold / 2
        val dark = rgb(0x1D1F25, .4f, .2f); val key = if (three) rgb(0x23262D, .35f, .3f) else rgb(0x6D727B, .4f, .2f); val inner = if (three) rgb(0x1E2F39, .4f, .2f) else rgb(0xE4E6E9, .45f, .12f)
        up(low, plan(w, fold, 9f, 0f, mid), 0f, half * .5f, 2f, 0f, big = true); up(body, plan(w, fold, 9f, 0f, mid), half * .5f, half, 0f, 1.6f, big = true); up(inner, plan(w - 5, fold - 7, 7f, 0f, mid + 1.5f), half - 1, half + .3f, 0f, .2f)
        val y = half + .3f; slabUp(dark, 70f, 54f, y - 1, y + .4f, 2f, 0f, mid, 0f, .3f); slabUp(GLASS, 62f, 46f, y, y + .8f, 1f, 0f, mid, 0f, .2f)
        fun flat(x: Float, z: Float, make: () -> Unit) = on(x, y, z, Q, 0f, make)      // on the lower half, as if it were a front
        val cy = mid - 4; if (three) { flat(-w * .385f, cy - 12) { stick(rgb(0x8E949D, .35f, .3f), 6.6f, 0f, 0f, 0f) }; flat(-w * .385f, cy + 13) { cross(key, 15f, 0f, 0f, 0f, 1.6f) } } else flat(-w * .385f, cy) { disc(low, 10.6f, 0f, 0f, 0f, .3f, 0f); cross(key, 18f, 0f, 0f, 0f, 1.8f) }
        flat(w * .385f, cy - if (three) 9f else 0f) { if (three) four(0f, 0f, 0f, 3.7f, 6.8f, BLUE_KEY, RED_KEY, YELLOW_KEY, GREEN_KEY, 1.8f) else four(0f, 0f, 0f, 3.9f, 7f, key, thick = 1.8f) }
        for (i in 0..1) flat(w * .385f + (i - .5f) * 9, mid + 24) { disc(key, 2.2f, 0f, 0f, 0f, 1f, .3f) }
        // The lid with its screen, leaning back
        on(0f, half, back + half / 2, .17f) {
            val o = Outline.rect(w, fold, 9f, 5f).at(0f, fold / 2); out(body, o, -half / 2, half * .1f, 2.2f, 0f, true); out(inner, o, half * .1f, half / 2, 0f, 1.4f)
            val sw = if (three) 84f else 64f; tile(dark, sw + 12, 54f, 0f, 43f, half / 2, .5f, 3f); tile(GLASS, sw, 47f, 0f, 43f, half / 2 + .5f, .4f, 1f, .2f)
            for (k in listOf(-1, 1)) holes(2, 5, 3f, k * (sw / 2 + 13), 43f, half / 2, .8f); disc(HOLE, 1.2f, 0f, 73f, half / 2, .3f, 0f)
            // Outside: a glossy panel, and on one of them two eyes
            add(if (three) rgb(0x35647A, .15f, .85f) else rgb(0xEDEFF1, .18f, .8f), Shapes.push(Outline.rect(w - 14, fold - 16, 7f).at(0f, fold / 2 + 2), Axis.FRONT, Shapes.edge(-half / 2 - .8f, -half / 2 + 1, .6f, 0f)))
            if (three) for (k in listOf(-1, 1)) { add(STEEL, Shapes.push(Outline.circle(4.4f, 20).at(k * 13f, fold - 16), Axis.FRONT, Shapes.edge(-half / 2 - 1.8f, -half / 2, .4f, 0f))); add(GLASS, Shapes.push(Outline.circle(3f, 16).at(k * 13f, fold - 16), Axis.FRONT, Shapes.edge(-half / 2 - 2.2f, -half / 2, .3f, 0f))) }
            else { add(trim, Shapes.push(Outline.rect(16f, 16f, 4f).at(w / 2 - 24, fold - 20), Axis.FRONT, Shapes.edge(-half / 2 - 1.2f, -half / 2, .3f, 0f))) }
        }
        for (k in listOf(-1, 1)) { add(low, Shapes.push(Outline.circle(half * .52f, 20).at(back + 4, half), Axis.SIDE, Shapes.edge(k * w * .37f - 15, k * w * .37f + 15, 1f, 1f))) }; add(dark, Shapes.push(Outline.circle(half * .46f, 20).at(back + 4, half), Axis.SIDE, Shapes.edge(-w * .26f, w * .26f, .6f, .6f)))
        on(0f, 5.2f, back) { add(HOLE, Shapes.push(Outline.rect(40f, 6.5f, 1f), Axis.FRONT, Shapes.edge(-.3f, .5f, 0f, 0f))) }; for (k in listOf(-1, 1)) on(k * w * .42f, 7f, back + 6) { slabUp(dark, 18f, 14f, -4f, 2.6f, 4f, 0f, 0f, .5f, 1f) }
        for ((i, c) in listOf(GREEN, AMBER).withIndex()) on(w / 2 - 12 - i * 5f, half * .5f, f - .2f) { disc(c, 1.1f, 0f, 0f, 0f, .5f, .2f, 8) }
    }

    // ----- the rest -----

    private fun Model.cabinet(s: ConsoleSpec) { val w = s.w; val h = s.h; val d = s.d; val f = d / 2; val red = rgb(0xC9362F, .4f, .3f); val blue = rgb(0x2C6FC0, .4f, .3f); val dark = rgb(0x15161B, .5f, .1f); val edge = rgb(0xE2B13C, .35f, .3f)
        fun side(g: Float) = Outline.of(-f, 0f, 3f, f - 4, 0f, 3f, f - 4, h * .44f, 3f, f, h * .5f, 3f, f - 10, h * .53f, 5f, d * .1f, h * .565f, 8f, d * .0f, h * .8f, 8f, d * .34f, h * .86f, 5f, d * .34f, h, 4f, -f, h, 4f).grown(g)
        for (k in listOf(-1, 1)) { val x = k * (w / 2 - 2.4f); across(edge, side(0f), x - 2.4f, x + 2.4f, .5f, big = true); across(blue, side(-1.6f), x + k * 1.2f - 1.5f, x + k * 1.2f + 1.5f, .2f)
            // Two bands along the side
            for ((i, c) in listOf(red, edge).withIndex()) across(c, Outline.of(-f + 8, 20f + i * 13, 1f, f - 14, 62f + i * 13, 1f, f - 14, 70f + i * 13, 1f, -f + 8, 28f + i * 13, 1f), x + k * 1.6f - 1.4f, x + k * 1.6f + 1.4f, .1f) }
        val iw = w / 2 - 4.6f
        across(body, Outline.of(-f + 2, 1f, 1f, f - 7, 1f, 1f, f - 7, h * .43f, 1f, f - 4, h * .48f, 1f, d * .08f, h * .54f, 2f, -d * .04f, h * .81f, 2f, -f + 2, h * .81f, 1f), -iw, iw, 0f, big = true)
        across(dark, Outline.of(-f + 2, h * .8f, 1f, d * .02f, h * .8f, 1f, d * .3f, h * .855f, 1f, d * .3f, h * .985f, 1f, -f + 2, h * .985f, 1f), -iw, iw, 0f, big = true)
        // Screen, leaning back between the sides
        on(0f, h * .675f, d * .035f, .165f) { tile(dark, iw * 2 - 1, h * .24f, 0f, 0f, 0f, 1.4f, 3f); tile(GLASS, iw * 1.62f, h * .185f, 0f, 1f, 1.4f, .6f, 3f, .4f) }; screen = null
        // The panel: a stick and six keys
        on(0f, h * .512f, f - 26f, Q - .3f) { tile(rgb(0x30333D, .4f, .2f), iw * 2 - 1, 37f, 0f, 0f, 0f, 1.4f, 2f); hoop(STEEL, 4.5f, 1.2f, -w * .24f, 0f, 1.4f, .6f)
            for (i in 0..2) for (j in 0..1) { val c = listOf(red, edge, blue)[i]; hoop(dark, 3.7f, .9f, w * (.04f + i * .125f), 5f - j * 10.5f + i * 1.2f, 1.4f, .7f); disc(c, 3.5f, w * (.04f + i * .125f), 5f - j * 10.5f + i * 1.2f, 1.4f, 2f, 1f) }
            on(-w * .24f, 0f, 1f, -Q) { post(STEEL, 1.5f, 0f, 13f, 0f, 0f, .3f); ball(red, 5f, 0f, 15f, 0f) } }
        // Coin door, with two slots that light up
        val cy = ConsoleMesh.coinY(s); tile(dark, 46f, 60f, 0f, h * .23f, f - 7, 1.4f, 2f); frame(STEEL, 42f, 56f, 0f, h * .23f, f - 5.8f, 1.4f, 1f, 2f)
        for (k in listOf(-1, 1)) { tile(rgb(0x3A3D46, .4f, .2f), 15f, 19f, k * 10f, cy - 4, f - 5.6f, 1.8f, 1.5f); tile(RED, 8f, 6f, k * 10f, cy - 9, f - 3.8f, .8f, 1f, .2f); tile(HOLE, 2f, 7f, k * 10f, cy + 1, f - 3.8f, .3f, .7f, 0f) }
        tile(HOLE, 3f, 16f, 0f, cy + 6, f - 4f, .4f, 1f, 0f); frame(GOLD, 3f, 16f, 0f, cy + 6, f - 4.4f, 1.8f, 1.6f, 1f); tile(HOLE, 26f, 9f, 0f, h * .14f, f - 5.6f, .5f, 1.5f, 0f); frame(STEEL, 26f, 9f, 0f, h * .14f, f - 5.6f, 1.2f, 1.4f, 1.5f)
        tile(STEEL, w - 12, 12f, 0f, 9f, f - 7.4f, 1.2f, 1f); frame(edge, w - 12, h * .108f, 0f, h * .925f, d * .3f, 1.2f, 1.6f, 1f)
    }

    private fun Model.desktop(s: ConsoleSpec) { val w = s.w; val h = s.h; val d = s.d; val f = d / 2; val cream = rgb(0xE6E0CE, .45f, .1f); val dark = trim; val y = ConsoleMesh.frontY(s)
        feet(w - 70, d - 80, 10f); slabUp(low, w - 8, d - 14, 3f, h - 3, 2f, 0f, -6f, 1f, 2f, big = true); slabUp(body, w - 2, d - 26, 6f, h, 3f, 0f, -12f, 1f, 2.5f, big = true)
        out(cream, Outline.rect(w, h - 5, 5f).at(0f, 3 + (h - 5) / 2), f - 22, f, 0f, 3f, true)
        // Two drives: the lower one with its lever
        tile(body, 142f, 25f, 0f, y, f, 1f, 2f); tile(HOLE, 100f, 5f, 0f, y, f + 1, .3f, 1.5f, 0f); frame(low, 100f, 5f, 0f, y, f + 1, 1.6f, 1.2f, 1.5f); tile(low, 12f, 6f, 58f, y - 6, f + 1, 2.4f, 1.5f); tile(AMBER, 5f, 2.4f, -60f, y - 6, f + 1, .7f, .8f, .2f)
        tile(dark, 150f, 32f, 0f, h * .33f, f, 1.2f, 2f); tile(HOLE, 132f, 4f, 0f, h * .36f, f + 1.2f, .3f, 1f, 0f); tile(rgb(0x3B382F, .4f, .2f), 11f, 20f, 0f, h * .32f, f + 1.2f, 4.6f, 2f, 1f); tile(RED, 5f, 2.4f, -62f, h * .24f, f + 1.2f, .7f, .8f, .2f)
        // Speed display, keys and lock on the right
        val x = w * .36f; tile(GLASS, 34f, 15f, x, h * .76f, f, .8f, 1.5f); for (k in 0..1) for ((dx, dy, u) in listOf(Triple(0f, 5f, false), Triple(0f, 0f, false), Triple(0f, -5f, false), Triple(3.2f, 2.5f, true), Triple(3.2f, -2.5f, true)) + if (k == 1) listOf(Triple(-3.2f, 2.5f, true), Triple(-3.2f, -2.5f, true)) else emptyList()) tile(GREEN, if (u) 1.3f else 5f, if (u) 4f else 1.3f, x - 7 + k * 14 + dx, h * .76f + dy, f + .8f, .3f, .5f, 0f)
        for (k in 0..1) tile(low, 13f, 9f, x - 9 + k * 18, h * .52f, f, 2.4f, 2f); tile(rgb(0xC1442F, .4f, .2f), 24f, 17f, x, h * .27f, f, 4f, 3f, 1.4f); disc(STEEL, 5f, x + 25, h * .52f, f, 1.6f); tile(HOLE, 1.4f, 5f, x + 25, h * .52f, f + 1.6f, .15f, .5f, 0f)
        for (i in 0..8) tile(HOLE, 78f, 2.6f, -w * .345f, h * .2f + i * 7f, f, .15f, 1.2f, 0f); for (i in 0..11) slitsUp(1, 3f, 90f, 1f, (i - 5.5f) * 12, h, -90f)
    }

    private fun Model.plain(s: ConsoleSpec) { val w = s.w; val h = s.h; val d = s.d; val f = d / 2
        feet(w - 60, d - 60); slabUp(low, w - 8, d - 8, 2f, h * .42f, 8f, high = 0f, big = true); slabUp(INSIDE, w - 12, d - 12, h * .41f, h * .46f, 8f, low = 0f, high = 0f); slabUp(body, w, d, h * .45f, h, 10f, high = 4f, big = true); slotUp(100f, 16f, h, ConsoleMesh.topZ(s))
        for (k in listOf(-1, 1)) socket(36f, 12f, k * w * .17f, h * .24f, f - 4f, 5, trim, 3f, rows = 2); disc(GREEN, 1.8f, 0f, h * .24f, f - 4f, 1.2f, .4f); for (k in listOf(-1, 1)) slabUp(trim, 26f, 14f, h - 1, h + 4, 4f, k * w * .33f, f - 34, 0f, 1.6f); slitsUp(8, 3.4f, 36f, 8f, 0f, h, -62f)
    }
}
