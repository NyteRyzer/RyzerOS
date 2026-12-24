package com.ryzer.os.room

import org.junit.Assert.*
import org.junit.Test

class PosterTextTest {
    /** Letters 0.7 of their size wide, as in the real font. */
    private fun fit(title: String, w: Float, h: Float, size: Float = minOf(w, h) * .155f) = posterText(title, size, w * .86f, h * .42f) { s, t -> t.length * s * .7f }

    @Test fun a_short_title_has_a_word_on_each_line() = assertEquals(listOf("MOON", "HARBOUR"), fit("Moon Harbour", 512f, 365f).lines)
    @Test fun a_long_title_fits_its_place() {
        for ((w, h) in listOf(512f to 365f, 350f to 512f, 384f to 384f)) for (t in listOf("A The Extraordinarily Long Adventure of the Clockwork Lighthouse Keeper", "Supercalifragilisticexpialidocious", "A B C D E F G H I J K L M", "")) {
            val f = fit(t, w, h)
            assertTrue("$t high", f.lines.size * f.size * .92f <= h * .42f + 1); assertTrue("$t wide", f.lines.all { it.length * f.size * .7f <= w * .86f + 1 })
            assertEquals(t.uppercase(), f.lines.joinToString(" "))
        }
    }
}
