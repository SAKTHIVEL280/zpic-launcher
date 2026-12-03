package com.zpic.launcher.data

import java.util.Calendar

/** The places an app can be shown. */
enum class Surface {
    /** The home screen: its app cells, folders, pinned list, dock and shelf. */
    Home,
    /** Every app page: custom pages and smart groups, and the A to Z list. */
    AppPages,
    /** The A to Z list and icon grid, which show drawer folders as folders, so their apps aren't listed again. */
    AppList,
    Search,
    Recents,
    /** Lists for choosing apps: adding to home, the dock. */
    Pickers,
}

/**
 * Which apps show where, from one rule set. A focus mode hides its apps everywhere while it's on. The hidden
 * list takes apps off every app page, search, recents and pickers; the pinned list and dock never hold a
 * hidden app, because hiding takes it off them (see [hideApps]). Apps put on home by hand stay there.
 */
class AppVisibility(private val s: Settings, hour: Int) {
    /** The focus mode on at that hour, if any. */
    val mode: FocusMode? = activeMode(s, hour)
    private val inFolders: Set<String> = s.drawerFolders.flatMapTo(HashSet()) { it.apps }

    fun shows(key: String, on: Surface): Boolean {
        if (mode != null && key in mode.hidden) return false
        if (on == Surface.Home) return true
        if (key in s.hidden) return false
        return on != Surface.AppList || key !in inFolders
    }

    companion object {
        /** Visibility as of the current hour. */
        fun now(s: Settings) = AppVisibility(s, Calendar.getInstance().get(Calendar.HOUR_OF_DAY))
    }
}

/** The items whose app shows on [on]. */
fun <T> List<T>.shownOn(visibility: AppVisibility, on: Surface, key: (T) -> String): List<T> = filter { visibility.shows(key(it), on) }

/** Hides apps: off the app pages and search, and off the pinned list and dock, which only hold apps you can find. */
fun hideApps(s: Settings, keys: Set<String>): Settings = setHidden(s, s.hidden + keys)

/** Makes exactly [keys] the hidden apps, taking any newly hidden ones off the pinned list and dock. */
fun setHidden(s: Settings, keys: Set<String>): Settings {
    val dock = s.dock - keys
    return s.copy(hidden = keys, favorites = s.favorites - keys, dock = dock, showDock = s.showDock && dock.isNotEmpty())
}
