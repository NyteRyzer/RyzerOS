package com.ryzer.os.room

import org.junit.Assert.*
import org.junit.Test

class CoverIndexTest {
    private fun CoverIndex.again() = CoverIndex.read(write())

    @Test fun remembers_size_and_colour_across_a_restart() {
        val i = CoverIndex().apply { put("/a/b.png", 5, Cover(300, 400, 0xFF102030.toInt())) }.again()
        val c = i.get("/a/b.png", 5)!!; assertEquals(300, c.w); assertEquals(400, c.h); assertEquals(0xFF102030.toInt(), c.color)
    }
    @Test fun a_changed_file_is_looked_at_again() { val i = CoverIndex(); i.put("a", 5, Cover(1, 2, 3)); assertNull(i.get("a", 6)) }
    @Test fun a_damaged_file_is_an_empty_index() {
        for (bad in listOf("x\u0000|1", "", "a\tb\tc\td\te", "\n\n\t\t", "a\t1\t2")) assertEquals(0, CoverIndex.read(bad).size)
    }
    @Test fun paths_with_tabs_and_newlines_survive() {
        for (p in listOf("a\tb", "a\nb", "a\\b", "a\\tb", "é 日本\\\n\t")) assertNotNull(p, CoverIndex().apply { put(p, 1, Cover(1, 2, 3)) }.again().get(p, 1))
    }
    @Test fun keeps_20000_at_most() {
        val i = CoverIndex(); for (k in 0 until 20100) i.put("f$k", 1, Cover(1, 1, 1))
        assertEquals(20000, i.size); assertNull(i.get("f0", 1)); assertNotNull(i.get("f20099", 1))
    }
}
