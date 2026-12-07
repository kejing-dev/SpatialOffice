package io.embodit.spatialoffice.core.layout

import java.util.concurrent.ConcurrentHashMap

/**
 * v0.7.4 (QA #20 q20-1): a pooled Stage panel is wiped before it is put away, so it never comes back with an old picture.
 *
 * What went wrong (found with per-slide hue recordings on the 6.2.1 emulator): the system renders an attachment panel's
 * content only while the panel can be seen. A panel that faded out and was parked kept the last picture it had while in
 * sight (slide 5); given slide 2 later, it showed slide 5 for one to four frames when it came back, however long its new
 * content had been composed and drawn while out of sight (held at its place a thousandth of its size, held full size
 * out of the view, under the floor: always the same). So the Stage now fades a piece by its content (Compose) and, when
 * it has faded out, keeps it at its place with its content drawn fully transparent until that clear picture has been
 * drawn and shown for a few frames; only then is it parked. When it comes back, the old picture is a clear one.
 *
 * This class keeps the faces the Compose side reports ([drawn], e.g. "clear#3" = the third wipe, drawn transparent) and
 * tells the Stage when one has been drawn long enough ([check]): at least [minFrames] Stage frames and [minMs] ms ago,
 * and the panel held that long ([check] counts from its first call). After [timeoutMs] it gives up ([Verdict.TIMEOUT],
 * logged) so a missing report never keeps a panel in place for good.
 *
 * Pure: the frame counter and the clock are passed in. [drawn] may come from another thread than [check].
 */
class PanelWipe(val minFrames: Int = 4, val minMs: Long = 60L, val timeoutMs: Long = 400L) {
    enum class Verdict { READY, WAIT, TIMEOUT }

    private class Drew(val face: String, val frame: Long, val at: Long)
    private class Wait(val frame: Long, val at: Long, var last: Long)

    private val drew = ConcurrentHashMap<String, Drew>()
    private val waits = HashMap<String, Wait>()

    /** The panel [id] has drawn [face] (a redraw of the same face keeps the first time: that is when it got there). */
    fun drawn(id: String, face: String, frame: Long, now: Long) {
        val d = drew[id]
        if (d == null || d.face != face) drew[id] = Drew(face, frame, now)
    }

    /** The face [id] drew last, or null. */
    fun face(id: String): String? = drew[id]?.face

    /**
     * Has panel [id] drawn [expected] long enough? Call it once per frame while it waits; a wait that was not asked
     * about for more than two frames starts again (the panel went away meanwhile).
     */
    fun check(id: String, expected: String, frame: Long, now: Long): Verdict {
        val w = waits[id]?.takeIf { frame - it.last <= 2 } ?: Wait(frame, now, frame).also { waits[id] = it }
        w.last = frame
        val d = drew[id]
        val drawnOk = d != null && d.face == expected && frame - d.frame >= minFrames && now - d.at >= minMs
        val heldOk = frame - w.frame >= minFrames
        if (drawnOk && heldOk) { waits.remove(id); return Verdict.READY }
        if (now - w.at > timeoutMs) { waits.remove(id); return Verdict.TIMEOUT }
        return Verdict.WAIT
    }

    /** How long [id] has been waiting (ms), 0 when it is not. */
    fun waited(id: String, now: Long): Long = waits[id]?.let { now - it.at } ?: 0L

    fun clear() { drew.clear(); waits.clear() }
}
