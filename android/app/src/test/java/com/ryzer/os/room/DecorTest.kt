package com.ryzer.os.room

import org.junit.Assert.*
import org.junit.Test

class DecorTest {
    @Test fun without_choices_the_room_is_as_it_was() {
        val d = Decor(); assertEquals("oak", d.woodTex(false)); assertEquals("walnut", d.woodTex(true)); assertEquals("plaster", d.wallTex(false)); assertEquals("walnut", d.wallTex(true))
    }
    @Test fun what_you_choose_stays_day_and_night() {
        val d = Decor("birch", "sage"); for (n in listOf(false, true)) { assertEquals("wood-birch", d.woodTex(n)); assertEquals("plaster-sage", d.wallTex(n)) }
        assertEquals("wood panels are the same wood", "walnut", Decor(wall = "walnut").wallTex(false))
    }
    @Test fun unknown_choices_are_the_room_as_it_was() { val d = Decor("gold", "lava"); assertEquals("oak", d.woodTex(false)); assertEquals("plaster", d.wallTex(false)) }
    @Test fun every_choice_has_its_picture() {
        for (w in Decor.WOODS) for (k in Decor.WALLS) for (n in listOf(false, true)) { val d = Decor(w.id, k.id)
            for (t in listOf(d.woodTex(n), d.wallTex(n))) { assertFalse("':' means a printed picture", ':' in t); assertEquals(t, 64, Decor.picture(t, 8)!!.size) } }
        assertNull(Decor.picture("front:x", 8))
    }
    @Test fun words_can_be_read_on_every_wall() {
        for (k in Decor.WALLS) for (n in listOf(0f, 1f)) { val c = Decor(wall = k.id).lit(n)
            assertTrue("${k.id} $n text", ShelfInk.contrast(ShelfInk.textOn(c), c) >= 4.5f); assertTrue("${k.id} $n dim", ShelfInk.contrast(ShelfInk.dimOn(c), c) >= 3f)
            assertTrue("${k.id} $n accent", ShelfInk.contrast(ShelfInk.accentOn(0xFFFF2A3D.toInt(), c), c) >= 2f) }
    }
    @Test fun rooms_are_made_of_real_choices() {
        for (r in Decor.ROOMS) { assertTrue(r.name, Decor.WOODS.any { it.id == r.decor.wood }); assertTrue(r.name, Decor.WALLS.any { it.id == r.decor.wall }) }
        assertEquals("Classic", Decor.roomName(Decor())); assertEquals("My own", Decor.roomName(Decor("red", "navy")))
    }

    private class G(val t: String, val n: Long, val c: Int)
    private val games = listOf(G("b", 5, 0xFF2040D0.toInt()), G("a", 0, 0xFF909090.toInt()), G("d", 9, 0xFFD02020.toInt()), G("c", 0, 0xFF20B040.toInt()))
    private fun by(o: String) = arrange(games, o, { it.t }, { it.n }, { it.c }).joinToString("") { it.t }
    @Test fun arranged() { assertEquals("abcd", by("name")); assertEquals("dbac", by("last")); assertEquals("red, green, blue, then grey", "dcba", by("colour")); assertEquals("abcd", by("nonsense")) }
    @Test fun a_held_button_jumps_by_letter_or_by_a_stretch() {
        assertEquals(listOf('A', '#'), jumpMarks(listOf("alpha", "9 lives"), "name"))
        val m = jumpMarks(List(60) { "x" }, "colour"); assertEquals(3, m.distinct().size); assertEquals(m[0], m[24]); assertNotEquals(m[24], m[25])
    }
}
