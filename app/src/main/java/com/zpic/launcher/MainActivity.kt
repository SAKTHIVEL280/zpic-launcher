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
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.util.addPointerInputChange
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
import com.zpic.launcher.ui.HomeEditor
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
import com.zpic.launcher.ui.showsGesture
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
            Intent(this, SettingsActivity::class.java).putExtra(SettingsActivity.ROUTE, route)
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
        val visibility = remember(settings.modes, settings.manualMode, settings.modeOff, settings.modeOffUntil, settings.hidden, settings.drawerFolders, resumeForMode, hourTick) { AppVisibility.now(settings) }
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
        val density = androidx.compose.ui.platform.LocalDensity.current
        val effect = settings.drawerEffect
        DisposableEffect(Unit) {
            app.widgetHost.onLongPress = { id ->
                // A locked layout keeps Android widgets where they are, as it does Zpic's own items.
                if (!app.settings.settings.value.lockLayout) app.home.items.firstOrNull { it.widgetId == id || id in it.stack }?.let { cell ->
                    haptics.longPress()
                    // Picked up as well as selected, so the same touch can carry it, with no zoom until it's put down.
                    editor.holdZoom = true
                    editor.open(cell.id); editor.dragged = cell; editor.dragOffset = Offset.Zero; editor.dragPage = cell.page
                    editor.grabX = editor.pageSize.width.toFloat() / app.settings.settings.value.homeColumns * cell.spanX / 2f
                }
            }
            app.widgetHost.onHoldMove = { _, x, y -> if (editor.dragged != null) editor.dragOffset = Offset(x, y) }
            app.widgetHost.onHoldEnd = { _, ok ->
                val d = editor.dragged
                val s = app.settings.settings.value
                val cw = editor.pageSize.width.toFloat() / s.homeColumns; val ch = editor.pageSize.height.toFloat() / s.homeRows
                // Moved less than a cell: it was just a hold, so it stays put and selected.
                if (ok && d != null && !s.lockLayout && cw > 0f && ch > 0f && editor.dragOffset.getDistance() > minOf(cw, ch) / 2) {
                    app.home.move(d.copy(page = editor.dragPage, col = ((d.col * cw + editor.dragOffset.x) / cw).roundToInt(), row = ((d.row * ch + editor.dragOffset.y) / ch).roundToInt()))
                    haptics.confirm()
                }
                editor.dragged = null; editor.holdZoom = false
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
        val drawerUp by remember { derivedStateOf { drawer.value > .5f } }
        val drawerShown by remember { derivedStateOf { drawer.isShown } }
        LaunchedEffect(light, drawerUp, settings.themeMode, settings.pureBlack, settings.drawerColor, settings.drawerOpacity) {
            val controller = androidx.core.view.WindowCompat.getInsetsController(window, view)
            // Over the app pages the icons follow the pages' colour: a colour of your own, when it's solid enough to
            // be what's behind them, or else the theme.
            val sheet = settings.drawerColor?.takeIf { settings.drawerOpacity >= .5f }?.let { Color(it).luminance() > .5f }
            val lightBars = if (drawerUp) sheet ?: !isNightTheme(settings) else light
            controller.isAppearanceLightStatusBars = lightBars
            controller.isAppearanceLightNavigationBars = lightBars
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
        val usableNow: (GestureBinding?) -> GestureBinding? = { b ->
            b?.takeIf { when (it.action) { Gesture.None -> false; Gesture.App -> apps.any { a -> a.key == it.app }; Gesture.Arrange -> !settings.lockLayout; else -> true } }
        }
        val usable by rememberUpdatedState(usableNow)
        // The one-finger firing distance, for the edge swipe too: it read the shared hint's, which a two-finger gesture
        // had set to its own.
        val oneFire = with(density) { 64.dp.toPx() } * settings.gestureReach
        /** Two fingers are down: a page drag they cut short isn't a released edge swipe. */
        val twoDown = remember { BooleanArray(1) }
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
                        onDoubleTap = { at -> usable(settings.doubleTap)?.let { haptics.tick(); latestGesture(it) } },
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
                .pointerInput(settings.pinchIn, settings.pinchOut, settings.twoFingerUp, settings.twoFingerDown, settings.twoFingerLeft, settings.twoFingerRight, editor.editing, settings.gestureQuiet, motion) {
                    if (editor.editing) return@pointerInput
                    val slop = 56.dp.toPx()
                    fun bindingFor(k: com.zpic.launcher.ui.GestureKind?) = when (k) {
                        com.zpic.launcher.ui.GestureKind.PinchIn -> settings.pinchIn
                        com.zpic.launcher.ui.GestureKind.PinchOut -> settings.pinchOut
                        com.zpic.launcher.ui.GestureKind.TwoLeft -> settings.twoFingerLeft
                        com.zpic.launcher.ui.GestureKind.TwoRight -> settings.twoFingerRight
                        com.zpic.launcher.ui.GestureKind.TwoUp -> settings.twoFingerUp
                        com.zpic.launcher.ui.GestureKind.TwoDown -> settings.twoFingerDown
                        else -> null
                    }.let { usable(it) }
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false, pass = androidx.compose.ui.input.pointer.PointerEventPass.Initial)
                        // Over the open app pages or the pause screen the touch is theirs: not even watched, so two fingers
                        // can still scroll there.
                        if (drawer.isShown || pending != null) return@awaitEachGesture
                        var two = false
                        var tracked = false
                        // Held once its hint shows: turning the fingers afterwards can't make it another gesture.
                        val path = com.zpic.launcher.ui.TwoFingerPath(slop) { bindingFor(it) != null }
                        var startDist = 0f; var startX = 0f; var startY = 0f; var lastDist = 0f; var lastX = 0f; var lastY = 0f
                        // The same two fingers throughout: one lifting and another landing used to jump the middle
                        // against where the first pair started, making a gesture out of nothing.
                        var firstId: androidx.compose.ui.input.pointer.PointerId? = null
                        var secondId: androidx.compose.ui.input.pointer.PointerId? = null
                        var pairLost = false
                        try {
                        while (true) {
                            val e = awaitPointerEvent(androidx.compose.ui.input.pointer.PointerEventPass.Initial)
                            val down = e.changes.filter { it.pressed }
                            if (down.size >= 2 && !two) { firstId = down[0].id; secondId = down[1].id }
                            val pa = down.firstOrNull { it.id == firstId }; val pb = down.firstOrNull { it.id == secondId }
                            if (two && (pa == null || pb == null)) pairLost = true
                            if (down.size >= 2 && pa != null && pb != null && !pairLost) {
                                val a = pa.position; val b = pb.position
                                val d = (a - b).getDistance(); val cx = (a.x + b.x) / 2f; val cy = (a.y + b.y) / 2f
                                if (!two) { two = true; twoDown[0] = true; startDist = d; startX = cx; startY = cy }
                                lastDist = d; lastX = cx; lastY = cy
                                e.changes.forEach { it.consume() }
                                // As it's made: its hint (in the middle for a pinch, at the far edge for a swipe) and home
                                // giving with the fingers, read early from a third of the distance that runs it.
                                val now = path.now(lastDist - startDist, lastX - startX, lastY - startY)
                                val nb = now?.let { bindingFor(it.first) }
                                if (now != null && nb != null) {
                                    val (k, along) = now
                                    val (dir, amount) = when (k) {
                                        com.zpic.launcher.ui.GestureKind.PinchIn, com.zpic.launcher.ui.GestureKind.PinchOut -> 3 to along
                                        com.zpic.launcher.ui.GestureKind.TwoLeft -> -1 to -along
                                        com.zpic.launcher.ui.GestureKind.TwoRight -> 1 to along
                                        com.zpic.launcher.ui.GestureKind.TwoUp -> -2 to -along
                                        else -> 2 to along
                                    }
                                    swipe.track(nb, dir, amount, slop, haptics, k, settings.showsGesture(k))
                                    tracked = true
                                } else if (tracked) swipe.track(null, 0, 0f, slop, null)
                            } else if (two) e.changes.forEach { it.consume() }
                            if (down.isEmpty()) break
                        }
                        } finally {
                            // Also when the watch is restarted mid-gesture (a gesture setting changed): its hint used to stay up.
                            twoDown[0] = false
                            if (tracked) swipe.release(scope, motion)
                        }
                        if (two) {
                            val k = path.result(lastDist - startDist, lastX - startX, lastY - startY)
                            val b = bindingFor(k)
                            // Home's alone: a pinch over the open app pages or the pause screen is theirs, not home's.
                            // One tick: its hint already ticked as it armed, unless it ran quietly.
                            if (b != null && !drawer.isShown && pending == null) {
                                if (!tracked || k == null || !settings.showsGesture(k)) haptics.tick()
                                latestGesture(b)
                            }
                        }
                    }
                }
                .pointerInput(settings.swipeDown, settings.swipeLeft, settings.swipeRight, editor.editing, settings.gestureReach, motion, settings.gestureQuiet) {
                    if (editor.editing) return@pointerInput
                    var vertical: Boolean? = null
                    var engaged = false
                    /**
                     * The swipe this touch has become, once its hint is plainly showing (1 right, -1 left, 2 down; 0 not
                     * yet). From then on turning the finger doesn't turn it into another: a swipe left held and then
                     * drawn downward used to switch to swipe down's gesture halfway.
                     */
                    var locked = 0
                    /**
                     * Ruled out once another swipe's hint has started to show, well before the lock: a swipe left whose
                     * label was already up, bent downward before it locked, still ran swipe down. Up stays possible
                     * until the lock, for a thumb arc that starts level and bends up into the app pages.
                     */
                    var noDown = false
                    var noSide = false
                    var dx = 0f; var dy = 0f
                    var tracker = VelocityTracker()
                    val fire = 64.dp.toPx() * settings.gestureReach
                    swipe.fire = fire
                    // The swipe that letting go here would run, for the hint and the pull; null for none.
                    fun pending(): GestureBinding? = when {
                        // Locked: that swipe alone, and nothing once the finger is back past where it started.
                        locked == 2 -> settings.swipeDown.takeIf { dy > 0f }
                        locked == 1 -> settings.swipeRight.takeIf { dx > 0f }
                        locked == -1 -> settings.swipeLeft.takeIf { dx < 0f }
                        vertical == true && dy > 0f && !engaged && !noDown -> settings.swipeDown
                        vertical == false && dx > 0f && !noSide -> settings.swipeRight
                        vertical == false && dx < 0f && !noSide -> settings.swipeLeft
                        else -> null
                    }.let { usable(it) }
                    fun follow() {
                        val b = pending()
                        val dir = when { b == null -> 0; locked != 0 -> locked; vertical == true -> 2; dx > 0f -> 1; else -> -1 }
                        val amount = if (dir == 2) dy else dx
                        val kind = when (dir) { 2 -> com.zpic.launcher.ui.GestureKind.SwipeDown; 1 -> com.zpic.launcher.ui.GestureKind.SwipeRight; else -> com.zpic.launcher.ui.GestureKind.SwipeLeft }
                        swipe.track(b, dir, amount, fire, haptics, kind, settings.showsGesture(kind))
                        // Half way to firing, where its hint has fully shown: early enough to hold, late enough that a
                        // thumb arc starting nearly level and bending up into a swipe up isn't caught sideways.
                        if (locked == 0 && b != null && abs(amount) >= fire * .5f) locked = dir
                        // Its hint has started to show: from here it can't turn into the swipe across from it.
                        if (b != null && abs(amount) >= fire * .15f) { if (dir == 2) noSide = true else noDown = true }
                    }
                    // Home's swipes only for touches that start on home: over the open app pages (or the pause screen)
                    // they took slow, slightly angled scrolls away from the list. The pages handle their own drags.
                    detectDragGesturesUnless(
                        skip = { drawer.isShown || pending != null },
                        onDragStart = { at -> vertical = null; engaged = false; locked = 0; noDown = false; noSide = false; dx = 0f; dy = 0f; tracker = VelocityTracker(); swipe.start(at) },
                        onDragEnd = {
                            swipe.release(scope, motion)
                            val velocity = tracker.calculateVelocity()
                            // Before the code warms up, touch samples get dropped and velocity reads near zero,
                            // so a clear upward swipe counts as intent unless it ended in a real flick down.
                            if (vertical == true && locked == 0 && dy < -fire && velocity.y < 700f) drawer.open()
                            else if (vertical == true && drawer.value > 0f) drawer.settle(-velocity.y)
                            // Not after the sheet has followed the finger: a swipe up that came back down isn't a swipe down.
                            else if (vertical == true && dy > fire && !engaged && !noDown) latestGesture(settings.swipeDown)
                            else if (vertical == false && dx > fire && !noSide) latestGesture(settings.swipeRight)
                            else if (vertical == false && dx < -fire && !noSide) latestGesture(settings.swipeLeft)
                        },
                        onDragCancel = { swipe.release(scope, motion, fired = false); if (drawer.value > 0f) drawer.settle(0f) },
                        onDrag = { change, delta: Offset ->
                            change.consume()
                            tracker.addPointerInputChange(change)
                            dx += delta.x; dy += delta.y
                            // Diagonal swipes count as vertical: anything steeper than about 30 degrees from
                            // level. Deciding on abs(y) >= abs(x) made a north-east swipe up a coin flip.
                            // Read again from the whole movement until the sheet follows the finger, so a thumb arc that
                            // starts nearly level and bends upward still counts as a swipe up.
                            if (!engaged && locked == 0) vertical = abs(dy) * 1.7f >= abs(dx)
                            if (vertical == true && locked == 0 && (dy < 0 || drawer.value > 0f)) {
                                // The moment it turns vertical, the sheet catches up with the whole climb so far.
                                if (!engaged) { engaged = true; drawer.drag(-dy) } else drawer.drag(-delta.y)
                            }
                            follow()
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
            androidx.compose.runtime.CompositionLocalProvider(com.zpic.launcher.ui.LocalOpenSearch provides openSearch, com.zpic.launcher.ui.LocalHomeCovered provides drawerUp, com.zpic.launcher.ui.LocalHomeShifted provides shifted) {
            HomePages(
                apps, settings, dots, waiting, ink, iconColors, resume, home, mode?.page ?: -1, editor,
                onLaunch = open,
                onMenu = { haptics.longPress(); menu = it },
                onAddWidget = { widgetPage = it },
                onWallpaper = { editor.close(); openSettings(SettingsActivity.ROUTE_WALLPAPER) },
                onCustomize = { editor.close(); openSettings() },
                onSettingsPage = { openSettings(it) },
                // With more than one page, a swipe right on the first page or left on the last has no page to turn
                // to: it runs that swipe's gesture instead, with the same hint.
                onEdgeSwipe = { dx, done ->
                    val b = usable(if (dx > 0f) settings.swipeRight else settings.swipeLeft)?.takeIf { !editor.editing && !drawer.isShown }
                    val kind = if (dx > 0f) com.zpic.launcher.ui.GestureKind.SwipeRight else com.zpic.launcher.ui.GestureKind.SwipeLeft
                    // A second finger landing cut the page drag short: that's a two-finger gesture, not this swipe.
                    val cut = twoDown[0]
                    if (b != null && !done && dx != 0f && !cut) swipe.track(b, if (dx > 0f) 1 else -1, dx, oneFire, haptics, kind, settings.showsGesture(kind))
                    // Brought all the way back: nothing will run, so nothing shows.
                    else if (!done && (dx == 0f || cut)) swipe.track(null, 0, 0f, oneFire, null)
                    if (done) { swipe.release(scope, motion); if (b != null && !cut && abs(dx) >= oneFire) latestGesture(b) }
                },
                onConfigure = { item -> runCatching { app.widgetHost.startAppWidgetConfigureActivityForResult(this@MainActivity, item.widgetId, 0, REQUEST_SETUP_AGAIN, null) } },
                toMain = homeHere,
                modifier = Modifier.graphicsLayer {
                    // Clamped: the sheet's spring may pass 1, and home mustn't move on past where it rests.
                    val p = drawer.value.coerceIn(0f, 1f)
                    val shrink = when (effect) { com.zpic.launcher.data.DrawerEffect.Rise -> .08f; com.zpic.launcher.data.DrawerEffect.Fade -> .05f; com.zpic.launcher.data.DrawerEffect.Slide -> .03f; com.zpic.launcher.data.DrawerEffect.Grow -> .06f }
                    // A pinch draws home in a little, or spreads it, as the fingers move.
                    val s = (1f - p * shrink) * leaving.value * swipe.pinchScale(motion.gestures)
                    scaleX = s; scaleY = s
                    alpha = 1f - (p * if (effect == com.zpic.launcher.data.DrawerEffect.Slide) 1.4f else 2.4f).coerceIn(0f, 1f)
                    translationY = if (effect == com.zpic.launcher.data.DrawerEffect.Rise) -p * 64.dp.toPx() else 0f
                    // The pull of a swipe on home, eased so it gives a little and then resists.
                    translationX = swipe.pullX(motion.gestures)
                    if (effect != com.zpic.launcher.data.DrawerEffect.Rise || p == 0f) translationY += swipe.pullY(motion.gestures)
                    // Home blurs as the app pages come over it, a heavy frosted backdrop while it's moving. Only while
                    // home can still be seen: once it has faded out, the blur would cost a pass for nothing.
                    // Off unless chosen: a full-screen blur every frame of a pull was the heaviest thing on slower phones.
                    renderEffect = if (settings.blurOn && p > .01f && p < .64f)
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
            LaunchedEffect(Unit) { kotlinx.coroutines.delay(1500); drawerBuilt = true }
            if (drawerShown || drawerBuilt) Box(
                Modifier
                    // While closed they're placed off the bottom of the screen, where they draw nothing and take no
                    // touches. Measured but not placed at all, as they were, Compose stopped redrawing them: after quick
                    // swipes the pages came back showing an old picture of the list while the real one moved under the
                    // finger, so it looked as if nothing scrolled and taps opened the wrong apps.
                    .then(if (drawerShown) Modifier else Modifier.layout { m, c -> val pl = m.measure(c); layout(pl.width, pl.height) { pl.place(0, c.maxHeight.coerceAtLeast(pl.height) * 2) } })
                    .fillMaxSize()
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
                    alpha = sheetAlpha(effect, p)
                    scaleY = when (effect) {
                        com.zpic.launcher.data.DrawerEffect.Fade -> .94f + .06f * p.coerceIn(0f, 1f)
                        com.zpic.launcher.data.DrawerEffect.Grow -> sheetGrow(p)
                        else -> 1f
                    } + (p - 1f).coerceAtLeast(0f) * .04f
                    transformOrigin = TransformOrigin(.5f, if (effect == com.zpic.launcher.data.DrawerEffect.Grow) .5f else 1f)
                    val corner = (1f - p).coerceIn(0f, 1f) * 36.dp.toPx()
                    // Rising from below, the bottom edge is off screen; grown or faded in from a smaller size it shows,
                    // and square there under round top corners it looked broken.
                    val bottom = if (effect == com.zpic.launcher.data.DrawerEffect.Grow || effect == com.zpic.launcher.data.DrawerEffect.Fade) corner else 0f
                    shape = androidx.compose.foundation.shape.RoundedCornerShape(corner, corner, bottom, bottom)
                    clip = true
                }
                    .drawBehind { drawRect(sheetColor) },
            ) {
                // The sheet arrives first and its contents follow, so the list never floats over home's widgets mid-pull.
                Box(Modifier.graphicsLayer { alpha = ((drawer.value - .28f) / .32f).coerceIn(0f, 1f) }) {
                    AppDrawer(backdrop = false,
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
                    "Turn on \"Zpic screen lock\" in Accessibility. It only locks, shows recent apps or takes a screenshot when you ask, and reads nothing. Or choose another gesture for this." +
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
    private val homeEditor = HomeEditor()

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
