package com.ryzer.os

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ClassicDuoTest {
    @Test fun twoColumnMoves() {
        assertEquals(4, DuoGrid.move(4, "right", 5)); assertEquals(4, DuoGrid.move(3, "down", 5)); assertEquals(1, DuoGrid.move(1, "up", 5))
        assertEquals(4, DuoGrid.move(4, "down", 5)); assertEquals(3, DuoGrid.move(2, "right", 5)); assertEquals(2, DuoGrid.move(3, "left", 5))
        assertEquals(0, DuoGrid.move(0, "down", 0))
    }

    @Test fun buttonsAreBigEnoughForAStylus() = assertTrue(DuoGrid.ROW >= 64)

    @Test fun scrollKeepsTheSelectionInView() {
        assertEquals(1, DuoGrid.scroll(9, 4, 10)); assertEquals(0, DuoGrid.scroll(9, 9, 10)); assertEquals(0, DuoGrid.scroll(0, 4, 0))
        for (s in 0 until 21) assertTrue("$s", s / 2 - DuoGrid.scroll(s, 4, 21) in 0..3)
    }

    private fun drawing() = Strokes().apply { begin(0.1f, 0.2f); add(0.3f, 0.4f); begin(0.5f, 0.125f); add(1f, 0f); add(0.25f, 0.75f) }

    @Test fun drawingsSurviveSaving() = assertEquals(drawing().lines, Strokes.decode(drawing().encode()).lines)

    @Test fun aBrokenFileIsAnEmptyPad() { for (s in listOf("", "rubbish", "1,2,3;x", ";;", "NaN,1")) assertEquals(s, emptyList<Any>(), Strokes.decode(s).lines) }

    @Test fun aFullPadKeepsWhatYouDrew() {
        val s = Strokes(max = 3); s.begin(0f, 0f); s.add(0.1f, 0f); s.add(0.2f, 0f); s.add(0.3f, 0f); s.begin(0.4f, 0f); s.add(0.5f, 0f)
        assertEquals(1, s.lines.size); assertEquals(3, s.lines[0].size)
    }

    @Test fun undoAndClear() {
        val s = drawing(); s.undo(); assertEquals(1, s.lines.size); s.undo(); s.undo(); assertEquals(0, s.lines.size)
        val t = drawing(); t.clear(); assertEquals(0, t.lines.size); t.begin(0f, 0f); assertEquals(1, t.lines.size)
    }

    @Test fun pointsStayOnThePad() { val s = Strokes(); s.begin(-1f, 2f); assertEquals(listOf(0f to 1f), s.lines[0]) }
}
