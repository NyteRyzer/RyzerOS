package com.ryzer.os

import android.os.SystemClock
import com.ryzer.os.room.*
import com.ryzer.os.room.Item
import kotlin.math.abs
import kotlin.math.exp

/** Everything the 3D picture of Home needs to know. Made by Home, read by the drawing thread, never changed. */
class RoomState(
    /** Counts up when [shelves] is another list. */
    val version: Int, val shelves: List<ShelfItems>, val row: Int, val index: Int,
    /** What stands on the top screen, and how far a finger has turned it. */
    val hero: Item?, val yaw: Float,
    val night: Float, val insetTop: Float, val insetBottom: Float,
    /** Close to the chosen phone or tablet. */
    val zoom: Boolean,
    /** One tall screen that stands in for two. */
    val split: Boolean, val swapped: Boolean,
    /** Animations are off: everything is where it belongs at once. */
    val still: Boolean,
    /** A game is being started. */
    val play: Playing? = null,
    /** The chosen case shows its back, with a list beside it. */
    val turned: Boolean = false,
    /** The picture on the back of the chosen case, when it can be seen. */
    val back: String? = null,
    /** What the room is made of. */
    val decor: Decor = Decor(),
    /** A list is open beside the shelves. */
    val aside: Boolean = false,
) {
    fun with(play: Playing? = null, turned: Boolean = false, back: String? = this.back, aside: Boolean = false) =
        RoomState(version, shelves, row, index, play?.item ?: hero, yaw, night, insetTop, insetBottom, zoom, split, swapped, still, play, turned, back, decor, aside)
}

/** Turns [RoomState] into pictures. Everything here runs on the drawing thread, except [state], [mainOn] and [pick]. */
class ShelfRoom(art: Pictures, start: Tier, private val auto: Boolean, private val onSlower: (Tier) -> Unit, private val onShown: (Int) -> Unit) : RoomSource, Pictures by art {
    @Volatile var state: RoomState? = null
    /** Which screen shows the shelves: 0 = the one the app runs on, 1 = the second. */
    @Volatile var mainOn = 0
    @Volatile private var scene: ShelfScene? = null

    private val governor = QualityGovernor(start)
    private var shown: RoomState? = null
    private var shownOn = 0
    private var aspect = 4 / 3f
    private var framed = false      // the shape of the picture is known
    private var night = 0f
    private var yaw = 0f
    private var spin = 0f           // the same for the case on the shelf, when no other screen shows it
    private var back: String? = null
    private var time = 0f
    private var sunAt = 0f
    private var moving = false
    private var screens = 1
    override fun screens(ids: Set<Int>) { screens = ids.size }
    override val restMs get() = 500L
    override fun shown(id: Int) { if (shown != null) onShown(id) }

    /** The case at a point of the shelves' picture, 0..1 from the top left. */
    fun pick(x: Float, y: Float) = scene?.pick(x, y)

    override fun frame(dtMs: Float): Boolean {
        val s = state ?: return false
        val dt = (if (moving) dtMs else 16f).coerceAtMost(100f) / 1000
        if (moving && auto) { val t = governor.tier; governor.frame(dtMs); if (governor.tier != t) onSlower(governor.tier) }
        time += if (moving) dt else dtMs / 1000
        val before = shown
        var busy = s !== before || mainOn != shownOn
        if (s !== before) {
            Decor.now = s.decor
            var sc = scene
            if (sc == null || before == null || before.version != s.version) {
                val made = ShelfScene(s.shelves); made.insets(s.insetTop, s.insetBottom); made.select(s.row, s.index); made.zoom = s.zoom; made.turned = s.turned; made.aside = s.aside
                if (sc != null) made.goOnFrom(sc, aspect) else { made.aim(aspect); made.settle() }
                sc = made; scene = made
            }
            sc.insets(s.insetTop, s.insetBottom); sc.select(s.row, s.index); sc.zoom = s.zoom; sc.turned = s.turned; sc.aside = s.aside
            if (s.back != null) back = s.back else if (before != null && (before.row != s.row || before.index != s.index)) back = null
            sc.back = back; sc.aim(aspect)
            if (before == null) night = s.night
            if (before == null) yaw = REST + s.yaw else if (before.hero?.name != s.hero?.name) yaw = REST + s.yaw - SWING
            shown = s; shownOn = mainOn
        }
        shownOn = mainOn
        val sc = scene!!
        if (s.still) { sc.settle(); night = s.night; yaw = REST + s.yaw; spin = turn(s) }
        else {
            if (sc.step(dt)) busy = true
            if (sc.camera.step(dt)) busy = true
            if (night != s.night) { night += (s.night - night).coerceIn(-dt / FADE, dt / FADE); busy = true }
            val to = REST + s.yaw
            if (yaw != to) { yaw += (to - yaw) * (1 - exp(-9 * dt)); if (abs(to - yaw) < .002f) yaw = to; busy = true }
            val on = turn(s)
            if (spin != on) { spin += (on - spin) * (1 - exp(-9 * dt)); if (abs(on - spin) < .002f) spin = on; busy = true }
        }
        sc.spin = spin
        s.play?.let { p -> if (p.freeze == null) { val t = p.at(SystemClock.uptimeMillis()); if (if (p.backFrom != null) t > 0 else t < p.length + .1f) busy = true } }
        moving = busy
        if (time - sunAt > SUN_EVERY) { sunAt = time; return true }
        return busy
    }

    private fun turn(s: RoomState) = if (s.zoom || s.play != null || !s.turned && (screens > 1 || s.split)) 0f else s.yaw

    override fun views(surface: Int, w: Int, h: Int): List<RoomView> {
        val s = shown ?: return emptyList(); val sc = scene ?: return emptyList()
        val p = s.play; val now = SystemClock.uptimeMillis(); val up = !(s.split && s.swapped)     // the shelves are on the lower screen
        fun shelf(y: Int, h: Int): RoomView {
            val a = w.toFloat() / h
            if (a != aspect || !framed) { aspect = a; sc.aim(a); if (!framed) sc.settle() else sc.camera.settle(); framed = true }
            return RoomView(if (p == null) sc.build(a, night, time) else sc.play(p, now, playView(screens, s.split), up, a, night, time), 0, y, w, h)
        }
        fun hero(y: Int, h: Int) = RoomView(w.toFloat().div(h).let { a -> if (p == null) heroScene(s.hero, yaw, a, night, time, back = back) else consoleScene(p, now, s.hero, yaw, up, a, night, time) }, 0, y, w, h)
        return when {
            surface != mainOn -> listOf(hero(0, h))
            s.split -> if (s.swapped) listOf(shelf(0, h / 2), hero(h / 2, h - h / 2)) else listOf(hero(0, h / 2), shelf(h / 2, h - h / 2))
            else -> listOf(shelf(0, h))
        }
    }

    private companion object {
        const val REST = .42f       // the top screen's case is turned a little, so its side shows
        const val SWING = 1.1f      // and swings in from further round
        const val FADE = 1.2f       // seconds from day to night
        const val SUN_EVERY = 10f
    }
}
