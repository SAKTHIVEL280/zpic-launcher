package com.zpic.launcher.ui

import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlin.math.abs
import kotlin.math.exp

/*
 * Zpic's fluid mechanics: a liquid surface simulated as a row of columns, each with a height and a speed, coupled to
 * its neighbours the way water is. A disturbance travels outwards as a wave, reflects off the ends, spreads and
 * settles; the whole surface leans toward a target shape (level, tilted by gravity, or pulled by a finger). It's the
 * height-field model used for water in games, small enough to run in a fraction of a millisecond, and it sleeps,
 * drawing nothing, the moment the liquid is still.
 */

/**
 * One liquid surface of [n] columns. [tension] is how strongly neighbours pull each other level (how fast waves
 * travel), [spring] how strongly each column is drawn to its target, [damping] how much motion survives a step.
 */
@Stable
class WaveSurface(
    val n: Int = 32,
    var tension: Float = .22f,
    var spring: Float = .02f,
    var damping: Float = .975f,
    /**
     * Motion below this, per column, counts as still, in the surface's own unit: a fraction of a pixel for one measured
     * in px, far less for one measured as a share of a card's height. Too coarse, and it stopped short and snapped.
     */
    private val still: Float = .05f,
) {
    /** Heights, in whatever unit the owner draws in (px, or a share of the height). */
    val h = FloatArray(n)
    private val v = FloatArray(n)
    /** Where each column wants to be. */
    val target = FloatArray(n)
    /** Changes on every step, so a draw block that reads it redraws with the liquid. */
    val frame = mutableIntStateOf(0)
    private val wake = MutableStateFlow(0)
    /** How much is still moving: speed and acceleration, per column. */
    var energy = 0f
        private set

    /** Sets every column's target and wakes the liquid. */
    inline fun aim(f: (Int) -> Float) { for (i in 0 until n) target[i] = f(i); poke() }

    /** Pushes the column nearest [at] (0 to 1 along the surface), spreading to its neighbours, and wakes the liquid. */
    fun splash(at: Float, speed: Float, width: Float = 2.5f) {
        val c = at.coerceIn(0f, 1f) * (n - 1)
        for (i in 0 until n) { val d = (i - c) / width; v[i] += speed * exp(-d * d) }
        poke()
    }

    /** Pushes every column by [speed] times [shape] of its place along the surface (0 to 1): a slosh. */
    inline fun slosh(speed: Float, shape: (Float) -> Float) { for (i in 0 until n) push(i, speed * shape(i / (n - 1f))); poke() }

    fun push(i: Int, dv: Float) { v[i] += dv }
    /** Puts the surface straight at its target, still. */
    fun settleNow() { for (i in 0 until n) { h[i] = target[i]; v[i] = 0f }; energy = 0f; frame.intValue++ }
    fun poke() { wake.value++ }

    /** One step of the simulation. True while the liquid is still moving. */
    fun step(substeps: Int = 2): Boolean {
        var e = 0f
        repeat(substeps) { pass ->
            for (i in 0 until n) {
                val left = h[if (i == 0) 0 else i - 1]; val right = h[if (i == n - 1) n - 1 else i + 1]
                val a = tension * (left + right - 2f * h[i]) + spring * (target[i] - h[i])
                v[i] = (v[i] + a) * damping
                if (pass == substeps - 1) e += abs(v[i]) + abs(a) * 4f
            }
            for (i in 0 until n) h[i] += v[i]
        }
        // Still means not moving and not about to: speed and acceleration both gone. Distance from the target can't
        // be the test, since tension keeps a tilted surface a little flatter than its target for good, and the
        // liquid never slept while the phone was held tilted.
        energy = e / n
        frame.intValue++
        return energy > still
    }

    /** Runs the liquid on the display's frames while it moves, and sleeps, using no frames, while it's still. */
    suspend fun run() {
        while (true) {
            var moving = true
            while (moving) withFrameNanos { moving = step() }
            // Stop the last hair of motion where the liquid is, then wait to be poked.
            for (i in 0 until n) v[i] = 0f
            frame.intValue++
            val seen = wake.value
            wake.first { it != seen }
        }
    }

    /**
     * The surface as a smooth path along an edge of [length]: column i is at [along] i of the way, [h] i away from the
     * edge. [toPoint] turns (along, out) into the drawing's coordinates. Curves pass through the midpoints between
     * columns, so the outline is smooth whatever the column count.
     */
    inline fun outline(path: Path, length: Float, toPoint: (Float, Float) -> Offset) {
        val step = length / (n - 1)
        var p = toPoint(0f, h[0]); path.lineTo(p.x, p.y)
        for (i in 0 until n - 1) {
            val c = toPoint(i * step, h[i]); val m = toPoint((i + .5f) * step, (h[i] + h[i + 1]) / 2f)
            path.quadraticTo(c.x, c.y, m.x, m.y)
        }
        p = toPoint(length, h[n - 1]); path.lineTo(p.x, p.y)
    }

}

/** [still] as in [WaveSurface]: pass a small one for a surface measured in shares of a height. */
@Composable
fun rememberWaveSurface(n: Int = 32, tension: Float = .22f, spring: Float = .02f, damping: Float = .975f, still: Float = .05f): WaveSurface {
    val s = remember(n) { WaveSurface(n, tension, spring, damping, still) }
    LaunchedEffect(s) { s.run() }
    return s
}

// ---------------------------------------------------------------- Gravity

/**
 * Which way is down, as the phone is held: the sideways lean, -1 (left side down) to 1, smoothed. Only measured
 * while something on home holds liquid and home is on screen; null otherwise.
 */
internal val LocalTilt = staticCompositionLocalOf<State<Float>?> { null }

/** Listens to the accelerometer while [on], at the rate the UI needs, and provides [LocalTilt]. */
@Composable
fun TiltProvider(on: Boolean, content: @Composable () -> Unit) {
    val context = LocalContext.current
    val tilt = remember { mutableFloatStateOf(0f) }
    DisposableEffect(on) {
        val sm = context.getSystemService(SensorManager::class.java)
        val sensor = sm?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val listener = object : SensorEventListener {
            override fun onSensorChanged(e: SensorEvent) {
                // x is positive when the phone's left side is up; a low-pass keeps hand tremor out of the liquid.
                val raw = (-e.values[0] / SensorManager.GRAVITY_EARTH).coerceIn(-1f, 1f)
                val next = tilt.floatValue + (raw - tilt.floatValue) * .18f
                if (abs(next - tilt.floatValue) > .002f) tilt.floatValue = next
            }
            override fun onAccuracyChanged(s: Sensor?, a: Int) {}
        }
        if (on && sensor != null) sm.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI)
        onDispose { runCatching { sm?.unregisterListener(listener) } }
    }
    androidx.compose.runtime.CompositionLocalProvider(LocalTilt provides if (on) tilt else null, content = content)
}

/**
 * How fast home's pages are moving sideways, in pages a second, for liquid to slosh with: a swipe between pages
 * throws the water in every widget the other way, as a glass carried and stopped would.
 */
internal val LocalPageFling = staticCompositionLocalOf<State<Float>?> { null }
