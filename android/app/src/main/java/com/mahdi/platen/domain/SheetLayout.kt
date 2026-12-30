package com.mahdi.platen.domain

/**
 * Sheet layout. Pure Latin paragraphs keep the typewriter cell grid. Every other script wraps by
 * real shaped width so the line fills the sheet up to the far margin.
 */
class SheetLayout private constructor(
    val columns: Int,
    val rows: IntArray,
    val cols: IntArray,
    val widths: IntArray,
    /** Left edge and advance of each glyph, in the same units as [lineWidth]. */
    val xs: FloatArray,
    val ws: FloatArray,
    val rtlAt: BooleanArray,
    val cursorRow: Int,
    val cursorCol: Int,
    /** Caret x relative to the left edge of the text area. */
    val cursorX: Float,
    val rowCount: Int,
    val lineWidth: Float,
    val cell: Float,
) {
    companion object {
        fun of(glyphs: List<Glyph>, columns: Int, cursor: Int = glyphs.size): SheetLayout =
            of(glyphs, columns, cursor, lineWidth = 0f, cell = 1f, measure = null)

        fun of(
            glyphs: List<Glyph>,
            columns: Int,
            cursor: Int,
            lineWidth: Float,
            cell: Float,
            measure: ((String, Boolean) -> Float)?,
        ): SheetLayout {
            val cpl = columns.coerceAtLeast(1)
            val cellW = if (cell > 0f) cell else 1f
            val span = if (lineWidth > 0f) lineWidth else cpl * cellW
            val n = glyphs.size
            val rows = IntArray(n); val cols = IntArray(n); val widths = IntArray(n) { width(glyphs[it]) }
            val xs = FloatArray(n); val ws = FloatArray(n); val rtlAt = BooleanArray(n)
            var row = 0
            var i = 0
            var lastMeasured = false
            while (i < n) {
                var pEnd = i
                while (pEnd < n && !glyphs[pEnd].isNewline) pEnd++
                val rtl = paragraphRtl(glyphs, i, pEnd)
                val useMeasure = measure != null && !latinOnly(glyphs, i, pEnd)
                lastMeasured = useMeasure
                row = if (!useMeasure) layoutCells(glyphs, i, pEnd, cpl, cellW, rows, cols, widths, xs, ws, rtlAt, rtl, row)
                else layoutMeasured(glyphs, i, pEnd, span, measure!!, rtl, rows, cols, xs, ws, rtlAt, row)
                if (pEnd < n) {
                    rows[pEnd] = row; cols[pEnd] = 0; rtlAt[pEnd] = rtl
                    row++; i = pEnd + 1
                } else i = pEnd
            }
            val c = cursor.coerceIn(0, n)
            val cr: Int; val cc: Int; val cx: Float
            when {
                n == 0 -> { cr = 0; cc = 0; cx = 0f }
                c < n -> { cr = rows[c]; cc = cols[c]; cx = caretAt(glyphs, xs, ws, rtlAt, c, span) }
                glyphs[n - 1].isNewline -> {
                    cr = rows[n - 1] + 1; cc = 0; cx = if (rtlAt[n - 1]) span else 0f
                }
                else -> {
                    val rtl = rtlAt[n - 1]
                    val used = if (rtl) span - xs[n - 1] else xs[n - 1] + ws[n - 1]
                    val limit = if (lastMeasured) span else cpl * cellW
                    if (used >= limit - 0.05f) {
                        cr = rows[n - 1] + 1; cc = 0; cx = if (rtl) span else 0f
                    } else {
                        cr = rows[n - 1]; cc = cols[n - 1] + widths[n - 1]
                        cx = if (rtl) xs[n - 1] else xs[n - 1] + ws[n - 1]
                    }
                }
            }
            val lastRow = if (n == 0) 0 else rows[n - 1]
            return SheetLayout(cpl, rows, cols, widths, xs, ws, rtlAt, cr, cc, cx, maxOf(lastRow, cr) + 1, span, cellW)
        }

        fun width(g: Glyph): Int {
            if (g.isNewline) return 0
            val cp = g.text.codePointAt(0)
            val wide = cp >= 0x1F000 || cp in 0x2600..0x27BF || cp in 0x1100..0x115F || cp in 0x2E80..0xA4CF ||
                cp in 0xAC00..0xD7A3 || cp in 0xF900..0xFAFF || cp in 0xFE30..0xFE4F || cp in 0xFF00..0xFF60 ||
                cp in 0xFFE0..0xFFE6 || cp >= 0x20000
            return if (wide) 2 else 1
        }

        fun hitCursor(glyphs: List<Glyph>, layout: SheetLayout, x: Float, row: Int): Int {
            val n = glyphs.size
            if (n == 0) return 0
            if (row >= layout.rowCount) return n
            val r = row.coerceAtLeast(0)
            var first = -1; var last = -1
            for (i in 0 until n) {
                if (glyphs[i].isNewline) continue
                if (layout.rows[i] == r) { if (first < 0) first = i; last = i }
            }
            if (first < 0) {
                if (r <= 0) return 0
                for (i in 0 until n) if (glyphs[i].isNewline && layout.rows[i] == r - 1) return (i + 1).coerceAtMost(n)
                return n
            }
            val rtl = layout.rtlAt[first]
            var best = first; var bestD = Float.MAX_VALUE
            fun consider(cursor: Int, cx: Float) {
                val d = kotlin.math.abs(x - cx)
                if (d < bestD) { bestD = d; best = cursor }
            }
            consider(first, if (rtl) layout.xs[first] + layout.ws[first] else layout.xs[first])
            for (i in first..last) {
                val cx = if (rtl) layout.xs[i] else layout.xs[i] + layout.ws[i]
                consider(i + 1, cx)
            }
            val endX = if (rtl) layout.xs[last] else layout.xs[last] + layout.ws[last]
            if (if (rtl) x < endX else x > endX) return last + 1
            return best.coerceAtMost(n)
        }

        private fun layoutCells(
            glyphs: List<Glyph>, from: Int, to: Int, cpl: Int, cell: Float,
            rows: IntArray, cols: IntArray, widths: IntArray, xs: FloatArray, ws: FloatArray, rtlAt: BooleanArray,
            rtl: Boolean, startRow: Int,
        ): Int {
            var row = startRow; var col = 0; var i = from
            while (i < to) {
                if (glyphs[i].isSpace) {
                    placeCell(i, row, col, 1, cell, rows, cols, xs, ws, rtlAt, rtl); col++; i++
                } else {
                    var j = i; var wl = 0
                    while (j < to && !glyphs[j].isSpace) { wl += widths[j]; j++ }
                    if (col > 0 && col + wl > cpl && wl <= cpl) { row++; col = 0 }
                    for (k in i until j) {
                        if (col + widths[k] > cpl && col > 0) { row++; col = 0 }
                        placeCell(k, row, col, widths[k], cell, rows, cols, xs, ws, rtlAt, rtl)
                        col += widths[k]
                    }
                    i = j
                }
            }
            return row
        }

        private fun placeCell(
            i: Int, row: Int, col: Int, w: Int, cell: Float,
            rows: IntArray, cols: IntArray, xs: FloatArray, ws: FloatArray, rtlAt: BooleanArray, rtl: Boolean,
        ) {
            rows[i] = row; cols[i] = col; rtlAt[i] = rtl
            xs[i] = col * cell; ws[i] = w * cell
        }

        private fun layoutMeasured(
            glyphs: List<Glyph>, from: Int, to: Int, lineWidth: Float, measure: (String, Boolean) -> Float,
            rtl: Boolean, rows: IntArray, cols: IntArray, xs: FloatArray, ws: FloatArray, rtlAt: BooleanArray, startRow: Int,
        ): Int {
            val words = ArrayList<MutableList<Int>>()
            var cur = ArrayList<Int>()
            for (i in from until to) {
                if (glyphs[i].isSpace) { cur.add(i); words.add(cur); cur = ArrayList() }
                else {
                    if (cur.isNotEmpty() && glyphs[cur.last()].isSpace) { words.add(cur); cur = ArrayList() }
                    cur.add(i)
                }
            }
            if (cur.isNotEmpty()) words.add(cur)
            var row = startRow
            val line = ArrayList<Int>()
            fun flush() {
                placeMeasured(glyphs, line, lineWidth, measure, rtl, rows, cols, xs, ws, rtlAt, row)
                row++; line.clear()
            }
            fun lineText(extra: Int? = null): String = buildString {
                for (k in line) append(glyphText(glyphs[k]))
                if (extra != null) append(glyphText(glyphs[extra]))
            }
            for (word in words) {
                val solid = word.filter { !glyphs[it].isSpace }
                val wordW = if (solid.isEmpty()) 0f else measure(solid.joinToString("") { glyphText(glyphs[it]) }, rtl)
                val currentW = if (line.isEmpty()) 0f else measure(lineText(), rtl)
                if (line.isNotEmpty() && solid.isNotEmpty() && currentW + wordW > lineWidth + 0.5f && wordW <= lineWidth + 0.5f) flush()
                if (wordW > lineWidth + 0.5f) {
                    for (k in word) {
                        if (line.isNotEmpty() && !glyphs[k].isSpace && measure(lineText(k), rtl) > lineWidth + 0.5f) flush()
                        line.add(k)
                    }
                } else line.addAll(word)
            }
            if (line.isNotEmpty() || from == to) placeMeasured(glyphs, line, lineWidth, measure, rtl, rows, cols, xs, ws, rtlAt, row)
            return row
        }

        private fun placeMeasured(
            glyphs: List<Glyph>, line: List<Int>, lineWidth: Float, measure: (String, Boolean) -> Float,
            rtl: Boolean, rows: IntArray, cols: IntArray, xs: FloatArray, ws: FloatArray, rtlAt: BooleanArray, row: Int,
        ) {
            if (line.isEmpty()) return
            val prefixes = FloatArray(line.size + 1)
            val built = StringBuilder()
            for (n in line.indices) {
                built.append(glyphText(glyphs[line[n]]))
                prefixes[n + 1] = measure(built.toString(), rtl)
            }
            for (n in line.indices) {
                val i = line[n]
                val adv = (prefixes[n + 1] - prefixes[n]).coerceAtLeast(0f)
                rows[i] = row; cols[i] = n; rtlAt[i] = rtl; ws[i] = adv
                xs[i] = if (rtl) lineWidth - prefixes[n + 1] else prefixes[n]
            }
        }

        private fun caretAt(glyphs: List<Glyph>, xs: FloatArray, ws: FloatArray, rtlAt: BooleanArray, cursor: Int, span: Float): Float {
            if (cursor >= glyphs.size) return 0f
            if (glyphs[cursor].isNewline) return if (rtlAt[cursor]) span else 0f
            return if (rtlAt[cursor]) xs[cursor] + ws[cursor] else xs[cursor]
        }

        fun glyphText(g: Glyph): String = if (g.struck && g.over != null) g.over else g.text

        private fun latinOnly(glyphs: List<Glyph>, from: Int, to: Int): Boolean {
            for (i in from until to) {
                val t = glyphs[i].text
                if (t == "\n") continue
                var k = 0
                while (k < t.length) {
                    val cp = t.codePointAt(k)
                    if (isRtlChar(cp) || (cp > 0x024F && cp != 0x200C && cp != 0x200D)) return false
                    k += Character.charCount(cp)
                }
            }
            return true
        }

        private fun paragraphRtl(glyphs: List<Glyph>, from: Int, to: Int): Boolean {
            for (i in from until to) {
                val t = glyphs[i].text
                var k = 0
                while (k < t.length) {
                    if (isRtlChar(t.codePointAt(k))) return true
                    k += Character.charCount(t.codePointAt(k))
                }
            }
            return false
        }

        fun isRtlChar(cp: Int): Boolean {
            val d = Character.getDirectionality(cp)
            return d == Character.DIRECTIONALITY_RIGHT_TO_LEFT || d == Character.DIRECTIONALITY_RIGHT_TO_LEFT_ARABIC
        }
    }
}
