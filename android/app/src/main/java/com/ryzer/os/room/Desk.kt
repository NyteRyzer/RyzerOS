package com.ryzer.os.room

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

class DeskPart(val key: String, val mesh: () -> MeshData, val paint: Paint, val at: Mat4 = Mat4.identity())

/** The tools of Ryzer as things on a desk. Sizes in millimetres. */
object Desk {
    /** The room one takes. */
    val SPEC = CaseSpec(CaseKind.CARDBOARD, 130f, 130f, 90f, 0xFFC9B08A.toInt(), Media.CARTRIDGE)
    /** In a paint: the picture that belongs to the thing itself. */
    const val PICTURE = "front:"
    const val CARD_W = 1.22f
    const val CARD_H = .3f

    private const val WOOD = 0xB98A56; private const val DARK = 0x33302C; private const val STEEL = 0xAEB2B5; private const val RED = 0xB6402F
    private const val CREAM = 0xEDE4D0; private const val BLUE = 0x3E6C8F; private const val GREEN = 0x5C8A5A; private const val YELLOW = 0xDDAA3C; private const val BRASS = 0xC79A45
    private val QUARTER = (PI / 2).toFloat()

    private class Made(val kind: String) {
        val parts = ArrayList<DeskPart>()
        /** Everything in one colour is one shape. */
        fun of(name: String, rgb: Int, rough: Float = .6f, coat: Float = 0f, tex: String? = null, make: Kit.() -> Unit) {
            val key = "desk:$kind:$name"
            parts += DeskPart(key, mesh(key) { CaseMesh.merge(Kit().apply(make).parts) }, Paint(tex, color = rgb or (0xFF shl 24), rough = rough, coat = coat))
        }
    }

    private val made = HashMap<String, List<DeskPart>>()
    fun build(kind: String): List<DeskPart> = synchronized(made) { made.getOrPut(kind) { Made(kind).apply { make() }.parts } }

    private fun at(x: Float, y: Float, z: Float) = Mat4.translate(x / 100, y / 100, z / 100)
    /** A rod from one point to another. */
    private fun Kit.rod(r: Float, x0: Float, y0: Float, z0: Float, x1: Float, y1: Float, z1: Float, sides: Int = 12) {
        val dx = x1 - x0; val dy = y1 - y0; val dz = z1 - z0; val long = sqrt(dx * dx + dy * dy + dz * dz)
        val flat = sqrt(dx * dx + dz * dz); val lean = kotlin.math.atan2(flat, dy); val turn = kotlin.math.atan2(dx, dz)
        add(CaseMesh.cylinder(r / 100, long / 100, sides).moved(at(x0, y0, z0) * Mat4.rotateY(turn) * Mat4.rotateX(lean)))
    }
    /** A flat ring facing you, [y] its middle. */
    private fun Kit.ring(r: Float, hole: Float, x: Float, y: Float, z: Float, deep: Float, sides: Int = 32) = add(CaseMesh.cylinder(r / 100, deep / 100, sides, hole / 100).moved(at(x, y, z) * Mat4.rotateX(QUARTER)))
    /** Round about the upright axis: radius and height, from the bottom up. */
    private fun Kit.turned(x: Float, z: Float, sides: Int, vararg p: Pair<Float, Float>) = add(Builder().run {
        fun ring(i: Int, nr: Float, ny: Float) = IntArray(sides) { k -> val a = k * 2 * PI.toFloat() / sides
            corner(floatArrayOf((x + p[i].first * cos(a)) / 100, p[i].second / 100, (z + p[i].first * sin(a)) / 100), nr * cos(a), ny, nr * sin(a), k / sides.toFloat(), i.toFloat()) }
        // Each corner's direction lies between those of its two faces, so it looks round
        val face = (0 until p.size - 1).map { i -> Mat4.unit(floatArrayOf(p[i + 1].second - p[i].second, p[i].first - p[i + 1].first, 0f)) }
        val rings = p.indices.map { i -> val a = face[(i - 1).coerceAtLeast(0)]; val b = face[i.coerceAtMost(face.size - 1)]; Mat4.unit(floatArrayOf(a[0] + b[0], a[1] + b[1], 0f)).let { ring(i, it[0], it[1]) } }
        for (i in 0 until p.size - 1) for (k in 0 until sides) { val j = (k + 1) % sides; quad(rings[i][k], rings[i + 1][k], rings[i + 1][j], rings[i][j]) }
        build()
    })

    private fun Made.make() {
        when (kind.substringBefore(':')) {
            "random" -> {
                val lean = at(33f, 32.5f, 4f) * Mat4.rotateZ(.42f)
                of("first:BODY", CREAM, .4f, .3f) { box(54f, 54f, 54f, -30f, 0f, 0f, 7f, 2) }
                of("second:BODY", RED, .4f, .3f) { add(CaseMesh.box(.5f, .5f, .5f, .065f, 2, 0f, -.25f).moved(lean)) }
                of("dark", DARK) { for ((x, y) in listOf(0 to 0, -1 to -1, 1 to 1, -1 to 1, 1 to -1)) button(4.6f, -30f + x * 14, 27f + y * 14, 26.4f, 1f)
                    for (i in listOf(-1, 1)) round(4.6f, 1f, -30f + i * 12, 53.4f, i * 12f, 16) }
                of("light", CREAM) { for (i in -1..1) add(CaseMesh.cylinder(.044f, .01f, 16).moved(lean * at(i * 13f, i * 13f, 24.4f) * Mat4.rotateX(QUARTER))) }
            }
            "search" -> {
                of("stand:BODY", WOOD) { box(100f, 11f, 46f, 4f, r = 3f); box(9f, 22f, 30f, 38f, 9f, 0f, 2f); box(9f, 34f, 30f, 14f, 9f, 0f, 2f) }
                of("rim:BODY", BRASS, .3f, .4f) { ring(39f, 33f, -10f, 88f, -4f, 8f); rod(4.6f, 13f, 57f, 0f, 21f, 46f, 0f) }
                of("glass", 0xC9DEE2, .08f, 1f) { ring(33.4f, 0f, -10f, 88f, -1f, 2.5f) }
                of("handle:BODY", DARK, .4f, .3f) { rod(6.5f, 20f, 47.5f, 0f, 46f, 13f, 0f, 16) }
            }
            "stats" -> {
                of("frame:BODY", WOOD) { box(122f, 9f, 34f, r = 3f); box(122f, 8f, 12f, y = 96f, r = 2f); for (x in listOf(-1, 1)) box(8f, 92f, 12f, x * 55f, 6f, 0f, 2f) }
                of("rods", STEEL, .3f) { for (i in 0..2) rod(1.6f, -54f, 28f + i * 25, 0f, 54f, 28f + i * 25, 0f, 8) }
                fun row(name: String, i: Int, rgb: Int, left: Int, n: Int) = of("$name:BODY", rgb, .4f, .3f) { for (k in 0 until n) { val x = if (k < left) -49f + k * 12 else 49f - (n - 1 - k) * 12 - 10f; rod(10f, x, 28f + i * 25, 0f, x + 10, 28f + i * 25, 0f, 10) } }
                row("low", 0, BLUE, 5, 7); row("middle", 1, YELLOW, 3, 7); row("high", 2, RED, 2, 7)
            }
            "tools" -> {
                of("box:BODY", RED, .4f, .3f) { box(122f, 5f, 62f, r = 2f); for (z in listOf(-1, 1)) box(122f, 46f, 5f, 0f, 0f, z * 28.5f, 2f); for (x in listOf(-1, 1)) box(5f, 74f, 62f, x * 58.5f, 0f, 0f, 2f) }
                of("grip:BODY", WOOD) { rod(6f, -58f, 66f, 0f, 58f, 66f, 0f, 16) }
                of("steel:BODY", STEEL, .3f, .3f) { rod(2.6f, -30f, 20f, 14f, -38f, 92f, 14f); box(40f, 15f, 14f, 28f, 84f, -14f, 3f) }
                of("handles:BODY", YELLOW, .45f, .2f) { rod(6.5f, -38f, 86f, 14f, -41f, 118f, 14f, 14) }
                of("shaft:BODY", 0x9A6B3C) { rod(4.6f, 28f, 10f, -14f, 28f, 88f, -14f) }
            }
            "themes" -> {
                val pots = listOf(Triple(-42f, 8f, RED), Triple(1f, 20f, YELLOW), Triple(43f, 4f, BLUE))
                of("pots:BODY", STEEL, .32f, .2f) { for ((x, z, _) in pots) { turned(x, z, 28, 20f to 0f, 20f to 46f, 21.5f to 47f, 21.5f to 50f, 18.5f to 50f, 18.5f to 44f); round(19f, 1f, x, 0f, z, 28) } }
                for ((i, p) in pots.withIndex()) of("paint$i", p.third, .25f, .6f) { round(18.8f, 2f, p.first, 44.5f, p.second, 28); add(CaseMesh.cylinder(.206f, .24f, 28).moved(at(p.first, 11f, p.second))) }
                of("brush:BODY", WOOD, .4f, .2f) { rod(3.4f, 40f, 46f, 2f, 14f, 112f, -6f) }
                of("ferrule", BRASS, .3f, .4f) { rod(4.6f, 16f, 107f, -5.4f, 12.6f, 115.6f, -6.4f) }
                of("bristles:BODY", YELLOW, .7f) { rod(5.4f, 13f, 114.6f, -6.3f, 8f, 126f, -7.8f) }
            }
            "settings" -> {
                of("box:BODY", 0x6E7F78, .45f, .2f) { box(124f, 84f, 46f, r = 7f, steps = 2) }
                of("plate", CREAM, .5f) { for (x in listOf(-30f, 30f)) ring(23f, 0f, x, 54f, 22.4f, 2f); box(92f, 7f, 2.4f, 0f, 14f, 22.6f, 1f) }
                of("dials:BODY", DARK, .4f, .3f) { for (x in listOf(-30f, 30f)) ring(16.5f, 0f, x, 54f, 24f, 13f) }
                of("marks", YELLOW, .5f) { for ((x, a) in listOf(-30f to .7f, 30f to -.5f)) add(CaseMesh.box(.03f, .12f, .02f, .005f, 1).moved(at(x, 54f, 37f) * Mat4.rotateZ(a) * at(0f, 3f, 0f))) }
                of("slider:BODY", RED, .4f, .3f) { box(13f, 19f, 11f, 21f, 8f, 28f, 2.5f) }
            }
            "device" -> {
                val lean = at(0f, 14f, 6f) * Mat4.rotateX(-.24f)
                of("stand:BODY", WOOD) { box(74f, 9f, 66f, r = 3f); box(64f, 12f, 7f, 0f, 7f, 20f, 2f); add(CaseMesh.box(.34f, .72f, .07f, .02f, 1).moved(at(0f, 6f, -6f) * Mat4.rotateX(-.24f))) }
                of("phone:BODY", DARK, .35f, .3f) { add(CaseMesh.slab(.62f, 1.12f, .08f, .07f).moved(lean)) }
                of("screen", 0xDCE6E4, .2f, .6f) { add(CaseMesh.box(.55f, 1.02f, .008f, .003f, 1, 0f, .05f).moved(lean * at(0f, 0f, 4.2f))) }
                for ((i, c) in listOf(BLUE, GREEN, YELLOW).withIndex()) of("line$i", c) { add(CaseMesh.box(.13f, .1f, .008f, .003f, 1, -.17f, .8f - i * .19f).moved(lean * at(0f, 0f, 4.9f))) }
                of("lines", 0x8D9A97) { for (i in 0..2) add(CaseMesh.box(.26f, .035f, .008f, .003f, 1, .08f, .83f - i * .19f).moved(lean * at(0f, 0f, 4.9f))) }
            }
            "notifications" -> {
                of("base:BODY", DARK, .5f, .1f) { turned(0f, 0f, 36, 44f to 0f, 44f to 9f, 41f to 13f, .5f to 13.2f); round(43f, .5f, 0f, 0f, 0f, 36) }
                of("dome:BODY", BRASS, .22f, .8f) { turned(0f, 0f, 40, *(listOf(42f to 17f, 43.5f to 20f) + (0..9).map { i -> val a = i * QUARTER / 9.1f; 41f * cos(a) to 23f + 42f * sin(a) }).toTypedArray()); add(CaseMesh.cylinder(.42f, .01f, 40).moved(at(0f, 16f, 0f))) }
                of("knob:BODY", STEEL, .25f, .5f) { round(6f, 14f, 0f, 60f, 0f, 18); round(13f, 5f, 0f, 73f, 0f, 24) }
                if (kind.endsWith(":new")) of("tag:BODY", 0xD42B2B, .5f) { add(CaseMesh.box(.3f, .36f, .02f, .008f, 1).moved(at(30f, 14f, 40f) * Mat4.rotateZ(-.16f))) }
            }
            "wrapped" -> {
                of("parcel:BODY", 0xB08A5B, .85f) { box(110f, 74f, 68f, r = 2f) }
                of("ribbon:BODY", RED, .45f, .2f) { box(14f, 75f, 69.4f, r = .8f); box(111.4f, 75f, 14f, r = .8f)
                    for (x in listOf(-1, 1)) add(CaseMesh.cylinder(.17f, .14f, 24, .14f).moved(at(x * 17f, 90f, -7f) * Mat4.rotateZ(x * -.35f) * Mat4.rotateX(QUARTER))); box(12f, 11f, 16f, 0f, 74f, 0f, 3f) }
            }
            "profile" -> {
                val lean = at(0f, .1f, 22f) * Mat4.rotateX(-.16f)
                of("frame:BODY", WOOD, .4f, .3f) { for (x in listOf(-1, 1)) add(CaseMesh.box(.12f, 1.18f, .09f, .02f, 1, x * .5f, .02f).moved(lean)); for (y in listOf(0f, 1.08f)) add(CaseMesh.box(1.12f, .12f, .09f, .02f, 1, 0f, y).moved(lean)) }
                of("card", CREAM, .8f) { add(CaseMesh.box(.94f, 1.04f, .03f, .005f, 1, 0f, .1f).moved(lean)) }
                of("picture", 0xFFFFFF, .5f, .3f, PICTURE) { add(picture(-.42f, .42f, .19f, 1.03f, .018f, 0f, 0f, 1f, 1f).moved(lean)) }
                of("leg:BODY", DARK) { rod(3f, 0f, 3f, -38f, 0f, 86f, 4f) }
            }
            else -> of("box:BODY", 0xC9B08A, .7f) { box(110f, 90f, 70f, r = 2f) }
        }
    }
}

/** A tool: its thing standing at [at], and its name on a card that hangs on the shelf's edge at [card]. */
internal fun deskSolids(item: Item, at: Mat4, card: Mat4, chosen: Boolean): List<Solid> = Desk.build(item.desk!!).map { p ->
    val q = if (p.paint.tex == Desk.PICTURE) Paint(Desk.PICTURE + item.id, color = p.paint.color, rough = p.paint.rough, coat = p.paint.coat) else p.paint
    Solid(p.key, p.mesh, q, at * p.at)
} + Solid("desk:card", cardMesh, Paint("card:${item.name}", color = 0xFFF1E8D4.toInt(), rough = .8f, glow = if (chosen) .35f else 0f), card)

internal val cardMesh = mesh("desk:card") { picture(-Desk.CARD_W / 2, Desk.CARD_W / 2, -Desk.CARD_H, 0f, 0f, 0f, 0f, 1f, 1f) }
