package com.ryzer.os

import org.junit.Assert.assertEquals
import org.junit.Test

class SuspendTest {
    private val now = 1_800_000_000_000L

    @Test fun showsWhilePausedAndInLibrary() = assertEquals(true, Suspend.shows("k", now - 60_000, now, true))
    @Test fun hiddenAfter12h() = assertEquals(false, Suspend.shows("k", now - 12 * 3600_000L - 1, now, true))
    @Test fun hiddenWhenGameGone() = assertEquals(false, Suspend.shows("k", now, now, false))
    @Test fun hiddenWithoutKey() = assertEquals(false, Suspend.shows(null, now, now, true))

    @Test fun labels() {
        assertEquals("Paused · just now", Suspend.label(now - 20_000, now))
        assertEquals("Paused · 12 min ago", Suspend.label(now - 12 * 60_000L, now))
        assertEquals("Paused · 3 h ago", Suspend.label(now - 3 * 3600_000L, now))
    }

    // Resume re-sends the game's own intent without the "start fresh" flags: a running emulator comes back as it
    // was, and one that was closed meanwhile starts that same game rather than its own menu.
    @Test fun resumeAfterEmulatorClosedStillTargetsTheGame() {
        assertEquals(false, LaunchRules.startsFresh(emptyList(), resume = true))
        assertEquals(true, LaunchRules.startsFresh(emptyList(), resume = false))
    }
}
