package com.ryzer.os.room

import org.junit.Assert.*

val SYSTEMS = listOf("switch", "3ds", "wiiu", "wii", "gc", "ps2", "psvita", "nds", "psp", "dreamcast", "saturn", "n64", "psx", "gba", "gbc", "gb",
    "snes", "nes", "genesis", "segacd", "mastersystem", "gamegear", "pce", "arcade", "atari2600", "ngpc", "dos")

fun MeshData.corners() = (0 until vertices.size / 8).map { vertices.copyOfRange(it * 8, it * 8 + 8) }

fun assertFacesPointOutwards(what: String, m: MeshData) {
    val all = m.corners()
    for (t in m.indices.indices step 3) {
        val (a, b, c) = (0..2).map { all[m.indices[t + it].toInt()] }
        val e = FloatArray(3) { b[it] - a[it] }; val f = FloatArray(3) { c[it] - a[it] }
        val n = floatArrayOf(e[1] * f[2] - e[2] * f[1], e[2] * f[0] - e[0] * f[2], e[0] * f[1] - e[1] * f[0])
        for (q in listOf(a, b, c)) assertTrue(what, n[0] * q[3] + n[1] * q[4] + n[2] * q[5] > 0)
    }
}

/** Lowest and highest x, y, z of some shapes: x0, y0, z0, x1, y1, z1. */
fun bounds(parts: Collection<MeshData>, at: Mat4 = Mat4.identity()): FloatArray {
    val b = floatArrayOf(99f, 99f, 99f, -99f, -99f, -99f)
    for (m in parts) for (c in m.corners()) at.point(c[0], c[1], c[2]).forEachIndexed { i, x -> b[i] = minOf(b[i], x); b[i + 3] = maxOf(b[i + 3], x) }
    return b
}
