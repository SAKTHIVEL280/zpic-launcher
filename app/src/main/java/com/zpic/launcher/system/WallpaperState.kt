package com.zpic.launcher.system

import android.app.WallpaperColors
import android.app.WallpaperManager
import android.content.Context
import android.os.Build
import android.os.Handler
import android.os.Looper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.StateFlow

/** Relative luminance of the dark ink Zpic uses on light wallpapers. */
private const val DARK_INK_LUMINANCE = .0115f

/** What's known about the home wallpaper on screen now. [id] is the system's id for it, or -2 if unreadable. */
data class WallpaperFacts(
    val id: Int = -2,
    /** Its most colourful main colour, if the phone reports one. */
    val accent: Int? = null,
    /** The system's own whole-image hint that dark text reads better on it. */
    val supportsDarkText: Boolean = false,
    /** Relative luminance of its primary colour. */
    val primaryLuminance: Float? = null,
)

/** The brightness map Zpic measured, but only while it still belongs to the wallpaper on screen. */
fun WallpaperFacts.measured(luma: WallLuma?): WallLuma? = luma?.takeIf { it.valid && it.id == id && id >= 0 }

/** True while the wallpaper is light enough that dark text reads better, after the home screen's [dim]. */
fun WallpaperFacts.isLight(dim: Float, luma: WallLuma?): Boolean {
    // A wallpaper Zpic measured itself beats the system's whole-image hint: decide from the actual pixels.
    measured(luma)?.let { m ->
        val avg = m.mean.average().toFloat() * (1f - dim)
        return contrast(DARK_INK_LUMINANCE, avg) > contrast(1f, avg)
    }
    return supportsDarkText && dim < .2f
}

/**
 * How much protection text likely needs on a wallpaper Zpic didn't measure, from the colour the system reports.
 * Mid-tones are the trouble spot, where neither white nor dark text has enough contrast.
 */
fun WallpaperFacts.protection(): Float {
    val l = primaryLuminance ?: return 0f
    val best = maxOf(contrast(1f, l), contrast(DARK_INK_LUMINANCE, l))
    return ((4.5f - best) / 3f).coerceIn(0f, .6f)
}

/**
 * Watches the wallpaper once for the whole app. Some phones skip the change callback, so [refresh] is also
 * called whenever a Zpic screen comes back. The first read is done at once, so the first frame already has the
 * right text colour; later reads run off the main thread, since the fallback for the accent decodes the image.
 */
class WallpaperState(context: Context, private val controller: WallpaperController, private val scope: CoroutineScope) {
    private val manager = WallpaperManager.getInstance(context)
    private val state = MutableStateFlow(read(full = false))
    val facts: StateFlow<WallpaperFacts> = state
    private var job: Job? = null

    init {
        manager.addOnColorsChangedListener({ _, _ -> refresh() }, Handler(Looper.getMainLooper()))
        refresh()
    }

    /** Reads the wallpaper again in the background; a newer read replaces one still running. */
    fun refresh() {
        job?.cancel()
        job = scope.launch(Dispatchers.IO) {
            val next = read(full = true)
            ensureActive()
            state.value = next
        }
    }

    /** [full] also tries the slow sources for the accent, down to the wallpaper image itself. */
    private fun read(full: Boolean): WallpaperFacts {
        val colors: WallpaperColors? = runCatching { manager.getWallpaperColors(WallpaperManager.FLAG_SYSTEM) }.getOrNull()
        return WallpaperFacts(
            id = runCatching { manager.getWallpaperId(WallpaperManager.FLAG_SYSTEM) }.getOrDefault(-2),
            accent = if (full) controller.currentAccent() else colors?.let(::accentOf),
            supportsDarkText = colors != null && Build.VERSION.SDK_INT >= 31 && colors.colorHints and WallpaperColors.HINT_SUPPORTS_DARK_TEXT != 0,
            primaryLuminance = colors?.primaryColor?.luminance(),
        )
    }
}
