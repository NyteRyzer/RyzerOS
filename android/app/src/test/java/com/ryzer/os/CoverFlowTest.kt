package com.ryzer.os

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CoverFlowTest {
    @Test fun centreIsFlat() {
        val s = CoverFlowMath.slot(0f, 800f)
        assertEquals(0f, s.angle, 0.001f); assertEquals(1f, s.scale, 0.001f); assertEquals(0f, s.dx, 0.001f)
    }
    @Test fun sidesTilt() {
        assertEquals(-55f, CoverFlowMath.slot(1f, 800f).angle, 0.001f)
        assertEquals(55f, CoverFlowMath.slot(-1f, 800f).angle, 0.001f)
        assertEquals(0.8f, CoverFlowMath.slot(3f, 800f).scale, 0.001f)
    }
    @Test fun spacing() {
        assertEquals(0.22f * 800 + 0.12f * 800, CoverFlowMath.slot(2f, 800f).dx, 0.01f)
        assertEquals(0.22f * 800, CoverFlowMath.slot(1f, 800f).dx, 0.01f)
    }
    @Test fun halfwayInterpolates() {
        val s = CoverFlowMath.slot(0.5f, 800f)
        assertEquals(-27.5f, s.angle, 0.01f); assertEquals(0.9f, s.scale, 0.001f); assertEquals(0.11f * 800, s.dx, 0.01f)
    }
    @Test fun symmetric() {
        for (o in listOf(0.3f, 1f, 2.5f)) {
            val a = CoverFlowMath.slot(o, 800f); val b = CoverFlowMath.slot(-o, 800f)
            assertEquals(a.dx, -b.dx, 0.001f); assertEquals(a.angle, -b.angle, 0.001f); assertEquals(a.scale, b.scale, 0.001f); assertEquals(a.z, b.z)
        }
    }
    @Test fun zOrder() {
        assertTrue(CoverFlowMath.slot(0f, 800f).z > CoverFlowMath.slot(1f, 800f).z)
        assertTrue(CoverFlowMath.slot(1f, 800f).z > CoverFlowMath.slot(2f, 800f).z)
    }
}
