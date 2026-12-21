package com.ryzer.os

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BulkTest {
    @Test fun toggleAddsAndRemoves() {
        val b = BulkSelection()
        b.toggle("a"); b.toggle("b"); b.toggle("a")
        assertEquals(setOf("b"), b.keys)
    }
    @Test fun allThenAllClears() {
        val b = BulkSelection()
        b.all(listOf("a", "b")); assertEquals(setOf("a", "b"), b.keys)
        b.all(listOf("a", "b")); assertTrue(b.keys.isEmpty())
    }
    @Test fun allAfterSomeTicksEverything() {
        val b = BulkSelection(); b.toggle("a")
        b.all(listOf("a", "b", "c")); assertEquals(setOf("a", "b", "c"), b.keys)
    }
    @Test fun pausedGameIsNeverDeleted() {
        val b = BulkSelection(); b.toggle("a"); b.toggle("b")
        assertEquals(listOf("a"), b.deletable("b"))
        assertEquals(listOf("a", "b"), b.deletable(null))
    }
    @Test fun clearEmpties() {
        val b = BulkSelection(); b.toggle("a"); b.clear(); assertTrue(b.keys.isEmpty())
    }
}
