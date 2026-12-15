package com.zpic.launcher.ui

import androidx.compose.ui.geometry.Offset
import com.zpic.launcher.data.GestureBinding
import com.zpic.launcher.data.Settings

/**
 * Home's touch, from fingers to what they do: one-finger swipes, two-finger gestures and the edge swipe, each read by its
 * rule (SwipePath, TwoFingerPath), shown on [hint] as it's made, and run through [run] when let go far enough.
 *
 * The screen's pointer handlers only report what the fingers did, in home's own px: where a touch started, how far a
 * finger moved, which fingers are down, how far the pages were pulled past the end. Everything between (which fingers
 * make the pair, a pair that changes fingers making nothing, a second finger cutting an edge swipe short, the start
 * point the hint shows above, letting go of the hint however a touch ends) is decided here, so it can be tested by
 * replaying touches and holds for all three paths at once.
 */
class HomeTouch(val hint: SwipeFeedback) {
    // ---- set by the screen as it composes, so every touch reads the latest

    var settings: Settings = Settings()
    /** What [b] does now, or null if it can't run (see usableGesture). */
    var usable: (GestureBinding?) -> GestureBinding? = { it }
    /** Whether the edge swipe may run now (not while arranging or over the app pages). */
    var edgeAllowed: () -> Boolean = { true }
    var motion: ZpicMotion? = null
    var haptics: Haptics? = null
    /** How far a one-finger swipe (and the edge swipe) must go to run, px. */
    var fire = 1f
    /** How far two fingers must go to run their gesture, px. */
    var twoSlop = 1f
    /** Home's px to the window's, for where the hint shows. */
    var toWindow: (Offset) -> Offset = { it }
    /** Runs a gesture that was made; [hinted] says its hint showed (and so already ticked). */
    var run: (GestureBinding, GestureKind?, Boolean) -> Unit = { _, _, _ -> }

    private fun bindingOf(k: GestureKind?) = k?.let { usable(settings.binding(it)) }

    /** The hint springs back (or, with nothing to animate it, just goes). */
    private fun letGoOfHint(fired: Boolean = true) {
        val sc = hint.scope; val m = motion
        if (sc != null && m != null) hint.release(sc, m, fired) else hint.follow(null, fire, null, settings)
    }

    // ---- one finger

    private var one: SwipePath? = null

    /** A finger started dragging on home at [at]. */
    fun oneStart(at: Offset) {
        runCatching { android.util.Log.d("ZpicTouch", "one finger: start at $at") }
        one = SwipePath(fire) { bindingOf(it) }
        hint.start(at)
        hint.startsAt(toWindow(at))
    }

    /** It moved by [dx], [dy]; [pagesOut]: the app pages are partly up. Returns how far the app pages follow it up, px, or null. */
    fun oneMove(dx: Float, dy: Float, pagesOut: Boolean): Float? {
        val p = one ?: return null
        val pages = p.move(dx, dy, pagesOut)
        hint.follow(p.now(), fire, haptics, settings)
        return pages
    }

    /**
     * It lifted, moving up at [velocityY] px/s (down positive). A swipe that went far enough runs; what's returned also
     * says whether the app pages open or settle, which is the screen's to do.
     */
    fun oneEnd(velocityY: Float, pagesOut: Boolean): SwipePath.Release {
        val p = one ?: return SwipePath.Release.Nothing
        one = null
        letGoOfHint()
        val r = p.release(velocityY, pagesOut)
        if (r is SwipePath.Release.Run) run(r.hint.binding, r.hint.kind, true)
        return r
    }

    /** The drag was cancelled: nothing runs. */
    fun oneCancel() { one = null; letGoOfHint(fired = false) }

    // ---- two fingers

    private class Pair2(val path: TwoFingerPath) {
        var first: Long? = null; var second: Long? = null
        var two = false; var tracked = false; var lost = false
        var startDist = 0f; var startX = 0f; var startY = 0f
        var dist = 0f; var x = 0f; var y = 0f
    }
    private var pair: Pair2? = null

    /** Two fingers are down on home now: a page drag they cut short isn't a released edge swipe. */
    var twoFingers = false
        private set

    /** A touch began on home (its first finger down). */
    fun touchStart() { pair = Pair2(TwoFingerPath(twoSlop) { bindingOf(it) }) }

    /**
     * The fingers down now, by pointer id, at home px. The same two fingers count throughout: one lifting and another
     * landing used to jump the middle against where the first pair started, making a gesture out of nothing. True while
     * the touch is the two fingers' (the screen consumes it then, so nothing under it also acts on it).
     */
    fun fingers(down: List<Pair<Long, Offset>>): Boolean {
        val t = pair ?: return false
        runCatching { android.util.Log.d("ZpicTouch", "fingers ${down.map { it.first }} two=${t.two} lost=${t.lost}") }
        if (down.size >= 2 && !t.two) { t.first = down[0].first; t.second = down[1].first }
        val a = down.firstOrNull { it.first == t.first }?.second
        val b = down.firstOrNull { it.first == t.second }?.second
        if (t.two && (a == null || b == null)) t.lost = true
        if (down.size < 2 || a == null || b == null || t.lost) return t.two
        val d = (a - b).getDistance(); val cx = (a.x + b.x) / 2f; val cy = (a.y + b.y) / 2f
        if (!t.two) {
            t.two = true; twoFingers = true
            t.startDist = d; t.startX = cx; t.startY = cy
            // Where it starts: between the two fingers, level with the higher, so its hint shows above both.
            hint.startsAt(toWindow(Offset(cx, minOf(a.y, b.y))))
        }
        t.dist = d; t.x = cx; t.y = cy
        // As it's made: its hint (in the middle for a pinch, at the far edge for a swipe), read early from a third of the
        // distance that runs it.
        val now = t.path.now(t.dist - t.startDist, t.x - t.startX, t.y - t.startY)
        runCatching { android.util.Log.d("ZpicTouch", "dd=${t.dist - t.startDist} now=${now?.kind} binding=${bindingOf(GestureKind.PinchIn)}") }
        if (now != null || t.tracked) hint.follow(now, twoSlop, haptics, settings)
        if (now != null) t.tracked = true
        return true
    }

    /**
     * The touch ended: every finger up, or [cancelled] (the watch restarted mid-gesture), when nothing runs. [allowed]:
     * home is what's showing; a pinch over the app pages or the pause screen is theirs.
     */
    fun touchEnd(cancelled: Boolean = false, allowed: Boolean = true) {
        val t = pair ?: return
        pair = null; twoFingers = false
        // However it ends: its hint used to stay up when the watch restarted mid-gesture.
        if (t.tracked) letGoOfHint()
        if (!t.two || cancelled) return
        val k = t.path.result(t.dist - t.startDist, t.x - t.startX, t.y - t.startY)
        // One tick: its hint already ticked as it armed, unless it ran quietly.
        bindingOf(k)?.takeIf { allowed }?.let { run(it, k, t.tracked) }
    }

    // ---- the edge swipe

    private var edge: SwipePath? = null

    /** A finger came down on the pages at [at], window px: an edge swipe's hint shows above it. */
    fun edgeStart(at: Offset) = hint.startsAt(at)

    /**
     * The pages were pulled [dx] px past the first or last page (right positive), the same rules as a swipe on the page
     * itself, fed the pull; [done]: the finger lifted.
     */
    fun edgePull(dx: Float, done: Boolean) {
        val p = edge ?: SwipePath(fire) { bindingOf(it)?.takeIf { _ -> edgeAllowed() } }.also { edge = it }
        p.moveTo(dx, 0f)
        // A second finger landing cut the page drag short: that's a two-finger gesture, not this swipe.
        val cut = twoFingers
        if (!done) hint.follow(p.now()?.takeIf { !cut }, fire, haptics, settings)
        else {
            letGoOfHint()
            (p.release() as? SwipePath.Release.Run)?.takeIf { !cut }?.let { run(it.hint.binding, it.hint.kind, true) }
            edge = null
        }
        // Brought all the way back: the next pull starts afresh.
        if (!done && dx == 0f) edge = null
    }
}
