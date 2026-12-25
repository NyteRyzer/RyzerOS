package com.ryzer.os.room

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

class Shelf(val name: String, val cases: List<CaseSpec>, val faceOut: Boolean)

/** Where a case stands: [x], [z] = its middle, [y] = the board. [yaw] 0 shows the front, a quarter turn the spine. */
class Placed(val shelf: Int, val index: Int, val x: Float, val y: Float, val z: Float, val yaw: Float)

class ShelfLayout(private val shelves: List<Shelf>) {
    /** Each shelf's case middles, left to right; a whole shelf is centred on 0. */
    private val middles = shelves.map { s ->
        var x = 0f
        val gap = if (s.faceOut) FACE_GAP else SPINE_GAP
        FloatArray(s.cases.size) { i -> val half = side(s, i) / 2; x += half; val m = x; x += half + gap; m }
            .also { m -> val shift = (x - gap) / 2; for (i in m.indices) m[i] -= shift }
    }
    private val boards = FloatArray(shelves.size).also { y ->
        for (i in 1 until y.size) y[i] = y[i - 1] - BOARD - HEADROOM - ((shelves[i].cases.maxOfOrNull { it.h } ?: MIN_HEIGHT) / 100).coerceAtLeast(MIN_HEIGHT / 100)
    }

    private fun side(s: Shelf, i: Int) = (if (s.faceOut) s.cases[i].w else s.cases[i].d) / 100

    /** The top of a shelf's board. */
    fun boardY(shelf: Int) = boards[shelf]

    /**
     * Where a case is while [selected] is pulled out, [open] 0..1 of the way: it turns its cover to you
     * and comes forward, and its neighbours make room.
     */
    fun place(shelf: Int, index: Int, selected: Int = -1, open: Float = 1f) = place(shelf, index, mapOf(selected to open))

    /** The same with several cases on their way out or back: [pulled] says how far each one is. */
    fun place(shelf: Int, index: Int, pulled: Map<Int, Float>): Placed {
        val s = shelves[shelf]; val c = s.cases[index]
        val turned = if (s.faceOut) 0f else QUARTER
        val mine = index in pulled; val open = pulled[index] ?: 0f
        val yaw = if (mine) turned * (1 - open) + (if (s.faceOut) TURN * open else 0f) else turned
        var x = middles[shelf][index]
        for ((other, far) in pulled) if (other in s.cases.indices && other != index) {
            val sel = s.cases[other]; val a = turned * (1 - far)
            val room = ((sel.w * cos(a) + sel.d * sin(a)) / 100 - side(s, other)) / 2 + PULLED_GAP * far
            x += if (index < other) -room else room
        }
        val deep = (c.w * sin(yaw) + c.d * cos(yaw)) / 200
        val z = if (s.faceOut) FACE_Z else FRONT_Z - deep
        return Placed(shelf, index, x, boards[shelf], if (mine) z + FORWARD * open else z, yaw)
    }

    /** Where the row begins, also while its cases make room for the [pulled] ones. */
    fun start(shelf: Int, pulled: Map<Int, Float>): Float {
        val s = shelves[shelf]; if (s.cases.isEmpty()) return 0f
        val turned = if (s.faceOut) 0f else QUARTER; var x = middles[shelf][0] - side(s, 0) / 2
        for ((k, far) in pulled) if (k in s.cases.indices) { val c = s.cases[k]; val a = turned * (1 - far); x -= ((c.w * cos(a) + c.d * sin(a)) / 100 - side(s, k)) / 2 + PULLED_GAP * far }
        return x
    }

    /** The cases that touch the stretch of shelf from [centreX] - [halfWidth] to [centreX] + [halfWidth]. */
    fun visible(shelf: Int, centreX: Float, halfWidth: Float): IntRange {
        val s = shelves[shelf]; val m = middles[shelf]
        fun first(test: (Int) -> Boolean): Int { var lo = 0; var hi = m.size; while (lo < hi) { val q = (lo + hi) / 2; if (test(q)) hi = q else lo = q + 1 }; return lo }
        val from = first { m[it] + side(s, it) / 2 >= centreX - halfWidth }
        val until = first { m[it] - side(s, it) / 2 > centreX + halfWidth }
        return from until until
    }

    companion object {
        const val BOARD = 0.2f        // thickness of a board
        const val WALL_Z = -1.6f
        const val EDGE_Z = 1.0f       // a board's front edge
        private const val HEADROOM = 0.42f
        private const val MIN_HEIGHT = 125f
        private const val FRONT_Z = 0.6f
        private const val FACE_Z = -0.1f
        private const val TURN = 0.34f          // a chosen case that already shows its cover turns a little
        private const val FORWARD = 0.45f
        private const val FACE_GAP = 0.18f
        private const val SPINE_GAP = 0.02f
        private const val PULLED_GAP = 0.1f
        private const val QUARTER = (PI / 2).toFloat()
    }
}
