package io.embodit.spatialoffice.core.layout

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** v0.7.4: QA #20 q20-1 (a reused panel shows its old picture) and q20-2 (legend names cut at a fixed cell width). */
class RevealAndLegendTest {
    private fun r() = PanelWipe(minFrames = 3, minMs = 50, timeoutMs = 700)

    @Test
    fun aPanelWaitsUntilItsClearPictureIsDrawn() {
        val g = r()
        // the panel showed slide 5 long ago
        g.drawn("piece-4", "piece/4/page#1", frame = 10, now = 1_000)
        // now it is to show slide 2: hidden until Compose has drawn that face
        var f = 200L; var t = 5_000L
        repeat(5) { assertEquals(PanelWipe.Verdict.WAIT, g.check("piece-4", "piece/1/page#2", f++, t)); t += 14 }
        g.drawn("piece-4", "piece/1/page#2", f, t)
        // drawn this frame: still two more frames and 50 ms for the system to take the new picture
        assertEquals(PanelWipe.Verdict.WAIT, g.check("piece-4", "piece/1/page#2", f, t))
        var v = PanelWipe.Verdict.WAIT; var n = 0
        while (v == PanelWipe.Verdict.WAIT) { f++; t += 14; n++; v = g.check("piece-4", "piece/1/page#2", f, t) }
        assertEquals(PanelWipe.Verdict.READY, v)
        assertTrue("at least three frames and 50 ms after the draw, was $n frames", n >= 3 && n * 14 >= 50)
    }

    @Test
    fun anOldDrawOfTheSameFaceStillNeedsThreeHeldFrames() {
        val g = r()
        g.drawn("bar", "bar/SPREAD#2", 10, 1_000)
        // drawn long ago and expected now: still held three frames where the system draws it
        assertEquals(PanelWipe.Verdict.WAIT, g.check("bar", "bar/SPREAD#2", 100, 3_000))
        assertEquals(PanelWipe.Verdict.WAIT, g.check("bar", "bar/SPREAD#2", 101, 3_014))
        assertEquals(PanelWipe.Verdict.WAIT, g.check("bar", "bar/SPREAD#2", 102, 3_028))
        assertEquals(PanelWipe.Verdict.READY, g.check("bar", "bar/SPREAD#2", 103, 3_042))
    }

    @Test
    fun aRedrawOfTheSameFaceKeepsItsFirstTime() {
        val g = r()
        g.drawn("piece-1", "x", 100, 1_000)
        g.drawn("piece-1", "x", 104, 1_060)
        g.check("piece-1", "x", 101, 1_014); g.check("piece-1", "x", 102, 1_028); g.check("piece-1", "x", 103, 1_042)
        assertEquals(PanelWipe.Verdict.READY, g.check("piece-1", "x", 104, 1_056))
    }

    @Test
    fun aMissingReportLetsThePanelThroughAfterTheTimeout() {
        val g = r()
        var f = 0L; var t = 0L
        var v: PanelWipe.Verdict
        do { v = g.check("piece-0", "never", f++, t); t += 14 } while (v == PanelWipe.Verdict.WAIT)
        assertEquals(PanelWipe.Verdict.TIMEOUT, v)
        assertTrue(t in 700..730)
    }

    @Test
    fun aWaitThatWasNotAskedAboutStartsAgain() {
        val g = r()
        g.check("piece-0", "a", 0, 0)
        // 600 ms later, asked again after a gap of many frames: a new wait, not a timeout
        assertEquals(PanelWipe.Verdict.WAIT, g.check("piece-0", "a", 40, 600))
        assertEquals(PanelWipe.Verdict.WAIT, g.check("piece-0", "a", 41, 800))
        assertTrue(g.waited("piece-0", 800) in 190..210)
    }

    // ---- q20-2 legend ----

    /** Roughly 15 sp Roboto: widths measured on the emulator for the QA #20 names (dp). */
    private val names = mapOf("East" to 31.0, "South" to 40.0, "South-west" to 76.0, "North" to 40.0, "North-east" to 74.0)

    @Test
    fun theQa20NamesFitInTwoRowsWithoutCutting() {
        val w = names.values.toList()
        val p = LegendRows.pack(w, rowDp = 268.0)
        assertEquals(2, p.rowCount)
        assertTrue(p.wraps.isEmpty())
        for (row in p.rows) assertTrue(LegendRows.rowWidth(row, w) <= 268.0)
        // every entry is at least as wide as its text: nothing is squeezed
        for ((i, t) in w.withIndex()) assertTrue(LegendRows.entryDp(t) >= LegendRows.SWATCH_DP + LegendRows.TEXT_GAP_DP + t)
    }

    @Test
    fun aRowIsFilledBeforeANewOneStarts() {
        val w = listOf(60.0, 60.0, 60.0, 60.0)
        val p = LegendRows.pack(w, rowDp = 268.0)
        // 81 + 14 + 81 + 14 + 81 = 271 > 268: three do not fit, so two and two
        assertEquals(listOf(listOf(0, 1), listOf(2, 3)), p.rows)
        val q = LegendRows.pack(listOf(50.0, 50.0, 50.0, 50.0), rowDp = 268.0)
        // 71 + 14 + 71 + 14 + 71 = 241 fits three on the first row
        assertEquals(listOf(listOf(0, 1, 2), listOf(3)), q.rows)
    }

    @Test
    fun aNameWiderThanARowGetsItsOwnRowAndMayWrap() {
        val p = LegendRows.pack(listOf(40.0, 300.0, 40.0), rowDp = 268.0)
        assertEquals(listOf(listOf(0), listOf(1), listOf(2)), p.rows)
        assertEquals(setOf(1), p.wraps)
    }

    @Test
    fun longChineseNamesUseTheWholeRow() {
        // 15 sp CJK ≈ 15 dp a character: 「西南大区销售额」 7 characters ≈ 105 dp, two to a row
        val w = listOf(105.0, 105.0, 30.0, 105.0)
        val p = LegendRows.pack(w, rowDp = 268.0)
        assertEquals(listOf(listOf(0, 1), listOf(2, 3)), p.rows)
        for (row in p.rows) assertTrue(LegendRows.rowWidth(row, w) <= 268.0)
    }

    @Test
    fun theQa20NamesFitWithoutShortening() {
        val f = LegendRows.fit(names.values.toList(), 268.0, maxLines = 3)
        assertEquals(2, f.lines)
        assertTrue(f.caps.isEmpty())
    }

    @Test
    fun aWrappedNameCountsTwoLinesAndTooManyLinesShortenTheWidest() {
        // the emulator case: 111 / 343 / 191 / 41 / 143 dp, 3 lines allowed
        val w = listOf(111.0, 343.0, 191.0, 41.0, 143.0)
        val f = LegendRows.fit(w, 268.0, maxLines = 3)
        assertTrue("lines ${f.lines}", f.lines <= 3)
        assertTrue(f.wraps.isEmpty())
        // the short name is never shortened, the long ones are, all to the same cap
        assertTrue(3 !in f.caps)
        assertTrue(1 in f.caps)
        assertEquals(1, f.caps.values.toSet().size)
        for (row in f.rows) assertTrue(LegendRows.rowWidth(row, w.mapIndexed { i, t -> f.caps[i] ?: t }) <= 268.0)
        // the cap is the widest that packs: 4 dp more would need a fourth row
        val more = f.caps.values.first() + 4.0
        assertTrue(LegendRows.pack(w.map { minOf(it, more) }, 268.0).rowCount > 3)
    }

    @Test
    fun aWrappedNameThatFitsTwoLinesIsKept() {
        val f = LegendRows.fit(listOf(40.0, 300.0, 40.0), 268.0, maxLines = 4)
        assertEquals(setOf(1), f.wraps)
        assertEquals(4, f.lines)
        // the same name that would need three lines is shortened to one row instead
        val g = LegendRows.fit(listOf(40.0, 300.0, 40.0), 268.0, maxLines = 4, twoLines = { false })
        assertTrue(g.wraps.isEmpty())
        assertEquals(setOf(1), g.caps.keys)
        assertEquals(3, g.lines)
    }
}
