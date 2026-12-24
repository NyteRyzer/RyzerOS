package com.ryzer.os

import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class BackFilesTest {
    @get:Rule val tmp = TemporaryFolder()

    @Test fun your_own_back_comes_first() {
        val dir = tmp.root; fun touch(p: String) = File(dir, p).apply { parentFile!!.mkdirs(); writeText("x") }
        val rom = File(dir, "gba/Game.gba"); val cover = touch("gba/images/Game.png"); val media = File(dir, "media/gba")
        assertEquals(emptyList<File>(), backFiles(cover, rom, media))
        val es = touch("media/gba/backcovers/Game.jpg"); assertEquals(listOf(es), backFiles(cover, rom, media)); assertEquals(listOf(es), backFiles(null, rom, media))
        val own = touch("gba/images/Game-back.png"); assertEquals(listOf(own, es), backFiles(cover, rom, media))
    }

    @Test fun the_stick_has_a_dead_middle_and_a_full_end() {
        assertEquals(0f, stickTurn(.14f), 0f); assertEquals(0f, stickTurn(-.1f), 0f); assertEquals(1f, stickTurn(1f), .001f); assertEquals(-1f, stickTurn(-1.2f), .001f)
        assertEquals("starts softly", 0f, stickTurn(.151f), .01f)
    }
}
