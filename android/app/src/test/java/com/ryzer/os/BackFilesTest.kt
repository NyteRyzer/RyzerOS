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

    @Test fun pictures_on_the_back_keep_their_room() {
        // room, gap, height of a line, the least the pictures need
        assertEquals("all of it fits", 6, backLines(600f, 20f, 30f, 200f)); assertEquals(3, backLines(320f, 20f, 30f, 200f))
        assertEquals("too little for both", 0, backLines(230f, 20f, 30f, 200f)); assertEquals(0, backLines(100f, 20f, 30f, 200f))
    }
}
