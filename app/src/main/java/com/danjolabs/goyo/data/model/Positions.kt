package com.danjolabs.goyo.data.model

/**
 * Fractional indexing (LexoRank style) for the custom order of tasks, memos, appointment categories and groups.
 * A position is a string of base-62 digits ("0-9A-Za-z", which sort in ASCII order) read as a fraction after a
 * decimal point, so a list sorted by position is in the user's order. A move writes one new position between the
 * new neighbours and touches no other row, which is what lets two devices reorder without rewriting each other's
 * rows.
 *
 * Keys never end in '0', so there is always room before any key. Lists start at "1", so appending ([after]) grows
 * a key by a digit only every 61 appends; inserting into the same gap again and again grows it by about a digit
 * every six inserts.
 * Rebalancing (rewriting a whole list's positions) is left for later; it isn't needed at these sizes.
 */
object Positions {
    const val DIGITS = "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz"
    private const val BASE = 62

    /** The first position of an empty list. */
    const val FIRST = "1"

    /** A position after [a] (null: an empty list), as short as possible. */
    fun after(a: String?): String {
        if (a == null) return FIRST
        for (i in a.indices) {
            val d = DIGITS.indexOf(a[i])
            if (d < BASE - 1) return a.substring(0, i) + DIGITS[d + 1]
        }
        return a + FIRST
    }

    /** A position before [b] (null: an empty list). */
    fun before(b: String?): String = if (b == null) FIRST else between(null, b)

    /** A position strictly between [a] and [b]; null [a] is the start, null [b] the end. Needs [a] < [b]. */
    fun between(a: String?, b: String?): String {
        if (b == null) return after(a)
        require(a == null || a < b) { "$a is not before $b" }
        return midpoint(a.orEmpty(), b)
    }

    /**
     * The position for an item put at [index] among [others] (the other items' positions, in order). Null when its
     * neighbours share a position (say, after a sync), and the list needs fresh positions ([sequence]).
     */
    fun at(others: List<String>, index: Int): String? {
        val a = others.getOrNull(index - 1)
        val b = others.getOrNull(index)
        return if (a != null && b != null && a >= b) null else between(a, b)
    }

    /** [n] positions in order, for giving an existing list its first positions. */
    fun sequence(n: Int): List<String> = generateSequence(FIRST) { after(it) }.take(n).toList()

    /** Greenspan's midpoint of two digit strings: [a] < [b], [a] possibly empty (0), [b] null for the end (1). */
    private fun midpoint(a: String, b: String?): String {
        if (b != null) {
            // Skip the digits the two share.
            var n = 0
            while (n < b.length && (a.getOrNull(n) ?: '0') == b[n]) n++
            if (n > 0) return b.substring(0, n) + midpoint(a.drop(n), b.drop(n))
        }
        val da = a.firstOrNull()?.let(DIGITS::indexOf) ?: 0
        val db = b?.firstOrNull()?.let(DIGITS::indexOf) ?: BASE
        return when {
            db - da > 1 -> DIGITS[(da + db) / 2].toString()
            // b's first digit alone is between them.
            b != null && b.length > 1 -> b.substring(0, 1)
            else -> DIGITS[da] + midpoint(a.drop(1), null)
        }
    }
}
