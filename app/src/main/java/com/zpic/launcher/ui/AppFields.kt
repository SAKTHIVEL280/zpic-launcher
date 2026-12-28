package com.zpic.launcher.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import kotlinx.coroutines.flow.drop
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zpic.launcher.data.AppEntry
import com.zpic.launcher.data.DrawerMode
import com.zpic.launcher.data.Settings
import com.zpic.launcher.data.label
import com.zpic.launcher.icons.IconColors
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/*
 * App pages that move: apps on two rings you spin (Orbit), an endless field you pan (Cloud), a sphere you roll (Globe)
 * and a band that flows past (Current). The shapes are plain arithmetic below, in dp, so they're tested without a
 * phone; the page reads them in its draw layers only, so moving never recomposes an icon.
 */

private const val TAU = (PI * 2).toFloat()

/** One app on the field: which one (its place in the A to Z list), its middle and size in dp, how visible it is. */
internal data class Spot(val index: Int, val x: Float, val y: Float, val d: Float, val alpha: Float)

/** Where the field is: how far it's turned (Orbit, Current), panned (Cloud) or rolled (Globe). */
internal data class FieldPose(val cursor: Float = 0f, val dx: Float = 0f, val dy: Float = 0f, val ax: Float = 0f, val ay: Float = 0f)

internal fun mod(x: Float, n: Float) = ((x % n) + n) % n
internal fun mod(x: Int, n: Int) = ((x % n) + n) % n
internal fun wrapAround(x: Float, n: Float) = mod(x + n / 2f, n) - n / 2f
internal fun smooth(x: Float): Float { val t = x.coerceIn(0f, 1f); return t * t * (3f - 2f * t) }

/** A field of [n] apps in a [w] by [h] dp space, its icons scaled by [unit]. Shapes that take work are made once here. */
internal class FieldShape(val mode: DrawerMode, val n: Int, val w: Float, val h: Float, val unit: Float, place: Int = 0) {
    val s = min(w, h)
    val cx = w / 2f
    /** The middle of the field: raised or lowered by [place] (-1 high, 1 low) into the room a tall screen leaves. */
    val cy = h / 2f + place.coerceIn(-1, 1) * max(0f, (h - s * .95f) / 2f) * .86f

    // Orbit: how many apps each ring holds. Fewer than a ring's worth sit on one ring; more spill onto a second inside it.
    val outer: Int
    val inner: Int
    init {
        if (mode == DrawerMode.Orbit) {
            val capacity = floor(s * 2.59f / (55f * unit)).toInt().coerceIn(11, 18)
            var i = if (n <= max(9, capacity - 3)) 0 else min(max(5, (n * .34f).roundToInt()), (capacity * .55f).roundToInt())
            var o = min(capacity, n - i)
            // An odd outer ring puts one app exactly at the bottom, the one in focus.
            if (i > 0 && o % 2 == 0) { if (o + i == n && i > 5) { o++; i-- } else o-- }
            outer = o; inner = i
        } else { outer = 0; inner = 0 }
    }
    val outerR get() = s * .414f
    val innerR get() = s * .224f

    // Cloud: a lattice that wraps at every edge, spread so no two apps crowd each other.
    private val compact = n <= 12
    private var tw = 0f
    private var th = 0f
    private var diam = 0f
    private val cloud: Array<FloatArray>
    init {
        if (mode == DrawerMode.Cloud && n > 0) {
            val space = (s * .18f * unit).coerceIn(46f, 89f)
            val ratio = max(1.2f, h / w)
            tw = max(w + space * 1.07f, sqrt(n / ratio) * space)
            th = max(h + space * 1.07f, tw * ratio)
            if (compact) { tw = s * (if (n <= 5) .82f else .94f); th = min(h * .91f, tw * (if (n <= 5) 1.06f else 1.21f)) }
            var best = 0f; var step = 1
            for (m in 1..ceil(sqrt(n * ratio) * 2.25f).toInt()) {
                var sep = Float.MAX_VALUE
                for (j in 1..ceil(n / 2f).toInt().coerceAtLeast(1)) sep = min(sep, hypot(wrapAround((m * j).toFloat(), n.toFloat()) * tw / n, j * th / n))
                if (sep > best) { step = m; best = sep }
            }
            diam = min(best * .86f, space * 1.24f)
            val jitter = if (compact) 0f else diam * .074f
            val half = if (n == 12) .5f else 0f
            cloud = Array(n) { k -> floatArrayOf(tw * (mod(k * step, n) + half) / n + jitter * sin(k * 2.21f), th * (k + half) / n + jitter * sin(k * 4.17f)) }
        } else cloud = emptyArray()
    }

    // Globe: apps spread evenly over a sphere.
    private val ball: Array<FloatArray> = if (mode == DrawerMode.Globe) {
        val golden = (PI * (3 - sqrt(5.0))).toFloat()
        Array(n) { i -> val y = 1f - 2f * (i + .5f) / n; val r = sqrt(1f - y * y); floatArrayOf(r * cos(golden * i), y, r * sin(golden * i)) }
    } else emptyArray()

    /** How many apps the Current shows at once. */
    val band = min(n, (10f / unit).roundToInt().coerceIn(7, 13))

    /** A point on the Current's wave at [t], -1 (top) to 1 (bottom). */
    fun current(t: Float): Offset {
        val phase = t * PI.toFloat() * 1.15f
        return Offset(cx + sin(phase) * s * .35f, cy + t * (if (t < 0) cy else h - cy) * .96f)
    }

    /** Every app shown at [pose], and which one is in focus (its index), or -1. */
    fun spots(pose: FieldPose): Pair<List<Spot>, Int> {
        if (n == 0 || w <= 0f || h <= 0f) return emptyList<Spot>() to -1
        val out = ArrayList<Spot>(48)
        var focus = mod(pose.cursor.roundToInt(), n)
        fun at(k: Int, x: Float, y: Float, size: Float, fade: Float = 1f) {
            if (fade < .025f || size < 2f) return
            out += Spot(mod(k, n), x, y, size * (.5f + .5f * fade), fade)
        }
        when (mode) {
            DrawerMode.Orbit -> {
                val step = pose.cursor.roundToInt()
                val delta = pose.cursor - step
                val first = step - outer / 2
                fun ring(m: Int, inside: Boolean, start: Int) {
                    val r = if (inside) innerR else outerR
                    // How far apart neighbours on the ring are; a lone app has no neighbour to keep clear of.
                    val chord = if (m == 1) Float.MAX_VALUE else 2 * r * sin(PI.toFloat() / m)
                    val size = if (inner > 0) minOf(s * (if (inside) .146f else .137f) * unit, chord * .89f, s * (if (inside) .171f else .146f))
                    else minOf(s * .144f * unit, s * .162f, chord * .88f)
                    val middle = if (inner > 0) (m - 1) / 2f else floor(m / 2f)
                    for (k in 0 until m) {
                        val a = (k - middle - delta) * TAU / m
                        // At the top of a ring, apps hand over to the next ones: one fades out as the next fades in.
                        val seam = inner > 0 && k == (if (delta > 0) 0 else m - 1)
                        val fade = if (seam) 1f - smooth((abs(delta) - .08f) / .42f) else 1f
                        at(start + k, cx - sin(a) * r, cy + cos(a) * r, size, fade.coerceAtLeast(0f))
                    }
                }
                ring(outer, false, first)
                if (inner > 0) ring(inner, true, first + outer)
            }
            DrawerMode.Cloud -> {
                var best = Float.MAX_VALUE
                val baseY = if (compact) cy.coerceIn(th / 2f, max(th / 2f, h - th / 2f)) else h / 2f
                cloud.forEachIndexed { i, (a, b) ->
                    val x = wrapAround(a + pose.dx, tw); val y = wrapAround(b + pose.dy, th)
                    val X = cx + x; val Y = baseY + y
                    val d = hypot(X - cx, Y - cy)
                    val f = exp(-(d * d) / (s * s * .125f))
                    if (d < best) { best = d; focus = i }
                    val fade = if (compact) smooth(min(tw / 2 - abs(x), th / 2 - abs(y)) / (s * .077f)) else smooth((minOf(X, w - X, Y, h - Y) + diam * .3f) / diam)
                    at(i, X, Y, diam * (.84f + .47f * f), fade)
                }
            }
            DrawerMode.Globe -> {
                val radius = s * .421f
                val u = sin(pose.ax); val v = cos(pose.ax); val a = sin(pose.ay); val b = cos(pose.ay)
                val edge = if (n < 12) 1.94f else if (n < 26) 1.55f else 1.23f
                var best = Float.MAX_VALUE
                ball.forEachIndexed { i, (x, y, z) ->
                    val X = x * v + z * u; val Z = z * v - x * u
                    val Y = y * b - Z * a; val D = Z * b + y * a
                    val theta = acos(D.coerceIn(-1f, 1f))
                    if (theta > edge) return@forEachIndexed
                    if (-D < best) { best = -D; focus = i }
                    val zoom = if (theta < .001f) 1f / edge else theta / (edge * sin(theta))
                    val d = min(s * .203f, 3.05f * radius / sqrt(n.toFloat())) * (.76f + .36f * D) * unit
                    at(i, cx + X * radius * zoom, cy + Y * radius * zoom, d, smooth((edge - theta) / .22f))
                }
            }
            else -> {
                val m = band
                val first = ceil(pose.cursor - m / 2f).toInt()
                for (k in first until first + m) {
                    val t = (k - pose.cursor) * 2f / m
                    val p = current(t)
                    at(k, p.x, p.y, s * (.116f + .109f * exp(-9f * t * t)) * unit, smooth((1f - abs(t)) * m * .68f))
                }
            }
        }
        // Nothing overlaps and nothing is cut by the edges: crowded apps shrink until there's a little air between them.
        val d = FloatArray(out.size) { i -> out[i].d }
        for (i in out.indices) {
            val p = out[i]
            if (!(mode == DrawerMode.Cloud && n > 12)) d[i] = min(d[i], max(0f, minOf(p.x, w - p.x, p.y, h - p.y) * 2f - 5f))
            for (j in 0 until i) {
                val o = out[j]
                val gap = 4f
                val dist = hypot(p.x - o.x, p.y - o.y)
                val limit = (d[i] + d[j]) * .5f + gap
                if (dist >= limit) continue
                val q = min(1f, max(0f, 2f * (dist - gap)) / (d[i] + d[j]).coerceAtLeast(1f))
                d[i] *= q; d[j] *= q
            }
        }
        return out.mapIndexedNotNull { i, p -> if (d[i] < 4f) null else p.copy(d = d[i]) } to focus
    }

    /** Moves [pose] by a drag of [u], [v] (dp, or turns for Orbit and Current). */
    fun shift(pose: FieldPose, u: Float, v: Float): FieldPose = when (mode) {
        DrawerMode.Cloud -> pose.copy(dx = wrapAround(pose.dx + u, tw), dy = wrapAround(pose.dy + v, th))
        DrawerMode.Globe -> pose.copy(ax = wrapAround(pose.ax + u, TAU), ay = wrapAround(pose.ay + v, TAU))
        else -> pose.copy(cursor = mod(pose.cursor + u, n.toFloat()))
    }

    /** Orbit and Current rest with an app exactly in place; Cloud and Globe rest wherever they stop. */
    val snaps get() = mode == DrawerMode.Orbit || mode == DrawerMode.Current
}

/** The first app under each letter, in list order, for Orbit's A to Z dial. */
internal fun letterStops(labels: List<String>): List<Pair<Char, Int>> {
    val seen = LinkedHashMap<Char, Int>()
    labels.forEachIndexed { i, l -> val c = l.trim().firstOrNull()?.uppercaseChar()?.let { if (it.isLetter()) it else '#' } ?: '#'; if (c !in seen) seen[c] = i }
    return seen.map { it.key to it.value }
}

/** The app pages as a moving field of apps: see [FieldShape]. */
@Composable
internal fun AppField(
    mode: DrawerMode, apps: List<AppEntry>, settings: Settings, dots: Set<String>, colors: IconColors,
    onLaunch: Launch, onMenu: (AppEntry) -> Unit,
    /** A pull down from the top edge moves the sheet instead (px, down positive), and its release with its speed (px/s). */
    onPull: (Float) -> Unit = {}, onPullEnd: (Float) -> Unit = {},
) {
    val scheme = MaterialTheme.colorScheme
    val motion = LocalMotion.current
    val haptics = LocalHaptics.current
    if (apps.isEmpty()) {
        // Still loading, or every app hidden by a focus mode: say so, rather than show an empty space that does nothing.
        Box(Modifier.fillMaxSize(), Alignment.Center) { Text("No apps to show", color = scheme.onSurfaceVariant, fontSize = 14.sp) }
        return
    }
    val labels = remember(apps, settings.renamed) { apps.map { it.label(settings) } }
    val stops = remember(labels) { letterStops(labels) }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        // In steps, so the keyboard sliding up or the sheet being raised doesn't rebuild the field on every frame.
        val w = maxWidth.value; val h = (maxHeight.value / 24f).roundToInt() * 24f
        val unit = (settings.iconSize / 56f).coerceIn(.84f, 1.18f)
        val place = when (settings.fieldPlace) { com.zpic.launcher.data.FieldPlace.High -> -1; com.zpic.launcher.data.FieldPlace.Middle -> 0; com.zpic.launcher.data.FieldPlace.Low -> 1 }
        val shape = remember(mode, apps.size, w, h, unit, place) { FieldShape(mode, apps.size, w, h, unit, place) }
        var pose by remember(mode) { mutableStateOf(FieldPose()) }
        // Kept in place when the list changes under it (an app installed), but never past its end.
        LaunchedEffect(apps.size) { if (!pose.cursor.isFinite() || pose.cursor >= apps.size) pose = pose.copy(cursor = 0f) }
        val frame by remember(shape) { derivedStateOf { shape.spots(pose) } }
        // Which apps are on the field: icons are composed only as they come on, and moving them is all in their layers.
        // Each app's spot by its index, once per frame: every icon used to search the whole list for its own spot.
        val spotOf by remember(shape) { derivedStateOf { HashMap<Int, Spot>().also { m -> frame.first.forEach { m.putIfAbsent(it.index, it) } } } }
        val shown by remember(shape) { derivedStateOf(androidx.compose.runtime.structuralEqualityPolicy()) { frame.first.map { it.index }.distinct() } }
        val focus by remember(shape) { derivedStateOf(androidx.compose.runtime.structuralEqualityPolicy()) { frame.second } }
        val scope = rememberCoroutineScope()
        var glide by remember { mutableStateOf<Job?>(null) }
        // Orbit's A to Z dial, while a finger drags out from the middle: the letter it points at, or -1.
        var dial by remember { mutableStateOf(false) }
        var pick by remember { mutableIntStateOf(-1) }
        val dialIn by animateFloatAsState(if (dial) 1f else 0f, motion.fastSpatial(), label = "dial")

        // A light tick as each app comes into focus, never more than one a frame or so; none as the page opens.
        val snaps = shape.snaps
        LaunchedEffect(mode) {
            var last = System.nanoTime()
            snapshotFlow { focus }.drop(1).collect { if (snaps) { val now = System.nanoTime(); if (now - last > 45_000_000L) haptics?.tick(); last = now } }
        }
        // Gestures keep running while the shape changes under them (the keyboard, the sheet's height): they read it live.
        val liveShape by androidx.compose.runtime.rememberUpdatedState(shape)

        fun snapTo(target: Float) {
            glide?.cancel()
            glide = scope.launch {
                val start = pose.cursor
                // The short way round the list.
                val gap = wrapAround(target - start, apps.size.toFloat())
                val a = Animatable(0f)
                a.animateTo(1f, motion.settle()) { pose = pose.copy(cursor = mod(start + gap * value, apps.size.toFloat())) }
            }
        }
        fun coast(vu: Float, vv: Float) {
            glide?.cancel()
            if (motion.reduced) { if (liveShape.snaps) snapTo(pose.cursor.roundToInt().toFloat()); return }
            glide = scope.launch {
                // Per millisecond, easing off as momentum does; Orbit and Current then settle on the nearest app.
                val limit = when (mode) { DrawerMode.Cloud -> 2f; DrawerMode.Globe -> .014f; else -> .056f }
                var u = vu.coerceIn(-limit, limit); var v = vv.coerceIn(-limit, limit)
                var then = withFrameNanos { it }
                while (hypot(u, v) >= limit * .009f) {
                    val now = withFrameNanos { it }
                    val dt = ((now - then) / 1e6f).coerceIn(1f, 35f); then = now
                    val decay = exp(-dt / 162f)
                    u *= decay; v *= decay
                    pose = liveShape.shift(pose, u * dt, v * dt)
                }
                if (liveShape.snaps) snapTo(pose.cursor.roundToInt().toFloat())
            }
        }

        val density = LocalDensity.current.density
        Box(
            Modifier.fillMaxSize()
                // A finger coming down stops the field where it is, as a hand on a spinning wheel would.
                .pointerInput(mode) {
                    awaitEachGesture { awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial); glide?.cancel() }
                }
                // For TalkBack, which can't spin a ring: step through the apps one by one, and open the one in focus.
                .semantics {
                    customActions = listOf(
                        androidx.compose.ui.semantics.CustomAccessibilityAction("Next app") { if (snaps) snapTo(pose.cursor.roundToInt() + 1f); true },
                        androidx.compose.ui.semantics.CustomAccessibilityAction("Previous app") { if (snaps) snapTo(pose.cursor.roundToInt() - 1f); true },
                        androidx.compose.ui.semantics.CustomAccessibilityAction("Open " + labels.getOrElse(focus) { "" }) { apps.getOrNull(focus)?.let { onLaunch(it, null) }; true },
                    )
                }
                .pointerInput(mode, stops) {
                    var tracker = VelocityTracker()
                    // Whether this drag is a pull down from the top edge, for the sheet; decided on its first move.
                    var pull: Boolean? = null
                    var startY = 0f
                    var angle = 0f
                    var ring = 1
                    var last = 0L
                    var vel = Offset.Zero
                    detectDragGestures(
                        onDragStart = { at ->
                            val shape = liveShape
                            tracker = VelocityTracker(); vel = Offset.Zero; last = System.nanoTime(); pull = null; startY = at.y
                            val x = at.x / density - shape.cx; val y = at.y / density - shape.cy
                            angle = atan2(y, x)
                            ring = if (shape.inner > 0 && hypot(x, y) < shape.s * .32f) shape.inner else shape.outer.coerceAtLeast(1)
                            dial = mode == DrawerMode.Orbit && hypot(x, y) < shape.s * .15f && stops.size > 1
                            pick = -1
                            if (dial) haptics?.tick()
                        },
                        onDragEnd = {
                            if (pull == true) { pull = null; onPullEnd(tracker.calculateVelocity().y) }
                            else if (dial) {
                                dial = false
                                if (pick >= 0) { haptics?.confirm(); snapTo(stops[pick].second.toFloat()) } else snapTo(pose.cursor.roundToInt().toFloat())
                            } else {
                                // Only momentum from the last moment of the drag: a finger that stopped, then let go, means stop.
                                val idle = (System.nanoTime() - last) / 1e6f > 80f
                                if (idle) coast(0f, 0f) else coast(vel.x, vel.y)
                            }
                        },
                        onDragCancel = { if (pull == true) onPullEnd(0f); pull = null; dial = false; if (liveShape.snaps) snapTo(pose.cursor.roundToInt().toFloat()) },
                    ) { change, amount ->
                        change.consume()
                        val shape = liveShape
                        tracker.addPosition(change.uptimeMillis, change.position)
                        // Started along the top edge and heading down: the sheet's, as a swipe down closes every app page.
                        if (pull == null) pull = !dial && startY < 56.dp.toPx() && amount.y > 0f && abs(amount.y) > abs(amount.x) * 1.2f
                        if (pull == true) { onPull(amount.y); return@detectDragGestures }
                        val now = System.nanoTime()
                        val dt = ((now - last) / 1e6f).coerceIn(5f, 64f); last = now
                        val x = change.position.x / density - shape.cx; val y = change.position.y / density - shape.cy
                        if (dial) {
                            val a = atan2(x, -y)
                            val next = if (hypot(x, y) < shape.s * .15f) -1 else mod((a * stops.size / TAU).roundToInt(), stops.size)
                            if (next != pick) { pick = next; if (next >= 0) haptics?.tick() }
                            return@detectDragGestures
                        }
                        val ddx = amount.x / density; val ddy = amount.y / density
                        var u = 0f; var v = 0f
                        when (mode) {
                            DrawerMode.Cloud -> { u = ddx; v = ddy }
                            DrawerMode.Globe -> { u = ddx / (shape.s * .39f); v = -ddy / (shape.s * .39f) }
                            DrawerMode.Current -> u = -ddy / (shape.s * .165f).coerceIn(42f, 78f)
                            else -> {
                                val a = atan2(y, x)
                                if (hypot(x, y) > shape.s * .09f) u = -atan2(sin(a - angle), cos(a - angle)) * ring / TAU
                                angle = a
                            }
                        }
                        pose = shape.shift(pose, u, v)
                        vel = Offset(vel.x * .34f + .66f * u / dt, vel.y * .34f + .66f * v / dt)
                    }
                },
        ) {
            // Orbit's rings, drawn faintly so the eye can follow where apps travel.
            if (mode == DrawerMode.Orbit || mode == DrawerMode.Globe) {
                val line = scheme.onSurface.copy(alpha = .08f)
                Box(Modifier.fillMaxSize().drawBehind {
                    val c = Offset(shape.cx * density, shape.cy * density)
                    val stroke = Stroke(1.dp.toPx())
                    if (mode == DrawerMode.Globe) drawCircle(line, shape.s * .421f * density, c, style = stroke)
                    else {
                        drawCircle(line, shape.outerR * density, c, style = stroke)
                        if (shape.inner > 0) drawCircle(line, shape.innerR * density, c, style = stroke)
                    }
                })
            }
            val base = 64.dp
            val basePx = base.value
            shown.forEach { index ->
                key(apps[index].key) {
                    val app = apps[index]
                    FieldIcon(
                        app, settings, colors, settings.dots && app.dotKey in dots, index == focus && mode != DrawerMode.Orbit,
                        Modifier.size(base).graphicsLayer {
                            val spot = spotOf[index]
                            if (spot == null) { alpha = 0f; return@graphicsLayer }
                            translationX = (spot.x - basePx / 2f) * density
                            translationY = (spot.y - basePx / 2f) * density
                            val k = spot.d / basePx
                            scaleX = k; scaleY = k
                            alpha = spot.alpha * (1f - dialIn * .82f)
                        }
                            // An app all but faded out (handing over at the top of a ring, at the field's edge) can't be
                            // opened by a tap meant for the one appearing in its place.
                            .pointerInput(index) {
                                awaitEachGesture {
                                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                                    if ((spotOf[index]?.alpha ?: 0f) < .3f) down.consume()
                                }
                            },
                        onLaunch, onMenu,
                    )
                }
            }
            // Orbit's middle: the app at the bottom of the ring, by name. Tap it to open; drag out of it for A to Z.
            if (mode == DrawerMode.Orbit && apps.isNotEmpty()) {
                val disc = (shape.s * (if (shape.inner > 0) .304f else .5f)).dp
                val app = apps.getOrNull(focus)
                Box(
                    Modifier.offset { IntOffset(((shape.cx - disc.value / 2) * density).roundToInt(), ((shape.cy - disc.value / 2) * density).roundToInt()) }
                        .size(disc).clip(CircleShape).background(scheme.surfaceContainerHigh.copy(alpha = .72f))
                        .graphicsLayer { alpha = 1f - dialIn }
                        .then(if (app != null) Modifier.semantics { contentDescription = "Open " + app.label(settings) }.combinedClickable(onLongClick = { onMenu(app) }) { onLaunch(app, null) } else Modifier),
                    Alignment.Center,
                ) {
                    // Capped, so large text still fits inside the circle instead of being cut by it.
                    CappedText(1.1f) { AnimatedContent(focus, transitionSpec = { fadeIn(tween(160)) togetherWith fadeOut(tween(120)) }, label = "focus") { f ->
                        Column(Modifier.padding(horizontal = 14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(labels.getOrElse(f) { "" }, color = scheme.onSurface, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = if (shape.inner > 0) 1 else 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center, lineHeight = 18.sp)
                            Text("${f + 1} / ${apps.size}", Modifier.padding(top = 2.dp), color = scheme.onSurfaceVariant, fontSize = 11.sp, letterSpacing = .4.sp)
                            // The A to Z dial, said where it starts: drag out from here.
                            if (stops.size > 1) Text("drag out · A–Z", Modifier.padding(top = 3.dp), color = scheme.primary.copy(alpha = .8f), fontSize = 10.sp, letterSpacing = .3.sp, maxLines = 1)
                        }
                    } }
                }
            }
            // A to Z: letters around the ring, the one pointed at lit, and its first app named in the middle.
            if (mode == DrawerMode.Orbit && dialIn > .01f) {
                val r = shape.outerR
                stops.forEachIndexed { i, (letter, _) ->
                    val a = i * TAU / stops.size
                    val lit = i == pick
                    val grow by animateFloatAsState(if (lit) 1.5f else 1f, motion.fastSpatial(), label = "letter")
                    Text(
                        letter.toString(),
                        Modifier.offset { IntOffset(((shape.cx + r * sin(a) - 12f) * density).roundToInt(), ((shape.cy - r * cos(a) - 12f) * density).roundToInt()) }
                            .size(24.dp).graphicsLayer { alpha = dialIn; scaleX = grow * (.9f + .1f * dialIn); scaleY = scaleX },
                        color = if (lit) scheme.primary else scheme.onSurfaceVariant, fontSize = 15.sp, fontWeight = if (lit) FontWeight.Bold else FontWeight.Medium, textAlign = TextAlign.Center,
                    )
                }
                Column(Modifier.offset { IntOffset(0, (shape.cy * density).roundToInt() - 24.dp.roundToPx()) }.size(w.dp, 48.dp).graphicsLayer { alpha = dialIn }, horizontalAlignment = Alignment.CenterHorizontally) {
                    if (pick < 0) {
                        Text("A–Z", color = scheme.onSurface, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                        Text("Drag to a letter", color = scheme.onSurfaceVariant, fontSize = 12.sp)
                    } else {
                        Text(stops[pick].first.toString(), color = scheme.primary, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                        Text(labels[stops[pick].second], color = scheme.onSurfaceVariant, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
            // The app in focus, by name, along the bottom; Orbit names it in its middle instead.
            if (mode != DrawerMode.Orbit && apps.isNotEmpty()) {
                Box(Modifier.align(Alignment.BottomCenter).padding(bottom = 8.dp, start = 24.dp, end = 24.dp)) {
                    AnimatedContent(focus, transitionSpec = { fadeIn(tween(160)) togetherWith fadeOut(tween(120)) }, label = "cue") { f ->
                        Text(
                            if (f in labels.indices) "${labels[f]}   ·   ${f + 1} / ${apps.size}" else "",
                            color = scheme.onSurfaceVariant, fontSize = 13.sp, letterSpacing = .2.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FieldIcon(
    app: AppEntry, settings: Settings, colors: IconColors, dot: Boolean, focused: Boolean, modifier: Modifier,
    onLaunch: Launch, onMenu: (AppEntry) -> Unit,
) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val coords = remember { arrayOfNulls<LayoutCoordinates>(1) }
    val lift by animateFloatAsState(if (focused) 1f else 0f, LocalMotion.current.effects(), label = "focus")
    val ring = MaterialTheme.colorScheme.primary
    Box(
        modifier.onPlaced { coords[0] = it }
            .combinedClickable(source, null, onLongClick = { onMenu(app) }) { onLaunch(app, coords[0]?.toRect()) },
        Alignment.Center,
    ) {
        // The app in focus wears a thin ring in the accent, so the eye finds it without anything jumping in size.
        if (lift > .01f) Box(Modifier.size(62.dp).drawBehind { drawCircle(ring.copy(alpha = .55f * lift), size.minDimension / 2f, style = Stroke(1.5.dp.toPx())) })
        AppIcon(app, settings, 52, colors, pressed = pressed, named = true)
        if (dot) Box(Modifier.align(Alignment.TopEnd).padding(6.dp).size(9.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary))
    }
}
