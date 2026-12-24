package com.ryzer.os.room

import com.ryzer.os.room.PlayClock.Phase.*
import org.junit.Assert.*
import org.junit.Test

class PlayClockTest {
    @Test fun the_game_starts_once_however_it_gets_there() {
        val c = PlayClock(2f); assertFalse(c.tick(1.9f)); assertTrue(c.tick(2.01f)); assertFalse(c.tick(2.1f)); assertFalse(c.skip(2.2f))
        val d = PlayClock(2f); assertTrue(d.skip(1f)); assertFalse(d.skip(1.1f)); assertFalse(d.tick(2.5f)); assertEquals(STARTED, d.phase)
    }
    @Test fun skipping_at_any_moment_starts_it_once() { for (i in 0..40) { val c = PlayClock(2f); assertEquals(1, (0..60).count { k -> if (k == i) c.skip(k / 20f) else c.tick(k / 20f) }) } }
    @Test fun leaving_ryzer_means_it_never_starts() { val c = PlayClock(2f); c.tick(1f); c.left(); assertFalse(c.tick(3f)); assertFalse(c.skip(3f)); assertEquals(DONE, c.phase) }
    @Test fun leaving_once_the_game_starts_changes_nothing() { val c = PlayClock(2f); c.tick(2f); c.left(); assertEquals(STARTED, c.phase); c.covered(); assertEquals(DONE, c.phase) }
    @Test fun b_goes_back_without_starting() {
        val c = PlayClock(2f); assertTrue(c.cancel(1f)); assertEquals(BACK, c.phase); assertFalse(c.skip(1.1f)); assertFalse(c.tick(1.39f)); assertEquals(BACK, c.phase); assertFalse(c.tick(1.41f)); assertEquals(DONE, c.phase)
        val d = PlayClock(2f); d.tick(2f); assertFalse("too late", d.cancel(2.1f)); assertEquals(STARTED, d.phase)
    }
    @Test fun a_refused_start_runs_back_and_ends() { val c = PlayClock(2f); c.tick(2f); c.refused(2.3f); assertEquals(BACK, c.phase); c.tick(3f); assertEquals(BACK, c.phase); c.tick(3.11f); assertEquals(DONE, c.phase) }
    @Test fun refused_right_after_a_skip_runs_back_from_there() { val c = PlayClock(2f); c.skip(.5f); c.refused(.5f); c.tick(.71f); assertEquals(DONE, c.phase) }
    @Test fun black_never_lasts() { val c = PlayClock(2f); c.tick(2f); c.tick(7.9f); assertEquals(STARTED, c.phase); c.tick(8.01f); assertEquals(DONE, c.phase) }
    @Test fun an_emulator_that_never_comes_is_noticed() {
        val c = PlayClock(2f); c.tick(2f); assertFalse(c.gaveUp); c.tick(8.1f); assertTrue(c.gaveUp)
        val d = PlayClock(2f); d.tick(2f); d.covered(); d.tick(9f); assertFalse(d.gaveUp)
        val e = PlayClock(2f); e.cancel(1f); e.tick(9f); assertFalse(e.gaveUp); val f = PlayClock(2f); f.tick(2f); f.refused(2f); f.tick(9f); assertFalse(f.gaveUp)
    }
}
