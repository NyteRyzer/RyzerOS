package com.ryzer.os.room

import org.junit.Assert.*
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

class ShelfLayoutTest {
    private val ids = listOf("ps2", "nds", "psp", "psx", "saturn", "genesis", "snes", "gba", "dos", "arcade", "nes")
    private fun cases(n: Int, seed: Int = 1) = Random(seed).let { r -> List(n) { Cases.of(ids[r.nextInt(ids.size)]) } }
    private fun half(c: CaseSpec, p: Placed) = (c.w * abs(cos(p.yaw)) + c.d * abs(sin(p.yaw))) / 200

    private fun assertApart(cs: List<CaseSpec>, ps: List<Placed>) {
        for (i in 1 until ps.size) {
            val gap = (ps[i].x - half(cs[i], ps[i])) - (ps[i - 1].x + half(cs[i - 1], ps[i - 1]))
            assertTrue("gap $gap at $i", gap >= -1e-3f)
        }
    }

    @Test fun cases_never_overlap() {
        for (face in listOf(true, false)) {
            val cs = cases(200); val l = ShelfLayout(listOf(Shelf("a", cs, face)))
            assertApart(cs, cs.indices.map { l.place(0, it) })
        }
    }

    @Test fun selected_case_turns_and_comes_forward() {
        val cs = cases(40); val l = ShelfLayout(listOf(Shelf("a", cs, false)))
        val rest = l.place(0, 20); val sel = l.place(0, 20, selected = 20)
        assertEquals((PI / 2).toFloat(), rest.yaw, 1e-5f); assertEquals(0f, sel.yaw, 1e-5f)
        assertTrue(sel.z + cs[20].d / 200 > rest.z + cs[20].w / 200)
        assertEquals("the camera's aim doesn't jump", rest.x, sel.x, 1e-4f)
        for (open in listOf(.1f, .4f, .7f, 1f)) assertApart(cs, cs.indices.map { l.place(0, it, 20, open) })
    }

    @Test fun nothing_goes_through_the_wall() {
        val cs = ids.map(Cases::of); val l = ShelfLayout(listOf(Shelf("a", cs, false)))
        cs.forEachIndexed { i, c -> assertTrue(l.place(0, i).z - c.w / 200 > ShelfLayout.WALL_Z) }
    }

    @Test fun visible_is_exact() {
        val cs = cases(5000, 3); val l = ShelfLayout(listOf(Shelf("a", cs, false)))
        for (c in listOf(-5f, 0f, 3f, 100f, 400f, 5000f)) {
            val want = cs.indices.filter { val x = l.place(0, it).x; x + cs[it].d / 200 >= c - 6 && x - cs[it].d / 200 <= c + 6 }
            assertEquals(want, l.visible(0, c, 6f).toList())
        }
    }

    @Test fun visible_on_an_empty_shelf_is_empty() = assertTrue(ShelfLayout(listOf(Shelf("a", emptyList(), true))).visible(0, 0f, 6f).isEmpty())

    @Test fun shelves_leave_room_for_the_tallest_case() {
        val s = List(4) { Shelf("s$it", cases(10, it), it == 0) }; val l = ShelfLayout(s)
        for (i in 0..2) assertTrue(l.boardY(i) - ShelfLayout.BOARD - l.boardY(i + 1) >= s[i + 1].cases.maxOf { it.h } / 100 + .3f - 1e-3f)
    }

    @Test fun camera_arrives_and_stops() {
        val c = ShelfCamera(); c.aim(5f, -3f)
        repeat(60) { c.step(1 / 60f) }
        assertEquals(5f, c.x, .01f); assertEquals(-3f, c.y, .01f)
        repeat(60) { c.step(1 / 60f) }
        assertFalse(c.step(1 / 60f)); assertEquals(5f, c.x, 0f)
    }

    @Test fun camera_is_the_same_at_30_and_120_fps() {
        fun at(fps: Int, secs: Float) = ShelfCamera().run { aim(4f, 0f); repeat((fps * secs).toInt()) { step(1f / fps) }; x }
        assertEquals(at(120, .5f), at(30, .5f), .02f)
    }
}
