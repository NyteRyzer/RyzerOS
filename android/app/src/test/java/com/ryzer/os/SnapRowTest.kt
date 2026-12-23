package com.ryzer.os

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SnapRowTest {
    @Test fun holdingSpeedsUp() = assertEquals(listOf(1, 1, 2, 2, 4, 4), listOf(0, 4, 5, 11, 12, 99).map(SnapMotion::step))

    @Test fun stopsAtTheEnds() {
        assertEquals(9, SnapMotion.target(8, 1, 12, 10)); assertEquals(0, SnapMotion.target(1, -1, 12, 10)); assertEquals(0, SnapMotion.target(0, 1, 0, 0))
    }

    @Test fun slidesWithoutOvershooting() {
        var p = 0f
        repeat(60) { val n = SnapMotion.ease(p, 5f, 1 / 60f); assertTrue("$p -> $n", n >= p && n <= 5f); p = n }
        assertEquals(5f, p, 0.01f)
        assertTrue(SnapMotion.ease(0f, 5f, 0.1f) <= 5f)
    }

    @Test fun monthStartsOnItsWeekday() {
        val c = MonthGrid.cells(3, 30)
        assertEquals(listOf(null, null, null, 1), c.take(4)); assertEquals(30, c.filterNotNull().last()); assertEquals(0, c.size % 7)
    }
}
