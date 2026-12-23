package com.ryzer.os

import org.junit.Assert.assertEquals
import org.junit.Test

class WaveNavTest {
    private val g = listOf(listOf("continue"), listOf("gba", "snes", "psp"), emptyList(), listOf("stats"), listOf("settings"))

    @Test fun rememberedPerCategoryAndSkipsEmpty() {
        val n = WaveNav().apply { update(g) }
        n.right(); n.down(); n.down(); assertEquals(1 to 2, n.cat to n.item)
        n.right(); assertEquals(3, n.cat)          // Collections is empty
        n.left(); assertEquals(1 to 2, n.cat to n.item)
    }

    @Test fun wrapsSidewaysAndStopsAtListEnds() {
        val n = WaveNav().apply { update(g) }
        n.left(); assertEquals(4, n.cat)
        n.right(); assertEquals(0, n.cat)
        n.right(); n.up(); assertEquals(0, n.item)
        repeat(9) { n.down() }; assertEquals(2, n.item)
    }

    @Test fun followsTheItemWhenTheListChanges() {
        val n = WaveNav().apply { update(g) }; n.right(); n.down()          // snes
        n.update(listOf(listOf("suspended", "continue"), listOf("gb", "gba", "nes", "snes"), emptyList(), listOf("stats"), emptyList()))
        assertEquals(1 to 3, n.cat to n.item)
    }

    @Test fun leavesACategoryThatBecameEmpty() {
        val n = WaveNav().apply { update(g) }; n.right()
        n.update(listOf(listOf("continue"), emptyList(), emptyList(), listOf("stats"), listOf("settings")))
        assertEquals(3 to 0, n.cat to n.item)
    }

    @Test fun emptyEverywhereIsSafe() {
        val n = WaveNav().apply { update(List(5) { emptyList() }) }; n.right(); n.down(); n.up(); n.left(); assertEquals(0, n.item)
    }

    @Test fun selectIsClamped() { val n = WaveNav().apply { update(g) }; n.select(1, 99); assertEquals(1 to 2, n.cat to n.item) }

    @Test fun goKeepsTheRememberedItemAndIgnoresEmpty() {
        val n = WaveNav().apply { update(g) }; n.right(); n.down(); n.go(3); n.go(1); assertEquals(1 to 1, n.cat to n.item)
        n.go(2); assertEquals(1, n.cat)
    }

    @Test fun tileMemory() {
        assertEquals(2, TileMemory.find(listOf("a", "b", "c"), "c", 0))
        assertEquals(1, TileMemory.find(listOf("a", "b"), "gone", 5))
        assertEquals(0, TileMemory.find(emptyList(), null, 3))
    }
}
