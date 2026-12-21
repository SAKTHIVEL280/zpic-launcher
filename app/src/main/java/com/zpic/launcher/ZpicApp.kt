package com.zpic.launcher

import android.app.Application
import com.zpic.launcher.ui.ZpicWidgetHost
import com.zpic.launcher.data.AppRepository
import com.zpic.launcher.data.HomeArrangement
import com.zpic.launcher.data.WidgetBindings
import com.zpic.launcher.data.SettingsRepo
import com.zpic.launcher.icons.IconEngine
import com.zpic.launcher.system.WallpaperController
import com.zpic.launcher.system.WallpaperState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

class ZpicApp : Application() {
    // Android asking for memory: Zpic gives back what it can draw again, so it's less often closed in the background
    // and home comes back whole rather than rebuilt with icons popping in.
    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= android.content.ComponentCallbacks2.TRIM_MEMORY_BACKGROUND) {
            com.zpic.launcher.system.Scenes.forget()
            icons.trim(all = level >= android.content.ComponentCallbacks2.TRIM_MEMORY_MODERATE)
        }
    }

    override fun onCreate() {
        super.onCreate()
        // Where the lit wallpapers keep their rendered frames, shared by the moving wallpaper and the picker.
        com.zpic.launcher.system.Scenes.store = java.io.File(cacheDir, "scenes")
    }

    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    val settings by lazy { SettingsRepo(this, scope) }
    val apps by lazy {
        AppRepository(this, scope).also { repo ->
            // An uninstalled app leaves no empty cell, folder slot or dock place behind.
            repo.onUpdated = { pkg -> icons.packChanged(pkg) }
            repo.onUninstalled = { pkg, serial -> home.forgetApps { key -> key.substringBefore('/') == pkg && key.endsWith("#$serial") } }
            // What the callbacks miss: an app that switched its launcher entry (a new icon, a renamed activity), a deleted
            // work profile, apps removed while Zpic wasn't running. Otherwise each leaves an empty cell nobody can tap.
            repo.onListed = { list ->
                val changes = com.zpic.launcher.data.appKeyChanges(home.usedAppKeys(), list.map { it.key }, repo::isGone, home.homeAppKeys())
                if (changes.isNotEmpty()) android.os.Handler(android.os.Looper.getMainLooper()).post { home.rekeyApps(changes) }
            }
        }
    }
    val icons by lazy { IconEngine(this) }
    val wallpaper by lazy {
        WallpaperController(this, { seed -> settings.update { it.copy(wallpaperSeed = seed) } }, { luma -> settings.update { it.copy(wallLuma = luma) } })
    }
    /** The wallpaper on screen, watched once for every screen that needs it. */
    val wallpaperState by lazy { WallpaperState(this, wallpaper, scope) }
    val widgetHost by lazy { ZpicWidgetHost(this) }
    /** New versions of Zpic, from its GitHub releases. */
    val updater by lazy {
        com.zpic.launcher.system.Updater(this, scope, { settings.settings.value }) { settings.update { it.copy(betaUpdates = true) } }
    }
    /** Every change to the home screen goes through this. */
    val home by lazy { HomeArrangement(settings, WidgetBindings { id -> runCatching { widgetHost.deleteAppWidgetId(id) } }) }
}
