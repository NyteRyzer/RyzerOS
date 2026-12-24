package com.ryzer.os.room

import org.junit.Assert.*
import org.junit.Test

class QualityTest {
    @Test fun steps_down_after_a_slow_second() { val g = QualityGovernor(Tier.HIGH); repeat(30) { g.frame(40f) }; assertEquals(Tier.MEDIUM, g.tier) }
    @Test fun keeps_stepping_down_to_low() { val g = QualityGovernor(Tier.HIGH); repeat(200) { g.frame(40f) }; assertEquals(Tier.LOW, g.tier) }
    @Test fun never_steps_up() { val g = QualityGovernor(Tier.LOW); repeat(1000) { g.frame(5f) }; assertEquals(Tier.LOW, g.tier) }
    @Test fun one_hitch_changes_nothing() { val g = QualityGovernor(Tier.HIGH); repeat(200) { g.frame(if (it == 50) 400f else 16f) }; assertEquals(Tier.HIGH, g.tier) }

    @Test fun median_ignores_a_hitch_and_slow_shows_it() {
        val s = FrameStats(); repeat(94) { s.add(16.7f) }; repeat(6) { s.add(100f) }
        assertEquals(60, s.medianFps); assertEquals(10, s.slowFps)
    }

    @Test fun report_names_the_screen_limit() {
        val s = FrameStats(); repeat(90) { s.add(16.7f) }; repeat(10) { s.add(17.2f) }
        assertEquals("Low: 60 fps average, 60 typical, slowest 58 (screen 60 Hz)", reportLine(Tier.LOW, s, 60))
    }

    /** A 60 Hz screen only shows whole refreshes, so 25 fps is a mix of 33 and 50 ms frames whose median looks like 30. */
    @Test fun average_tells_25_from_30() {
        val s = FrameStats(); repeat(120) { s.add(if (it % 5 < 3) 33.3f else 50f) }
        assertEquals(30, s.medianFps); assertEquals(25, s.averageFps)
    }

    @Test fun no_frames_is_not_a_crash() { assertEquals(0, FrameStats().medianFps); assertEquals(0, FrameStats().averageFps); assertEquals(0, FrameStats().slowFps) }

    @Test fun a_chosen_quality_wins() = assertEquals(Tier.MEDIUM, startTier("medium", "low", false))
    @Test fun automatic_starts_high_then_where_it_ended() {
        assertEquals(Tier.HIGH, startTier("auto", "", false)); assertEquals("one step back up at the next start", Tier.MEDIUM, startTier("auto", "low", false)); assertEquals(Tier.HIGH, startTier("auto", "medium", false))
        assertEquals("nonsense in the file", Tier.HIGH, startTier("auto", "?", false))
    }
    @Test fun battery_saver_is_low() { assertEquals(Tier.LOW, startTier("auto", "high", true)); assertEquals(Tier.LOW, startTier("high", "", true)) }
}
