package com.ryzer.os.room

import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

/** A 4x4 matrix, column by column, the way OpenGL reads it. */
class Mat4(val m: FloatArray) {
    operator fun times(o: Mat4): Mat4 {
        val r = FloatArray(16)
        for (c in 0..3) for (i in 0..3) r[c * 4 + i] = m[i] * o.m[c * 4] + m[4 + i] * o.m[c * 4 + 1] + m[8 + i] * o.m[c * 4 + 2] + m[12 + i] * o.m[c * 4 + 3]
        return Mat4(r)
    }

    fun point(x: Float, y: Float, z: Float): FloatArray {
        val w = m[3] * x + m[7] * y + m[11] * z + m[15]
        return FloatArray(3) { (m[it] * x + m[4 + it] * y + m[8 + it] * z + m[12 + it]) / w }
    }

    companion object {
        private fun of(vararg v: Float) = Mat4(v)
        fun identity() = of(1f, 0f, 0f, 0f, 0f, 1f, 0f, 0f, 0f, 0f, 1f, 0f, 0f, 0f, 0f, 1f)
        fun translate(x: Float, y: Float, z: Float) = of(1f, 0f, 0f, 0f, 0f, 1f, 0f, 0f, 0f, 0f, 1f, 0f, x, y, z, 1f)
        fun scale(s: Float) = scale(s, s, s)
        fun scale(x: Float, y: Float, z: Float) = of(x, 0f, 0f, 0f, 0f, y, 0f, 0f, 0f, 0f, z, 0f, 0f, 0f, 0f, 1f)
        fun rotateX(a: Float): Mat4 { val c = cos(a); val s = sin(a); return of(1f, 0f, 0f, 0f, 0f, c, s, 0f, 0f, -s, c, 0f, 0f, 0f, 0f, 1f) }
        fun rotateY(a: Float): Mat4 { val c = cos(a); val s = sin(a); return of(c, 0f, -s, 0f, 0f, 1f, 0f, 0f, s, 0f, c, 0f, 0f, 0f, 0f, 1f) }
        fun rotateZ(a: Float): Mat4 { val c = cos(a); val s = sin(a); return of(c, s, 0f, 0f, -s, c, 0f, 0f, 0f, 0f, 1f, 0f, 0f, 0f, 0f, 1f) }

        /** [fovY] in radians. */
        fun perspective(fovY: Float, aspect: Float, near: Float, far: Float): Mat4 {
            val f = 1 / tan(fovY / 2)
            return of(f / aspect, 0f, 0f, 0f, 0f, f, 0f, 0f, 0f, 0f, (far + near) / (near - far), -1f, 0f, 0f, 2 * far * near / (near - far), 0f)
        }

        fun ortho(l: Float, r: Float, b: Float, t: Float, n: Float, f: Float) = of(
            2 / (r - l), 0f, 0f, 0f, 0f, 2 / (t - b), 0f, 0f, 0f, 0f, -2 / (f - n), 0f,
            -(r + l) / (r - l), -(t + b) / (t - b), -(f + n) / (f - n), 1f)

        /** Looks from [eye] to [target] with up being up. */
        fun lookAt(eye: FloatArray, target: FloatArray): Mat4 {
            val z = unit(FloatArray(3) { eye[it] - target[it] })
            val x = unit(floatArrayOf(z[2], 0f, -z[0]))
            val y = floatArrayOf(z[1] * x[2] - z[2] * x[1], z[2] * x[0] - z[0] * x[2], z[0] * x[1] - z[1] * x[0])
            fun d(a: FloatArray) = -(a[0] * eye[0] + a[1] * eye[1] + a[2] * eye[2])
            return of(x[0], y[0], z[0], 0f, x[1], y[1], z[1], 0f, x[2], y[2], z[2], 0f, d(x), d(y), d(z), 1f)
        }

        fun unit(v: FloatArray): FloatArray { val l = sqrt(v[0] * v[0] + v[1] * v[1] + v[2] * v[2]); return FloatArray(3) { v[it] / l } }
    }
}

/** 8 numbers a corner: position, normal, picture position (0,0 = top left). */
class MeshData(val vertices: FloatArray, val indices: ShortArray)

enum class Surface { BODY, FRONT, BACK, SPINE, GLASS }

/** The same shape somewhere else. [m] may move and turn it, not stretch it. */
fun MeshData.moved(m: Mat4): MeshData {
    val v = vertices.copyOf(); val o = m.point(0f, 0f, 0f)
    for (i in v.indices step 8) {
        m.point(v[i], v[i + 1], v[i + 2]).copyInto(v, i)
        val n = m.point(vertices[i + 3], vertices[i + 4], vertices[i + 5]); for (k in 0..2) v[i + 3 + k] = n[k] - o[k]
    }
    return MeshData(v, indices)
}

/** Collects triangles. */
internal class Builder {
    private var v = FloatArray(1024); private var n = 0
    private val ix = ArrayList<Short>()

    fun corner(p: FloatArray, nx: Float, ny: Float, nz: Float, u: Float, t: Float): Int {
        if (n + 8 > v.size) v = v.copyOf(v.size * 2)
        v[n] = p[0]; v[n + 1] = p[1]; v[n + 2] = p[2]; v[n + 3] = nx; v[n + 4] = ny; v[n + 5] = nz; v[n + 6] = u; v[n + 7] = t
        n += 8
        return n / 8 - 1
    }

    fun quad(a: Int, b: Int, c: Int, d: Int) { for (i in intArrayOf(a, b, c, a, c, d)) ix.add(i.toShort()) }
    fun tri(a: Int, b: Int, c: Int) { ix.add(a.toShort()); ix.add(b.toShort()); ix.add(c.toShort()) }
    fun build() = MeshData(v.copyOf(n), ix.toShortArray())
}

object CaseMesh {
    private const val LIFT = 0.0015f   // prints sit just in front of the body, so the two never flicker

    /** Every part of a case, 1 unit = 100 mm, standing on y = 0 and centred on x and z. */
    fun build(spec: CaseSpec): Map<Surface, MeshData> {
        val w = spec.w / 100; val h = spec.h / 100; val d = spec.d / 100
        val out = LinkedHashMap<Surface, MeshData>()
        fun faces(front: FloatArray, edge: Float, z: Float = d / 2 + LIFT, spineW: Float = d - edge * 1.6f) {
            out[Surface.FRONT] = front(front[0], front[1], front[2], front[3], z)
            out[Surface.BACK] = back(-w / 2 + edge, w / 2 - edge, edge, h - edge, -d / 2 - LIFT)
            out[Surface.SPINE] = spine(-w / 2 - LIFT, spineW, edge, h - edge)
        }
        when (spec.kind) {
            CaseKind.CARDBOARD -> {
                out[Surface.BODY] = box(w, h, d, .008f, 1)
                faces(floatArrayOf(-w / 2 + .006f, w / 2 - .006f, .006f, h - .006f), .006f)
            }
            CaseKind.KEEP, CaseKind.CLAMSHELL -> {
                val e = if (spec.kind == CaseKind.KEEP) .03f else .036f
                out[Surface.BODY] = box(w, h, d, .032f, 2)
                faces(floatArrayOf(-w / 2 + e * .7f, w / 2 - e, e, h - e), e)
            }
            CaseKind.JEWEL -> {
                val hinge = .13f
                out[Surface.BODY] = merge(listOf(box(w - .004f, h - .004f, d * .8f, .01f, 1, 0f, .002f)) + (0 until 16).map { i ->
                    ridge(-w / 2 + hinge * .18f, -w / 2 + hinge * .72f, .05f + i * (h - .1f) / 16, (h - .1f) / 32, d * .4f)
                })
                faces(floatArrayOf(-w / 2 + hinge, w / 2 - .025f, .025f, h - .025f), .02f, d * .4f + LIFT, d * .7f)
                out[Surface.GLASS] = box(w, h, d, .008f, 1)
            }
            CaseKind.DEVICE -> {
                val e = Cases.BEZEL / 100
                out[Surface.BODY] = slab(w, h, d, .1f)
                faces(floatArrayOf(-w / 2 + e, w / 2 - e, e, h - e), .12f, spineW = d * .4f)
            }
            CaseKind.MARQUEE -> {
                out[Surface.BODY] = box(w, h, d, .02f, 1)
                faces(floatArrayOf(-w / 2 + .04f, w / 2 - .04f, .04f, h - .04f), .04f, spineW = d - .04f)
            }
        }
        return out
    }

    private fun quad(p: Array<FloatArray>, nx: Float, ny: Float, nz: Float) = Builder().run {
        val c = IntArray(4) { corner(p[it], nx, ny, nz, if (it == 1 || it == 2) 1f else 0f, if (it >= 2) 0f else 1f) }
        quad(c[0], c[1], c[2], c[3]); build()
    }

    // Corners go round from the picture's bottom left
    private fun front(x0: Float, x1: Float, y0: Float, y1: Float, z: Float) =
        quad(arrayOf(floatArrayOf(x0, y0, z), floatArrayOf(x1, y0, z), floatArrayOf(x1, y1, z), floatArrayOf(x0, y1, z)), 0f, 0f, 1f)
    private fun back(x0: Float, x1: Float, y0: Float, y1: Float, z: Float) =
        quad(arrayOf(floatArrayOf(x1, y0, z), floatArrayOf(x0, y0, z), floatArrayOf(x0, y1, z), floatArrayOf(x1, y1, z)), 0f, 0f, -1f)
    private fun spine(x: Float, width: Float, y0: Float, y1: Float) = (width / 2).let { q ->
        quad(arrayOf(floatArrayOf(x, y0, -q), floatArrayOf(x, y0, q), floatArrayOf(x, y1, q), floatArrayOf(x, y1, -q)), -1f, 0f, 0f)
    }

    /** A small raised rib, the grip pattern on a CD case's hinge. */
    internal fun ridge(x0: Float, x1: Float, y: Float, tall: Float, z: Float) = Builder().run {
        val mid = y + tall / 2; val out = z + .008f; val n = Mat4.unit(floatArrayOf(0f, .008f, tall / 2))
        fun side(ya: Float, za: Float, yb: Float, zb: Float, ny: Float) {
            val c = listOf(floatArrayOf(x0, ya, za), floatArrayOf(x1, ya, za), floatArrayOf(x1, yb, zb), floatArrayOf(x0, yb, zb)).map { corner(it, 0f, ny, n[2], 0f, 0f) }
            quad(c[0], c[1], c[2], c[3])
        }
        side(y, z, mid, out, -n[1]); side(mid, out, y + tall, z, n[1])
        build()
    }

    internal fun merge(parts: List<MeshData>): MeshData {
        val v = FloatArray(parts.sumOf { it.vertices.size }); val ix = ShortArray(parts.sumOf { it.indices.size }); var a = 0; var b = 0
        for (p in parts) { val base = a / 8; p.vertices.copyInto(v, a); for (i in p.indices) ix[b++] = (i + base).toShort(); a += p.vertices.size }
        return MeshData(v, ix)
    }

    /** A flat plate whose four corners are round when seen from the front, with softly rounded edges. */
    internal fun slab(w: Float, h: Float, d: Float, r: Float) = Builder().run {
        val steps = 6; val bevel = d * .22f
        // Outline from the front, anticlockwise: corner arcs, each point with its outward direction
        val rim = (0 until 4).flatMap { q ->
            val cx = (w / 2 - r) * (if (q == 0 || q == 3) 1 else -1); val cy = h / 2 + (h / 2 - r) * (if (q < 2) 1 else -1)
            (0..steps).map { i -> val a = (q + i / steps.toFloat()) * (Math.PI / 2).toFloat(); floatArrayOf(cx, cy, kotlin.math.cos(a), kotlin.math.sin(a)) }
        }
        fun ring(rad: Float, z: Float, nz: Float, side: Float) = rim.map { p -> corner(floatArrayOf(p[0] + p[2] * rad, p[1] + p[3] * rad, z), p[2] * side, p[3] * side, nz, 0f, 0f) }
        val soft = .7071f
        val rings = listOf(ring(r - bevel, d / 2, 1f, 0f), ring(r - bevel * .3f, d / 2 - bevel * .3f, soft, soft), ring(r, d / 2 - bevel, 0f, 1f),
            ring(r, -d / 2 + bevel, 0f, 1f), ring(r - bevel * .3f, -d / 2 + bevel * .3f, -soft, soft), ring(r - bevel, -d / 2, -1f, 0f))
        val n = rim.size
        for (k in 0 until rings.size - 1) for (i in 0 until n) { val j = (i + 1) % n; quad(rings[k][i], rings[k + 1][i], rings[k + 1][j], rings[k][j]) }
        val front = corner(floatArrayOf(0f, h / 2, d / 2), 0f, 0f, 1f, 0f, 0f); val back = corner(floatArrayOf(0f, h / 2, -d / 2), 0f, 0f, -1f, 0f, 0f)
        for (i in 0 until n) { val j = (i + 1) % n; tri(front, rings[0][i], rings[0][j]); tri(back, rings.last()[j], rings.last()[i]) }
        build()
    }

    /** Round about the upright axis, standing on y = 0; [hole]: the radius of a hole through it. The top shows the middle of a square picture. */
    fun cylinder(r: Float, h: Float, sides: Int, hole: Float = 0f): MeshData = Builder().run {
        fun ring(rad: Float, y: Float, side: Float, ny: Float) = IntArray(sides) { i ->
            val a = i * 2 * Math.PI.toFloat() / sides; val c = kotlin.math.cos(a); val s = kotlin.math.sin(a)
            corner(floatArrayOf(c * rad, y, s * rad), c * side, ny, s * side, .5f + c * rad / r / 2, .5f + s * rad / r / 2)
        }
        fun band(a: IntArray, b: IntArray) { for (i in 0 until sides) { val j = (i + 1) % sides; quad(a[i], b[i], b[j], a[j]) } }
        band(ring(r, 0f, 1f, 0f), ring(r, h, 1f, 0f))
        if (hole > 0) {
            band(ring(r, h, 0f, 1f), ring(hole, h, 0f, 1f)); band(ring(hole, h, -1f, 0f), ring(hole, 0f, -1f, 0f)); band(ring(hole, 0f, 0f, -1f), ring(r, 0f, 0f, -1f))
        } else {
            val top = corner(floatArrayOf(0f, h, 0f), 0f, 1f, 0f, .5f, .5f); val low = corner(floatArrayOf(0f, 0f, 0f), 0f, -1f, 0f, .5f, .5f)
            val a = ring(r, h, 0f, 1f); val b = ring(r, 0f, 0f, -1f)
            for (i in 0 until sides) { val j = (i + 1) % sides; tri(top, a[j], a[i]); tri(low, b[i], b[j]) }
        }
        build()
    }

    fun roundedBox(w: Float, h: Float, d: Float, r: Float, steps: Int) = box(w, h, d, r, steps)

    /** A box with rounded edges standing on [y0]; its texture is laid flat on every side, 1 unit = one picture. */
    internal fun box(w: Float, h: Float, d: Float, r: Float, steps: Int, x0: Float = 0f, y0: Float = 0f, z0: Float = 0f): MeshData {
        val half = floatArrayOf(w / 2, h / 2, d / 2)
        val rr = min(r, min(half[0], min(half[1], half[2])) * .98f)
        val b = Builder()
        for (axis in 0..2) for (side in intArrayOf(-1, 1)) {
            // u and v run so that u x v points out of this side
            val u = if (side > 0) (axis + 1) % 3 else (axis + 2) % 3
            val v = if (side > 0) (axis + 2) % 3 else (axis + 1) % 3
            fun line(q: Float) = FloatArray(2 * (steps + 1)) { i -> if (i <= steps) -q + rr * i / steps else q - rr * (2 * steps + 1 - i) / steps }
            val us = line(half[u]); val vs = line(half[v])
            val ids = Array(vs.size) { j -> IntArray(us.size) { i ->
                val c = FloatArray(3); c[axis] = half[axis] * side; c[u] = us[i]; c[v] = vs[j]
                val inner = FloatArray(3) { c[it].coerceIn(-half[it] + rr, half[it] - rr) }
                val n = Mat4.unit(FloatArray(3) { c[it] - inner[it] })
                val p = floatArrayOf(inner[0] + n[0] * rr + x0, inner[1] + n[1] * rr + half[1] + y0, inner[2] + n[2] * rr + z0)
                val (s, t) = when (axis) { 0 -> p[2] to p[1]; 1 -> p[0] to p[2]; else -> p[0] to p[1] }
                b.corner(p, n[0], n[1], n[2], s, -t)
            } }
            for (j in 0 until vs.size - 1) for (i in 0 until us.size - 1) b.quad(ids[j][i], ids[j][i + 1], ids[j + 1][i + 1], ids[j + 1][i])
        }
        return b.build()
    }
}
