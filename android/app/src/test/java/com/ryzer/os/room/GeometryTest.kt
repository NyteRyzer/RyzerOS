package com.ryzer.os.room

import org.junit.Assert.*
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs

class GeometryTest {
    private val ids = listOf("ps2", "nds", "psp", "psx", "saturn", "genesis", "snes", "gba", "dos", "arcade")
    private fun MeshData.v(i: Int) = vertices.copyOfRange(i * 8, i * 8 + 8)
    private fun MeshData.count() = vertices.size / 8

    @Test fun perspective_puts_the_target_in_the_middle() {
        val m = Mat4.perspective(.5f, 1.3f, .1f, 60f) * Mat4.lookAt(floatArrayOf(1f, 2f, 9f), floatArrayOf(3f, -1f, 0f))
        val p = m.point(3f, -1f, 0f)
        assertEquals(0f, p[0], 1e-4f); assertEquals(0f, p[1], 1e-4f); assertTrue(p[2] in -1f..1f)
    }

    @Test fun quarter_turn_shows_the_spine() {
        val p = Mat4.rotateY((PI / 2).toFloat()).point(-1f, 0f, 0f)   // the spine's side now faces the viewer
        assertEquals(1f, p[2], 1e-5f)
    }

    @Test fun case_stands_on_the_shelf() = ids.forEach { id ->
        val s = Cases.of(id); val all = CaseMesh.build(s).values.flatMap { m -> (0 until m.count()).map { m.v(it) } }
        assertEquals(id, 0f, all.minOf { it[1] }, 1e-3f)
        assertEquals(id, s.h / 100, all.maxOf { it[1] }, 1e-3f)
        assertEquals(id, s.w / 200, all.maxOf { abs(it[0]) }, 2.1e-3f)
        assertEquals(id, s.d / 200, all.maxOf { abs(it[2]) }, 2.1e-3f)
    }

    @Test fun triangles_face_outwards() = ids.forEach { id ->
        CaseMesh.build(Cases.of(id)).forEach { (k, m) ->
            for (t in m.indices.indices step 3) {
                val (a, b, c) = (0..2).map { m.v(m.indices[t + it].toInt()) }
                val e = FloatArray(3) { b[it] - a[it] }; val f = FloatArray(3) { c[it] - a[it] }
                val n = floatArrayOf(e[1] * f[2] - e[2] * f[1], e[2] * f[0] - e[0] * f[2], e[0] * f[1] - e[1] * f[0])
                for (q in listOf(a, b, c)) assertTrue("$id $k", n[0] * q[3] + n[1] * q[4] + n[2] * q[5] > 0)
            }
        }
    }

    @Test fun front_faces_forward_spine_faces_left() = ids.forEach { id ->
        val m = CaseMesh.build(Cases.of(id))
        m.getValue(Surface.FRONT).let { f -> repeat(f.count()) { assertArrayEquals(floatArrayOf(0f, 0f, 1f), f.v(it).copyOfRange(3, 6), 0f) } }
        m.getValue(Surface.SPINE).let { f -> repeat(f.count()) { assertArrayEquals(floatArrayOf(-1f, 0f, 0f), f.v(it).copyOfRange(3, 6), 0f) } }
    }

    @Test fun printed_faces_cover_the_whole_picture() = ids.forEach { id ->
        for (k in listOf(Surface.FRONT, Surface.SPINE, Surface.BACK)) {
            val f = CaseMesh.build(Cases.of(id)).getValue(k); val vs = (0 until f.count()).map { f.v(it) }
            assertEquals(0f, vs.minOf { it[6] }); assertEquals(1f, vs.maxOf { it[6] })
            assertEquals("top of the picture is up", 0f, vs.maxByOrNull { it[1] }!![7])
            assertEquals(1f, vs.minByOrNull { it[1] }!![7])
        }
    }

    @Test fun jewel_case_has_glass_and_a_hinge_strip() {
        val s = Cases.of("psx"); val m = CaseMesh.build(s)
        assertTrue(Surface.GLASS in m)
        val f = m.getValue(Surface.FRONT)
        assertTrue((0 until f.count()).minOf { f.v(it)[0] } >= -s.w / 200 + .1f)
    }

    @Test fun a_case_stays_under_700_triangles() = ids.forEach { id ->
        assertTrue(id, CaseMesh.build(Cases.of(id)).values.sumOf { it.indices.size / 3 } < 700)
    }
}
