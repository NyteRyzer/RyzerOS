package com.ryzer.os.room

import org.junit.Assert.*
import org.junit.Test
import java.io.File

class CasesTest {
    /** The systems Ryzer ships with, read from the same file the app uses. */
    private fun builtIn(): List<String> {
        val f = generateSequence(File("").absoluteFile) { it.parentFile }.plus(File("/home/user/RyzerOS/android/app"))
            .flatMap { sequenceOf(File(it, "src/main/assets/systems.json"), File(it, "app/src/main/assets/systems.json")) }.first { it.isFile }
        return Regex("\"id\"\\s*:\\s*\"([^\"]+)\"").findAll(f.readText()).map { it.groupValues[1] }.toList()
    }

    @Test fun every_built_in_system_has_its_own_entry() {
        val ids = builtIn()
        assertTrue("only ${ids.size} systems read", ids.size >= 27)
        assertEquals(emptyList<String>(), ids.filterNot(Cases::known))
    }

    @Test fun ds_and_3ds_use_the_published_sizes() {
        assertEquals(listOf(135f, 122f, 15f), Cases.of("nds").run { listOf(w, h, d) })
        assertEquals(14f, Cases.of("3ds").d)
    }

    @Test fun unknown_system_is_a_cardboard_box() = assertEquals(CaseKind.CARDBOARD, Cases.of("mine").kind)

    @Test fun tall_snes_cover_makes_a_tall_box() {
        val f = Cases.fitted(Cases.of("snes"), 500, 700)
        assertTrue(f.h > f.w); assertEquals(30f, f.d); assertEquals(178f, f.h)
    }

    @Test fun cover_within_8_percent_keeps_the_box() {
        val f = Cases.fitted(Cases.of("snes"), 1000, 700)
        assertEquals(178f, f.w); assertEquals(127f, f.h)
    }

    @Test fun plastic_case_never_changes_shape() {
        val f = Cases.fitted(Cases.of("ps2"), 1000, 1000)
        assertEquals(135f, f.w); assertEquals(190f, f.h)
    }

    @Test fun plastic_crops_at_most_8_percent_then_adds_a_border() {
        val near = Cases.crop(Cases.of("ps2"), 750, 1000)
        assertFalse(near.border)
        assertTrue(near.u0 > 0f && near.u1 < 1f); assertEquals(0f, near.v0); assertEquals(1f, near.v1)
        val far = Cases.crop(Cases.of("ps2"), 1000, 1000)
        assertTrue(far.border)
        assertTrue("the whole cover stays visible", far.u0 <= 0f && far.v0 <= 0f && far.u1 >= 1f && far.v1 >= 1f)
    }

    @Test fun broken_cover_size_is_ignored() {
        assertEquals(178f, Cases.fitted(Cases.of("snes"), 0, 0).w)
        assertFalse(Cases.crop(Cases.of("ps2"), 0, 10).border)
    }

    @Test fun a_square_cd_cover_fills_a_jewel_case() = Cases.crop(Cases.of("psx"), 500, 500).let { assertFalse(it.border); assertTrue(it.u1 - it.u0 > .92f && it.v1 - it.v0 > .92f) }

    @Test fun odd_covers_share_a_few_shapes() {
        val shapes = (300..900 step 7).map { Cases.fitted(Cases.of("snes"), it, 500) }.map { it.w to it.h }.toSet()
        assertTrue("${shapes.size}", shapes.size <= 50)
    }
}
