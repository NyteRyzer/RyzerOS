package com.ryzer.os.room

import org.junit.Assert.*
import org.junit.Test

class SceneTest {
    private val items = List(60) { Item(Cases.of(listOf("ps2", "snes", "psx", "gba")[it % 4]), "Game $it") }
    private val shelves = listOf(ShelfItems("Recent", items.take(12), true), ShelfItems("All", items.drop(12), false))
    private fun scene(sel: Int, aspect: Float = 4 / 3f) =
        ShelfScene(shelves).apply { select(1, sel); aim(aspect); settle() }.build(aspect, 0f, 0f)

    private val systems = listOf("nes", "snes", "n64", "gc", "wii", "wiiu", "switch", "gb", "gbc", "gba", "nds", "3ds", "psx", "ps2", "psp", "psvita",
        "genesis", "mastersystem", "segacd", "saturn", "dreamcast", "gamegear", "ngpc", "pce", "atari2600", "arcade", "dos")
    private val consoles = listOf("nes", "snes", "n64", "genesis", "mastersystem", "snes", "atari2600", "nes", "pce", "n64", "genesis", "dos", "snes", "mastersystem", "nes")
        .mapIndexed { i, s -> Item(Cases.of(s), "Console game $i") }

    private fun Scene.cases() = solids.filter { it.meshKey.endsWith("BODY") && it.meshKey.startsWith("case") }

    @Test fun draws_only_what_the_camera_can_see() {
        val many = List(2000) { Item(Cases.of(listOf("ps2", "snes", "psx", "gba")[it % 4]), "Game $it") }
        val sc = ShelfScene(listOf(ShelfItems("Recent", many, true), ShelfItems("All", many, false)))
        sc.select(1, 1000); sc.aim(4 / 3f); sc.settle()
        val n = sc.build(4 / 3f, 0f, 0f).cases().size
        assertTrue("$n", n in 20..75)
    }

    @Test fun chosen_game_is_in_the_picture() {
        val s = scene(20); val front = s.solids.single { it.paint.tex == "front:Game 32" }
        val p = (s.projection * s.view * front.model).point(0f, .6f, 0f)
        assertTrue("${p.toList()}", p[0] in -.5f..5f && p[0] < .5f && p[1] in -1f..1f)
    }

    @Test fun every_mesh_key_means_one_mesh() {
        val seen = HashMap<String, Int>()
        for (sel in 0..40) for (x in scene(sel).solids) assertEquals(x.meshKey, seen.getOrPut(x.meshKey) { x.mesh().indices.size }, x.mesh().indices.size)
    }

    @Test fun edges_are_filled_on_wide_and_tall_screens() {
        for (a in listOf(.6f, 1f, 4 / 3f, 16 / 9f, 2.4f)) {
            val s = scene(20, aspect = a); val vp = s.projection * s.view
            val xs = s.solids.filter { it.meshKey == "wall" }.flatMap { w -> listOf(-WALL_HALF, WALL_HALF).map { (vp * w.model).point(it, 0f, 0f)[0] } }
            assertTrue("$a", xs.min() < -1f && xs.max() > 1f)
        }
    }

    @Test fun an_empty_shelf_can_be_drawn() {
        val s = ShelfScene(listOf(ShelfItems("Empty", emptyList(), true))); s.select(0, 0)
        assertTrue(s.build(1.3f, 0f, 0f).solids.isNotEmpty())
    }

    private fun settled(items: List<Item>, top: Float, bottom: Float, aspect: Float, index: Int = 0) =
        ShelfScene(listOf(ShelfItems("All", items, false), ShelfItems("Next", items, true))).apply {
            insets(top, bottom); select(0, index); aim(aspect); settle(); build(aspect, 0f, 0f)
        }

    @Test fun every_case_stands_between_the_bars() {
        // tabs and name: 78 of 480 high; hints: 38 of 480. One screen: the strip makes it 140.
        for (top in listOf(78f, 140f)) for (id in systems) for (aspect in listOf(1.333f, 1.148f, 1.778f, .8f)) {
            val r = settled(listOf(Item(Cases.of(id), "Game")), top / 480, 38f / 480, aspect).chosenRect()!!
            assertTrue("$id $top $aspect top ${r.top}", r.top >= top / 480 - .005f)
            assertTrue("$id $top $aspect bottom ${r.bottom}", r.bottom <= 1 - 38f / 480)
            assertTrue("$id $top $aspect sides", r.left >= 0 && r.right <= 1)
        }
    }

    @Test fun the_next_shelf_can_be_seen_below() {
        val s = settled(consoles, .16f, .08f, 1.333f, 7)
        assertTrue(s.rects.any { it.shelf == 1 && it.top < .8f })
    }

    @Test fun touching_a_case_picks_it() {
        val s = settled(consoles, .16f, .08f, 1.333f, 7)
        assertEquals(0 to 7, s.chosenRect()!!.let { s.pick((it.left + it.right) / 2, (it.top + it.bottom) / 2) })
        for (r in s.rects.filter { it.shelf == 0 && it.index != 7 && it.left > 0 && it.right < 1 }) {
            val hit = s.pick((r.left + r.right) / 2, (r.top + r.bottom) / 2)
            assertTrue("${r.index} gave $hit", hit != null && hit.first == 0 && kotlin.math.abs(hit.second - r.index) <= 1)
        }
        assertNull(s.pick(.01f, .2f))
    }

    @Test fun two_games_with_the_same_name_keep_their_own_pictures() {
        val two = listOf(Item(Cases.of("gb"), "Tetris", "a"), Item(Cases.of("nes"), "Tetris", "b", 0xFF102030.toInt()))
        val s = ShelfScene(listOf(ShelfItems("All", two, true))).apply { aim(1.3f); settle() }.build(1.3f, 0f, 0f)
        assertEquals(setOf("front:a", "front:b"), s.solids.mapNotNull { it.paint.tex }.filter { it.startsWith("front") }.toSet())
        assertTrue(s.solids.any { it.meshKey.startsWith("case") && it.paint.color == 0xFF102030.toInt() })
    }

    @Test fun other_shelves_wait_right_above_and_below() {
        val long = List(300) { Item(Cases.of("gba"), "L$it") }; val short = List(9) { Item(Cases.of("nes"), "S$it") }
        val s = ShelfScene(listOf(ShelfItems("Long", long, false), ShelfItems("Short", short, false))); s.insets(.16f, .08f)
        s.select(0, 280); s.aim(1.333f); s.settle(); s.build(1.333f, 0f, 0f)
        assertTrue("the short shelf can be seen", s.rects.count { it.shelf == 1 } == 9)
        val x = s.camera.x; s.select(1, 0); s.aim(1.333f); s.settle(); s.build(1.333f, 0f, 0f)
        assertEquals("straight down", x, s.camera.x, .01f)
        s.select(0, 280); s.aim(1.333f); s.settle(); s.build(1.333f, 0f, 0f)
        assertNotNull(s.rects.firstOrNull { it.shelf == 0 && it.index == 280 })
    }

    @Test fun the_old_game_goes_back_while_the_new_one_comes_out() {
        val s = ShelfScene(shelves); s.select(1, 5); s.aim(1.3f); s.settle(); s.step(9f); s.select(1, 6)
        s.build(1.3f, 0f, 0f); val before = s.rects.first { it.shelf == 1 && it.index == 5 }.let { it.right - it.left }
        s.step(.05f); s.build(1.3f, 0f, 0f); val during = s.rects.first { it.shelf == 1 && it.index == 5 }.let { it.right - it.left }
        s.step(9f); s.build(1.3f, 0f, 0f); val after = s.rects.first { it.shelf == 1 && it.index == 5 }.let { it.right - it.left }
        assertTrue("$before $during $after", before > during && during > after)
        assertFalse(s.step(.1f))
    }

    @Test fun covers_that_arrive_late_do_not_jerk_the_picture() {
        fun made(id: String) = ShelfScene(listOf(ShelfItems("All", List(20) { Item(Cases.of("snes"), "G$it", "$id$it") }, false)))
        val a = made("a"); a.select(0, 2); a.aim(1.3f); a.settle(); a.select(0, 9); a.aim(1.3f); a.camera.step(.05f); a.step(.05f)
        val b = made("b"); b.select(0, 9); b.goOnFrom(a, 1.3f)
        assertEquals("still travelling from where it was", a.camera.x, b.camera.x, .01f)
        assertTrue("and still coming out", b.step(.01f))
    }
    @Test fun another_shelf_list_starts_at_rest() {
        val a = ShelfScene(shelves); a.select(1, 5); a.aim(1.3f); a.settle()
        val b = ShelfScene(shelves.take(1)); b.select(0, 0); b.goOnFrom(a, 1.3f)
        assertFalse(b.step(.1f)); assertFalse(b.camera.step(.1f))
    }
    @Test fun a_top_screen_without_a_game_is_just_the_room() = assertTrue(heroScene(null, 0f, 1.3f, 0f, 0f).solids.none { it.meshKey.startsWith("case") })

    @Test fun close_up_a_device_fills_the_space_between_the_bars() {
        for (spec in listOf(Cases.PHONE, Cases.TABLET)) for (aspect in listOf(640 / 480f, 1240 / 1080f, 1920 / 1080f)) {
            val s = ShelfScene(listOf(ShelfItems("Android", listOf(Item(Cases.TABLET, "T"), Item(Cases.PHONE, "P")), true))); val top = 80f / 480; val bottom = 38f / 480
            s.insets(top, bottom); s.select(0, if (spec === Cases.TABLET) 0 else 1); s.zoom = true; s.aim(aspect); s.settle(); s.build(aspect, 0f, 0f)
            val body = s.chosenRect()!!; val screen = deviceScreen(spec, aspect, top, bottom)
            assertTrue("$aspect", body.top >= top - .005f && body.bottom <= 1 - bottom + .005f && body.left >= -.005f && body.right <= 1.005f)
            assertTrue("fills it", body.bottom - body.top > .8f * (1 - top - bottom) || body.right - body.left > .85f)
            assertTrue("the screen is inside the body", screen.left > body.left && screen.right < body.right && screen.top > body.top && screen.bottom < body.bottom)
            s.zoom = false; s.aim(aspect); s.settle(); s.build(aspect, 0f, 0f)
            assertTrue("back on the shelf", s.chosenRect()!!.let { it.bottom - it.top } < body.bottom - body.top)
        }
    }

    @Test fun shelves_filled_again_stay_where_they_are() {
        fun made() = ShelfScene(listOf(ShelfItems("Long", List(300) { Item(Cases.of("nes"), "N$it") }, false), ShelfItems("Short", List(20) { Item(Cases.of("snes"), "S$it") }, false)))
        val a = made(); a.select(0, 280); a.aim(1.33f); a.settle(); a.build(1.33f, 0f, 0f)
        a.select(1, 3); a.aim(1.33f); a.settle(); a.build(1.33f, 0f, 0f)
        val was = a.chosenRect()!!
        val b = made(); b.select(1, 3); b.goOnFrom(a, 1.33f); b.aim(1.33f); b.build(1.33f, 0f, 0f)
        val now = b.chosenRect()
        assertNotNull("still in the picture", now); assertEquals(was.left, now!!.left, .01f); assertEquals(was.top, now.top, .01f)
    }

    private fun row(sys: List<String>, open: Boolean, face: Boolean = true) = listOf(ShelfItems("Recent", sys.mapIndexed { i, x -> Item(Cases.of(x), "Game $i", open = open && i == 0) }, face))
    private fun standing(shelves: List<ShelfItems>, index: Int, aspect: Float = 4 / 3f) = ShelfScene(shelves).apply { insets(.17f, .08f); select(0, index); aim(aspect); settle() }
    private fun Scene.lid() = solids.single { it.meshKey.endsWith("LID:BODY") }
    private fun Solid.xs() = mesh().corners().map { model.point(it[0], it[1], it[2])[0] }

    @Test fun a_paused_game_stands_open_and_empty() {
        val s = standing(row(listOf("snes", "ps2", "gba"), true), 0).build(4 / 3f, 0f, 0f)
        s.lid(); assertTrue(s.solids.none { "media:" in it.meshKey }); assertEquals(2, s.cases().size)
        assertEquals("an arcade game has no case to open", 3, standing(row(listOf("arcade", "ps2", "gba"), true), 0).build(4 / 3f, 0f, 0f).cases().size)
    }

    @Test fun its_lid_covers_no_other_game() {
        for (sys in systems - "arcade") for (chosen in 0..2) {
            val s = standing(row(listOf(sys, "ps2", "gba"), true), chosen).build(4 / 3f, 0f, 0f)
            assertTrue("$sys $chosen", s.lid().xs().max() < s.cases().minOf { it.xs().min() })
        }
    }

    @Test fun quitting_shuts_it_smoothly() {
        val a = standing(row(listOf("snes", "ps2"), true), 0); val b = ShelfScene(row(listOf("snes", "ps2"), false)).apply { insets(.17f, .08f); select(0, 0); goOnFrom(a, 4 / 3f) }
        fun far() = b.build(4 / 3f, 0f, 0f).solids.firstOrNull { it.meshKey.endsWith("LID:BODY") }?.xs()?.let { it.max() - it.min() } ?: 0f
        assertTrue(far() > 0f); var frames = 0
        while (b.build(4 / 3f, 0f, 0f).solids.any { it.meshKey.startsWith("open:") }) { b.step(1 / 60f); assertTrue(++frames < 40) }
        assertTrue("$frames", frames in 20..30)
    }

    private fun turned(sys: String, a: Float, face: Boolean): Pair<ShelfScene.Rect, Scene> {
        val sc = ShelfScene(row(List(5) { sys }, false, face)).apply { insets(.17f, .08f); select(0, 2); turned = true; back = "x"; aim(a); settle() }; val s = sc.build(a, 0f, 0f)
        return sc.chosenRect()!! to s
    }

    @Test fun turned_the_back_faces_you_and_leaves_room_for_the_list() {
        for (sys in systems) for (face in listOf(true, false)) {
            for (a in listOf(1.148f, 4 / 3f, 16 / 9f)) { val (r, s) = turned(sys, a, face)
                assertTrue("$sys $a ${r.left} ${r.top} ${r.right} ${r.bottom}", r.right <= .44f && r.left >= .02f && r.top >= .17f && r.bottom <= .92f)
                assertTrue("$sys $a big enough", r.right - r.left > .28f || r.bottom - r.top > .5f)
                val m = s.solids.single { it.paint.tex == "back:x" }.model.m; assertEquals(-1f, m[10], .001f) }
            assertTrue(turned(sys, 1f, face).first.bottom <= .5f)
        }
    }

    @Test fun turning_a_case_never_pushes_it_into_its_neighbours() {
        for (face in listOf(true, false)) for (i in -10..10) {
            val sc = standing(row(List(5) { "snes" }, false, face), 2).apply { spin = i * .29f }; val s = sc.build(4 / 3f, 0f, 0f)
            val mine = s.cases().maxByOrNull { it.model.m[14] }!!; val behind = mine.mesh().corners().minOf { mine.model.point(it[0], it[1], it[2])[2] }
            for (o in s.cases()) if (o !== mine) { val f = o.mesh().corners().maxOf { o.model.point(it[0], it[1], it[2])[2] }
                val apart = o.xs().max() <= mine.xs().min() + .001f || o.xs().min() >= mine.xs().max() - .001f
                assertTrue("$face $i", apart || behind >= f - .001f) }
        }
    }

    @Test fun beside_a_list_the_chosen_case_is_left_of_it() {
        val c = Cases.of("snes"); val s = ShelfScene(listOf(ShelfItems("a", List(9) { Item(c, "g$it") }, false)))
        fun middle(aspect: Float, aside: Boolean): Pair<Float, Float> { s.aside = aside; s.select(0, 4); s.aim(aspect); s.settle(); s.build(aspect, 0f, 0f); return s.chosenRect()!!.let { (it.left + it.right) / 2 to (it.top + it.bottom) / 2 } }
        assertEquals(.5f, middle(1.78f, false).first, .02f); assertEquals(.225f, middle(1.78f, true).first, .03f)
        assertEquals("above it on a narrow screen", .5f, middle(1f, true).first, .02f); assertTrue(s.chosenRect()!!.bottom <= .4f)
    }
}
