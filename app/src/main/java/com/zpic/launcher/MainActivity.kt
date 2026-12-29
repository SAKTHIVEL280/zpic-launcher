package com.zpic.launcher

import androidx.lifecycle.lifecycleScope
import androidx.compose.runtime.SideEffect
import com.zpic.launcher.data.forTheme
import kotlin.math.roundToInt
import android.app.ActivityOptions
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.Intent
import android.graphics.Rect
import android.os.Build
import android.os.Bundle
import androidx.core.content.edit
import androidx.activity.BackEventCompat
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.PredictiveBackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.runtime.DisposableEffect
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import com.zpic.launcher.data.pagesCompact
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.util.addPointerInputChange
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import com.zpic.launcher.data.AppEntry
import com.zpic.launcher.data.AppVisibility
import com.zpic.launcher.data.Surface
import com.zpic.launcher.data.shownOn
import com.zpic.launcher.data.Gate
import com.zpic.launcher.data.LaunchGate
import com.zpic.launcher.data.Gesture
import com.zpic.launcher.data.GestureBinding
import com.zpic.launcher.data.Settings
import com.zpic.launcher.data.label
import com.zpic.launcher.system.DotsService
import com.zpic.launcher.system.SystemActions
import com.zpic.launcher.ui.AppDrawer
import com.zpic.launcher.ui.blurOn
import com.zpic.launcher.ui.AppMenu
import com.zpic.launcher.ui.DrawerController
import com.zpic.launcher.ui.LocalHaptics
import com.zpic.launcher.ui.ArrangeSession
import com.zpic.launcher.ui.widgetLimits
import com.zpic.launcher.ui.widgetStartSpan
import com.zpic.launcher.ui.spec
import com.zpic.launcher.ui.HomePages
import com.zpic.launcher.ui.WidgetSheet
import com.zpic.launcher.ui.addZpicWidget
import com.zpic.launcher.ui.detectDragGesturesUnless
import com.zpic.launcher.ui.LocalMotion
import com.zpic.launcher.ui.PauseOverlay
import com.zpic.launcher.ui.ZpicTheme
import com.zpic.launcher.ui.rememberIconColors
import com.zpic.launcher.ui.binding
import com.zpic.launcher.ui.follow
import com.zpic.launcher.ui.settings.SettingsActivity
import com.zpic.launcher.ui.rememberWallpaper
import com.zpic.launcher.system.isLight
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableStateFlow
import kotlin.math.abs


/** Widget bindings no item holds have been given back since this process started (see MainActivity.onCreate). */
private var widgetsSwept = false

class MainActivity : ComponentActivity() {
    private val app get() = application as ZpicApp
    private val homePresses = MutableStateFlow(0)
    /** Home pressed while already on home: the cue to go back to the main page. */
    private val homeOnHome = MutableStateFlow(0)
    private val resumeTick = MutableStateFlow(0)
    private val stops = MutableStateFlow(0)
    private val launched = MutableStateFlow(0)

    /** Coming back quickly from an app opened on the app pages finds them still open (see [PagesReturn]). */
    private val pagesReturn = com.zpic.launcher.data.PagesReturn()
    /** Home went to the background with the app pages kept open for a quick return. */
    private var keepPages = false
    /** Between going to the background and the next resume. */
    private var away = false
    /**
     * This return keeps the app pages. Android delivers the Home press that brought home back after starting it and
     * before resuming it, so a Home press while this is set is part of the return; once resumed, Home goes home.
     */
    private var returning = false
    /** The app pages, so a return that comes too late can close them before the first frame is drawn. */
    private var drawerRef: com.zpic.launcher.ui.DrawerController? = null
    /** Asks the screen to close the app pages after a return that came too late to keep them. */
    private val closePages = MutableStateFlow(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        // The app list starts reading in the background now, alongside the window and the first composition, instead
        // of only once home's composition first asks for it: icons are ready sooner after a cold start.
        app.apps
        // Once per start, a while after: widget bindings no item holds any more are given back. A widget removed and the
        // app then killed inside its undo window kept its binding allocated for good, its provider still updating it.
        if (!widgetsSwept && android.os.Build.VERSION.SDK_INT >= 26) {
            widgetsSwept = true
            lifecycleScope.launch {
                kotlinx.coroutines.delay(15_000)
                val s = app.settings.settings.value
                val held = com.zpic.launcher.data.gridOf(s).filter { it.kind == com.zpic.launcher.data.HomeKind.Widget }.flatMap { it.stack + it.widgetId }.toSet() +
                    s.widgetId + listOfNotNull(pendingWidget?.id) + (app.home.undoable.value?.let { it.stack + it.widgetId } ?: emptyList())
                runCatching { app.widgetHost.appWidgetIds.filter { it != -1 && it !in held }.forEach { app.widgetHost.deleteAppWidgetId(it) } }
            }
        }
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        // Once, for a home laid out before every app took exactly one space: nothing changes for one that's on the grid.
        app.home.alignToAppSpaces()
        setContent {
            val settings by app.settings.settings.collectAsState()
            // In the dark theme, its own colours when it has them. Writes always go to the stored settings.
            ZpicTheme(settings) {
                // Something opened from search that isn't an app (a shortcut, a contact): counted as leaving from the app
                // pages, so coming back finds them, as it does for an app.
                val fromSearch = remember { { launched.value++; pagesReturn.opened(true, android.os.SystemClock.elapsedRealtime()) } }
                androidx.compose.runtime.CompositionLocalProvider(com.zpic.launcher.ui.LocalOpenedFromSearch provides fromSearch) {
                    Root(settings.forTheme(isNightTheme(settings)))
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        runCatching { app.widgetHost.startListening() }
        // Decided once per return: a second start before the resume finds nothing kept and changes nothing.
        if (away && keepPages) {
            val s = app.settings.settings.value
            val window = when (s.pagesReturnMode) {
                com.zpic.launcher.data.PagesReturnMode.Timed -> s.backToPagesSeconds * 1_000L
                com.zpic.launcher.data.PagesReturnMode.Always -> Long.MAX_VALUE / 4
                com.zpic.launcher.data.PagesReturnMode.Never -> 0L
            }
            returning = pagesReturn.back(android.os.SystemClock.elapsedRealtime(), window)
            // Kept open, they come back fully open: never at whatever in-between place a touch left them.
            if (returning) drawerRef?.let { if (it.value < .5f) it.snapClosed() else it.snapOpen() }
            // Kept open for a quick return that didn't come in time: closed right now, before anything is drawn,
            // then home is tidied as after any other trip away.
            if (!returning) { drawerRef?.snapClosed(); closePages.value++ }
            keepPages = false
        }
    }

    override fun onStop() {
        super.onStop()
        runCatching { app.widgetHost.stopListening() }
        // "Home screen" chosen: leaving always resets, as it used to, so nothing is kept to close later.
        val leaving = pagesReturn.leaving(android.os.SystemClock.elapsedRealtime())
        keepPages = leaving && app.settings.settings.value.pagesReturnMode != com.zpic.launcher.data.PagesReturnMode.Never
        away = true
        // Decided and done now, not when the screen next draws: by then the return may already have happened.
        if (!keepPages) { drawerRef?.snapClosed(); stops.value++ }
    }

    override fun onPause() {
        super.onPause()
        cancelTouches()
    }

    /**
     * Ends whatever touch was still in progress as Zpic left. A finger Compose never saw lift stayed down as far as it
     * knew, and every gesture waits for all fingers to lift before it starts: back from an app, the app pages wouldn't
     * scroll and nothing could be tapped. A cancel with nothing in progress changes nothing.
     */
    private fun cancelTouches() {
        val now = android.os.SystemClock.uptimeMillis()
        val e = android.view.MotionEvent.obtain(now, now, android.view.MotionEvent.ACTION_CANCEL, 0f, 0f, 0)
        runCatching { window.decorView.dispatchTouchEvent(e) }
        e.recycle()
    }

    override fun onResume() {
        super.onResume()
        away = false
        returning = false
        // Once a day at most, and only if allowed: the answer waits in Settings.
        app.updater.checkIfDue()
        // A widget still pending with no screen open for it will never be answered: free its binding.
        if (!awaiting) abandonWidget()
        resumeTick.value++
        // Notification access allowed but its listener not connected (after an update, or killed by the phone): ask
        // Android to connect it again, or the shelf and dots stayed empty with nothing said.
        if (SystemActions.isDotsOn(this) && !DotsService.connected.value && android.os.Build.VERSION.SDK_INT >= 24)
            runCatching { android.service.notification.NotificationListenerService.requestRebind(android.content.ComponentName(this, DotsService::class.java)) }
        app.apps.refreshIfStale()
        app.wallpaperState.refresh()
        syncLockWallpaper()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        // Pressing Home inside an app opened from the app pages, soon after, brings the app pages back rather than
        // resetting to home: that press is how most people leave an app. Home pressed on home still goes home.
        if (intent.action == Intent.ACTION_MAIN && !(away && returning)) homePresses.value++
        // Coming back from an app lands on the page it was opened from; only Home pressed on home goes to the main page.
        if (intent.action == Intent.ACTION_MAIN && !away) homeOnHome.value++
    }

    private fun syncLockWallpaper() {
        if (app.settings.settings.value.lockFollowsHome && app.wallpaper.hasSeparateLock) {
            app.scope.launchSafely { app.wallpaper.makeLockFollowHome() }
        }
    }

    private fun launch(entry: AppEntry, bounds: Rect?, fromPages: Boolean = false) {
        runCatching {
            // The phone's own opening animation. Android lets only its own launcher run the shared icon-to-window
            // transition, and on Android 13 and later it ignores other launchers' custom ones, so Zpic's four styles
            // either did nothing or fell back to this anyway.
            app.apps.launcher.startMainActivity(entry.component, entry.user, bounds, ActivityOptions.makeBasic().toBundle())
            // Only once the app is really on its way: a failed launch must not leave the home screen eased back.
            launched.value++
            pagesReturn.opened(fromPages, android.os.SystemClock.elapsedRealtime())
            app.settings.update { LaunchGate.record(it, entry.key, LaunchGate.day(), System.currentTimeMillis()) }
        }.onFailure { SystemActions.toast(this, "Couldn't open ${entry.systemLabel}") }
    }

    private fun openSettings(route: String? = null) {
        // A clean task, so a page left open earlier can't stand in for the one asked for.
        startActivity(
            // A route may name a row to open at: "page" + ROUTE_ROW + "row".
            Intent(this, SettingsActivity::class.java).putExtra(SettingsActivity.ROUTE, route?.substringBefore(com.zpic.launcher.ui.ROUTE_ROW))
                .putExtra(SettingsActivity.ROW, route?.substringAfter(com.zpic.launcher.ui.ROUTE_ROW, "")?.takeIf { it.isNotEmpty() })
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK),
        )
    }

    @Composable
    private fun Root(settings: Settings) {
        val allApps by app.apps.apps.collectAsState()
        val resumeForMode by resumeTick.collectAsState()
        // Which apps show where: re-read on every return, and on the hour while home stays on screen, since a focus mode's
        // schedule may start or end at any hour (it used to wait for the next return).
        val hourTick by androidx.compose.runtime.produceState(0L) {
            while (true) {
                val c = java.util.Calendar.getInstance()
                val toNext = (60 - c.get(java.util.Calendar.MINUTE)) * 60_000L - c.get(java.util.Calendar.SECOND) * 1000L
                kotlinx.coroutines.delay(toNext.coerceAtLeast(1000L) + 500L)
                value++
            }
        }
        // Which focus mode is on is checked on every return and every hour, but the visibility (and every app list built
        // from it) is made again only when that answer or the rules change: rebuilt on every return, each one re-sorted
        // all the apps on the app pages during the animation back to home.
        val modeNow = remember(settings.modes, settings.manualMode, settings.modeOff, settings.modeOffUntil, resumeForMode, hourTick) { AppVisibility.now(settings).mode }
        val visibility = remember(settings.modes, settings.manualMode, settings.modeOff, settings.modeOffUntil, settings.hidden, settings.drawerFolders, modeNow) { AppVisibility.now(settings) }
        val mode = visibility.mode
        val apps = remember(allApps, visibility) { allApps.shownOn(visibility, Surface.Home) { it.key } }
        val waiting by DotsService.waiting.collectAsState()
        val dots = remember(waiting) { waiting.map { it.dotKey }.toSet() }
        val home by homePresses.collectAsState()
        val homeHere by homeOnHome.collectAsState()
        val resume by resumeTick.collectAsState()
        val stopCount by stops.collectAsState()
        val motion = LocalMotion.current
        val view = LocalView.current
        val haptics = LocalHaptics.current ?: return
        val scope = rememberCoroutineScope()
        val drawer = remember { DrawerController(scope) }
        SideEffect { drawerRef = drawer }
        drawer.openSpring = motion.sheet(true); drawer.closeSpring = motion.sheet(false)
        var menu by remember { mutableStateOf<AppEntry?>(null) }
        // A lock gesture used before screen lock is allowed: asked about once, right where it happened.
        var lockHelp by remember { mutableStateOf(false) }
        val editor = homeEditor
        var widgetPage by remember { mutableIntStateOf(-1) }
        val leaving = remember { Animatable(1f) }
        val launchCount by launched.collectAsState()
        LaunchedEffect(launchCount) {
            // The home screen eases back as the app comes forward, and settles in when it returns.
            if (launchCount > 0 && motion.returns) leaving.animateTo(1.05f, motion.settle())
        }
        LaunchedEffect(resume) {
            // Voice notes whose widget is gone for good lose their clips; one that can still be undone keeps them.
            launch(kotlinx.coroutines.Dispatchers.IO) {
                val live = app.home.items.map { it.id }.toSet() + listOfNotNull(app.home.undoable.value?.id)
                com.zpic.launcher.ui.pruneVoiceNotes(this@MainActivity, live)
            }
            if (leaving.value == 1f) return@LaunchedEffect
            if (motion.returns) { leaving.snapTo(.95f); leaving.animateTo(1f, motion.settle()) } else leaving.snapTo(1f)
        }
        // What a swipe on home will do, shown while it's being made (see GestureHint).
        val swipe = remember { com.zpic.launcher.ui.SwipeFeedback() }
        swipe.scope = androidx.compose.runtime.rememberCoroutineScope()
        swipe.follows = motion.gestures
        // Home's own space, to tell the hint where the finger is in the window's.
        val homeSpace = remember { arrayOfNulls<androidx.compose.ui.layout.LayoutCoordinates>(1) }
        fun inWindow(p: Offset) = homeSpace[0]?.takeIf { it.isAttached }?.localToRoot(p) ?: p
        val density = androidx.compose.ui.platform.LocalDensity.current
        val effect = settings.drawerEffect
        DisposableEffect(Unit) {
            app.widgetHost.onLongPress = { id ->
                // A locked layout keeps Android widgets where they are, as it does Zpic's own items.
                // Picked up as well as selected, so the same touch can carry it, with no zoom until it's put down. Held by
                // its middle. It lands by the same rules as anything carried on home (see ArrangeSession.putDown).
                app.home.items.firstOrNull { it.widgetId == id || id in it.stack }?.let { cell ->
                    val grab = editor.pageSize.width.toFloat() / app.home.columns * cell.spanX / 2f
                    if (editor.pickUp(cell, grab)) haptics.longPress()
                }
            }
            app.widgetHost.onHoldMove = { _, x, y -> editor.carryTo(Offset(x, y)) }
            app.widgetHost.onHoldEnd = { _, ok ->
                if (!ok) editor.letGo() else if (editor.putDown() != null) haptics.confirm()
            }
            onDispose { app.widgetHost.onLongPress = null; app.widgetHost.onHoldMove = null; app.widgetHost.onHoldEnd = null }
        }
        var pending by remember { mutableStateOf<Pair<AppEntry, Rect?>?>(null) }
        var focusSearch by remember { mutableStateOf(false) }
        var heightPx by remember { mutableIntStateOf(1) }
        /** A finger is on the screen; not state, it's only read by the check after each touch. */
        val touching = remember { BooleanArray(1) }
        val light = rememberWallpaper().isLight(settings.wallpaperDim, settings.wallLuma)
        // A text colour of your own wins; otherwise white or dark, whichever reads on this wallpaper.
        val ink = settings.homeTextColor?.let { Color(it) } ?: if (light) Color(0xFF1A1B20) else Color.White
        val iconColors = rememberIconColors(ink, settings, onWallpaper = true)

        // Yes/no views of the drawer's position: reading the position itself here would re-run this whole
        // screen on every frame of the swipe. These change only when the answer does.
        val drawerShown by remember { derivedStateOf { drawer.isShown } }
        // Compact app pages rise part way, home staying in view above; their handle raises them to full height.
        val compactPages = settings.pagesCompact
        var pagesTall by remember { mutableStateOf(false) }
        LaunchedEffect(drawerShown) { if (!drawerShown) pagesTall = false }
        // Typing, they rise all the way: under the keyboard, part of the screen left only a sliver for the results.
        val typing = WindowInsets.isImeVisible
        val raisedNow = pagesTall || typing
        val tallness by androidx.compose.animation.core.animateFloatAsState(if (!compactPages || raisedNow) 1f else com.zpic.launcher.data.COMPACT_PAGES, motion.settle(), label = "pagesHeight")
        // 0 while compact, 1 at full height: how far home has given way to the pages.
        val raised = { ((tallness - com.zpic.launcher.data.COMPACT_PAGES) / (1f - com.zpic.launcher.data.COMPACT_PAGES)).coerceIn(0f, 1f) }
        // Above compact pages: home just as it was, or a clock in its place (see PagesAbove).
        val clockAbove = compactPages && settings.pagesAbove == com.zpic.launcher.data.PagesAbove.Clock
        // Home is out of sight only once the pages take the whole screen, or the clock takes its place. Under compact
        // pages it stays in view, so its clock and widgets keep going rather than freezing as if covered.
        val homeHidden by remember(compactPages, clockAbove) { derivedStateOf { drawer.value > .5f && (!compactPages || clockAbove || tallness > .99f) } }
        // The status bar is over the pages only once they reach the top; compact, it's over home or the wallpaper.
        val barsOverPages by remember(compactPages) { derivedStateOf { drawer.value > .5f && (!compactPages || tallness > .99f) } }
        val drawerUp by remember { derivedStateOf { drawer.value > .5f } }
        LaunchedEffect(light, barsOverPages, drawerUp, settings.themeMode, settings.pureBlack, settings.drawerColor, settings.drawerOpacity) {
            val controller = androidx.core.view.WindowCompat.getInsetsController(window, view)
            // Over the app pages the icons follow the pages' colour: a colour of your own, when it's solid enough to
            // be what's behind them, or else the theme.
            val sheet = settings.drawerColor?.takeIf { settings.drawerOpacity >= .5f }?.let { Color(it).luminance() > .5f }
            val onPages = sheet ?: !isNightTheme(settings)
            controller.isAppearanceLightStatusBars = if (barsOverPages) onPages else light
            // The navigation bar is over the pages whenever they're up, compact or not.
            controller.isAppearanceLightNavigationBars = if (drawerUp) onPages else light
        }
        // Android 10 reports the keyboard's height only to a window that resizes for it. Home mustn't (its pages would
        // jump), but the app pages' search sits at the bottom and has to rise above the keyboard, so while they're up
        // the window resizes. Later versions report it either way.
        if (android.os.Build.VERSION.SDK_INT < 30) LaunchedEffect(drawerShown) {
            window.setSoftInputMode(if (drawerShown) android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE else android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_NOTHING)
        }
        LaunchedEffect(settings.hideStatusBar) {
            val controller = androidx.core.view.WindowCompat.getInsetsController(window, view)
            controller.systemBarsBehavior = androidx.core.view.WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            if (settings.hideStatusBar) controller.hide(androidx.core.view.WindowInsetsCompat.Type.statusBars())
            else controller.show(androidx.core.view.WindowInsetsCompat.Type.statusBars())
        }
        LaunchedEffect(home) { if (home > 0) { menu = null; editor.close(); pending = null; widgetPage = -1; drawer.close() } }
        // Any trip away resets, except leaving for an app opened on the app pages (kept open for a quick return).
        LaunchedEffect(stopCount) { if (stopCount > 0) { pending = null; drawer.snapClosed() } }
        val lateReturn by closePages.collectAsState()
        LaunchedEffect(lateReturn) { if (lateReturn > 0) { menu = null; drawer.snapClosed() } }

        val keyboard = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
        val focus = androidx.compose.ui.platform.LocalFocusManager.current
        val open: (AppEntry, Rect?) -> Unit = { entry, bounds ->
            haptics.confirm()
            when (LaunchGate.decide(settings, entry.key, LaunchGate.day())) {
                // Only when they're really open: a sliver of them left showing isn't "opened from the app pages".
                Gate.Open -> launch(entry, bounds, fromPages = drawer.isOpen)
                // The pause takes the whole screen: the keyboard from a search goes, or it hid the buttons and typing
                // kept changing the search behind it.
                is Gate.Pause -> { keyboard?.hide(); focus.clearFocus(); pending = entry to bounds }
            }
        }
        val runGesture: (GestureBinding) -> Unit = { binding ->
            when (binding.action) {
                Gesture.None -> Unit
                Gesture.Notifications -> SystemActions.expandNotifications(this)
                Gesture.Drawer -> drawer.open()
                Gesture.Search -> { drawer.open(); focusSearch = true }
                Gesture.Lock -> if (!SystemActions.lockScreen()) lockHelp = true
                Gesture.QuickSettings -> SystemActions.expandQuickSettings(this)
                Gesture.Recents -> if (!SystemActions.recents()) lockHelp = true
                Gesture.Screenshot -> if (!SystemActions.screenshot()) lockHelp = true
                Gesture.Settings -> openSettings()
                Gesture.App -> apps.firstOrNull { it.key == binding.app }?.let { open(it, null) }
                Gesture.Arrange -> if (!settings.lockLayout) { haptics.longPress(); editor.open(null) }
            }
        }

        // The gesture handlers below outlive recompositions, so they call these, which always hold the latest
        // settings: a pause or daily limit set a moment ago applies to the very next swipe.
        val latestGesture by rememberUpdatedState(runGesture)
        // A gesture that can run now: not "Nothing", not an app that's gone, not arranging a locked layout. One that
        // can't shows no hint and gives no tick: before, it armed, buzzed and then did nothing.
        val usableNow: (GestureBinding?) -> GestureBinding? = { b -> com.zpic.launcher.ui.usableGesture(b, settings.lockLayout) { key -> apps.any { a -> a.key == key } } }
        val usable by rememberUpdatedState(usableNow)
        // Runs a gesture that was made, with its one tick (see ticksAsItRuns) if its hint didn't already give it.
        val runMade: (GestureBinding, com.zpic.launcher.ui.GestureKind?, Boolean) -> Unit = { b, kind, hinted ->
            if (com.zpic.launcher.ui.ticksAsItRuns(kind, hinted, settings)) haptics.tick()
            latestGesture(b)
        }
        val made by rememberUpdatedState(runMade)
        // Home's touch (HomeTouch): the pointer handlers below only report the fingers; it reads every gesture, shows
        // its hint and runs it. Given the latest of everything it reads as this composes.
        val touch = remember(swipe) { com.zpic.launcher.ui.HomeTouch(swipe) }
        touch.settings = settings
        touch.usable = usableNow
        touch.edgeAllowed = { !editor.editing && !drawer.isShown }
        touch.motion = motion
        touch.haptics = haptics
        // One firing distance for the one-finger swipes and the edge swipe alike.
        touch.fire = with(density) { 64.dp.toPx() } * settings.gestureReach
        touch.twoSlop = with(density) { 56.dp.toPx() }
        touch.toWindow = { inWindow(it) }
        touch.run = runMade
        BackHandler(enabled = true) { }
        // Through a derived state: the sheet's target changes with every drag event, and reading it here re-ran this
        // whole screen on every frame of a pull.
        val drawerOpen by remember { derivedStateOf { drawer.isOpen } }
        PredictiveBackHandler(enabled = drawerOpen) { events ->
            val start = drawer.value
            try {
                events.collect { e: BackEventCompat -> drawer.set(start - e.progress * .35f) }
                drawer.close()
            } catch (_: CancellationException) {
                drawer.open()
            }
        }

        Box(
            Modifier.fillMaxSize()
                // The finger travels as far as the sheet does, so it stays under it.
                .onSizeChanged { heightPx = it.height; drawer.travel = it.height * if (effect == com.zpic.launcher.data.DrawerEffect.Slide) .8f else .42f }
                .onPlaced { homeSpace[0] = it }
                .background(Color.Black.copy(alpha = settings.wallpaperDim))
                // After every touch, wherever it went: a sheet a finger left part-way, with no spring taking it on, goes
                // to whichever end it's nearer. Quick swipes up and down could leave it a sliver open otherwise, unseen
                // but covering the screen, so nothing could be scrolled or opened.
                .pointerInput(Unit) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false, pass = androidx.compose.ui.input.pointer.PointerEventPass.Initial)
                        touching[0] = true
                        do { val e = awaitPointerEvent(androidx.compose.ui.input.pointer.PointerEventPass.Final) } while (e.changes.any { it.pressed })
                        touching[0] = false
                        // A moment for the fling or settle the touch started to take the sheet over.
                        scope.launch { kotlinx.coroutines.delay(160); if (!touching[0]) drawer.settleIfLoose() }
                    }
                }
                .pointerInput(settings.doubleTap, editor.editing, motion) {
                    if (!editor.editing) detectTapGestures(
                        onDoubleTap = { _ -> usable(settings.doubleTap)?.let { made(it, com.zpic.launcher.ui.GestureKind.DoubleTap, false) } },
                    )
                }
                // Holding empty space arranges home, but only once the hold is clear: a finger that rests and then
                // swipes (up for the apps, say) is swiping, and used to open arrange mode instead.
                .pointerInput(editor.editing) {
                    if (editor.editing) return@pointerInput
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        // Only the home screen itself: a hold inside the open app drawer is the drawer's business, and one
                        // on an app, folder or the clock is theirs (they take the touch first). With the layout locked those
                        // have no hold of their own, so this one opened arrange mode and the app as well.
                        if (drawer.isShown || down.isConsumed) return@awaitEachGesture
                        fun moved(c: androidx.compose.ui.input.pointer.PointerInputChange, slop: Float) = (c.position - down.position).getDistance() > slop
                        // Lifted, moved or taken by something else before the long-press time: not a hold.
                        val early = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                            var ended = false
                            while (!ended) {
                                val e = awaitPointerEvent()
                                val c = e.changes.firstOrNull { it.id == down.id }
                                // A second finger makes it a pinch or two-finger swipe, not a hold.
                                ended = c == null || !c.pressed || c.isConsumed || moved(c, viewConfiguration.touchSlop) || e.changes.count { it.pressed } > 1
                            }
                            true
                        }
                        if (early != null) return@awaitEachGesture
                        // Held. It's a hold if the finger then lifts or keeps still a moment more; moving on is a swipe.
                        // The moment is long enough for a finger that rests before swiping, as many people's do.
                        val swiped = withTimeoutOrNull(450L) {
                            var result: Boolean? = null
                            while (result == null) {
                                val e = awaitPointerEvent()
                                val c = e.changes.firstOrNull { it.id == down.id }
                                result = when {
                                    e.changes.count { it.pressed } > 1 -> true
                                    c == null || !c.pressed -> false
                                    moved(c, viewConfiguration.touchSlop * 2) -> true
                                    else -> null
                                }
                            }
                            result
                        } ?: false
                        // An item's own hold opens arrange mode with that item picked; this one mustn't undo it.
                        if (!swiped && !editor.editing && !drawer.isShown) { haptics.longPress(); editor.open(null) }
                    }
                }
                // Two fingers: a pinch in or out, or a swipe up, down, left or right together. Watched before anything else sees the
                // touch, and once a second finger is down the touch is theirs, so the one-finger swipes and the pages
                // under it don't also act on it.
                .pointerInput(editor.editing) {
                    if (editor.editing) return@pointerInput
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false, pass = androidx.compose.ui.input.pointer.PointerEventPass.Initial)
                        // Over the open app pages or the pause screen the touch is theirs: not even watched, so two fingers
                        // can still scroll there.
                        if (drawer.isShown || pending != null) return@awaitEachGesture
                        touch.touchStart()
                        var ended = false
                        try {
                            while (true) {
                                val e = awaitPointerEvent(androidx.compose.ui.input.pointer.PointerEventPass.Initial)
                                val down = e.changes.filter { it.pressed }
                                // Once a second finger is down the touch is theirs, so the one-finger swipes and the pages
                                // under it don't also act on it.
                                if (touch.fingers(down.map { it.id.value to it.position })) e.changes.forEach { it.consume() }
                                if (down.isEmpty()) break
                            }
                            ended = true
                        } finally {
                            // Also when the watch is restarted mid-gesture: nothing runs, and its hint goes.
                            touch.touchEnd(cancelled = !ended, allowed = !drawer.isShown && pending == null)
                        }
                    }
                }
                .pointerInput(editor.editing) {
                    if (editor.editing) return@pointerInput
                    var tracker = VelocityTracker()
                    // Home's swipes only for touches that start on home: over the open app pages (or the pause screen)
                    // they took slow, slightly angled scrolls away from the list. The pages handle their own drags.
                    detectDragGesturesUnless(
                        skip = { drawer.isShown || pending != null },
                        onDragStart = { at -> tracker = VelocityTracker(); touch.oneStart(at) },
                        onDragEnd = {
                            val v = tracker.calculateVelocity().y
                            when (touch.oneEnd(v, drawer.value > 0f)) {
                                com.zpic.launcher.ui.SwipePath.Release.OpenPages -> drawer.open()
                                com.zpic.launcher.ui.SwipePath.Release.SettlePages -> drawer.settle(-v)
                                else -> Unit
                            }
                        },
                        onDragCancel = { touch.oneCancel(); if (drawer.value > 0f) drawer.settle(0f) },
                        onDrag = { change, delta: Offset ->
                            change.consume()
                            tracker.addPointerInputChange(change)
                            touch.oneMove(delta.x, delta.y, drawer.value > 0f)?.let { drawer.drag(it) }
                        },
                    )
                },
        ) {
            // The search widget opens Zpic's own search: the app pages with the keyboard up.
            val openSearch = remember(drawer) { { drawer.open(); focusSearch = true } }
            // With the app pages over it, home's widgets rest: nothing on it can be seen.
            // Home moved as a whole (pulled by a gesture, shrinking under the app pages, settling back on return): joined
            // shelves melt off the screen's edge for it, as they do for a page turn, rather than leaving a gap.
            val follows = motion.gestures
            val shifted = remember(follows) { { swipe.shiftsHome(follows) || drawer.value > .002f || leaving.value < .999f } }
            androidx.compose.runtime.CompositionLocalProvider(com.zpic.launcher.ui.LocalOpenSearch provides openSearch, com.zpic.launcher.ui.LocalHomeCovered provides homeHidden, com.zpic.launcher.ui.LocalHomeShifted provides shifted) {
            HomePages(
                apps, settings, dots, waiting, ink, iconColors, resume, home, mode?.page ?: -1, editor,
                onLaunch = open,
                onMenu = { haptics.longPress(); menu = it },
                onAddWidget = { widgetPage = it },
                onSettings = { openSettings(it) },
                // With more than one page, a swipe right on the first page or left on the last has no page to turn
                // to: it runs that swipe's gesture instead, with the same hint.
                onEdgeStart = touch::edgeStart,
                onEdgeSwipe = touch::edgePull,
                onConfigure = { item -> runCatching { app.widgetHost.startAppWidgetConfigureActivityForResult(this@MainActivity, item.widgetId, 0, REQUEST_SETUP_AGAIN, null) } },
                toMain = homeHere,
                modifier = Modifier.graphicsLayer {
                    // Clamped: the sheet's spring may pass 1, and home mustn't move on past where it rests.
                    val p = drawer.value.coerceIn(0f, 1f)
                    val full = when (effect) { com.zpic.launcher.data.DrawerEffect.Rise -> .08f; com.zpic.launcher.data.DrawerEffect.Fade -> .05f; com.zpic.launcher.data.DrawerEffect.Slide -> .03f; com.zpic.launcher.data.DrawerEffect.Grow -> .06f }
                    // Under compact pages home stays exactly as it was: not dimmed, shrunk or moved. It gives way only
                    // as the pages are raised to full height, or fades out for the clock that takes its place.
                    val k = if (compactPages) raised() else 1f
                    // A pinch draws home in a little, or spreads it, as the fingers move.
                    val s = (1f - p * full * k) * leaving.value * swipe.shownPinchScale()
                    scaleX = s; scaleY = s
                    val fade = if (effect == com.zpic.launcher.data.DrawerEffect.Slide) 1.4f else 2.4f
                    alpha = if (clockAbove) 1f - (p * 2.4f).coerceIn(0f, 1f) else 1f - (p * fade * k).coerceIn(0f, 1f)
                    translationY = if (effect == com.zpic.launcher.data.DrawerEffect.Rise) -p * 64.dp.toPx() * k else 0f
                    // The pull of a swipe on home, eased so it gives a little and then resists.
                    translationX = swipe.shownPullX()
                    if (effect != com.zpic.launcher.data.DrawerEffect.Rise || p == 0f) translationY += swipe.shownPullY()
                    // Home blurs as the app pages come over it, a heavy frosted backdrop while it's moving. Only while
                    // home can still be seen: once it has faded out, the blur would cost a pass for nothing.
                    // Off unless chosen: a full-screen blur every frame of a pull was the heaviest thing on slower phones.
                    renderEffect = if (settings.blurOn && !clockAbove && p > .01f && p < .64f && k > .5f)
                        androidx.compose.ui.graphics.BlurEffect(p * 36.dp.toPx(), p * 36.dp.toPx(), androidx.compose.ui.graphics.TileMode.Decal) else null
                    transformOrigin = TransformOrigin(.5f, .35f)
                },
            )
            }
            if (motion.hints) com.zpic.launcher.ui.GestureHint(swipe, apps, settings)
            // The app pages are one plain sheet with rounded top corners that straighten as it opens.
            val sheetColor = (settings.drawerColor?.let { Color(it) } ?: androidx.compose.material3.MaterialTheme.colorScheme.surface).copy(alpha = settings.drawerOpacity * if (settings.surfaceStyle == com.zpic.launcher.data.SurfaceStyle.Blur) .86f else 1f)
            // Built once, a moment after home first shows, and kept: building the app pages on the first frame of a swipe
            // was the hitch as they opened. While closed they're kept out of sight below the screen (see below).
            var drawerBuilt by remember { mutableStateOf(false) }
            // Built, they were still never drawn while closed (placed off screen, fully transparent), so the first
            // opening did every first-draw job at once: each row's drawing recorded, every icon sent to the GPU, the
            // drawing code loaded. Measured on the emulator, that first opening was four frames of 200 to 400 ms. So
            // once the icons have had time to arrive, the pages are drawn for a few frames where they'd be, all but
            // invisible (1% opacity, touches held back), and the first real opening finds all of that done.
            var drawerWarming by remember { mutableStateOf(false) }
            LaunchedEffect(Unit) {
                kotlinx.coroutines.delay(1500); drawerBuilt = true
                kotlinx.coroutines.delay(1500)
                if (!drawer.isShown) {
                    drawerWarming = true
                    repeat(3) { androidx.compose.runtime.withFrameNanos { } }
                    drawerWarming = false
                }
            }
            val warmingNow = drawerWarming && !drawerShown
            // Above compact pages, home (or the clock) is still there to see: a tap on it, or a drag down, puts the
            // pages away. No shade over it: home looks just as it did.
            if (clockAbove && drawerShown) com.zpic.launcher.ui.PagesClock(settings, ink, resume, Modifier.fillMaxWidth().fillMaxHeight(1f - com.zpic.launcher.data.COMPACT_PAGES).graphicsLayer {
                alpha = ((drawer.value - .3f) / .5f).coerceIn(0f, 1f) * (1f - raised())
                translationY = (1f - drawer.value.coerceIn(0f, 1f)) * 32.dp.toPx() - raised() * 48.dp.toPx()
            })
            if (compactPages && drawerShown) Box(
                Modifier.fillMaxSize()
                    .pointerInput(Unit) { detectTapGestures { drawer.close() } }
                    .pointerInput(Unit) {
                        detectVerticalDragGestures(
                            onDragEnd = { drawer.settle(0f) }, onDragCancel = { drawer.settle(0f) },
                        ) { change, dy -> change.consume(); drawer.drag(-dy) }
                    },
            )
            if (drawerShown || drawerBuilt) Box(
                Modifier
                    // While closed they're placed off the bottom of the screen, where they draw nothing and take no
                    // touches. Measured but not placed at all, as they were, Compose stopped redrawing them: after quick
                    // swipes the pages came back showing an old picture of the list while the real one moved under the
                    // finger, so it looked as if nothing scrolled and taps opened the wrong apps.
                    .then(if (drawerShown || warmingNow) Modifier else Modifier.layout { m, c -> val pl = m.measure(c); layout(pl.width, pl.height) { pl.place(0, c.maxHeight.coerceAtLeast(pl.height) * 2) } })
                    // The warm-up's few frames take no touches: one landing then would open an app nobody saw.
                    .then(if (warmingNow) Modifier.pointerInput(Unit) {
                        awaitPointerEventScope { while (true) awaitPointerEvent(androidx.compose.ui.input.pointer.PointerEventPass.Initial).changes.forEach { it.consume() } }
                    } else Modifier)
                    .fillMaxSize()
                    // Compact: only the lower part of the screen, home in view above it.
                    .then(if (compactPages) Modifier.layout { m, c ->
                        val h = (c.maxHeight * tallness).toInt().coerceIn(0, c.maxHeight)
                        val pl = m.measure(c.copy(minHeight = h, maxHeight = h))
                        layout(c.maxWidth, c.maxHeight) { pl.place(0, c.maxHeight - h) }
                    } else Modifier)
                    .graphicsLayer {
                    val p = drawer.value
                    // Past 1 the spring stretches the sheet from its base, so overshoot never bares the wallpaper below it.
                    when (effect) {
                        com.zpic.launcher.data.DrawerEffect.Rise -> translationY = (1f - p).coerceAtLeast(0f) * heightPx * .42f
                        com.zpic.launcher.data.DrawerEffect.Slide -> translationY = (1f - p).coerceAtLeast(0f) * heightPx * .8f
                        com.zpic.launcher.data.DrawerEffect.Fade -> {
                            val k = .94f + .06f * p.coerceIn(0f, 1f); scaleX = k
                            translationY = (1f - p).coerceAtLeast(0f) * 24.dp.toPx()
                        }
                        // Grows from just under full size, from the middle, as it fades in: no travel at all.
                        com.zpic.launcher.data.DrawerEffect.Grow -> scaleX = sheetGrow(p)
                    }
                    alpha = if (warmingNow) .01f else sheetAlpha(effect, p)
                    scaleY = when (effect) {
                        com.zpic.launcher.data.DrawerEffect.Fade -> .94f + .06f * p.coerceIn(0f, 1f)
                        com.zpic.launcher.data.DrawerEffect.Grow -> sheetGrow(p)
                        else -> 1f
                    } + (p - 1f).coerceAtLeast(0f) * .04f
                    transformOrigin = TransformOrigin(.5f, if (effect == com.zpic.launcher.data.DrawerEffect.Grow) .5f else 1f)
                    // Compact pages keep round top corners, a card risen over home; they straighten as it's raised.
                    val corner = maxOf((1f - p).coerceIn(0f, 1f) * 36.dp.toPx(), if (compactPages) (1f - raised()) * 28.dp.toPx() else 0f)
                    // Rising from below, the bottom edge is off screen; grown or faded in from a smaller size it shows,
                    // and square there under round top corners it looked broken.
                    val bottom = if (effect == com.zpic.launcher.data.DrawerEffect.Grow || effect == com.zpic.launcher.data.DrawerEffect.Fade) corner else 0f
                    shape = androidx.compose.foundation.shape.RoundedCornerShape(corner, corner, bottom, bottom)
                    clip = true
                }
                    .drawBehind { drawRect(sheetColor) },
            ) {
                // The sheet arrives first and its contents follow, so the list never floats over home's widgets mid-pull.
                Box(Modifier.graphicsLayer { alpha = if (warmingNow) 1f else ((drawer.value - .28f) / .32f).coerceIn(0f, 1f) }) {
                    AppDrawer(backdrop = false, compact = compactPages, tall = raisedNow,
                        onHandle = { d -> when { d > 0 -> pagesTall = true; d < 0 && pagesTall -> pagesTall = false; d < 0 -> drawer.close(); else -> pagesTall = !pagesTall } },
                        apps = apps, settings = settings, visibility = visibility, dots = dots, controller = drawer, haptics = haptics, onLaunch = open,
                        onMenu = { haptics.longPress(); menu = it },
                        onSearchWeb = { SystemActions.webSearch(this@MainActivity, it) },
                        onSettings = { openSettings() },
                        focusSearch = focusSearch,
                        onSearchFocused = { focusSearch = false },
                    )
                }
            }
            pending?.let { (entry, bounds) ->
                PauseOverlay(
                    entry.label(settings), settings.pauseSeconds, LaunchGate.opensToday(settings, entry.key, LaunchGate.day()),
                    onOpen = { pending = null; launch(entry, bounds, fromPages = drawer.isOpen) },
                    onCancel = { pending = null },
                )
            }
        }
        menu?.let { AppMenu(it, settings, app.settings, ::placeApp) { menu = null } }
        // Double-tap is set to lock the screen out of the box; until that's allowed, say what it needs and offer
        // both ways forward, rather than open a settings page out of nowhere.
        if (lockHelp) androidx.compose.material3.AlertDialog(
            onDismissRequest = { lockHelp = false },
            title = { androidx.compose.material3.Text("Allow this gesture?") },
            text = {
                androidx.compose.material3.Text(
                    "Turn on \"Zpic gestures and island\" in Accessibility. It only locks, shows recent apps or takes a screenshot when you ask, and never reads what's in your apps. Or choose another gesture for this." +
                        // Installed from outside the Play Store, Android 13 and later grey the switch out until allowed in App info.
                        if (android.os.Build.VERSION.SDK_INT >= 33) "\n\nIf its switch is greyed out: open App info, tap ⋮ (top right), choose Allow restricted settings, then come back and turn it on." else "",
                )
            },
            confirmButton = {
                androidx.compose.material3.TextButton({
                    lockHelp = false
                    SystemActions.start(this, android.content.Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS))
                }) { androidx.compose.material3.Text("Turn it on") }
            },
            dismissButton = {
                androidx.compose.foundation.layout.Row {
                    if (android.os.Build.VERSION.SDK_INT >= 33) androidx.compose.material3.TextButton({
                        lockHelp = false
                        SystemActions.start(this@MainActivity, android.content.Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, android.net.Uri.fromParts("package", packageName, null)))
                    }) { androidx.compose.material3.Text("App info") }
                    androidx.compose.material3.TextButton({ lockHelp = false; openSettings(SettingsActivity.ROUTE_GESTURES) }) { androidx.compose.material3.Text("Change gesture") }
                }
            },
        )
        if (widgetPage >= 0) WidgetSheet(
            settings, remember(settings) { com.zpic.launcher.ui.zpicWidgets(settings, app.home.items) },
            onDismiss = { widgetPage = -1 },
            onZpic = { w ->
                val page = widgetPage
                widgetPage = -1
                // Shown and selected where it landed, as an app's widget is, so it's never out of sight.
                app.home.addZpicWidget(w, page, settings)?.let { homeEditor.open(it) } ?: SystemActions.toast(this, "No room for this widget")
            },
        ) { provider ->
            val page = widgetPage
            widgetPage = -1
            // A flow that never came back is over: free its widget before starting another.
            abandonWidget()
            pendingWidget = PendingWidget(app.widgetHost.allocateAppWidgetId(), page)
            bindWidget(provider)
        }
    }

    // Pure black always draws the dark theme (see ZpicTheme), so the bars over it need light icons.
    private fun isNightTheme(s: Settings) = s.pureBlack || when (s.themeMode) {
        com.zpic.launcher.data.ThemeMode.Light -> false
        com.zpic.launcher.data.ThemeMode.Dark -> true
        else -> resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK == android.content.res.Configuration.UI_MODE_NIGHT_YES
    }

    /** Lives with the activity so a widget placed after a setup screen can be selected straight away. */
    /** Arranging home: one session for every way of moving things on it. */
    private val homeEditor by lazy { ArrangeSession(app.home) }

    private data class PendingWidget(val id: Int, val page: Int)

    /**
     * The widget being added, kept on disk: Android may stop Zpic while a permission or setup screen is open,
     * and the answer then arrives at a new copy of this activity, which must still know what it was for.
     */
    private val flow by lazy { getSharedPreferences("widget_flow", MODE_PRIVATE) }
    private var pendingWidget: PendingWidget?
        get() = flow.getInt("id", -1).takeIf { it != -1 }?.let { PendingWidget(it, flow.getInt("page", 0)) }
        set(v) = flow.edit { if (v == null) clear() else putInt("id", v.id).putInt("page", v.page) }

    /** True while a permission or setup screen for the pending widget is open; only ever in memory. */
    private var awaiting = false

    private fun bindWidget(provider: AppWidgetProviderInfo) {
        val id = pendingWidget?.id ?: return
        // Bound for the profile it comes from, so work widgets work too.
        if (AppWidgetManager.getInstance(this).bindAppWidgetIdIfAllowed(id, provider.profile, provider.provider, null)) configureWidget()
        else {
            awaiting = true
            @Suppress("DEPRECATION") startActivityForResult(
                Intent(AppWidgetManager.ACTION_APPWIDGET_BIND)
                    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
                    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, provider.provider)
                    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER_PROFILE, provider.profile),
                REQUEST_BIND,
            )
        }
    }

    private fun configureWidget() {
        val id = pendingWidget?.id ?: return
        val info = AppWidgetManager.getInstance(this).getAppWidgetInfo(id)
        val setup = info?.configure
        // A widget whose setup is optional starts with its defaults, as on the phone's own launcher; it can be set up later.
        val optional = Build.VERSION.SDK_INT >= 31 && info != null && info.widgetFeatures and AppWidgetProviderInfo.WIDGET_FEATURE_CONFIGURATION_OPTIONAL != 0
        if (setup == null || optional) { placeWidget(); return }
        // Started by the system for us, which reaches setup screens that aren't exported to launchers and those
        // in a work profile. If even that fails, the widget still works with its defaults.
        runCatching { awaiting = true; app.widgetHost.startAppWidgetConfigureActivityForResult(this, id, 0, REQUEST_SETUP_NEW, null) }
            .onFailure { awaiting = false; placeWidget() }
    }

    /** Both screens report back here, including to a copy of this activity started after Zpic was stopped. */
    @Deprecated("The widget host's setup call reports back only here.")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        @Suppress("DEPRECATION") super.onActivityResult(requestCode, resultCode, data)
        when (requestCode) {
            REQUEST_BIND -> { awaiting = false; if (resultCode == RESULT_OK) configureWidget() else abandonWidget() }
            REQUEST_SETUP_NEW -> { awaiting = false; if (resultCode == RESULT_OK) placeWidget() else abandonWidget() }
        }
    }

    private fun placeWidget() {
        val w = pendingWidget ?: return
        pendingWidget = null
        val spec = AppWidgetManager.getInstance(this).getAppWidgetInfo(w.id)?.spec(this)
        val s = app.settings.settings.value
        // The real page size, measured by the home screen, so the widget gets the cells it actually needs.
        val page = homeEditor.pageSize
        val cw = (if (page.width > 0) page.width.toFloat() else resources.displayMetrics.widthPixels * .92f) / s.homeColumns
        val ch = (if (page.height > 0) page.height.toFloat() else resources.displayMetrics.heightPixels * .78f) / s.homeRows
        val want = widgetStartSpan(spec, cw, ch, s.homeColumns, s.homeRows)
        val limits = widgetLimits(spec, cw, ch, s.homeColumns, s.homeRows)
        // Fills the gap it lands in at the largest size it allows; the binding is released if there's no room at all.
        val id = app.home.placeWidget(w.id, w.page, want, limits.minX to limits.minY)
        if (id != null) homeEditor.open(id) else SystemActions.toast(this, "No room for this widget")
    }

    private fun abandonWidget() {
        pendingWidget?.let { app.widgetHost.deleteAppWidgetId(it.id) }
        pendingWidget = null
    }

    private fun placeApp(entry: AppEntry) {
        // Said out loud either way: silently doing nothing looked broken.
        if (app.home.holds(entry.key)) { SystemActions.toast(this, "${entry.label(app.settings.settings.value)} is already on your home screen"); return }
        val added = app.home.addApps(listOf(entry.key))
        val page = app.home.items.firstOrNull { it.id in added }?.page
        SystemActions.toast(this, if (page == null) "No room on your home screen" else "Added to home screen, page ${page + 1}")
    }
}

/** Where the app pages' top edge is on screen, px, for each opening effect: what the sheet's layer does to it. */
internal fun sheetTop(effect: com.zpic.launcher.data.DrawerEffect, p: Float, height: Float, density: Float): Float {
    val stretch = (p - 1f).coerceAtLeast(0f) * .04f
    return when (effect) {
        com.zpic.launcher.data.DrawerEffect.Rise -> (1f - p).coerceAtLeast(0f) * height * .42f - height * stretch
        com.zpic.launcher.data.DrawerEffect.Slide -> (1f - p).coerceAtLeast(0f) * height * .8f - height * stretch
        com.zpic.launcher.data.DrawerEffect.Fade -> (1f - p).coerceAtLeast(0f) * 24f * density + height * (1f - (.94f + .06f * p.coerceIn(0f, 1f)) - stretch)
        // Scaled from the middle, so its top comes in by half of what it's short of full size.
        com.zpic.launcher.data.DrawerEffect.Grow -> height * (1f - sheetGrow(p)) / 2f - height * stretch / 2f
    }
}

/** How big the Grow sheet is at [p], .9 closed to 1 open. */
internal fun sheetGrow(p: Float): Float = .9f + .1f * p.coerceIn(0f, 1f)

internal fun sheetAlpha(effect: com.zpic.launcher.data.DrawerEffect, p: Float): Float = when (effect) {
    // Solid early, so home doesn't show through the sheet while the list arrives.
    com.zpic.launcher.data.DrawerEffect.Rise -> (p * 3.5f).coerceIn(0f, 1f)
    com.zpic.launcher.data.DrawerEffect.Slide -> (p * 5f).coerceIn(0f, 1f)
    com.zpic.launcher.data.DrawerEffect.Fade -> p.coerceIn(0f, 1f)
    com.zpic.launcher.data.DrawerEffect.Grow -> (p * 2f).coerceIn(0f, 1f)
}

/** Permission to bind a widget being added. */
private const val REQUEST_BIND = 9
/** Setup for a widget being added, whose answer decides whether it's placed. */
private const val REQUEST_SETUP_NEW = 8
/** Setup again for a placed widget; nothing waits on its answer. */
private const val REQUEST_SETUP_AGAIN = 7

private fun CoroutineScope.launchSafely(block: suspend () -> Unit) {
    launch { runCatching { block() } }
}
