package com.zpic.launcher.icons

import kotlin.math.abs

/**
 * Turns any icon, including a flat PNG or JPG with its logo baked onto a plate, into a one-ink glyph.
 * Works on ARGB pixels so it stays testable off-device. Returns an alpha map, or null when no honest
 * glyph exists (a blank square, say), so the caller can use a monogram rather than a plain block.
 */
object Glyph {
    private fun a(p: Int) = p ushr 24
    private fun r(p: Int) = p shr 16 and 255
    private fun g(p: Int) = p shr 8 and 255
    private fun b(p: Int) = p and 255
    private fun luma(p: Int) = (r(p) * 299 + g(p) * 587 + b(p) * 114) / 1000
    private fun dist(p: Int, q: Int) = abs(r(p) - r(q)) + abs(g(p) - g(q)) + abs(b(p) - b(q))

    fun extract(px: IntArray, size: Int): IntArray? {
        val m = find(px, size) ?: return null
        // What was found may be a panel of its own, a board or a badge, with the real logo inside it in another colour
        // (Classroom's figure on its green board). Drawn as it is, that panel is just a block of colour: look again,
        // inside it. A solid logo of one colour has nothing inside, and stays as it is.
        if (isBlock(m, size)) {
            val inside = IntArray(px.size) { if (m[it] > 128) px[it] else 0 }
            find(inside, size)?.takeIf { !isBlock(it, size) && it.count { v -> v > 128 } > px.size * 0.01f }?.let { return clean(it, size) }
        }
        return clean(m, size)
    }

    // ---- The tonal key: the logo as how far each pixel stands out from the icon's background
    //
    // After Android's own way of theming apps that ship no one-colour icon (Launcher3's MonochromeIconFactory): draw
    // the whole icon, read the background off its edge, and make every pixel as opaque as it differs from it, the
    // range stretched to full. Nothing is cut at a hard line, so a logo's inner shapes come through as shades instead
    // of being lost, and the background is see-through by construction, so the result can't be a blank plate. Android
    // measures brightness alone; this measures colour (OKLab), so a red logo on an equally bright green plate still
    // shows.

    /** [p] in OKLab: perceived lightness and two colour axes, where equal distances look equally different. */
    private fun lab(p: Int): FloatArray {
        fun lin(v: Int): Double { val s = v / 255.0; return if (s <= .04045) s / 12.92 else Math.pow((s + .055) / 1.055, 2.4) }
        val rr = lin(r(p)); val gg = lin(g(p)); val bb = lin(b(p))
        val l = Math.cbrt(.4122214708 * rr + .5363325363 * gg + .0514459929 * bb)
        val m = Math.cbrt(.2119034982 * rr + .6806995451 * gg + .1073969566 * bb)
        val s = Math.cbrt(.0883024619 * rr + .2817188376 * gg + .6299787005 * bb)
        return floatArrayOf(
            (.2104542553 * l + .7936177850 * m - .0040720468 * s).toFloat(),
            (1.9779984951 * l - 2.4285922050 * m + .4505937099 * s).toFloat(),
            (.0259040371 * l + .7827717662 * m - .8086757660 * s).toFloat(),
        )
    }

    /**
     * The colour all round the icon's edge, which on a plated icon is its background. Null when the edge is mostly
     * see-through (an icon with no plate of its own) or isn't one colour (a picture running off the edge).
     */
    internal fun edgeColour(px: IntArray, size: Int): Int? {
        val ring = ArrayList<Int>()
        var all = 0
        for (y in 0 until size) for (x in 0 until size) {
            if (x > 1 && y > 1 && x < size - 2 && y < size - 2) continue
            all++
            val p = px[y * size + x]
            if (a(p) >= 200) ring += p
        }
        if (ring.size < all * .6f) return null
        fun median(f: (Int) -> Int) = ring.map(f).sorted()[ring.size / 2]
        val c = (255 shl 24) or (median(::r) shl 16) or (median(::g) shl 8) or median(::b)
        return c.takeIf { ring.count { dist(it, c) < 60 } >= ring.size * .6f }
    }

    /**
     * How much each pixel stands out from [background], as an alpha mask: 0 where it matches, 255 where it differs most
     * in this icon, with a soft knee so near-background noise drops out and a logo's body comes up solid while its
     * inner shading still shows. With no background, a pixel stands out as much as it's opaque. Null when nothing
     * stands out at all.
     */
    internal fun keyed(px: IntArray, size: Int, background: Int?, behind: IntArray? = null): IntArray? {
        val bg = background?.let(::lab)
        val v = FloatArray(px.size)
        var max = 0f
        for (i in px.indices) {
            val p = px[i]
            if (a(p) == 0) continue
            // Against the background right behind this pixel when it's known (an icon's own background layer, gradient
            // or pattern and all), else against the one background colour.
            val under = behind?.let { if (a(it[i]) > 0) lab(it[i]) else null } ?: bg
            val d = if (under == null) 1f else lab(p).let { q -> kotlin.math.sqrt((q[0] - under[0]) * (q[0] - under[0]) + (q[1] - under[1]) * (q[1] - under[1]) + (q[2] - under[2]) * (q[2] - under[2])) }
            v[i] = a(p) / 255f * d
            if (v[i] > max) max = v[i]
        }
        // Less than this apart (in OKLab, black to white is 1) is a plate with nothing on it.
        if (max < .06f) return null
        // How much of each pixel the logo covers: its difference against the strongest close by, so every part of a
        // logo comes out solid however strongly it stands out, a pixel its edge half covers is half opaque (edges stay
        // smooth, strokes keep their weight), and shading with no strong part beside it, a long shadow or a button's
        // soft rim, stays see-through. Strength is read against the logo's own (the 95th percentile), not one pixel.
        val strong = v.filter { it > max * .05f }.sorted().let { if (it.isEmpty()) max else it[(it.size * .95f).toInt().coerceAtMost(it.size - 1)] }
        val t = FloatArray(px.size) { v[it] / strong }
        val r = maxOf(2, size / 48)
        val across = FloatArray(px.size)
        for (y in 0 until size) for (x in 0 until size) {
            var m = 0f
            for (dx in -r..r) { val nx = x + dx; if (nx in 0 until size) m = maxOf(m, t[y * size + nx]) }
            across[y * size + x] = m
        }
        val out = IntArray(px.size) { i ->
            val x = i % size; val y = i / size
            var near = 0f
            for (dy in -r..r) { val ny = y + dy; if (ny in 0 until size) near = maxOf(near, across[ny * size + x]) }
            // A third of the logo's strength before anything shows: a button's soft shadow beside a pale logo stayed.
            if (near < .35f) 0 else (t[i] / near).coerceIn(0f, 1f).let { c -> if (c < .2f) 0 else (c * 255).toInt() }
        }
        return withoutFaintPieces(out, t, size)
    }

    /**
     * Drops each separate piece of [m] that never stands out even half as strongly as the logo does ([t], 1 its
     * strength): what's left of a shadow or a soft rim, broken into dashes. A logo's own parts, a pale blade or a dot,
     * reach well past half.
     */
    private fun withoutFaintPieces(m: IntArray, t: FloatArray, size: Int): IntArray {
        val label = IntArray(m.size) { -1 }
        val peaks = ArrayList<Float>()
        val stack = IntArray(m.size)
        for (start in m.indices) {
            if (m[start] <= 40 || label[start] >= 0) continue
            val id = peaks.size
            var top = 0; var peak = 0f
            stack[top++] = start; label[start] = id
            while (top > 0) {
                val i = stack[--top]
                peak = maxOf(peak, t[i])
                val x = i % size; val y = i / size
                for (dy in -1..1) for (dx in -1..1) {
                    val nx = x + dx; val ny = y + dy
                    if (nx !in 0 until size || ny !in 0 until size) continue
                    val j = ny * size + nx
                    if (m[j] > 40 && label[j] < 0) { label[j] = id; stack[top++] = j }
                }
            }
            peaks += peak
        }
        if (peaks.size < 2) return m
        val top = peaks.max()
        return IntArray(m.size) { i -> val id = label[i]; if (id >= 0 && peaks[id] < top * .5f) 0 else m[i] }
    }

    /**
     * The logo by the tonal key, from the whole icon as it's seen ([px]: background and foreground together). The
     * background is read off the edge, or for an icon with no plate behind it, off its own rim. When what stands out is
     * itself a panel (a white disc, a board) with the logo inside it, it's keyed again inside, against the panel's own
     * colour. Null when there's no honest logo, so the caller can fall back.
     */
    fun keyedGlyph(px: IntArray, size: Int, behind: IntArray? = null): IntArray? {
        val solid = IntArray(px.size) { (((a(px[it]) - 120).coerceAtLeast(0)) * 255 / 100).coerceAtMost(255) }
        if (solid.count { it > 128 } < px.size * .01f) return null
        // An icon that comes with its background as a layer of its own is read against that layer, pixel by pixel.
        var m = if (behind != null && behind.count { a(it) > 200 } > px.size * .6f) keyed(px, size, null, behind) ?: return null
        else {
            val edge = edgeColour(px, size)
            val bg = edge ?: rim(px, solid, size)
            // With no plate at the edge, the rim's colour is a plate of the icon's own, or the logo itself when it
            // stands on nothing: then keyed against it nothing stands out, and the logo is the icon's own shape.
            keyed(px, size, bg)?.takeIf { edge != null || it.count { v -> v > 128 } > px.size * .01f }
                ?: (if (edge == null) keyed(px, size, null) else null) ?: return null
        }
        // What stands out may be a panel of its own (a white disc, a board), with the real logo inside it: a big shape
        // filling most of its box. Discs count: they fill under four fifths of theirs, which a stricter test missed.
        if (isBlock(m, size) || panelLike(m, size)) {
            // Inside the panel, two pixels in from its edge, where its outline's blend with the background is gone.
            val core = IntArray(px.size) { i ->
                val x = i % size; val y = i / size
                var inside = m[i] > 160
                if (inside) for (dy in -2..2) for (dx in -2..2) {
                    val nx = x + dx; val ny = y + dy
                    if (nx !in 0 until size || ny !in 0 until size || m[ny * size + nx] <= 160) { inside = false; break }
                }
                if (inside) 255 else 0
            }
            val panel = dominant(px, core)
            // A panel is one colour holding most of it: a white disc, a camera's body. Two halves of a logo in two
            // colours, or a pinwheel's blades, aren't a panel with something inside: they're the logo, in parts.
            val inPanel = core.count { it > 0 }
            val held = panel != null && inPanel > 0 && core.indices.count { core[it] > 0 && dist(px[it], panel) < 60 } > inPanel * .55f
            val inner = IntArray(px.size) { if (held && core[it] > 0) px[it] else 0 }
            // The logo inside is cut out of the panel, as Android's own themed icons do: a camera keeps its body with
            // the lens as a hole, a disc its ring and play button. A panel with nothing inside stays as it is.
            keyed(inner, size, panel)?.takeIf { !isBlock(it, size) && it.count { v -> v > 128 } > px.size * .01f }?.let { logo ->
                val outer = m
                m = IntArray(px.size) { i -> outer[i] * (255 - logo[i]) / 255 }
            }
        }
        if (isBlank(m, size)) return null
        return clean(seams(m, px, size), size)
    }

    /**
     * Thin gaps where two clearly different colours meet inside a logo, as a designer draws a many-coloured logo in one
     * ink: a pinwheel keeps its blades, four squares stay four. Judged a little either side of each pixel, past the
     * blend between the colours; a gradient's neighbours are too alike to make one.
     */
    internal fun seams(m: IntArray, px: IntArray, size: Int): IntArray {
        val k = maxOf(1, size / 48)
        val out = m.copyOf()
        var cut = 0
        for (y in k until size - k) for (x in k until size - k) {
            val i = y * size + x
            if (m[i] <= 128) continue
            // Both sides solid logo and flat colour, so a seam never cuts along a logo's smoothed edge.
            fun flat(p: Int, step: Int) = p - step >= 0 && p + step < px.size && dist(px[p], px[p - step]) < 24 && dist(px[p], px[p + step]) < 24
            fun apart(p: Int, q: Int): Boolean {
                val step = if (q - p == 2 * k) 1 else size
                if (m[p] < 250 || m[q] < 250 || a(px[p]) < 250 || a(px[q]) < 250 || !flat(p, step) || !flat(q, step)) return false
                val u = lab(px[p]); val w = lab(px[q])
                return (u[0] - w[0]) * (u[0] - w[0]) + (u[1] - w[1]) * (u[1] - w[1]) + (u[2] - w[2]) * (u[2] - w[2]) > .2f * .2f
            }
            if (apart(i - k, i + k) || apart(i - k * size, i + k * size)) { out[i] = 0; cut++ }
        }
        // Seams are thin lines; a cut through most of the logo is shading or a picture, not parts.
        return if (cut < m.count { it > 128 } * .25f) out else m
    }

    /** A big, mostly solid shape (a fifth of the icon or more, filling 70% of its box): a panel or disc, not a logo. */
    private fun panelLike(alpha: IntArray, size: Int): Boolean {
        val box = bounds(alpha, size) ?: return false
        val area = (box[2] - box[0] + 1) * (box[3] - box[1] + 1)
        return area > alpha.size * .2f && fill(alpha, size) > .7f
    }

    /** A big shape that fills nearly all of its box: a panel, not a logo's outline. */
    private fun isBlock(alpha: IntArray, size: Int): Boolean {
        val box = bounds(alpha, size) ?: return false
        val area = (box[2] - box[0] + 1) * (box[3] - box[1] + 1)
        return area > alpha.size * 0.25f && fill(alpha, size) > 0.85f
    }

    /**
     * True for an icon that's a picture, not a logo: game art, a photo, a detailed illustration. Fine detail in many
     * colours, where a logo has a few flat colours and edges only along its outline, and a gradient changes smoothly.
     * Such an icon has no one shape to draw in a single ink: forcing one out of it gave a meaningless blob.
     */
    fun isPicture(px: IntArray, size: Int): Boolean {
        var opaque = 0; var edges = 0
        val buckets = HashMap<Int, Int>()
        // Which colours sit at each sharp edge. On a logo, almost every edge has the logo's own colour on one side,
        // even over a gradient (Instagram's white outline); in a picture the edges fall between all sorts of colours.
        val atEdges = HashMap<Int, Int>()
        fun coarse(p: Int) = (r(p) shr 5 shl 6) or (g(p) shr 5 shl 3) or (b(p) shr 5)
        for (i in px.indices) {
            val p = px[i]
            if (a(p) < 200) continue
            opaque++
            val k = (r(p) shr 4 shl 8) or (g(p) shr 4 shl 4) or (b(p) shr 4)
            buckets[k] = (buckets[k] ?: 0) + 1
            val x = i % size; val y = i / size
            // The step to the next pixel along, or failing that the one below.
            val step = when {
                x + 1 < size && a(px[i + 1]) >= 200 && dist(p, px[i + 1]) > 90 -> 1
                y + 1 < size && a(px[i + size]) >= 200 && dist(p, px[i + size]) > 90 -> size
                else -> 0
            }
            if (step == 0) continue
            edges++
            // Judged by the solid colour a couple of pixels either side, not the edge's own blended pixels: smoothing
            // made every logo's outline look like an edge between many colours.
            val near = i - 2 * step; val far = i + 3 * step
            val sides = buildList {
                if (near >= 0 && (step == size || near / size == y) && a(px[near]) >= 200) add(coarse(px[near]))
                if (far < px.size && (step == size || far / size == y) && a(px[far]) >= 200) add(coarse(px[far]))
            }.toSet()
            for (c in sides) atEdges[c] = (atEdges[c] ?: 0) + 1
        }
        if (opaque < px.size * 0.2f || edges < opaque * 0.04f) return false
        // How many colours it takes to make up most of the icon: a logo needs two or three, a picture dozens.
        val sorted = buckets.values.sortedDescending()
        var covered = 0; var colours = 0
        for (v in sorted) { if (covered >= opaque * .8f) break; covered += v; colours++ }
        if (colours < 12 || sorted.take(3).sum() >= opaque * .6f) return false
        if ((atEdges.values.maxOrNull() ?: 0) < edges * .85f) return true
        // Edges mostly share one colour, as a logo's do, but so do a cartoon's black outlines. A logo traces as a
        // few clean shapes; a cartoon breaks into many scraps, or into none at all.
        val traced = find(px, size) ?: return true
        return pieces(traced, size, (px.size * 0.001f).toInt().coerceAtLeast(2)) > 12
    }

    /** How many separate parts of at least [minArea] pixels a mask has. */
    internal fun pieces(alpha: IntArray, size: Int, minArea: Int): Int {
        val seen = BooleanArray(alpha.size)
        val stack = IntArray(alpha.size)
        var count = 0
        for (start in alpha.indices) {
            if (alpha[start] <= 128 || seen[start]) continue
            var top = 0; var area = 0
            stack[top++] = start; seen[start] = true
            while (top > 0) {
                val i = stack[--top]; area++
                val x = i % size; val y = i / size
                for (j in intArrayOf(if (x > 0) i - 1 else -1, if (x < size - 1) i + 1 else -1, if (y > 0) i - size else -1, if (y < size - 1) i + size else -1)) {
                    if (j >= 0 && !seen[j] && alpha[j] > 128) { seen[j] = true; stack[top++] = j }
                }
            }
            if (area >= minArea) count++
        }
        return count
    }

    /**
     * True when a mask is no shape at all: nothing, or a block filling most of the icon. Some apps ship a
     * "monochrome" icon that is really their full-colour picture, which painted in one colour is a blank plate.
     */
    fun isBlank(alpha: IntArray, size: Int): Boolean {
        val on = alpha.count { it > 128 }
        if (on < alpha.size * 0.01f || on > alpha.size * 0.8f) return true
        // A near-solid block over most of the icon. A real glyph that's a big disc (a filled circle fills only 79%
        // of its box) still counts as a shape.
        val box = bounds(alpha, size) ?: return true
        val area = (box[2] - box[0] + 1) * (box[3] - box[1] + 1)
        return fill(alpha, size) > 0.9f && area > alpha.size * 0.55f
    }

    private fun find(px: IntArray, size: Int): IntArray? {
        val total = px.size
        val solid = IntArray(total) { (((a(px[it]) - 120).coerceAtLeast(0)) * 255 / 100).coerceAtMost(255) }
        val coverage = solid.count { it > 128 }
        if (coverage < total * 0.01f) return null

        // The plate is what runs round the icon's edge; failing that, its most common colour.
        val rimPlate = rim(px, solid, size)
        val plate = rimPlate ?: dominant(px, solid)
        if (plate != null) {
            val share = solid.indices.count { solid[it] > 128 && dist(px[it], plate) < 60 }.toFloat() / coverage
            // Try for a logo first: a thin wordmark on a plate covers almost nothing, yet it's the whole icon.
            // A plate seen all round the rim is trusted however little of it the logo leaves showing.
            if (share > 0.42f || rimPlate != null) {
                val keyed = IntArray(total) { i -> solid[i] * ((dist(px[i], plate) - 45).coerceAtLeast(0) * 255 / 90).coerceAtMost(255) / 255 }
                if (usable(keyed, solid, total, size)) return keyed
            }
            // Nearly one colour with nothing on it: a real glyph, or a blank plate if it fills its bounds.
            if (share > 0.97f) return solid.takeIf { !isPlate(it, size) }
        }
        // Gradients and photos have no plate colour, so split on brightness and keep the minority side.
        val split = otsu(px, solid)
        var light = 0; var dark = 0
        for (i in px.indices) if (solid[i] > 128) { if (luma(px[i]) > split) light++ else dark++ }
        val keepLight = light < dark
        val byLuma = IntArray(total) { i ->
            val on = (luma(px[i]) > split) == keepLight
            if (on) solid[i] else 0
        }
        if (usable(byLuma, solid, total, size)) return byLuma
        tail(px, solid, total, size)?.let { return it }
        return solid.takeIf { !isPlate(it, size) }
    }

    /** A logo floats inside its plate. A mask that runs along the plate's outline is leftover plate. */
    private fun usable(alpha: IntArray, solid: IntArray, total: Int, size: Int): Boolean {
        val on = alpha.count { it > 40 }
        if (on <= total * 0.006f || on >= total * 0.6f) return false
        var rim = 0; var touching = 0
        for (i in 0 until total) {
            if (solid[i] <= 128) continue
            val x = i % size; val y = i / size
            val edge = x == 0 || y == 0 || x == size - 1 || y == size - 1 ||
                solid[i - 1] <= 128 || solid[i + 1] <= 128 || solid[i - size] <= 128 || solid[i + size] <= 128
            if (edge) { rim++; if (alpha[i] > 40) touching++ }
        }
        return rim == 0 || touching < rim * 0.12f
    }

    /** A logo on a gradient sits at the far end of the brightness range, so try each extreme. */
    private fun tail(px: IntArray, solid: IntArray, total: Int, size: Int): IntArray? {
        val values = px.indices.filter { solid[it] > 128 }.map { luma(px[it]) }
        val mean = values.average()
        val spread = kotlin.math.sqrt(values.sumOf { (it - mean) * (it - mean) } / values.size)
        for (sign in listOf(1, -1)) {
            val cut = mean + sign * spread * 1.3
            val m = IntArray(total) { i -> if (sign * (luma(px[i]) - cut) > 0) solid[i] else 0 }
            if (usable(m, solid, total, size)) return m
        }
        return null
    }

    /**
     * The colour just inside the icon's outline, where a plate always shows even when a big logo covers most of
     * it. Null unless one colour clearly holds the rim, as it does on a plate and doesn't on a photo.
     */
    private fun rim(px: IntArray, solid: IntArray, size: Int): Int? {
        val buckets = HashMap<Int, Int>()
        var samples = 0
        val c = size / 2
        for (i in px.indices) {
            if (solid[i] <= 128) continue
            val x = i % size; val y = i / size
            val edge = x == 0 || y == 0 || x == size - 1 || y == size - 1 || solid[i - 1] <= 128 || solid[i + 1] <= 128 || solid[i - size] <= 128 || solid[i + size] <= 128
            if (!edge) continue
            // A few pixels in from the edge, past its anti-aliasing.
            val ix = (x + Integer.signum(c - x) * 3).coerceIn(0, size - 1); val iy = (y + Integer.signum(c - y) * 3).coerceIn(0, size - 1)
            val j = iy * size + ix
            if (solid[j] <= 128) continue
            val k = px[j] and 0xE0E0E0
            buckets[k] = (buckets[k] ?: 0) + 1
            samples++
        }
        val best = buckets.maxByOrNull { it.value } ?: return null
        return if (samples > 0 && best.value > samples * .6f) best.key or 0x101010 or (255 shl 24) else null
    }

    /**
     * Tidies a mask: specks too small to be part of the logo go (JPEG noise, scraps of plate), and strokes so thin
     * they'd vanish at icon size are thickened by a pixel. Small parts that belong, like the dot on an i, stay.
     */
    internal fun clean(alpha: IntArray, size: Int): IntArray {
        val total = alpha.size
        val label = IntArray(total) { -1 }
        val areas = ArrayList<Int>()
        val stack = IntArray(total)
        for (start in 0 until total) {
            if (alpha[start] <= 40 || label[start] >= 0) continue
            val id = areas.size
            var top = 0; var area = 0
            stack[top++] = start; label[start] = id
            while (top > 0) {
                val i = stack[--top]; area++
                val x = i % size; val y = i / size
                for (dy in -1..1) for (dx in -1..1) {
                    val nx = x + dx; val ny = y + dy
                    if ((dx == 0 && dy == 0) || nx !in 0 until size || ny !in 0 until size) continue
                    val j = ny * size + nx
                    if (alpha[j] > 40 && label[j] < 0) { label[j] = id; stack[top++] = j }
                }
            }
            areas += area
        }
        if (areas.isEmpty()) return alpha
        val largest = areas.max()
        val out = IntArray(total) { i -> val id = label[i]; if (id >= 0 && areas[id] < largest * .04f && areas[id] < total * .002f) 0 else alpha[i] }
        // Stroke width from area over outline: about twice the area divided by the perimeter.
        var on = 0; var outline = 0
        for (i in 0 until total) if (out[i] > 128) {
            on++
            val x = i % size; val y = i / size
            if (x == 0 || y == 0 || x == size - 1 || y == size - 1 || out[i - 1] <= 128 || out[i + 1] <= 128 || out[i - size] <= 128 || out[i + size] <= 128) outline++
        }
        if (on == 0 || outline == 0 || 2f * on / outline >= size * .035f) return out
        return IntArray(total) { i ->
            val x = i % size; val y = i / size
            var m = out[i]
            for (dy in -1..1) for (dx in -1..1) { val nx = x + dx; val ny = y + dy; if (nx in 0 until size && ny in 0 until size) m = maxOf(m, out[ny * size + nx]) }
            m
        }
    }

    /**
     * Where a mask looks centred: halfway between the middle of its box and its centre of mass, so a logo with a
     * heavy side or a tail (a play button, a bird) doesn't sit off-centre on its plate.
     */
    fun opticalCenter(alpha: IntArray, size: Int): Pair<Float, Float>? {
        val box = bounds(alpha, size) ?: return null
        var sum = 0L; var sx = 0L; var sy = 0L
        for (i in alpha.indices) { val a = alpha[i]; if (a > 0) { sum += a; sx += a.toLong() * (i % size); sy += a.toLong() * (i / size) } }
        if (sum == 0L) return null
        val bx = (box[0] + box[2] + 1) / 2f; val by = (box[1] + box[3] + 1) / 2f
        val mx = sx.toFloat() / sum + .5f; val my = sy.toFloat() / sum + .5f
        return (bx + mx) / 2f to (by + my) / 2f
    }

    private fun dominant(px: IntArray, solid: IntArray): Int? {
        val buckets = HashMap<Int, Int>()
        for (i in px.indices) if (solid[i] > 128) {
            val k = px[i] and 0xE0E0E0
            buckets[k] = (buckets[k] ?: 0) + 1
        }
        return buckets.maxByOrNull { it.value }?.key?.let { it or 0x101010 or (255 shl 24) }
    }

    /** A big filled block: the empty plate of an icon, not a logo. */
    private fun isPlate(alpha: IntArray, size: Int): Boolean {
        val box = bounds(alpha, size) ?: return true
        val area = (box[2] - box[0] + 1) * (box[3] - box[1] + 1)
        return fill(alpha, size) > 0.72f && area > alpha.size * 0.4f
    }

    /** How much of its bounding box a mask fills; a full square reads 1, a logo much less. */
    fun fill(alpha: IntArray, size: Int): Float {
        val box = bounds(alpha, size) ?: return 0f
        val area = (box[2] - box[0] + 1) * (box[3] - box[1] + 1)
        return alpha.count { it > 128 }.toFloat() / area
    }

    /** left, top, right, bottom of the opaque part of a mask. */
    fun bounds(alpha: IntArray, size: Int): IntArray? {
        var l = size; var t = size; var r = -1; var b = -1
        for (y in 0 until size) for (x in 0 until size) if (alpha[y * size + x] > 128) {
            if (x < l) l = x
            if (x > r) r = x
            if (y < t) t = y
            if (y > b) b = y
        }
        return if (r < 0) null else intArrayOf(l, t, r, b)
    }

    private fun otsu(px: IntArray, solid: IntArray): Int {
        val hist = IntArray(256)
        var n = 0
        for (i in px.indices) if (solid[i] > 128) { hist[luma(px[i]).coerceIn(0, 255)]++; n++ }
        var sum = 0L
        for (i in 0..255) sum += i.toLong() * hist[i]
        var sumB = 0L; var wB = 0; var best = 0.0; var at = 127
        for (t in 0..255) {
            wB += hist[t]
            if (wB == 0) continue
            val wF = n - wB
            if (wF == 0) break
            sumB += t.toLong() * hist[t]
            val mB = sumB.toDouble() / wB
            val mF = (sum - sumB).toDouble() / wF
            val between = wB.toDouble() * wF * (mB - mF) * (mB - mF)
            if (between > best) { best = between; at = t }
        }
        return at
    }
}
