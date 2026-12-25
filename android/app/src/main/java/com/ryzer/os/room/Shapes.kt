package com.ryzer.os.room

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

/** Which way an outline is pushed: up from the ground, towards the viewer, or to the right. */
enum class Axis { UP, FRONT, SIDE }

/** A closed line round a shape, in millimetres. For [Axis.UP] y runs away from the viewer, for [Axis.SIDE] x runs towards the viewer. Points: x, y and the way out. */
class Outline internal constructor(val points: List<FloatArray>, internal val tight: Float) {
    fun at(dx: Float, dy: Float) = Outline(points.map { floatArrayOf(it[0] + dx, it[1] + dy, it[2], it[3]) }, tight)
    fun turned(a: Float): Outline { val c = cos(a); val s = sin(a); return Outline(points.map { floatArrayOf(it[0] * c - it[1] * s, it[0] * s + it[1] * c, it[2] * c - it[3] * s, it[2] * s + it[3] * c) }, tight) }
    fun grown(by: Float) = Outline(points.map { floatArrayOf(it[0] + it[2] * by, it[1] + it[3] * by, it[2], it[3]) }, tight + by)

    companion object {
        /** Corners as x, y, radius, in either direction; a corner may go inwards. */
        fun of(vararg v: Float): Outline {
            var c = v.toList().chunked(3); val n = c.size
            if ((0 until n).sumOf { i -> val a = c[i]; val b = c[(i + 1) % n]; (a[0] * b[1] - a[1] * b[0]).toDouble() } < 0) c = c.reversed()
            val out = ArrayList<FloatArray>(); var tight = 1e9f
            for (i in 0 until n) {
                val p = c[(i + n - 1) % n]; val q = c[i]; val r = c[(i + 1) % n]
                val la = hypot(q[0] - p[0], q[1] - p[1]); val lb = hypot(r[0] - q[0], r[1] - q[1])
                val ax = (q[0] - p[0]) / la; val ay = (q[1] - p[1]) / la; val bx = (r[0] - q[0]) / lb; val by = (r[1] - q[1]) / lb
                val turn = acos((ax * bx + ay * by).coerceIn(-1f, 1f)); if (turn < .01f) { out += floatArrayOf(q[0], q[1], ay, -ax); continue }
                val out1 = ax * by - ay * bx > 0                                        // an ordinary corner; else it goes inwards
                val back = min(q[2].coerceAtLeast(.2f) * tan(turn / 2), min(la, lb) * .495f); val rad = back / tan(turn / 2)
                if (out1) tight = min(tight, rad)
                val side = if (out1) 1f else -1f                                        // the middle of the round lies left of the way in
                val mx = q[0] - ax * back - ay * rad * side; val my = q[1] - ay * back + ax * rad * side
                val steps = ceil(turn / (PI / 2) * when { rad < 2.5f -> 2; rad < 9 -> 3; rad < 26 -> 5; else -> 8 }).toInt().coerceAtLeast(1)
                for (k in 0..steps) { val a = turn * k / steps * side; val nx = ay * cos(a) + ax * sin(a); val ny = -ax * cos(a) + ay * sin(a)
                    out += floatArrayOf(mx + nx * rad * side, my + ny * rad * side, nx, ny) }
            }
            return Outline(out, tight)
        }
        fun rect(w: Float, h: Float, r: Float) = of(-w / 2, -h / 2, r, w / 2, -h / 2, r, w / 2, h / 2, r, -w / 2, h / 2, r)
        /** Its own radius for the two upper and the two lower corners. */
        fun rect(w: Float, h: Float, top: Float, low: Float) = of(-w / 2, -h / 2, low, w / 2, -h / 2, low, w / 2, h / 2, top, -w / 2, h / 2, top)
        fun circle(r: Float, sides: Int = 28) = Outline(List(sides) { val a = 2 * PI.toFloat() * it / sides; floatArrayOf(cos(a) * r, sin(a) * r, cos(a), sin(a)) }, r)
    }
}

object Shapes {
    /** The way a side goes from [t0] to [t1], with round edges of [low] and [high]. [narrow]: how many times smaller the far end is. Each step: height, how far in, size. */
    fun edge(t0: Float, t1: Float, low: Float, high: Float, narrow: Float = 1f): List<FloatArray> {
        val out = ArrayList<FloatArray>(); val room = (t1 - t0) * .49f; val a = min(low, room); val b = min(high, room)
        fun size(t: Float) = 1 + (narrow - 1) * (t - t0) / (t1 - t0)
        fun steps(r: Float) = if (r < 1.5f) 1 else if (r < 5) 2 else 4
        if (a > 0) for (i in 0..steps(a)) { val q = (PI / 2 * i / steps(a)).toFloat(); val t = t0 + a * (1 - cos(q)); out += floatArrayOf(t, a * (1 - sin(q)), size(t)) } else out += floatArrayOf(t0, 0f, 1f)
        if (b > 0) for (i in 0..steps(b)) { val q = (PI / 2 * i / steps(b)).toFloat(); val t = t1 - b * (1 - sin(q)); out += floatArrayOf(t, b * (1 - cos(q)), size(t)) } else out += floatArrayOf(t1, 0f, narrow)
        return out
    }

    private fun place(axis: Axis, x: Float, y: Float, t: Float) = when (axis) {
        Axis.FRONT -> floatArrayOf(x / 100, y / 100, t / 100); Axis.UP -> floatArrayOf(x / 100, t / 100, -y / 100); Axis.SIDE -> floatArrayOf(t / 100, y / 100, x / 100) }

    private class Net { val at = ArrayList<FloatArray>(); val n = ArrayList<FloatArray>(); val fixed = ArrayList<Boolean>(); val tri = ArrayList<Int>()
        fun add(p: FloatArray, normal: FloatArray? = null): Int { at += p; n += normal ?: FloatArray(3); fixed += normal != null; return at.size - 1 }
        fun face(a: Int, b: Int, c: Int) {
            val p = at[a]; val q = at[b]; val r = at[c]; val e = FloatArray(3) { q[it] - p[it] }; val f = FloatArray(3) { r[it] - p[it] }
            val m = floatArrayOf(e[1] * f[2] - e[2] * f[1], e[2] * f[0] - e[0] * f[2], e[0] * f[1] - e[1] * f[0])
            if (m[0] * m[0] + m[1] * m[1] + m[2] * m[2] < 1e-14f) return
            tri += a; tri += b; tri += c
            for (k in intArrayOf(a, b, c)) if (!fixed[k]) for (i in 0..2) n[k][i] += m[i]      // big faces count for more, so flat sides look flat
        }
        fun build(): MeshData { val v = FloatArray(at.size * 8)
            for (i in at.indices) { at[i].copyInto(v, i * 8); val l = sqrt(n[i][0] * n[i][0] + n[i][1] * n[i][1] + n[i][2] * n[i][2]); if (l > 0) for (k in 0..2) v[i * 8 + 3 + k] = n[i][k] / l }
            return MeshData(v, ShortArray(tri.size) { tri[it].toShort() }) }
    }

    /** [o] pushed along [axis] with its sides going the [way] that [edge] makes. */
    fun push(o: Outline, axis: Axis, way: List<FloatArray>): MeshData {
        val net = Net(); val flip = axis == Axis.SIDE; val up = place(axis, 0f, 0f, 100f); val n = o.points.size
        // Sizes are measured from the middle of the outline
        val mx = (o.points.minOf { it[0] } + o.points.maxOf { it[0] }) / 2; val my = (o.points.minOf { it[1] } + o.points.maxOf { it[1] }) / 2
        val fit = min(1f, o.tight * .96f / way.maxOf { it[1] }.coerceAtLeast(.001f))      // no rounder than the tightest corner allows
        fun ring(s: FloatArray, normal: FloatArray?) = IntArray(n) { val p = o.points[it]; val inside = s[1] * fit
            net.add(place(axis, mx + (p[0] - p[2] * inside - mx) * s[2], my + (p[1] - p[3] * inside - my) * s[2], s[0]), normal?.copyOf()) }
        fun face(a: Int, b: Int, c: Int) = if (flip) net.face(a, c, b) else net.face(a, b, c)
        val down = FloatArray(3) { -up[it] }; val soft0 = way[0][1] > 0; val soft1 = way.last()[1] > 0
        val rings = way.mapIndexed { i, s -> ring(s, if (i == 0 && soft0) down else if (i == way.size - 1 && soft1) up else null) }
        for (k in 0 until rings.size - 1) for (i in 0 until n) { val j = (i + 1) % n; face(rings[k][i], rings[k][j], rings[k + 1][j]); face(rings[k][i], rings[k + 1][j], rings[k + 1][i]) }
        val lid = if (soft1) rings.last() else ring(way.last(), up); val foot = if (soft0) rings[0] else ring(way[0], down)
        for ((a, b, c) in fill(o.points)) { face(lid[a], lid[b], lid[c]); face(foot[a], foot[c], foot[b]) }
        return net.build()
    }

    /** A frame round [o], [wide] millimetres, from [t0] to [t1]. */
    fun ring(o: Outline, wide: Float, axis: Axis, t0: Float, t1: Float): MeshData {
        val net = Net(); val flip = axis == Axis.SIDE; val n = o.points.size; val soft = min(wide, t1 - t0) * .3f
        fun ring(out: Float, t: Float) = IntArray(n) { val p = o.points[it]; net.add(place(axis, p[0] + p[2] * out, p[1] + p[3] * out, t)) }
        val r = listOf(ring(wide, t0), ring(wide, t1 - soft), ring(wide - soft, t1), ring(soft, t1), ring(0f, t1 - soft), ring(0f, t0))
        for (k in 0 until r.size - 1) for (i in 0 until n) { val j = (i + 1) % n; val a = r[k][i]; val b = r[k][j]; val c = r[k + 1][j]; val d = r[k + 1][i]
            if (flip) { net.face(a, c, b); net.face(a, d, c) } else { net.face(a, b, c); net.face(a, c, d) } }
        return net.build()
    }

    /** Triangles that fill an outline, ear by ear. */
    private fun fill(p: List<FloatArray>): List<Triple<Int, Int, Int>> {
        val left = p.indices.toMutableList(); val out = ArrayList<Triple<Int, Int, Int>>()
        fun area(a: Int, b: Int, c: Int) = (p[b][0] - p[a][0]) * (p[c][1] - p[a][1]) - (p[b][1] - p[a][1]) * (p[c][0] - p[a][0])
        while (left.size > 2) {
            var best = -1; var size = -1f
            for (i in left.indices) {      // the fattest ear first
                val a = left[(i + left.size - 1) % left.size]; val b = left[i]; val c = left[(i + 1) % left.size]; val s = area(a, b, c)
                val longest = maxOf(hypot(p[a][0] - p[b][0], p[a][1] - p[b][1]), hypot(p[c][0] - p[b][0], p[c][1] - p[b][1]), hypot(p[a][0] - p[c][0], p[a][1] - p[c][1]))
                val fat = s / (longest * longest + 1e-6f)
                if (s > 1e-5f && fat > size && left.none { it != a && it != b && it != c && area(a, b, it) > -1e-4f && area(b, c, it) > -1e-4f && area(c, a, it) > -1e-4f }) { best = i; size = fat }
            }
            if (best < 0) { best = left.indices.minBy { i -> abs(area(left[(i + left.size - 1) % left.size], left[i], left[(i + 1) % left.size])) }; left.removeAt(best); continue }
            out += Triple(left[(best + left.size - 1) % left.size], left[best], left[(best + 1) % left.size]); left.removeAt(best)
        }
        return out
    }
}
