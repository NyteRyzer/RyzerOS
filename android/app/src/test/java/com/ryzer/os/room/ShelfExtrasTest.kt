package com.ryzer.os.room

import org.junit.Assert.*
import org.junit.Test

class ShelfExtrasTest {
    private val games = List(40) { Item(Cases.of("snes"), "Game $it") }
    private fun scene(index: Int, system: String? = "snes", label: String? = "Super Nintendo", items: List<Item> = games, aspect: Float = 4 / 3f) =
        ShelfScene(listOf(ShelfItems("SNES", items, false, system, label))).apply { select(0, index); insets(.17f, .08f); aim(aspect); settle() }.build(aspect, 0f, 0f)
    private fun Scene.x(s: Solid, x: Float = 0f) = (projection * view * s.model).point(x, 0f, 0f)[0]
    private fun Scene.console() = solids.filter { it.meshKey.startsWith("console:") }

    @Test fun the_console_stands_before_the_first_game_and_touches_nothing() {
        for (id in listOf("nes", "snes", "n64", "3ds", "psp", "gb", "gba", "wii", "ps2", "dos", "atari2600", "gc", "arcade")) for (first in listOf(0, 1)) {
            val s = scene(first, id); val parts = s.console(); assertTrue(id, parts.isNotEmpty())
            var right = -99f; var left = 99f; var front = -99f; var back = 99f; var top = -99f
            for (p in parts) { val v = p.mesh().vertices; for (i in v.indices step 8) p.model.point(v[i], v[i + 1], v[i + 2]).let { right = maxOf(right, it[0]); left = minOf(left, it[0]); front = maxOf(front, it[2]); back = minOf(back, it[2]); top = maxOf(top, it[1]) } }
            var case = 99f
            for (p in s.solids.filter { it.meshKey.startsWith("case:") }) { val v = p.mesh().vertices; for (i in v.indices step 8) case = minOf(case, p.model.point(v[i], v[i + 1], v[i + 2])[0]) }
            assertTrue("$id: $right before $case", right < case && case - right < 1f)
            assertTrue("$id: deep $back..$front", front <= ShelfLayout.EDGE_Z && back >= ShelfLayout.WALL_Z)
            assertTrue("$id: high $top", top <= 2f); assertTrue("$id: small", right - left > .4f)
        }
    }
    @Test fun it_is_left_out_when_it_is_out_of_sight_unknown_or_unwanted() {
        assertTrue(scene(39).console().isEmpty()); assertTrue(scene(0, "homebrew").console().isEmpty()); assertTrue(scene(0, null).console().isEmpty())
    }
    @Test fun the_name_hangs_on_the_edge_and_stays_in_sight() {
        for (a in listOf(1f, 4 / 3f, 16 / 9f)) for (i in listOf(0, 5, 20, 39)) {
            val s = scene(i, aspect = a); val card = s.solids.single { it.paint.tex == "card:Super Nintendo" }
            assertTrue("$a $i", s.x(card, -Desk.CARD_W / 2) >= -1f && s.x(card, Desk.CARD_W / 2) <= 1f)
        }
        assertTrue(scene(0, label = null).solids.none { it.paint.tex?.startsWith("card:") == true })
    }
    @Test fun stickers_sit_on_the_front_and_on_the_spine() {
        val s = scene(0, items = listOf(Item(Cases.of("snes"), "A", marks = "fb"), Item(Cases.of("snes"), "B", marks = "n"), Item(Cases.of("snes"), "C")))
        fun n(m: String) = s.solids.count { it.paint.tex == "mark:$m" }
        assertEquals(2, n("f")); assertEquals(2, n("b")); assertEquals(2, n("n"))
        assertEquals("fb", Item(Cases.of("snes"), "A", marks = "fb").opened().marks)
    }
    @Test fun the_list_of_shelves_moves_like_a_page() {
        assertEquals(1, gridMove(0, 10, 4, "right")); assertEquals(4, gridMove(3, 10, 4, "right")); assertEquals(9, gridMove(9, 10, 4, "right"))
        assertEquals(0, gridMove(0, 10, 4, "left")); assertEquals(5, gridMove(1, 10, 4, "down")); assertEquals(9, gridMove(7, 10, 4, "down"))
        assertEquals(9, gridMove(8, 10, 4, "right")); assertEquals(8, gridMove(8, 10, 4, "down")); assertEquals(3, gridMove(7, 10, 4, "up")); assertEquals(2, gridMove(2, 10, 4, "up"))
    }

    /** Analog triggers: once per pull, however long it is held and however much it trembles. */
    @Test fun `a trigger counts once per pull`() {
        val t = Trigger()
        assertEquals(listOf(false, true, false, false, false, true), listOf(.3f, .7f, 1f, .45f, .1f, .8f).map { t.pulled(it) })
    }
}
