package com.zpic.launcher.ui

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.zpic.launcher.data.AppEntry
import com.zpic.launcher.data.Settings
import com.zpic.launcher.data.label
import com.zpic.launcher.icons.IconColors
import com.zpic.launcher.system.DotsService
import com.zpic.launcher.system.ShelfNote
import com.zpic.launcher.system.WaitingApp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.roundToInt

/*
 * The notification shelf as a stack of cards (Notifications > Shelf look > Card stack). On home, flick the stack up or
 * down to go through it; tap it and it opens into a fanned deck over home: flick through the cards or drag along the
 * right edge, tap a card to bring it forward, tap it again (or Open) to open it.
 */

/** One notification, with the app it's from. */
internal data class DeckNote(val app: AppEntry, val note: ShelfNote)

/** Every notification waiting, one card each, newest first unless the shelf is set to oldest first. */
internal fun deckNotes(shown: List<Pair<AppEntry, WaitingApp>>, newestFirst: Boolean): List<DeckNote> =
    shown.flatMap { (a, w) -> w.notes.map { DeckNote(a, it) } }.sortedBy { it.note.time }.let { if (newestFirst) it.reversed() else it }

/** How long ago, as briefly as a card has room for: now, 5m, 2h, 3d. */
internal fun shortAge(time: Long, now: Long = System.currentTimeMillis()): String {
    val m = ((now - time) / 60_000L).coerceAtLeast(0)
    return when { m < 1 -> "now"; m < 60 -> "${m}m"; m < 60 * 24 -> "${m / 60}h"; else -> "${m / (60 * 24)}d" }
}

/**
 * Opens a notification as tapping it in the panel would, through the launch gate like any other way in: a distracting
 * app, or one at its daily limit, gets its pause (and the open is counted).
 */
internal fun openNote(context: Context, s: Settings, n: DeckNote, onLaunch: Launch) {
    val day = com.zpic.launcher.data.LaunchGate.day()
    if (com.zpic.launcher.data.LaunchGate.decide(s, n.app.key, day) != com.zpic.launcher.data.Gate.Open || !DotsService.open(context, n.note)) onLaunch(n.app, null)
    else (context.applicationContext as com.zpic.launcher.ZpicApp).settings.update { com.zpic.launcher.data.LaunchGate.record(it, n.app.key, day, System.currentTimeMillis()) }
}

/** Tapping the stack goes up to the home screen, which opens the deck (at this notification) over everything. */
internal val LocalDeckOpen = staticCompositionLocalOf<(String) -> Unit> { {} }

/** Where the stack is, as a card position: 0 is the first card in front, 1.5 halfway from the second to the third. */
private fun nearest(pos: Float, n: Int) = pos.roundToInt().coerceIn(0, (n - 1).coerceAtLeast(0))

/** The card colours in the deck: the theme's own containers, softened so the cards read as one family. */
@Composable
private fun deckTones(): List<Pair<Color, Color>> {
    val c = MaterialTheme.colorScheme
    val base = c.surfaceContainerHigh
    return listOf(
        lerp(base, c.primaryContainer, .55f) to c.onPrimaryContainer,
        lerp(base, c.tertiaryContainer, .5f) to c.onTertiaryContainer,
        c.surfaceContainerHighest to c.onSurface,
        lerp(base, c.secondaryContainer, .6f) to c.onSecondaryContainer,
    )
}

/** The stack on home: the newest card in front, the next two tucked under its bottom edge. */
@Composable
internal fun NotificationStack(notes: List<DeckNote>, s: Settings, colors: IconColors, box: DpSize, fill: Color) {
    val scheme = MaterialTheme.colorScheme
    val editing = LocalHomeEditing.current
    val open = LocalDeckOpen.current
    val haptics = LocalHaptics.current
    val motion = LocalMotion.current
    val scope = rememberCoroutineScope()
    val n = notes.size
    val pos = remember { Animatable(0f) }
    // A notification cleared or arriving keeps the stack on a card that's there.
    LaunchedEffect(n) { if (pos.value > n - 1) pos.snapTo((n - 1).coerceAtLeast(0).toFloat()) }
    if (n == 0) {
        if (editing) Box(Modifier.fillMaxSize().clip(RoundedCornerShape(24.dp)).background(fill.copy(alpha = .6f)), Alignment.Center) {
            Text("Notifications show here as cards", color = scheme.onSurfaceVariant, fontSize = 12.sp)
        }
        return
    }
    val peek = 7.dp
    val cardH: Dp = (box.height - peek * 2).coerceAtLeast(56.dp)
    val density = LocalDensity.current
    val cardPx = with(density) { cardH.toPx() }
    val peekPx = with(density) { peek.toPx() }
    val deep = scheme.surfaceContainerLowest
    // The latest list, for a tap that lands after it has changed (one notification replaced by another).
    val latest by androidx.compose.runtime.rememberUpdatedState(notes)
    // Which cards are drawn changes only as the stack passes a whole card; where each sits is worked out in its layer,
    // so a flick moves the cards without rebuilding them.
    val base by remember { androidx.compose.runtime.derivedStateOf { floor(pos.value).toInt() } }
    Box(
        Modifier.fillMaxSize()
            // One card has nothing to flick through, so a swipe on it is home's (up for the app pages, say).
            .then(if (editing || n < 2) Modifier else Modifier.pointerInput(n) {
                val tracker = VelocityTracker()
                detectVerticalDragGestures(
                    onDragStart = { tracker.resetTracking() },
                    onDragEnd = {
                        val v = tracker.calculateVelocity().y
                        // A flick goes one card on; a slow drag settles on whichever card is nearer.
                        val from = pos.value
                        val target = when {
                            v < -600f -> floor(from) + 1f
                            v > 600f -> kotlin.math.ceil(from) - 1f
                            else -> from.roundToInt().toFloat()
                        }.coerceIn(0f, (n - 1).toFloat())
                        if (target.roundToInt() != from.roundToInt() || abs(target - from) > .3f) haptics?.tick()
                        scope.launch { pos.animateTo(target, motion.spatial(), initialVelocity = -v / cardPx) }
                    },
                    onDragCancel = { scope.launch { pos.animateTo(nearest(pos.value, n).toFloat(), motion.settle()) } },
                ) { change, dy ->
                    change.consume()
                    tracker.addPosition(change.uptimeMillis, change.position)
                    // Past either end it gives a little, then holds.
                    val raw = pos.value - dy / (cardPx * .8f)
                    val over = if (raw < 0f) raw else if (raw > n - 1) raw - (n - 1) else 0f
                    val next = if (over == 0f) raw else (raw - over) + over * .35f
                    scope.launch { pos.snapTo(next.coerceIn(-.4f, n - 1 + .4f)) }
                }
            })
            .pointerInput(editing) { if (!editing) detectTapGestures { val l = latest; if (l.isNotEmpty()) open(l[nearest(pos.value, l.size)].note.key) } },
    ) {
        val lo = (base - 1).coerceAtLeast(0)
        val hi = (base + 3).coerceAtMost(n - 1)
        // Back to front: the card leaving at the top is drawn last, over the one now in front.
        for (i in hi downTo lo) {
            val note = notes[i]
            key(note.note.key) {
                Box(
                    Modifier.fillMaxWidth().height(cardH)
                        .graphicsLayer {
                            val t = i - pos.value
                            val behind = t.coerceIn(0f, 2f)
                            val scale = if (t < 0) 1f + t * .04f else 1f - behind * .05f
                            // Cards behind sit lower, so their bottom edges show under the front card's.
                            translationY = if (t < 0) t * cardPx * .55f else behind * peekPx + cardPx * (1f - scale) / 2f
                            scaleX = scale; scaleY = scale
                            alpha = if (t < -1f || t > 2.9f) 0f else if (t < 0) (1f + t * 1.8f).coerceIn(0f, 1f) else (2.9f - t).coerceIn(0f, 1f)
                        }
                        .clip(RoundedCornerShape(24.dp))
                        // Cards further back are a shade deeper, so the stack reads as layers without any outline.
                        .drawBehind { drawRect(lerp(fill, deep, (i - pos.value).coerceIn(0f, 2f) * .3f)) }
                        .semantics { contentDescription = "${note.app.label(s)}, ${note.note.title}. ${i + 1} of $n" },
                ) {
                    StackFace(note, s, colors, i, n, cardH, Modifier.graphicsLayer { alpha = (1f - abs(i - pos.value) * 1.6f).coerceIn(0f, 1f) })
                }
            }
        }
    }
}

@Composable
private fun StackFace(n: DeckNote, s: Settings, colors: IconColors, i: Int, count: Int, height: Dp, modifier: Modifier) {
    val scheme = MaterialTheme.colorScheme
    val roomy = height >= 88.dp
    Row(modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = if (roomy) 14.dp else 10.dp), verticalAlignment = if (roomy) Alignment.Top else Alignment.CenterVertically) {
        AppIcon(n.app, s, if (roomy) 38 else 30, colors)
        Column(Modifier.weight(1f).padding(start = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(n.app.label(s) + "  ·  " + shortAge(n.note.time), Modifier.weight(1f), color = scheme.onSurfaceVariant, fontSize = 11.sp, letterSpacing = .2.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (count > 1) Text("${i + 1} / $count", color = scheme.onSurfaceVariant.copy(alpha = .8f), fontSize = 11.sp)
            }
            Text(n.note.title.ifBlank { n.app.label(s) }, color = scheme.onSurface, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (n.note.text.isNotBlank()) Text(n.note.text, color = scheme.onSurfaceVariant, fontSize = 13.sp, lineHeight = 17.sp, maxLines = if (height >= 112.dp) 2 else 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/**
 * The deck, opened over home: the cards fanned down the screen, the one in front read in full below them. Flick
 * through them or drag along the right edge; tap a card to bring it forward, then again to open it.
 */
@Composable
internal fun NotificationFan(notes: List<DeckNote>, startKey: String, s: Settings, colors: IconColors, onLaunch: Launch, onClose: () -> Unit) {
    val context = LocalContext.current
    val scheme = MaterialTheme.colorScheme
    val motion = LocalMotion.current
    val haptics = LocalHaptics.current
    val scope = rememberCoroutineScope()
    BackHandler(onBack = onClose)
    val n = notes.size
    val deck = remember { Animatable(notes.indexOfFirst { it.note.key == startKey }.coerceAtLeast(0).toFloat()) }
    // The card on its way out, and how far: it flies off before the notification is cleared.
    var leaving by remember { mutableStateOf<Set<String>>(emptySet()) }
    val fly = remember { Animatable(0f) }
    val appear = remember { Animatable(if (motion.reduced) 1f else 0f) }
    LaunchedEffect(Unit) { appear.animateTo(1f, tween(260, easing = FastOutSlowInEasing)) }
    // Cleared from elsewhere, or the last one gone: nothing left to show.
    LaunchedEffect(n) {
        if (n == 0) onClose()
        else if (deck.value > n - 1) deck.snapTo((n - 1).toFloat())
    }
    // Cleared: the cards that flew off are gone, and the next Dismiss works straight away.
    LaunchedEffect(notes) {
        val still = leaving.filterTo(HashSet()) { k -> notes.any { it.note.key == k } }
        if (still.size != leaving.size) { leaving = still; if (still.isEmpty()) fly.snapTo(0f) }
    }
    // One that comes back after all belongs to an app that won't let it go: it returns, and says why.
    LaunchedEffect(leaving) {
        if (leaving.isEmpty()) return@LaunchedEffect
        delay(900)
        if (leaving.isNotEmpty()) {
            android.widget.Toast.makeText(context, "This notification can't be dismissed here", android.widget.Toast.LENGTH_SHORT).show()
            leaving = emptySet(); fly.snapTo(0f)
        }
    }
    if (n == 0) return
    val front = nearest(deck.value, n)
    val tones = deckTones()

    fun go(i: Int) { scope.launch { deck.animateTo(i.coerceIn(0, n - 1).toFloat(), motion.spatial()) } }
    fun dismiss(all: Boolean) {
        if (leaving.isNotEmpty()) return
        val keys = if (all) notes.map { it.note.key }.toSet() else setOf(notes[front].note.key)
        haptics?.confirm()
        scope.launch {
            leaving = keys
            fly.snapTo(0f)
            if (!motion.reduced) fly.animateTo(1f, tween(if (all) 360 else 240, easing = androidx.compose.animation.core.CubicBezierEasing(.4f, 0f, .75f, .4f)))
            keys.forEach { DotsService.dismiss(it) }
            if (all) onClose()
        }
    }

    Box(
        Modifier.fillMaxSize().graphicsLayer { alpha = appear.value }.background(Color.Black.copy(alpha = .55f))
            // A tap around the cards puts the deck away; a swipe here is the deck's: it mustn't reach home and open the
            // app pages, or pull the shade, under it.
            .pointerInput(Unit) { detectTapGestures { onClose() } }
            .pointerInput(Unit) { detectDragGestures { change, _ -> change.consume() } }
            .statusBarsPadding().navigationBarsPadding(),
    ) {
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.fillMaxWidth().padding(start = 8.dp, end = 12.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClose) { Icon(Icons.Outlined.KeyboardArrowDown, "Back to home", tint = Color.White) }
                Text("Notifications", Modifier.weight(1f).padding(start = 4.dp), color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                if (n > 1) TextButton({ dismiss(true) }) { Text("Clear all", color = Color.White.copy(alpha = .86f)) }
            }
            // The fan.
            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
                val density = LocalDensity.current.density
                val w = maxWidth.value; val h = maxHeight.value
                val width = w * .744f
                val height = min(h * .3f, w * .42f)
                val step = min(h * .137f, w * .208f)
                val cy = h / 2f
                val railTravel = h * .86f - 33f
                var scrubbing by remember { mutableStateOf(false) }
                Box(
                    Modifier.fillMaxSize()
                        .graphicsLayer { scaleX = .965f + .035f * appear.value; scaleY = scaleX }
                        .pointerInput(n) {
                            awaitEachGesture { awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial); scope.launch { deck.stop() } }
                        }
                        .pointerInput(n) {
                            val tracker = VelocityTracker()
                            var rail = false
                            var grab = 16.5f
                            detectDragGestures(
                                onDragStart = { at ->
                                    tracker.resetTracking()
                                    rail = n > 1 && at.x / density > w * .89f
                                    scrubbing = rail
                                    if (rail) {
                                        val thumb = h * .07f + railTravel * deck.value / (n - 1)
                                        val y = at.y / density - thumb
                                        grab = if (y in 0f..33f) y else 16.5f
                                    }
                                },
                                onDragEnd = {
                                    scrubbing = false
                                    val v = -tracker.calculateVelocity().y / density / min(86f, h * .15f)
                                    val target = if (rail) deck.value.roundToInt() else (deck.value + v * .16f).roundToInt()
                                    if (target.coerceIn(0, n - 1) != front) haptics?.tick()
                                    scope.launch { deck.animateTo(target.coerceIn(0, n - 1).toFloat(), motion.spatial(), initialVelocity = if (rail) 0f else v) }
                                },
                                onDragCancel = { scrubbing = false; go(deck.value.roundToInt()) },
                            ) { change, amount ->
                                change.consume()
                                tracker.addPosition(change.uptimeMillis, change.position)
                                val next = if (rail) ((change.position.y / density - h * .07f - grab) / railTravel).coerceIn(0f, 1f) * (n - 1)
                                else deck.value - amount.y / density / min(86f, h * .15f)
                                val before = deck.value.roundToInt()
                                scope.launch { deck.snapTo(next.coerceIn(-.35f, n - 1 + .35f)) }
                                if (next.roundToInt() != before && next.roundToInt() in 0 until n) haptics?.tick()
                            }
                        },
                ) {
                    val d = deck.value
                    val first = (d.roundToInt() - 4).coerceAtLeast(0)
                    val last = (d.roundToInt() + 4).coerceAtMost(n - 1)
                    for (i in first..last) {
                        val t = i - d
                        val a = abs(t)
                        if (a >= 3.6f && n > 5) continue
                        val note = notes[i]
                        key(note.note.key) {
                            val k = 1f - a.coerceIn(0f, 1f)
                            val heightNow = step * .98f + (height - step * .98f) * k
                            val z = 1f - (if (n == 5) .052f else .075f) * a
                            val offset = ((d - 3f) / 3f).coerceIn(-1f, 0f) + ((d - n + 4f) / 3f).coerceIn(0f, 1f)
                            var y = cy + offset * min(h * .212f, step * 1.62f) + step * t + Math.signum(t) * min(1f, a) * (height * .5f - step * .47f)
                            if (n <= 5) {
                                val mid = (n - 1) / 2f
                                y = cy + step * (i - mid) + (Math.signum(t) * min(1f, a) - (mid - d) / mid.coerceAtLeast(1f)) * (height - step) * .5f
                            }
                            val x = w * .445f + a * a * w * .006f
                            val out = note.note.key in leaving
                            val f = if (out) fly.value else 0f
                            val (tone, ink) = tones[(i * 5) % tones.size]
                            val isFront = i == front
                            Box(
                                Modifier.zIndex(90f - a * 20f)
                                    .offset { IntOffset(((x - width / 2f) * density).roundToInt(), ((y - heightNow / 2f) * density).roundToInt()) }
                                    .size(width.dp, heightNow.dp)
                                    .graphicsLayer {
                                        transformOrigin = TransformOrigin.Center
                                        rotationZ = t * 5f + f * 28f
                                        scaleX = z * (1f - f * .35f); scaleY = scaleX
                                        translationX = f * w * 1.4f * density
                                        translationY = f * h * (if (leaving.size > 1) -.28f else .3f) * density
                                        alpha = (if (n == 5) 1f else (3.6f - a).coerceIn(0f, 1f)) * (1f - f)
                                        shadowElevation = (if (isFront) 18f else 6f) * density
                                        shape = RoundedCornerShape(26.dp)
                                        clip = true
                                    }
                                    .background(tone)
                                    .clickable(remember { MutableInteractionSource() }, null) {
                                        if (i != front) { haptics?.tick(); go(i) } else { openNote(context, s, note, onLaunch); onClose() }
                                    }
                                    .semantics { contentDescription = "${note.app.label(s)}, ${note.note.title}" },
                            ) {
                                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                                    AppIcon(note.app, s, 32, colors)
                                    Text(note.note.title.ifBlank { note.app.label(s) }, Modifier.weight(1f).padding(start = 12.dp), color = ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    if (isFront) Text("${i + 1} / $n", color = ink.copy(alpha = .7f), fontSize = 12.sp)
                                }
                                // The front card shows a line of what it says; the rest only who it's from.
                                if (note.note.text.isNotBlank()) Text(
                                    note.note.text, Modifier.align(Alignment.BottomStart).padding(start = 16.dp, end = 16.dp, bottom = 16.dp).graphicsLayer { alpha = k },
                                    color = ink.copy(alpha = .78f), fontSize = 13.sp, lineHeight = 18.sp, maxLines = 2, overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                    // The rail along the right edge: drag it to run through the deck at any speed.
                    if (n > 1) {
                        val fraction = d.coerceIn(0f, (n - 1).toFloat()) / (n - 1)
                        Box(Modifier.offset { IntOffset(((w - 14f) * density).roundToInt(), (h * .07f * density).roundToInt()) }.size(4.dp, (h * .86f).dp).clip(CircleShape).background(Color.White.copy(alpha = .14f)))
                        Box(
                            Modifier.offset { IntOffset(((w - 16f) * density).roundToInt(), ((h * .07f + fraction * railTravel) * density).roundToInt()) }
                                .size(8.dp, 33.dp).clip(CircleShape).background(Color.White.copy(alpha = if (scrubbing) .95f else .7f)),
                        )
                    }
                }
            }
            // The card in front, read in full.
            val note = notes[front]
            AnimatedContent(note.note.key, Modifier.fillMaxWidth(), transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(120)) }, label = "message") { k ->
                val m = notes.firstOrNull { it.note.key == k } ?: note
                Column(Modifier.fillMaxWidth().padding(horizontal = 28.dp)) {
                    Text(m.app.label(s) + "  ·  " + shortAge(m.note.time), color = Color.White.copy(alpha = .66f), fontSize = 12.sp, letterSpacing = .3.sp, maxLines = 1)
                    Text(m.note.title.ifBlank { m.app.label(s) }, Modifier.padding(top = 4.dp), color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    if (m.note.text.isNotBlank()) Text(
                        m.note.text, Modifier.padding(top = 4.dp).heightIn(max = 120.dp).verticalScroll(rememberScrollState()),
                        color = Color.White.copy(alpha = .78f), fontSize = 14.sp, lineHeight = 20.sp,
                    )
                }
            }
            Row(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                FilledTonalButton({ openNote(context, s, notes[front], onLaunch); onClose() }, Modifier.weight(1f)) { Text("Open") }
                OutlinedButton({ dismiss(false) }, Modifier.weight(1f)) { Text("Dismiss", color = Color.White) }
            }
        }
    }
}
