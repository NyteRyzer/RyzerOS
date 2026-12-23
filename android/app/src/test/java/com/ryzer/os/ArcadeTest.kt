package com.ryzer.os

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ArcadeTest {
    @Test fun shimmersOnlyWhenIdle() {
        assertNull(Attract.shimmer(5999)); assertEquals(0f, Attract.shimmer(6000)!!, 0f)
        for (ms in 6000L..20_000L step 137) assertTrue(Attract.shimmer(ms)!! in 0f..1f)
        assertEquals(Attract.shimmer(6500)!!, Attract.shimmer(6500 + 2400)!!, 0.0001f)
    }

    @Test fun scores() = assertEquals(listOf("TIME" to "1H 02M", "PLAYS" to "12", "RATING" to "4/5"), HighScore.lines(3720, 12, 4))

    @Test fun neverPlayed() = assertEquals(listOf("TIME" to "0H 00M", "PLAYS" to "0", "RATING" to "-"), HighScore.lines(0, 0, 0))
}
