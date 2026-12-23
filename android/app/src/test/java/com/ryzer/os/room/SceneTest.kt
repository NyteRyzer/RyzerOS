package com.ryzer.os.room

import org.junit.Assert.*
import org.junit.Test

class SceneTest {
    private val items = List(60) { Item(Cases.of(listOf("ps2", "snes", "psx", "gba")[it % 4]), "Game $it") }
    private val shelves = listOf(ShelfItems("Recent", items.take(12), true), ShelfItems("All", items.drop(12), false))
    private fun scene(sel: Int, open: Float = 1f, aspect: Float = 4 / 3f) =
        ShelfScene(shelves).apply { select(1, sel); camera.jump(aimX(), aimY()); this.open = open }.build(aspect, 0f, 0f)

    private fun Scene.cases() = solids.filter { it.meshKey.endsWith("BODY") && it.meshKey.startsWith("case") }

    @Test fun draws_only_what_the_camera_can_see() {
        val many = List(2000) { Item(Cases.of(listOf("ps2", "snes", "psx", "gba")[it % 4]), "Game $it") }
        val sc = ShelfScene(listOf(ShelfItems("Recent", many, true), ShelfItems("All", many, false)))
        sc.select(1, 1000); sc.camera.jump(sc.aimX(), sc.aimY())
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
}
