package com.zpic.launcher.ui.settings

import com.zpic.launcher.data.ClockStyle
import com.zpic.launcher.data.DockStyle
import com.zpic.launcher.data.DrawerMode
import com.zpic.launcher.data.FavStyle
import com.zpic.launcher.data.HomeKind
import com.zpic.launcher.data.IconStyle
import com.zpic.launcher.data.MotionLevel
import com.zpic.launcher.data.PagesReturnMode
import com.zpic.launcher.data.Palette
import com.zpic.launcher.data.Settings
import com.zpic.launcher.data.colours
import com.zpic.launcher.data.gridOf
import com.zpic.launcher.data.pagesCompact

/**
 * What makes a settings row show, written once: the check its page makes ([invoke]) and the words search says it in
 * ([says]). The row and its search entry both name the same rule, so what search says can't drift from what the page
 * does. A rule with no check ([holds] null) depends on more than the settings (a fold being open) and is only said.
 */
internal class ShownWhen(val says: String, private val holds: ((Settings) -> Boolean)? = null) {
    /** Whether the row shows with [s]; true for a rule with no check. */
    operator fun invoke(s: Settings): Boolean = holds?.invoke(s) ?: true

    /** Whether the row is hidden with [s] now, so search should say what shows it. A rule with no check always says. */
    fun hides(s: Settings): Boolean = holds?.invoke(s)?.not() ?: true
}

/** Every condition a settings row shows under. Named for what's true when the row shows. */
internal object Shown {
    // Look and feel
    val OwnColour = ShownWhen("Colour source is My own colour") { it.palette == Palette.Custom }
    val NotPureBlack = ShownWhen("Pure black is off") { !it.pureBlack }
    val ColourPicked = ShownWhen("you've picked a colour") { s -> s.colours().isNotEmpty() || s.darkColours != null || gridOf(s).any { it.tint != null || it.bg != null } }
    val Moving = ShownWhen("Motion isn't Reduced") { it.motion != MotionLevel.Reduced }
    val Bouncy = ShownWhen("Motion is Expressive") { it.motion == MotionLevel.Expressive }
    val PressDepth = ShownWhen("Press feedback is on and Motion isn't Reduced") { it.motionPress && Moving(it) }
    val Haptics = ShownWhen("Haptics is on") { it.haptics }

    // Home screen and its dock
    val Dock = ShownWhen("the dock is on and has apps") { it.showDock && it.dock.isNotEmpty() }
    val DockBackground = ShownWhen("the dock is on and has a background") { Dock(it) && it.dockStyle != DockStyle.Plain }
    val HomeLabels = ShownWhen("App labels is on") { it.homeLabels }
    val PinnedBoth = ShownWhen("Show as is Both") { it.favStyle == FavStyle.IconText }
    val PinnedIcons = ShownWhen("Show as is Icons") { it.favStyle == FavStyle.Icons }
    val Pinned = ShownWhen("you have pinned apps") { it.favorites.isNotEmpty() }

    // Clock
    val Entrance = ShownWhen("Entrance is on") { it.clockIntro }
    val DigitalClock = ShownWhen("a digital clock style is chosen") { it.clock != ClockStyle.Analog && it.clock != ClockStyle.Words }
    val Date = ShownWhen("Date is on") { it.showDate }

    // App pages
    val Rail = ShownWhen("App page is names or icons") { it.drawerMode == DrawerMode.Text || it.drawerMode == DrawerMode.Icons }
    val Groups = ShownWhen("App page is Smart groups") { it.drawerMode == DrawerMode.Groups }
    val Field = ShownWhen("App page is Orbit, Cloud, Globe or Current") { it.drawerMode == DrawerMode.Orbit || it.drawerMode == DrawerMode.Cloud || it.drawerMode == DrawerMode.Globe || it.drawerMode == DrawerMode.Current }
    val CompactPages = ShownWhen("the app pages open compact") { it.pagesCompact }
    val CustomPages = ShownWhen("App page is Custom pages") { it.drawerMode == DrawerMode.Custom }
    val NamesOnly = ShownWhen("App page is names only") { it.drawerMode == DrawerMode.Text }
    val PagesShowIcons = ShownWhen("the pages show icons") { it.drawerMode != DrawerMode.Text }
    val BackIfQuick = ShownWhen("Back to the app pages is If quick") { it.pagesReturnMode == PagesReturnMode.Timed }
    val Recents = ShownWhen("Show recent apps is on") { it.suggestions }
    val SearchFold = ShownWhen("More options under Search is open")

    // Icons
    val IconBackground = ShownWhen("Style isn't full colour") { it.iconStyle != IconStyle.System }
    val MatchWidgets = ShownWhen("Style isn't full colour or glyph only") { it.iconStyle != IconStyle.System && it.iconStyle != IconStyle.Ghost }
    val GlyphOnly = ShownWhen("Style is Glyph only") { it.iconStyle == IconStyle.Ghost }
    val TintDetailed = ShownWhen("the icon style isn't Full colour or Monogram") { it.iconStyle != IconStyle.System && it.iconStyle != IconStyle.Monogram }
    val Plate = ShownWhen("Style isn't glyph only") { it.iconStyle != IconStyle.Ghost }

    // Gestures
    val GestureMotion = ShownWhen("Show what a gesture will do or Home follows your finger is on") { it.gestureHints || it.motionGestures }

    // Notifications and the island
    val Shelf = ShownWhen("the shelf is on home") { s -> gridOf(s).any { it.kind == HomeKind.Shelf } }
    val Island = ShownWhen("the island is on") { it.island }
    val LiveActivity = ShownWhen("the island and Live activity are on") { it.island && it.islandLive }
}

/** The line under a search result: its page, and what shows its row while that row is hidden. */
internal fun resultLine(e: SettingEntry, s: Settings): String =
    e.shownWhen?.takeIf { it.hides(s) }?.let { "${e.page} · shows when ${it.says}" } ?: e.page
