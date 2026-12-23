package com.ryzer.os.demo

import com.ryzer.os.room.*
import org.junit.Assert.*
import org.junit.Test

class DemoRunTest {
    private fun play(ms: Float, run: DemoRun = DemoRun()): Pair<DemoRun, List<Step>> {
        val steps = ArrayList<Step>()
        while (steps.isEmpty() || !steps.last().done) { steps.add(run.tick(ms)); check(steps.size < 200_000) }
        return run to steps
    }

    @Test fun runs_high_medium_low_for_30_seconds_each() {
        val (_, s) = play(20f)
        assertEquals(listOf(Tier.HIGH, Tier.MEDIUM, Tier.LOW), s.filter { !it.done }.map { it.tier }.distinct())
        for (t in Tier.entries) assertEquals(1500, s.count { !it.done && it.tier == t })
    }

    @Test fun first_second_of_each_tier_is_not_counted() { val (r, _) = play(20f); for (t in Tier.entries) assertEquals(1450, r.results.getValue(t).count) }

    @Test fun shows_day_then_night_in_every_tier() {
        val (_, s) = play(20f)
        for (t in Tier.entries) { val n = s.filter { !it.done && it.tier == t }.map { it.night }; assertFalse(n.first()); assertTrue(n.last()); assertEquals(1, n.zipWithNext().count { it.first != it.second }) }
    }

    @Test fun visits_every_shelf_in_every_tier() {
        val (_, s) = play(20f)
        for (t in Tier.entries) assertEquals(DemoLibrary.shelves.indices.toSet(), s.filter { it.tier == t }.map { it.shelf }.toSet())
        assertTrue(s.all { it.index in DemoLibrary.shelves[it.shelf].items.indices })
    }

    @Test fun slow_set_up_is_not_counted() {   // the first frame of a quality includes loading everything
        val r = DemoRun(); r.tick(16f); r.tick(2500f)
        repeat(9) { r.tick(16f) }
        assertEquals(0, r.results.getValue(Tier.HIGH).count)
    }

    @Test fun restart_clears_the_numbers() {
        val r = DemoRun(); repeat(2000) { r.tick(20f) }; r.restart()
        assertTrue(r.results.isEmpty()); assertEquals(Tier.HIGH, r.tick(20f).tier)
    }

    @Test fun very_slow_device_still_finishes() {
        val (r, s) = play(200f)
        assertEquals(3, r.results.size); assertTrue(s.count { !it.done } in 450..480); assertEquals(5, r.results.getValue(Tier.LOW).medianFps)
    }

    @Test fun library_has_60_games_and_every_system() {
        val all = DemoLibrary.shelves.flatMap { it.items }
        assertEquals(60, all.size); assertEquals(60, all.map { it.name }.toSet().size); assertEquals(4, DemoLibrary.shelves.size)
        assertEquals(27, DemoLibrary.systems.toSet().size); assertTrue(DemoLibrary.systems.all(Cases::known))
    }
}
