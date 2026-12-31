package com.mahdi.platen

import com.mahdi.platen.domain.CorrectionMode
import com.mahdi.platen.domain.SheetLayout
import com.mahdi.platen.domain.TypewriterEngine
import com.mahdi.platen.ui.stage.StageGeometry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PersianFillTest {
    @Test fun lineEndsOnTheFarMargin() {
        val g = StageGeometry.of(390f, 844f, 1f, 1f, true)
        val margin = g.paperWidth * 0.055f
        assertEquals(g.paperRight - margin, g.textRight, 0.05f)
        assertEquals(g.paperLeft + margin, g.textLeft, 0.05f)
    }

    @Test fun persianLinesFillCloseToTheMargin() {
        val engine = TypewriterEngine()
        engine.mode = CorrectionMode.DELETE
        engine.type("من و تو من و تو من و تو من و تو من و تو من و تو من و تو من و تو")
        val measure = { text: String, _: Boolean ->
            val letters = text.count { it != ' ' }
            val spaces = text.count { it == ' ' }
            letters * 0.42f + spaces * 0.28f
        }
        val lineWidth = 12f
        val lay = SheetLayout.of(engine.glyphs, 40, engine.glyphs.size, lineWidth, 1f, measure)
        val rows = sortedMapOf<Int, StringBuilder>()
        engine.glyphs.forEachIndexed { i, glyph ->
            if (!glyph.isNewline) rows.getOrPut(lay.rows[i]) { StringBuilder() }.append(glyph.text)
        }
        val lines = rows.values.map { it.toString() }
        assertTrue(lines.size >= 2)
        for (r in 0 until lines.size - 1) {
            val filled = measure(lines[r].trimEnd(), true)
            val ratio = filled / lineWidth
            assertTrue("Persian line $r fill $ratio", ratio > 0.9f)
            val next = lines[r + 1].trim().split(Regex("\\s+")).first()
            val trial = measure(lines[r].trimEnd() + " " + next, true)
            assertTrue("next word must not fit on line $r", trial > lineWidth)
        }
    }

    @Test fun shapedCandidateKeepsTheWordOnTheLine() {
        val engine = TypewriterEngine()
        engine.mode = CorrectionMode.DELETE
        engine.type("سلام دنیا")
        val measure = { text: String, _: Boolean -> if (text.contains(' ')) text.length * 4f else text.length * 6f }
        val lay = SheetLayout.of(engine.glyphs, 20, engine.glyphs.size, 40f, 1f, measure)
        assertEquals(0, lay.rows[engine.glyphs.size - 1])
    }
}
