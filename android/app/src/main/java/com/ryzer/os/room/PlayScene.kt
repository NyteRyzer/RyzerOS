package com.ryzer.os.room

import kotlin.math.*

/** How far each step has come, 0..1. */
class PlayPose(val forward: Float, val open: Float, val out: Float, val drop: Float, val leave: Float, val arrive: Float, val console: Float,
               val ready: Float, val insert: Float, val shut: Float, val near: Float, val fade: Float)

/** When what happens, in seconds. */
object PlayTiming {
    const val FULL = 2f
    const val SHORT = .8f
    /** The case snaps open. */
    const val SNAP = .15f
    /** The game is in. */
    const val CLICK = 1.62f
    /** Running backwards is this much faster. */
    const val BACK = 2.5f

    private fun ease(t: Float, from: Float, to: Float) = ((t - from) / (to - from)).coerceIn(0f, 1f).let { it * it * (3 - 2 * it) }

    fun pose(t: Float, short: Boolean) = if (short) PlayPose(ease(t, 0f, .35f), ease(t, .08f, .5f), ease(t, .4f, .75f), 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, ease(t, .6f, .8f))
        else PlayPose(ease(t, 0f, .45f), ease(t, .15f, .7f), ease(t, .7f, 1f), ease(t, .85f, 1.25f), ease(t, .86f, 1.2f), ease(t, 1.04f, 1.44f), ease(t, .75f, 1.25f),
            ease(t, .95f, 1.3f), ease(t, 1.4f, CLICK), ease(t, CLICK, 1.8f), ease(t, 1.7f, 2f), ease(t, 1.7f, 2f))
}

/** A game being started. [backFrom]: it couldn't be, so everything runs back from that moment. [freeze] holds one moment, for pictures. */
data class Playing(val item: Item, val system: String, val ext: String, val short: Boolean, val startedAt: Long,
                     val backFrom: Float? = null, val backAt: Long = 0, val freeze: Float? = null) {
    val length get() = if (short) PlayTiming.SHORT else PlayTiming.FULL
    fun at(now: Long): Float = freeze ?: backFrom?.let { (it - (now - backAt) / 1000f * PlayTiming.BACK).coerceAtLeast(0f) } ?: ((now - startedAt) / 1000f).coerceAtLeast(0f)
    fun back(from: Float, now: Long) = copy(backFrom = from.coerceAtMost(length), backAt = now, freeze = null)
}

/** Which part of the scene a picture shows. */
enum class PlayView { CASE, CONSOLE, BOTH }

/** What the shelf's picture shows: everything, unless there is another picture for the console. */
fun playView(screens: Int, split: Boolean) = if (screens > 1 || split) PlayView.CASE else PlayView.BOTH

/** A place, a turn and a size that can be mixed. */
private class Stand(val x: Float, val y: Float, val z: Float, val turn: Mat4, val size: Float) {
    fun matrix() = Mat4.translate(x, y, z) * turn * Mat4.scale(size)

    fun to(o: Stand, t: Float): Stand {
        if (t <= 0) return this; if (t >= 1) return o
        fun mix(a: Float, b: Float) = a + (b - a) * t
        return Stand(mix(x, o.x), mix(y, o.y), mix(z, o.z), turn * between(turn, o.turn, t), mix(size, o.size))
    }

    companion object {
        fun of(m: Mat4): Stand {
            val a = m.m; val s = sqrt(a[0] * a[0] + a[1] * a[1] + a[2] * a[2])
            return Stand(a[12], a[13], a[14], Mat4(FloatArray(16) { if (it < 12 && it % 4 < 3) a[it] / s else if (it == 15) 1f else 0f }), s)
        }

        /** Part [t] of the shortest turn from [a] to [b], seen from [a]. */
        private fun between(a: Mat4, b: Mat4, t: Float): Mat4 {
            fun r(i: Int, j: Int) = (0..2).sumOf { (a.m[i * 4 + it] * b.m[j * 4 + it]).toDouble() }.toFloat()     // row i, column j
            val angle = acos(((r(0, 0) + r(1, 1) + r(2, 2) - 1) / 2).coerceIn(-1f, 1f))
            if (angle < 1e-3f) return Mat4.identity()
            val n = if (angle < 3.1f) Mat4.unit(floatArrayOf(r(2, 1) - r(1, 2), r(0, 2) - r(2, 0), r(1, 0) - r(0, 1)))
                else FloatArray(3) { sqrt(max(0f, (r(it, it) + 1) / 2)) }.also { q ->      // half a turn: only the axis is known
                    val k = q.indices.maxByOrNull { q[it] }!!; for (i in 0..2) if (i != k && r(k, i) < 0) q[i] = -q[i] }.let(Mat4::unit)
            val c = cos(angle * t); val s = sin(angle * t); val (x, y, z) = n; val d = 1 - c
            return Mat4(floatArrayOf(c + x * x * d, y * x * d + z * s, z * x * d - y * s, 0f, x * y * d - z * s, c + y * y * d, z * y * d + x * s, 0f,
                x * z * d + y * s, y * z * d - x * s, c + z * z * d, 0f, 0f, 0f, 0f, 1f))
        }
    }
}

private const val STAGE = 7.6f       // how far the camera stands from the middle of the stage
private const val EYE = .55f         // and how high
private const val FLOOR = -1.15f
internal val sheet = picture(-1f, 1f, -1f, 1f, 0f, 0f, 0f, 1f, 1f)
private val plank = CaseMesh.box(9f, .16f, 3.6f, .03f, 2)

/** A see-through black sheet over what is behind it. */
internal fun dim(dark: Float, at: Mat4) = Solid("sheet", { sheet }, Paint(color = (dark * 255).toInt() shl 24), at, Kind.DIM)

/**
 * The scene, laid out in front of a camera at (0, [EYE], [dist]). The top screen's camera really stands there; on the
 * shelf the whole stage is moved in front of the shelf's camera by [at].
 */
private class Stage(val p: Playing, now: Long, val aspect: Float, val up: Boolean, val dist: Float, val at: Mat4) {
    val t = p.at(now); val pose = PlayTiming.pose(t, p.short)
    val console = Consoles.of(p.system, p.ext); val media = Consoles.media(p.system, p.ext)
    val halfH = tan(FOV / 2) * dist; val halfW = halfH * aspect
    val out = ArrayList<Solid>()
    private val case = p.item.spec
    private val round = media.kind == Media.DISC || media.kind == Media.MINI_DISC

    /** The open case in the middle of the picture. */
    private val shown: Stand = run {
        val w = case.w / 100; val h = case.h / 100; val book = case.kind != CaseKind.CARDBOARD && case.kind != CaseKind.MARQUEE
        // An open lid stands towards you, so it looks bigger than it is
        val k = minOf(1.12f * halfH / h, (if (book) .98f else 1.5f) * halfW / w, 1.6f)
        Stand(if (book) w * k * .3f else 0f, -.02f - h * k / 2 - if (case.kind == CaseKind.CARDBOARD) .25f else 0f, .3f, Mat4.identity(), k)
    }

    /** [from]: where it stands on the shelf, or null if it isn't there. */
    fun case(from: Mat4?): Stand {
        val a = from?.let(Stand::of) ?: Stand(shown.x, -halfH - case.h / 100 - .6f, 1.2f, Mat4.identity(), 1f)
        val b = a.to(shown, pose.forward); val low = -(halfH * 1.35f + case.h / 100 * shown.size) * pose.drop
        val s = Stand(b.x, b.y + low, b.z, b.turn, b.size)
        if (pose.drop < 1f) {
            if (case.kind == CaseKind.MARQUEE) case(p.item, at * s.matrix(), true, out) else out += openCase(p.item, null, pose.open, 0f, at * s.matrix())
        }
        return s
    }

    private fun seated(s: Stand) = Stand.of(s.matrix() * OpenCase.seat(case, media, pose.out))
        .let { if (case.kind == CaseKind.MARQUEE) Stand(it.x, it.y, it.z + .1f, it.turn, max(.01f, it.size * pose.out)) else it }

    /** Just out of the picture at depth [z], over its top or under its bottom, for the game held upright. */
    private fun edge(z: Float, over: Boolean): Float {
        val middle = EYE - .57f * (dist - z) / dist; val half = tan(FOV / 2) * (dist - z)
        return if (over) middle + half * 1.06f + .15f else middle - half * 1.06f - .15f - media.h / 100 * shown.size
    }

    /** Out of its case and in the middle, on its way to the console. */
    private val held get() = shown.size.let { k -> Stand(0f, .2f - media.h / 200 * k, 1.7f, Mat4.identity(), k) }

    /** The game while it is still at its case; [stays]: the console is in the same picture. */
    fun gameAtCase(s: Stand, stays: Boolean) {
        val m = seated(s.let { Stand(shown.x * pose.forward + it.x * (1 - pose.forward), it.y + (halfH * 1.35f + case.h / 100 * shown.size) * pose.drop, it.z, it.turn, it.size) })
        if (stays) { game(m.to(held, pose.leave).to(inConsole(), pose.arrive)); return }
        val h = held
        if (pose.leave < 1f) game(m.to(Stand(h.x, edge(h.z, up), h.z, h.turn, h.size), pose.leave))
    }

    private val size = minOf(3.1f / (console.w / 100), 2f / (console.h / 100), 3f / (console.d / 100), 1.9f) * min(1f, halfW / 2.7f)
    private fun stand(): Mat4 = Mat4.translate((halfW * 1.35f + 2.6f) * (1 - pose.console), FLOOR, .1f) * Mat4.rotateY(console.yaw) * Mat4.scale(size)

    /** The console coming in from the right. */
    fun console() {
        if (pose.console <= 0f) return
        val c = stand(); val open = pose.ready * (1 - pose.shut)
        out += consoleSolids(console, p.item, open, pose.shut, at * c)
        out += Solid("contact", contactMesh, Paint(color = 0x9A000000.toInt()), at * c * Mat4.translate(0f, .004f / size, 0f) * Mat4.scale(console.w / 100 + .3f, 1f, console.d / 100 + .34f), Kind.CONTACT)
    }

    /** Where the console wants the game: in front of its slot, or on its way in. */
    private fun inConsole(): Stand {
        val c = Mat4.translate(0f, FLOOR, .1f) * Mat4.rotateY(console.yaw) * Mat4.scale(size); val open = pose.ready * (1 - pose.shut)
        val way = ConsoleMesh.from(console)
        val far = when (console.way) { Way.FRONT, Way.BACK -> media.h * .9f + 8; Way.TOP -> media.h * .65f + 12; else -> media.h * .4f + 22 } / 100 * (1 - pose.insert)
        // A disc turns once on its way in, and rides in on its tray
        val spin = if (round) Mat4.translate(0f, media.h / 200, 0f) * Mat4.rotateZ((1 - pose.insert) * 3f) * Mat4.translate(0f, -media.h / 200, 0f) else Mat4.identity()
        return Stand.of(c * Mat4.translate(way[0] * far, way[1] * far, way[2] * far) * (if (console.way == Way.TRAY) ConsoleMesh.moving(console, open) else Mat4.identity()) * ConsoleMesh.slot(console, media) * spin)
    }

    /** The game coming in from the other screen. */
    fun gameFromOutside() {
        if (pose.arrive <= 0f) return
        val there = inConsole(); val e = pose.arrive
        val a = Stand(there.x * .5f, edge(2.7f, !up), 2.7f, Mat4.identity(), shown.size); val s = a.to(there, e)
        // Round the front of the ledge instead of through it
        val bend = 2 * e * (1 - e); game(Stand(s.x, s.y + bend * (there.y - a.y) * .5f, s.z + bend * 1.5f, s.turn, s.size))
    }

    private fun game(s: Stand) { out += mediaSolids(media, p.item, at * s.matrix()) }

    fun plank(night: Float) { if (pose.console > 0f) out += Solid("board:play", { plank }, Paint(Decor.now.woodTex(false), Decor.now.woodTex(true), color = Decor.now.woodColor(), rough = .5f, coat = .12f, repeat = .17f), at * Mat4.translate(4.5f - console.w / 200 * size - .6f + (halfW * 1.35f + 3.4f) * (1 - pose.console), FLOOR - .16f, .1f)) }

    /** Darkens what is behind the stage. */
    fun dim(z: Float) { if (pose.forward > 0) out += dim(.45f * pose.forward, at * Mat4.translate(0f, 0f, z) * Mat4.scale(30f, 30f, 1f)) }
    fun fade(eye: FloatArray) { if (pose.fade > 0) out += Solid("sheet", { sheet }, Paint(color = ((pose.fade * 255).roundToInt() shl 24)), Mat4.translate(eye[0], eye[1], eye[2] - 1.5f) * Mat4.scale(9f, 9f, 1f), Kind.FADE) }
}

/** The shelf while a game is being started: its case comes out, opens, and the game leaves it. */
fun ShelfScene.play(p: Playing, now: Long, view: PlayView, up: Boolean, aspect: Float, night: Float, time: Float): Scene {
    if (p.at(now) <= 0f) return build(aspect, night, time)
    val here = chosen?.id == p.item.id; val back = build(aspect, night, time, without = here); val eye = back.eye
    val at = Mat4.translate(eye[0], eye[1] - EYE, eye[2] - STAGE)
    val s = Stage(p, now, aspect, up, STAGE, at); val both = view == PlayView.BOTH && !p.short
    s.dim(1.13f - (eye[2] - STAGE))
    val from = if (here) chosenAt?.let { Mat4.translate(-eye[0], EYE - eye[1], STAGE - eye[2]) * it } else null
    if (both) { s.plank(night); s.console() }
    s.gameAtCase(s.case(from), both || p.short)
    s.fade(eye)
    val f = s.pose.forward; val mid = at.point(0f, 0f, 0f)
    return zoomed(back, s, at.point(0f, FLOOR + .5f, 0f), if (both) s.pose.near else 0f, FloatArray(3) { back.focus[it] + (mid[it] - back.focus[it]) * f })
}

/** The other screen: the console takes the place of [hero], and the game comes in from the shelf's screen. */
fun consoleScene(p: Playing, now: Long, hero: Item?, yaw: Float, up: Boolean, aspect: Float, night: Float, time: Float): Scene {
    val dist = if (aspect < 1f) STAGE / aspect else STAGE; val s = Stage(p, now, aspect, up, dist, Mat4.identity())
    val gone = s.pose.console; val back = heroScene(if (gone < 1f) hero else null, yaw, aspect, night, time, -(s.halfW * 1.2f + 2f) * gone)
    if (!p.short) { s.console(); s.gameFromOutside() }
    s.fade(back.eye)
    return zoomed(back, s, floatArrayOf(0f, FLOOR + .5f, 0f), s.pose.near, back.focus)
}

/** Moves the camera towards [to] at the end. */
private fun zoomed(back: Scene, s: Stage, to: FloatArray, near: Float, focus: FloatArray): Scene {
    if (near <= 0f) return Scene(back.solids + s.out, back.view, back.projection, back.eye, focus, back.night, back.time)
    val eye = FloatArray(3) { back.eye[it] + (to[it] - back.eye[it]) * .3f * near }
    val moved = s.out.map { if (it.kind == Kind.FADE) Solid(it.meshKey, it.mesh, it.paint, Mat4.translate(eye[0] - back.eye[0], eye[1] - back.eye[1], eye[2] - back.eye[2]) * it.model, it.kind) else it }
    val aim = FloatArray(3) { back.eye[it] - back.view.m[2 + it * 4] * STAGE }; val look = FloatArray(3) { aim[it] + (to[it] - aim[it]) * near }
    return Scene(back.solids + moved, Mat4.lookAt(eye, look), back.projection, eye, focus, back.night, back.time)
}
