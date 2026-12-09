package com.zpic.launcher.system

/**
 * Where the dynamic island sits and how big it is, worked out from the phone's camera cutout, whatever its kind: a
 * punch-hole in the middle or to either side, a pill, a notch, or none at all. Pure arithmetic in screen pixels, so
 * it's tested without a phone.
 */
object IslandGeometry {
    /** The camera cutout as the island sees it: its middle and size, px; zero size when the screen has none. */
    data class Hole(val cx: Float, val cy: Float, val w: Float, val h: Float) { val none get() = w <= 0f || h <= 0f }

    /** Which way the island grows: from a hole in the middle both ways, from one to the side toward the middle. */
    enum class Side { Left, Center, Right }

    data class Box(val left: Float, val top: Float, val right: Float, val bottom: Float) {
        val width get() = right - left
        val height get() = bottom - top
        fun union(o: Box) = Box(minOf(left, o.left), minOf(top, o.top), maxOf(right, o.right), maxOf(bottom, o.bottom))
    }

    /**
     * The cutout at the top of the screen, from the system's cutout rectangles ([rects]: left, top, right, bottom),
     * or a virtual one centred in the status bar when there is none.
     */
    fun hole(screenW: Int, statusBar: Int, rects: List<IntArray>): Hole {
        val top = rects.filter { it[2] > it[0] && it[3] > it[1] && it[1] <= statusBar * 2 }.minByOrNull { it[1] }
            ?: return Hole(screenW / 2f, statusBar / 2f, 0f, 0f)
        return Hole((top[0] + top[2]) / 2f, (top[1] + top[3]) / 2f, (top[2] - top[0]).toFloat(), (top[3] - top[1]).toFloat())
    }

    fun side(h: Hole, screenW: Int): Side = when {
        h.cx < screenW * .38f -> Side.Left
        h.cx > screenW * .62f -> Side.Right
        else -> Side.Center
    }

    /** How tall the island is: the hole with a ring of black around it, never less than a comfortable touch. */
    fun height(h: Hole, density: Float): Float = maxOf(h.h + 12f * density, 32f * density)

    /**
     * The compact island: the hole, then [leading] px of content before it and [trailing] after it, along its side. A
     * hole to one side takes all of the content on its inner side, so the island grows toward the middle. A notch is
     * covered whole. Kept a margin inside the screen.
     */
    fun compact(h: Hole, screenW: Int, density: Float, leading: Float, trailing: Float): Box {
        val height = height(h, density)
        val top = h.cy - height / 2f
        // Half the space the hole takes: a round hole sits in a round end, concentric with it.
        val half = maxOf(h.w / 2f + 6f * density, height / 2f)
        val margin = 6f * density
        val (left, right) = when (side(h, screenW)) {
            Side.Center -> (h.cx - half - leading) to (h.cx + half + trailing)
            Side.Left -> (h.cx - half) to (h.cx + half + leading + trailing)
            Side.Right -> (h.cx - half - leading - trailing) to (h.cx + half)
        }
        return Box(left.coerceAtLeast(margin), top, right.coerceAtMost(screenW - margin), top + height)
    }

    /**
     * The open island: a card hanging from the compact one's row, as wide as reads well ([want] at most), placed so
     * the hole stays inside its top row, [contentH] px of content below that row.
     */
    fun card(h: Hole, screenW: Int, density: Float, contentH: Float, want: Float = 400f * density): Box {
        val height = height(h, density)
        val top = h.cy - height / 2f
        val margin = 10f * density
        val w = minOf(want, screenW - margin * 2)
        val left = when (side(h, screenW)) {
            Side.Center -> h.cx - w / 2f
            // A side hole stays a hand's width inside the card's corner, which the card's rounding leaves room for.
            Side.Left -> (h.cx - height).coerceAtLeast(margin).coerceAtMost(margin + 24f * density)
            Side.Right -> (h.cx + height - w).coerceAtMost(screenW - margin - w).coerceAtLeast(screenW - margin - w - 24f * density)
        }.coerceIn(margin, screenW - margin - w)
        return Box(left, top, left + w, top + height + contentH)
    }
}
