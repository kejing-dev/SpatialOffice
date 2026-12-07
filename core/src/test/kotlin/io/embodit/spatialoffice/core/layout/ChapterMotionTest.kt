package io.embodit.spatialoffice.core.layout

import io.embodit.spatialoffice.core.files.FileKind
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/**
 * v0.7.3 (QA #19 q19-1): every chapter change of the storyline, played frame by frame the way StageScene plays the
 * acts of [ChapterMotion.plan], measured the way the Stage logs `MOTION done chapter … overlap=…°` (degrees of
 * overlap × how visible the fainter piece is, pieces under [ChapterMotion.SEEN] left out). The line is 1° (the same as
 * a step inside a chapter); QA #19 measured 4.5–5.4° for a jump of two chapters in v0.7.2.
 */
class ChapterMotionTest {
    private val kind = FileKind.SLIDES
    private val w = 700 * 0.0008f
    private val h = 394 * 0.0008f
    private val seat = Seat(0.2f, 1.25f, -0.3f, 0.4f)

    private fun poses(chapters: List<Pair<Int, Int>>, focus: Int, radius: Float): Map<Int, FloatArray> =
        LayoutRules.chapterPoses(kind, chapters, focus, radius).mapValues { (_, p) -> ChapterMotion.target(seat, p, p.scale) }

    private class Run(val pos: Motion.Body?, val to: FloatArray, val feel: Motion.Feel, var hideAt: Float = Float.MAX_VALUE, var then: (() -> Run)? = null)

    /** Plays one change at [fps] (with a little jitter); returns (largest weighted overlap, seconds until everything is at rest). */
    private fun play(chapters: List<Pair<Int, Int>>, from: Int, to: Int, radius: Float, fps: Float, rnd: Random): Pair<Float, Float> {
        val prev = poses(chapters, from, radius); val now = poses(chapters, to, radius)
        val acts = ChapterMotion.plan(prev, now, to, null, seat.x, seat.z, w, h)
        val runs = HashMap<Int, Run>()
        for ((q, a) in acts) runs[q] = when (a) {
            ChapterMotion.Keep -> Run(Motion.Body(prev.getValue(q).copyOf()), prev.getValue(q), Motion.GLIDE)
            is ChapterMotion.Travel -> Run(Motion.Body(prev.getValue(q).copyOf(), delay = a.delay), now.getValue(q), Motion.GLIDE)
            is ChapterMotion.Out -> Run(Motion.Body(prev.getValue(q).copyOf()), a.to, ChapterMotion.FADE, hideAt = ChapterMotion.OUT_MS / 1000f)
            is ChapterMotion.OutIn -> Run(Motion.Body(prev.getValue(q).copyOf()), a.out, ChapterMotion.FADE, hideAt = ChapterMotion.OUT_MS / 1000f) {
                Run(Motion.Body(a.from.copyOf(), delay = a.inDelay - ChapterMotion.OUT_MS / 1000f), now.getValue(q), ChapterMotion.FADE)
            }
            is ChapterMotion.In -> Run(Motion.Body(a.from.copyOf(), delay = a.delay), now.getValue(q), ChapterMotion.FADE)
        }
        // every piece shown before and every piece laid out now has an act
        assertTrue(acts.keys == prev.keys + now.keys)
        var t = 0f; var worst = 0f; var done = 0f
        while (t < 3f) {
            val dt = (1f / fps) * (0.85f + 0.3f * rnd.nextFloat())
            t += dt
            var moving = false
            for ((q, r) in runs.entries.toList()) {
                if (t >= r.hideAt) { val next = r.then?.invoke(); if (next != null) runs[q] = next else runs.remove(q); continue }
                val b = r.pos ?: continue
                Motion.step(b, r.to, dt, r.feel)
                if (!Motion.arrived(b, r.to)) moving = true
            }
            val shown = runs.values.mapNotNull { it.pos?.pos }
            for (i in shown.indices) for (j in i + 1 until shown.size) {
                val seen = minOf(shown[i][Motion.ALPHA], shown[j][Motion.ALPHA]).coerceIn(0f, 1f)
                if (seen < ChapterMotion.SEEN) continue
                val o = ChapterMotion.overlapDeg(shown[i], shown[j], seat.x, seat.z, w, h) ?: continue
                worst = maxOf(worst, o * seen)
            }
            if (!moving && done == 0f && runs.values.all { it.then == null }) done = t
        }
        return worst to done
    }

    private fun changes(chapters: List<Pair<Int, Int>>): List<Pair<Int, Int>> {
        val out = ArrayList<Pair<Int, Int>>()
        for (a in chapters.indices) for (b in chapters.indices) if (a != b) {
            out += chapters[a].first to chapters[b].first                                   // click a pile
            if (chapters[a].second > 1) out += (chapters[a].first + 1) to chapters[b].first   // click a pile from inside a chapter
        }
        for (a in 0 until chapters.size - 1) {
            out += (chapters[a].first + chapters[a].second - 1) to chapters[a + 1].first    // [Next] over the end of a chapter
            out += chapters[a + 1].first to (chapters[a].first + chapters[a].second - 1)    // [Previous] over its start
        }
        return out
    }

    private fun check(name: String, chapters: List<Pair<Int, Int>>, rnd: Random) {
        var most = 0f; var longest = 0f
        for (radius in listOf(1.2f, 1.5f, 1.8f)) for (fps in listOf(90f, 60f, 30f)) for ((a, b) in changes(chapters)) {
            val (worst, done) = play(chapters, a, b, radius, fps, rnd)
            assertTrue("$name ${a + 1} -> ${b + 1} r=$radius $fps fps: overlap ${"%.2f".format(worst)}°", worst <= 0.5f)
            assertTrue("$name ${a + 1} -> ${b + 1} r=$radius $fps fps: not at rest after ${"%.2f".format(done)} s", done in 0.05f..1.4f)
            most = maxOf(most, worst); longest = maxOf(longest, done)
        }
        println("CHAPTERMOTION $name: largest overlap ${"%.2f".format(most)}°, longest change ${"%.2f".format(longest)} s")
    }

    @Test fun theDecksQaUses() {
        val rnd = Random(19)
        check("chapters-sections", listOf(0 to 3, 3 to 5, 8 to 4), rnd)
        check("chapters-titles", listOf(0 to 4, 4 to 5, 9 to 5), rnd)
        check("chapters-plain", listOf(0 to 5, 5 to 5, 10 to 2), rnd)
    }

    @Test fun manyChaptersAndLongOnes() {
        val rnd = Random(7)
        check("seven", listOf(0 to 2, 2 to 2, 4 to 2, 6 to 20, 26 to 2, 28 to 2, 30 to 2), rnd)
        check("ones", listOf(0 to 1, 1 to 1, 2 to 1, 3 to 1, 4 to 1), rnd)
        repeat(12) {
            var first = 0
            val c = (0 until 2 + rnd.nextInt(5)).map { val n = 1 + rnd.nextInt(9); (first to n).also { first += n } }
            check("random $c", c, rnd)
        }
    }

    @Test fun aJumpOfTwoChaptersStillGlidesTheNewChapterToTheFront() {
        // the pile that opens travels (it is not swapped for another panel), and the pile that changes sides fades out and in
        val chapters = listOf(0 to 3, 3 to 5, 8 to 4)
        val acts = ChapterMotion.plan(poses(chapters, 0, 1.5f), poses(chapters, 8, 1.5f), 8, null, seat.x, seat.z, w, h)
        assertTrue(acts[8] is ChapterMotion.Travel)
        assertTrue(acts[3] is ChapterMotion.OutIn)
        assertTrue(acts[0] is ChapterMotion.OutIn) // slide 1 becomes the pile of chapter 1
        assertTrue(acts[1] is ChapterMotion.Out && acts[2] is ChapterMotion.Out)
        for (q in 9..11) assertTrue(acts[q] is ChapterMotion.In)
        // the new slides on the side the front piece comes from wait until it has passed them
        assertTrue((acts[9] as ChapterMotion.In).delay > ChapterMotion.FOCUS_WAIT + 0.1f)
    }
}
