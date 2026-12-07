package io.embodit.spatialoffice.core.layout

/**
 * v0.7.4 (QA #20 q20-2): the 3D chart's legend, packed by the measured width of each name.
 *
 * v0.7.3 gave every entry a fixed 88 dp cell, three to a row: "South-west" / "North-east" at 15 sp did not fit the
 * 68 dp left for the text and were cut ("South-wes"), while the row still had room on the right. Now each entry is as
 * wide as its swatch + gap + measured text, entries fill a row left to right with [gapDp] between them, and a new row
 * starts only when the next one would not fit the full [rowDp]. An entry wider than a whole row gets a row of its own
 * and is the only one that may wrap ([Packed.wraps]).
 *
 * The panel is a fixed 130 dp high and its text may not go below 15 sp, so the legend has a line budget ([fit]): when
 * the packed rows (a wrapped name counts its two lines) need more lines than that, every name is given the same
 * widest text width that still packs within the budget, and only the names wider than it are shortened with "…".
 */
object LegendRows {
    /** Swatch, space between swatch and text, space between two entries (dp). */
    const val SWATCH_DP = 14.0
    const val TEXT_GAP_DP = 6.0
    const val GAP_DP = 14.0

    data class Packed(val rows: List<List<Int>>, val wraps: Set<Int>) {
        val rowCount: Int get() = rows.size
    }

    /** Width of one entry whose text measures [textDp]; rounded up so a rounding of the text never cuts it. */
    fun entryDp(textDp: Double): Double = SWATCH_DP + TEXT_GAP_DP + kotlin.math.ceil(textDp) + 1.0

    /** Packs entries with text widths [textDp] (dp, measured with the legend's style) into rows of [rowDp]. */
    fun pack(textDp: List<Double>, rowDp: Double, gapDp: Double = GAP_DP): Packed {
        val rows = ArrayList<List<Int>>()
        val wraps = HashSet<Int>()
        var cur = ArrayList<Int>(); var used = 0.0
        for ((i, t) in textDp.withIndex()) {
            val w = entryDp(t)
            if (w > rowDp) {
                if (cur.isNotEmpty()) { rows += cur; cur = ArrayList(); used = 0.0 }
                rows += listOf(i); wraps += i
                continue
            }
            val need = if (cur.isEmpty()) w else used + gapDp + w
            if (need > rowDp) { rows += cur; cur = arrayListOf(i); used = w } else { cur += i; used = need }
        }
        if (cur.isNotEmpty()) rows += cur
        return Packed(rows, wraps)
    }

    /**
     * The legend as it is drawn. [rows] / [wraps] as in [Packed]; [caps] = entries whose text is shortened to that many
     * dp (one line, ending in "…"); [lines] = text lines the legend takes.
     */
    data class Fitted(val rows: List<List<Int>>, val wraps: Set<Int>, val caps: Map<Int, Double>, val lines: Int)

    /**
     * Packs [textDp] into rows of [rowDp] using at most [maxLines] lines. [twoLines] says whether an entry wider than
     * a row fits its text in two lines of the row (measured by the caller, word breaks included); one that does not is
     * shortened to the row. If the rows still need more than [maxLines] lines, all text is capped at the widest width
     * (in [stepDp] steps, not under [minCapDp]) that packs into [maxLines] rows.
     */
    fun fit(textDp: List<Double>, rowDp: Double, maxLines: Int, twoLines: (Int) -> Boolean = { true }, gapDp: Double = GAP_DP, minCapDp: Double = 40.0, stepDp: Double = 4.0): Fitted {
        val p = pack(textDp, rowDp, gapDp)
        val rowText = rowDp - (SWATCH_DP + TEXT_GAP_DP + 1.0) - 1.0
        val wraps = p.wraps.filter(twoLines).toSet()
        val caps = (p.wraps - wraps).associateWith { rowText }
        val lines = p.rows.size + wraps.size
        if (lines <= maxLines) return Fitted(p.rows, wraps, caps, lines)
        var cap = rowText
        while (true) {
            val capped = textDp.map { minOf(it, cap) }
            val q = pack(capped, rowDp, gapDp)
            if (q.rows.size <= maxLines || cap <= minCapDp) {
                val c = textDp.withIndex().filter { it.value > cap }.associate { it.index to cap }
                return Fitted(q.rows, emptySet(), c, q.rows.size)
            }
            cap = maxOf(minCapDp, cap - stepDp)
        }
    }

    /** Width a packed row takes (dp). */
    fun rowWidth(row: List<Int>, textDp: List<Double>, gapDp: Double = GAP_DP): Double =
        row.sumOf { entryDp(textDp[it]) } + gapDp * (row.size - 1).coerceAtLeast(0)
}
