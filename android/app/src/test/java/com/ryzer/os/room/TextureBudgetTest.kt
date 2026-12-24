package com.ryzer.os.room

import org.junit.Assert.*
import org.junit.Test

class TextureBudgetTest {
    private val gone = ArrayList<Int>()
    private fun budget(limit: Long) = TextureBudget<Int>(limit) { gone.add(it) }
    private fun TextureBudget<Int>.later() { newFrame(); newFrame() }

    @Test fun drops_the_least_recently_used_first() {
        val b = budget(30); b.add(1, 10); b.add(2, 10); b.add(3, 10); b.later(); b.use(1); b.add(4, 10)
        assertEquals(listOf(2), gone); assertEquals(30L, b.used)
    }

    @Test fun holds_with_5000_covers() {
        val b = budget(24L shl 20)
        repeat(5000) { b.later(); b.add(it, 500_000); assertTrue(b.used <= b.limit) }
        assertEquals(5000, gone.size + (b.used / 500_000).toInt())
    }

    @Test fun item_larger_than_the_budget_is_kept_alone() {
        val b = budget(30); b.add(1, 10); b.later(); b.add(2, 99)
        assertEquals(listOf(1), gone); assertEquals(99L, b.used)
    }

    @Test fun adding_again_replaces() { val b = budget(30); b.add(1, 10); b.add(1, 20); assertEquals(20L, b.used); assertTrue(gone.isEmpty()) }

    @Test fun smaller_limit_applies_at_once() { val b = budget(30); b.add(1, 10); b.add(2, 10); b.later(); b.limit = 10; assertEquals(listOf(1), gone) }

    /** Otherwise two pictures that are both in view would push each other out for ever. */
    @Test fun what_is_in_the_picture_stays_even_over_the_budget() {
        val b = budget(30); val there = HashSet<Int>(); var loads = 0
        repeat(50) { b.newFrame(); for (k in 1..5) { if (k in there && k !in gone) b.use(k) else { gone.remove(k); b.add(k, 10); there += k; loads++ } } }
        assertEquals(5, loads); assertEquals(50L, b.used)
        b.later(); assertEquals("over the budget only while it is needed", 30L, b.used)
    }

    @Test fun pictures_go_to_the_chip_by_time() {
        assertTrue("two always", mayUpload(0, 50f, 16f)); assertTrue(mayUpload(1, 50f, 16f))
        assertTrue("more while it is quick", mayUpload(5, 1f, 16f)); assertFalse("never a stutter", mayUpload(2, 4.1f, 16f))
        assertTrue("slow frames carry more", mayUpload(9, 30f, 170f)); assertFalse(mayUpload(9, 45f, 170f))
        assertFalse("a pause between frames is not a slow frame", mayUpload(9, 60f, 5000f))
    }
}
