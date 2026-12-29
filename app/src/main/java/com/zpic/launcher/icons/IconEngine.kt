package com.zpic.launcher.icons

import androidx.core.graphics.scale
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.BlendMode
import android.graphics.BlendModeColorFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.createBitmap
import com.zpic.launcher.data.AppEntry
import com.zpic.launcher.data.IconColourSource
import com.zpic.launcher.data.IconDesign
import com.zpic.launcher.data.IconFill
import com.zpic.launcher.data.IconOverride
import com.zpic.launcher.data.IconStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.xmlpull.v1.XmlPullParser
import kotlin.math.min

data class IconColors(val tonalBg: Int, val tonalFg: Int, val surfaceBg: Int, val surfaceFg: Int, val ghostFg: Int, val duoBg: Int = 0, val duoA: Int = 0, val duoB: Int = 0)

/** Identifies an installed ADW/Nova-format icon pack. */
data class IconPackInfo(val packageName: String, val label: String)

class IconEngine(private val context: Context) {
    /**
     * Sized in bytes, not entries: 600 icons at the largest size were over 150 MB, enough to run a launcher on
     * a small phone out of memory. An eighth of the app's heap, in KiB, as Android's own caching guide suggests.
     */
    // At least 48 MB: an eighth of a small phone's heap held fewer icons than a few hundred apps have, so scrolling the
    // app pages redrew nearly every one. The pixels live outside the Java heap since Android 8.
    private val cache = object : LruCache<String, ImageBitmap>(maxOf(Runtime.getRuntime().maxMemory() / 1024 / 8, 48L * 1024).toInt()) {
        override fun sizeOf(key: String, value: ImageBitmap) = (value.asAndroidBitmap().allocationByteCount / 1024).coerceAtLeast(1)
    }
    // Concurrent, and read without a lock: a big pack's list takes a while to read, and every other icon used to wait.
    private val packs = java.util.concurrent.ConcurrentHashMap<String, Map<String, String>>()

    /** Finished icons kept across restarts (see IconDisk), in the cache folder, so Android can reclaim it if short. */
    private val disk = IconDisk(java.io.File(context.cacheDir, "icons"))
    /**
     * What a kept icon also depends on beyond its memory key: this build of Zpic (its drawing may change), night mode
     * (an app may give its icon a dark variant) and each icon pack's own install, so an updated pack is read again.
     */
    private val diskSalt by lazy {
        val build = runCatching { context.packageManager.getPackageInfo(context.packageName, 0).lastUpdateTime }.getOrDefault(0L)
        "v1|$build"
    }
    private val packStamps = java.util.concurrent.ConcurrentHashMap<String, String>()
    private fun packStamp(pack: String?): String = if (pack == null) "" else packStamps.getOrPut(pack) {
        runCatching { context.packageManager.getApplicationInfo(pack, 0).sourceDir.orEmpty() }.getOrDefault("")
    }
    private fun diskKey(id: String, pack: String?): String {
        val night = context.resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK
        return "$diskSalt|$night|${packStamp(pack)}|$id"
    }

    fun clear() = cache.evictAll()

    /** Gives memory back when Android asks: half the icons kept while Zpic waits in the background, all when it's short. */
    fun trim(all: Boolean) { if (all) cache.evictAll() else cache.trimToSize(cache.maxSize() / 2) }

    /** Bumped whenever a picked picture changes, so icons showing it reload. */
    val customVersion = kotlinx.coroutines.flow.MutableStateFlow(0)

    private fun customFile(key: String) = java.io.File(context.filesDir, "icons/" + key.replace(Regex("[^A-Za-z0-9._-]"), "_") + ".png")

    /** Saves a picture from the gallery as this app's icon: centre-cropped square, at most 256 px. */
    suspend fun saveCustom(key: String, uri: android.net.Uri): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val source = android.graphics.ImageDecoder.createSource(context.contentResolver, uri)
            val picked = android.graphics.ImageDecoder.decodeBitmap(source) { d, info, _ ->
                d.allocator = android.graphics.ImageDecoder.ALLOCATOR_SOFTWARE
                val longest = maxOf(info.size.width, info.size.height)
                if (longest > 1024) d.setTargetSampleSize(longest / 1024)
            }
            val side = minOf(picked.width, picked.height)
            val square = Bitmap.createBitmap(picked, (picked.width - side) / 2, (picked.height - side) / 2, side, side)
            val out = square.scale(minOf(side, 256), minOf(side, 256))
            val file = customFile(key)
            file.parentFile?.mkdirs()
            file.outputStream().use { out.compress(Bitmap.CompressFormat.PNG, 100, it) }
            // No need to throw every icon away: a custom picture's key carries the file's time, so only it redraws.
            customVersion.value++
        }.isSuccess
    }

    fun deleteCustom(key: String) { customFile(key).delete(); customVersion.value++ }

    fun installedPacks(): List<IconPackInfo> {
        val pm = context.packageManager
        return listOf("org.adw.launcher.THEMES", "com.novalauncher.THEME", "com.teslacoilsw.launcher.THEME")
            .flatMap { pm.queryIntentActivities(Intent(it), PackageManager.GET_META_DATA) }
            .map { IconPackInfo(it.activityInfo.packageName, it.loadLabel(pm).toString()) }
            .distinctBy { it.packageName }
            .sortedBy { it.label }
    }

    suspend fun load(
        app: AppEntry, label: String, style: IconStyle, pack: String?, px: Int, c: IconColors, override: IconOverride = IconOverride.Auto,
        tintPictures: Boolean = true, design: IconDesign = IconDesign(),
    ): ImageBitmap =
        withContext(Dispatchers.Default) {
            val id = keyOf(app, label, style, pack, px, c, override, tintPictures, if (override == IconOverride.Custom) customFile(app.key).lastModified() else 0L, design)
            cache.get(id) ?: run {
                // Kept from an earlier run: read back rather than drawn again.
                val name = disk.name(diskKey(id, pack))
                disk.read(name)?.takeIf { it.width == px }?.let { return@run it.asImageBitmap().also { b -> cache.put(id, b) } }
                // One app's broken icon (a drawable that throws as it draws) shows as its monogram, never takes home
                // down; only a properly drawn icon is kept, so a passing failure (an app mid-update) isn't remembered.
                val drawn = runCatching { render(app, label, style, pack, px, c, override, tintPictures, design) }.getOrNull()
                if (drawn != null) disk.write(name, drawn)
                (drawn ?: monogram(label, px, c, c.tonalBg, c.tonalFg)).asImageBitmap().also { cache.put(id, it) }
            }
        }

    /**
     * The icon if it's already drawn, for the first frame: waiting for the background to hand it over left every icon
     * scrolled into view blank for a moment. Custom pictures aren't looked up here, as their key reads a file.
     */
    fun peek(app: AppEntry, label: String, style: IconStyle, pack: String?, px: Int, c: IconColors, override: IconOverride, tintPictures: Boolean, design: IconDesign = IconDesign()): ImageBitmap? =
        if (override == IconOverride.Custom) null else cache.get(keyOf(app, label, style, pack, px, c, override, tintPictures, 0L, design))

    /**
     * The install path is in the key, so an updated app gets its new icon rather than the cached old one. Only the
     * colours the style draws with are: home and the app pages differ in the others, and each kept its own copy.
     */
    private fun keyOf(app: AppEntry, label: String, style: IconStyle, pack: String?, px: Int, c: IconColors, override: IconOverride, tintPictures: Boolean, custom: Long, d: IconDesign): String {
        val colours = when (if (override == IconOverride.Glyph && (style == IconStyle.System || style == IconStyle.Monogram)) IconStyle.Tonal else style) {
            IconStyle.Tonal, IconStyle.Monogram -> "${c.tonalBg},${c.tonalFg}"
            IconStyle.Surface -> "${c.surfaceBg},${c.surfaceFg}"
            IconStyle.Ghost -> "${c.ghostFg},${c.tonalBg},${c.tonalFg}"
            IconStyle.TwoTone -> "${c.duoBg},${c.duoA},${c.duoB}"
            IconStyle.System -> "${c.surfaceBg},${c.tonalBg},${c.tonalFg}"
        }
        val own = when (override) { IconOverride.Original -> ",${c.surfaceBg}"; IconOverride.Monogram -> ",${c.tonalBg},${c.tonalFg}"; else -> "" }
        // The edge is drawn over the icon by the screen, so it isn't part of the picture.
        val design = "${d.logoScale}|${d.colours}|${d.fill}|${d.shine}|${d.shadow}|${d.grain}"
        return "${app.key}|${app.installPath}|$label|$style|$pack|$px|$colours$own|$override|$tintPictures|$custom|$design"
    }

    private fun render(app: AppEntry, label: String, style: IconStyle, pack: String?, s: Int, c: IconColors, override: IconOverride, tintPictures: Boolean, d: IconDesign): Bitmap {
        // A picture of your own and an icon pack's icon are shown as they are, with no design over them.
        if (override == IconOverride.Custom) customFile(app.key).takeIf { it.exists() }?.let { f ->
            android.graphics.BitmapFactory.decodeFile(f.path)?.let { return it.scale(s, s) }
        }
        if (override == IconOverride.Auto) pack?.let { packDrawable(it, app) }?.let { p -> return drawPlain(p, s) }
        val icon = lazy { app.info.getIcon(0) }
        val redrawn = override == IconOverride.Monogram || override == IconOverride.Glyph || (override != IconOverride.Original && style != IconStyle.System)
        // Each app's own colours: read from its icon, for every icon Zpic draws itself rather than shows as it is.
        val cc = if (d.colours == IconColourSource.App && redrawn) ownColoursOf(icon.value, s, c) else c
        val drawn = when {
            override == IconOverride.Monogram -> monogram(label, s, cc, cc.tonalBg, cc.tonalFg, d)
            override == IconOverride.Original -> full(icon.value, s, c)
            // "Logo in theme colour" for this app: its logo, always, even under a style that wouldn't draw one or
            // where it looks like a picture. It's how a misjudged icon is put right.
            override == IconOverride.Glyph -> themed(icon.value, label, if (style == IconStyle.System || style == IconStyle.Monogram) IconStyle.Tonal else style, s, cc, tintPictures, forceLogo = true, d = d)
            style == IconStyle.Monogram -> monogram(label, s, cc, cc.tonalBg, cc.tonalFg, d)
            style == IconStyle.System -> full(icon.value, s, c)
            else -> themed(icon.value, label, style, s, cc, tintPictures, d = d)
        }
        // Glyph-only icons have no plate to shine on or grain.
        val plated = override == IconOverride.Monogram || override == IconOverride.Original || style != IconStyle.Ghost
        return if (plated) finish(drawn, d) else drawn
    }

    /** This app's colours, from the colour its icon is known by; the theme's for an icon with next to no colour. */
    private fun ownColoursOf(icon: Drawable, s: Int, c: IconColors): IconColors {
        val side = minOf(s, 96)
        val look = if (icon is AdaptiveIconDrawable) full(icon, side, c) else drawPlain(icon, side)
        return dominantColour(pixels(look))?.let { ownIconColours(it, c) } ?: c
    }

    /** The plate, filled flat, in a soft diagonal gradient, or in a swirl round its middle, all from [bg]. */
    private fun fillPlate(canvas: Canvas, bg: Int, s: Int, fill: IconFill) {
        if (Color.alpha(bg) == 0) return
        val f = s.toFloat()
        val shader = when (fill) {
            IconFill.Flat -> { canvas.drawColor(bg); return }
            IconFill.Gradient -> android.graphics.LinearGradient(0f, 0f, f, f, mixArgb(bg, Color.WHITE, .22f), mixArgb(bg, Color.BLACK, .18f), android.graphics.Shader.TileMode.CLAMP)
            IconFill.Swirl -> android.graphics.SweepGradient(f / 2f, f / 2f, intArrayOf(bg, mixArgb(bg, Color.WHITE, .26f), bg, mixArgb(bg, Color.BLACK, .16f), bg), null)
        }
        canvas.drawRect(0f, 0f, f, f, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.shader = shader })
    }

    /** A soft shadow under a logo drawn by [m], a little below it. */
    private fun drawLogoShadow(canvas: Canvas, logo: Bitmap, s: Int, m: android.graphics.Matrix) {
        val alpha = logo.extractAlpha()
        val paint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(90, 0, 0, 0)
            maskFilter = android.graphics.BlurMaskFilter(maxOf(1f, s * .035f), android.graphics.BlurMaskFilter.Blur.NORMAL)
        }
        canvas.drawBitmap(alpha, android.graphics.Matrix(m).apply { postTranslate(0f, s * .03f) }, paint)
    }

    /** The effects over a plated icon: a soft shine from its top left, and fine grain. */
    private fun finish(src: Bitmap, d: IconDesign): Bitmap {
        if (!d.shine && !d.grain) return src
        val out = if (src.isMutable) src else src.copy(Bitmap.Config.ARGB_8888, true)
        val s = out.width
        if (d.shine) {
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = android.graphics.RadialGradient(s * .3f, s * .16f, s * .85f, intArrayOf(Color.argb(92, 255, 255, 255), Color.argb(0, 255, 255, 255)), null, android.graphics.Shader.TileMode.CLAMP)
                // Only over what's drawn: the shine stays inside the icon.
                xfermode = android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.SRC_ATOP)
            }
            Canvas(out).drawRect(0f, 0f, s.toFloat(), s.toFloat(), paint)
        }
        if (d.grain) {
            val px = pixels(out)
            for (i in px.indices) {
                val p = px[i]
                if (p ushr 24 == 0) continue
                // The same grain every time for the same pixel, so a redraw doesn't shimmer.
                val n = (((i * 1103515245 + 12345) ushr 16) and 0x7fff) % 21 - 10
                px[i] = Color.argb(p ushr 24, (Color.red(p) + n).coerceIn(0, 255), (Color.green(p) + n).coerceIn(0, 255), (Color.blue(p) + n).coerceIn(0, 255))
            }
            out.setPixels(px, 0, s, 0, 0, s, s)
        }
        return out
    }

    /** Full-bleed square; the UI clips it to the chosen shape, which is what makes shapes morphable. */
    private fun full(icon: Drawable, s: Int, c: IconColors): Bitmap {
        val out = createBitmap(s, s)
        val canvas = Canvas(out)
        if (icon is AdaptiveIconDrawable) {
            icon.background?.let { drawLayer(canvas, it, s) }
            icon.foreground?.let { drawLayer(canvas, it, s) }
        } else {
            canvas.drawColor(c.surfaceBg)
            drawInset(canvas, icon, s, 0.68f)
        }
        return out
    }

    private fun pixels(b: Bitmap): IntArray = IntArray(b.width * b.height).also { b.getPixels(it, 0, b.width, 0, 0, b.width, b.height) }

    private fun themed(icon: Drawable, label: String, style: IconStyle, s: Int, c: IconColors, tintPictures: Boolean, forceLogo: Boolean = false, d: IconDesign = IconDesign()): Bitmap {
        val (bg, fg) = when (style) {
            IconStyle.Surface -> c.surfaceBg to c.surfaceFg
            IconStyle.Ghost -> Color.TRANSPARENT to c.ghostFg
            IconStyle.TwoTone -> c.duoBg to c.duoA
            else -> c.tonalBg to c.tonalFg
        }
        val out = createBitmap(s, s)
        val canvas = Canvas(out)
        // The app's own one-colour icon, when it's a real shape. Some apps ship their full-colour picture as it,
        // which painted in one colour is a blank plate (Rapido, Classroom): that one is passed over.
        val mono = (if (Build.VERSION.SDK_INT >= 33) (icon as? AdaptiveIconDrawable)?.monochrome else null)?.let { one ->
            val m = one.mutate()
            m.colorFilter = BlendModeColorFilter(fg, BlendMode.SRC_IN)
            val drawn = createBitmap(s, s).also { drawLayer(Canvas(it), m, s) }
            m.colorFilter = null
            drawn.takeUnless { val px = pixels(it); for (i in px.indices) px[i] = px[i] ushr 24; Glyph.isBlank(px, s) }
        }
        val logo: Bitmap
        if (mono != null) logo = mono
        else {
            // A picture (game art, a photo) has no one shape to draw in a single ink: it's shown as itself instead,
            // in the theme's colours or its own, rather than as a blob traced out of it.
            val adaptive = icon is AdaptiveIconDrawable
            val look = if (adaptive) full(icon, s, c) else drawPlain(icon, s)
            if (!forceLogo && Glyph.isPicture(pixels(look), s)) {
                val shown = if (adaptive) look else full(icon, s, c)
                val art = if (tintPictures) duotone(shown, style, c) else shown
                // Ghost icons aren't clipped to a shape, so a picture brings its own round edge.
                return if (style == IconStyle.Ghost) rounded(art) else art
            }
            logo = derivedGlyph(icon, s, fg) ?: return monogram(label, s, c, bg, fg, d)
        }
        fillPlate(canvas, bg, s, d.fill)
        val m = android.graphics.Matrix().apply { postScale(d.logoScale, d.logoScale, s / 2f, s / 2f) }
        // The shadow under the logo, outside the two-tone layer so its gradient never paints the shadow.
        if (d.shadow) drawLogoShadow(canvas, logo, s, m)
        // Two-tone paints the glyph on its own layer, so the gradient touches only the logo.
        val layer = if (style == IconStyle.TwoTone) canvas.saveLayer(null, null) else -1
        canvas.drawBitmap(logo, m, Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG))
        if (layer >= 0) {
            val paint = Paint().apply {
                shader = android.graphics.LinearGradient(0f, 0f, s.toFloat(), s.toFloat(), c.duoA, c.duoB, android.graphics.Shader.TileMode.CLAMP)
                xfermode = android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.SRC_IN)
            }
            canvas.drawRect(0f, 0f, s.toFloat(), s.toFloat(), paint)
            canvas.restoreToCount(layer)
        }
        return out
    }

    /**
     * A picture in two of the theme's colours: its shadows in the darker, its highlights in the lighter, its contrast
     * stretched so the detail reads. It keeps every shape of the original and still sits with the other icons.
     */
    private fun duotone(src: Bitmap, style: IconStyle, c: IconColors): Bitmap {
        val (one, two) = when (style) {
            IconStyle.Surface -> c.surfaceBg to c.surfaceFg
            IconStyle.TwoTone -> c.duoBg to c.duoA
            IconStyle.Ghost -> androidx.core.graphics.ColorUtils.setAlphaComponent(c.ghostFg, 110) to c.ghostFg
            else -> c.tonalBg to c.tonalFg
        }
        val oneDark = androidx.core.graphics.ColorUtils.calculateLuminance(one or (255 shl 24)) <= androidx.core.graphics.ColorUtils.calculateLuminance(two or (255 shl 24))
        val dark = if (oneDark) one else two; val light = if (oneDark) two else one
        val s = src.width
        val px = pixels(src)
        fun luma(p: Int) = (Color.red(p) * 299 + Color.green(p) * 587 + Color.blue(p) * 114) / 1000
        val hist = IntArray(256); var n = 0
        for (p in px) if ((p ushr 24) > 128) { hist[luma(p)]++; n++ }
        fun at(q: Float): Int { var acc = 0; for (i in 0..255) { acc += hist[i]; if (acc >= n * q) return i }; return 255 }
        val lo = at(.03f); val hi = maxOf(at(.97f), lo + 1)
        val out = IntArray(px.size) { i ->
            val p = px[i]
            val t = ((luma(p) - lo).toFloat() / (hi - lo)).coerceIn(0f, 1f)
            val mixed = androidx.core.graphics.ColorUtils.blendARGB(dark, light, t)
            Color.argb((p ushr 24) * Color.alpha(mixed) / 255, Color.red(mixed), Color.green(mixed), Color.blue(mixed))
        }
        return createBitmap(s, s).also { it.setPixels(out, 0, s, 0, 0, s, s) }
    }

    /** Cut to a circle a little inside its square, for icons drawn without a shape of their own. */
    private fun rounded(src: Bitmap): Bitmap {
        val s = src.width
        val out = createBitmap(s, s)
        val canvas = Canvas(out)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        canvas.drawCircle(s / 2f, s / 2f, s * .44f, paint)
        paint.xfermode = android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.SRC_IN)
        canvas.drawBitmap(src, 0f, 0f, paint)
        return out
    }

    /**
     * Draws logos the way Zpic did before the tonal key (from the foreground's outline, cut at hard lines), for the
     * before-and-after sheet only. Changing it empties the cache.
     */
    internal var legacyGlyphs = false
        set(v) { field = v; cache.evictAll() }

    /** The icon as it's seen, background and foreground together, for the tonal key to read. */
    private fun seen(icon: Drawable, s: Int): IntArray {
        val out = createBitmap(s, s)
        val canvas = Canvas(out)
        if (icon is AdaptiveIconDrawable) {
            icon.background?.let { drawLayer(canvas, it, s) }
            icon.foreground?.let { drawLayer(canvas, it, s) }
        } else drawInset(canvas, icon, s, 0.8f)
        return pixels(out)
    }

    /** The logo [icon] would be drawn with, in [ink]: for the before-and-after sheet, which also draws made-up icons. */
    internal fun glyphFor(icon: Drawable, s: Int, ink: Int): Bitmap? = derivedGlyph(icon, s, ink)

    /** The icon's own background layer alone, where it has one, for the tonal key to read each pixel against. */
    private fun behind(icon: Drawable, s: Int): IntArray? {
        val bg = (icon as? AdaptiveIconDrawable)?.background ?: return null
        return pixels(createBitmap(s, s).also { drawLayer(Canvas(it), bg, s) })
    }

    /** Null when the icon has no honest glyph; the caller then uses a monogram, never a blank plate. */
    private fun derivedGlyph(icon: Drawable, s: Int, ink: Int): Bitmap? {
        // The tonal key first; the old outline-based way where it finds nothing honest.
        val keyed = if (legacyGlyphs) null else Glyph.keyedGlyph(seen(icon, s), s, behind(icon, s))
        val alpha = keyed ?: outlineGlyph(icon, s) ?: return null
        return settled(alpha, s, ink)
    }

    /** The logo from the foreground's outline, cut at hard lines: how Zpic drew logos before the tonal key. */
    private fun outlineGlyph(icon: Drawable, s: Int): IntArray? {
        val src = createBitmap(s, s)
        val canvas = Canvas(src)
        if (icon is AdaptiveIconDrawable) {
            // Foreground first: its own alpha is the cleanest outline. PNG-based apps often leave it empty.
            val fg = icon.foreground
            if (fg != null) drawLayer(canvas, fg, s)
            val px = IntArray(s * s)
            src.getPixels(px, 0, s, 0, 0, s, s)
            if (px.count { (it ushr 24) > 200 } > s * s * 0.9f || fg == null) icon.background?.let { bg ->
                canvas.drawColor(Color.TRANSPARENT, android.graphics.PorterDuff.Mode.CLEAR)
                drawLayer(canvas, bg, s)
                fg?.let { drawLayer(canvas, it, s) }
            }
        } else drawInset(canvas, icon, s, 0.8f)

        val px = IntArray(s * s)
        src.getPixels(px, 0, s, 0, 0, s, s)
        return Glyph.extract(px, s)
    }

    /** A logo's alpha mask in [ink], settled to the size and place every logo takes on its plate. */
    private fun settled(alpha: IntArray, s: Int, ink: Int): Bitmap? {
        val r = Color.red(ink); val g = Color.green(ink); val b = Color.blue(ink)
        val mapped = IntArray(alpha.size) { Color.argb(alpha[it], r, g, b) }
        val glyph = createBitmap(s, s).also { it.setPixels(mapped, 0, s, 0, 0, s, s) }
        val box = Glyph.bounds(alpha, s) ?: return null
        // Logos come at any size on their plates; settle them all to the same optical size. Sizing by area, not the
        // longest side, keeps a wide wordmark from shrinking to a sliver, while it still never runs past the plate.
        val out = createBitmap(s, s)
        val w = box[2] - box[0] + 1; val h = box[3] - box[1] + 1
        val scale = minOf(s * 0.54f / kotlin.math.sqrt((w * h).toFloat()), s * 0.72f / maxOf(w, h), s * 0.62f / minOf(w, h))
        // Centred by eye: between the box's middle and the logo's weight.
        val (cx, cy) = Glyph.opticalCenter(alpha, s) ?: ((box[0] + box[2] + 1) / 2f to (box[1] + box[3] + 1) / 2f)
        val m = android.graphics.Matrix().apply {
            postTranslate(-cx, -cy); postScale(scale, scale); postTranslate(s / 2f, s / 2f)
        }
        Canvas(out).drawBitmap(glyph, m, Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG))
        return out
    }

    private fun drawLayer(canvas: Canvas, d: Drawable, s: Int) {
        // Same outset AdaptiveIconDrawable uses, so the 72dp safe zone lands inside the clip.
        val o = s / 4
        d.setBounds(-o, -o, s + o, s + o)
        d.draw(canvas)
    }

    private fun drawInset(canvas: Canvas, d: Drawable, s: Int, scale: Float) {
        val side = (s * scale).toInt()
        val at = (s - side) / 2
        d.setBounds(at, at, at + side, at + side)
        d.draw(canvas)
    }

    private fun drawPlain(d: Drawable, s: Int): Bitmap {
        val out = createBitmap(s, s)
        d.setBounds(0, 0, s, s)
        d.draw(Canvas(out))
        return out
    }

    private fun monogram(label: String, s: Int, c: IconColors, bg: Int, fg: Int, d: IconDesign = IconDesign()): Bitmap {
        val out = createBitmap(s, s)
        val canvas = Canvas(out)
        fillPlate(canvas, bg, s, d.fill)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = fg
            textSize = s * 0.44f * d.logoScale
            if (d.shadow) setShadowLayer(maxOf(1f, s * .035f), 0f, s * .03f, Color.argb(90, 0, 0, 0))
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        }
        // The first letter or digit, accents folded: "1Password" reads 1 and "Ádobe" reads A.
        val letter = java.text.Normalizer.normalize(label, java.text.Normalizer.Form.NFD).firstOrNull { it.isLetterOrDigit() }?.uppercase() ?: "•"
        canvas.drawText(letter, s / 2f, s / 2f - (paint.ascent() + paint.descent()) / 2, paint)
        return out
    }

    // Icon packs name their drawables in their appfilter, so they can only be found by name.
    @android.annotation.SuppressLint("DiscouragedApi")
    /** Whether the icon pack has its own icon for this app. Read in the background: the pack's list is a file to parse. */
    suspend fun packCovers(pack: String, app: AppEntry): Boolean = withContext(Dispatchers.Default) {
        packDrawable(pack, app) != null
    }.also { covered["$pack|${app.key}|${app.installPath}"] = it }

    /** What [packCovers] last found, without waiting; null if it hasn't been asked yet. */
    fun peekCovers(pack: String, app: AppEntry): Boolean? = covered["$pack|${app.key}|${app.installPath}"]
    private val covered = java.util.concurrent.ConcurrentHashMap<String, Boolean>()

    /**
     * [pkg] was installed or updated. If it's an icon pack Zpic has read, its list and icons are read again, so the
     * icons it newly covers or redrew show now, not only once Zpic restarts. Any other package changes nothing here.
     */
    fun packChanged(pkg: String) {
        val read = packs.remove(pkg) != null
        val seen = covered.keys.removeIf { it.startsWith("$pkg|") }
        packStamps.remove(pkg)
        if (read || seen) { cache.evictAll(); customVersion.value++ }
    }

    // Icon packs name their icons in a list of their own, so they can only be found by name.
    @android.annotation.SuppressLint("DiscouragedApi")
    private fun packDrawable(pack: String, app: AppEntry): Drawable? = runCatching {
        val map = packs[pack] ?: readAppFilter(pack).also { packs.putIfAbsent(pack, it) }
        val name = map["${app.component.packageName}/${app.component.className}"] ?: return null
        val res = context.packageManager.getResourcesForApplication(pack)
        val id = res.getIdentifier(name, "drawable", pack)
        if (id == 0) null else res.getDrawable(id, null)
    }.getOrNull()

    private fun readAppFilter(pack: String): Map<String, String> {
        val res = context.packageManager.getResourcesForApplication(pack)
        val (parser, closer) = appFilterParser(res, pack) ?: return emptyMap()
        val out = HashMap<String, String>()
        closer.use {
            while (parser.eventType != XmlPullParser.END_DOCUMENT) {
                if (parser.eventType == XmlPullParser.START_TAG && parser.name == "item") {
                    val comp = parser.getAttributeValue(null, "component")
                    val draw = parser.getAttributeValue(null, "drawable")
                    if (comp != null && draw != null) {
                        out[comp.removePrefix("ComponentInfo{").removeSuffix("}")] = draw
                    }
                }
                parser.next()
            }
        }
        return out
    }

    /** The pack's appfilter, from its resources or its assets, with what has to be closed once it's read. */
    @android.annotation.SuppressLint("DiscouragedApi")
    private fun appFilterParser(res: Resources, pack: String): Pair<XmlPullParser, java.io.Closeable>? {
        val id = res.getIdentifier("appfilter", "xml", pack)
        if (id != 0) return res.getXml(id).let { it to java.io.Closeable { it.close() } }
        return runCatching {
            val stream = res.assets.open("appfilter.xml")
            android.util.Xml.newPullParser().apply { setInput(stream, "utf-8") } to stream
        }.getOrNull()
    }

    fun pxFor(dp: Int): Int = min((dp * context.resources.displayMetrics.density).toInt(), 256)
}
