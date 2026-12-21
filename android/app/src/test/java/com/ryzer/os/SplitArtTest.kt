package com.ryzer.os

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SplitArtTest {
    @Test fun halvesMeet() {
        val (top, bottom) = SplitArt.halves(400, 600, 853f, 480f, 640f, 480f)
        assertEquals(top[3], bottom[1], 0.01f)            // the two screens show touching slices
        assertEquals(top[1], 600f - bottom[3], 0.5f)       // cropped evenly top and bottom (cover fit)
    }

    @Test fun squareArtFills() {
        val (top, bottom) = SplitArt.halves(500, 500, 853f, 480f, 640f, 480f)
        for (r in listOf(top, bottom)) for (v in r) assertTrue("$v out of the picture", v >= -0.01f && v <= 500.01f)
    }

    @Test fun topShareFollowsScreenHeights() {
        // equal heights: the top screen gets the upper half of the picture
        val (top, _) = SplitArt.halves(400, 800, 640f, 480f, 640f, 480f)
        assertEquals(400f, top[3], 1f)
    }
}
