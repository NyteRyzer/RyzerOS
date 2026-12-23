package com.ryzer.os.room

import kotlin.math.floor
import kotlin.math.tan

/** One game on a shelf. */
class Item(val spec: CaseSpec, val name: String)
class ShelfItems(val name: String, val items: List<Item>, val faceOut: Boolean)

/**
 * What a surface is made of. [tex] and [texNight] name pictures; the second fades in as the lamps come on.
 * [repeat]: pictures per unit. [coat]: the shine of a clear sleeve or lacquer. [glow]: lit from behind.
 */
class Paint(val tex: String? = null, val texNight: String? = null, val color: Int = 0xFFFFFFFF.toInt(), val rough: Float = .6f,
            val coat: Float = 0f, val repeat: Float = 1f, val shift: Float = 0f, val glow: Float = 0f)

enum class Kind { SOLID, GLASS, CONTACT, SHADE }

/** Something to draw. The same [meshKey] always means the same [mesh]. */
class Solid(val meshKey: String, val mesh: () -> MeshData, val paint: Paint, val model: Mat4, val kind: Kind = Kind.SOLID)

/** Everything one screen shows. [night] 0 = sun, 1 = lamps. [focus]: the point the shadows are sharpest around. */
class Scene(val solids: List<Solid>, val view: Mat4, val projection: Mat4, val eye: FloatArray, val focus: FloatArray, val night: Float, val time: Float)

const val WALL_HALF = 24f
private const val FOV = .5236f     // 30 degrees
private const val WALL_REPEAT = .22f
private const val WOOD_REPEAT = .17f

private val meshes = HashMap<String, MeshData>()
private fun mesh(key: String, make: () -> MeshData): () -> MeshData = { synchronized(meshes) { meshes.getOrPut(key, make) } }

private fun flat(x0: Float, x1: Float, y0: Float, y1: Float, toUv: (Float, Float) -> Pair<Float, Float>, up: Boolean = false): MeshData {
    val v = FloatArray(32)
    listOf(x0 to y0, x1 to y0, x1 to y1, x0 to y1).forEachIndexed { i, (x, y) ->
        val (s, t) = toUv(x, y)
        floatArrayOf(x, if (up) 0f else y, if (up) -y else 0f, 0f, if (up) 1f else 0f, if (up) 0f else 1f, s, t).copyInto(v, i * 8)
    }
    return MeshData(v, shortArrayOf(0, 1, 2, 0, 2, 3))
}

private val wallMesh = mesh("wall") { flat(-WALL_HALF, WALL_HALF, -WALL_HALF, WALL_HALF, { x, y -> x to -y }) }
private val contactMesh = mesh("contact") { flat(-.5f, .5f, -.5f, .5f, { x, y -> x + .5f to .5f - y }, up = true) }
private val shadeMesh = mesh("shade") { flat(-WALL_HALF, WALL_HALF, -1f, 0f, { x, y -> x to -y }) }

/** Moves something endless along with the camera in whole picture widths, so its pattern stays put. */
private fun snap(x: Float, repeat: Float) = floor(x * repeat) / repeat

private fun wall(x: Float, y: Float, z: Float) = Solid("wall", wallMesh,
    Paint("plaster", "walnut", rough = .92f, repeat = WALL_REPEAT), Mat4.translate(snap(x, WALL_REPEAT), snap(y, WALL_REPEAT), z))

private fun board(x: Float, top: Float, front: Float, index: Int): List<Solid> {
    val deep = front - ShelfLayout.WALL_Z; val key = "board:$deep"
    return listOf(
        Solid(key, mesh(key) { CaseMesh.roundedBox(WALL_HALF * 2, ShelfLayout.BOARD, deep, .025f, 2) },
            Paint("oak", "walnut", rough = .5f, coat = .12f, repeat = WOOD_REPEAT, shift = index * .37f),
            Mat4.translate(snap(x, WOOD_REPEAT), top - ShelfLayout.BOARD, front - deep / 2)),
        Solid("shade", shadeMesh, Paint(color = 0x60000000), Mat4.translate(x, top - ShelfLayout.BOARD, ShelfLayout.WALL_Z + .004f) * Mat4.scale(1f, .9f, 1f), Kind.SHADE))
}

/** A case. [art]: the front picture is worth loading (it can be seen); otherwise its base colour stands in. */
private fun case(item: Item, model: Mat4, art: Boolean, out: MutableList<Solid>) {
    val s = item.spec; val id = "case:${s.kind}:${s.w}:${s.h}:${s.d}"
    val base = PALETTES[posterStyle(item.name).palette][0] or (0xFF shl 24)
    val card = s.kind == CaseKind.CARDBOARD
    for (part in Surface.entries) {
        if (part == Surface.GLASS && s.kind != CaseKind.JEWEL) continue
        val printed = Paint(color = base, rough = if (card) .55f else .34f, coat = if (card) .1f else .55f)
        val paint = when (part) {
            Surface.BODY -> Paint(color = if (card) base else s.plastic, rough = if (card) .6f else .36f, coat = if (card) 0f else .2f)
            Surface.FRONT -> if (art) Paint("front:${item.name}", color = base, rough = printed.rough, coat = printed.coat, glow = if (s.kind == CaseKind.MARQUEE) .55f else 0f) else printed
            Surface.SPINE -> Paint("spine:${item.name}", color = base, rough = printed.rough, coat = printed.coat)
            Surface.BACK -> printed
            Surface.GLASS -> Paint(coat = 1f, rough = .05f)
        }
        val key = "$id:$part"
        out.add(Solid(key, mesh(key) { CaseMesh.build(s).getValue(part) }, paint, model, if (part == Surface.GLASS) Kind.GLASS else Kind.SOLID))
    }
}

private fun contact(s: CaseSpec, at: Placed, y: Float) = Solid("contact", contactMesh, Paint(color = 0x9A000000.toInt()),
    Mat4.translate(at.x, y + .003f, at.z) * Mat4.rotateY(at.yaw) * Mat4.scale(s.w / 100 + .22f, 1f, s.d / 100 + .26f), Kind.CONTACT)

/** The shelves: what is chosen, how far it is pulled out, and where the camera is. */
class ShelfScene(private val shelves: List<ShelfItems>) {
    private val layout = ShelfLayout(shelves.map { s -> Shelf(s.name, s.items.map { it.spec }, s.faceOut) })
    val camera = ShelfCamera()
    var shelf = 0; private set
    var index = 0; private set
    var open = 1f

    fun select(shelf: Int, index: Int) { this.shelf = shelf; this.index = index }
    val chosen: Item? get() = shelves[shelf].items.getOrNull(index)
    fun aimX() = if (chosen == null) 0f else layout.place(shelf, index).x
    fun aimY() = layout.boardY(shelf) + .12f

    fun build(aspect: Float, night: Float, time: Float): Scene {
        val x = camera.x; val y = camera.y
        val out = ArrayList<Solid>()
        // A narrow picture steps back so the chosen case still fits
        val back = if (aspect < 1f) 1 / aspect else 1f
        val dist = ShelfCamera.DISTANCE * back
        val halfH = tan(FOV / 2) * (dist - ShelfLayout.WALL_Z); val halfW = halfH * aspect + .3f
        out.add(wall(x, y, ShelfLayout.WALL_Z))
        for (i in shelves.indices) {
            val top = layout.boardY(i)
            if (top > y + halfH + .6f || top < y - halfH - 3f) continue
            out.addAll(board(x, top, ShelfLayout.EDGE_Z, i))
            for (k in layout.visible(i, x, halfW)) {
                val item = shelves[i].items[k]; val mine = i == shelf && k == index
                val p = layout.place(i, k, if (i == shelf) index else -1, open)
                case(item, Mat4.translate(p.x, p.y, p.z) * Mat4.rotateY(p.yaw), shelves[i].faceOut || mine, out)
                out.add(contact(item.spec, p, top))
            }
        }
        val eye = floatArrayOf(x, y + ShelfCamera.LIFT, dist)
        return Scene(out, Mat4.lookAt(eye, floatArrayOf(x, y, 0f)), Mat4.perspective(FOV, aspect, 1f, 60f), eye, floatArrayOf(x, y, 0f), night, time)
    }
}

/** One case close up on a ledge, a little left of the middle so words fit beside it. */
fun heroScene(item: Item, yaw: Float, aspect: Float, night: Float, time: Float): Scene {
    val out = ArrayList<Solid>(); val s = item.spec
    val floor = -1.15f; val size = (2.05f / (maxOf(s.h, s.w * .92f) / 100)).coerceAtMost(1.9f)
    val left = if (aspect >= 1.2f) -1.05f * (aspect / 1.333f) else 0f
    out.add(wall(0f, 0f, ShelfLayout.WALL_Z)); out.addAll(board(0f, floor, 2.1f, 0))
    val at = Mat4.translate(left, floor, .35f) * Mat4.rotateY(yaw)
    case(item, at * Mat4.scale(size), true, out)
    out.add(Solid("contact", contactMesh, Paint(color = 0x9A000000.toInt()), at * Mat4.translate(0f, .003f, 0f) * Mat4.scale(s.w / 100 * size + .3f, 1f, s.d / 100 * size + .36f), Kind.CONTACT))
    val dist = if (aspect < 1f) 7.6f / aspect else 7.6f
    val eye = floatArrayOf(0f, .55f, dist)
    return Scene(out, Mat4.lookAt(eye, floatArrayOf(0f, -.02f, 0f)), Mat4.perspective(FOV, aspect, 1f, 60f), eye, floatArrayOf(0f, 0f, 0f), night, time)
}

/** The way to the light the shadows come from (the same numbers as SUN and LAMP in the shader). */
fun lightDirection(night: Float) = if (night < .5f) floatArrayOf(-.5376f, .5843f, .6077f) else floatArrayOf(0f, .7682f, .6402f)

/** What the light sees: used to draw the shadow map and to read it. */
fun Scene.lightMatrix(): Mat4 {
    val l = lightDirection(night)
    return Mat4.ortho(-7f, 7f, -6f, 6f, 1f, 30f) * Mat4.lookAt(FloatArray(3) { focus[it] + l[it] * 14f }, focus)
}
