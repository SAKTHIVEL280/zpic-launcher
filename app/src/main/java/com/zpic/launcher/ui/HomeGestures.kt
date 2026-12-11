package com.zpic.launcher.ui

import com.zpic.launcher.data.Gesture
import com.zpic.launcher.data.GestureBinding
import com.zpic.launcher.data.Settings
import kotlin.math.abs

/*
 * How home reads a gesture as it's made: which one it is, what its hint shows, and what letting go runs. Pure, so the
 * rules that keep a gesture from turning into another midway are written once here and tested without a phone. The
 * touch handlers in MainActivity only measure the fingers and hand the numbers in.
 */

/** The gestures home has. */
enum class GestureKind { SwipeUp, SwipeDown, SwipeLeft, SwipeRight, DoubleTap, PinchIn, PinchOut, TwoUp, TwoDown, TwoLeft, TwoRight }

/** What [kind] is set to do; null for swipe up, which always opens the app pages. */
fun Settings.binding(kind: GestureKind): GestureBinding? = when (kind) {
    GestureKind.SwipeUp -> null
    GestureKind.SwipeDown -> swipeDown
    GestureKind.SwipeLeft -> swipeLeft
    GestureKind.SwipeRight -> swipeRight
    GestureKind.DoubleTap -> doubleTap
    GestureKind.PinchIn -> pinchIn
    GestureKind.PinchOut -> pinchOut
    GestureKind.TwoUp -> twoFingerUp
    GestureKind.TwoDown -> twoFingerDown
    GestureKind.TwoLeft -> twoFingerLeft
    GestureKind.TwoRight -> twoFingerRight
}

/** Whether [kind] shows as it's made (its hint, and home following), by the settings. */
fun Settings.showsGesture(kind: GestureKind) = kind.name !in gestureQuiet

/**
 * Whether [b] can run now: not "Nothing", not an app that's gone ([installed] says), not arranging a locked layout.
 * One that can't shows no hint and gives no tick: before, it armed, buzzed and then did nothing.
 */
fun usableGesture(b: GestureBinding?, layoutLocked: Boolean, installed: (String?) -> Boolean): GestureBinding? =
    b?.takeIf { when (it.action) { Gesture.None -> false; Gesture.App -> installed(it.app); Gesture.Arrange -> !layoutLocked; else -> true } }

/**
 * Whether running a gesture ticks. A gesture whose hint showed already ticked as it armed; one made in an instant
 * (double-tap) or set to run quietly gets its one tick as it runs.
 */
fun ticksAsItRuns(kind: GestureKind?, hinted: Boolean, s: Settings): Boolean = !hinted || kind == null || !s.showsGesture(kind)

/** A gesture as it's being made, for its hint: which one, where it shows ([SwipeFeedback.dir]), how far along, what it does. */
data class GestureHintState(val kind: GestureKind, val dir: Int, val amount: Float, val binding: GestureBinding)

/** Shows [h] (or nothing) on [feedback], [fire] being the distance that runs it. */
fun SwipeFeedback.follow(h: GestureHintState?, fire: Float, haptics: Haptics?, s: Settings) {
    if (h == null) track(null, 0, 0f, fire, null)
    else track(h.binding, h.dir, h.amount, fire, haptics, h.kind, s.showsGesture(h.kind))
}

/**
 * One finger on home, from its first move to letting go: a swipe up (the app pages follow it), down, left or right.
 * Fed the finger's movement; asked what its hint shows now ([now]) and what letting go does ([release]), both from the
 * same rule, so the hint can never promise one thing and the release run another.
 *
 * A swipe **locks** half way to [fire], where its hint has fully shown: turning the finger after that never makes it
 * another swipe. Earlier, once its hint has started to show (a seventh of the way), it can't become the swipe across
 * from it: sideways into down, or down into sideways. Up stays possible until the lock, for a thumb arc that starts
 * level and bends up into the app pages. Also used for the edge swipe, fed the page's pull ([moveTo]).
 */
class SwipePath(private val fire: Float, private val bindingOf: (GestureKind) -> GestureBinding?) {
    var dx = 0f
        private set
    var dy = 0f
        private set
    /** Up or down rather than sideways; read again from the whole movement until it locks or the pages follow. */
    var vertical: Boolean? = null
        private set
    /** The app pages are following the finger up. */
    var engaged = false
        private set
    /** The swipe it has become: 1 right, -1 left, 2 down; 0 not yet. */
    var locked = 0
        private set
    private var noDown = false
    private var noSide = false

    /**
     * The finger moved by [ddx], [ddy]. [sheetOut]: the app pages are partly up. Returns how far the app pages should
     * move up with it, px, or null when they don't follow.
     */
    fun move(ddx: Float, ddy: Float, sheetOut: Boolean = false): Float? {
        dx += ddx; dy += ddy
        // Anything steeper than about 30 degrees from level counts as vertical: abs(y) >= abs(x) made a north-east
        // swipe up a coin flip.
        if (!engaged && locked == 0) vertical = abs(dy) * 1.7f >= abs(dx)
        var sheet: Float? = null
        if (vertical == true && locked == 0 && (dy < 0f || sheetOut)) {
            // The moment it turns vertical, the pages catch up with the whole climb so far.
            sheet = if (!engaged) { engaged = true; -dy } else -ddy
        }
        val h = now()
        if (h != null) {
            if (locked == 0 && abs(h.amount) >= fire * .5f) locked = h.dir
            if (abs(h.amount) >= fire * .15f) { if (h.dir == 2) noSide = true else noDown = true }
        }
        return sheet
    }

    /** Moves to [x], [y] from where it started: for a pull measured as a total, like the edge swipe's. */
    fun moveTo(x: Float, y: Float, sheetOut: Boolean = false): Float? = move(x - dx, y - dy, sheetOut)

    /** The swipe letting go here would run, for its hint; null for none (nothing set, or drawn back past the start). */
    fun now(): GestureHintState? {
        val kind = when {
            // Locked: that swipe alone, and nothing once the finger is back past where it started.
            locked == 2 -> GestureKind.SwipeDown.takeIf { dy > 0f }
            locked == 1 -> GestureKind.SwipeRight.takeIf { dx > 0f }
            locked == -1 -> GestureKind.SwipeLeft.takeIf { dx < 0f }
            // Not after the pages have followed the finger: a swipe up that came back down isn't a swipe down.
            vertical == true && dy > 0f && !engaged && !noDown -> GestureKind.SwipeDown
            vertical == false && dx > 0f && !noSide -> GestureKind.SwipeRight
            vertical == false && dx < 0f && !noSide -> GestureKind.SwipeLeft
            else -> null
        } ?: return null
        val b = bindingOf(kind) ?: return null
        val dir = when (kind) { GestureKind.SwipeDown -> 2; GestureKind.SwipeRight -> 1; else -> -1 }
        return GestureHintState(kind, dir, if (dir == 2) dy else dx, b)
    }

    sealed interface Release {
        /** Swipe up: the app pages open. */
        data object OpenPages : Release
        /** The pages followed the finger: they settle open or closed by the fling. */
        data object SettlePages : Release
        /** A swipe went far enough: run it. */
        data class Run(val hint: GestureHintState) : Release
        data object Nothing : Release
    }

    /** What letting go does, with the finger's vertical speed [velocityY] (px/s, down positive). */
    fun release(velocityY: Float = 0f, sheetOut: Boolean = false): Release = when {
        // Before the code warms up, touch samples get dropped and velocity reads near zero, so a clear upward swipe
        // counts as intent unless it ended in a real flick down.
        vertical == true && locked == 0 && dy < -fire && velocityY < 700f -> Release.OpenPages
        vertical == true && sheetOut -> Release.SettlePages
        else -> now()?.takeIf { abs(it.amount) >= fire }?.let { Release.Run(it) } ?: Release.Nothing
    }
}

/**
 * What two fingers did, from how much the gap between them changed ([dd]) and how far their middle travelled ([dx],
 * [dy]), px: whichever they did most, once it passes [slop]. Null for none.
 */
fun twoFingerKind(dd: Float, dx: Float, dy: Float, slop: Float): GestureKind? {
    val pinch = abs(dd) >= maxOf(abs(dx), abs(dy))
    val sideways = abs(dx) > abs(dy)
    return when {
        pinch && dd < -slop -> GestureKind.PinchIn
        pinch && dd > slop -> GestureKind.PinchOut
        pinch -> null
        sideways && dx < -slop -> GestureKind.TwoLeft
        sideways && dx > slop -> GestureKind.TwoRight
        !sideways && dy < -slop -> GestureKind.TwoUp
        !sideways && dy > slop -> GestureKind.TwoDown
        else -> null
    }
}

/** How far two fingers have gone along [kind]'s own way, px: negative when they're back past where they started. */
fun twoFingerTravel(kind: GestureKind, dd: Float, dx: Float, dy: Float): Float = when (kind) {
    GestureKind.PinchIn -> -dd; GestureKind.PinchOut -> dd
    GestureKind.TwoLeft -> -dx; GestureKind.TwoRight -> dx
    GestureKind.TwoUp -> -dy; GestureKind.TwoDown -> dy
    else -> 0f
}

/**
 * Which two-finger gesture a touch is making, read as the fingers move and **held** once its hint shows (a third of
 * the way to [slop]): from then on turning the fingers can't make it another. A two-finger swipe left that bent
 * downward used to run two-finger down, decided only from where the fingers ended. [bindingOf]: what a gesture does,
 * null when nothing.
 */
class TwoFingerPath(private val slop: Float, private val bindingOf: (GestureKind) -> GestureBinding?) {
    var held: GestureKind? = null
        private set

    /** The gesture being made now, for its hint; null for none, or held but drawn back. */
    fun now(dd: Float, dx: Float, dy: Float): GestureHintState? {
        val k = held ?: twoFingerKind(dd, dx, dy, slop * .3f)?.takeIf { bindingOf(it) != null } ?: return null
        held = k
        val along = twoFingerTravel(k, dd, dx, dy)
        if (along <= 0f) return null
        val b = bindingOf(k) ?: return null
        val (dir, amount) = when (k) {
            GestureKind.PinchIn, GestureKind.PinchOut -> 3 to along
            GestureKind.TwoLeft -> -1 to -along
            GestureKind.TwoRight -> 1 to along
            GestureKind.TwoUp -> -2 to -along
            else -> 2 to along
        }
        return GestureHintState(k, dir, amount, b)
    }

    /** What letting go runs: the held gesture if the fingers went far enough its way, else nothing. */
    fun result(dd: Float, dx: Float, dy: Float): GestureKind? {
        val k = held ?: return twoFingerKind(dd, dx, dy, slop)?.takeIf { bindingOf(it) != null }
        return k.takeIf { twoFingerTravel(k, dd, dx, dy) >= slop }
    }
}
