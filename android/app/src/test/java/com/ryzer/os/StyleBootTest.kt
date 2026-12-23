package com.ryzer.os

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StyleBootTest {
    @Test fun typesTheNameLetterByLetter() {
        assertEquals("", BootTimeline.typed(0f))
        val end = BootTimeline.duration("type")
        val steps = (0..40).map { BootTimeline.typed(end * it / 40) }
        assertEquals("RYZER", steps.last())
        for ((a, b) in steps.zipWithNext()) assertTrue("$a then $b", b.startsWith(a))
    }

    @Test fun popsEveryIcon() {
        assertEquals(0, BootTimeline.popped(0f, 7))
        assertEquals(7, BootTimeline.popped(BootTimeline.duration("pop"), 7))
    }

    @Test fun progressIsClamped() {
        assertEquals(0f, BootTimeline.progress(0f, 0.5f, 1f)); assertEquals(1f, BootTimeline.progress(9f, 0.5f, 1f)); assertEquals(0.5f, BootTimeline.progress(0.75f, 0.5f, 1f))
    }

    @Test fun newBootsAreShort() {
        for (s in listOf("wave", "layers", "pop", "type", "coin")) assertTrue(s, BootTimeline.duration(s) in 1.5f..2.4f)
    }

    @Test fun lists() {
        assertEquals(listOf("strike", "classic", "glitch", "minimal", "wave", "layers", "pop", "type", "coin"), BOOT_STYLES)
        assertEquals(listOf("classic", "chiptune", "soft", "glass", "pip", "arcade"), SOUND_PACKS)
        for (s in Styles.ALL) { assertTrue(s.id, s.look.boot in BOOT_STYLES); assertTrue(s.id, s.look.sounds in SOUND_PACKS) }
    }
}
