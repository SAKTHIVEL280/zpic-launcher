package com.zpic.launcher.ui.settings

import com.zpic.launcher.ui.title

/**
 * One setting as search knows it: [title] is what results show, [row] how its row on [page] is titled, so
 * opening a result can find and highlight that row. [words] are other names people use for it. [shownWhen] is the rule (see Shown)
 * its row shows under, the same one the row's page checks.
 */
internal data class SettingEntry(
    val title: String, val page: String, val words: String = "", val shownWhen: ShownWhen? = null,
    /** The row's own title on its page, when the result reads better under another name. */
    val row: String = title,
    /**
     * The names of the row's choices, found as words too. Read from the same list the row shows, never retyped, so
     * a choice added to the row (Grow, for the app pages) is found by search without anyone remembering to add it.
     */
    val choices: List<String> = emptyList(),
)

/** What every gesture row can be set to, by the names its choices show. */
private val gestureWords get() = com.zpic.launcher.data.Gesture.entries.map { it.title() }

/** The page indicator's choices, as its row names them. */
internal fun pageDotsName(d: com.zpic.launcher.data.PageDots) = when (d) { com.zpic.launcher.data.PageDots.Dots -> "Dots"; com.zpic.launcher.data.PageDots.Line -> "Line"; com.zpic.launcher.data.PageDots.Hidden -> "Hidden" }

/** The pinned list's looks, as its row names them. */
internal fun favStyleName(f: com.zpic.launcher.data.FavStyle) = when (f) { com.zpic.launcher.data.FavStyle.Text -> "Names"; com.zpic.launcher.data.FavStyle.IconText -> "Both"; com.zpic.launcher.data.FavStyle.Icons -> "Icons" }

internal val settingsIndex: List<SettingEntry> = listOf(
    SettingEntry("Search Zpic's settings", "App pages", "search settings options find customize launcher", shownWhen = Shown.SearchFold),
    SettingEntry("Show every option", "Customize", "all options advanced more simple fewer folded expand show everything"),
    // Look and feel
    SettingEntry("Style", "Look and feel", "blur standard frosted translucent see through surfaces theme look everything"),
    SettingEntry("Widget corners", "Look and feel", "corner radius round square shape widgets all"),
    SettingEntry("Glow strength", "Look and feel", "glow halo rim intensity widgets light"),
    SettingEntry("Widget look", "Look and feel", "all widgets background tonal frosted solid accent vivid glow none default"),
    SettingEntry("Colour source", "Look and feel", "color palette material you accent colorblendr wallpaper colours theme colours"),
    SettingEntry("Hue", "Look and feel", "color custom accent", shownWhen = Shown.OwnColour),
    SettingEntry("Colourfulness", "Look and feel", "color chroma saturation", shownWhen = Shown.OwnColour),
    SettingEntry("Theme", "Look and feel", "dark mode light mode night", shownWhen = Shown.NotPureBlack),
    SettingEntry("Pure black", "Look and feel", "amoled oled dark black theme"),
    SettingEntry("My colour", "Look and feel", "accent custom color pick any colour", shownWhen = Shown.OwnColour),
    SettingEntry("Text on the wallpaper", "Look and feel", "home text colour color labels pinned"),
    SettingEntry("Readability", "Look and feel", "text shadow glow halo readable busy wallpaper eclipse shade behind none", choices = com.zpic.launcher.data.WallText.entries.map { it.title }),
    SettingEntry("Clock colour", "Look and feel", "clock color custom own"),
    SettingEntry("Date and info lines", "Look and feel", "date alarm battery colour color"),
    SettingEntry("Icon background", "Look and feel", "icon colour color tonal surface"),
    SettingEntry("Icon symbol", "Look and feel", "icon colour color glyph"),
    SettingEntry("Dock background", "Look and feel", "dock colour color", shownWhen = Shown.DockBackground),
    SettingEntry("App pages background", "Look and feel", "drawer colour color background"),
    SettingEntry("Separate colours in dark theme", "Look and feel", "dark mode night light theme colours colors"),
    SettingEntry("Save your colours", "Look and feel", "colour set theme preset save colours colors"),
    SettingEntry("Reset all colours", "Look and feel", "colors colours reset default automatic", shownWhen = Shown.ColourPicked, row = "Start fresh"),
    SettingEntry("Dock colour", "Home screen", "dock background colour color", shownWhen = Shown.DockBackground),
    SettingEntry("Background colour", "Icons", "icon colour color background tonal", shownWhen = Shown.IconBackground),
    SettingEntry("Symbol colour", "Icons", "icon colour color glyph symbol", shownWhen = Shown.IconBackground),
    SettingEntry("Background colour", "App pages", "drawer background colour color"),
    SettingEntry("Category chips", "App pages", "category selector filter groups chips tabs smart groups drawer", shownWhen = Shown.Groups),
    SettingEntry("Within", "App pages", "back to the app pages seconds quick time return", shownWhen = Shown.BackIfQuick),
    SettingEntry("Back to the app pages", "App pages", "return come back reopen drawer app pages home seconds mistake accidental"),
    SettingEntry("Typeface", "Look and feel", "font text type light medium casual handwritten cursive small caps typewriter serif mono condensed"),
    SettingEntry("Match widgets", "Icons", "icon background widget colour color same match tonal set", shownWhen = Shown.MatchWidgets),
    SettingEntry("Motion", "Look and feel", "animations reduce motion expressive calm"),
    SettingEntry("Speed", "Look and feel", "animations faster slower animation speed", shownWhen = Shown.Moving),
    SettingEntry("Bounce", "Look and feel", "spring animations wobble overshoot", shownWhen = Shown.Bouncy),
    SettingEntry("Blur behind", "Look and feel", "blur frosted glass background drawer folder backdrop", shownWhen = Shown.Moving),
    SettingEntry("Layout", "Notifications", "shelf row column horizontal vertical layout", shownWhen = Shown.Shelf),
    SettingEntry("Living widgets", "Look and feel", "widget animations ambient moving", shownWhen = Shown.Moving),
    SettingEntry("Settle in on return", "Look and feel", "entrance animation home return", shownWhen = Shown.Moving),
    SettingEntry("Home moves with apps", "Look and feel", "app open close zoom animation return", shownWhen = Shown.Moving),
    SettingEntry("Home pages", "Look and feel", "page transition effect swipe", shownWhen = Shown.Moving, choices = com.zpic.launcher.data.PageEffect.entries.map { it.title }),
    SettingEntry("App pages open by", "Look and feel", "drawer animation open app drawer effect", shownWhen = Shown.Moving, choices = com.zpic.launcher.data.DrawerEffect.entries.map { it.title }),
    SettingEntry("Press feedback", "Look and feel", "press scale sink touch tap animation"),
    SettingEntry("Press depth", "Look and feel", "press scale sink how far", shownWhen = Shown.PressDepth),
    SettingEntry("Pinch in", "Gestures", "pinch zoom two fingers together arrange edit", choices = gestureWords),
    SettingEntry("Pinch out", "Gestures", "pinch zoom two fingers apart spread", choices = gestureWords),
    SettingEntry("Two-finger swipe up", "Gestures", "two fingers swipe up", choices = gestureWords),
    SettingEntry("Two-finger swipe down", "Gestures", "two fingers swipe down", choices = gestureWords),
    SettingEntry("Two-finger swipe left", "Gestures", "two fingers swipe left sideways", choices = gestureWords),
    SettingEntry("Two-finger swipe right", "Gestures", "two fingers swipe right sideways", choices = gestureWords),
    SettingEntry("Show what a gesture will do", "Gestures", "hint label swipe pinch preview gesture feedback"),
    SettingEntry("Animate each gesture", "Gestures", "gesture animation hint each per gesture quiet pinch two finger swipe feedback off", shownWhen = Shown.GestureMotion),
    SettingEntry("Home follows your finger", "Gestures", "swipe follow drag rubber band"),
    SettingEntry("Swipe distance", "Gestures", "sensitivity swipe length threshold"),
    SettingEntry("Haptics", "Look and feel", "vibration vibrate feedback"),
    SettingEntry("Haptic strength", "Look and feel", "vibration intensity", shownWhen = Shown.Haptics),
    // Clock
    SettingEntry("Clock style", "Clock", "stacked inline slim bold dot matrix dots two-tone condensed cards analog words small segment lcd digital rings dial editorial serif column vertical time pixel nothing ios one ui"),
    SettingEntry("Design", "Clock", "clock variant look"),
    SettingEntry("Digits change by", "Clock", "clock animation", choices = com.zpic.launcher.data.ClockMotion.entries.map { it.title }),
    SettingEntry("Entrance", "Clock", "clock animation intro"),
    SettingEntry("Entrance speed", "Clock", "clock animation intro fast slow duration quick", shownWhen = Shown.Entrance),
    SettingEntry("Seconds", "Clock", "clock second hand"),
    SettingEntry("Pulsing separator", "Clock", "colon blink", shownWhen = Shown.DigitalClock),
    SettingEntry("Weight", "Clock", "clock bold thin font look"),
    SettingEntry("Size", "Clock", "clock stretch fill frame height width tall wide resize adaptive shape scale"),
    SettingEntry("Alignment", "Clock", "clock left right centre center position"),
    SettingEntry("Colour", "Clock", "clock color tint custom own"),
    SettingEntry("Typeface", "Clock", "clock font serif mono condensed"),
    SettingEntry("Hour format", "Clock", "12 24 hour time"),
    SettingEntry("Leading zero", "Clock", "07 hour"),
    SettingEntry("AM / PM", "Clock", "am pm"),
    SettingEntry("Date", "Clock", "show date day"),
    SettingEntry("Date format", "Clock", "date style", shownWhen = Shown.Date),
    SettingEntry("Date above the clock", "Clock", "date position", shownWhen = Shown.Date),
    SettingEntry("Next alarm", "Clock", "alarm"),
    SettingEntry("Next calendar event", "Clock", "calendar event agenda"),
    SettingEntry("Battery level", "Clock", "battery percent"),
    // Home screen
    SettingEntry("Starting layout", "Home screen", "preset layout template"),
    SettingEntry("Columns", "Home screen", "home grid size width"),
    SettingEntry("Rows", "Home screen", "home grid size height"),
    SettingEntry("App labels", "Home screen", "home names text under icons"),
    SettingEntry("Label size", "Home screen", "label text size font names bigger smaller", shownWhen = Shown.HomeLabels),
    SettingEntry("Lock layout", "Home screen", "lock home stop moving"),
    SettingEntry("Icon size", "Home screen", "home dock icons bigger smaller"),
    SettingEntry("Hide status bar", "Home screen", "status bar fullscreen"),
    SettingEntry("Page indicator", "Home screen", "pages", choices = com.zpic.launcher.data.PageDots.entries.map(::pageDotsName)),
    SettingEntry("Show dock", "Home screen", "dock bottom apps"),
    SettingEntry("Dock apps", "Home screen", "dock choose edit"),
    SettingEntry("Search button", "Home screen", "dock search button find", shownWhen = Shown.Dock),
    SettingEntry("Music in the dock", "Home screen", "dock music player now playing controls song play pause skip", shownWhen = Shown.Dock),
    SettingEntry("Calendar panel", "Home screen", "dock calendar events agenda panel expand", shownWhen = Shown.Dock),
    SettingEntry("Battery panel", "Home screen", "dock battery charging level panel expand", shownWhen = Shown.Dock),
    SettingEntry("Background", "Home screen", "dock style pill card", shownWhen = Shown.Dock),
    SettingEntry("Today's intention", "Home screen", "intention goal focus text note"),
    SettingEntry("Align", "Home screen", "pinned apps alignment left right"),
    SettingEntry("Show as", "Home screen", "pinned apps text favourites favorites", choices = com.zpic.launcher.data.FavStyle.entries.map(::favStyleName)),
    SettingEntry("Direction", "Home screen", "pinned apps icons horizontal vertical row column across down", choices = com.zpic.launcher.data.FavFlow.entries.map { it.title }, shownWhen = Shown.PinnedIcons),
    SettingEntry("Icon side", "Home screen", "pinned apps icon logo left right side position both", shownWhen = Shown.PinnedBoth),
    SettingEntry("Pinned order", "Home screen", "pinned apps favourites favorites order reorder", shownWhen = Shown.Pinned),
    SettingEntry("Reset home screen", "Home screen", "start over default layout", row = "Start over"),
    // App pages
    SettingEntry("Placement", "App pages", "orbit cloud globe current position high middle low thumb reach", shownWhen = Shown.Field, choices = com.zpic.launcher.data.FieldPlace.entries.map { it.title }),
    SettingEntry("Height", "App pages", "compact half sheet partial full screen size less space peek handle", choices = com.zpic.launcher.data.PagesHeight.entries.map { it.title }),
    SettingEntry("Above the pages", "App pages", "compact top space home clock date above sheet", shownWhen = Shown.CompactPages, choices = com.zpic.launcher.data.PagesAbove.entries.map { it.title }),
    SettingEntry("App page", "App pages", "drawer app list smart groups custom pages icons names orbit rings cloud globe sphere current wave"),
    SettingEntry("A to Z rail", "App pages", "alphabet scroll letters", shownWhen = Shown.Rail),
    SettingEntry("Sort custom pages A to Z", "App pages", "custom pages drag", shownWhen = Shown.CustomPages, row = "Hold and drag an app to any cell"),
    SettingEntry("Text size", "App pages", "drawer font size names", shownWhen = Shown.NamesOnly),
    SettingEntry("Columns", "App pages", "drawer grid icons per row", shownWhen = Shown.PagesShowIcons),
    SettingEntry("Rows", "App pages", "custom pages grid", shownWhen = Shown.CustomPages),
    SettingEntry("Icon size", "App pages", "drawer icons bigger smaller", shownWhen = Shown.PagesShowIcons),
    SettingEntry("Labels", "App pages", "drawer app names under icons", shownWhen = Shown.PagesShowIcons),
    SettingEntry("Background opacity", "App pages", "drawer transparency see through"),
    SettingEntry("Show recent apps", "App pages", "recents suggestions history"),
    SettingEntry("Include apps opened elsewhere", "App pages", "usage access recents", shownWhen = Shown.Recents),
    SettingEntry("Search contacts", "App pages", "people contacts search"),
    SettingEntry("Search bar", "App pages", "search position top bottom"),
    SettingEntry("Open keyboard with apps", "App pages", "keyboard auto search"),
    SettingEntry("Open the only match", "App pages", "auto launch search"),
    SettingEntry("Search app shortcuts", "App pages", "shortcuts search results actions"),
    // Icons
    SettingEntry("Style", "Icons", "icon style tonal monogram themed glyph two-tone"),
    SettingEntry("Glyph colour", "Icons", "icon color white", shownWhen = Shown.GlyphOnly),
    SettingEntry("Shape", "Icons", "icon shape round", choices = com.zpic.launcher.data.IconShape.entries.map { it.title }),
    SettingEntry("Logo size", "Icons", "icon logo symbol glyph scale bigger smaller design studio", shownWhen = Shown.IconBackground),
    SettingEntry("Colours from", "Icons", "icon colour color each app own original design studio", shownWhen = Shown.IconBackground, choices = com.zpic.launcher.data.IconColourSource.entries.map { it.title }),
    SettingEntry("Background fill", "Icons", "icon background plate gradient design studio", shownWhen = Shown.MatchWidgets, choices = com.zpic.launcher.data.IconFill.entries.map { it.title }),
    SettingEntry("Logo shadow", "Icons", "icon logo symbol shadow drop depth design studio", shownWhen = Shown.IconBackground),
    SettingEntry("Shine", "Icons", "icon shine light highlight gloss design studio", shownWhen = Shown.Plate),
    SettingEntry("Edge", "Icons", "icon edge outline stroke ring border bezel design studio", shownWhen = Shown.Plate, choices = com.zpic.launcher.data.IconEdge.entries.map { it.title }),
    SettingEntry("Grain", "Icons", "icon grain texture noise paper design studio", shownWhen = Shown.Plate),
    SettingEntry("Icon pack", "Icons", "icon packs nova theme"),
    // Wallpaper
    SettingEntry("Set wallpapers on", "Wallpaper", "photos apply wallpaper home lock both"),
    SettingEntry("Choose a photo", "Wallpaper", "photos picture image gallery wallpaper", row = "Your photos"),
    SettingEntry("Moving wallpaper", "Wallpaper", "live animated moving unlock lock screen aura dunes desert daybreak mountains horizon planet fold paper forms clay eclipse signal dots designs scenes"),
    SettingEntry("Keep lock screen matched", "Wallpaper", "lock screen wallpaper same"),
    SettingEntry("Dim wallpaper", "Wallpaper", "darken dim brightness"),
    SettingEntry("Join the screen edge", "Notifications", "shelf edge side join melt corner screen", shownWhen = Shown.Shelf),
    SettingEntry("Shelf shape", "Notifications", "shelf shape container icon shape custom", shownWhen = Shown.Shelf, choices = com.zpic.launcher.data.IconShape.entries.map { it.title }),
    SettingEntry("Show the dynamic island", "Dynamic island", "dynamic island camera punch hole notch pill music notifications charging"),
    SettingEntry("Music", "Dynamic island", "island music playing cover progress player", shownWhen = Shown.Island),
    SettingEntry("New notifications", "Dynamic island", "island notification alert peek", shownWhen = Shown.Island),
    SettingEntry("Live activity", "Dynamic island", "island live activity call timer stopwatch navigation directions download progress ongoing", shownWhen = Shown.Island),
    SettingEntry("Battery", "Dynamic island", "island charging battery plug low", shownWhen = Shown.Island),
    SettingEntry("Sound, devices and torch", "Dynamic island", "island silent vibrate ringer torch flashlight do not disturb headphones bluetooth speaker", shownWhen = Shown.Island),
    SettingEntry("Size", "Dynamic island", "island size bigger smaller scale height", shownWhen = Shown.Island),
    SettingEntry("Move left or right", "Dynamic island", "island position nudge align camera lens left right offset", shownWhen = Shown.Island),
    SettingEntry("Move up or down", "Dynamic island", "island position nudge align camera lens up down offset", shownWhen = Shown.Island),
    SettingEntry("Open card width", "Dynamic island", "island card width wide narrow expanded", shownWhen = Shown.Island),
    SettingEntry("Follow Zpic's theme", "Dynamic island", "island theme colour color material you tint black card light dark", shownWhen = Shown.Island),
    SettingEntry("News stays for", "Dynamic island", "island duration how long alert notification time", shownWhen = Shown.Island),
    SettingEntry("Open card closes after", "Dynamic island", "island close timeout card", shownWhen = Shown.Island),
    SettingEntry("Tap opens the app", "Dynamic island", "island tap open app directly", shownWhen = Shown.Island),
    SettingEntry("Over full-screen apps", "Dynamic island", "island full screen video game hide", shownWhen = Shown.Island),
    SettingEntry("Vibrate for news", "Dynamic island", "island haptic vibration vibrate", shownWhen = Shown.Island),
    SettingEntry("Timers and stopwatches", "Dynamic island", "island live timer stopwatch clock", shownWhen = Shown.LiveActivity),
    SettingEntry("Calls", "Dynamic island", "island live call phone timer duration", shownWhen = Shown.LiveActivity),
    SettingEntry("Directions", "Dynamic island", "island live navigation maps route turn", shownWhen = Shown.LiveActivity),
    SettingEntry("Downloads and progress", "Dynamic island", "island live download progress upload", shownWhen = Shown.LiveActivity),
    SettingEntry("Unlock speed", "Wallpaper", "moving wallpaper animation unlock speed fast slow quick reveal duration"),
    // Gestures
    SettingEntry("Swipe up", "Gestures", "gesture apps drawer"),
    SettingEntry("Swipe down", "Gestures", "gesture recents", choices = gestureWords),
    SettingEntry("Swipe left", "Gestures", "gesture", choices = gestureWords),
    SettingEntry("Swipe right", "Gestures", "gesture", choices = gestureWords),
    SettingEntry("Double-tap", "Gestures", "double tap lock screen gesture"),
    // Notifications
    SettingEntry("Show on home screen", "Notifications", "notification shelf"),
    SettingEntry("Look", "Notifications", "shelf look cards card stack deck fan icons pill", shownWhen = Shown.Shelf, choices = com.zpic.launcher.data.ShelfLook.entries.map { it.title }),
    SettingEntry("Tapping an app", "Notifications", "shelf tap open peek", shownWhen = Shown.Shelf),
    SettingEntry("Order", "Notifications", "shelf newest oldest", shownWhen = Shown.Shelf),
    SettingEntry("Alignment", "Notifications", "shelf align", shownWhen = Shown.Shelf),
    SettingEntry("Leave some apps out", "Notifications", "shelf exclude hide", shownWhen = Shown.Shelf),
    SettingEntry("Notification dots", "Notifications", "badges dots unread count"),
    // Focus
    SettingEntry("Pause before opening", "Focus", "distracting apps breath mindful", row = "A short breath before distracting apps"),
    SettingEntry("Length", "Focus", "pause seconds duration"),
    SettingEntry("Pause after this many opens a day", "Focus", "daily limit opens screen time"),
    SettingEntry("Focus modes", "Focus", "sleep work schedule hide apps do not disturb"),
    SettingEntry("Hidden apps", "Focus", "hide app gone list search", row = "Gone from the list and search"),
    // Backup
    SettingEntry("Share layout", "Backup", "send look someone export", row = "Send your look to someone"),
    SettingEntry("Check for updates", "Updates", "version about new update upgrade install download latest", row = "Version"),
    SettingEntry("Check automatically", "Updates", "updates daily auto automatic"),
    SettingEntry("Beta versions", "Updates", "updates test early prerelease channel"),
    SettingEntry("Tint detailed icons", "Icons", "game picture photo art icon colour original tint", shownWhen = Shown.TintDetailed),
    SettingEntry("Report a bug", "Help and feedback", "bug problem broken crash issue feedback help support contact"),
    SettingEntry("Request a feature", "Help and feedback", "feature idea suggestion request wish feedback"),
    SettingEntry("Save or restore your setup", "Backup", "backup import export file", row = "Includes all customization, pinned and hidden apps"),
    // Permissions
    SettingEntry("Notification access", "Permissions", "permission notifications listener"),
    SettingEntry("Usage access", "Permissions", "permission usage stats recents"),
    SettingEntry("Calendar", "Permissions", "permission events"),
    SettingEntry("Contacts", "Permissions", "permission people"),
    SettingEntry("Screen lock (Accessibility)", "Permissions", "permission accessibility lock"),
)

internal fun searchWords(text: String) = text.lowercase().split(Regex("[^\\p{L}\\p{N}]+")).filter { it.isNotEmpty() }

/**
 * The settings matching [query], best first. Every word typed must start a word of the setting's title, page or
 * other names, so "dark" finds Theme and "clo sty" finds Clock style. A title starting with the query ranks first.
 */
internal fun searchSettings(query: String, index: List<SettingEntry> = settingsIndex): List<SettingEntry> {
    val typed = searchWords(query)
    if (typed.isEmpty()) return emptyList()
    val phrase = typed.joinToString(" ")
    return index.mapNotNull { e ->
        val title = searchWords(e.title)
        val all = title + searchWords(e.page) + searchWords(e.words) + e.choices.flatMap(::searchWords)
        if (!typed.all { t -> all.any { it.startsWith(t) } }) return@mapNotNull null
        val titleText = title.joinToString(" ")
        val score = when {
            titleText.startsWith(phrase) -> 0
            typed.all { t -> title.any { it.startsWith(t) } } -> 1
            typed.all { t -> searchWords(e.page).any { it.startsWith(t) } } -> 2
            else -> 3
        }
        score to e
    }.sortedWith(compareBy({ it.first }, { it.second.title.length })).map { it.second }
}
