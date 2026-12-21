package com.ryzer.os

import org.junit.Assert.assertEquals
import org.junit.Test

class ThemeMixTest {
    private val have = setOf("ryzer-red", "lava", "ocean-deep")
    @Test fun emptyMixUsesCurrent() = assertEquals("ryzer-red", ThemeMix.source("colors", emptyMap(), "ryzer-red", have))
    @Test fun partFromOtherTheme() = assertEquals("lava", ThemeMix.source("wallpaper", mapOf("wallpaper" to "lava"), "ryzer-red", have))
    @Test fun otherPartsStayCurrent() = assertEquals("ryzer-red", ThemeMix.source("colors", mapOf("wallpaper" to "lava"), "ryzer-red", have))
    @Test fun missingSourceFallsBack() = assertEquals("ryzer-red", ThemeMix.source("colors", mapOf("colors" to "gone"), "ryzer-red", setOf("ryzer-red")))
    @Test fun fiveParts() = assertEquals(listOf("colors", "background", "wallpaper", "sounds", "icons"), ThemeMix.PARTS)
}
