package com.zpic.launcher.ui

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitTouchSlopOrCancellation
import androidx.compose.foundation.gestures.drag
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.positionChange

/**
 * Compose's drag detection, except that a gesture which starts while [skip] is true is left alone entirely, slop
 * included. Home's own swipes used to measure their slop on the whole distance over the open app pages, reach it
 * first on a slightly angled drag and take the touch from the list being scrolled. Checked only as each touch
 * starts, so the swipe that opens the pages from home is followed to its end.
 */
suspend fun PointerInputScope.detectDragGesturesUnless(
    skip: () -> Boolean,
    onDragStart: (Offset) -> Unit = {},
    onDragEnd: () -> Unit = {},
    onDragCancel: () -> Unit = {},
    onDrag: (change: PointerInputChange, dragAmount: Offset) -> Unit,
) = awaitEachGesture {
    val down = awaitFirstDown(requireUnconsumed = false)
    if (skip()) return@awaitEachGesture
    var overSlop = Offset.Zero
    var change: PointerInputChange?
    do {
        change = awaitTouchSlopOrCancellation(down.id) { c, over -> c.consume(); overSlop = over }
    } while (change != null && !change.isConsumed)
    val start = change ?: return@awaitEachGesture
    // Where the finger came down, not where it passed the slop: a swipe's hint shows above the spot it started from.
    onDragStart(down.position)
    onDrag(start, overSlop)
    // Cancelled too when the watch restarts mid-drag (a gesture setting changed): its hint used to stay on screen.
    val ended = try { drag(start.id) { onDrag(it, it.positionChange()); it.consume() } } catch (e: kotlinx.coroutines.CancellationException) { onDragCancel(); throw e }
    if (ended) onDragEnd() else onDragCancel()
}
