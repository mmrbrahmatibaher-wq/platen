package com.mahdi.platen.domain

/** What the IME did to the hidden field, expressed as typewriter operations. */
data class EditDiff(val deleteGlyphs: Int, val insert: String, val at: Int = 0)

object InputDiff {
    /**
     * The change is the span between the common prefix and the common suffix, so an edit in the
     * middle of the note is reported at its own offset. The prefix is rounded down to a grapheme
     * boundary of [old].
     */
    fun diff(old: String, new: String): EditDiff {
        if (old == new) return EditDiff(0, "", old.length)
        var p = 0
        val max = minOf(old.length, new.length)
        while (p < max && old[p] == new[p]) p++
        var s = 0
        while (s < old.length - p && s < new.length - p && old[old.length - 1 - s] == new[new.length - 1 - s]) s++
        val bounds = Graphemes.boundaries(old)
        var aligned = 0
        for (b in bounds) if (b <= p) aligned = b else break
        if (aligned > 0 && aligned < new.length && Character.isLowSurrogate(new[aligned])) {
            aligned = bounds.lastOrNull { it < aligned } ?: 0
        }
        var oldEnd = old.length - s
        for (b in bounds) if (b >= oldEnd) { oldEnd = b; break }
        if (oldEnd < aligned) oldEnd = aligned
        val deleted = Graphemes.count(old.substring(aligned, oldEnd))
        val newEnd = maxOf(aligned, new.length - (old.length - oldEnd))
        val tail = new.substring(aligned, newEnd)
        val insert = tail.filterIndexed { i, c ->
            when {
                Character.isHighSurrogate(c) -> i + 1 < tail.length && Character.isLowSurrogate(tail[i + 1])
                Character.isLowSurrogate(c) -> i > 0 && Character.isHighSurrogate(tail[i - 1])
                else -> true
            }
        }
        return EditDiff(deleted, insert, aligned)
    }
}
