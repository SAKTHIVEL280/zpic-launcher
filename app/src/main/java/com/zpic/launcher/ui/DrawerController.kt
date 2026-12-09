package com.zpic.launcher.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.SpringSpec
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** One value, 0 = home to 1 = drawer, shared by finger, spring, predictive back and the home button. */
@Stable
class DrawerController(private val scope: CoroutineScope) {
    val progress = Animatable(0f)
    /** Opening may overshoot a little; closing never does (see [ZpicMotion.sheet]). */
    var openSpring: SpringSpec<Float> = SpringSpec()
    var closeSpring: SpringSpec<Float> = SpringSpec()
    /** Finger distance in px for a full open. Matches how far the sheet itself moves, so it stays under the finger. */
    var travel = 1500f

    /**
     * Where the finger has put the sheet, null once a spring owns it. Drag events arrive faster than snapTo runs, and
     * each snapTo cancels the one before it, so deltas are summed here synchronously and never dropped. It's state, and
     * [value] reads it first: a quick swipe used to lift before its snapTo had run, the end of the swipe read the old
     * position (0), nothing settled the sheet, and it was left a sliver open: invisible, yet covering home and taking
     * every tap and scroll.
     */
    private var dragged by mutableStateOf<Float?>(null)

    /** Where the sheet is: the finger's place while it's being dragged, else the spring's. */
    val value: Float get() = dragged ?: progress.value
    val isOpen: Boolean get() = (dragged ?: progress.targetValue) > 0.5f
    val isShown: Boolean get() = value > 0.001f || progress.isRunning

    fun drag(deltaPx: Float) {
        val next = (value + deltaPx / travel).coerceIn(0f, 1f)
        dragged = next
        scope.launch { progress.snapTo(next) }
    }

    fun set(value: Float) {
        val next = value.coerceIn(0f, 1f)
        dragged = next
        scope.launch { progress.snapTo(next) }
    }

    /** velocity is px/s with up positive. */
    fun settle(velocity: Float) {
        val at = value
        val open = if (kotlin.math.abs(velocity) > 500f) velocity > 0 else at > 0.3f
        animateTo(if (open) 1f else 0f, velocity / travel)
    }

    /**
     * Left where a finger put it, with no finger on it any more and no spring moving it: sent to whichever end it's
     * nearer. The last word after every touch, whatever path that touch took through the handlers.
     */
    fun settleIfLoose() {
        if (dragged != null && !progress.isRunning) settle(0f)
    }

    fun open() = animateTo(1f, 0f)
    fun close() = animateTo(0f, 0f)
    /**
     * Closed at once, in this very call when nothing is moving the sheet: so a return to home can close it before
     * the first frame is drawn, with no glimpse of it on the way.
     */
    fun snapClosed() { dragged = null; scope.launch(start = kotlinx.coroutines.CoroutineStart.UNDISPATCHED) { progress.snapTo(0f) } }
    /** Open at once, with nothing half-way left over (see [snapClosed]). */
    fun snapOpen() { dragged = null; scope.launch(start = kotlinx.coroutines.CoroutineStart.UNDISPATCHED) { progress.snapTo(1f) } }

    private fun animateTo(target: Float, velocity: Float) {
        val finger = dragged
        dragged = null
        scope.launch {
            // From where the finger left it, even if its last snapTo hasn't run yet.
            if (finger != null && progress.value != finger) progress.snapTo(finger)
            progress.animateTo(target, if (target > .5f) openSpring else closeSpring, velocity)
        }
    }
}
