package com.ryzer.os.room

import org.junit.Assert.*
import org.junit.Test

class DeskTest {
    private val kinds = listOf("random", "search", "stats", "tools", "themes", "settings", "device", "notifications", "wrapped", "profile")
    private fun size(parts: List<DeskPart>): FloatArray { val b = parts.map { bounds(listOf(it.mesh()), it.at) }; return FloatArray(6) { i -> if (i < 3) b.minOf { it[i] } else b.maxOf { it[i] } } }

    @Test fun every_tool_is_an_object_of_its_own() { assertEquals(kinds.size, kinds.map { k -> Desk.build(k).map { it.key } }.toSet().size); for (k in kinds) assertTrue(k, Desk.build(k).size > 1) }
    @Test fun they_stand_on_the_desk_and_fit() { for (k in kinds + "notifications:new") { val b = size(Desk.build(k))
        assertTrue("$k ${b.toList()}", b[0] >= -.655f && b[3] <= .655f && b[1] >= -.005f && b[4] <= 1.305f && b[2] >= -.455f && b[5] <= .455f); assertEquals(k, 0f, b[1], .01f); assertTrue("$k is big enough", b[4] > .6f || b[3] - b[0] > .9f) } }
    @Test fun they_are_light() { assertTrue("${kinds.sumOf { k -> Desk.build(k).sumOf { it.mesh().indices.size / 3 } }}", kinds.sumOf { k -> Desk.build(k).sumOf { it.mesh().indices.size / 3 } } <= 12000) }
    @Test fun every_face_points_outwards() { for (k in kinds + "notifications:new") for (p in Desk.build(k)) assertFacesPointOutwards("$k ${p.key}", p.mesh()) }
    @Test fun something_unknown_is_still_a_labelled_box() { assertEquals(1, Desk.build("later").size) }
    @Test fun a_key_means_one_shape() { val seen = HashMap<String, Int>(); for (k in kinds + "notifications:new") for (p in Desk.build(k)) assertEquals(p.key, seen.getOrPut(p.key) { p.mesh().indices.size }, p.mesh().indices.size) }
    @Test fun new_alerts_put_a_tag_on_the_bell() { assertTrue(Desk.build("notifications:new").size > Desk.build("notifications").size) }

    private fun desk(chosen: Int, aspect: Float, top: Float = .17f) = ShelfScene(listOf(ShelfItems("Tools", kinds.map { Item(Desk.SPEC, it, desk = it) }, true)))
        .apply { insets(top, .08f); select(0, chosen); aim(aspect); settle() }
    private fun Scene.box(o: Solid): FloatArray { val vp = projection * view; val p = o.mesh().corners().map { val w = o.model.point(it[0], it[1], it[2]); vp.point(w[0], w[1], w[2]) }
        return floatArrayOf((p.minOf { it[0] } + 1) / 2, (1 - p.maxOf { it[1] }) / 2, (p.maxOf { it[0] } + 1) / 2, (1 - p.minOf { it[1] }) / 2) }
    private fun Scene.cards() = solids.filter { it.paint.tex?.startsWith("card:") == true }

    @Test fun name_cards_never_hide_an_object_or_each_other() {
        for (a in listOf(4 / 3f, 16 / 9f, 1f)) for (top in listOf(.17f, .3f)) for (c in kinds.indices) {
            val s = desk(c, a, top).build(a, 0f, 0f); val cards = s.cards().map { s.box(it) }; val things = s.solids.filter { it.meshKey.startsWith("desk:") && it.paint.tex?.startsWith("card:") != true }.map { s.box(it) }
            assertTrue(cards.isNotEmpty())
            for ((i, x) in cards.withIndex()) for ((j, y) in cards.withIndex()) if (i < j) assertTrue("$a $c", x[2] <= y[0] || y[2] <= x[0])
            for (x in cards) for (y in things) assertTrue("$a $c ${x.toList()} ${y.toList()}", x[2] <= y[0] || y[2] <= x[0] || x[1] >= y[3] - .004f)
            val mine = s.box(s.cards().single { it.paint.tex == "card:" + kinds[c] })
            assertTrue("$a $c in the picture ${mine.toList()}", mine[0] >= 0 && mine[2] <= 1 && mine[3] <= .92f); assertTrue("can be read", mine[3] - mine[1] >= .05f)
        }
    }

    @Test fun a_tap_finds_the_object_and_its_card() {
        val sc = desk(4, 4 / 3f); val s = sc.build(4 / 3f, 0f, 0f)
        for (o in s.cards()) { val r = s.box(o); val x = (r[0] + r[2]) / 2; if (x !in 0f..1f) continue; val i = kinds.indexOf(o.paint.tex!!.substringAfter(':'))
            assertEquals(0 to i, sc.pick(x, (r[1] + r[3]) / 2)); assertEquals(0 to i, sc.pick(x, r[1] - .1f)) }
    }
}
