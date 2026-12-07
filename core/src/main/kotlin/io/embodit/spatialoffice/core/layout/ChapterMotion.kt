package io.embodit.spatialoffice.core.layout

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * v0.7.3 (QA #19 q19-1): how the storyline by chapters changes from one chapter to another. Pure math, unit-tested
 * (`ChapterMotionTest` plays every change of several decks frame by frame and measures the overlap the way the Stage logs it).
 *
 * v0.7.2 moved the whole row by the way the new piece in front had to go, and let piles that change sides fade while
 * the pile that opens crossed them: on the emulator two pieces lay over one another for about 0.3 s (4.5–5.4° on a jump
 * of two chapters, 1.9–3.2° on the others; user 2026-11-24: "one page lies on another for a while, it looks like a bug").
 *
 * Now a chapter change is played in three beats, and no two pieces that can be seen are ever in the same place:
 * 1. everything that does not stay where it is fades out where it stands ([FADE], a little back and smaller): the old
 *    chapter's slides, the slide that becomes a pile, piles that move or change sides. It is under [SEEN] after [FOCUS_WAIT];
 * 2. then the piece that comes to the front (the pile of the new chapter) glides from its place to the front ([Motion.GLIDE]);
 *    nothing it passes is still seen;
 * 3. every piece that comes in (the new chapter's slides, piles at their new places) fades in at its place as soon as
 *    the piece in front has passed it ([plan] works that out from the glide itself), the others at once after beat 1.
 * When the piece for the front was not shown before (stepping back over the start of a chapter), it fades in at the
 * front after beat 1 like the others.
 */
object ChapterMotion {
    /** Fading out and in: quick and exact (critically damped). */
    val FADE = Motion.Feel(omega = 20f, zeta = 1f)
    /** Pieces fainter than this are not seen (and the Stage's overlap log leaves them out, the same number). */
    const val SEEN = 0.15f
    /** Seconds the piece for the front waits before it moves: everything that fades out is under [SEEN] by then. */
    const val FOCUS_WAIT = 0.085f
    /** Milliseconds a piece that fades out is still drawn (it is below zero alpha by then); its panel is free after it. */
    const val OUT_MS = 100L
    /** A piece comes in only when the piece in front is at least this far (degrees) clear of its place. */
    const val CLEAR_DEG = 0.6f
    /** Seconds a piece that fades in from 0 takes to reach [SEEN] with [FADE] (it may start that much before it is clear). */
    const val TO_SEEN = 0.02f
    private const val SIM_DT = 1f / 240f
    private const val SIM_T = 2.5f

    sealed interface Act
    /** Stays where it is, as it is. */
    object Keep : Act
    /** The piece for the front: waits [delay] s, then glides to its place. */
    data class Travel(val delay: Float) : Act
    /** Leaves the layout: fades out towards [to], drawn for [OUT_MS]. */
    class Out(val to: FloatArray) : Act
    /** Fades out towards [out] (for [OUT_MS]), then fades in from [from] at its new place, [inDelay] s after the change began (≥ [OUT_MS]). */
    class OutIn(val out: FloatArray, val from: FloatArray, val inDelay: Float) : Act
    /** Comes into the layout: fades in from [from], after [delay] s. */
    class In(val from: FloatArray, val delay: Float) : Act

    /**
     * The acts of one chapter change. [prev] = every piece laid out before and its pose (Motion layout), [now] = every piece
     * laid out now; [focus] = the piece in front now, [focusAt] = where its panel is right now (null: at its [prev] pose);
     * ([sx], [sz]) = the seat; [wM] × [hM] = a piece at scale 1, metres.
     */
    fun plan(
        prev: Map<Int, FloatArray>, now: Map<Int, FloatArray>, focus: Int, focusAt: FloatArray?,
        sx: Float, sz: Float, wM: Float, hM: Float,
    ): Map<Int, Act> {
        val acts = LinkedHashMap<Int, Act>()
        val focusTo = now[focus]
        val focusFrom = focusAt ?: prev[focus]
        val travels = focusTo != null && focusFrom != null && focus in prev && !same(focusFrom, focusTo)
        // the glide of the piece for the front, as the Stage will play it (the spring is solved exactly, so the frame rate does not matter)
        val path = ArrayList<FloatArray>()
        if (travels) {
            val b = Motion.Body(focusFrom!!.copyOf(), delay = FOCUS_WAIT)
            var t = 0f
            while (t < SIM_T) { Motion.step(b, focusTo!!, SIM_DT, Motion.GLIDE); path += b.pos.copyOf(); t += SIM_DT; if (Motion.arrived(b, focusTo)) break }
        }
        /** Seconds after which the glide never comes within [CLEAR_DEG] of a piece standing at [p]. */
        fun clearOf(p: FloatArray): Float {
            var last = -1
            for (i in path.indices) { val o = overlapDeg(path[i], p, sx, sz, wM, hM) ?: continue; if (o > -CLEAR_DEG) last = i }
            return if (last < 0) 0f else (last + 1) * SIM_DT
        }
        fun inDelay(p: FloatArray, min: Float) = maxOf(min, clearOf(p) - TO_SEEN)
        for ((q, to) in now) {
            if (q == focus) continue
            val was = prev[q]
            if (was != null && same(was, to) && clearOf(was) == 0f) { acts[q] = Keep; continue }
            val from = fadeIn(to)
            acts[q] = if (was != null) OutIn(fadeOut(was, sx, sz), from, inDelay(to, OUT_MS / 1000f)) else In(from, inDelay(to, FOCUS_WAIT))
        }
        for ((q, was) in prev) if (q !in now && q != focus) acts[q] = Out(fadeOut(was, sx, sz))
        if (focusTo != null) acts[focus] = when {
            travels -> Travel(FOCUS_WAIT)
            focus in prev -> Keep
            else -> In(fadeIn(focusTo), FOCUS_WAIT)
        }
        return acts
    }

    /** Where a piece fades out to: where it stands, 1.5 cm further from the seat, a little smaller, alpha below zero (gone sooner). */
    fun fadeOut(p: FloatArray, sx: Float, sz: Float): FloatArray {
        val o = p.copyOf()
        val dx = o[Motion.X] - sx; val dz = o[Motion.Z] - sz
        val len = sqrt(dx * dx + dz * dz).coerceAtLeast(1e-4f)
        o[Motion.X] += dx / len * 0.015f; o[Motion.Z] += dz / len * 0.015f
        o[Motion.SCALE] *= 0.94f; o[Motion.ALPHA] = -1f
        return o
    }

    /** Where a piece fades in from: its place, a little smaller, unseen. */
    fun fadeIn(p: FloatArray): FloatArray = p.copyOf().also { it[Motion.SCALE] *= 0.92f; it[Motion.ALPHA] = 0f }

    /** Same place for the eye (3 cm), same size. */
    fun same(a: FloatArray, b: FloatArray): Boolean =
        abs(a[0] - b[0]) < 0.03f && abs(a[1] - b[1]) < 0.03f && abs(a[2] - b[2]) < 0.03f && abs(a[Motion.SCALE] - b[Motion.SCALE]) < 0.01f * b[Motion.SCALE]

    /**
     * How far two pieces lie over one another seen from the seat ([sx], [sz]), degrees from side to side (below 0: the
     * gap between them). Null when they cannot cover one another: clearly different distances (the far ring of the
     * layers is behind on purpose) or one above the other. This is the Stage's overlap log (StageScene.measureOverlap).
     */
    fun overlapDeg(a: FloatArray, b: FloatArray, sx: Float, sz: Float, wM: Float, hM: Float): Float? {
        val da = hypot(a[0] - sx, a[2] - sz); val db = hypot(b[0] - sx, b[2] - sz)
        if (abs(da - db) > 0.3f) return null
        val ha = hM * a[Motion.SCALE] / 2f; val hb = hM * b[Motion.SCALE] / 2f
        if (abs(a[1] - b[1]) >= ha + hb - 0.01f) return null
        // each panel's left and right edge as directions from the seat, measured from the direction between the two
        val rx = (a[0] - sx) + (b[0] - sx); val rz = (a[2] - sz) + (b[2] - sz)
        fun span(p: FloatArray): Pair<Float, Float> {
            val hw = wM * p[Motion.SCALE] / 2f
            val ex = cos(p[Motion.YAW]) * hw; val ez = -sin(p[Motion.YAW]) * hw
            fun dir(x: Float, z: Float) = Math.toDegrees(atan2((rx * z - rz * x).toDouble(), (rx * x + rz * z).toDouble())).toFloat()
            val l = dir(p[0] - sx - ex, p[2] - sz - ez); val r = dir(p[0] - sx + ex, p[2] - sz + ez)
            return minOf(l, r) to maxOf(l, r)
        }
        val sa = span(a); val sb = span(b)
        return minOf(sa.second, sb.second) - maxOf(sa.first, sb.first)
    }

    /** Seat-local pose → Stage-space target (x, y, z, yaw, scale, tilt, alpha 1): what the Stage moves a panel to. */
    fun target(seat: Seat, p: PanelPose, scale: Float, tiltDeg: Float = 0f): FloatArray {
        val (x, y, z) = seat.toStage(p.x, p.y, p.z)
        return floatArrayOf(x, y, z, seat.yawRad + (p.yawDeg * PI / 180.0).toFloat(), scale, (tiltDeg * PI / 180.0).toFloat(), 1f)
    }
}
