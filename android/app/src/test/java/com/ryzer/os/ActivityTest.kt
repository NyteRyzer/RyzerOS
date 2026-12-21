package com.ryzer.os

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import java.util.TimeZone

class ActivityTest {
    private val day = 86_400_000L
    private val now = 20_000L * day + 15 * 3600_000L   // 15:00 UTC on day 20000

    @Before fun utc() = TimeZone.setDefault(TimeZone.getTimeZone("UTC"))

    @Test fun bucketsByStartDay() {
        val s = listOf(Triple("k", now - 3600_000L, 600L), Triple("k", now - day, 1200L))
        val d = Activity.daily(s, "k", now, 7)
        assertArrayEquals(intArrayOf(0, 0, 0, 0, 0, 20, 10), d)
    }

    @Test fun otherGamesIgnored() {
        assertArrayEquals(IntArray(7), Activity.daily(listOf(Triple("x", now, 600L)), "k", now, 7))
    }

    @Test fun lengthMatchesDays() = assertEquals(30, Activity.daily(emptyList(), "k", now, 30).size)

    @Test fun olderThanWindowDropped() {
        assertArrayEquals(IntArray(7), Activity.daily(listOf(Triple("k", now - 8 * day, 600L)), "k", now, 7))
    }
}

class ShotMatchTest {
    private val start = 1_000_000_000L
    private val sessions = listOf(Triple("a", start, 600L))   // 10 minutes

    @Test fun insideSession() = assertEquals("a", ShotMatch.gameFor(start + 60_000, sessions))

    @Test fun graceWindow() {
        assertEquals("a", ShotMatch.gameFor(start + 600_000 + 59_000, sessions))
        assertEquals(null, ShotMatch.gameFor(start + 600_000 + 61_000, sessions))
        assertEquals(null, ShotMatch.gameFor(start - 1_000, sessions))
    }

    @Test fun overlapPicksLatestStart() {
        val s = listOf(Triple("b", start + 120_000, 300L), Triple("a", start, 600L))
        assertEquals("b", ShotMatch.gameFor(start + 200_000, s))
    }

    @Test fun noSessionNoGame() = assertEquals(null, ShotMatch.gameFor(start, emptyList()))
}
