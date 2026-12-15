package com.zpic.launcher.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.ToggleOn
import androidx.compose.material.icons.outlined.ViewCarousel
import androidx.compose.material.icons.outlined.Screenshot
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.toSize
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zpic.launcher.data.AppEntry
import com.zpic.launcher.data.Gesture
import com.zpic.launcher.data.GestureBinding
import com.zpic.launcher.data.Settings
import com.zpic.launcher.data.label
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.sign

/** What a gesture does, in a word or two, as the settings and the swipe hint both say it. */
fun Gesture.title(app: String? = null): String = when (this) {
    Gesture.None -> "Nothing"
    Gesture.Notifications -> "Notifications"
    Gesture.Drawer -> "Apps"
    Gesture.Search -> "Search"
    Gesture.Lock -> "Lock screen"
    Gesture.Settings -> "Customize"
    Gesture.App -> app ?: "Open an app"
    Gesture.QuickSettings -> "Quick settings"
    Gesture.Recents -> "Recent apps"
    Gesture.Screenshot -> "Screenshot"
    Gesture.Arrange -> "Arrange home"
}

val Gesture.icon: ImageVector get() = when (this) {
    Gesture.None -> Icons.Outlined.Block
    Gesture.Notifications -> Icons.Outlined.Notifications
    Gesture.Drawer -> Icons.Outlined.Apps
    Gesture.Search -> Icons.Outlined.Search
    Gesture.Lock -> Icons.Outlined.Lock
    Gesture.Settings -> Icons.Outlined.Tune
    Gesture.App -> Icons.AutoMirrored.Outlined.OpenInNew
    Gesture.QuickSettings -> Icons.Outlined.ToggleOn
    Gesture.Recents -> Icons.Outlined.ViewCarousel
    Gesture.Screenshot -> Icons.Outlined.Screenshot
    Gesture.Arrange -> Icons.Outlined.Dashboard
}

/**
 * A gesture on home as it happens: which one it is, how far it has gone, and whether letting go now will run it.
 * Only the travel changes on every frame, and it's read in layer blocks alone, so following the finger redraws
 * home without recomposing anything.
 */
@Stable
class SwipeFeedback {
    /** The distance a gesture must travel to count, px. */
    var fire = 1f
    private val travel = mutableFloatStateOf(0f)
    /** Where it shows and which way home gives: 1 right, -1 left, 2 down, -2 up, 3 in the middle (a pinch); 0 none. */
    var dir by mutableIntStateOf(0)
        private set
    var binding by mutableStateOf<GestureBinding?>(null)
        private set
    /** Which gesture it is, for its own setting: shown as it's made, or not. */
    var kind by mutableStateOf<GestureKind?>(null)
        private set
    /** Shown as it's made: the hint says what it does and home follows the finger. Off for a gesture set to run quietly. */
    var shows by mutableStateOf(true)
        private set
    /** Far enough that letting go runs it. */
    var armed by mutableStateOf(false)
        private set
    private var settling: Job? = null

    /** Where the follower below runs; set by the screen that owns this. Without it the pull is simply the finger's. */
    var scope: CoroutineScope? = null
    /** Whether home follows the finger at all (the motion setting); the follower chases zero when it doesn't. */
    var follows = true

    // What's drawn chases what the finger asks for through a critically damped spring that keeps its velocity, so home
    // flows after the finger and glides to rest, instead of stepping when a swipe locks in or jumping on a direction change.
    private val shownX = mutableFloatStateOf(0f)
    private val shownY = mutableFloatStateOf(0f)
    private val shownScale = mutableFloatStateOf(1f)
    private val vel = FloatArray(3)
    private var follower: Job? = null

    private fun wake() {
        if (follower?.isActive == true) return
        val sc = scope ?: return
        follower = sc.launch {
            var last = androidx.compose.runtime.withFrameNanos { it }
            while (true) {
                val now = androidx.compose.runtime.withFrameNanos { it }
                val dt = ((now - last) / 1_000_000_000f).coerceIn(0f, .032f); last = now
                val rested = step(0, shownX, pullX(follows), dt) and step(1, shownY, pullY(follows), dt) and
                    step(2, shownScale, pinchScale(follows), dt)
                if (rested) break
            }
        }
    }

    /** One step of the spring for [i]; true once it has come to rest on [target]. */
    private fun step(i: Int, state: androidx.compose.runtime.MutableFloatState, target: Float, dt: Float): Boolean {
        var x = state.floatValue; var v = vel[i]
        val k = 900f; val c = 60f
        repeat(2) {
            v += (k * (target - x) - c * v) * (dt / 2f)
            x += v * (dt / 2f)
        }
        val rest = abs(x - target) < .02f && abs(v) < .5f
        if (rest) { x = target; v = 0f }
        vel[i] = v; state.floatValue = x
        return rest
    }

    /** Home's sideways pull as drawn, px: [pullX] smoothed. Read in layer blocks. */
    fun shownPullX(): Float = if (scope == null) pullX(follows) else shownX.floatValue
    fun shownPullY(): Float = if (scope == null) pullY(follows) else shownY.floatValue
    fun shownPinchScale(): Float = if (scope == null) pinchScale(follows) else shownScale.floatValue

    fun start(at: Offset = Offset.Zero) {
        settling?.cancel()
        travel.floatValue = 0f
    }

    // Where the gesture started, in the window's px (for two fingers, between them and level with the higher): a side
    // swipe's hint sits just above that spot, where it can be seen, rather than half way down the screen's edge. Every
    // touch that can make a side swipe sets it as it starts, so it's never one from an earlier gesture.
    private val startX = mutableFloatStateOf(0f)
    private val startY = mutableFloatStateOf(0f)
    /** Whether a touch has said where gestures start. */
    var startKnown by mutableStateOf(false)
        private set

    /** The gesture being made started at [at], window px. */
    fun startsAt(at: Offset) {
        startX.floatValue = at.x; startY.floatValue = at.y
        if (!startKnown) startKnown = true
    }

    /** Where the gesture started, window px. Read in layer blocks. */
    val startPoint: Offset get() = Offset(startX.floatValue, startY.floatValue)

    fun track(b: GestureBinding?, direction: Int, amount: Float, fire: Float, haptics: Haptics?, kind: GestureKind? = null, shows: Boolean = true) {
        settling?.cancel()
        this.fire = fire
        if (b != binding) binding = b
        if (direction != dir) dir = direction
        if (kind != this.kind) this.kind = kind
        if (shows != this.shows) this.shows = shows
        travel.floatValue = if (b == null) 0f else amount
        // Armed at the firing distance, and let go of only a little short of it, so a finger resting right at the point
        // doesn't buzz over and over.
        val now = b != null && abs(amount) >= if (armed) fire * .85f else fire
        // A tick the moment it would fire, so the finger knows without looking; none for a gesture set to run quietly.
        if (now != armed) { armed = now; if (now && shows) haptics?.tick() }
        wake()
    }

    /** Springs back to rest. */
    fun release(scope: CoroutineScope, motion: ZpicMotion, fired: Boolean = true) {
        val from = travel.floatValue
        settling?.cancel()
        settling = scope.launch {
            if (!fired) armed = false
            animate(from, 0f, animationSpec = motion.settle()) { v, _ -> travel.floatValue = v; wake() }
            armed = false; binding = null; dir = 0; kind = null
        }
    }

    /** How far along the gesture is, 0 to 1 at the point it fires (and a little past). Read in layer blocks. */
    val progress: Float get() = (abs(travel.floatValue) / fire.coerceAtLeast(1f)).coerceIn(0f, 1.4f)

    /** Gives a little and then resists, never passing [limit]. */
    private fun rubber(v: Float, limit: Float): Float = v.sign * limit * (1f - 1f / (abs(v) / limit * .6f + 1f))

    private val pinch get() = kind == GestureKind.PinchIn || kind == GestureKind.PinchOut

    /** How far home moves sideways with the finger, px. Read in layer blocks. */
    // A small give, a quarter of the firing distance at most: home sliding further read as too much.
    fun pullX(follows: Boolean = true): Float = if (follows && shows && (dir == 1 || dir == -1)) rubber(travel.floatValue, fire * .22f) else 0f
    fun pullY(follows: Boolean = true): Float = if (follows && shows && (dir == 2 || dir == -2)) rubber(travel.floatValue, fire * .22f) else 0f

    /** How much home shrinks under a pinch in, or grows under a pinch out, as a scale. Read in layer blocks. */
    fun pinchScale(follows: Boolean = true): Float {
        if (!follows || !shows || !pinch || dir != 3) return 1f
        val give = abs(rubber(travel.floatValue, fire * .5f)) / fire.coerceAtLeast(1f)
        return if (kind == GestureKind.PinchIn) 1f - give * .09f else 1f + give * .06f
    }

    /** Whether home is moving sideways or in scale with a gesture now, which pulls joined shelves off the screen's edge. */
    fun shiftsHome(follows: Boolean): Boolean = follows && shows && binding != null && (dir == 1 || dir == -1 || (dir == 3 && pinch))
}

/**
 * While making a gesture on home, a pill says what letting go will do. A swipe left or right (one finger or two) slides it
 * in at the edge it pulls away from, level with just above where the finger started, where it can be read; a swipe up or down slides it in from the edge it pulls
 * away from, and a pinch grows it in the middle. It fills with the theme's colour the moment
 * the gesture is far enough. An app shows its own icon.
 */
@Composable
fun GestureHint(swipe: SwipeFeedback, apps: List<AppEntry>, s: Settings) {
    val b = swipe.binding ?: return
    val dir = swipe.dir
    if (dir == 0 || !swipe.shows) return
    val scheme = MaterialTheme.colorScheme
    val armed = swipe.armed
    val bg by animateColorAsState(if (armed) scheme.primary else scheme.surfaceContainerHighest, LocalMotion.current.effects(), label = "hint")
    val fg by animateColorAsState(if (armed) scheme.onPrimary else scheme.onSurface, LocalMotion.current.effects(), label = "hintInk")
    val app = if (b.action == Gesture.App) apps.firstOrNull { it.key == b.app } else null
    val name = b.action.title(app?.label(s))
    val pill: @Composable (Modifier) -> Unit = { m ->
        Row(
            m.clip(CircleShape).background(bg).padding(start = 6.dp, end = 16.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (app != null) AppIcon(app, s, 32, rememberIconColors(scheme.onSurface, s))
            else Box(Modifier.size(32.dp).clip(CircleShape).background(fg.copy(alpha = .12f)), Alignment.Center) {
                Icon(b.action.icon, null, Modifier.size(18.dp), tint = fg)
            }
            Spacer(Modifier.width(10.dp))
            Text(name, color = fg, fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 1)
        }
    }
    // A sideways swipe: at the screen's edge as always, sliding in and growing as it always did, at the height just
    // above where the finger started (still while the finger moves on).
    if ((dir == 1 || dir == -1) && swipe.startKnown) {
        // Where this layer sits in the window and how big it is, to turn the start's window position into its own.
        var area by remember { mutableStateOf(Rect.Zero) }
        val density = LocalDensity.current
        val topInset = WindowInsets.statusBars.getTop(density)
        // The navigation bar's sides (in landscape), kept clear as the edge hint always kept them.
        val direction = androidx.compose.ui.platform.LocalLayoutDirection.current
        val sideLeft = WindowInsets.navigationBars.getLeft(density, direction).toFloat()
        val sideRight = WindowInsets.navigationBars.getRight(density, direction).toFloat()
        Box(Modifier.fillMaxSize().onGloballyPositioned { area = Rect(it.positionInRoot(), it.size.toSize()) }) {
            pill(Modifier.graphicsLayer {
                val p = swipe.progress
                val shown = FastOutSlowInEasing.transform((p / .5f).coerceIn(0f, 1f))
                // Not before its first layout says where it is.
                alpha = if (area.width > 0f) shown else 0f
                val k = .82f + .18f * p.coerceAtMost(1f) + (if (p > 1f) (p - 1f) * .15f else 0f)
                scaleX = k; scaleY = k
                val from = swipe.startPoint
                val at = from - area.topLeft
                val margin = 16.dp.toPx()
                // Clear of the fingertip and the finger's pad behind it.
                val gap = 44.dp.toPx()
                val w = size.width; val h = size.height
                val slide = (1f - shown) * 24.dp.toPx()
                // At the edge the swipe pulls away from, as it always was (left for a swipe right, right for a swipe
                // left), sliding in from it; only its height follows the finger.
                translationX = if (dir == 1) margin + sideLeft - slide else area.width - w - margin - sideRight + slide
                // Below the finger only when it started too near the top for the hint to fit above.
                translationY = if (from.y - gap - h >= topInset + margin) at.y - gap - h else at.y + gap
            })
        }
        return
    }
    val align = when (dir) { 1 -> Alignment.CenterStart; -1 -> Alignment.CenterEnd; 2 -> Alignment.TopCenter; -2 -> Alignment.BottomCenter; else -> Alignment.Center }
    Box(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(16.dp).padding(bottom = if (dir == -2) 48.dp else 0.dp), align) {
        pill(Modifier.graphicsLayer {
            val p = swipe.progress
            val shown = FastOutSlowInEasing.transform((p / .5f).coerceIn(0f, 1f))
            alpha = shown
            // In the middle it grows from smaller, as if coming toward you; at an edge it slides in from it.
            val k = (if (dir == 3) .7f + .3f * shown else .82f + .18f * p.coerceAtMost(1f)) + (if (p > 1f) (p - 1f) * .15f else 0f)
            scaleX = k; scaleY = k
            val slide = (1f - shown) * 24.dp.toPx()
            when (dir) { 1 -> translationX = -slide; -1 -> translationX = slide; 2 -> translationY = -slide; -2 -> translationY = slide }
        })
    }
}

/**
 * A small phone that shows the gesture being made, over and over: a fingertip travels across its screen and leaves a
 * fading trail, then what the gesture does pops up in the middle (an app as its own icon). It makes clear which way "swipe left" goes, which a
 * word alone didn't. Still, with an arrow, when motion is reduced.
 */
@Composable
fun GestureDemo(kind: GestureKind, action: Gesture, modifier: Modifier = Modifier, app: AppEntry? = null, s: Settings? = null) {
    val scheme = MaterialTheme.colorScheme
    val motion = LocalMotion.current
    val still = motion.reduced
    val t = if (still) null else rememberInfiniteTransition(label = "demo").animateFloat(
        0f, 1f, infiniteRepeatable(tween(2200, easing = LinearEasing), RepeatMode.Restart), label = "t",
    )
    val screen = scheme.surfaceContainerHighest
    val frame = scheme.outline
    val finger = scheme.primary
    val content = scheme.onSurfaceVariant.copy(alpha = .28f)
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width; val h = size.height
            val r = CornerRadius(w * .18f)
            drawRoundRect(screen, cornerRadius = r)
            drawRoundRect(frame.copy(alpha = .5f), cornerRadius = r, style = Stroke(1.5.dp.toPx()))
            // A hint of a home screen: a clock line and a few app dots, so it reads as a phone and not a box.
            drawRoundRect(content, Offset(w * .2f, h * .14f), Size(w * .42f, h * .07f), CornerRadius(h * .035f))
            for (i in 0 until 3) drawCircle(content, w * .07f, Offset(w * (.28f + i * .22f), h * .82f))
            val now = t?.value ?: .62f
            // The stroke runs from .1 to .6 of the loop; the result shows from there on.
            val move = FastOutSlowInEasing.transform(((now - .1f) / .5f).coerceIn(0f, 1f))
            val (from, to) = when (kind) {
                GestureKind.SwipeUp -> Offset(w * .5f, h * .78f) to Offset(w * .5f, h * .3f)
                GestureKind.SwipeDown -> Offset(w * .5f, h * .25f) to Offset(w * .5f, h * .7f)
                GestureKind.SwipeLeft -> Offset(w * .8f, h * .5f) to Offset(w * .2f, h * .5f)
                GestureKind.SwipeRight -> Offset(w * .2f, h * .5f) to Offset(w * .8f, h * .5f)
                GestureKind.DoubleTap -> Offset(w * .5f, h * .5f) to Offset(w * .5f, h * .5f)
                GestureKind.TwoUp -> Offset(w * .5f, h * .74f) to Offset(w * .5f, h * .32f)
                GestureKind.TwoDown -> Offset(w * .5f, h * .28f) to Offset(w * .5f, h * .68f)
                GestureKind.TwoLeft -> Offset(w * .76f, h * .42f) to Offset(w * .24f, h * .42f)
                GestureKind.TwoRight -> Offset(w * .24f, h * .42f) to Offset(w * .76f, h * .42f)
                // For a pinch, the first finger's path; the second mirrors it through the middle.
                GestureKind.PinchIn -> Offset(w * .22f, h * .26f) to Offset(w * .42f, h * .44f)
                GestureKind.PinchOut -> Offset(w * .42f, h * .44f) to Offset(w * .22f, h * .26f)
            }
            // Two fingers: side by side for a two-finger swipe, opposite corners for a pinch.
            val second: (Offset) -> Offset = when (kind) {
                GestureKind.TwoUp, GestureKind.TwoDown -> { p -> Offset(p.x + w * .17f, p.y) }
                // Sideways, the two fingertips are one above the other.
                GestureKind.TwoLeft, GestureKind.TwoRight -> { p -> Offset(p.x, p.y + w * .2f) }
                GestureKind.PinchIn, GestureKind.PinchOut -> { p -> Offset(w - p.x, h - p.y) }
                else -> { p -> p }
            }
            val pair = kind == GestureKind.TwoUp || kind == GestureKind.TwoDown || kind == GestureKind.TwoLeft || kind == GestureKind.TwoRight || kind == GestureKind.PinchIn || kind == GestureKind.PinchOut
            val shift = when (kind) {
                GestureKind.TwoUp, GestureKind.TwoDown -> Offset(-w * .085f, 0f)
                GestureKind.TwoLeft, GestureKind.TwoRight -> Offset(0f, -w * .1f)
                else -> Offset.Zero
            }
            if (kind == GestureKind.DoubleTap) {
                // Two taps, each a ring that spreads and fades.
                for (tap in 0..1) {
                    val start = .1f + tap * .2f
                    val p = ((now - start) / .3f).coerceIn(0f, 1f)
                    if (p > 0f && p < 1f || still) {
                        val q = if (still) .5f else p
                        drawCircle(finger.copy(alpha = (1f - q) * .6f), w * (.08f + q * .2f), from, style = Stroke(2.dp.toPx()))
                    }
                    val down = now in start..(start + .08f)
                    if (down || still) drawCircle(finger, w * .08f, from)
                }
            } else {
                val visible = if (still) 1f else ((now - .05f) / .08f).coerceIn(0f, 1f) * (1f - ((now - .66f) / .1f).coerceIn(0f, 1f))
                // One fingertip from [a] to [b]; a two-finger gesture draws two.
                fun fingertip(a: Offset, b: Offset) {
                    val at = a + (b - a) * move
                    if (visible > 0f) {
                        // The trail: from where the finger set down to where it is, fading toward its start.
                        val tail = a + (b - a) * (move * .35f).coerceAtLeast(0f)
                        drawLine(
                            androidx.compose.ui.graphics.Brush.linearGradient(listOf(finger.copy(alpha = 0f), finger.copy(alpha = .55f * visible)), tail, at),
                            tail, at, w * .1f, StrokeCap.Round,
                        )
                        drawCircle(finger.copy(alpha = visible), w * .085f, at)
                        drawCircle(Color.White.copy(alpha = .5f * visible), w * .035f, at)
                    }
                    if (still) {
                        // An arrowhead at the end, for the still version.
                        val dirV = (b - a) / (b - a).getDistance().coerceAtLeast(1f)
                        val n = Offset(-dirV.y, dirV.x)
                        val tip = b + dirV * w * .1f
                        drawLine(finger, tip, tip - dirV * w * .12f + n * w * .08f, 2.dp.toPx(), StrokeCap.Round)
                        drawLine(finger, tip, tip - dirV * w * .12f - n * w * .08f, 2.dp.toPx(), StrokeCap.Round)
                    }
                }
                fingertip(from + shift, to + shift)
                if (pair) fingertip(second(from) + shift, second(to) + shift)
            }
        }
        // What it does, popping up once the gesture is made.
        val iconDp = (maxWidth.value * .34f).toInt().coerceAtLeast(12)
        if (action != Gesture.None) Box(
            Modifier.size(maxWidth * .44f).graphicsLayer {
                val now = t?.value ?: 1f
                val p = if (t == null) 1f else ((now - .62f) / .12f).coerceIn(0f, 1f) * (1f - ((now - .92f) / .08f).coerceIn(0f, 1f))
                alpha = p
                val k = .6f + .4f * FastOutSlowInEasing.transform(p)
                scaleX = k; scaleY = k
            }.clip(CircleShape).background(scheme.primaryContainer),
            Alignment.Center,
        ) {
            // An app shows its own icon, not a generic symbol.
            if (app != null && s != null) AppIcon(app, s, iconDp, rememberIconColors(scheme.onPrimaryContainer, s))
            else Icon(action.icon, null, Modifier.fillMaxSize(.56f), tint = scheme.onPrimaryContainer)
        }
    }
}
