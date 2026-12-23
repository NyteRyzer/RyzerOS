package com.ryzer.os

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class TwinLensTest {
    @Test fun noDepthWithoutAnimations() { for (l in 0..2) assertEquals(0f, Parallax.offset(3f, l, false), 0f) }
    @Test fun atRestEverythingLinesUp() { for (l in 0..2) assertEquals(0f, Parallax.offset(0f, l, true), 0f) }
    @Test fun neverMovesTooFar() { for (p in -100..100) for (l in 0..2) assertTrue(abs(Parallax.offset(p.toFloat(), l, true)) <= Parallax.MAX) }
    @Test fun nearerLayersMoveMore() {
        val (bg, art, title) = (0..2).map { abs(Parallax.offset(1f, it, true)) }
        assertTrue(title > art && art > bg && bg > 0f)
    }
    @Test fun zoom() {
        assertEquals(2, Zoom.rows(3, true)); assertEquals(2, Zoom.rows(2, true)); assertEquals(4, Zoom.rows(4, false)); assertEquals(3, Zoom.rows(2, false)); assertEquals(3, Zoom.rows(9, true))
    }

    @Test fun theQuickMenuComboLeavesIconsAlone() {
        for (start in 2..4) for (zoomIn in listOf(true, false)) { val k = ZoomKeys(); k.press(start, zoomIn); assertEquals(start, k.undo()) }
        val k = ZoomKeys(); assertEquals(null, k.undo()); assertEquals(2, k.press(3, true)); k.undo(); assertEquals(null, k.undo())
    }
}
