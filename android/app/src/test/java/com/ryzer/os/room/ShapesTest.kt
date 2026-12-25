package com.ryzer.os.room

import org.junit.Assert.*
import org.junit.Test

class ShapesTest {
    private val round = Outline.rect(200f, 100f, 20f)
    private val wedge = Outline.of(0f, 0f, 3f, 100f, 0f, 3f, 100f, 20f, 6f, 40f, 30f, 12f, 30f, 60f, 5f, 0f, 60f, 5f)   // with a corner that goes inwards

    /** Six times what it holds: only right for a shape without holes whose faces all point outwards. */
    private fun volume(m: MeshData): Float { val c = m.corners(); var v = 0f
        for (t in m.indices.indices step 3) { val (a, b, d) = (0..2).map { c[m.indices[t + it].toInt()] }
            v += a[0] * (b[1] * d[2] - b[2] * d[1]) - a[1] * (b[0] * d[2] - b[2] * d[0]) + a[2] * (b[0] * d[1] - b[1] * d[0]) }
        return v / 6 }

    @Test fun a_pushed_out_outline_is_closed_and_faces_outwards_whichever_way_it_points() {
        for ((n, o) in listOf("round" to round, "wedge" to wedge)) for (axis in Axis.values()) for (b in listOf(0f, 2.5f)) {
            val m = Shapes.push(o, axis, Shapes.edge(0f, 50f, b, b)); assertFacesPointOutwards("$n $axis $b", m)
            val box = bounds(listOf(m)); val size = (0..2).map { box[it + 3] - box[it] }.sorted()
            assertEquals("$n $axis thick", .5f, size[0], .001f); assertTrue("$n $axis holds something", volume(m) > size[0] * size[1] * size[2] * .5f)
        }
    }

    @Test fun flat_sides_look_flat() {
        val m = Shapes.push(round, Axis.UP, Shapes.edge(0f, 50f, 3f, 3f))
        for (c in m.corners()) if (c[1] > .4999f) assertEquals(1f, c[4], .001f)
        assertTrue(m.corners().filter { it[1] in .1f..(.4f) }.all { kotlin.math.abs(it[4]) < .15f })
    }

    @Test fun a_ring_has_a_hole() {
        val r = Shapes.ring(round, 5f, Axis.FRONT, 0f, 3f); assertFacesPointOutwards("ring", r)
        assertTrue(r.corners().none { kotlin.math.abs(it[0]) < .9f && kotlin.math.abs(it[1]) < .4f })
    }
}
