package com.ryzer.os.room

import org.junit.Assert.*
import org.junit.Test

class OpenCaseTest {
    private val with = (SYSTEMS - "arcade").map { it to Cases.of(it) } + ("wide" to Cases.fitted(Cases.of("snes"), 900, 450)) + ("mine" to Cases.of("mine"))
    private fun media(s: String) = Consoles.media(if (s == "wide") "snes" else s, "bin")
    private fun lid(c: CaseSpec, open: Float) = OpenCase.build(c).filterKeys { it.onLid }.map { it.value.moved(OpenCase.lid(c, open)) }
    private fun game(c: CaseSpec, m: MediaSpec, out: Float) = bounds(MediaMesh.build(m, 1f).values, OpenCase.seat(c, m, out))
    private fun apart(a: FloatArray, b: FloatArray) = (0..2).any { a[it] >= b[it + 3] - .002f || b[it] >= a[it + 3] - .002f }

    @Test fun shut_it_is_the_same_size_as_the_case_on_the_shelf() {
        for ((s, c) in with) assertArrayEquals(s, bounds(CaseMesh.build(c).values), bounds(OpenCase.build(c).filterKeys { !it.onLid }.values + lid(c, 0f)), .02f)
    }

    @Test fun the_hinge_stays_where_it_is() {
        for ((s, c) in with) {
            val at = if (c.kind == CaseKind.CARDBOARD) floatArrayOf(.1f, c.h / 100, -c.d / 200) else floatArrayOf(-c.w / 200, .5f, -c.d / 200 + OpenCase.HINGE * c.d / 100)
            for (o in listOf(0f, .5f, 1f)) assertArrayEquals(s, at, OpenCase.lid(c, o).point(at[0], at[1], at[2]), .02f)
        }
    }

    @Test fun an_open_lid_is_out_of_the_games_way() {
        for ((s, c) in with) { val l = bounds(lid(c, 1f)); for (o in listOf(0f, .25f, .5f, 1f)) assertTrue("$s $o", apart(l, game(c, media(s), o))) }
    }

    @Test fun the_game_is_inside_when_shut_and_clear_of_the_case_when_taken_out() {
        for ((s, c) in with) {
            val b = bounds(CaseMesh.build(c).values); val g = game(c, media(s), 0f)
            for (k in 0..2) assertTrue("$s $k ${g.toList()}", g[k] >= b[k] - .001f && g[k + 3] <= b[k + 3] + .001f)
            assertTrue(s, apart(b, game(c, media(s), 1f)))
        }
    }

    @Test fun shapes_are_sound_and_light() {
        for ((s, c) in with) { val m = OpenCase.build(c); for ((k, p) in m) assertFacesPointOutwards("$s $k", p); assertTrue(s, m.values.sumOf { it.indices.size / 3 } < 2200) }
    }

    @Test fun without_a_cover_the_front_keeps_its_poster_and_so_does_the_label() {
        val i = Item(Cases.of("gba"), "No Cover")
        assertEquals(2, openCase(i, Consoles.media("gba", "gba"), 1f, 1f, Mat4.identity()).count { it.paint.tex == "front:No Cover" })
        assertEquals(1, openCase(i, null, 1f, 1f, Mat4.identity()).count { it.paint.tex == "front:No Cover" })
    }
}
