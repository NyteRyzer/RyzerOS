package com.ryzer.os

import com.ryzer.os.WaveTint.Part.*
import org.junit.Assert.assertEquals
import org.junit.Test

class WaveTintTest {
    @Test fun dayParts() = assertEquals(listOf(NIGHT, DAWN, DAWN, DAY, DAY, DUSK, DUSK, NIGHT), listOf(4, 5, 7, 8, 16, 17, 19, 20).map(WaveTint::part))
}
