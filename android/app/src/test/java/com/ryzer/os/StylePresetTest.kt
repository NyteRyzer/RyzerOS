package com.ryzer.os

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class StylePresetTest {
    private val mine = Look("ribbon", "matrix", "glitch", "soft", themeMode = "daily", dayNight = true, mix = mapOf("icons" to "snow"))

    @Test fun presets() {
        fun l(id: String) = Styles.byId(id).look
        assertEquals(listOf("blades", "pocketwave", "twinlens", "snaprow", "classicduo", "arcade"), Styles.ALL.map { it.id })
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
}
