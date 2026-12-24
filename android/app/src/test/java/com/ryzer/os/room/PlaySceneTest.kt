package com.ryzer.os.room

import org.junit.Assert.*
import org.junit.Test
import kotlin.math.abs
import kotlin.math.sqrt

class PlaySceneTest {
    private val start = 1000L
    private fun state(s: String, short: Boolean = false) = Playing(Item(Cases.of(s), "Game of $s", s), s, "bin", short, start)
    private fun shelf(s: String, aspect: Float) = ShelfScene(listOf(ShelfItems("All", listOf(Item(Cases.of("gba"), "Other")) + state(s).item + List(12) { Item(Cases.of("ps2"), "More $it") }, false)))
        .apply { insets(.17f, .08f); select(0, 1); aim(aspect); settle() }
    private fun ms(t: Float) = start + (t * 1000).toLong()
    private fun scene(s: String, v: PlayView, t: Float, up: Boolean = true, aspect: Float = 4 / 3f, sh: ShelfScene = shelf(s, aspect), short: Boolean = false) =
        if (v == PlayView.CONSOLE) consoleScene(state(s, short), ms(t), null, .42f, up, aspect, 0f, 0f) else sh.play(state(s, short), ms(t), v, up, aspect, 0f, 0f)

    private fun Scene.part(start: String, end: String) = solids.firstOrNull { it.meshKey.startsWith(start) && it.meshKey.endsWith(end) }
    private fun Scene.game() = part("media:", "BODY")
    /** The part of the picture some shape covers: left, top, right, bottom, 0..1. */
    private fun Scene.where(o: Solid): FloatArray {
        val vp = projection * view; val p = o.mesh().corners().map { val w = o.model.point(it[0], it[1], it[2]); vp.point(w[0], w[1], w[2]) }
        return floatArrayOf((p.minOf { it[0] } + 1) / 2, (1 - p.maxOf { it[1] }) / 2, (p.maxOf { it[0] } + 1) / 2, (1 - p.minOf { it[1] }) / 2)
    }
    private fun outside(r: FloatArray) = r[2] <= 0 || r[0] >= 1 || r[3] <= 0 || r[1] >= 1
    private val all = SYSTEMS + "mine"

    @Test fun the_steps_come_at_the_times_in_the_design() {
        fun p(t: Float) = PlayTiming.pose(t, false)
        assertEquals(0f, p(0f).open); assertEquals(1f, p(.7f).open); assertEquals(0f, p(.7f).out); assertEquals(1f, p(1.2f).out)
        assertEquals(1f, p(PlayTiming.CLICK).insert); assertTrue(p(1.55f).insert < 1); assertEquals(0f, p(1.69f).fade); assertEquals(1f, p(2f).fade)
        assertEquals(1f, PlayTiming.pose(.8f, true).out); assertEquals(1f, PlayTiming.pose(.8f, true).fade); assertEquals(0f, PlayTiming.pose(.8f, true).insert)
    }

    @Test fun the_first_picture_is_the_shelf_as_it_was() {
        val sh = shelf("gba", 4 / 3f); val a = sh.build(4 / 3f, 0f, 0f).solids; val b = scene("gba", PlayView.CASE, 0f, sh = sh).solids
        assertEquals(a.map { it.meshKey }, b.map { it.meshKey }); a.zip(b).forEach { (x, y) -> assertArrayEquals(x.model.m, y.model.m, 0f) }
    }

    @Test fun nothing_ever_jumps() {
        for (s in all) for (v in PlayView.entries) for (up in listOf(true, false)) {
            val sh = shelf(s, 4 / 3f); val last = HashMap<String, FloatArray>()
            for (i in 1..120) {
                val sc = scene(s, v, i / 60f, up, sh = sh)
                for ((a, b) in listOf("media:" to "BODY", "open:" to "TRAY:BODY", "console:" to "BODY")) {
                    val o = sc.part(a, b); if (o == null) { last.remove(a); continue }
                    val at = o.model.m.copyOfRange(12, 15); val was = last.put(a, at)
                    if (was == null) { if (a == "console:" || (a == "media:" && v == PlayView.CONSOLE)) assertTrue("$s $v $a comes into view at ${i / 60f}", outside(sc.where(o))) }
                    else assertTrue("$s $v $a at ${i / 60f}", sqrt((0..2).sumOf { k -> ((at[k] - was[k]) * (at[k] - was[k])).toDouble() }) < .4)
                }
            }
        }
    }

    @Test fun the_game_leaves_one_screen_and_arrives_on_the_other() {
        for (s in all) for (up in listOf(true, false)) {
            val a = scene(s, PlayView.CASE, 1.2f, up); a.game()?.let { val r = a.where(it); assertTrue("$s leaves $up ${r.toList()}", if (up) r[3] <= 0 else r[1] >= 1) }
            val b = scene(s, PlayView.CONSOLE, 1.07f, up); b.game()?.let { val r = b.where(it); assertTrue("$s arrives $up ${r.toList()}", if (up) r[1] >= 1 else r[3] <= 0) }
            assertNotNull(scene(s, PlayView.CONSOLE, 1.4f, up).game())
        }
    }

    @Test fun every_system_ends_with_the_game_in_its_slot_inside_the_picture() {
        for (s in all) for (a in listOf(4 / 3f, 1f, 16 / 9f, 3 / 2f, .75f)) for (v in listOf(PlayView.CONSOLE, PlayView.BOTH)) {
            val sc = scene(s, v, 1.62f, aspect = a); val c = sc.part("console:", "BODY")!!; val r = sc.where(c)
            assertTrue("$s $a $v ${r.toList()}", r[0] > 0 && r[1] > 0 && r[2] < 1 && r[3] < 1)
            val con = Consoles.of(s, "bin"); val want = c.model * ConsoleMesh.moving(con, if (con.way == Way.TRAY) 1f else 0f) * ConsoleMesh.slot(con, Consoles.media(s, "bin"))
            val mid = Consoles.media(s, "bin").h / 200
            assertArrayEquals("$s $a $v", want.point(0f, mid, 0f), sc.game()!!.model.point(0f, mid, 0f), .01f)
        }
    }

    @Test fun the_open_case_fits_into_the_picture() {
        for (s in all - "arcade") for (a in listOf(4 / 3f, 1f, 16 / 9f)) {
            val sc = scene(s, PlayView.CASE, .7f, aspect = a); val r = sc.solids.filter { it.meshKey.startsWith("open:") }.map { sc.where(it) }
            assertTrue("$s $a ${r.map { it.toList() }}", r.all { it[0] > -.02f && it[1] > -.02f && it[2] < 1.02f && it[3] < 1.02f })
            val t = sc.where(sc.part("open:", "TRAY:BODY")!!); assertTrue("$s $a is big enough", t[3] - t[1] > .3f || t[2] - t[0] > .3f)
        }
    }

    @Test fun short_only_opens_the_case_and_ends_black() {
        val sh = shelf("snes", 4 / 3f)
        for (i in 1..16) assertNull(scene("snes", PlayView.BOTH, i / 20f, sh = sh, short = true).part("console:", "BODY"))
        assertEquals(0xFF, scene("snes", PlayView.BOTH, .8f, sh = sh, short = true).solids.single { it.kind == Kind.FADE }.paint.color ushr 24)
        assertEquals(0xFF, scene("snes", PlayView.CONSOLE, .8f, short = true).solids.single { it.kind == Kind.FADE }.paint.color ushr 24)
    }

    @Test fun long_after_the_end_it_is_still_black() { for (v in PlayView.entries) assertEquals(0xFF, scene("n64", v, 7f).solids.single { it.kind == Kind.FADE }.paint.color ushr 24) }

    @Test fun it_runs_backwards_to_the_shelf() {
        val p = state("snes").back(from = 2f, now = 5000)
        assertEquals(2f, p.at(5000), .001f); assertEquals(1f, p.at(5400), .01f); assertEquals(0f, p.at(9000), 0f); assertEquals(1.4f, state("snes").copy(freeze = 1.4f).at(99999), 0f)
        assertEquals("a held picture lets go", .5f, state("snes").copy(freeze = 2f).back(.5f, 5000).at(5000), .001f)
    }

    @Test fun losing_the_second_screen_moves_the_scene_to_the_one_left() {
        assertEquals(PlayView.BOTH, playView(1, false)); assertEquals(PlayView.CASE, playView(2, false)); assertEquals(PlayView.CASE, playView(1, true))
    }

    @Test fun a_game_that_is_not_on_this_shelf_comes_from_below() {
        val sh = shelf("gba", 4 / 3f); val p = Playing(Item(Cases.of("ps2"), "From search", "x"), "ps2", "iso", false, start)
        val sc = sh.play(p, ms(.017f), PlayView.CASE, true, 4 / 3f, 0f, 0f)
        assertTrue(sc.where(sc.part("open:", "TRAY:BODY")!!)[1] >= .95f); assertTrue(sc.solids.any { it.paint.tex == "front:gba" })
    }
}
