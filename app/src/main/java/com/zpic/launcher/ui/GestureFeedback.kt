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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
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
}

val Gesture.icon: ImageVector get() = when (this) {
    Gesture.None -> Icons.Outlined.Block
    Gesture.Notifications -> Icons.Outlined.Notifications
    Gesture.Drawer -> Icons.Outlined.Apps
    Gesture.Search -> Icons.Outlined.Search
    Gesture.Lock -> Icons.Outlined.Lock
    Gesture.Settings -> Icons.Outlined.Tune
    Gesture.App -> Icons.AutoMirrored.Outlined.OpenInNew
}

/**
 * A swipe on home as it happens: which one it is, how far it has gone, and whether letting go now will run it.
 * Only the travel changes on every frame, and it's read in layer blocks alone, so following the finger redraws
 * home without recomposing anything.
 */
@Stable
class SwipeFeedback {
    /** The distance a swipe must travel to count, px. */
    var fire = 1f
    private val travel = mutableFloatStateOf(0f)
    /** 1 right, -1 left, 2 down, 0 none. */
    var dir by mutableIntStateOf(0)
        private set
    var binding by mutableStateOf<GestureBinding?>(null)
        private set
    /** Far enough that letting go runs it. */
    var armed by mutableStateOf(false)
        private set
    private var settling: Job? = null
    /** Where the swipe started, px: the drop is pulled from the edge level with the finger. */
    var origin = Offset.Zero
        private set

    fun start(at: Offset = Offset.Zero) {
        settling?.cancel()
        travel.floatValue = 0f
        origin = at
    }

    fun track(b: GestureBinding?, direction: Int, amount: Float, fire: Float, haptics: Haptics?) {
        if (b != binding) binding = b
        if (direction != dir) dir = direction
        travel.floatValue = if (b == null) 0f else amount
        val now = b != null && abs(amount) >= fire
        // A tick the moment it would fire, so the finger knows without looking.
        if (now != armed) { armed = now; if (now) haptics?.tick() }
    }

    /** Springs back to rest. */
    fun release(scope: CoroutineScope, motion: ZpicMotion, fired: Boolean = true) {
        val from = travel.floatValue
        settling?.cancel()
        settling = scope.launch {
            if (!fired) armed = false
            animate(from, 0f, animationSpec = motion.settle()) { v, _ -> travel.floatValue = v }
            armed = false; binding = null; dir = 0
        }
    }

    /** How far along the swipe is, 0 to 1 at the point it fires (and a little past). Read in layer blocks. */
    val progress: Float get() = (abs(travel.floatValue) / fire.coerceAtLeast(1f)).coerceIn(0f, 1.4f)

    /** Gives a little and then resists, never passing [limit]. */
    private fun rubber(v: Float, limit: Float): Float = v.sign * limit * (1f - 1f / (abs(v) / limit * .6f + 1f))

    /** How far home moves sideways with the finger, px. Read in layer blocks. */
    fun pullX(follows: Boolean = true): Float = if (follows && (dir == 1 || dir == -1)) rubber(travel.floatValue, fire * .5f) else 0f
    fun pullY(follows: Boolean = true): Float = if (follows && dir == 2) rubber(travel.floatValue, fire * .5f) else 0f
}

/**
 * While swiping on home, a pill slides in from the edge the swipe pulls away from and says what letting go will do.
 * It fills with the theme's colour the moment the swipe is far enough.
 */
@Composable
fun GestureHint(swipe: SwipeFeedback, apps: List<AppEntry>, s: Settings) {
    // The fluid hint stays composed: its water must be free to settle after the swipe ends. Still, it draws nothing.
    if (LocalMotion.current.fluid) { EdgeWaveHint(swipe, apps, s); return }
    val b = swipe.binding ?: return
    val dir = swipe.dir
    if (dir == 0) return
    val scheme = MaterialTheme.colorScheme
    val armed = swipe.armed
    val bg by animateColorAsState(if (armed) scheme.primary else scheme.surfaceContainerHighest, LocalMotion.current.effects(), label = "hint")
    val fg by animateColorAsState(if (armed) scheme.onPrimary else scheme.onSurface, LocalMotion.current.effects(), label = "hintInk")
    val name = b.action.title(apps.firstOrNull { it.key == b.app }?.label(s))
    Box(Modifier.fillMaxSize().statusBarsPadding().padding(16.dp), when (dir) { 1 -> Alignment.CenterStart; -1 -> Alignment.CenterEnd; else -> Alignment.TopCenter }) {
        Row(
            Modifier.graphicsLayer {
                val p = swipe.progress
                val shown = FastOutSlowInEasing.transform((p / .5f).coerceIn(0f, 1f))
                alpha = shown
                val k = .82f + .18f * p.coerceAtMost(1f) + (if (p > 1f) (p - 1f) * .15f else 0f)
                scaleX = k; scaleY = k
                val slide = (1f - shown) * 24.dp.toPx()
                when (dir) { 1 -> translationX = -slide; -1 -> translationX = slide; else -> translationY = -slide }
            }.clip(CircleShape).background(bg).padding(start = 6.dp, end = 16.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(32.dp).clip(CircleShape).background(fg.copy(alpha = .12f)), Alignment.Center) {
                Icon(b.action.icon, null, Modifier.size(18.dp), tint = fg)
            }
            Spacer(Modifier.width(10.dp))
            Text(name, color = fg, fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 1)
        }
    }
}

/** The gestures home has, for their little demonstrations. */
enum class GestureKind { SwipeUp, SwipeDown, SwipeLeft, SwipeRight, DoubleTap }

/**
 * A small phone that shows the gesture being made, over and over: a fingertip travels across its screen and leaves a
 * fading trail, then what the gesture does pops up in the middle. It makes clear which way "swipe left" goes, which a
 * word alone didn't. Still, with an arrow, when motion is reduced.
 */
@Composable
fun GestureDemo(kind: GestureKind, action: Gesture, modifier: Modifier = Modifier) {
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
                val at = from + (to - from) * move
                val visible = if (still) 1f else ((now - .05f) / .08f).coerceIn(0f, 1f) * (1f - ((now - .66f) / .1f).coerceIn(0f, 1f))
                if (visible > 0f) {
                    // The trail: from where the finger set down to where it is, fading toward its start.
                    val tail = from + (to - from) * (move * .35f).coerceAtLeast(0f)
                    drawLine(
                        androidx.compose.ui.graphics.Brush.linearGradient(listOf(finger.copy(alpha = 0f), finger.copy(alpha = .55f * visible)), tail, at),
                        tail, at, w * .1f, StrokeCap.Round,
                    )
                    drawCircle(finger.copy(alpha = visible), w * .085f, at)
                    drawCircle(Color.White.copy(alpha = .5f * visible), w * .035f, at)
                }
                if (still) {
                    // An arrowhead at the end, for the still version.
                    val dirV = (to - from) / (to - from).getDistance().coerceAtLeast(1f)
                    val n = Offset(-dirV.y, dirV.x)
                    val tip = to + dirV * w * .1f
                    drawLine(finger, tip, tip - dirV * w * .12f + n * w * .08f, 2.dp.toPx(), StrokeCap.Round)
                    drawLine(finger, tip, tip - dirV * w * .12f - n * w * .08f, 2.dp.toPx(), StrokeCap.Round)
                }
            }
        }
        // What it does, popping up once the gesture is made.
        if (action != Gesture.None) Box(
            Modifier.size(maxWidth * .44f).graphicsLayer {
                val now = t?.value ?: 1f
                val p = if (t == null) 1f else ((now - .62f) / .12f).coerceIn(0f, 1f) * (1f - ((now - .92f) / .08f).coerceIn(0f, 1f))
                alpha = p
                val k = .6f + .4f * FastOutSlowInEasing.transform(p)
                scaleX = k; scaleY = k
            }.clip(CircleShape).background(scheme.primaryContainer),
            Alignment.Center,
        ) { Icon(action.icon, null, Modifier.fillMaxSize(.56f), tint = scheme.onPrimaryContainer) }
    }
}

/**
 * The fluid hint: the screen's edge is a water surface. The finger draws a swell of it out from the edge, level with
 * where the swipe started, that grows and widens as the swipe goes on; the moment the swipe would fire it fills with
 * the theme's colour and the action's icon rises in its crest. Let go and the swell falls back, sending small waves
 * along the edge that spread and settle. One surface throughout: nothing separates. Simulated (see [WaveSurface]),
 * and asleep, drawing nothing, while the edge is still.
 */
@Composable
private fun EdgeWaveHint(swipe: SwipeFeedback, apps: List<AppEntry>, s: Settings) {
    val scheme = MaterialTheme.colorScheme
    val motion = LocalMotion.current
    val density = androidx.compose.ui.platform.LocalDensity.current
    // Stiff enough to follow the finger closely, loose enough to ripple when let go.
    val wave = rememberWaveSurface(n = 44, tension = .3f, spring = .07f, damping = .925f)
    // The last swipe's side and action, kept while its swell settles after the swipe has ended.
    val last = remember { arrayOf<Any?>(0, null) }
    if (swipe.dir != 0) last[0] = swipe.dir
    swipe.binding?.let { last[1] = it }
    val dir = last[0] as Int
    val b = last[1] as GestureBinding?
    val armed = swipe.armed
    val goo by animateColorAsState(if (armed) scheme.primary else scheme.primaryContainer, motion.effects(), label = "goo")
    val ink by animateColorAsState(if (armed) scheme.onPrimary else scheme.onPrimaryContainer, motion.effects(), label = "gooInk")
    val icon = androidx.compose.ui.graphics.vector.rememberVectorPainter(b?.action?.icon ?: Icons.Outlined.Block)
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val w = constraints.maxWidth.toFloat(); val hgt = constraints.maxHeight.toFloat()
        val length = if (dir == 2) w else hgt
        // The finger's pull becomes the swell's target: a bell around where the swipe started, taller and wider as it goes.
        LaunchedEffect(wave, dir) {
            androidx.compose.runtime.snapshotFlow { swipe.progress to swipe.armed }.collect { (p, on) ->
                val reach = with(density) { (64.dp.toPx() * FastOutSlowInEasing.transform(p.coerceAtMost(1f)) + (if (on) 14.dp.toPx() else 0f) + (p - 1f).coerceAtLeast(0f) * 30.dp.toPx()) }
                val at = (if (dir == 2) swipe.origin.x else swipe.origin.y) / length.coerceAtLeast(1f)
                val sigma = .07f + .05f * p.coerceAtMost(1.2f)
                wave.aim { i -> val d = (i / (wave.n - 1f) - at) / sigma; if (p <= .001f) 0f else reach * kotlin.math.exp(-d * d) }
            }
        }
        val path = remember { Path() }
        Canvas(Modifier.fillMaxSize()) {
            wave.frame.intValue
            if (dir == 0 || wave.h.max() < .5f) return@Canvas
            path.reset()
            val toPoint: (Float, Float) -> Offset = when (dir) {
                1 -> { a, out -> Offset(out, a) }
                -1 -> { a, out -> Offset(size.width - out, a) }
                else -> { a, out -> Offset(a, out) }
            }
            val start = toPoint(0f, 0f); path.moveTo(start.x, start.y)
            wave.outline(path, length, toPoint)
            val end = toPoint(length, 0f); path.lineTo(end.x, end.y); path.close()
            drawPath(path, goo)
            // The action's icon rides in the crest once there's room for it.
            var peak = 0
            for (i in 1 until wave.n) if (wave.h[i] > wave.h[peak]) peak = i
            val top = wave.h[peak]
            val k = 22.dp.toPx()
            val shown = ((top - 30.dp.toPx()) / 22.dp.toPx()).coerceIn(0f, 1f)
            if (shown > 0f && b != null) {
                val c = toPoint(peak * length / (wave.n - 1), top - k * .95f)
                translate(c.x - k / 2, c.y - k / 2) {
                    with(icon) { draw(Size(k, k), alpha = shown, colorFilter = androidx.compose.ui.graphics.ColorFilter.tint(ink)) }
                }
            }
        }
        // Its name, just beyond the crest, while letting go would run it.
        if (armed && b != null) {
            val name = b.action.title(apps.firstOrNull { it.key == b.app }?.label(s))
            Text(
                name,
                Modifier.align(if (dir == -1) Alignment.TopEnd else Alignment.TopStart).graphicsLayer {
                    wave.frame.intValue
                    var peak = 0
                    for (i in 1 until wave.n) if (wave.h[i] > wave.h[peak]) peak = i
                    val along = peak * length / (wave.n - 1); val out = wave.h[peak] + 10.dp.toPx()
                    when (dir) {
                        1 -> { translationX = out; translationY = along - size.height / 2 }
                        -1 -> { translationX = -out; translationY = along - size.height / 2 }
                        else -> { translationX = (along - size.width / 2).coerceIn(0f, w - size.width); translationY = out }
                    }
                }.clip(CircleShape).background(scheme.inverseSurface).padding(horizontal = 12.dp, vertical = 6.dp),
                color = scheme.inverseOnSurface, fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 1,
            )
        }
    }
}

/** A tap's ripple, as on water: where it landed and how far it has spread. */
@Stable
class TapRipple {
    var at by mutableStateOf(Offset.Zero)
        private set
    val spread = androidx.compose.animation.core.Animatable(1f)
    private var job: Job? = null
    fun play(scope: CoroutineScope, where: Offset) {
        at = where
        job?.cancel()
        job = scope.launch { spread.snapTo(0f); spread.animateTo(1f, tween(720, easing = androidx.compose.animation.core.LinearOutSlowInEasing)) }
    }
}

/**
 * Two rings spreading from a double-tap, the second a beat behind the first, with a drop at the centre that sinks
 * away: what the tap did is felt where the finger was.
 */
@Composable
fun TapRippleLayer(ripple: TapRipple, color: Color) {
    Canvas(Modifier.fillMaxSize()) {
        val t = ripple.spread.value
        if (t >= 1f) return@Canvas
        val max = 90.dp.toPx()
        for (ring in 0..1) {
            val p = ((t - ring * .18f) / (1f - ring * .18f)).coerceIn(0f, 1f)
            if (p <= 0f) continue
            drawCircle(color.copy(alpha = (1f - p) * .55f), max * FastOutSlowInEasing.transform(p) * (1f - ring * .25f), ripple.at, style = Stroke((1f - p) * 3.dp.toPx() + .5f))
        }
        val drop = (1f - t / .4f).coerceIn(0f, 1f)
        if (drop > 0f) drawCircle(color.copy(alpha = drop * .5f), 10.dp.toPx() * (1f - drop * .3f), ripple.at)
    }
}
