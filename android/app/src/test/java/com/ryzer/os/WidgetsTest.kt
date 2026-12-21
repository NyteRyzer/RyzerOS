package com.ryzer.os

import org.junit.Assert.assertEquals
import org.junit.Test

class WidgetsTest {
    private val all = listOf("clock", "last", "random", "picture", "today", "weather", "challenge")

    @Test fun autoWaitsTenSeconds() {
        assertEquals(false, TopScreenMode.showWidgets("auto", 9_999))
        assertEquals(true, TopScreenMode.showWidgets("auto", 10_000))
    }

    @Test fun heroNeverWidgets() = assertEquals(false, TopScreenMode.showWidgets("hero", 600_000))
    @Test fun widgetsAlways() = assertEquals(true, TopScreenMode.showWidgets("widgets", 0))

    @Test fun emptyLibraryShowsOnlyUsefulWidgets() =
        assertEquals(listOf("clock", "challenge"),
            TopScreenMode.usefulWidgets(all, hasGames = false, hasPlayed = false, weatherSet = false, hasPicture = false, goalOn = false))

    @Test fun everythingAvailable() =
        assertEquals(all, TopScreenMode.usefulWidgets(all, hasGames = true, hasPlayed = true, weatherSet = true, hasPicture = true, goalOn = true))

    @Test fun orderKept() =
        assertEquals(listOf("challenge", "clock"),
            TopScreenMode.usefulWidgets(listOf("challenge", "clock"), hasGames = true, hasPlayed = true, weatherSet = true, hasPicture = true, goalOn = true))

    // "today" needs the daily goal or some play today-worth data: it shows whenever you've played at all
    @Test fun todayNeedsPlay() =
        assertEquals(listOf("today"), TopScreenMode.usefulWidgets(listOf("today"), hasGames = true, hasPlayed = true, weatherSet = false, hasPicture = false, goalOn = false))
}
