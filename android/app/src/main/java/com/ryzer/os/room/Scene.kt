package com.ryzer.os.room

import kotlin.math.*

/**
 * One game on a shelf. [id] names its pictures, so two games may share a name. [color]: its sides, if the cover is known.
 * [open]: its case lies open and empty, because the game is being played.
 */
class Item(val spec: CaseSpec, val name: String, val id: String = name, val color: Int? = null, val spineId: String = id, val open: Boolean = false,
           /** A thing on the desk, see [Desk], not a game. */
           val desk: String? = null,
           /** Its stickers, a letter each: f favourite, b beaten, n new. */
           val marks: String = "") {
    fun opened() = Item(spec, name, id, color, spineId, true, marks = marks)
    /** The colour of its cover, or of the poster that stands in for one. */
    val base get() = color ?: (PALETTES[posterStyle(name).palette][0] or (0xFF shl 24))
}
/** [console]: the system whose console stands before the first case. [label]: what the card on the shelf's edge says. */
class ShelfItems(val name: String, val items: List<Item>, val faceOut: Boolean, val console: String? = null, val label: String? = null)

/**
 * What a surface is made of. [tex] and [texNight] name pictures; the second fades in as the lamps come on.
 * [repeat]: pictures per unit. [coat]: the shine of a clear sleeve or lacquer. [glow]: lit from behind.
 */
class Paint(val tex: String? = null, val texNight: String? = null, val color: Int = 0xFFFFFFFF.toInt(), val rough: Float = .6f,
            val coat: Float = 0f, val repeat: Float = 1f, val shift: Float = 0f, val glow: Float = 0f)

/** DIM darkens what is behind it, FADE everything. */
enum class Kind { SOLID, GLASS, CONTACT, SHADE, DIM, FADE }

/** Something to draw. The same [meshKey] always means the same [mesh]. */
class Solid(val meshKey: String, val mesh: () -> MeshData, val paint: Paint, val model: Mat4, val kind: Kind = Kind.SOLID)

/** Everything one screen shows. [night] 0 = sun, 1 = lamps. [focus]: the point the shadows are sharpest around. */
class Scene(val solids: List<Solid>, val view: Mat4, val projection: Mat4, val eye: FloatArray, val focus: FloatArray, val night: Float, val time: Float)

const val WALL_HALF = 24f
/** Below this shape the list stands under a turned case instead of beside it. */
const val BESIDE = 1.1f
private const val TURNED = 1.3f        // how far a case comes forward to be turned around
private const val OPEN = .85f          // how far the case of the game you play stands open
private const val LID = .4f            // seconds to open or shut it
internal const val FOV = .5236f     // 30 degrees
private const val NEAREST = 1.1f       // how far forward a pulled case's front comes
private const val WALL_REPEAT = .22f
private const val WOOD_REPEAT = .17f

private val meshes = HashMap<String, MeshData>()
internal fun mesh(key: String, make: () -> MeshData): () -> MeshData = { synchronized(meshes) { meshes.getOrPut(key, make) } }

private fun flat(x0: Float, x1: Float, y0: Float, y1: Float, toUv: (Float, Float) -> Pair<Float, Float>, up: Boolean = false): MeshData {
    val v = FloatArray(32)
    listOf(x0 to y0, x1 to y0, x1 to y1, x0 to y1).forEachIndexed { i, (x, y) ->
        val (s, t) = toUv(x, y)
        floatArrayOf(x, if (up) 0f else y, if (up) -y else 0f, 0f, if (up) 1f else 0f, if (up) 0f else 1f, s, t).copyInto(v, i * 8)
    }
    return MeshData(v, shortArrayOf(0, 1, 2, 0, 2, 3))
}

private val wallMesh = mesh("wall") { flat(-WALL_HALF, WALL_HALF, -WALL_HALF, WALL_HALF, { x, y -> x to -y }) }
internal val contactMesh = mesh("contact") { flat(-.5f, .5f, -.5f, .5f, { x, y -> x + .5f to .5f - y }, up = true) }
private val shadeMesh = mesh("shade") { flat(-WALL_HALF, WALL_HALF, -1f, 0f, { x, y -> x to -y }) }

/** Moves something endless along with the camera in whole picture widths, so its pattern stays put. */
private fun snap(x: Float, repeat: Float) = floor(x * repeat) / repeat

internal fun wall(x: Float, y: Float, z: Float) = Solid("wall", wallMesh,
    Paint(Decor.now.wallTex(false), Decor.now.wallTex(true), color = Decor.now.lit(0f), rough = .92f, repeat = WALL_REPEAT), Mat4.translate(snap(x, WALL_REPEAT), snap(y, WALL_REPEAT), z))

internal fun board(x: Float, top: Float, front: Float, index: Int): List<Solid> {
    val deep = front - ShelfLayout.WALL_Z; val key = "board:$deep"
    return listOf(
        Solid(key, mesh(key) { CaseMesh.roundedBox(WALL_HALF * 2, ShelfLayout.BOARD, deep, .025f, 2) },
            Paint(Decor.now.woodTex(false), Decor.now.woodTex(true), color = Decor.now.woodColor(), rough = .5f, coat = .12f, repeat = WOOD_REPEAT, shift = index * .37f),
            Mat4.translate(snap(x, WOOD_REPEAT), top - ShelfLayout.BOARD, front - deep / 2)),
        Solid("shade", shadeMesh, Paint(color = 0x60000000), Mat4.translate(x, top - ShelfLayout.BOARD, ShelfLayout.WALL_Z + .004f) * Mat4.scale(1f, .9f, 1f), Kind.SHADE))
}

/** A case. [art]: the front picture is worth loading (it can be seen); otherwise its base colour stands in. [back] names the picture of its back. */
internal fun case(item: Item, model: Mat4, art: Boolean, out: MutableList<Solid>, back: String? = null) {
    val s = item.spec; val id = "case:${s.kind}:${s.w}:${s.h}:${s.d}"
    val base = item.base
    val card = s.kind == CaseKind.CARDBOARD
    for (part in Surface.entries) {
        if (part == Surface.GLASS && s.kind != CaseKind.JEWEL) continue
        val printed = Paint(color = base, rough = if (card) .55f else .34f, coat = if (card) .1f else .55f)
        val paint = when (part) {
            Surface.BODY -> Paint(color = if (card) base else s.plastic, rough = if (card) .6f else .36f, coat = if (card) 0f else .2f)
            Surface.FRONT -> if (art) Paint("front:${item.id}", color = base, rough = printed.rough, coat = printed.coat, glow = if (s.kind == CaseKind.MARQUEE || s.kind == CaseKind.DEVICE) .55f else 0f) else printed
            Surface.SPINE -> if (s.kind == CaseKind.DEVICE) Paint(color = 0xFF17181B.toInt(), rough = .4f) else Paint("spine:${item.spineId}", color = base, rough = printed.rough, coat = printed.coat)
            Surface.BACK -> if (s.kind == CaseKind.DEVICE) Paint(color = s.plastic, rough = .5f) else if (back != null) Paint("back:$back", color = base, rough = printed.rough, coat = printed.coat) else printed
            Surface.GLASS -> Paint(coat = 1f, rough = .05f)
        }
        val key = "$id:$part"
        out.add(Solid(key, mesh(key) { CaseMesh.build(s).getValue(part) }, paint, model, if (part == Surface.GLASS) Kind.GLASS else Kind.SOLID))
    }
    stickers(item, model, out)
}

/** A round sticker. */
private val markMesh = mesh("mark") {
    val n = 28; val v = FloatArray((n + 1) * 8); val ix = ShortArray(n * 3)
    for (i in 0..n) {
        val a = 2 * PI.toFloat() * i / n; val x = if (i == n) 0f else cos(a); val y = if (i == n) 0f else sin(a)
        floatArrayOf(x, y, 0f, 0f, 0f, 1f, .5f + x / 2, .5f - y / 2).copyInto(v, i * 8)
        if (i < n) { ix[i * 3] = n.toShort(); ix[i * 3 + 1] = i.toShort(); ix[i * 3 + 2] = ((i + 1) % n).toShort() }
    }
    MeshData(v, ix)
}

/** [item]'s stickers: at the foot of its spine, and in the corner of its front. */
private fun stickers(item: Item, model: Mat4, out: MutableList<Solid>) {
    val s = item.spec; if (item.marks.isEmpty() || s.kind == CaseKind.DEVICE || s.kind == CaseKind.MARQUEE) return
    val w = s.w / 100; val d = s.d / 100; val big = (w * .075f).coerceIn(.05f, .1f); val small = (d * .4f).coerceAtMost(.075f)
    item.marks.forEachIndexed { i, m ->
        val paint = Paint("mark:$m", rough = .45f, coat = .3f)
        out += Solid("mark", markMesh, paint, model * Mat4.translate(w / 2 - big * 1.35f, big * (1.35f + i * 2.25f), d / 2 + .012f) * Mat4.scale(big, big, 1f))
        out += Solid("mark", markMesh, paint, model * Mat4.translate(-w / 2 - .006f, small * (1.35f + i * 2.25f), 0f) * Mat4.rotateY(-PI.toFloat() / 2) * Mat4.scale(small, small, 1f))
    }
}

/** A system's console on the shelf, no bigger than the room there. [right]: where it has to end. */
private class OnShelf(id: String, right: Float, private val board: Float, tall: Float) {
    private val spec = Consoles.of(id); private val yaw = if (spec.yaw > 1.5f) .42f else spec.yaw
    private val wide = (spec.w * cos(yaw) + spec.d * sin(yaw)) / 100; private val deep = (spec.w * sin(yaw) + spec.d * cos(yaw)) / 100
    private val size = minOf(minOf(1.15f, 1.75f / wide, 2f / deep), tall / (spec.h / 100))
    private val x = right - wide * size / 2; val left = right - wide * size
    private val item = Item(Cases.of(id), "", "console")
    fun solids(slid: Float): List<Solid> {
        val at = Mat4.translate(x + slid, board, .82f - deep * size / 2) * Mat4.rotateY(yaw) * Mat4.scale(size)
        return consoleSolids(spec, item, 0f, 0f, at) + Solid("contact", contactMesh, Paint(color = 0x9A000000.toInt()),
            at * Mat4.translate(0f, .004f / size, 0f) * Mat4.scale(spec.w / 100 + .3f, 1f, spec.d / 100 + .34f), Kind.CONTACT)
    }
}

private fun contact(s: CaseSpec, at: Placed, y: Float, dark: Float) = Solid("contact", contactMesh, Paint(color = (0x9A * dark).toInt() shl 24),
    Mat4.translate(at.x, y + .003f, at.z) * Mat4.rotateY(at.yaw) * Mat4.scale(s.w / 100 + .22f, 1f, s.d / 100 + .26f), Kind.CONTACT)

/** The shelves: what is chosen, how far it is pulled out, and where the camera is. */
class ShelfScene(private val shelves: List<ShelfItems>) {
    private val layout = ShelfLayout(shelves.map { s -> Shelf(s.name, s.items.map { it.spec }, s.faceOut) })
    val camera = ShelfCamera()
    var shelf = 0; private set
    var index = 0; private set
    /** The chosen place on every shelf. */
    private val places = IntArray(shelves.size)
    /** How far shelves have slid sideways: the others keep their chosen case right above or below the camera. */
    private val slid = FloatArray(shelves.size)
    /** Cases that are out, or on their way back: shelf and index to 0..1. */
    private val pulled = HashMap<Pair<Int, Int>, Float>()
    /** Cases that lie open, or are on their way there or back: shelf and picture name to 0..1. */
    private val lids = HashMap<Pair<Int, String>, Float>()
    private val openOnes = shelves.flatMapIndexed { i, s -> s.items.filter { it.open }.map { i to it.id } }.toSet()
    init { for (o in openOnes) lids[o] = 1f }

    fun select(shelf: Int, index: Int) {
        this.shelf = shelf; this.index = index; places[shelf] = index
        pulled.getOrPut(shelf to index) { 0f }
    }

    /** Moves cases out and back. Returns whether any still moves. */
    fun step(dt: Float): Boolean {
        val k = 1 - exp(-12 * dt); var moving = false
        val beside = if (aside) 1f else 0f
        if (away != beside) { away += (beside - away) * k; if (abs(beside - away) < .002f) away = beside; moving = true }
        val near = if (zoom) 1f else 0f
        if (close != near) { close += (near - close) * k; if (abs(near - close) < .002f) close = near; moving = true }
        for ((at, v) in pulled.toMap()) {
            val to = if (at.first == shelf && at.second == index) 1f else 0f
            val n = v + (to - v) * k
            if (abs(to - n) < .002f) { if (to == 0f) pulled.remove(at) else pulled[at] = 1f } else pulled[at] = n
            if (v != to) moving = true
        }
        val around = if (turned) 1f else 0f
        if (flip != around) { flip += (around - flip) * (1 - exp(-9 * dt)); if (abs(around - flip) < .002f) flip = around; moving = true }
        for ((at, v) in lids.toMap()) {
            val to = if (at in openOnes) 1f else 0f
            if (v != to) { val n = v + (to - v).coerceIn(-dt / LID, dt / LID); if (n == 0f) lids.remove(at) else lids[at] = n; moving = true }
        }
        return moving
    }

    private fun out(shelf: Int) = pulled.entries.filter { it.key.first == shelf }.associate { it.key.second to it.value }
    val chosen: Item? get() = shelves[shelf].items.getOrNull(index)

    private var top = 0f
    private var bottom = 0f
    /** The parts of the picture under bars, 0..1 of its height: cases stay clear of them. */
    fun insets(top: Float, bottom: Float) { this.top = top; this.bottom = bottom }

    /** A list stands on the right, or below on a narrow screen: the shelves move out of its way. */
    var aside = false
    private var away = 0f       // how far that has come, 0..1

    /** Close to the chosen phone or tablet, straight on, so its screen can be used. */
    var zoom = false
    private var close = 0f      // how far that has come, 0..1

    /** The camera stands before the chosen case and sees its back, beside room for a list. */
    var turned = false
    private var flip = 0f       // how far that has come, 0..1
    /** The picture on the back of the chosen case. */
    var back: String? = null
    /** How far the chosen case is turned by hand. */
    var spin = 0f

    /** Where a case stands, with what is being done to the chosen one. */
    private fun stand(shelf: Int, k: Int, pulled: Map<Int, Float>, flip: Float = this.flip): Placed {
        val p = layout.place(shelf, k, pulled)
        if (shelf != this.shelf || k != index) return Placed(shelf, k, p.x + slid[shelf], p.y, p.z, p.yaw)
        val s = shelves[shelf].items[k].spec; val yaw = p.yaw * (1 - close) * (1 - flip) + PI.toFloat() * flip + spin * (1 - close)
        // Turning takes room, so it comes forward first
        val reach = (s.w * abs(sin(yaw)) + s.d * abs(cos(yaw))) / 200 - s.d / 200
        if (shelves[shelf].items[k].desk != null) return Placed(shelf, k, p.x + slid[shelf], p.y, p.z, spin)
        val room = maxOf(flip.coerceAtMost(.5f) * 2 * TURNED, if (flip == 0f && spin == 0f) 0f else reach + (abs(spin) * 2).coerceAtMost(1f) * .5f)
        return Placed(shelf, k, p.x + slid[shelf], p.y, p.z + room, yaw)
    }

    private fun aimTurned(aspect: Float) {
        val s = chosen!!.spec; val w = s.w / 100; val h = s.h / 100; val side = aspect >= BESIDE; val foot = if (side) 1 - bottom else .5f
        // The picture's height at the case, so that it fits left of the list, or above it
        val v = maxOf(h / ((foot - top) * .9f), w / (aspect * if (side) .345f else .9f))
        val u = if (side) .218f else .5f; val p = stand(shelf, index, mapOf(index to 1f), 1f)
        camera.aim(p.x + (.5f - u) * v * aspect, p.y + h / 2 - (.5f - (top + foot) / 2) * v, p.z + s.d / 200 + v / (2 * tan(FOV / 2)), 0f)
    }

    private fun aimClose(aspect: Float) {
        val s = chosen!!.spec; val p = layout.place(shelf, index, index); val v = closeHeight(s, aspect, top, bottom)
        val middle = top + (1 - top - bottom) / 2
        camera.aim(slid[shelf] + p.x, p.y + s.h / 200 - (.5f - middle) * v, p.z + s.d / 200 + v / (2 * tan(FOV / 2)), 0f)
    }

    private var framedFor = emptyList<Any>()
    private var height = 0f
    private var distance = ShelfCamera.DISTANCE

    /**
     * Points the camera and carries on with the movement of [old], the same shelves before some covers were known.
     * When the chosen game isn't the same one, everything starts at rest.
     */
    fun goOnFrom(old: ShelfScene, aspect: Float) {
        if (old.shelves.size != shelves.size || old.shelf != shelf || old.index != index || old.chosen?.name != chosen?.name) { aim(aspect); settle(); return }
        for (i in shelves.indices) if (i != shelf) places[i] = old.places[i].coerceAtMost((shelves[i].items.size - 1).coerceAtLeast(0))
        pulled.clear(); for ((at, v) in old.pulled) if (at.second < shelves[at.first].items.size) pulled[at] = v
        old.slid.copyInto(slid); away = old.away; close = old.close; flip = old.flip
        for ((at, v) in old.lids) if (at !in openOnes) lids[at] = v
        for (at in openOnes) lids[at] = old.lids[at] ?: 0f
        aim(aspect)      // only now: the shelves stand where they stood
        camera.goOnFrom(old.camera)
    }

    /** Shows everything where it will end up. */
    fun settle() { step(99f); step(99f); camera.settle() }

    /** Points the camera at the chosen case, as close as the biggest case on its shelf allows. */
    fun aim(aspect: Float) {
        if (turned && chosen != null) { aimTurned(aspect); return }
        if (zoom && chosen != null) { aimClose(aspect); return }
        listOf(shelf, aspect, top, bottom, aside).let { if (it != framedFor) { framedFor = it; frame(aspect) } }
        camera.aim(slid[shelf] + if (chosen == null) 0f else layout.place(shelf, index).x, height, distance)
    }

    private fun frame(aspect: Float) {
        val bottom = if (aside && aspect < BESIDE) .6f else this.bottom
        val top = if (aside && aspect < BESIDE) 0f else this.top     // no tabs above it then
        val s = shelves[shelf].items; val board = layout.boardY(shelf)
        val tall = (s.maxOfOrNull { it.spec.h } ?: 0f) / 100; val wide = (s.maxOfOrNull { it.spec.w } ?: 0f) / 100
        // The board's front edge sits a little below the middle of what is left of the picture
        val line = top + (1 - top - bottom) * .6f
        fun heightFor(dist: Float): Float {   // the camera height that puts the board there
            var lo = board - 6; var hi = board + 6
            repeat(24) { val y = (lo + hi) / 2; if (across(y, dist, board - ShelfLayout.BOARD, ShelfLayout.EDGE_Z) > line) hi = y else lo = y }
            return (lo + hi) / 2
        }
        fun fits(dist: Float) = across(heightFor(dist), dist, board + tall, NEAREST) >= top && wide * 1.1f <= 2 * tan(FOV / 2) * (dist - NEAREST) * aspect
        var dist = ShelfCamera.DISTANCE
        while (dist < 30f && !fits(dist)) dist += .1f
        height = heightFor(dist); distance = dist
    }

    /** How far down the picture (0 top, 1 bottom) a point in front of the camera shows. */
    private fun across(camY: Float, dist: Float, y: Float, z: Float): Float {
        val p = (Mat4.perspective(FOV, 1f, 1f, 60f) * Mat4.lookAt(floatArrayOf(0f, camY + ShelfCamera.LIFT, dist), floatArrayOf(0f, camY, 0f))).point(0f, y, z)
        return (1 - p[1]) / 2
    }

    /** Where a case is in the picture, 0..1 from the top left. */
    class Rect(val shelf: Int, val index: Int, val left: Float, val top: Float, val right: Float, val bottom: Float, val near: Float)
    /** Every case of the last picture, the nearest first. Read by the touch screen's thread too. */
    @Volatile var rects = emptyList<Rect>(); private set
    fun pick(x: Float, y: Float): Pair<Int, Int>? = rects.firstOrNull { x >= it.left && x <= it.right && y >= it.top && y <= it.bottom }?.let { it.shelf to it.index }
    internal fun chosenRect() = rects.firstOrNull { it.shelf == shelf && it.index == index }

    private fun rect(vp: Mat4, p: Placed, s: CaseSpec, card: Mat4? = null): Rect {
        val at = vp * Mat4.translate(p.x, p.y, p.z) * Mat4.rotateY(p.yaw)
        var l = 9f; var t = 9f; var r = -9f; var b = -9f
        for (i in 0..7) at.point(s.w / 200 * if (i and 1 == 0) -1 else 1, if (i and 2 == 0) 0f else s.h / 100, s.d / 200 * if (i and 4 == 0) -1 else 1).let { q ->
            val u = (q[0] + 1) / 2; val v = (1 - q[1]) / 2
            l = minOf(l, u); r = maxOf(r, u); t = minOf(t, v); b = maxOf(b, v)
        }
        if (card != null) b = maxOf(b, (1 - (vp * card).point(0f, -Desk.CARD_H, 0f)[1]) / 2)
        return Rect(p.shelf, p.index, l, t, r, b, p.z)
    }

    /** Where the chosen case stands in the last picture. */
    internal var chosenAt: Mat4? = null; private set

    /** [without] the chosen case: it is on its way out. */
    fun build(aspect: Float, night: Float, time: Float, without: Boolean = false): Scene {
        chosenAt = null
        val x = camera.x; val y = camera.y
        val out = ArrayList<Solid>()
        val dist = camera.distance
        val eye = floatArrayOf(x, y + camera.lift, dist)
        val view = Mat4.lookAt(eye, floatArrayOf(x, y, 0f)); val move = if (aspect < BESIDE) 0f else away * .55f
        val projection = Mat4.translate(-move, 0f, 0f) * Mat4.perspective(FOV, aspect, 1f, 60f); val vp = projection * view
        val seen = ArrayList<Rect>()
        val halfH = tan(FOV / 2) * (dist - ShelfLayout.WALL_Z); val halfW = halfH * aspect * (1 + move) + .3f
        out.add(wall(x, y, ShelfLayout.WALL_Z))
        for (i in shelves.indices) {
            val top = layout.boardY(i)
            if (top > y + halfH + .6f || top < y - halfH - 3f) continue
            out.addAll(board(x, top, ShelfLayout.EDGE_Z, i))
            if (i != shelf) slid[i] = x - if (shelves[i].items.isEmpty()) 0f else layout.place(i, places[i]).x
            val pulledHere = out(i); val row = shelves[i]
            var from = layout.start(i, pulledHere)
            if (row.console != null && Consoles.known(row.console)) OnShelf(row.console, from - .24f, top, ((row.items.maxOfOrNull { it.spec.h } ?: 0f) / 100).coerceIn(1.2f, 1.9f)).let {
                from = it.left; if (from + slid[i] < x + halfW && from + slid[i] + 2f > x - halfW) out += it.solids(slid[i]) }
            if (row.label != null) {     // where the row begins, or as far left as can be seen
                val seenFrom = x - tan(FOV / 2) * (dist - ShelfLayout.EDGE_Z) * aspect * (1 - move) + .1f
                out += Solid("desk:card", cardMesh, Paint("card:${row.label}", color = 0xFFF1E8D4.toInt(), rough = .8f, glow = if (i == shelf) .35f else 0f),
                    Mat4.translate(maxOf(from + slid[i], seenFrom) + Desk.CARD_W / 2, top - .01f, ShelfLayout.EDGE_Z + .03f))
            }
            for (k in layout.visible(i, x - slid[i], halfW)) {
                val item = shelves[i].items[k]
                val p = stand(i, k, pulledHere); val mine = i == shelf && k == index
                val at = Mat4.translate(p.x, p.y, p.z) * Mat4.rotateY(p.yaw)
                if (mine) { chosenAt = at; if (without) continue }
                val lid = if (lids.isEmpty() || item.spec.kind == CaseKind.MARQUEE) 0f else lids[i to item.id] ?: 0f
                val card = item.desk?.let { Mat4.translate(p.x, top - .01f, ShelfLayout.EDGE_Z + .03f) }
                if (card != null) out += deskSolids(item, at, card, mine)
                else if (lid > 0) out += openCase(item, null, OPEN * lid * lid * (3 - 2 * lid), 0f, at)
                else case(item, at, shelves[i].faceOut || k in pulledHere, out, if (mine && (flip > 0 || spin != 0f)) back else null)
                out.add(contact(item.spec, p, top, if (mine) 1 - flip else 1f)); seen.add(rect(vp, p, item.spec, card))
            }
        }
        if (flip > 0) out += dim(.5f * flip, Mat4.translate(x, y, ShelfLayout.EDGE_Z + .02f) * Mat4.scale(30f, 30f, 1f))
        rects = seen.sortedByDescending { it.near }
        return Scene(out, view, projection, eye, floatArrayOf(x, y, 0f), night, time)
    }
}

/** One case close up on a ledge, a little left of the middle so words fit beside it. */
/** How much of the room's height fits in the picture when a device is close: its body is then just inside the bars. */
private fun closeHeight(s: CaseSpec, aspect: Float, top: Float, bottom: Float) = maxOf(s.h / 100 / ((1 - top - bottom) * .95f), s.w / 100 / (aspect * .95f))

/** Where the screen of a device is in the picture once the camera is close to it, 0..1 from the top left. */
fun deviceScreen(s: CaseSpec, aspect: Float, top: Float, bottom: Float): ShelfScene.Rect {
    val v = closeHeight(s, aspect, top, bottom); val middle = top + (1 - top - bottom) / 2
    val w = (s.w - 2 * Cases.BEZEL) / 200 / v / aspect; val h = (s.h - 2 * Cases.BEZEL) / 200 / v
    return ShelfScene.Rect(0, 0, .5f - w, middle - h, .5f + w, middle + h, 0f)
}

/** One case close up; without one, just the wall and the board. */
fun heroScene(item: Item?, yaw: Float, aspect: Float, night: Float, time: Float, shift: Float = 0f, back: String? = null): Scene {
    val out = ArrayList<Solid>(); val floor = -1.15f
    val dist = if (aspect < 1f) 7.6f / aspect else 7.6f; val eye = floatArrayOf(0f, .55f, dist)
    out.add(wall(0f, 0f, ShelfLayout.WALL_Z)); out.addAll(board(0f, floor, 2.1f, 0))
    fun scene() = Scene(out, Mat4.lookAt(eye, floatArrayOf(0f, -.02f, 0f)), Mat4.perspective(FOV, aspect, 1f, 60f), eye, floatArrayOf(0f, 0f, 0f), night, time)
    val s = (item ?: return scene()).spec; val size = (2.05f / (maxOf(s.h, s.w * .92f) / 100)).coerceAtMost(1.9f)
    val left = shift + if (aspect >= 1.2f) -1.05f * (aspect / 1.333f) else 0f
    val at = Mat4.translate(left, floor, .35f) * Mat4.rotateY(yaw)
    case(item, at * Mat4.scale(size), true, out, if (cos(yaw) < .3f) back else null)
    out.add(Solid("contact", contactMesh, Paint(color = 0x9A000000.toInt()), at * Mat4.translate(0f, .003f, 0f) * Mat4.scale(s.w / 100 * size + .3f, 1f, s.d / 100 * size + .36f), Kind.CONTACT))
    return scene()
}

/** The way to the light the shadows come from (the same numbers as SUN and LAMP in the shader). */
fun lightDirection(night: Float) = if (night < .5f) floatArrayOf(-.5376f, .5843f, .6077f) else floatArrayOf(0f, .7682f, .6402f)

/** What the light sees: used to draw the shadow map and to read it. */
fun Scene.lightMatrix(): Mat4 {
    val l = lightDirection(night)
    return Mat4.ortho(-7f, 7f, -6f, 6f, 1f, 30f) * Mat4.lookAt(FloatArray(3) { focus[it] + l[it] * 14f }, focus)
}
