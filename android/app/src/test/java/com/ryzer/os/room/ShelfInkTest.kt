package com.ryzer.os.room

import org.junit.Assert.*
import org.junit.Test

class ShelfInkTest {
    @Test fun the_accent_can_always_be_seen() {
        for (night in listOf(0f, 1f)) for (rgb in listOf(0xFFFFFF, 0x000000, 0xFFE94A, 0xD8262F, 0x2F7DE0, 0xE8E2D6, 0x3A1F10)) {
            val a = ShelfInk.accent(rgb or (0xFF shl 24), night)
            val wall = if (night > .5f) 0xFF3A2114.toInt() else 0xFFE6E1D8.toInt()
            assertTrue("%06x".format(rgb), ShelfInk.contrast(a, wall) >= 2f)
            assertTrue("%06x".format(rgb), ShelfInk.contrast(ShelfInk.onAccent(a), a) >= 3f)
        }
    }
    @Test fun a_visible_accent_is_left_alone() = assertEquals(0xFFD8262F.toInt(), ShelfInk.accent(0xFFD8262F.toInt(), 0f))
    @Test fun words_are_easy_to_read() {
        assertTrue(ShelfInk.contrast(ShelfInk.text(0f), 0xFFE6E1D8.toInt()) > 7); assertTrue(ShelfInk.contrast(ShelfInk.dim(0f), 0xFFE6E1D8.toInt()) > 4.5)
        assertTrue(ShelfInk.contrast(ShelfInk.text(1f), 0xFF3A2114.toInt()) > 7); assertTrue(ShelfInk.contrast(ShelfInk.dim(1f), 0xFF3A2114.toInt()) > 4.5)
    }
}
