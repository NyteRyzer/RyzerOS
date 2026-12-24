package com.ryzer.os

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StylePresetTest {
    private val mine = Look("ribbon", "matrix", "glitch", "soft", themeMode = "daily", dayNight = true, mix = mapOf("icons" to "snow"))

    @Test fun presets() {
        fun l(id: String) = Styles.byId(id).look
        assertEquals(listOf("shelf", "blades", "pocketwave", "twinlens", "snaprow", "classicduo", "arcade"), Styles.ALL.map { it.id })
        assertEquals(Look("blades", "ryzer-strike", "strike", "classic"), l("blades"))
        assertEquals(Look("pocketwave", "pocket-wave", "wave", "glass"), l("pocketwave"))
        assertEquals(Look("3ds", "twin-lens-light", "layers", "soft"), l("twinlens"))
        assertEquals(Look("snaprow", "snap-row", "pop", "pip"), l("snaprow"))
        assertEquals(Look("classicduo", "classic-duo", "type", "chiptune"), l("classicduo"))
        assertEquals(Look("arcade", "arcade-stick", "coin", "arcade"), l("arcade"))
    }

    @Test fun unknownIdIsBlades() = assertEquals("blades", Styles.byId("nope").id)

    @Test fun customWhenAnyPieceChanges() {
        val p = Styles.byId("pocketwave").look
        assertEquals("Pocket Wave", Styles.label("pocketwave", p))
        for (c in listOf(p.copy(home = "grid"), p.copy(theme = "snow"), p.copy(boot = "classic"), p.copy(sounds = "soft"), p.copy(mix = mapOf("icons" to "snow"))))
            assertEquals("Pocket Wave (custom)", Styles.label("pocketwave", c))
    }

    @Test fun twinLensDarkIsNotCustom() =
        assertFalse(Styles.isCustom("twinlens", Styles.byId("twinlens").look.copy(theme = "twin-lens-dark")))

    @Test fun keepsTheLookFromBeforeTheFirstStyle() {
        val first = Styles.previousToKeep(null, "blades", mine)
        assertEquals(mine, first)
        assertEquals(mine, Styles.previousToKeep(first, "pocketwave", Styles.byId("pocketwave").look))
    }

    @Test fun goingThroughBladesKeepsTheFirstLook() {
        val blades = Styles.byId("blades").look
        assertEquals(mine, Styles.previousToKeep(mine, "blades", blades))   // Use Blades, then another style (or Blades again)
        val own = blades.copy(theme = "snow")                              // but a Blades you made your own is your look now
        assertEquals(own, Styles.previousToKeep(mine, "blades", own))
    }

    @Test fun the_shelf_comes_first_and_an_unknown_style_is_blades() {
        assertEquals("shelf", Styles.ALL.first().id); assertEquals("blades", Styles.byId("").id); assertEquals("shelf", Styles.byId("shelf").look.home)
    }
    @Test fun a_shelf_you_made_your_own_is_kept_too() {
        val own = Styles.byId("shelf").look.copy(theme = "snow")
        assertEquals("new installs start on the shelf", own, Styles.previousToKeep(null, "shelf", own))
    }
    @Test fun restoring_names_the_style_it_came_from() {
        assertEquals("shelf", Styles.of(Styles.byId("shelf").look.copy(theme = "snow"))); assertEquals("twinlens", Styles.of(Look("3ds", "x", "y", "z")))
        assertEquals("blades", Styles.of(mine))
    }
    @Test fun the_shelf_is_offered_once_after_an_update() {
        assertTrue(Styles.offersShelf(asked = false, lastVersion = "3.4.0", home = "blades", kid = false))
        assertFalse("asked before", Styles.offersShelf(true, "3.4.0", "blades", false))
        assertFalse("a new install", Styles.offersShelf(false, "", "blades", false))
        assertFalse("on it already", Styles.offersShelf(false, "3.4.0", "shelf", false))
        assertFalse("not a child's choice", Styles.offersShelf(false, "3.4.0", "blades", true))
    }
    @Test fun putting_on_the_shelf_and_restoring_gives_back_my_look() {
        val kept = Styles.previousToKeep(null, "blades", mine)
        assertEquals(mine, Styles.previousToKeep(kept, "shelf", Styles.byId("shelf").look))
    }
    @Test fun night_starts_at_seven() {
        assertFalse(nightNow("auto", 18)); assertTrue(nightNow("auto", 19)); assertTrue(nightNow("auto", 6)); assertFalse(nightNow("auto", 7))
        for (h in 0..23) { assertFalse(nightNow("day", h)); assertTrue(nightNow("night", h)) }
    }
}
