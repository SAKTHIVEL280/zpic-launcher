package com.zpic.launcher.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

enum class ThemeMode { System, Light, Dark }
enum class Palette { Wallpaper, Extracted, Custom, Slate, Sage, Clay, Rose, Iris, Graphite }
/** A typeface, by the system font family it is; any a phone lacks falls back to its default. */
enum class FontChoice(val title: String, val family: String?) {
    System("System", null), Serif("Serif", "serif"), Mono("Mono", "monospace"), Condensed("Condensed", "sans-serif-condensed"),
    Light("Light", "sans-serif-light"), Medium("Medium", "sans-serif-medium"), Casual("Casual", "casual"),
    Handwritten("Handwritten", "cursive"), SmallCaps("Small caps", "sans-serif-smallcaps"), Typewriter("Typewriter", "serif-monospace"),
}
enum class MotionLevel { Expressive, Standard, Reduced }
/** One style for every surface at once: widgets, dock, folders, the shelf and the app pages. */
enum class SurfaceStyle(val title: String) { Standard("Standard"), Blur("Blur") }
enum class ClockStyle { Stacked, Inline, OneUi, Ios, Dots, Accent, Hyper, Cards, Analog, Words, Small, Segment, Rings, Editorial, Column, Hidden }
enum class ClockWeight { Thin, Light, Regular, Medium, Bold }
/** How the time fills its frame: scaled evenly in its own shape, or stretched taller to fill it. */
enum class ClockFit(val title: String) { Shape("Keeps its shape"), Fill("Stretches taller") }
/** How the clock's digits change: roll up, flip over, fade, rebuild pixel by pixel, or not at all. */
enum class ClockMotion(val title: String) { Roll("Roll"), Flip("Flip"), Fade("Fade"), Pixels("Pixels"), Still("None") }
enum class ClockTint { Wallpaper, Ink, Primary, Secondary, Tertiary, Custom }
/** How home shows which page it's on. */
enum class PageDots { Dots, Line, Hidden }
/** What coming back from an app opened on the app pages shows. */
enum class PagesReturnMode { Timed, Always, Never }
enum class HourFormat { System, H12, H24 }
enum class DateStyle { Short, Long, Numeric }
enum class HomeAlign { Start, Center, End }
enum class ShelfTap { Peek, Open }
/**
 * What helps text read on the wallpaper. Nothing is ever drawn on the wallpaper itself: Shadow puts a soft shadow
 * under light text; Glow wraps the letters in a halo of the opposite tone, stronger only where the picture behind
 * them is busy.
 */
enum class WallText(val title: String) { Plain("None"), Shadow("Soft shadow"), Glow("Adaptive glow") }
/** Where a moving app page (Orbit, Cloud, Globe, Current) sits in its space. */
enum class FieldPlace(val title: String) { High("High"), Middle("Middle"), Low("Low") }
/** How the shelf shows what's waiting: app icons in a pill, or each notification as a card in a stack. */
enum class ShelfLook(val title: String) { Pill("Icons"), Deck("Card stack") }
/** How the shelf lays out its apps: by its shape, or always in a row or a column. */
enum class ShelfLayout(val title: String) { Auto("By its shape"), Row("Row"), Column("Column") }
enum class DockStyle { Plain, Pill, Bar }
enum class SearchPosition { Bottom, Top }
enum class FavStyle { Text, IconText, Icons }
/** Which way pinned apps shown as icons only run: in a row across, or in a column down. */
enum class FavFlow(val title: String) { Across("Across"), Down("Down") }
/** Which side of its name a pinned app's icon sits: Automatic puts it on the side the list is aligned to. */
enum class IconSide(val title: String) { Auto("Automatic"), Left("Left"), Right("Right") }
/**
 * How the app pages show apps. The last four move: two rings you spin (Orbit), an endless field you pan (Cloud), a
 * sphere you roll (Globe) and a wave that flows past (Current); see AppFields.kt.
 */
enum class DrawerMode { Text, Icons, Custom, Groups, Orbit, Cloud, Globe, Current }
/** The app pages that move as a field of apps rather than scroll as a list. */
val DrawerMode.moves: Boolean get() = this == DrawerMode.Orbit || this == DrawerMode.Cloud || this == DrawerMode.Globe || this == DrawerMode.Current
/**
 * How tall the app pages open. Compact rises only part way, home staying in view above it: drag its handle up for
 * the full height. Automatic is compact for the moving pages, which need little room, and full for the lists.
 */
enum class PagesHeight(val title: String) { Auto("Automatic"), Full("Full screen"), Compact("Compact") }

/** What shows in the space above compact app pages: home just as it is, or a large clock in place of it. */
enum class PagesAbove(val title: String) { Home("Home"), Clock("Clock") }
enum class RailSide { End, Start, Off }
enum class IconStyle { System, Tonal, Surface, TwoTone, Ghost, Monogram }
/** How home pages move past each other when swiped. */
enum class PageEffect(val title: String) { Slide("Slide"), Depth("Depth"), Fade("Fade"), Stack("Stack"), Carousel("Carousel"), Zoom("Zoom") }
/** How the app pages come up over home. */
enum class DrawerEffect(val title: String) { Rise("Rise"), Fade("Fade"), Slide("Slide"), Grow("Grow") }
enum class GlyphInk { Theme, White }

/** Where an icon's colours come from: the theme (and your own icon colours), or each app's own icon. */
enum class IconColourSource(val title: String) { Theme("Theme"), App("Each app's own") }

/** How an icon's background is filled: one flat colour, a soft diagonal gradient, or a swirl around its middle. */
enum class IconFill(val title: String) { Flat("Flat"), Gradient("Gradient"), Swirl("Swirl") }

/** A ring along the icon's shape, as thin or bold as chosen. */
enum class IconEdge(val title: String) { None("None"), Thin("Thin"), Bold("Bold") }

/**
 * How every icon is designed, on top of its style and shape: how big its logo sits on its plate, where its colours
 * come from, how its plate is filled, and the effects over it (a shine, a shadow under the logo, an edge, grain).
 */
@Serializable
data class IconDesign(
    val logoScale: Float = 1f,
    val colours: IconColourSource = IconColourSource.Theme,
    val fill: IconFill = IconFill.Flat,
    val shine: Boolean = false,
    val shadow: Boolean = false,
    val edge: IconEdge = IconEdge.None,
    val grain: Boolean = false,
)
enum class IconOverride { Auto, Glyph, Monogram, Original, Custom }
enum class IconShape { Circle, Squircle, Square, Cookie, Clover, Sunny, Arch, Pebble }
enum class Gesture { None, Notifications, Drawer, Search, Lock, Settings, App, QuickSettings, Recents, Screenshot, Arrange }

/**
 * Marks a setting as this person's own: their apps, habits, permissions and what was measured on this phone.
 * A shared layout never carries it, and importing one never replaces it. A field without it is part of the look.
 */
@OptIn(kotlinx.serialization.ExperimentalSerializationApi::class)
@kotlinx.serialization.SerialInfo
@Target(AnnotationTarget.PROPERTY)
annotation class Personal

@Serializable
data class RecentUse(val key: String, val at: Long)

/** A named set of colours, saved to come back to: the colours by [ColourSlot] name. */
@Serializable
data class ColourSet(val name: String, val colours: Map<String, Int> = emptyMap())

@Serializable
data class GestureBinding(val action: Gesture = Gesture.None, val app: String? = null)

@Serializable
data class Settings(
    val themeMode: ThemeMode = ThemeMode.System,
    val palette: Palette = Palette.Wallpaper,
    val pureBlack: Boolean = false,
    val customHue: Float = 225f,
    val customChroma: Float = .45f,
    @Personal val wallpaperSeed: Int? = null,
    val font: FontChoice = FontChoice.System,
    val motion: MotionLevel = MotionLevel.Expressive,
    val animSpeed: Float = 1f,
    val animBounce: Float = .5f,
    /** Home blurs behind the app pages, folders and notification cards. Off by default: it's heavy on slower phones. */
    val blurBackdrop: Boolean = false,
    /** Standard surfaces, or Blur: see-through frosted surfaces everywhere, with home blurred behind what opens over it. */
    val surfaceStyle: SurfaceStyle = SurfaceStyle.Standard,
    /** The look every Zpic widget without its own takes (a [com.zpic.launcher.ui.WidgetLook] name); null follows the style. */
    val widgetLook: String? = null,
    /** Every Zpic widget's corner radius in dp, unless it has its own; null lets each size pick its own. */
    val widgetCorner: Int? = null,
    /** How strong the Glow look's halo and rim are, .2 to 1. */
    val glowStrength: Float = 1f,
    /** Home follows the finger on a swipe left, right or down, and springs back. */
    val motionGestures: Boolean = true,
    /** While swiping on home, a small label says what letting go will do. */
    val gestureHints: Boolean = true,
    /** Gestures (by [com.zpic.launcher.ui.GestureKind] name) that run without showing anything as they're made. */
    val gestureQuiet: Set<String> = emptySet(),
    /** How far a swipe must travel to count, as a share of the usual distance. */
    val gestureReach: Float = 1f,
    /** Icons and widgets sink a little under the finger. */
    val motionPress: Boolean = true,
    /** How far they sink, as the scale at full press. */
    val pressDepth: Float = .92f,
    /** Zpic's widgets move on their own: a record turns, a ring fills, a charging wave rolls. */
    val motionWidgets: Boolean = true,
    /** Home's items settle in each time home comes back. */
    val motionEntrance: Boolean = true,
    /** Home eases back as an app opens and settles in again on return. */
    val motionReturn: Boolean = true,
    val pageEffect: PageEffect = PageEffect.Slide,
    val drawerEffect: DrawerEffect = DrawerEffect.Rise,
    val haptics: Boolean = true,
    val hapticStrength: Float = 0.7f,

    val clock: ClockStyle = ClockStyle.Stacked,
    val clockWeight: ClockWeight? = null,
    /** Clock style name to the design chosen for it; a style not in it uses its first design. */
    val clockVariants: Map<String, String> = emptyMap(),
    val clockMotion: ClockMotion = ClockMotion.Roll,
    val clockSeconds: Boolean = false,
    /** The separator between hours and minutes pulses once a second. */
    val clockBlink: Boolean = false,
    /** The clock assembles itself each time home comes back. */
    val clockIntro: Boolean = true,
    /** How fast the clock's entrance plays: .5 (twice as long) to 2 (half as long). */
    val clockIntroSpeed: Float = 1f,
    val clockFit: ClockFit = ClockFit.Shape,
    /** Settings shows the fine-tuning it otherwise folds under More options. */
    val showAllOptions: Boolean = false,
    val clockTint: ClockTint = ClockTint.Wallpaper,
    /** The clock's own colour when [clockTint] is Custom, as ARGB. */
    val clockColor: Int = 0xFFFFFFFF.toInt(),
    /** The date, alarm and other lines under the clock; null follows the home text. */
    val dateColor: Int? = null,
    /** The clock's typeface; null uses the app's. */
    val clockFont: FontChoice? = null,
    /** Text straight on the wallpaper (pinned apps, labels, intention); null picks white or dark to suit it. */
    val homeTextColor: Int? = null,
    /** A soft shadow under light text on the wallpaper, for reading over busy pictures. */
    val homeShadow: Boolean = true,
    /** How text on the wallpaper is helped to read; only while [homeShadow] is on (see [wallTextHelp]). */
    val wallText: WallText = WallText.Shadow,
    /** App and folder labels on home, in sp. */
    val homeLabelSize: Int = 12,
    val pageDots: PageDots = PageDots.Dots,
    val hourFormat: HourFormat = HourFormat.System,
    val leadingZero: Boolean = false,
    val showAmPm: Boolean = false,
    val dateStyle: DateStyle = DateStyle.Short,
    val dateAbove: Boolean = false,
    val showDate: Boolean = true,
    val showAlarm: Boolean = true,
    val showBattery: Boolean = false,
    /** Null follows the pinned apps' alignment, which is what the clock did before it had its own. */
    val clockAlign: HomeAlign? = null,
    @Personal val intention: String = "",
    val align: HomeAlign = HomeAlign.Start,
    val favStyle: FavStyle = FavStyle.Text,
    val favIconSide: IconSide = IconSide.Auto,
    val favFlow: FavFlow = FavFlow.Across,
    @Personal val favorites: List<String> = emptyList(),
    @Personal val widgetId: Int = -1,
    val grid: List<HomeCell>? = null,
    val homeColumns: Int = 10,
    val homeRows: Int = 12,
    val gridScaled: Boolean = false,
    @Personal val showDock: Boolean = false,
    @Personal val dock: List<String> = emptyList(),
    val dockStyle: DockStyle = DockStyle.Plain,
    /** A search button at the dock's end, opening Zpic's search. */
    val dockSearch: Boolean = false,
    /** What's playing, with play and skip, in a strip above the dock while there's music. */
    val dockMusic: Boolean = false,
    /** Buttons at the end of the dock that open a panel above it: "Calendar", "Battery". */
    val dockPanels: List<String> = emptyList(),
    /** The dock's background colour; null uses the theme's. */
    val dockColor: Int? = null,
    val homeLabels: Boolean = true,
    /** Phone-bound: a shared layout mustn't lock someone else's home. */
    @Personal val lockLayout: Boolean = false,
    val hideStatusBar: Boolean = false,
    val homePages: Int = 1,
    val homeMain: Int = 0,

    val drawerMode: DrawerMode = DrawerMode.Text,
    val columns: Int = 4,
    val iconSize: Int = 56,
    val showLabels: Boolean = true,
    val rail: RailSide = RailSide.End,
    val customRows: Int = 6,
    @Personal val customSlots: Map<String, Int> = emptyMap(),
    /** App key to the group it was put in by hand: a built-in group's name, or the id of one made by hand. */
    @Personal val groupOverrides: Map<String, String> = emptyMap(),
    @Personal val customGroups: List<CustomGroup> = emptyList(),
    /** Group ids in the order they were arranged; groups not in it follow in their default order. */
    @Personal val groupOrder: List<String> = emptyList(),
    @Personal val groupSort: Map<String, GroupSort> = emptyMap(),
    /** A row of chips above the smart groups that shows one group at a time. */
    val groupChips: Boolean = true,
    /** For groups ordered by hand: their apps, in order. */
    @Personal val groupAppOrder: Map<String, List<String>> = emptyMap(),
    val drawerTextSize: Int = 24,
    val drawerOpacity: Float = 0.94f,
    /** Seconds after opening an app from the app pages within which coming back finds them still open; 0 is off. */
    val backToPagesSeconds: Int = 10,
    val pagesReturnMode: PagesReturnMode = PagesReturnMode.Timed,
    /** Looks for a new Zpic on GitHub once a day. */
    @Personal val autoUpdateCheck: Boolean = true,
    /** Offers test versions too; null follows what's installed (a beta keeps getting betas). */
    @Personal val betaUpdates: Boolean? = null,
    /** The app pages' background colour; null uses the theme's. */
    val drawerColor: Int? = null,
    val autoKeyboard: Boolean = false,
    val autoLaunch: Boolean = false,
    /** App shortcuts among search results. Off unless chosen: they crowded the apps being looked for. */
    val searchShortcuts: Boolean = false,
    /** Search also finds Zpic's own settings and opens them at the row. */
    val searchZpicSettings: Boolean = true,
    val searchPosition: SearchPosition = SearchPosition.Bottom,
    val suggestions: Boolean = true,

    val iconStyle: IconStyle = IconStyle.Tonal,
    /** Icon backgrounds and symbols take the widgets' card colour and accent. */
    val iconMatchWidgets: Boolean = false,
    val iconShape: IconShape = IconShape.Squircle,
    /** Logo size, colours and effects for every icon (Icon design on the Icons page). */
    val iconDesign: IconDesign = IconDesign(),
    val glyphInk: GlyphInk = GlyphInk.Theme,
    /** Icon backgrounds and symbols for the tonal, surface and glyph styles; null uses the theme's. */
    val iconBgColor: Int? = null,
    val iconFgColor: Int? = null,
    /** Colours used lately in the picker, newest first. */
    @Personal val recentColors: List<Int> = emptyList(),
    /** Colours for the dark theme, by [ColourSlot] name, when they differ from the light theme's; null when they don't. */
    val darkColours: Map<String, Int>? = null,
    val colourSets: List<ColourSet> = emptyList(),
    val iconPack: String? = null,
    /** Icons that are pictures (game art, photos) take the theme's colours; off, they keep their own. */
    val tintPictureIcons: Boolean = true,

    val wallpaperDim: Float = 0.15f,
    /** The scene Zpic's moving wallpaper plays (`Scenes`), and which of its colour sets. */
    val wallScene: String? = null,
    val wallTones: Int = 0,
    /** Personal: a shared layout carrying it replaced the importer's own lock-screen photo. */
    @Personal val lockFollowsHome: Boolean = false,
    /** How long the moving wallpaper takes to turn from the lock screen's moment into home's as the phone unlocks, ms. */
    val wallUnlockMs: Int = 1500,

    /** The dynamic island around the camera, drawn over every app by Zpic's accessibility service. Off until chosen. */
    @Personal val island: Boolean = false,
    val islandMusic: Boolean = true,
    val islandAlerts: Boolean = true,
    val islandCharging: Boolean = true,
    /** The sound mode changing, and the torch while it's on. */
    val islandSound: Boolean = true,
    /** Calls, timers and stopwatches, directions and downloads, live from their apps' ongoing notifications. */
    val islandLive: Boolean = true,
    /** Which live activities it shows. */
    val islandCalls: Boolean = true,
    val islandTimers: Boolean = true,
    val islandDirections: Boolean = true,
    val islandDownloads: Boolean = true,
    /** How big the island is, times its natural size around the camera. */
    val islandSize: Float = 1f,
    /** Moves the island from where the camera is reported to be, dp, so it can sit exactly round the lens. */
    /** Lined up with this phone's camera, so personal. */
    @Personal val islandNudgeX: Int = 0,
    @Personal val islandNudgeY: Int = 0,
    /** How wide the open card is, dp (never wider than the screen allows). */
    val islandCardWidth: Int = 360,
    /** The island takes Zpic's theme (its colours, light or dark) rather than plain black. */
    val islandTheme: Boolean = true,
    /** How long a moment's news stays, ms. */
    val islandAlertMs: Int = 4000,
    /** How long an open card stays when left alone, ms. */
    val islandCloseMs: Int = 6000,
    /** Tapping the compact island opens the app straight away, rather than its card. */
    val islandTapOpensApp: Boolean = false,
    /** Over full-screen videos and games too, rather than stepping aside. */
    val islandFullScreen: Boolean = false,
    /** A light tap of the vibration motor as news arrives. */
    val islandHaptic: Boolean = true,

    val swipeDown: GestureBinding = GestureBinding(Gesture.Notifications),
    val swipeLeft: GestureBinding = GestureBinding(),
    val swipeRight: GestureBinding = GestureBinding(),
    val doubleTap: GestureBinding = GestureBinding(Gesture.Lock),
    /** Two fingers drawn together: arranges home, as most launchers do. */
    val pinchIn: GestureBinding = GestureBinding(Gesture.Arrange),
    val pinchOut: GestureBinding = GestureBinding(),
    val twoFingerUp: GestureBinding = GestureBinding(),
    /** Two fingers down: quick settings, as on the phone's own home screen. */
    val twoFingerDown: GestureBinding = GestureBinding(Gesture.QuickSettings),
    val twoFingerLeft: GestureBinding = GestureBinding(),
    val twoFingerRight: GestureBinding = GestureBinding(),

    @Personal val hidden: Set<String> = emptySet(),
    @Personal val renamed: Map<String, String> = emptyMap(),
    @Personal val distracting: Set<String> = emptySet(),
    val pauseSeconds: Int = 5,
    val dots: Boolean = false,
    @Personal val shelfExcluded: Set<String> = emptySet(),
    val shelfTap: ShelfTap = ShelfTap.Peek,
    val shelfLook: ShelfLook = ShelfLook.Pill,
    val fieldPlace: FieldPlace = FieldPlace.Middle,
    val pagesHeight: PagesHeight = PagesHeight.Auto,
    val pagesAbove: PagesAbove = PagesAbove.Home,
    val shelfNewestFirst: Boolean = true,
    val shelfLayout: ShelfLayout = ShelfLayout.Auto,
    /** Against the left or right side of home, the shelf reaches the screen's edge and flows into it. */
    val shelfJoinEdge: Boolean = true,
    /** The shelf's own shape; null follows the icon shape. */
    val shelfShape: IconShape? = null,
    /** The app the music widget plays when nothing is playing yet. Picked the first time play is tapped. */
    @Personal val musicApp: String? = null,
    /** Brightness of the wallpaper Zpic last set, region by region, so text can pick a readable colour. */
    @Personal val wallLuma: com.zpic.launcher.system.WallLuma? = null,
    /** Start by default, so a shelf across the page sits against its left edge. */
    val shelfAlign: HomeAlign = HomeAlign.Start,
    @Personal val iconOverrides: Map<String, IconOverride> = emptyMap(),
    @Personal val launchCounts: Map<String, Int> = emptyMap(),
    @Personal val recents: List<RecentUse> = emptyList(),
    @Personal val recentsFromSystem: Boolean = false,
    @Personal val onboarded: Boolean = false,
    val sharedLayout: Boolean = false,
    @Personal val drawerFolders: List<DrawerFolder> = emptyList(),
    @Personal val modes: List<FocusMode> = defaultModes,
    @Personal val manualMode: String? = null,
    /** A scheduled focus mode switched off while its schedule had it on: off until [modeOffUntil], in ms. */
    @Personal val modeOff: String? = null,
    @Personal val modeOffUntil: Long = 0L,
    @Personal val openCounts: Map<String, Int> = emptyMap(),
    @Personal val countsDay: Int = 0,
    val openNudge: Int = 0,
    @Personal val appDouble: Map<String, String> = emptyMap(),
    @Personal val searchContacts: Boolean = false,
    @Personal val calendarGlance: Boolean = false,
)

// A damaged file starts afresh instead of crashing the launcher on every start.
private val Context.store by preferencesDataStore("zpic", corruptionHandler = androidx.datastore.core.handlers.ReplaceFileCorruptionHandler { androidx.datastore.preferences.core.emptyPreferences() })
private val KEY = stringPreferencesKey("settings")
/** Settings that didn't read in full, kept as they were before anything was written over them. */
private val KEY_UNREAD = stringPreferencesKey("settings_unread")
val SettingsJson = Json { ignoreUnknownKeys = true; encodeDefaults = false; coerceInputValues = true }

/** Where settings live: read the current value, change it in one step. */
interface SettingsStore {
    val settings: StateFlow<Settings>
    /** Applies [change] to the current settings atomically. Callers on any thread see the result at once. */
    fun update(change: (Settings) -> Settings)
}

class SettingsRepo(private val context: Context, private val scope: CoroutineScope) : SettingsStore {
    private val state = MutableStateFlow(
        // A launcher must paint correctly on its first frame, so the single small read is done up front.
        // A fresh install starts on the fine grid. Without gridScaled set, the first saved layout would be
        // taken for an old coarse one on the next launch and every item's position and size would double.
        runBlocking {
            val raw = context.store.data.map { it[KEY] }.first()
            // Not read in full (written by a newer Zpic, say): a copy is kept before the first save writes over it.
            if (raw != null && strict(raw) == null) context.store.edit { if (it[KEY_UNREAD] == null) it[KEY_UNREAD] = raw }
            raw?.let(::decode)
        } ?: Settings(gridScaled = true)
    )
    override val settings: StateFlow<Settings> = state

    override fun update(change: (Settings) -> Settings) {
        synchronized(state) { state.value = change(state.value) }
        // Writes the state as it is when the write runs, not as it was when this was called: updates from
        // different threads can reach storage out of order, and an older snapshot must never land last.
        scope.launch { context.store.edit { it[KEY] = SettingsJson.encodeToString(Settings.serializer(), state.value) } }
    }

    fun export(): String = SettingsJson.encodeToString(Settings.serializer(), state.value)
    fun exportLayout(): String = SettingsJson.encodeToString(Settings.serializer(), shareable(state.value))

    fun import(json: String): Boolean {
        // Any JSON object would decode, to the defaults, and restoring that wiped the whole setup. A real Zpic file
        // always carries one of these marks. Only files chosen to restore are held to this, never Zpic's own store.
        val obj = runCatching { SettingsJson.parseToJsonElement(json) as? kotlinx.serialization.json.JsonObject }.getOrNull() ?: return false
        if (ZPIC_MARKS.none { it in obj }) return false
        val parsed = decode(json) ?: return false
        update { if (parsed.sharedLayout) applyShared(it, parsed) else restored(it, parsed) }
        return true
    }

    private fun strict(json: String) = runCatching { migrateGrid(SettingsJson.decodeFromString(Settings.serializer(), json)).sane() }.getOrNull()

    /**
     * The settings in [json], or as many of them as still read. One value Zpic can't read (a choice a newer version
     * added) used to fail the whole file, and the defaults then saved over everything: layout, dock, hidden apps.
     */
    private fun decode(json: String): Settings? = strict(json) ?: runCatching {
        val obj = SettingsJson.parseToJsonElement(json) as kotlinx.serialization.json.JsonObject
        val readable = obj.filter { (k, v) -> runCatching { SettingsJson.decodeFromJsonElement(Settings.serializer(), kotlinx.serialization.json.JsonObject(mapOf(k to v))) }.isSuccess }
        strict(kotlinx.serialization.json.JsonObject(readable).toString())
    }.getOrNull()
}

/** Keys that every setup file Zpic writes contains, and other JSON files don't. */
private val ZPIC_MARKS = listOf("gridScaled", "onboarded", "sharedLayout")

/** The settings with every size and count inside the range Zpic's screens can draw, whatever a file said. */
/**
 * The range each adjustable setting may take, written once: its slider's ends, and what [sane] holds a loaded value
 * to. A slider and the clamp used to be typed apart (the icon size three times).
 */
object SettingBounds {
    val iconSize = 40..72
    val homeLabelSize = 9..18
    val drawerTextSize = 16..34
    val columns = 3..6
    val customRows = 4..8
    val drawerOpacity = .5f..1f
    val animSpeed = .5f..2f
    val animBounce = 0f..1f
    val gestureReach = .5f..2f
    /** How far a press sinks, as the scale it sinks to: its slider shows the depth, 1 minus this. */
    val pressDepth = .8f..1f
    val wallpaperDim = 0f..0.7f
    val backToPagesSeconds = 3..60
    val pauseSeconds = 3..20
    val openNudge = 0..30
    /** How big an icon's logo sits on its plate, against the size Zpic settles every logo to. */
    val logoScale = .7f..1.3f
}

/** An Int range as a slider's. */
val IntRange.floats: ClosedFloatingPointRange<Float> get() = first.toFloat()..last.toFloat()

fun Settings.sane(): Settings = copy(
    homeColumns = homeColumns.coerceIn(4, 16), homeRows = homeRows.coerceIn(6, 20),
    homePages = homePages.coerceIn(1, 64), homeMain = homeMain.coerceAtLeast(0),
    columns = columns.coerceIn(SettingBounds.columns), customRows = customRows.coerceIn(SettingBounds.customRows), iconSize = iconSize.coerceIn(SettingBounds.iconSize),
    drawerTextSize = drawerTextSize.coerceIn(SettingBounds.drawerTextSize), drawerOpacity = drawerOpacity.coerceIn(SettingBounds.drawerOpacity),
    animSpeed = animSpeed.coerceIn(SettingBounds.animSpeed), animBounce = animBounce.coerceIn(SettingBounds.animBounce), gestureReach = gestureReach.coerceIn(SettingBounds.gestureReach),
    pressDepth = pressDepth.coerceIn(SettingBounds.pressDepth), wallpaperDim = wallpaperDim.coerceIn(SettingBounds.wallpaperDim), homeLabelSize = homeLabelSize.coerceIn(SettingBounds.homeLabelSize),
    backToPagesSeconds = backToPagesSeconds.coerceIn(SettingBounds.backToPagesSeconds), pauseSeconds = pauseSeconds.coerceIn(SettingBounds.pauseSeconds), openNudge = openNudge.coerceIn(SettingBounds.openNudge),
    iconDesign = iconDesign.copy(logoScale = iconDesign.logoScale.coerceIn(SettingBounds.logoScale)),
)

/**
 * A saved setup restored over this one. Widgets are bound to the phone they were added on, so only those this
 * phone still holds come back; any other widget would show as unavailable, or as someone else's widget.
 */
fun restored(mine: Settings, saved: Settings): Settings {
    val held = gridOf(mine).filter { it.kind == HomeKind.Widget }.flatMap { it.stack + it.widgetId }.filter { it != -1 }.toSet() +
        listOf(mine.widgetId).filter { it != -1 }
    return saved.copy(
        // What was measured on this phone stays this phone's: another phone's wallpaper id could match this one's.
        wallLuma = mine.wallLuma, wallpaperSeed = mine.wallpaperSeed,
        // A stable install restoring a beta tester's file shouldn't start being offered betas.
        betaUpdates = mine.betaUpdates,
        widgetId = saved.widgetId.takeIf { it in held } ?: -1,
        grid = saved.grid?.mapNotNull { c ->
            if (c.kind != HomeKind.Widget) c
            else if (c.widgetId in held) c.copy(stack = c.stack.filter { it in held })
            else c.stack.firstOrNull { it in held }?.let { first -> c.copy(id = "w$first", widgetId = first, stack = c.stack.filter { it in held && it != first }) }
        },
    )
}

/** Each colour a person can set for the whole home screen, so a saved set or the dark theme can hold any of them. */
enum class ColourSlot(val label: String) {
    HomeText("Text on the wallpaper"), Clock("Clock colour"), Date("Date and info lines"),
    IconBg("Icon background"), IconFg("Icon symbol"), Dock("Dock background"), Drawer("App pages background"),
}

/** The colour set in a slot, or null for automatic. */
fun Settings.colourOf(slot: ColourSlot): Int? = when (slot) {
    ColourSlot.HomeText -> homeTextColor
    ColourSlot.Clock -> clockColor.takeIf { clockTint == ClockTint.Custom }
    ColourSlot.Date -> dateColor
    ColourSlot.IconBg -> iconBgColor
    ColourSlot.IconFg -> iconFgColor
    ColourSlot.Dock -> dockColor
    ColourSlot.Drawer -> drawerColor
}

/** The settings with one slot's colour set, or made automatic by null. */
fun Settings.withColour(slot: ColourSlot, c: Int?): Settings = when (slot) {
    ColourSlot.HomeText -> copy(homeTextColor = c)
    ColourSlot.Clock -> if (c == null) copy(clockTint = if (clockTint == ClockTint.Custom) ClockTint.Wallpaper else clockTint) else copy(clockTint = ClockTint.Custom, clockColor = c)
    ColourSlot.Date -> copy(dateColor = c)
    ColourSlot.IconBg -> copy(iconBgColor = c)
    ColourSlot.IconFg -> copy(iconFgColor = c)
    ColourSlot.Dock -> copy(dockColor = c)
    ColourSlot.Drawer -> copy(drawerColor = c)
}

/** Every slot's colour that isn't automatic. */
fun Settings.colours(): Map<String, Int> = ColourSlot.entries.mapNotNull { slot -> colourOf(slot)?.let { slot.name to it } }.toMap()

/** All slots set from [colours]: a slot missing from it goes back to automatic. */
fun Settings.withColours(colours: Map<String, Int>): Settings =
    ColourSlot.entries.fold(this) { s, slot -> s.withColour(slot, colours[slot.name]) }

/** The settings as the theme shows them: in the dark theme, its own colours when it has them. */
fun Settings.forTheme(dark: Boolean): Settings = darkColours?.takeIf { dark }?.let { withColours(it) } ?: this

/** What helps text read on the wallpaper: none once the shadow is turned off, as it was before there was a choice. */
val Settings.wallTextHelp: WallText get() = if (!homeShadow) WallText.Plain else wallText

/** Whether the app pages open compact, part way up the screen (see [PagesHeight]). */
// Custom pages are a fixed grid of whole pages: squeezed into part of the screen, their apps crowded together.
val Settings.pagesCompact: Boolean get() = drawerMode != DrawerMode.Custom && when (pagesHeight) { PagesHeight.Auto -> drawerMode.moves; PagesHeight.Full -> false; PagesHeight.Compact -> true }

/** How much of the screen compact app pages take. */
const val COMPACT_PAGES = .6f
