package com.zpic.launcher.system

import android.app.WallpaperManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Build
import androidx.core.graphics.scale
import java.io.File

/*
 * Arranging zooms the home page out into a card, but the system wallpaper behind Zpic can't zoom with it: the card
 * then showed a different part of the wallpaper than the one its items were placed (and coloured) for. Zpic keeps a
 * small copy of the home wallpaper whenever it knows the picture, so the card can show the wallpaper zoomed out too,
 * exactly as it will look once arranging ends.
 */
object WallpaperCopy {
    private const val MAX_EDGE = 1280

    private fun dir(context: Context) = File(context.filesDir, "wallpaper")

    /** Keeps [bitmap], the home wallpaper as shown (already cropped to the screen), for the wallpaper [id]. */
    fun save(context: Context, id: Int, bitmap: Bitmap) {
        if (id < 0) return
        runCatching {
            val d = dir(context).apply { mkdirs() }
            val scale = (MAX_EDGE.toFloat() / maxOf(bitmap.width, bitmap.height)).coerceAtMost(1f)
            val small = if (scale < 1f) bitmap.scale((bitmap.width * scale).toInt().coerceAtLeast(1), (bitmap.height * scale).toInt().coerceAtLeast(1)) else bitmap
            val tmp = File(d, "home.tmp")
            tmp.outputStream().use {
                @Suppress("DEPRECATION")
                val format = if (Build.VERSION.SDK_INT >= 30) Bitmap.CompressFormat.WEBP_LOSSY else Bitmap.CompressFormat.WEBP
                small.compress(format, 88, it)
            }
            if (small !== bitmap) small.recycle()
            d.listFiles()?.filter { it.name.startsWith("home-") }?.forEach { it.delete() }
            tmp.renameTo(File(d, "home-$id.webp"))
        }
    }

    /**
     * The home wallpaper's picture if Zpic knows it for the wallpaper on screen now ([id]), else null. Falls back to
     * reading a still wallpaper from the system, which only some phones allow. Call off the main thread.
     */
    @android.annotation.SuppressLint("MissingPermission")
    fun load(context: Context, id: Int): Bitmap? {
        if (id < 0) return null
        val opts = BitmapFactory.Options().apply { inPreferredConfig = Bitmap.Config.RGB_565 }
        File(dir(context), "home-$id.webp").takeIf { it.exists() }?.let { f ->
            runCatching { BitmapFactory.decodeFile(f.path, opts) }.getOrNull()?.let { return it }
        }
        // Not one Zpic set: a still wallpaper may still be readable. A moving one from another app never is.
        val manager = WallpaperManager.getInstance(context)
        if (runCatching { manager.wallpaperInfo }.getOrNull() != null) return null
        val read = runCatching { (manager.drawable as? android.graphics.drawable.BitmapDrawable)?.bitmap }.getOrNull() ?: return null
        val m = context.resources.displayMetrics
        val w = minOf(m.widthPixels, m.heightPixels); val h = maxOf(m.widthPixels, m.heightPixels)
        // The system centre-crops a still wallpaper to the screen; do the same, so the copy lines up.
        val s = maxOf(w.toFloat() / read.width, h.toFloat() / read.height)
        val cw = (w / s).toInt().coerceIn(1, read.width); val ch = (h / s).toInt().coerceIn(1, read.height)
        val crop = runCatching { Bitmap.createBitmap(read, (read.width - cw) / 2, (read.height - ch) / 2, cw, ch) }.getOrNull() ?: return null
        save(context, id, crop)
        val scale = (MAX_EDGE.toFloat() / maxOf(cw, ch)).coerceAtMost(1f)
        return if (scale < 1f) crop.scale((cw * scale).toInt().coerceAtLeast(1), (ch * scale).toInt().coerceAtLeast(1)) else crop
    }
}
