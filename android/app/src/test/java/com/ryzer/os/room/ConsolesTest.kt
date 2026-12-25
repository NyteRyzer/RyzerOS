package com.ryzer.os.room

import org.junit.Assert.*
import org.junit.Test

class ConsolesTest {
    private fun media(s: String) = Consoles.media(s, "bin")

    @Test fun every_system_has_a_console_and_others_get_the_plain_one() {
        for (s in SYSTEMS) assertTrue(s, Consoles.known(s))
        assertFalse(Consoles.known("mine")); assertEquals(Way.TOP, Consoles.of("mine").way)
    }

    @Test fun the_game_matches_what_comes_out_of_the_case() {
        for (s in SYSTEMS - "pce") assertEquals(s, Cases.of(s).media, media(s).kind)
        assertEquals(Media.CARD, Consoles.media("pce", "pce").kind); assertEquals(Media.DISC, Consoles.media("pce", "chd").kind)
        assertEquals(Way.FRONT, Consoles.of("pce", "pce").way); assertEquals(Way.LID, Consoles.of("pce", "chd").way)
    }

    @Test fun the_game_fits_into_its_console() {
        for (s in SYSTEMS + "mine") {
            val c = Consoles.of(s); val m = media(s)
            if (c.way != Way.COIN) assertTrue(s, if (c.shape == ConsoleShape.UPRIGHT) m.w < c.h && m.d < c.w else m.w < c.w && m.d < c.d)
        }
    }

    @Test fun the_game_fits_into_its_case() {
        for (s in SYSTEMS - "arcade") { val c = Cases.of(s); val m = media(s); assertTrue(s, m.w <= c.w && m.h <= c.h && m.d <= c.d) }
    }

    @Test fun shapes_are_closed_light_and_the_right_size() {
        for (s in SYSTEMS + "mine") {
            val c = Consoles.of(s); val parts = ConsoleMesh.build(c); val m = MediaMesh.build(media(s), 1f)
            val n = (parts.map { it.mesh } + m.values).sumOf { it.indices.size / 3 }; assertTrue("$s has $n triangles", n <= 14000)
            for ((k, p) in parts.map { it.key to it.mesh } + m.entries.map { it.key to it.value }) {
                assertFacesPointOutwards("$s $k", p); assertTrue(s, p.indices.all { it in 0 until p.vertices.size / 8 })
            }
            val b = bounds(parts.map { if (it.moving) it.mesh.moved(ConsoleMesh.moving(c, 0f)) else it.mesh })
            assertEquals("$s width", c.w / 100, b[3] - b[0], c.w / 100 * .12f); assertEquals("$s height", c.h / 100, b[4], c.h / 100 * .12f)
            assertEquals("$s depth", c.d / 100, b[5] - b[2], maxOf(c.d / 100 * .12f, .04f)); assertEquals("$s stands", 0f, b[1], .002f)
        }
    }

    @Test fun shut_the_disc_is_hidden_and_a_cartridge_still_shows() {
        for (s in SYSTEMS) {
            val c = Consoles.of(s); val body = bounds(ConsoleMesh.build(c).map { if (it.moving) it.mesh.moved(ConsoleMesh.moving(c, 0f)) else it.mesh })
            val g = bounds(MediaMesh.build(media(s), 1f).values, ConsoleMesh.slot(c, media(s)))
            val out = (0..2).any { g[it] < body[it] - .001f || g[it + 3] > body[it + 3] + .001f }
            if (c.way != Way.BACK) assertEquals(s, c.way !in listOf(Way.LID, Way.TRAY, Way.UMD), out)   // behind a leaning lid it only shows from the back
            // and most of it is inside
            for (k in 0..2) assertTrue("$s $k", (minOf(g[k + 3], body[k + 3]) - maxOf(g[k], body[k])) >= (g[k + 3] - g[k]) * .3f)
        }
    }

    @Test fun a_label_is_a_crop_of_the_cover_without_stretching_it() {
        for (s in SYSTEMS) for (art in listOf(.5f, 1f, 2f)) {
            val m = media(s); val f = MediaMesh.build(m, art).getValue(Surface.FRONT).corners()
            assertTrue(s, f.all { it[6] in 0f..1f && it[7] in 0f..1f })
            val wide = f.maxOf { it[0] } - f.minOf { it[0] }; val tall = f.maxOf { it[1] } - f.minOf { it[1] }
            val u = f.maxOf { it[6] } - f.minOf { it[6] }; val v = f.maxOf { it[7] } - f.minOf { it[7] }
            assertEquals("$s $art", wide / tall, u * art / v, .02f)
            assertEquals("$s: up is up", 0f, f.minOf { it[7] } - f.maxByOrNull { it[1] }!![7], .02f)
        }
    }

    @Test fun consoles_have_colours_and_materials_of_their_own() {
        for (s in SYSTEMS + "mine") { val p = ConsoleMesh.build(Consoles.of(s)); assertTrue("$s: ${p.size} materials", p.map { it.look }.distinct().size >= 6); assertEquals(s, p.size, p.map { it.key }.distinct().size); assertTrue(s, p.size <= 20) }
    }

    @Test fun lights_and_screens_come_on_with_the_game() {
        val me = Item(Cases.of("gba"), "Moon Garden", "gba")
        fun solids(id: String, lit: Float) = consoleSolids(Consoles.of(id), me, 0f, lit, Mat4.identity())
        for (id in SYSTEMS - setOf("gamegear")) if (Consoles.of(id).shape == ConsoleShape.BOX) assertTrue(id, solids(id, 1f).sumOf { it.paint.glow.toDouble() } > solids(id, 0f).sumOf { it.paint.glow.toDouble() } + .5)
        for (id in listOf("gb", "gbc", "gba", "gamegear", "ngpc", "psvita", "switch", "psp")) {
            assertTrue(id, solids(id, 0f).none { it.paint.tex != null }); assertEquals(id, "front:gba", solids(id, 1f).single { it.paint.tex != null }.paint.tex)
        }
        assertEquals(1, solids("arcade", 0f).count { it.paint.tex != null })      // a marquee is always there, but dark
    }
}
