package com.ryzer.os.room

import org.junit.Assert.*
import org.junit.Test

class RoomColorsTest {
    private fun base(accent: Int) = mapOf("bg_top" to 0, "bg_bottom" to 0, "panel" to 0xFF111111.toInt(), "panel_border" to 0, "accent" to accent, "accent2" to 0xFF00E5FF.toInt(),
        "text" to -1, "text_dim" to 0, "highlight_text" to -1, "good" to 0xFF7CFC9A.toInt(), "warn" to 0xFFFFD23F.toInt(), "bad" to 0xFFFF4D4D.toInt())
    private val accents = listOf(0xFFFF2A3D, 0xFFFFEE88, 0xFF101030, 0xFFFFFFFF, 0xFF22CC66).map { it.toInt() }

    @Test fun words_can_be_read_in_every_room_by_day_and_by_night() {
        for (w in Decor.WALLS) for (night in listOf(0f, 1f)) for (a in accents) {
            val back = Decor("auto", w.id).lit(night); val c = roomColors(base(a), back); val at = "${w.id} $night ${a.toUInt().toString(16)}"
            for (on in listOf(back, c.getValue("panel"))) {
                assertTrue("$at text", ShelfInk.contrast(c.getValue("text"), on) >= 4.5f)
                assertTrue("$at dim", ShelfInk.contrast(c.getValue("text_dim"), on) >= 3.5f)
                for (k in listOf("accent", "accent2", "good", "warn", "bad")) assertTrue("$at $k", ShelfInk.contrast(c.getValue(k), on) >= 2.9f)
            }
            assertTrue("$at on accent", ShelfInk.contrast(c.getValue("highlight_text"), c.getValue("accent")) >= 3f)
        }
    }

    @Test fun the_room_is_behind_everything_and_the_first_accent_is_kept() {
        val back = Decor().lit(0f); val c = roomColors(base(accents[1]), back)
        assertEquals(back, c["bg_top"]); assertEquals(back, c["bg_bottom"]); assertEquals(accents[1], c["accent_raw"])
        assertEquals(accents[1], roomColors(c, back)["accent_raw"])     // also when it is done twice
    }
}
