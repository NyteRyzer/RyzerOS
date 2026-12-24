package com.ryzer.os.room

import org.junit.Assert.*
import org.junit.Test

class ShelfModelTest {
    private fun row(id: String, tab: Int, n: Int, face: Boolean = false) =
        ShelfRow(id, tab, id, List(n) { "$id$it" }, List(n) { 'a' + it * 26 / n }, face)
    private val rows = listOf(row("recent", 0, 14, true), row("nes", 1, 260), row("gba", 1, 5), row("fav", 2, 3), row("tools", 3, 6, true))

    @Test fun recent_is_paused_then_queue_then_recent_without_repeats() {
        assertEquals(listOf("p", "q", "a", "b"), recentKeys("p", listOf("q", "p"), listOf("p", "a", "q", "b")))
        assertEquals(14, recentKeys(null, emptyList(), List(40) { "g$it" }).size)
    }
    @Test fun shoulder_goes_round_the_tabs_and_each_remembers_its_shelf() {
        val n = ShelfNav(rows); n.move("r", 0); assertEquals("nes0", n.key)
        n.move("down", 0); n.move("right", 0); n.move("r", 0); assertEquals(2, n.tab)
        n.move("l", 0); assertEquals("gba1", n.key)
        n.move("l", 0); n.move("l", 0); assertEquals(3, n.tab)
    }
    @Test fun up_and_down_cross_tabs_and_stop_at_the_ends() {
        val n = ShelfNav(rows); assertFalse(n.move("up", 0))
        repeat(3) { assertTrue(n.move("down", 0)) }; assertEquals(2, n.tab)
        n.move("down", 0); assertFalse(n.move("down", 0))
    }
    @Test fun holding_right_on_a_long_shelf_goes_by_letter() {
        val n = ShelfNav(rows); n.move("r", 0)
        repeat(10) { n.move("right", 1000 + it * 75L) }; assertEquals(10, n.index)   // the first 'b'
        n.move("right", 1750); assertEquals(20, n.index)                            // the first 'c'
        assertFalse(n.move("right", 1825)); assertEquals(20, n.index)               // not too fast to read
        n.move("right", 3000); assertEquals(21, n.index)                            // let go: one at a time again
    }
    @Test fun holding_left_goes_to_the_start_of_each_letter() {
        val n = ShelfNav(rows); n.select(1, 45); repeat(10) { n.move("left", 1000 + it * 75L) }; assertEquals(35, n.index)
        n.move("left", 1750); assertEquals(30, n.index)
        for (t in 1825L..2050L step 75) n.move("left", t); assertEquals(20, n.index)
    }
    @Test fun short_and_face_out_shelves_never_jump() {
        val n = ShelfNav(rows); repeat(13) { n.move("right", it * 75L) }; assertEquals(13, n.index)
        assertFalse(n.move("right", 975))
    }
    @Test fun an_update_keeps_the_chosen_game_or_its_neighbour() {
        val n = ShelfNav(rows); n.select(2, 3)
        n.update(listOf(rows[0], ShelfRow("gba", 1, "gba", listOf("gba0", "gba2", "gba3", "gba4"), listOf('a', 'a', 'a', 'a'), false), rows[4]))
        assertEquals("gba3", n.key)
        n.update(listOf(rows[0], ShelfRow("gba", 1, "gba", listOf("gba0", "gba2", "gba4"), listOf('a', 'a', 'a'), false), rows[4]))
        assertEquals("gba4", n.key)
        n.update(listOf(rows[0], rows[4])); assertEquals("recent0", n.key)
    }
    @Test fun an_empty_library_can_still_visit_every_tab() {
        val n = ShelfNav(List(4) { ShelfRow("empty$it", it, "", emptyList(), emptyList(), true) })
        repeat(4) { assertTrue(n.move("r", 0)) }; assertEquals(0, n.tab); assertNull(n.key)
        assertFalse(n.move("right", 0))
    }
    @Test fun five_thousand_games_update_quickly() {
        val big = List(30) { row("s$it", 1, 170) }; val n = ShelfNav(big); val t = System.nanoTime()
        repeat(50) { n.update(big) }; assertTrue((System.nanoTime() - t) / 1e6 < 500)
    }
}
