package com.ryzer.os

import org.junit.Assert.*
import org.junit.Test
import kotlin.math.abs

class ClickSoundTest {
    @Test fun clicks_are_short_and_end_quietly() {
        for (k in listOf("case", "insert", "disc", "coin")) {
            val w = clickWave(k, 22050)
            assertTrue(k, w.size in 1100..15500); assertTrue(k, w.all { abs(it) <= 1f }); assertTrue(k, abs(w.last()) < .01f); assertTrue(k, w.maxOf { abs(it) } > .3f)
            assertArrayEquals("always the same", w, clickWave(k, 22050), 0f)
        }
    }
    @Test fun an_old_setting_is_kept() {
        assertEquals("off", launchScene(null, false)); assertEquals("full", launchScene(null, true)); assertEquals("short", launchScene("short", true)); assertEquals("full", launchScene("odd", true))
        assertEquals("switched off by an older Ryzer", "off", launchScene("full", false)); assertEquals("and on again", "full", launchScene("off", true))
    }
}
