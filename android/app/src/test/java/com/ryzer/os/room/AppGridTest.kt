package com.ryzer.os.room

import org.junit.Assert.*
import org.junit.Test

class AppGridTest {
    @Test fun where_you_put_an_app_wins() { assertTrue(isGame(false, false, "game")); assertFalse(isGame(true, false, "app")) }
    @Test fun an_emulator_is_an_app_even_if_android_calls_it_a_game() { assertFalse(isGame(true, true, null)); assertTrue(isGame(true, false, null)); assertFalse(isGame(false, false, null)) }

    private fun AppGrid.go(vararg a: String) = a.forEach { move(it) }

    @Test fun moves_inside_a_page() { val g = AppGrid(40, 5, 3); g.go("right", "right", "down"); assertEquals(7, g.index); g.go("up", "left"); assertEquals(1, g.index) }
    @Test fun goes_over_the_edge_to_the_next_page() {
        val g = AppGrid(40, 5, 3); repeat(4) { g.move("right") }; g.move("down"); assertEquals(9, g.index)
        g.move("right"); assertEquals("same row, first column", 20, g.index); assertEquals(1, g.page); g.move("left"); assertEquals(9, g.index)
    }
    @Test fun stops_at_the_ends() {
        val g = AppGrid(17, 5, 3); assertFalse(g.move("left")); assertFalse(g.move("up")); g.go("down", "down"); assertFalse(g.move("down"))
        g.move("r"); assertEquals("nearest app on a short page", 16, g.index); assertFalse(g.move("r")); assertFalse(g.move("right")); assertFalse(g.move("down")); assertEquals(2, g.pages)
    }
    @Test fun an_app_that_was_removed_leaves_the_choice_in_range() { val g = AppGrid(17, 5, 3); g.move("r"); g.update(3); assertEquals(2, g.index); assertEquals(0, g.page) }
    @Test fun an_empty_screen_ignores_every_button() {
        val g = AppGrid(0, 3, 5); for (a in listOf("left", "right", "up", "down", "l", "r", "x")) assertFalse(g.move(a)); assertEquals(0, g.index); assertEquals(1, g.pages)
    }
    @Test fun a_new_app_does_not_change_the_choice() {
        val g = AppGrid(0, 3, 5); g.update(listOf("a", "b", "c")); g.select(1); g.update(listOf("a", "aa", "b", "c")); assertEquals(2, g.index)
        g.update(listOf("a")); assertEquals("removed: as near as possible", 0, g.index)
    }
}
