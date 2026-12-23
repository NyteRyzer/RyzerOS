package com.ryzer.os.room

import org.junit.Assert.*
import org.junit.Test

class TextureBudgetTest {
    private val gone = ArrayList<Int>()
    private fun budget(limit: Long) = TextureBudget<Int>(limit) { gone.add(it) }

    @Test fun drops_the_least_recently_used_first() {
        val b = budget(30); b.add(1, 10); b.add(2, 10); b.add(3, 10); b.use(1); b.add(4, 10)
        assertEquals(listOf(2), gone); assertEquals(30L, b.used)
    }

    @Test fun holds_with_5000_covers() {
        val b = budget(24L shl 20)
        repeat(5000) { b.add(it, 500_000); assertTrue(b.used <= b.limit) }
        assertEquals(5000, gone.size + (b.used / 500_000).toInt())
    }

    @Test fun item_larger_than_the_budget_is_kept_alone() {
        val b = budget(30); b.add(1, 10); b.add(2, 99)
        assertEquals(listOf(1), gone); assertEquals(99L, b.used)
    }

    @Test fun adding_again_replaces() { val b = budget(30); b.add(1, 10); b.add(1, 20); assertEquals(20L, b.used); assertTrue(gone.isEmpty()) }

    @Test fun smaller_limit_applies_at_once() { val b = budget(30); b.add(1, 10); b.add(2, 10); b.limit = 10; assertEquals(listOf(1), gone) }
}
