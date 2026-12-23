package com.ryzer.os.room

import org.junit.Assert.*
import org.junit.Test
import kotlin.math.abs
import kotlin.math.max

class SurfacesTest {
    private fun lum(c: Int) = (c shr 8) and 0xFF

    @Test fun textures_tile() {
        val n = 128
        for ((name, t) in listOf("oak" to Surfaces.wood(n, false), "walnut" to Surfaces.wood(n, true), "plaster" to Surfaces.plaster(n))) {
            var insideX = 0; var insideY = 0; var seamX = 0; var seamY = 0
            for (i in 0 until n) for (j in 0 until n - 1) {
                insideX = max(insideX, abs(lum(t[i * n + j]) - lum(t[i * n + j + 1]))); insideY = max(insideY, abs(lum(t[j * n + i]) - lum(t[(j + 1) * n + i])))
            }
            for (i in 0 until n) { seamX = max(seamX, abs(lum(t[i * n + n - 1]) - lum(t[i * n]))); seamY = max(seamY, abs(lum(t[(n - 1) * n + i]) - lum(t[i]))) }
            assertTrue("$name $seamX>$insideX", seamX <= insideX); assertTrue("$name $seamY>$insideY", seamY <= insideY)
        }
    }

    @Test fun textures_are_not_flat() = assertTrue(Surfaces.wood(64, false).toSet().size > 50)
    @Test fun same_name_same_poster() = assertEquals(posterStyle("Moon Harbour"), posterStyle("Moon Harbour"))
    @Test fun all_layouts_and_palettes_are_used() {
        val s = (1..200).map { posterStyle("Game $it") }
        assertEquals(6, s.map { it.layout }.toSet().size); assertEquals(PALETTES.size, s.map { it.palette }.toSet().size)
    }
    @Test fun wood_is_quick() { val t = System.nanoTime(); Surfaces.wood(512, true); assertTrue(System.nanoTime() - t < 1_000_000_000L) }
}
