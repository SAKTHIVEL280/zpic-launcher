package com.zpic.launcher.ui.settings

import com.zpic.launcher.data.withColours
import com.zpic.launcher.data.withColour
import com.zpic.launcher.data.colours
import com.zpic.launcher.data.colourOf
import com.zpic.launcher.data.ColourSlot
import androidx.compose.foundation.border
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.foundation.horizontalScroll
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.luminance
import androidx.core.net.toUri
import androidx.core.graphics.drawable.toDrawable
import android.Manifest
import android.app.Activity
import android.content.ComponentName
import android.content.Context
import androidx.core.content.ContextCompat
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.DisposableEffect
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material.icons.outlined.CheckCircle
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Bundle
import android.provider.Settings as AndroidSettings
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.outlined.Search
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material.icons.outlined.Feedback
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.Camera
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Replay
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.SelfImprovement
import androidx.compose.material.icons.outlined.Swipe
import androidx.compose.material.icons.outlined.Wallpaper
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import com.zpic.launcher.data.Updates
import com.zpic.launcher.data.Feedback
import com.zpic.launcher.system.UpdateState
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Checkbox
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.selection.selectable
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.zpic.launcher.ZpicApp
import com.zpic.launcher.data.AppEntry
import com.zpic.launcher.data.ClockStyle
import com.zpic.launcher.data.ClockMotion
import com.zpic.launcher.data.ClockTint
import com.zpic.launcher.data.ClockWeight
import com.zpic.launcher.data.DateStyle
import com.zpic.launcher.data.DrawerMode
import com.zpic.launcher.data.wallTextHelp
import com.zpic.launcher.data.moves

import com.zpic.launcher.data.FavStyle
import com.zpic.launcher.data.FontChoice
import com.zpic.launcher.data.GlyphInk
import com.zpic.launcher.data.Gesture
import com.zpic.launcher.data.GestureBinding
import com.zpic.launcher.data.HomeAlign
import com.zpic.launcher.data.HomeKind
import com.zpic.launcher.data.HomePreset
import com.zpic.launcher.data.HourFormat
import com.zpic.launcher.data.DockStyle
import com.zpic.launcher.data.SearchPosition
import com.zpic.launcher.data.ShelfTap
import com.zpic.launcher.data.gridOf
import com.zpic.launcher.data.IconShape
import com.zpic.launcher.data.IconStyle
import com.zpic.launcher.data.MotionLevel
import com.zpic.launcher.data.Palette
import com.zpic.launcher.data.RailSide
import com.zpic.launcher.data.Settings
import com.zpic.launcher.data.floats
import com.zpic.launcher.data.setHidden
import com.zpic.launcher.data.ThemeMode
import com.zpic.launcher.data.label
import com.zpic.launcher.system.Scene
import com.zpic.launcher.system.Scenes
import com.zpic.launcher.system.Tones
import com.zpic.launcher.system.UNLOCK_RANGE
import com.zpic.launcher.system.unlockMs
import com.zpic.launcher.system.DotsService
import com.zpic.launcher.system.SystemActions
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.PlayCircle
import com.zpic.launcher.system.WallpaperTarget
import com.zpic.launcher.ui.AppIcon
import com.zpic.launcher.ui.baseWidgetLook
import com.zpic.launcher.ui.AppPickerSheet
import com.zpic.launcher.ui.AppMultiPickerSheet
import com.zpic.launcher.ui.GestureDemo
import com.zpic.launcher.ui.GestureKind
import com.zpic.launcher.ui.binding
import com.zpic.launcher.ui.title
import androidx.compose.ui.graphics.drawOutline
import com.zpic.launcher.ui.takesTypeface
import com.zpic.launcher.ui.icon
import com.zpic.launcher.ui.ClockFace
import com.zpic.launcher.ui.DOCK_MAX
import com.zpic.launcher.ui.DockSheet
import com.zpic.launcher.ui.alignOf
import com.zpic.launcher.ui.clockAlignment
import com.zpic.launcher.ui.horizontal
import com.zpic.launcher.ui.FitBox
import com.zpic.launcher.ui.LocalHaptics
import com.zpic.launcher.ui.LocalMotion
import com.zpic.launcher.ui.LocalWallpaperSeed
import com.zpic.launcher.ui.ZpicTheme
import com.zpic.launcher.ui.clockDesign
import com.zpic.launcher.ui.clockDesigns
import com.zpic.launcher.ui.rememberFullSheetState
import com.zpic.launcher.ui.hasUsageAccess
import com.zpic.launcher.ui.rememberIconColors
import androidx.core.graphics.ColorUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

class SettingsActivity : ComponentActivity() {
    companion object {
        const val ROUTE = "route"
        const val ROUTE_WALLPAPER = "Wallpaper"
        const val ROUTE_HOME = "Home screen"
        const val ROUTE_GESTURES = "Gestures"
        /** The title of a row on [ROUTE]'s page to scroll to and flash, as a search result opens it. */
        const val ROW = "row"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        // The first page is Customize itself, not a page of its own.
        val direct = intent.getStringExtra(ROUTE)?.takeIf { it != "Customize" }
        val row = intent.getStringExtra(ROW)
        setContent {
            val app = application as ZpicApp
            val settings by app.settings.settings.collectAsState()
            ZpicTheme(settings) {
                // Zpic's theme can differ from the phone's (dark here, light there, or pure black), so the bar icons and
                // the window behind the page follow Zpic's: going by the phone's left dark icons on black.
                val page = MaterialTheme.colorScheme.surfaceContainer
                LaunchedEffect(page) {
                    val light = page.luminance() > .5f
                    androidx.core.view.WindowCompat.getInsetsController(window, window.decorView).apply {
                        isAppearanceLightStatusBars = light; isAppearanceLightNavigationBars = light
                    }
                    window.setBackgroundDrawable(page.toArgb().toDrawable())
                }
                Surface(Modifier.fillMaxSize(), color = page) {
                    SettingsRoot(settings, direct, row) { finish() }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        SystemActions.afterHomeRequest(this)
        // A wallpaper set from another app may have changed the colours shown here.
        (application as ZpicApp).wallpaperState.refresh()
        (application as ZpicApp).updater.resumed()
    }
}

private typealias Up = ((Settings) -> Settings) -> Unit

private data class Page(val title: String, val hint: String, val icon: ImageVector, val section: String = "")

private val pages = listOf(
    Page("Look and feel", "Colour, theme, type, motion", Icons.Outlined.Palette, "Make it yours"),
    Page("Clock", "Styles, weight, colour", Icons.Outlined.Schedule, "Make it yours"),
    Page("Wallpaper", "${Scenes.all.count { it.kind != com.zpic.launcher.system.SceneKind.Still }} moving and ${Scenes.all.count { it.kind == com.zpic.launcher.system.SceneKind.Still }} still designs, photos", Icons.Outlined.Wallpaper, "Make it yours"),
    Page("Icons", "Style, shape, icon packs", Icons.Outlined.Category, "Make it yours"),
    Page("Home screen", "Grid, dock, pinned apps", Icons.Outlined.Home, "Layout"),
    Page("App pages", "List, icons, smart groups, search", Icons.Outlined.Apps, "Layout"),
    Page("Gestures", "Swipes, pinches, double-tap", Icons.Outlined.Swipe, "Behaviour"),
    Page("Notifications", "Shelf and dots", Icons.Outlined.Notifications, "Behaviour"),
    Page("Dynamic island", "Music, alerts and charging around the camera", androidx.compose.material.icons.Icons.Outlined.Camera, "Behaviour"),
    Page("Focus", "Pauses, modes, hidden apps", Icons.Outlined.SelfImprovement, "Behaviour"),
    Page("Backup", "Save, restore, share", Icons.Outlined.Backup, "Zpic"),
    Page("Updates", "New and beta versions", Icons.Outlined.SystemUpdate, "Zpic"),
    Page("Permissions", "What each is for", Icons.Outlined.VerifiedUser, "Zpic"),
    Page("Help and feedback", "Report a bug, ask for a feature", Icons.Outlined.Feedback, "Zpic"),
)

@Composable
private fun SettingsRoot(settings: Settings, direct: String?, directRow: String? = null, finish: () -> Unit) {
    val context = LocalContext.current
    val app = context.applicationContext as ZpicApp
    val update: Up = { app.settings.update(it) }
    val motion = LocalMotion.current
    var route by rememberSaveable { mutableStateOf(direct) }
    // Customize's own list keeps its place while a page is open, so Back returns to where you left it.
    val rootScroll = rememberScrollState()
    // Search stays typed while a result's page is open, so Back returns to the same results.
    var query by rememberSaveable { mutableStateOf("") }
    var found by remember { mutableStateOf(directRow) }
    BackHandler(route == null && query.isNotEmpty()) { query = "" }
    // The pages' transition, which Back can also drive by hand: on Android 14 and later a back swipe draws the page
    // away under your finger, showing the one behind, and lets it settle back if you change your mind.
    val pages = remember { androidx.compose.animation.core.SeekableTransitionState(route) }
    LaunchedEffect(route) { if (pages.currentState != route || pages.targetState != route) pages.animateTo(route) }
    androidx.activity.compose.PredictiveBackHandler(route != null && direct == null) { swipe ->
        try {
            swipe.collect { e -> pages.seekTo(e.progress, targetState = null) }
            route = null; found = null
        } catch (e: kotlinx.coroutines.CancellationException) {
            kotlinx.coroutines.withContext(kotlinx.coroutines.NonCancellable) { pages.animateTo(route) }
            throw e
        }
    }

    androidx.compose.animation.core.rememberTransition(pages, label = "route").AnimatedContent(
        transitionSpec = {
            val forward = targetState != null
            (slideInHorizontally(motion.settle()) { if (forward) it / 4 else -it / 4 } + fadeIn(motion.effects()) + scaleIn(motion.settle(), .96f)) togetherWith
                (slideOutHorizontally(motion.settle()) { if (forward) -it / 4 else it / 4 } + fadeOut(motion.effects()))
        },
    ) { current ->
        val bar = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
        // The page's groups, as they lay themselves out, for the section bar under the title.
        val sections = remember(current) { androidx.compose.runtime.mutableStateListOf<Section>() }
        val scroll = if (current == null) rootScroll else rememberScrollState()
        Scaffold(
            Modifier.fillMaxSize().nestedScroll(bar.nestedScrollConnection),
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            topBar = {
                Column {
                LargeFlexibleTopAppBar(
                    title = { Text(current ?: "Customize") },
                    navigationIcon = {
                        IconButton({ if (current == null || direct != null) finish() else { route = null; found = null } }) {
                            Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Back")
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                        scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                    ),
                    scrollBehavior = bar,
                )
                if (current != null) SectionBar(sections, scroll)
                }
            },
        ) { inner ->
            Column(
                Modifier.fillMaxSize().padding(inner).verticalScroll(scroll).navigationBarsPadding()
                    .padding(horizontal = 16.dp).padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                // Counted up each time Settings comes back to the screen, so a page that shows whether something is allowed
                // checks again after you've been to Android's settings to allow it.
                var resumes by remember { mutableIntStateOf(0) }
                val owner = androidx.lifecycle.compose.LocalLifecycleOwner.current
                DisposableEffect(owner) {
                    val observer = androidx.lifecycle.LifecycleEventObserver { _, e -> if (e == androidx.lifecycle.Lifecycle.Event.ON_RESUME) resumes++ }
                    owner.lifecycle.addObserver(observer)
                    onDispose { owner.lifecycle.removeObserver(observer) }
                }
                CompositionLocalProvider(LocalFound provides found, LocalResumes provides resumes, LocalSections provides sections, LocalShowAll provides settings.showAllOptions) { when (current) {
                    null -> if (settings.onboarded) Index(settings, update, query, { query = it }) { page, row -> found = row; if (page == "Customize") query = "" else route = page } else Welcome(settings, update)
                    "Look and feel" -> Look(settings, update)
                    "Clock" -> ClockPage(settings, update)
                    "Home screen" -> HomePage(settings, update)
                    "App pages" -> AppsPage(settings, update)
                    "Icons" -> IconsPage(settings, update)
                    "Wallpaper" -> WallpaperPage(settings, update)
                    "Gestures" -> GesturesPage(settings, update)
                    "Notifications" -> NotificationsPage(settings, update)
                    "Dynamic island" -> IslandPage(settings, update)
                    "Focus" -> FocusPage(settings, update)
                    "Backup" -> BackupPage()
                    "Updates" -> UpdatesPage(settings, update)
                    "Permissions" -> Group { Permissions(update) }
                    "Help and feedback" -> FeedbackPage()
                } }
            }
        }
    }
}

/** Rows joined by hairline gaps with a large outer radius: the grouped list of Android's own Settings. */
@Composable
private fun Group(title: String? = null, content: @Composable () -> Unit) {
    // A titled group puts itself in the page's section bar, in the order the page shows it.
    val sections = LocalSections.current
    val section = if (title == null || sections == null) null else remember(title) { Section(title, BringIntoViewRequester()) }
    if (section != null) DisposableEffect(section) { sections?.add(section); onDispose { sections?.remove(section) } }
    Column(if (section == null) Modifier else Modifier.bringIntoViewRequester(section.requester).onGloballyPositioned { section.y = it.positionInParent().y }) {
        val found = rememberFound(title)
        if (title != null) Text(
            title, (if (found == null) Modifier else Modifier.bringIntoViewRequester(found.requester).graphicsLayer { alpha = 1f - found.flash.value * .6f }).padding(start = 16.dp, bottom = 8.dp),
            style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary,
        )
        // A segmented card: large outer corners, small inner ones, hairline gaps, as Android's own Settings now draw it.
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp)), verticalArrangement = Arrangement.spacedBy(2.dp)) { content() }
    }
}

@Composable
private fun RowSurface(modifier: Modifier = Modifier, key: String? = null, content: @Composable () -> Unit) {
    val found = rememberFound(key)
    val tint = MaterialTheme.colorScheme.primaryContainer
    val flash = if (found == null) Modifier else Modifier.bringIntoViewRequester(found.requester).drawBehind { drawRect(tint.copy(alpha = found.flash.value)) }
    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(6.dp)).background(MaterialTheme.colorScheme.surfaceBright).then(flash).then(modifier).padding(horizontal = 20.dp, vertical = 16.dp)) { content() }
}

/** Settings shows every option, folded ones included (Show every option on the first page). */
private val LocalShowAll = compositionLocalOf { false }

/**
 * Fine-tuning that most people never need, folded into one "More options" row that names what's inside. It opens
 * in place with a tap, stays open while the page is, and is always open with Show every option on, or when search
 * opened one of its [rows] (their titles, so search can find them).
 */
@Composable
private fun More(rows: List<String>, content: @Composable () -> Unit) {
    val found = LocalFound.current
    var open by rememberSaveable(rows.first()) { mutableStateOf(false) }
    if (open || LocalShowAll.current || found in rows) { content(); return }
    val scheme = MaterialTheme.colorScheme
    val haptics = LocalHaptics.current
    RowSurface(Modifier.clickable { haptics?.tick(); open = true }, key = "More: " + rows.first()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TwoLine("More options", rows.joinToString(", "), Modifier.weight(1f))
            Icon(Icons.Outlined.ExpandMore, null, Modifier.padding(start = 12.dp).size(22.dp), tint = scheme.onSurfaceVariant)
        }
    }
}

/** One titled group on a page, for the section bar: where it is, and how to scroll to it. */
private class Section(val title: String, val requester: BringIntoViewRequester) { var y by mutableFloatStateOf(0f) }

private val LocalSections = compositionLocalOf<androidx.compose.runtime.snapshots.SnapshotStateList<Section>?> { null }

/**
 * Under a page's title: a chip for each of its groups, in the page's order, that scrolls straight to it. A long page
 * is then a list of places rather than a wall of rows. Shown only when a page has a few groups to choose between.
 */
@Composable
private fun SectionBar(sections: List<Section>, scroll: androidx.compose.foundation.ScrollState) {
    val ordered = sections.sortedBy { it.y }.distinctBy { it.title }
    if (ordered.size < 3) return
    // A chip tapped stays lit while the page sits where the tap put it, even when the page can't scroll that section
    // all the way to the top; scrolling by hand hands the bar back to wherever the page is.
    var pinned by remember { mutableStateOf<Pair<Section, Int>?>(null) }
    var moving by remember { mutableStateOf<Section?>(null) }
    // Otherwise the section scrolled to: the last one whose title has reached the top, or the last at the very bottom.
    val density = LocalDensity.current
    val here = moving ?: pinned?.takeIf { it.second == scroll.value }?.first
        ?: if (scroll.value >= scroll.maxValue - 1 && scroll.maxValue > 0) ordered.last()
        else ordered.lastOrNull { it.y <= scroll.value + with(density) { 8.dp.toPx() } } ?: ordered.first()
    val scope = rememberCoroutineScope()
    val scheme = MaterialTheme.colorScheme
    val haptics = LocalHaptics.current
    Row(
        Modifier.fillMaxWidth().background(scheme.surfaceContainer).horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        ordered.forEach { s ->
            val on = s === here
            // The lit chip slides into view along the bar when the page scrolls to a section whose chip is off its edge.
            val chip = remember { BringIntoViewRequester() }
            LaunchedEffect(on) { if (on) chip.bringIntoView() }
            Text(
                s.title,
                Modifier.bringIntoViewRequester(chip).clip(CircleShape).background(if (on) scheme.secondaryContainer else scheme.surfaceBright).clickable {
                    haptics?.tick()
                    // Its title to the very top of the page, not just into view.
                    scope.launch {
                        moving = s
                        try { scroll.animateScrollTo(s.y.roundToInt().coerceIn(0, scroll.maxValue)) } finally { moving = null; pinned = s to scroll.value }
                    }
                }
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                style = MaterialTheme.typography.labelLarge, color = if (on) scheme.onSecondaryContainer else scheme.onSurface, maxLines = 1,
            )
        }
    }
}

/** The row opened from a search result: the title of the row to scroll to and flash, while it's showing. */
private val LocalFound = compositionLocalOf<String?> { null }
/** How many times Settings has come back to the screen; read by pages whose notes depend on what's been allowed. */
private val LocalResumes = compositionLocalOf { 0 }

private class Found(val requester: BringIntoViewRequester, val flash: Animatable<Float, androidx.compose.animation.core.AnimationVector1D>)

/** For the row titled [key], when it's the one search opened: scrolls it into view and flashes it twice. */
@Composable
private fun rememberFound(key: String?): Found? {
    val target = LocalFound.current
    if (key == null || target != key) return null
    val found = remember { Found(BringIntoViewRequester(), Animatable(0f)) }
    LaunchedEffect(target) {
        // After the page has slid in, so the scroll lands where the row really is.
        delay(420)
        // The scroll and the flash run together: the scroll can keep its coroutine until it settles.
        launch { found.requester.bringIntoView() }
        delay(250)
        repeat(2) { found.flash.animateTo(1f, tween(220)); found.flash.animateTo(0f, tween(560)) }
    }
    return found
}

@Composable
private fun TwoLine(title: String, hint: String?, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(title, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium, letterSpacing = 0.sp), color = MaterialTheme.colorScheme.onSurface)
        if (hint != null) Text(hint, Modifier.padding(top = 2.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** First run: only what someone must decide, and a way past it. */
@Composable
private fun Welcome(s: Settings, up: Up) {
    val context = LocalContext.current
    val scheme = MaterialTheme.colorScheme
    Group {
        Box(Modifier.fillMaxWidth().background(scheme.primaryContainer).padding(24.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Welcome to Zpic", style = MaterialTheme.typography.headlineMedium, color = scheme.onPrimaryContainer)
                Text("A calm home screen that stays out of your way. Set it up in a moment.", style = MaterialTheme.typography.bodyLarge, color = scheme.onPrimaryContainer)
            }
        }
    }
    Group("1. Your app page") {
        Choice("Show apps as", DrawerMode.entries, s.drawerMode, {
            when (it) {
                DrawerMode.Text -> "Names only, A to Z"
                DrawerMode.Icons -> "Icons with labels"
                DrawerMode.Custom -> "Custom pages"
                DrawerMode.Groups -> "Smart groups"
                DrawerMode.Orbit -> "Orbit: two rings you spin, A to Z from the middle"
                DrawerMode.Cloud -> "Cloud: pan an endless field"
                DrawerMode.Globe -> "Globe: roll a sphere of apps"
                DrawerMode.Current -> "Current: a wave of apps flowing past"
            }
        }, onPick = { v -> up { it.copy(drawerMode = v) } })
    }
    Group("2. Your icons") {
        Choice("Icon style", IconStyle.entries, s.iconStyle, { when (it) { IconStyle.System -> "Full colour"; IconStyle.Tonal -> "Tonal"; IconStyle.Surface -> "Surface"; IconStyle.TwoTone -> "Two-tone"; IconStyle.Ghost -> "Glyph only"; IconStyle.Monogram -> "Monogram" } }, onPick = { v -> up { it.copy(iconStyle = v) } })
    }
    Group("3. Permissions") { Permissions(up) }
    Group("4. Make it home") {
        Note("Set Zpic as your home app", "You can change this any time.") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button({ up { it.copy(onboarded = true) }; if (!SystemActions.isDefaultHome(context)) SystemActions.requestDefaultHome(context as Activity) }) { Text("Finish") }
                TextButton({ up { it.copy(onboarded = true) } }) { Text("Skip") }
            }
        }
    }
}

@Composable
private fun Index(s: Settings, up: Up, query: String, onQuery: (String) -> Unit, go: (page: String, row: String?) -> Unit) {
    // Re-checked on return from Android's settings, where you may have just allowed what a note asks for.
    @Suppress("UNUSED_VARIABLE") val resumed = LocalResumes.current
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val haptics = LocalHaptics.current
    SettingsSearchField(query, onQuery)
    if (query.isNotBlank()) {
        SearchResults(query, s) { page, row -> haptics?.tick(); go(page, row) }
        return
    }
    if (!SystemActions.isDefaultHome(context)) {
        Group {
            Box(Modifier.fillMaxWidth().background(colors.primaryContainer).padding(20.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Make Zpic your home screen", style = MaterialTheme.typography.titleLarge, color = colors.onPrimaryContainer)
                    Text("Press home to come back to it. App shortcuts also need this.", style = MaterialTheme.typography.bodyMedium, color = colors.onPrimaryContainer)
                    Button({ SystemActions.requestDefaultHome(context as Activity) }) { Text("Set as default") }
                }
            }
        }
    }
    val updateState by (context.applicationContext as ZpicApp).updater.state.collectAsState()
    (updateState as? UpdateState.Available)?.let { found ->
        Group {
            Box(Modifier.fillMaxWidth().background(colors.tertiaryContainer).clickable { haptics?.tick(); go("Updates", null) }.padding(20.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.SystemUpdate, null, Modifier.size(28.dp), tint = colors.onTertiaryContainer)
                    Column(Modifier.padding(start = 16.dp).weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("Update available", style = MaterialTheme.typography.titleMedium, color = colors.onTertiaryContainer)
                        Text("Zpic ${found.update.version} is ready to install", style = MaterialTheme.typography.bodyMedium, color = colors.onTertiaryContainer)
                    }
                    Icon(Icons.Outlined.ChevronRight, null, tint = colors.onTertiaryContainer)
                }
            }
        }
    }
    // One quiet tile for every page: the same shape and the theme's own tone, so the list reads as one set.
    pages.groupBy { it.section }.forEach { (section, list) ->
        Group(section) {
            list.forEach { page ->
                RowSurface(Modifier.clickable { haptics?.tick(); go(page.title, null) }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(40.dp).clip(RoundedCornerShape(14.dp)).background(colors.primary.copy(alpha = .12f)), Alignment.Center) {
                            Icon(page.icon, null, Modifier.size(21.dp), tint = colors.primary)
                        }
                        TwoLine(page.title, page.hint, Modifier.padding(start = 16.dp).weight(1f))
                        Icon(Icons.Outlined.ChevronRight, null, Modifier.size(20.dp), tint = colors.onSurfaceVariant.copy(alpha = .7f))
                    }
                }
            }
        }
    }
    Group {
        Toggle("Show every option", "Show all settings on every page, without tapping More options", s.showAllOptions) { v -> up { it.copy(showAllOptions = v) } }
    }
}

@Composable
private fun SettingsSearchField(query: String, onQuery: (String) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val focus = androidx.compose.ui.platform.LocalFocusManager.current
    androidx.compose.foundation.text.BasicTextField(
        query, onQuery,
        Modifier.fillMaxWidth().semantics { contentDescription = "Search settings" },
        singleLine = true,
        textStyle = MaterialTheme.typography.bodyLarge.copy(color = colors.onSurface),
        cursorBrush = androidx.compose.ui.graphics.SolidColor(colors.primary),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = androidx.compose.foundation.text.KeyboardActions(onSearch = { focus.clearFocus() }),
    ) { field ->
        Row(
            Modifier.fillMaxWidth().height(56.dp).clip(CircleShape).background(colors.surfaceContainerHighest).padding(start = 18.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Outlined.Search, null, tint = colors.onSurfaceVariant)
            Box(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                if (query.isEmpty()) Text("Search settings", style = MaterialTheme.typography.bodyLarge, color = colors.onSurfaceVariant)
                field()
            }
            if (query.isNotEmpty()) IconButton({ onQuery("") }) { Icon(Icons.Outlined.Close, "Clear search", tint = colors.onSurfaceVariant) }
        }
    }
}

/** Pages and single settings that match, each opening where it lives. */
@Composable
private fun SearchResults(query: String, s: Settings, open: (page: String, row: String?) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val settings = remember(query) { searchSettings(query) }
    val typed = remember(query) { searchWords(query) }
    val matchingPages = pages.filter { p ->
        val words = searchWords(p.title + " " + p.hint)
        typed.isNotEmpty() && typed.all { t -> words.any { it.startsWith(t) } }
    }
    if (matchingPages.isEmpty() && settings.isEmpty()) {
        Note("Nothing matches “${query.trim()}”", "Try another word, such as dark, dock, grid, font or gestures.")
        return
    }
    if (matchingPages.isNotEmpty()) Group("Pages") {
        matchingPages.forEach { page ->
            RowSurface(Modifier.clickable { open(page.title, null) }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(page.icon, null, Modifier.size(22.dp), tint = colors.primary)
                    TwoLine(page.title, page.hint, Modifier.padding(start = 16.dp).weight(1f))
                    Icon(Icons.Outlined.ChevronRight, null, tint = colors.onSurfaceVariant)
                }
            }
        }
    }
    if (settings.isNotEmpty()) Group("Settings") {
        settings.forEach { e ->
            RowSurface(Modifier.clickable { open(e.page, e.row) }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TwoLine(e.title, resultLine(e, s), Modifier.weight(1f))
                    Icon(Icons.Outlined.ChevronRight, null, tint = colors.onSurfaceVariant)
                }
            }
        }
    }
}

/** Up to three short options sit in a connected button group; longer lists open a radio sheet. */
@Composable
private fun <T> Choice(title: String, options: List<T>, selected: T, name: (T) -> String = { it.toString() }, hint: String? = null, onPick: (T) -> Unit) {
    val haptics = LocalHaptics.current
    // Side by side only while the labels fit: with large text they were cut to "Expr…", so the list opens instead.
    val fontScale = LocalDensity.current.fontScale
    val longest = options.maxOfOrNull { name(it).length } ?: 0
    if (options.size <= 3 && fontScale * longest <= if (options.size == 3) 11f else 16f) {
        RowSurface(key = title) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                TwoLine(title, hint)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)) {
                    options.forEachIndexed { i, o ->
                        ToggleButton(
                            o == selected, { haptics?.tick(); onPick(o) }, Modifier.weight(1f),
                            shapes = when (i) {
                                0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                                options.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                                else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                            },
                        ) { Text(name(o), maxLines = 1, overflow = TextOverflow.Ellipsis) }
                    }
                }
            }
        }
        return
    }
    var open by remember { mutableStateOf(false) }
    val turn by animateFloatAsState(if (open) 180f else 0f, LocalMotion.current.spatial(), label = "chevron")
    RowSurface(Modifier.clickable { haptics?.tick(); open = true }, key = title) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium, letterSpacing = 0.sp))
                // What's chosen, in the accent, so the row reads as a value that can change.
                Text(name(selected), Modifier.padding(top = 2.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
                if (hint != null) Text(hint, Modifier.padding(top = 2.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.Outlined.ExpandMore, "Show options", Modifier.graphicsLayer { rotationZ = turn }, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    if (open) ModalBottomSheet({ open = false }, sheetState = rememberFullSheetState()) {
        Column(Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding().padding(bottom = 16.dp)) {
            Text(title, Modifier.padding(start = 24.dp, bottom = 12.dp), style = MaterialTheme.typography.headlineSmall)
            options.forEach { o ->
                val on = o == selected
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 1.dp).clip(RoundedCornerShape(20.dp))
                        .background(if (on) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent)
                        .selectable(on, role = androidx.compose.ui.semantics.Role.RadioButton) { haptics?.tick(); onPick(o); open = false }
                        .padding(horizontal = 18.dp, vertical = 15.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(name(o), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge, fontWeight = if (on) FontWeight.Medium else FontWeight.Normal,
                        color = if (on) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurface)
                    if (on) Icon(Icons.Outlined.Check, "Chosen", tint = MaterialTheme.colorScheme.onSecondaryContainer)
                }
            }
        }
    }
}

@Composable
private fun Toggle(title: String, hint: String? = null, checked: Boolean, onChange: (Boolean) -> Unit) {
    val haptics = LocalHaptics.current
    // The whole row is the switch, so TalkBack reads its name and whether it's on as one thing.
    RowSurface(Modifier.toggleable(checked, role = androidx.compose.ui.semantics.Role.Switch) { haptics?.tick(); onChange(it) }, key = title) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TwoLine(title, hint, Modifier.weight(1f))
            Spacer(Modifier.width(16.dp))
            Switch(checked, null, thumbContent = if (checked) { { Icon(Icons.Outlined.Check, null, Modifier.size(16.dp)) } } else null)
        }
    }
}

/** The slider is local while dragging so writes hit storage once, on release. */
@Composable
private fun Range(title: String, value: Float, range: ClosedFloatingPointRange<Float>, steps: Int = 0, format: (Float) -> String, onChange: (Float) -> Unit) {
    var live by remember(value) { mutableFloatStateOf(value) }
    RowSurface(key = title) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium, letterSpacing = 0.sp))
                Text(
                    format(live), Modifier.clip(CircleShape).background(MaterialTheme.colorScheme.primary.copy(alpha = .12f)).padding(horizontal = 10.dp, vertical = 3.dp),
                    style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary,
                )
            }
            Slider(live, { live = it }, valueRange = range, steps = steps, onValueChangeFinished = { onChange(live) })
        }
    }
}

@Composable
private fun Note(title: String, hint: String? = null, key: String = title, content: (@Composable () -> Unit)? = null) {
    RowSurface(key = key) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            TwoLine(title, hint)
            content?.invoke()
        }
    }
}

/** Something Zpic can only do with the user's say-so: what it is, what it's for, and how to allow it. */
private class Access(
    val title: String,
    /** What it's needed for, most important first. */
    val uses: List<String>,
    val note: String? = null,
    val granted: (Context) -> Boolean,
    val runtime: String? = null,
    val page: ((Context) -> Intent)? = null,
)

private fun hasPermission(context: Context, permission: String) =
    ContextCompat.checkSelfPermission(context, permission) == android.content.pm.PackageManager.PERMISSION_GRANTED

/** Most useful first. */
private val accesses = listOf(
    Access(
        "Notification access",
        listOf("Notification shelf: your notifications, grouped by app, on the home screen", "Notification dots on app icons", "Music widget: shows what's playing and controls it"),
        "Zpic reads which apps have notifications, their title and text so the shelf can show them, and what's playing. None of it is saved or leaves your phone.",
        { SystemActions.isDotsOn(it) },
        page = { c -> Intent(AndroidSettings.ACTION_NOTIFICATION_LISTENER_SETTINGS).putExtra("android.provider.extra.NOTIFICATION_LISTENER_COMPONENT_NAME", ComponentName(c, DotsService::class.java).flattenToString()) },
    ),
    Access(
        "Usage access",
        listOf("Recent apps: includes apps you opened outside Zpic"),
        granted = { hasUsageAccess(it) },
        page = { c -> Intent(AndroidSettings.ACTION_USAGE_ACCESS_SETTINGS, "package:${c.packageName}".toUri()) },
    ),
    Access("Calendar", listOf("Date widget: shows your next event", "Clock: your next event under the time, if you turn it on"), granted = { hasPermission(it, Manifest.permission.READ_CALENDAR) }, runtime = Manifest.permission.READ_CALENDAR),
    Access("Contacts", listOf("Search: finds people as well as apps"), granted = { hasPermission(it, Manifest.permission.READ_CONTACTS) }, runtime = Manifest.permission.READ_CONTACTS),
    Access(
        "Screen lock (Accessibility)",
        listOf("Lock the screen with a gesture, such as double-tap"),
        "Find Zpic gestures and island in the list and turn it on. It only locks the screen and never reads what's in your apps.",
        { SystemActions.isLockServiceOn(it) },
        page = { c -> Intent(AndroidSettings.ACTION_ACCESSIBILITY_SETTINGS).putExtra(":settings:fragment_args_key", ComponentName(c, com.zpic.launcher.system.LockService::class.java).flattenToString()) },
    ),
)

private fun openAccess(context: Context, access: Access) {
    val intent = access.page?.invoke(context) ?: return
    // Some phones don't open the per-app page; their general list still works.
    if (!SystemActions.start(context, intent)) SystemActions.start(context, Intent(intent.action))
}

/**
 * Every permission in one place, each with what it's for. "Allow all" asks for the ordinary ones in one go,
 * then opens each special-access page in turn: Android only lets people switch those on themselves.
 */
@Composable
private fun Permissions(up: Up) {
    val context = LocalContext.current
    val scheme = MaterialTheme.colorScheme
    var tick by remember { mutableIntStateOf(0) }
    val owner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    DisposableEffect(owner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, e -> if (e == androidx.lifecycle.Lifecycle.Event.ON_RESUME) tick++ }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }
    val missing = remember(tick) { accesses.filterNot { it.granted(context) } }
    // While walking through "Allow all", each special page opens once; coming back opens the next.
    var walking by remember { mutableStateOf(false) }
    val visited = remember { mutableStateListOf<String>() }
    LaunchedEffect(walking, tick) {
        if (!walking) return@LaunchedEffect
        val next = missing.firstOrNull { it.page != null && it.title !in visited }
        if (next == null) walking = false else { visited += next.title; openAccess(context, next) }
    }
    fun granted(result: Map<String, Boolean>) {
        if (result[Manifest.permission.READ_CONTACTS] == true) up { it.copy(searchContacts = true) }
    }
    val askAll = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        granted(result); visited.clear(); walking = true; tick++
    }
    // Asked from a single row: if Android answers at once, it has stopped showing the dialog, so open the app's page.
    var askedAt by remember { androidx.compose.runtime.mutableLongStateOf(0L) }
    val askOne = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        granted(result); tick++
        if (result.values.any { !it } && android.os.SystemClock.uptimeMillis() - askedAt < 400) {
            SystemActions.start(context, Intent(AndroidSettings.ACTION_APPLICATION_DETAILS_SETTINGS, "package:${context.packageName}".toUri()))
        }
    }
    RowSurface {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            TwoLine(
                if (missing.isEmpty()) "Everything is allowed" else "Allow what you'd like to use",
                if (missing.isEmpty()) "Every feature is ready." else "Each one is only for the feature listed. Nothing leaves your phone. Skip any you don't need; that feature just stays off.",
            )
            if (missing.isNotEmpty()) Button({
                val runtime = missing.mapNotNull { it.runtime }
                if (runtime.isNotEmpty()) askAll.launch(runtime.toTypedArray()) else { visited.clear(); walking = true; tick++ }
            }) { Text("Allow all") }
        }
    }
    accesses.forEach { a ->
        val ok = a !in missing
        RowSurface(key = a.title) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(a.title, Modifier.weight(1f).padding(end = 12.dp), style = MaterialTheme.typography.titleMedium, color = scheme.onSurface)
                    if (ok) Icon(Icons.Outlined.CheckCircle, "Allowed", tint = scheme.primary)
                    else FilledTonalButton({
                        if (a.runtime != null) { askedAt = android.os.SystemClock.uptimeMillis(); askOne.launch(arrayOf(a.runtime)) } else openAccess(context, a)
                    }) { Text("Allow") }
                }
                Text("Needed for", style = MaterialTheme.typography.labelLarge, color = scheme.primary)
                a.uses.forEachIndexed { i, use ->
                    Text(if (a.uses.size > 1) "${i + 1}. $use" else use, style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
                }
                if (a.note != null) Text(a.note, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant.copy(alpha = .8f))
                // Android 13 and later grey out these two for an app installed from a downloaded file, as Zpic is
                // from GitHub, until it's allowed once in the app's own page. Without saying so, the switch just
                // won't turn on.
                if (!ok && a.runtime == null && a.title != "Usage access" && android.os.Build.VERSION.SDK_INT >= 33) {
                    Text(
                        "Greyed out, or says “Restricted setting”? Open Zpic's App info, tap ⋮ at the top, choose Allow restricted settings, then try again.",
                        style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant,
                    )
                    androidx.compose.material3.OutlinedButton({ SystemActions.start(context, Intent(AndroidSettings.ACTION_APPLICATION_DETAILS_SETTINGS, "package:${context.packageName}".toUri())) }) { Text("Open App info") }
                }
            }
        }
    }
}

/** Asks for the permission when switched on, and stays off if it's refused. */
@Composable
private fun PermissionToggle(title: String, hint: String, permission: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    val ask = com.zpic.launcher.ui.rememberPermissionAsk(permission) { onChange(it) }
    Toggle(title, hint, checked) { v -> if (v) ask() else onChange(false) }
}

@Composable
private fun Look(s: Settings, up: Up) {
    Group("Style") {
        Choice("Style", com.zpic.launcher.data.SurfaceStyle.entries, s.surfaceStyle, { it.title }, hint = when (s.surfaceStyle) {
            com.zpic.launcher.data.SurfaceStyle.Standard -> "Solid surfaces in your theme's colours"
            com.zpic.launcher.data.SurfaceStyle.Blur -> "See-through, frosted widgets, dock, folders and app pages" + if (android.os.Build.VERSION.SDK_INT >= 31) ", with home blurred behind what opens" else ". Blurring needs Android 12"
        }, onPick = { v -> up { it.copy(surfaceStyle = v) } })
        val looks = listOf<String?>(null) + com.zpic.launcher.ui.WidgetLook.entries.map { it.name }
        Choice("Widget look", looks, s.widgetLook, { n -> com.zpic.launcher.ui.WidgetLook.entries.firstOrNull { it.name == n }?.label ?: "From the style" },
            hint = "Every Zpic widget that hasn't been given its own look", onPick = { v -> up { it.copy(widgetLook = v) } })
        val corners = listOf<Int?>(null, 0, 10, 18, 28, 40)
        Choice("Widget corners", corners, s.widgetCorner, { when (it) { null -> "By size"; 0 -> "Square"; 10 -> "Small"; 18 -> "Medium"; 28 -> "Large"; else -> "Round" } },
            hint = "Every Zpic widget without corners of its own", onPick = { v -> up { it.copy(widgetCorner = v) } })
        // Right there when widgets glow; folded away otherwise, still there for any one widget given the Glow look.
        val glow: @Composable () -> Unit = { Range("Glow strength", s.glowStrength, .2f..1f, format = { "${(it * 100).roundToInt()}%" }) { v -> up { it.copy(glowStrength = v) } } }
        if (s.baseWidgetLook() == com.zpic.launcher.ui.WidgetLook.Glow) glow() else More(listOf("Glow strength")) { glow() }
    }
    Group("Colour") {
        Choice("Colour source", Palette.entries, s.palette, {
            when (it) {
                Palette.Wallpaper -> "System colours (Material You, ColorBlendr)"
                Palette.Extracted -> "Directly from the wallpaper"
                Palette.Custom -> "My own colour"
                else -> it.name
            }
        }, onPick = { v -> up { it.copy(palette = v) } })
        if (s.palette == Palette.Extracted) {
            val seed = LocalWallpaperSeed.current
            Note(if (seed != null) "Colour found in your wallpaper" else "Couldn't read this wallpaper", if (seed != null) null else "Using system colours. Set a wallpaper from Zpic, or choose My own colour.") {
                if (seed != null) Box(Modifier.size(width = 72.dp, height = 28.dp).clip(CircleShape).background(Color(seed)))
            }
        }
        if (Shown.OwnColour(s)) {
            // Any colour at all, picked by eye; the two sliders below fine-tune it.
            val mine = ColorUtils.HSLToColor(floatArrayOf(s.customHue, s.customChroma, .5f))
            ColorRow("My colour", mine, autoText = null) { c ->
                if (c != null) { val hsl = FloatArray(3); ColorUtils.colorToHSL(c, hsl); up { it.copy(customHue = hsl[0], customChroma = hsl[1].coerceIn(.05f, 1f)) } }
            }
            Range("Hue", s.customHue, 0f..360f, format = { "${it.toInt()}" }) { v -> up { it.copy(customHue = v) } }
            Range("Colourfulness", s.customChroma, .05f..1f, format = { "${(it * 100).toInt()}%" }) { v -> up { it.copy(customChroma = v) } }
        }
        if (Shown.NotPureBlack(s)) Choice("Theme", ThemeMode.entries, s.themeMode, onPick = { v -> up { it.copy(themeMode = v) } })
        Toggle("Pure black", "True black everywhere, for OLED screens. Turns dark theme on.", s.pureBlack) { v -> up { it.copy(pureBlack = v) } }
    }
    // Every colour on home can be your own; each starts automatic, chosen to suit the wallpaper and theme.
    // With separate dark-theme colours, the rows below, and saving and using a colour set, work on whichever theme
    // is chosen here.
    var editingDark by rememberSaveable { mutableStateOf(false) }
    val dark = s.darkColours != null && editingDark
    val editingColours = if (dark) s.darkColours.orEmpty() else s.colours()
    Group("Your colours") {
        val shown = if (dark) s.withColours(s.darkColours.orEmpty()) else s
        fun set(slot: ColourSlot, c: Int?) = up {
            if (dark) it.copy(darkColours = it.withColours(it.darkColours.orEmpty()).withColour(slot, c).colours()) else it.withColour(slot, c)
        }
        Toggle("Separate colours in dark theme", if (s.darkColours == null) "Dark theme uses the same colours" else "Light and dark themes each keep their own", s.darkColours != null) { on ->
            up { it.copy(darkColours = if (on) it.colours() else null) }
            editingDark = on
        }
        if (s.darkColours != null) Choice("Editing colours for", listOf(false, true), editingDark, { if (it) "Dark theme" else "Light theme" }, onPick = { editingDark = it })
        ColorRow("Text on the wallpaper", shown.homeTextColor, autoText = "Automatic: white or dark to suit the wallpaper") { c -> set(ColourSlot.HomeText, c) }
        Choice("Readability", com.zpic.launcher.data.WallText.entries, s.wallTextHelp, { it.title },
            hint = when (s.wallTextHelp) {
                com.zpic.launcher.data.WallText.Plain -> "Text sits on the wallpaper with nothing to help it"
                com.zpic.launcher.data.WallText.Shadow -> "A soft shadow under light text"
                com.zpic.launcher.data.WallText.Glow -> "A halo around the letters themselves, stronger only where the wallpaper is busy. Nothing is drawn on the wallpaper"
            },
            onPick = { v -> up { it.copy(homeShadow = v != com.zpic.launcher.data.WallText.Plain, wallText = if (v == com.zpic.launcher.data.WallText.Plain) it.wallText else v) } })
        More(listOf("Clock colour", "Date and info lines", "Icon background", "Icon symbol", "Dock background", "App pages background")) {
        ColorRow("Clock colour", shown.colourOf(ColourSlot.Clock), autoText = "Wallpaper or theme colour, as set on the Clock page", inUse = s.clockColor) { c -> set(ColourSlot.Clock, c) }
        ColorRow("Date and info lines", shown.dateColor, autoText = "Same as the text on the wallpaper") { c -> set(ColourSlot.Date, c) }
        ColorRow("Icon background", shown.iconBgColor, autoText = "From your theme", hint = "Tonal, surface, two-tone and monogram icons. Full colour icons keep their own") { c -> set(ColourSlot.IconBg, c) }
        ColorRow("Icon symbol", shown.iconFgColor, autoText = "From your theme", hint = "Every icon style except full colour") { c -> set(ColourSlot.IconFg, c) }
        if (Shown.DockBackground(s)) ColorRow("Dock background", shown.dockColor, autoText = "From your theme", withAlpha = true) { c -> set(ColourSlot.Dock, c) }
        ColorRow("App pages background", shown.drawerColor, autoText = "From your theme", hint = "Text on it adjusts to stay readable") { c -> set(ColourSlot.Drawer, c) }
        }
        if (Shown.ColourPicked(s)) {
            var resetting by remember { mutableStateOf(false) }
            Note("Start fresh", "Every colour above, in both themes, and every item's own colour on home, back to automatic.") {
                FilledTonalButton({ resetting = true }) { Text("Reset all colours") }
            }
            if (resetting) Confirm("Reset all colours?", "The clock, text, icons, dock, app pages and every item on home go back to their automatic colours.", "Reset", { resetting = false }) {
                resetting = false
                up { it.withColours(emptyMap()).copy(darkColours = null, grid = it.grid?.map { c -> c.copy(tint = null, bg = null) }) }
            }
        }
    }
    // Colour sets: today's colours kept under a name, to swap between moods or seasons in one tap.
    Group("Saved colour sets") {
        var naming by remember { mutableStateOf(false) }
        Note("Save your colours", if (editingColours.isEmpty()) "Pick a colour or two above, then keep them here as a set." else "Keeps the ${editingColours.size} colours above as a set you can come back to.") {
            FilledTonalButton({ naming = true }, enabled = editingColours.isNotEmpty()) { Text("Save as a set") }
        }
        s.colourSets.forEach { set ->
            RowSurface(key = "set-${set.name}") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(set.name, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy((-6).dp)) {
                            set.colours.values.take(6).forEach { c -> Box(Modifier.size(24.dp).clip(CircleShape).background(Color(c)).border(1.5.dp, MaterialTheme.colorScheme.surfaceBright, CircleShape)) }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilledTonalButton({ up { if (dark) it.copy(darkColours = set.colours) else it.withColours(set.colours) } }) { Text("Use") }
                        androidx.compose.material3.OutlinedButton({ up { it.copy(colourSets = it.colourSets.filter { x -> x.name != set.name }) } }) { Text("Delete") }
                    }
                }
            }
        }
        if (naming) {
            var name by remember { mutableStateOf("") }
            AlertDialog(
                onDismissRequest = { naming = false },
                title = { Text("Name this colour set") },
                text = { OutlinedTextField(name, { name = it }, singleLine = true, label = { Text("Name") }, placeholder = { Text("Sunset, Work, Night…") }) },
                confirmButton = {
                    TextButton({
                        val n = name.trim().ifEmpty { "Set ${s.colourSets.size + 1}" }
                        up { it.copy(colourSets = it.colourSets.filter { x -> x.name != n } + com.zpic.launcher.data.ColourSet(n, if (dark) it.darkColours.orEmpty() else it.colours())) }
                        naming = false
                    }) { Text("Save") }
                },
                dismissButton = { TextButton({ naming = false }) { Text("Cancel") } },
            )
        }
    }
    Group("Type") { Choice("Typeface", FontChoice.entries, s.font, { it.title }, hint = "From your phone's own fonts", onPick = { v -> up { it.copy(font = v) } }) }
    MotionGroups(s, up)
}

/**
 * Every animation in Zpic can be tuned here: how lively it is overall, then each kind on its own switch. Apps open
 * with the phone's own animation: Android lets only the phone's launcher run a custom one, so none is offered.
 */
@Composable
private fun MotionGroups(s: Settings, up: Up) {
    val reduced = !Shown.Moving(s)
    Group("Motion") {
        Choice("Motion", MotionLevel.entries, s.motion, { when (it) { MotionLevel.Expressive -> "Expressive"; MotionLevel.Standard -> "Calm"; MotionLevel.Reduced -> "Reduced" } },
            hint = when (s.motion) { MotionLevel.Expressive -> "Springy, with the bounce below"; MotionLevel.Standard -> "Smooth, with no bounce"; MotionLevel.Reduced -> "Quick fades instead of movement" },
            onPick = { v -> up { it.copy(motion = v) } })
        if (!reduced) {
            MotionPreview(s)
            Range("Speed", s.animSpeed, com.zpic.launcher.data.SettingBounds.animSpeed, format = { "${(it * 100).toInt()}%" }) { v -> up { it.copy(animSpeed = v) } }
            if (Shown.Bouncy(s)) Range("Bounce", s.animBounce, com.zpic.launcher.data.SettingBounds.animBounce, format = { if (it < .01f) "None" else "${(it * 100).toInt()}%" }) { v -> up { it.copy(animBounce = v) } }
        }
    }
    if (!reduced) Group("Effects") {
        if (s.surfaceStyle == com.zpic.launcher.data.SurfaceStyle.Blur) Note("Blur behind", "On with the Blur style")
        else Toggle("Blur behind", "Home frosts behind the app pages, folders and notification cards. Heavier on older phones", s.blurBackdrop) { v -> up { it.copy(blurBackdrop = v) } }
        More(listOf("Living widgets", "Settle in on return", "Home moves with apps")) {
        Toggle("Living widgets", "Records turn, rings fill, a charging ring ripples. Only while home is on screen", s.motionWidgets) { v -> up { it.copy(motionWidgets = v) } }
        Toggle("Settle in on return", "Home's widgets and clock arrive each time you come home", s.motionEntrance) { v -> up { it.copy(motionEntrance = v) } }
        Toggle("Home moves with apps", "Home eases back as an app opens and settles in when you return", s.motionReturn) { v -> up { it.copy(motionReturn = v) } }
        }
        Choice("Home pages", com.zpic.launcher.data.PageEffect.entries, s.pageEffect, { it.title }, hint = "How pages move as you swipe between them", onPick = { v -> up { it.copy(pageEffect = v) } })
        Choice("App pages open by", com.zpic.launcher.data.DrawerEffect.entries, s.drawerEffect, { it.title }, onPick = { v -> up { it.copy(drawerEffect = v) } })
    }
    Group("Touch") {
        Toggle("Press feedback", "Icons and widgets sink under your finger", s.motionPress) { v -> up { it.copy(motionPress = v) } }
        if (Shown.PressDepth(s)) Range("Press depth", 1f - s.pressDepth, 0f..(1f - com.zpic.launcher.data.SettingBounds.pressDepth.start), format = { if (it < .005f) "None" else "${(it * 500).roundToInt()}%" }) { v -> up { it.copy(pressDepth = 1f - v) } }
        Toggle("Haptics", null, s.haptics) { v -> up { it.copy(haptics = v) } }
        if (Shown.Haptics(s)) Range("Haptic strength", s.hapticStrength, .2f..1f, format = { "${(it * 100).toInt()}%" }) { v -> up { it.copy(hapticStrength = v) } }
    }
}

/**
 * The motion settings, live: a dot travels between two places with the current speed and bounce, so each slider
 * can be judged by eye. Tap it to send the dot across again.
 */
@Composable
private fun MotionPreview(s: Settings) {
    val scheme = MaterialTheme.colorScheme
    val motion = LocalMotion.current
    var side by remember { mutableStateOf(false) }
    val x = remember { androidx.compose.animation.core.Animatable(0f) }
    // Re-run whenever a setting changes, so the slider's effect shows straight away.
    LaunchedEffect(side, s.animSpeed, s.animBounce, s.motion) {
        x.animateTo(if (side) 1f else 0f, motion.spatial())
    }
    LaunchedEffect(Unit) { while (true) { delay(1800); side = !side } }
    RowSurface(Modifier.clickable(onClickLabel = "Replay") { side = !side }, key = "Motion preview") {
        // Named, so the moving dot on its line isn't taken for a slider with no label.
        Column {
        Text("Preview", style = MaterialTheme.typography.labelLarge, color = scheme.onSurfaceVariant)
        androidx.compose.foundation.Canvas(Modifier.fillMaxWidth().height(48.dp)) {
            val r = size.height * .32f
            val y = size.height / 2
            val from = r * 1.4f; val to = size.width - r * 1.4f
            drawLine(scheme.outlineVariant, Offset(from, y), Offset(to, y), 2.dp.toPx(), androidx.compose.ui.graphics.StrokeCap.Round)
            val p = x.value
            val cx = from + (to - from) * p
            drawCircle(scheme.primary, r, Offset(cx, y))
        }
        }
    }
}

/**
 * Clocks to choose between, each drawn live in a small card on the wallpaper's colours, its name under it. The
 * chosen one is ringed. Only the time is shown (no date or alarm lines), and taps go to the card, not to the clock.
 */
@Composable
private fun ClockGallery(options: List<Pair<String, Settings>>, selected: Int, columns: Int = 2, onPick: (Int) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val haptics = LocalHaptics.current
    val seed = LocalWallpaperSeed.current
    val back = seed?.let { Color(it) } ?: Color(0xFF15171C)
    val light = ColorUtils.calculateLuminance(back.toArgb()) > .5
    val wall = if (seed == null) back else Color(ColorUtils.blendARGB(seed, if (light) android.graphics.Color.WHITE else android.graphics.Color.BLACK, .45f))
    // One row that scrolls sideways, so the page's live preview above and the choices below it stay on one screen.
    // Bigger cards for styles, smaller for a style's designs and typefaces.
    val wide = if (columns > 2) 118.dp else 150.dp
    val tall = if (columns > 2) 80.dp else 100.dp
    // Lazy: only the cards in view are built. Each is a live clock, and building all of them at once (the style row alone
    // has fifteen) held the page up for seconds as it opened.
    val row = androidx.compose.foundation.lazy.rememberLazyListState(initialFirstVisibleItemIndex = selected.coerceAtLeast(0))
    val pad = with(LocalDensity.current) { 24.dp.roundToPx() }
    // The chosen card slides into view along its row (only the row: bringing it into view moved the page too).
    LaunchedEffect(selected) {
        if (selected < 0) return@LaunchedEffect
        val info = row.layoutInfo
        val item = info.visibleItemsInfo.firstOrNull { it.index == selected }
        if (item == null || item.offset < 0 || item.offset + item.size > info.viewportEndOffset) row.animateScrollToItem(selected, -pad)
    }
    LazyRow(Modifier.fillMaxWidth(), state = row, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        items(options.size) { i ->
            val (name, look) = options[i]
            val on = i == selected
            Column(Modifier.width(wide), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(
                    Modifier.fillMaxWidth().height(tall).clip(RoundedCornerShape(18.dp))
                        .background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(wall, back)))
                        .then(if (on) Modifier.border(2.5.dp, scheme.primary, RoundedCornerShape(18.dp)) else Modifier)
                        .clickable { haptics?.tick(); onPick(i) }.padding(10.dp),
                    Alignment.Center,
                ) {
                    val face = look.copy(showDate = false, showAlarm = false, showBattery = false, calendarGlance = false, clockSeconds = false, clockBlink = false)
                    if (look.clock == ClockStyle.Hidden) Text("None", color = (if (light) Color.Black else Color.White).copy(alpha = .6f), style = MaterialTheme.typography.titleMedium)
                    else CompositionLocalProvider(com.zpic.launcher.ui.LocalHomeEditing provides true) {
                        FitBox(Modifier.fillMaxSize(), maxScale = 1f, alignX = .5f) { ClockFace(face, face.homeTextColor?.let { Color(it) } ?: if (light) Color.Black else Color.White, 0, Alignment.CenterHorizontally) }
                    }
                    // Over the clock: its own tap handling (off here, but still there) caught taps meant for the card.
                    Box(Modifier.matchParentSize().clickable(remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, null) { haptics?.tick(); onPick(i) })
                }
                Text(name, style = MaterialTheme.typography.labelLarge, color = if (on) scheme.primary else scheme.onSurface, maxLines = 1)
            }
        }
    }
}

@Composable
private fun ClockPage(s: Settings, up: Up) {
    val colors = MaterialTheme.colorScheme
    // Replays the entrance on the preview, which otherwise only plays when home comes back.
    var replay by remember { mutableIntStateOf(0) }
    Group {
        // Shown on the wallpaper's own colour (and its light or dark side), so a colour choice can be judged as it will look.
        val seed = LocalWallpaperSeed.current
        val back = seed?.let { Color(it) } ?: Color(0xFF15171C)
        val light = ColorUtils.calculateLuminance(back.toArgb()) > .5
        val wall = if (seed == null) back else Color(ColorUtils.blendARGB(seed, if (light) android.graphics.Color.WHITE else android.graphics.Color.BLACK, .45f))
        Box(
            Modifier.fillMaxWidth().height(240.dp).background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(wall, back))).padding(20.dp),
            Alignment.Center,
        ) {
            FitBox(Modifier.fillMaxSize(), maxScale = 1f, alignX = alignOf(s.clockAlignment())) { ClockFace(s, s.homeTextColor?.let { Color(it) } ?: if (light) Color.Black else Color.White, replay, s.clockAlignment().horizontal()) }
        }
        if (s.clockIntro) RowSurface {
            androidx.compose.material3.FilledTonalButton({ replay++ }) {
                Icon(Icons.Outlined.Replay, null, Modifier.size(18.dp)); Spacer(Modifier.width(8.dp)); Text("Replay entrance")
            }
        }
    }
    Group("Style") {
        // Every style shown as itself, live, on your wallpaper's colours: picked by looking, not by reading names.
        RowSurface(key = "Clock style") {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                TwoLine("Clock style", s.clock.title)
                ClockGallery(ClockStyle.entries.map { c -> c.title to s.copy(clock = c) }, ClockStyle.entries.indexOf(s.clock)) { i -> up { it.copy(clock = ClockStyle.entries[i]) }; replay++ }
            }
        }
        val designs = clockDesigns[s.clock].orEmpty()
        if (designs.size > 1) RowSurface(key = "Design") {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                TwoLine("Design", s.clockDesign())
                ClockGallery(designs.map { d -> d to s.copy(clockVariants = s.clockVariants + (s.clock.name to d)) }, designs.indexOf(s.clockDesign()), columns = 3) { i ->
                    up { it.copy(clockVariants = it.clockVariants + (it.clock.name to designs[i])) }; replay++
                }
            }
        }
    }
    Group("Animation") {
        Choice("Digits change by", ClockMotion.entries, s.clockMotion, { it.title }, hint = "Pixels suits the Dot matrix designs", onPick = { v -> up { it.copy(clockMotion = v) } })
        Toggle("Entrance", "The clock assembles itself each time you come home", s.clockIntro) { v -> up { it.copy(clockIntro = v) }; if (v) replay++ }
        if (Shown.Entrance(s)) Range("Entrance speed", s.clockIntroSpeed, .5f..2f, format = { "${(it * 100).roundToInt()}%" }) { v -> up { it.copy(clockIntroSpeed = v) }; replay++ }
        Toggle("Seconds", if (s.clock == ClockStyle.Analog) "A sweeping second hand" else "Small seconds beside the minutes", s.clockSeconds) { v -> up { it.copy(clockSeconds = v) } }
        if (Shown.DigitalClock(s)) Toggle("Pulsing separator", "The colon breathes once a second", s.clockBlink) { v -> up { it.copy(clockBlink = v) } }
    }
    Group("Look") {
        Choice("Size", com.zpic.launcher.data.ClockFit.entries, s.clockFit, { it.title }, hint = when (s.clockFit) {
            com.zpic.launcher.data.ClockFit.Fill -> "Pull the clock taller on home and the digits grow taller to fill it. The date and other lines keep their size"
            com.zpic.launcher.data.ClockFit.Shape -> "The time grows evenly with its frame; Fit trims the space around it. The date and other lines keep their size"
        }, onPick = { v -> up { it.copy(clockFit = v) } })
        Choice("Weight", listOf<ClockWeight?>(null) + ClockWeight.entries, s.clockWeight, { it?.name ?: "Style default" }, onPick = { v -> up { it.copy(clockWeight = v) } })
        Choice("Alignment", listOf<HomeAlign?>(null) + HomeAlign.entries, s.clockAlign, {
            when (it) { null -> "Same as pinned apps"; HomeAlign.Start -> "Left"; HomeAlign.Center -> "Centre"; HomeAlign.End -> "Right" }
        }, onPick = { v -> up { it.copy(clockAlign = v) } })
        var pickingClock by remember { mutableStateOf(false) }
        Choice("Colour", ClockTint.entries, s.clockTint, {
            when (it) { ClockTint.Wallpaper -> "Wallpaper colour"; ClockTint.Ink -> "White or black"; ClockTint.Custom -> "My own colour"; else -> "Theme ${it.name.lowercase()}" }
        }, onPick = { v -> if (v == ClockTint.Custom) pickingClock = true else up { it.copy(clockTint = v) } })
        if (s.clockTint == ClockTint.Custom) ColorRow("Clock colour", s.clockColor, autoText = null) { c -> if (c != null) up { it.copy(clockTint = ClockTint.Custom, clockColor = c) } }
        if (pickingClock) com.zpic.launcher.ui.ColorPickerSheet("Clock colour", s.clockColor, { pickingClock = false }, autoLabel = null,
            live = { c -> up { it.copy(clockTint = ClockTint.Custom, clockColor = c) } }) { c ->
            pickingClock = false
            if (c != null) up { it.copy(clockTint = ClockTint.Custom, clockColor = c) }
        }
        // The clock's typeface, shown as the time in each font: for the styles set in type. Dot matrix, Segment and
        // Analog draw their own digits, so there it isn't offered.
        if (s.clock.takesTypeface) RowSurface(key = "Typeface") {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                TwoLine("Typeface", s.clockFont?.title ?: "The style's own")
                val fonts = listOf<FontChoice?>(null) + FontChoice.entries
                ClockGallery(fonts.map { f -> (f?.title ?: "Style's own") to s.copy(clockFont = f) }, fonts.indexOf(s.clockFont), columns = 3) { i -> up { it.copy(clockFont = fonts[i]) }; replay++ }
            }
        }
        More(listOf("Date and info lines")) {
        ColorRow("Date and info lines", s.dateColor, autoText = "Same as the text on the wallpaper") { c -> up { it.copy(dateColor = c) } }
        }
    }
    Group("Time and date") {
        Choice("Hour format", HourFormat.entries, s.hourFormat, { when (it) { HourFormat.System -> "System"; HourFormat.H12 -> "12-hour"; HourFormat.H24 -> "24-hour" } }, onPick = { v -> up { it.copy(hourFormat = v) } })
        val is24 = when (s.hourFormat) {
            HourFormat.System -> android.text.format.DateFormat.is24HourFormat(LocalContext.current)
            HourFormat.H12 -> false
            HourFormat.H24 -> true
        }
        // A 24-hour clock always has its zero and never has AM/PM, so these would look broken there.
        if (is24) Note("Leading zero and AM / PM", "Only apply to a 12-hour clock. Set Hour format to 12-hour to use them.")
        else {
            Toggle("Leading zero", "07 instead of 7", s.leadingZero) { v -> up { it.copy(leadingZero = v) } }
            Toggle("AM / PM", null, s.showAmPm) { v -> up { it.copy(showAmPm = v) } }
        }
        Toggle("Date", null, s.showDate) { v -> up { it.copy(showDate = v) } }
        if (Shown.Date(s)) {
            // Today's date in the chosen format, so the choice isn't a guess. Short button names, so none is cut off.
            val today = remember { java.util.Date() }
            // The locale as Compose sees it, so the example follows a language change.
            val locale = androidx.compose.ui.platform.LocalConfiguration.current.locales[0]
            val example = when (s.dateStyle) {
                DateStyle.Short -> java.text.SimpleDateFormat("EEE, MMM d", locale).format(today)
                DateStyle.Long -> java.text.SimpleDateFormat("EEEE, MMMM d", locale).format(today)
                DateStyle.Numeric -> java.text.DateFormat.getDateInstance(java.text.DateFormat.SHORT, locale).format(today)
            }
            Choice("Date format", DateStyle.entries, s.dateStyle, hint = "Looks like: $example", onPick = { v -> up { it.copy(dateStyle = v) } })
            Toggle("Date above the clock", null, s.dateAbove) { v -> up { it.copy(dateAbove = v) } }
        }
        Toggle("Next alarm", null, s.showAlarm) { v -> up { it.copy(showAlarm = v) } }
        PermissionToggle("Next calendar event", "Stays on your phone", Manifest.permission.READ_CALENDAR, s.calendarGlance) { v -> up { it.copy(calendarGlance = v) } }
        Toggle("Battery level", null, s.showBattery) { v -> up { it.copy(showBattery = v) } }
    }
}

@Composable
private fun HomePage(s: Settings, up: Up) {
    val context = LocalContext.current
    // Grid changes go through the home arrangement, so what's placed keeps its size on screen.
    val home = (context.applicationContext as ZpicApp).home
    Group("Layouts") {
        // Three layouts to start from, each with its own Apply: none of them is "the current one".
        var confirming by remember { mutableStateOf<HomePreset?>(null) }
        Note("Starting layout", "Moves the clock and text items on your main page. Your apps, folders and widgets stay.")
        HomePreset.entries.forEach { p ->
            Note(p.title, p.hint, key = "preset-${p.name}") { FilledTonalButton({ confirming = p }) { Text("Apply ${p.title}") } }
        }
        confirming?.let { preset ->
            Confirm(
                "Apply the ${preset.title} layout?", "Your clock, pinned list, intention and shelf are rearranged, and any size you gave them is lost. Apps, folders and widgets stay.",
                "Apply", { confirming = null },
            ) { confirming = null; home.applyPreset(preset); SystemActions.toast(context, "${preset.title} layout applied") }
        }
    }
    Group("Grid") {
        // Counted in app spaces, as home shows them: the grid underneath has two steps per space, for widgets' half sizes.
        Note("Columns and rows count app spaces", "One app fills one space; widgets can also take half a space. While arranging, every space shows as a slot.")
        Range("Columns", (s.homeColumns / 2).toFloat(), (com.zpic.launcher.data.MIN_STEP_COLS / 2f)..(com.zpic.launcher.data.MAX_STEP_COLS / 2f), com.zpic.launcher.data.MAX_STEP_COLS / 2 - com.zpic.launcher.data.MIN_STEP_COLS / 2 - 1, { "${it.roundToInt()}" }) { v -> home.setGrid(cols = v.roundToInt() * 2) }
        Range("Rows", (s.homeRows / 2).toFloat(), (com.zpic.launcher.data.MIN_STEP_ROWS / 2f)..(com.zpic.launcher.data.MAX_STEP_ROWS / 2f), com.zpic.launcher.data.MAX_STEP_ROWS / 2 - com.zpic.launcher.data.MIN_STEP_ROWS / 2 - 1, { "${it.roundToInt()}" }) { v -> home.setGrid(rows = v.roundToInt() * 2) }
        // Also here: it sizes home and dock icons too, and on App pages it only shows when they have icons.
        Range("Icon size", s.iconSize.toFloat(), com.zpic.launcher.data.SettingBounds.iconSize.floats, 15, { "${it.roundToInt()} dp" }) { v -> up { it.copy(iconSize = v.roundToInt()) } }
        Toggle("App labels", null, s.homeLabels) { v -> up { it.copy(homeLabels = v) } }
        if (Shown.HomeLabels(s)) Range("Label size", s.homeLabelSize.toFloat(), com.zpic.launcher.data.SettingBounds.homeLabelSize.floats, 8, { "${it.roundToInt()} sp" }) { v -> up { it.copy(homeLabelSize = v.roundToInt()) } }
        More(listOf("Lock layout", "Hide status bar", "Page indicator")) {
        Toggle("Lock layout", "Stops items being moved by accident", s.lockLayout) { v -> up { it.copy(lockLayout = v) } }
        Toggle("Hide status bar", "Swipe down from the edge to see it", s.hideStatusBar) { v -> up { it.copy(hideStatusBar = v) } }
        Choice("Page indicator", com.zpic.launcher.data.PageDots.entries, s.pageDots, ::pageDotsName,
            hint = "Shows with more than one page", onPick = { v -> up { it.copy(pageDots = v) } })
        }
    }
    Group("Dock") {
        var picking by remember { mutableStateOf(false) }
        val allApps by (LocalContext.current.applicationContext as ZpicApp).apps.apps.collectAsState()
        Toggle("Show dock", if (s.dock.isEmpty()) "Choose apps to turn it on" else "${s.dock.size} ${if (s.dock.size == 1) "app" else "apps"}, on every page", s.showDock && s.dock.isNotEmpty()) { v ->
            if (v && s.dock.isEmpty()) picking = true else up { it.copy(showDock = v) }
        }
        Note("Dock apps", "Up to $DOCK_MAX. Icons shrink a little to fit; past about seven the dock scrolls sideways. You can also add or remove an app from its long-press menu.") {
            FilledTonalButton({ picking = true }) { Text(if (s.dock.isEmpty()) "Choose apps" else "Edit apps") }
        }
        if (Shown.Dock(s)) Toggle("Search button", "A search button at the end of the dock", s.dockSearch) { v -> up { it.copy(dockSearch = v) } }
        if (Shown.Dock(s)) Toggle("Music in the dock", "What's playing, with play and skip, above the dock while there's music. Needs notification access", s.dockMusic) { v -> up { it.copy(dockMusic = v) } }
        if (Shown.Dock(s)) com.zpic.launcher.ui.DockPanel.entries.forEach { p ->
            Toggle("${p.title} panel", when (p) {
                com.zpic.launcher.ui.DockPanel.Calendar -> "A button at the end of the dock that opens your next events"
                com.zpic.launcher.ui.DockPanel.Battery -> "A button at the end of the dock that opens the battery's level and charging"
            }, p.name in s.dockPanels) { v -> up { it.copy(dockPanels = if (v) (it.dockPanels + p.name).distinct() else it.dockPanels - p.name) } }
        }
        if (Shown.Dock(s)) Choice("Background", DockStyle.entries, s.dockStyle, { when (it) { DockStyle.Plain -> "None"; DockStyle.Pill -> "Pill"; DockStyle.Bar -> "Card" } }, onPick = { v -> up { it.copy(dockStyle = v) } })
        if (Shown.DockBackground(s)) ColorRow("Dock colour", s.dockColor, autoText = "From your theme", withAlpha = true) { c -> up { it.copy(dockColor = c) } }
        if (picking) DockSheet(allApps, s, { picking = false }) { keys -> up { it.copy(dock = keys, showDock = keys.isNotEmpty()) }; picking = false }
    }
    Group("Intention") {
        RowSurface(key = "Today's intention") {
            var text by remember { mutableStateOf(s.intention) }
            OutlinedTextField(
                text, { text = it; up { c -> c.copy(intention = it) } }, Modifier.fillMaxWidth(),
                label = { Text("Today's intention") }, placeholder = { Text("The one thing that matters today") }, maxLines = 2,
            )
        }
    }
    Group("Pinned apps") {
        Choice("Align", HomeAlign.entries, s.align, onPick = { v -> up { it.copy(align = v) } })
        Choice("Show as", FavStyle.entries, s.favStyle, ::favStyleName, hint = "Both puts each app's icon beside its name", onPick = { v -> up { it.copy(favStyle = v) } })
        if (Shown.PinnedBoth(s)) Choice("Icon side", com.zpic.launcher.data.IconSide.entries, s.favIconSide, { it.title },
            hint = if (s.favIconSide == com.zpic.launcher.data.IconSide.Auto) "On the side the list is aligned to, so the icons line up along its edge" else null,
            onPick = { v -> up { it.copy(favIconSide = v) } })
        if (Shown.PinnedIcons(s)) Choice("Direction", com.zpic.launcher.data.FavFlow.entries, s.favFlow, { it.title },
            hint = "A row of icons across, or a column of them down the side", onPick = { v -> up { it.copy(favFlow = v) } })
        Note("Size follows the area", "Hold the pinned apps on your home screen and pull a corner. To pin an app, hold it anywhere and choose Add to pinned list.")
        Note("Order and colours", "Hold a pinned app and drag it up or down to move it. Left automatic, each app's name and icon take white or dark from the wallpaper right behind it, so a black and white wallpaper reads everywhere; to choose your own, hold the list, then Colour.")
    }
    PinnedOrder(s, up)
    Group("Layout") {
        var confirming by remember { mutableStateOf(false) }
        Note("Start over", "Puts everything back in its default place.") {
            FilledTonalButton({ confirming = true }) { Text("Reset home screen") }
        }
        // Also releases every widget the default layout doesn't show, rather than leave it running unseen, so it's asked first.
        if (confirming) Confirm(
            "Reset your home screen?", "Every page, folder and widget you placed is removed and the default layout comes back. This can't be undone.",
            "Reset", { confirming = false },
        ) { confirming = false; home.reset(); SystemActions.toast(context, "Home screen reset") }
    }
}

@Composable
private fun PinnedOrder(s: Settings, up: Up) {
    val app = LocalContext.current.applicationContext as ZpicApp
    val apps by app.apps.apps.collectAsState()
    val pinned = s.favorites.mapNotNull { k -> apps.firstOrNull { it.key == k } }
    if (!Shown.Pinned(s) || pinned.isEmpty()) return
    Group("Pinned order") {
        pinned.forEachIndexed { i, a ->
            Box(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceBright).padding(start = 20.dp, end = 8.dp, top = 4.dp, bottom = 4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(a.label(s), Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    // Swapped by key with its shown neighbour: the saved list can hold apps not shown here, such as a paused profile's.
                    IconButton({ up { it.copy(favorites = it.favorites.swapKeys(a.key, pinned[i - 1].key)) } }, enabled = i > 0) { Icon(Icons.Outlined.ArrowUpward, "Move up") }
                    IconButton({ up { it.copy(favorites = it.favorites.swapKeys(a.key, pinned[i + 1].key)) } }, enabled = i < pinned.lastIndex) { Icon(Icons.Outlined.ArrowDownward, "Move down") }
                    IconButton({ up { it.copy(favorites = it.favorites - a.key) } }) { Icon(Icons.Outlined.Close, "Unpin") }
                }
            }
        }
    }
}

private fun <T> List<T>.swapKeys(a: T, b: T) = toMutableList().also {
    val i = it.indexOf(a); val j = it.indexOf(b)
    if (i >= 0 && j >= 0) { it[i] = b; it[j] = a }
}

/**
 * A colour setting: its swatch, and the picker on a tap. [autoText] names what null means (and offers it in the
 * picker); without it the setting always has a colour.
 */
@Composable
private fun ColorRow(title: String, color: Int?, autoText: String?, hint: String? = null, withAlpha: Boolean = false, inUse: Int? = null, onPick: (Int?) -> Unit) {
    val haptics = LocalHaptics.current
    val scheme = MaterialTheme.colorScheme
    var open by remember { mutableStateOf(false) }
    RowSurface(Modifier.clickable { haptics?.tick(); open = true }, key = title) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TwoLine(title, listOfNotNull(if (color == null) autoText else colourName(color), hint).joinToString(". "), Modifier.weight(1f))
            Spacer(Modifier.width(16.dp))
            // Automatic shows as the theme's own colours with an "A"; a colour of your own as itself.
            Box(
                Modifier.size(36.dp).clip(CircleShape)
                    .background(if (color == null) androidx.compose.ui.graphics.Brush.linearGradient(listOf(scheme.primaryContainer, scheme.tertiaryContainer)) else androidx.compose.ui.graphics.SolidColor(Color(color)))
                    .border(1.dp, scheme.outlineVariant, CircleShape),
                Alignment.Center,
            ) { if (color == null) Text("A", style = MaterialTheme.typography.labelLarge, color = scheme.onPrimaryContainer) }
        }
    }
    if (open) com.zpic.launcher.ui.ColorPickerSheet(title, color, { open = false }, autoLabel = autoText?.let { "Automatic" }, withAlpha = withAlpha, inUse = inUse, live = { c -> onPick(c) }) { c -> open = false; onPick(c) }
}

/** A colour as people read it: its code, and how see-through it is when it is. */
private fun colourName(argb: Int): String {
    val a = argb ushr 24
    val hex = "#%06X".format(argb and 0xFFFFFF)
    return if (a == 0xFF) hex else "$hex, ${100 - a * 100 / 255}% see-through"
}

/** Asks before something that can't be taken back. */
@Composable
private fun Confirm(title: String, text: String, action: String, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(text) },
        confirmButton = { TextButton(onConfirm) { Text(action) } },
        dismissButton = { TextButton(onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun AppsPage(s: Settings, up: Up) {
    // Re-checked on return from Android's settings, where you may have just allowed what a note asks for.
    @Suppress("UNUSED_VARIABLE") val resumed = LocalResumes.current
    val context = LocalContext.current
    Group("Layout") {
        Choice("App page", DrawerMode.entries, s.drawerMode, {
            when (it) {
                DrawerMode.Text -> "Names only, A to Z"
                DrawerMode.Icons -> "Icons with labels"
                DrawerMode.Custom -> "Custom pages: drag apps anywhere"
                DrawerMode.Groups -> "Smart groups"
                DrawerMode.Orbit -> "Orbit: two rings you spin, A to Z from the middle"
                DrawerMode.Cloud -> "Cloud: pan an endless field"
                DrawerMode.Globe -> "Globe: roll a sphere of apps"
                DrawerMode.Current -> "Current: a wave of apps flowing past"
            }
        }, onPick = { v -> up { it.copy(drawerMode = v) } })
        Choice("Height", com.zpic.launcher.data.PagesHeight.entries, s.pagesHeight, { it.title },
            hint = when (s.pagesHeight) {
                com.zpic.launcher.data.PagesHeight.Auto -> if (s.drawerMode.moves) "Compact for this page: it rises part way, home staying in view. Drag its handle up for the full screen" else "Full screen for lists; compact for Orbit, Cloud, Globe and Current"
                com.zpic.launcher.data.PagesHeight.Full -> "The app pages cover the whole screen"
                com.zpic.launcher.data.PagesHeight.Compact -> "They rise part way, home or a clock in view above. Drag the handle up for the full screen; tap home to put them away. Custom pages always open full screen"
            },
            onPick = { v -> up { it.copy(pagesHeight = v) } })
        if (Shown.CompactPages(s)) Choice("Above the pages", com.zpic.launcher.data.PagesAbove.entries, s.pagesAbove, { it.title },
            hint = when (s.pagesAbove) {
                com.zpic.launcher.data.PagesAbove.Home -> "Home stays just as it is above the pages, its clock and widgets still going"
                com.zpic.launcher.data.PagesAbove.Clock -> "A large clock and the date take the space above the pages"
            },
            onPick = { v -> up { it.copy(pagesAbove = v) } })
        if (Shown.Rail(s)) {
            Choice("A to Z rail", RailSide.entries, s.rail, { when (it) { RailSide.End -> "Right"; RailSide.Start -> "Left"; RailSide.Off -> "Off" } }, onPick = { v -> up { it.copy(rail = v) } })
        }
        if (Shown.Field(s)) Choice("Placement", com.zpic.launcher.data.FieldPlace.entries, s.fieldPlace, { it.title },
            hint = "Low keeps the apps in reach of your thumb", onPick = { v -> up { it.copy(fieldPlace = v) } })
        if (Shown.Field(s)) Note(when (s.drawerMode) {
            DrawerMode.Orbit -> "Spin either ring"
            DrawerMode.Cloud -> "Pan in any direction"
            DrawerMode.Globe -> "Roll in any direction"
            else -> "Drag up or down"
        }, when (s.drawerMode) {
            DrawerMode.Orbit -> "Tap the middle to open the app at the bottom. Drag out from the middle to a letter to jump there."
            DrawerMode.Cloud -> "The field wraps at every edge, and apps near the middle grow. Icon size sets how big they are."
            DrawerMode.Globe -> "Apps grow as they turn toward you. Icon size sets how big they are."
            else -> "Each app grows as the wave lifts it into the middle. Icon size sets how big they are."
        })
        if (Shown.Groups(s)) Note("Grouped by what apps are for", "Always in the same order. Long-press an app to move it to another group.")
        if (Shown.Groups(s)) Toggle("Category chips", "A row of chips above the groups: tap one to see only that group", s.groupChips) { v -> up { it.copy(groupChips = v) } }
        if (Shown.CustomPages(s)) Note("Hold and drag an app to any cell", "Hold at the edge to change page.") {
            // Asked first: one tap used to wipe a hand-made arrangement for good.
            var sorting by remember { mutableStateOf(false) }
            FilledTonalButton({ sorting = true }) { Text("Sort A to Z") }
            if (sorting) androidx.compose.material3.AlertDialog(
                onDismissRequest = { sorting = false },
                title = { Text("Sort A to Z?") },
                text = { Text("Every app goes back into A to Z order. The way you've arranged your custom pages will be lost.") },
                confirmButton = { TextButton({ sorting = false; up { it.copy(customSlots = emptyMap()) } }) { Text("Sort") } },
                dismissButton = { TextButton({ sorting = false }) { Text("Cancel") } },
            )
        }
    }
    Group("Size") {
        if (Shown.NamesOnly(s)) {
            Range("Text size", s.drawerTextSize.toFloat(), com.zpic.launcher.data.SettingBounds.drawerTextSize.floats, 17, { "${it.roundToInt()}" }) { v -> up { it.copy(drawerTextSize = v.roundToInt()) } }
        }
        if (Shown.PagesShowIcons(s)) {
            // Custom page places move with the grid, so every app keeps its row and column.
            Range("Columns", s.columns.toFloat(), com.zpic.launcher.data.SettingBounds.columns.floats, 2, { "${it.roundToInt()}" }) { v -> up { it.copy(columns = v.roundToInt(), customSlots = com.zpic.launcher.data.reslot(it.customSlots, it.columns, it.customRows, v.roundToInt(), it.customRows)) } }
            if (Shown.CustomPages(s)) Range("Rows", s.customRows.toFloat(), com.zpic.launcher.data.SettingBounds.customRows.floats, 3, { "${it.roundToInt()}" }) { v -> up { it.copy(customRows = v.roundToInt(), customSlots = com.zpic.launcher.data.reslot(it.customSlots, it.columns, it.customRows, it.columns, v.roundToInt())) } }
            Range("Icon size", s.iconSize.toFloat(), com.zpic.launcher.data.SettingBounds.iconSize.floats, 15, { "${it.roundToInt()} dp" }) { v -> up { it.copy(iconSize = v.roundToInt()) } }
            Toggle("Labels", null, s.showLabels) { v -> up { it.copy(showLabels = v) } }
        }
        ColorRow("Background colour", s.drawerColor, autoText = "From your theme", hint = "Text on it adjusts to stay readable") { c -> up { it.copy(drawerColor = c) } }
        Range("Background opacity", s.drawerOpacity, com.zpic.launcher.data.SettingBounds.drawerOpacity, format = { "${(it * 100).toInt()}%" }) { v -> up { it.copy(drawerOpacity = v) } }
    }
    // Its own group: it's about what happens after opening an app, not how the pages look.
    Group("After opening an app") {
        // Short names, so all three fit side by side; the line under the title says what each does.
        Choice(
            "Back to the app pages", com.zpic.launcher.data.PagesReturnMode.entries, s.pagesReturnMode,
            {
                when (it) {
                    com.zpic.launcher.data.PagesReturnMode.Timed -> "If quick"
                    com.zpic.launcher.data.PagesReturnMode.Always -> "Always"
                    com.zpic.launcher.data.PagesReturnMode.Never -> "Never"
                }
            },
            hint = when (s.pagesReturnMode) {
                com.zpic.launcher.data.PagesReturnMode.Timed -> "Come back within ${s.backToPagesSeconds} seconds of opening an app from the app pages and they're still there. Later, it's home"
                com.zpic.launcher.data.PagesReturnMode.Always -> "Coming back from an app opened on the app pages always finds them still there"
                com.zpic.launcher.data.PagesReturnMode.Never -> "Coming back from any app shows the home screen"
            },
            onPick = { v -> up { it.copy(pagesReturnMode = v) } },
        )
        if (Shown.BackIfQuick(s)) {
            Range("Within", s.backToPagesSeconds.toFloat(), com.zpic.launcher.data.SettingBounds.backToPagesSeconds.floats, format = { "${it.roundToInt()} seconds" }) { v -> up { it.copy(backToPagesSeconds = v.roundToInt()) } }
        }
    }
    Group("Recent") {
        Toggle("Show recent apps", "On their own card, with how long ago", s.suggestions) { v -> up { it.copy(suggestions = v) } }
        if (Shown.Recents(s)) {
            Toggle("Include apps opened elsewhere", "Also counts apps you opened outside Zpic", s.recentsFromSystem) { v -> up { it.copy(recentsFromSystem = v) } }
            if (s.recentsFromSystem && !hasUsageAccess(context)) Note("Needs usage access") {
                FilledTonalButton({ SystemActions.start(context, Intent(AndroidSettings.ACTION_USAGE_ACCESS_SETTINGS)) }) { Text("Allow usage access") }
            }
        }
    }
    Group("Search") {
        PermissionToggle("Search contacts", "Stays on your phone", Manifest.permission.READ_CONTACTS, s.searchContacts) { v -> up { it.copy(searchContacts = v) } }
        More(listOf("Search app shortcuts", "Search Zpic's settings", "Search bar", "Open keyboard with apps", "Open the only match")) {
        Toggle("Search app shortcuts", "Things apps can jump straight to, like a new message or a saved place", s.searchShortcuts) { v -> up { it.copy(searchShortcuts = v) } }
        Toggle("Search Zpic's settings", "Type an option's name to jump straight to it", s.searchZpicSettings) { v -> up { it.copy(searchZpicSettings = v) } }
        Choice("Search bar", SearchPosition.entries, s.searchPosition, { when (it) { SearchPosition.Bottom -> "Bottom"; SearchPosition.Top -> "Top" } }, onPick = { v -> up { it.copy(searchPosition = v) } })
        Toggle("Open keyboard with apps", "Start typing as soon as the page opens", s.autoKeyboard) { v -> up { it.copy(autoKeyboard = v) } }
        Toggle("Open the only match", "Launch as soon as search finds one app", s.autoLaunch) { v -> up { it.copy(autoLaunch = v) } }
        }
    }
}

@Composable
private fun IconsPage(s: Settings, up: Up) {
    val app = LocalContext.current.applicationContext as ZpicApp
    val apps by app.apps.apps.collectAsState()
    val colors = rememberIconColors(MaterialTheme.colorScheme.onSurface, s)
    Group {
        RowSurface {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                apps.take(5).forEach { AppIcon(it, s, 52, colors) }
            }
        }
    }
    Group("Adaptive style") {
        Choice("Style", IconStyle.entries, s.iconStyle, {
            when (it) {
                IconStyle.System -> "Full colour"
                IconStyle.Tonal -> "Tonal"
                IconStyle.Surface -> "Surface"
                IconStyle.TwoTone -> "Two-tone"
                IconStyle.Ghost -> "Glyph only"
                IconStyle.Monogram -> "Monogram"
            }
        }, hint = null, onPick = { v -> up { it.copy(iconStyle = v) } })
        if (Shown.GlyphOnly(s)) Choice("Glyph colour", GlyphInk.entries, s.glyphInk, { if (it == GlyphInk.Theme) "Match theme" else "White" }, onPick = { v -> up { it.copy(glyphInk = v) } })
        Choice("Shape", IconShape.entries, s.iconShape, onPick = { v -> up { it.copy(iconShape = v) } })
        if (Shown.MatchWidgets(s)) Toggle("Match widgets", "Icon backgrounds take your widgets' card colour, and symbols their accent. Your own icon colours win", s.iconMatchWidgets) { v -> up { it.copy(iconMatchWidgets = v) } }
        // Only themed styles recolour icons, so only they have pictures to tint.
        if (Shown.TintDetailed(s)) Toggle(
            "Tint detailed icons",
            "Icons that are pictures, like game art, take your theme's colours. Off, they keep their own.",
            s.tintPictureIcons,
        ) { v -> up { it.copy(tintPictureIcons = v) } }
        if (Shown.IconBackground(s)) {
            ColorRow("Background colour", s.iconBgColor, autoText = "From your theme") { c -> up { it.copy(iconBgColor = c) } }
            ColorRow("Symbol colour", s.iconFgColor, autoText = "From your theme") { c -> up { it.copy(iconFgColor = c) } }
        }
    }
    // Every icon designed at once, seen in the preview above as it changes: the logo's size, where the colours come
    // from, how the plate is filled, and the effects over it. Each row shows only for the styles it changes.
    Group("Icon design") {
        fun design(change: (com.zpic.launcher.data.IconDesign) -> com.zpic.launcher.data.IconDesign) = up { it.copy(iconDesign = change(it.iconDesign)) }
        val d = s.iconDesign
        if (Shown.IconBackground(s)) Range("Logo size", d.logoScale, com.zpic.launcher.data.SettingBounds.logoScale, 11, { "${(it * 100).roundToInt()}%" }) { v -> design { it.copy(logoScale = (v * 20).roundToInt() / 20f) } }
        if (Shown.IconBackground(s)) Choice(
            "Colours from", com.zpic.launcher.data.IconColourSource.entries, d.colours, { it.title },
            hint = if (d.colours == com.zpic.launcher.data.IconColourSource.App) "Each icon in the colour its app is known by, made to suit your theme" else null,
            onPick = { v -> design { it.copy(colours = v) } },
        )
        if (Shown.MatchWidgets(s)) Choice("Background fill", com.zpic.launcher.data.IconFill.entries, d.fill, { it.title }, onPick = { v -> design { it.copy(fill = v) } })
        if (Shown.IconBackground(s)) Toggle("Logo shadow", "A soft shadow under each logo, lifting it off its plate", d.shadow) { v -> design { it.copy(shadow = v) } }
        if (Shown.Plate(s)) Toggle("Shine", "A soft light from the top left of every icon", d.shine) { v -> design { it.copy(shine = v) } }
        if (Shown.Plate(s)) Choice("Edge", com.zpic.launcher.data.IconEdge.entries, d.edge, { it.title }, hint = "A ring along each icon's shape", onPick = { v -> design { it.copy(edge = v) } })
        if (Shown.Plate(s)) Toggle("Grain", "A fine texture over every icon, like printed paper", d.grain) { v -> design { it.copy(grain = v) } }
        if (d != com.zpic.launcher.data.IconDesign()) Note("Start over", "Logo size, colours and every effect back to how they were.") {
            FilledTonalButton({ design { com.zpic.launcher.data.IconDesign() } }) { Text("Reset icon design") }
        }
    }
    val packs = remember { app.icons.installedPacks() }
    Group("Icon pack") {
        if (packs.isEmpty()) Note("No packs installed", "Any Nova-compatible pack appears here.")
        else Choice("Icon pack", listOf<String?>(null) + packs.map { it.packageName }, s.iconPack, { k -> packs.firstOrNull { it.packageName == k }?.label ?: "None" }, onPick = { v -> up { it.copy(iconPack = v) } })
    }
}

/** A scene at one moment, drawn off the main thread. */
@Composable
private fun SceneImage(scene: Scene, tones: Tones, p: Float, w: Int, h: Int, modifier: Modifier) {
    // Two at a time, and a phone short of memory shows the card's colour rather than crashing settings: opening the
    // stills started all sixty renders at once.
    val bitmap by produceState<Bitmap?>(null, scene, tones, p) {
        value = withContext(scenePainting) { runCatching { Scenes.picture(scene, tones, p, w, h) }.getOrNull() }
    }
    Box(modifier.background(MaterialTheme.colorScheme.surfaceContainerHigh)) {
        bitmap?.let { Image(it.asImageBitmap(), "${scene.name}, ${tones.name}", Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
    }
}

/** Where scene thumbnails are painted: two at a time, so a page of them doesn't take every core and all the memory. */
@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
private val scenePainting = Dispatchers.Default.limitedParallelism(2)

/**
 * A scene playing its unlock as the phone will: the lock screen's moment, the change, then home's, over again. A
 * label says which moment is showing; a tap plays it from the start.
 */
@Composable
private fun ScenePlayer(scene: Scene, tones: Tones, modifier: Modifier) {
    when (scene.kind) {
        // One picture: the full one for this size, the small one meanwhile.
        com.zpic.launcher.system.SceneKind.Still -> return BoxWithConstraints(modifier) {
            val wPx = constraints.maxWidth; val hPx = constraints.maxHeight
            val frames by produceState<com.zpic.launcher.system.Frames?>(null, scene, tones, wPx, hPx) {
                value = withContext(scenePainting) { runCatching { Scenes.frames(scene, tones, wPx, hPx) }.getOrNull() }
            }
            val f = frames
            if (f == null) SceneImage(scene, tones, 1f, THUMB_W, THUMB_H, Modifier.fillMaxSize())
            else androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) { drawIntoCanvas { Scenes.draw(it.nativeCanvas, size.width, size.height, scene, tones, 1f, f) } }
        }
        else -> Unit
    }
    val app = LocalContext.current.applicationContext as ZpicApp
    val p = remember { Animatable(0f) }
    var round by remember { mutableIntStateOf(0) }
    LaunchedEffect(scene, tones, round) {
        while (true) {
            p.snapTo(0f); delay(1000)
            p.animateTo(1f, tween(unlockMs(app.settings.settings.value).toInt(), easing = androidx.compose.animation.core.LinearEasing))
            delay(2600)
        }
    }
    BoxWithConstraints(modifier.clickable(onClickLabel = "Play again") { round++ }) {
        // A lit scene's frames are rendered for this size first; its still picture shows meanwhile.
        val wPx = constraints.maxWidth; val hPx = constraints.maxHeight
        val frames by produceState<com.zpic.launcher.system.Frames?>(null, scene, tones, wPx, hPx) {
            value = if (scene.lit == null && scene.live == null) null else withContext(scenePainting) { runCatching { Scenes.frames(scene, tones, wPx, hPx) }.getOrNull() }
        }
        // An animated scene's motion is rendered small for each frame of the unlock, as on the phone.
        val buffer = remember(wPx, hPx) { if (scene.live != null) Scenes.LiveBuffer(wPx.coerceAtLeast(1), hPx.coerceAtLeast(1)) else null }
        if ((scene.lit != null || scene.live != null) && frames == null) SceneImage(scene, tones, 1f, THUMB_W, THUMB_H, Modifier.fillMaxSize())
        else androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
            drawIntoCanvas {
                val q = p.value
                if (buffer != null && q > 0f && q < 1f) Scenes.drawLive(it.nativeCanvas, size.width, size.height, scene, tones, scene.timeAt(q), buffer)
                else Scenes.draw(it.nativeCanvas, size.width, size.height, scene, tones, q, frames)
            }
        }
        val moment = when { p.value <= 0f -> "Lock screen"; p.value >= 1f -> "Home screen"; else -> "Unlocking" }
        Surface(Modifier.align(Alignment.BottomCenter).padding(14.dp), shape = CircleShape, color = Color.Black.copy(alpha = .5f)) {
            Row(Modifier.padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(if (p.value <= 0f) Icons.Outlined.Lock else if (p.value >= 1f) Icons.Outlined.Home else Icons.Outlined.LockOpen, null, Modifier.size(16.dp), tint = Color.White)
                Text(moment, Modifier.padding(start = 6.dp), color = Color.White, style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

/** How big the picker's cards are rendered, px: about the size they're shown at. */
private const val THUMB_W = 216
private const val THUMB_H = 460

/** A colour set at a glance: its three telling colours in one round chip. */
@Composable
private fun ToneChip(scene: Scene, tones: Tones, on: Boolean, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Column(Modifier.clip(RoundedCornerShape(16.dp)).clickable(onClick = onClick).padding(6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        androidx.compose.foundation.Canvas(Modifier.size(48.dp).then(if (on) Modifier.border(3.dp, scheme.primary, CircleShape) else Modifier).padding(if (on) 5.dp else 0.dp).clip(CircleShape)) {
            val cs = scene.swatch.map { Color(tones[it]) }
            drawRect(cs[0])
            drawArc(cs[1], -90f, 180f, true)
            drawCircle(cs[2], size.minDimension * .2f)
        }
        Text(tones.name, Modifier.padding(top = 4.dp), style = MaterialTheme.typography.labelMedium, color = if (on) scheme.primary else scheme.onSurface)
    }
}

@Composable
private fun SceneSheet(
    scene: Scene, first: Int, target: WallpaperTarget, onTarget: (WallpaperTarget) -> Unit, onDismiss: () -> Unit,
    onMoving: (Int) -> Unit, onStill: (Int) -> Unit, onSystem: (Int) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    var pick by remember(scene) { mutableIntStateOf(first) }
    val tones = scene.tones[pick]
    ModalBottomSheet(onDismiss, sheetState = rememberFullSheetState()) {
        Column(Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding().padding(horizontal = 24.dp).padding(bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Column {
                Text(scene.name, style = MaterialTheme.typography.titleLarge)
                Text(scene.about, style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
            }
            ScenePlayer(scene, tones, Modifier.align(Alignment.CenterHorizontally).size(width = 172.dp, height = 362.dp).clip(RoundedCornerShape(30.dp)))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                scene.tones.forEachIndexed { i, t -> ToneChip(scene, t, i == pick) { pick = i } }
            }
            val kind = scene.kind
            if (kind != com.zpic.launcher.system.SceneKind.Still) {
                Text("Moving", style = MaterialTheme.typography.labelLarge, color = scheme.primary)
                Text(
                    if (kind == com.zpic.launcher.system.SceneKind.Animated) "The lock screen shows its first frame; unlocking plays its motion into the home screen's, then it stays still. It only moves as you unlock, so it costs no battery the rest of the time."
                    else "The lock screen shows the first moment; unlocking turns it into the second. It only moves as you unlock, so it costs no battery the rest of the time.",
                    style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant,
                )
                Button({ onMoving(pick) }, Modifier.fillMaxWidth()) {
                    Icon(Icons.Outlined.PlayCircle, null, Modifier.size(18.dp)); Spacer(Modifier.size(8.dp)); Text("Set moving wallpaper")
                }
            }
            Text(if (kind == com.zpic.launcher.system.SceneKind.Still) "Set it on" else "Still", style = MaterialTheme.typography.labelLarge, color = scheme.primary)
            Text(
                when (kind) {
                    com.zpic.launcher.system.SceneKind.Unlock -> "On both screens, the lock screen gets the first moment and home the second."
                    com.zpic.launcher.system.SceneKind.Animated -> "On both screens, the lock screen gets its first frame and home its last."
                    com.zpic.launcher.system.SceneKind.Still -> "Choose its colours above, then where it goes."
                },
                style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant,
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)) {
                WallpaperTarget.entries.forEachIndexed { i, o ->
                    ToggleButton(
                        o == target, { onTarget(o) }, Modifier.weight(1f),
                        shapes = when (i) {
                            0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                            WallpaperTarget.entries.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                            else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                        },
                    ) { Text(o.screens(), maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = androidx.compose.ui.text.style.TextAlign.Center) }
                }
            }
            if (kind == com.zpic.launcher.system.SceneKind.Still) Button({ onStill(pick) }, Modifier.fillMaxWidth()) { Text("Set wallpaper") }
            else androidx.compose.material3.FilledTonalButton({ onStill(pick) }, Modifier.fillMaxWidth()) { Text("Set still wallpaper") }
            androidx.compose.material3.OutlinedButton({ onSystem(pick) }, Modifier.fillMaxWidth()) { Text("Set with my phone's wallpaper app") }
        }
    }
}

@Composable
private fun WallpaperPage(s: Settings, up: Up) {
    val context = LocalContext.current
    val app = context.applicationContext as ZpicApp
    val scope = rememberCoroutineScope()
    var target by rememberSaveable { mutableStateOf(WallpaperTarget.Both) }
    var busy by remember { mutableStateOf(false) }
    var separate by remember { mutableStateOf(app.wallpaper.hasSeparateLock) }
    var open by remember { mutableStateOf<Pair<Scene, Int>?>(null) }
    // Re-read on return from the system's wallpaper screens.
    val resumed = LocalResumes.current
    val moving = remember(resumed, s.wallScene, s.wallTones) { app.wallpaper.movingIsSet }

    fun run(block: suspend () -> Unit) {
        busy = true
        scope.launch {
            val result = runCatching { block() }
            // Leaving the page mid-apply cancels this, but the wallpaper may well be set: say nothing rather than "Couldn't".
            if (result.exceptionOrNull() is kotlinx.coroutines.CancellationException) { busy = false; return@launch }
            busy = false
            // Just set for both screens (or kept matched), the lock screen shows the same picture: no "has its own" note.
            separate = if (result.isSuccess && (target == WallpaperTarget.Both || s.lockFollowsHome)) false else app.wallpaper.hasSeparateLock
            SystemActions.toast(context, if (result.isSuccess) "Wallpaper set" else "Couldn't set wallpaper")
        }
    }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        if (uri != null) run { app.wallpaper.applyImage(uri, effective(target, s)) }
    }
    val setMoving = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (app.wallpaper.movingIsSet) {
            // Before Android 14 a lock screen with its own picture hides the moving one; asked for both, it follows home.
            if (android.os.Build.VERSION.SDK_INT < 34 && target != WallpaperTarget.Home) scope.launch { runCatching { app.wallpaper.makeLockFollowHome() } }
            app.wallpaperState.refresh()
            SystemActions.toast(context, "Moving wallpaper set")
        }
    }
    Group {
        // For photos and the designs below alike.
        Choice("Set wallpapers on", WallpaperTarget.entries, target, { it.screens() }, onPick = { target = it })
        Note("Your photos") {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Button({ pick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }, enabled = !busy) { Text("Choose a photo") }
                if (busy) LoadingIndicator(Modifier.size(40.dp))
            }
        }
    }
    Text(
        "Tap a wallpaper to see it move and choose its colours inside, then set it.",
        Modifier.padding(horizontal = 16.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    val (movers, stills) = Scenes.all.partition { it.kind != com.zpic.launcher.system.SceneKind.Still }
    // One set at a time: in one long scroll the sixty still ones sat out of sight below the moving ones.
    var stillShown by rememberSaveable { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)) {
        listOf(false to "Moving · ${movers.size}", true to "Still · ${stills.size}").forEachIndexed { i, (still, label) ->
            ToggleButton(
                stillShown == still, { stillShown = still }, Modifier.weight(1f),
                shapes = if (i == 0) ButtonGroupDefaults.connectedLeadingButtonShapes() else ButtonGroupDefaults.connectedTrailingButtonShapes(),
            ) { Text(label) }
        }
    }
    listOf(if (stillShown) stills else movers).forEach { list ->
        // One phone-shaped card per wallpaper, three to a row; its colour sets are inside it.
        list.chunked(3).forEach { row ->
            Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { scene ->
                    val current = moving && s.wallScene == scene.id
                    val shown = if (current) scene.tones.getOrElse(s.wallTones) { scene.tones.first() } else scene.tones.first()
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        Box {
                            SceneImage(scene, shown, 1f, THUMB_W, THUMB_H, Modifier.fillMaxWidth().aspectRatio(.47f).clip(RoundedCornerShape(24.dp)).clickable(enabled = !busy) { open = scene to scene.tones.indexOf(shown).coerceAtLeast(0) })
                            if (current) Surface(Modifier.align(Alignment.TopCenter).padding(8.dp), shape = CircleShape, color = MaterialTheme.colorScheme.primary) {
                                Text("Moving now", Modifier.padding(horizontal = 8.dp, vertical = 3.dp), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onPrimary)
                            }
                        }
                        Text(scene.name, Modifier.padding(top = 4.dp, bottom = 6.dp), style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
    open?.let { (scene, first) ->
        SceneSheet(
            scene, first, target, { target = it }, { open = null },
            onMoving = { i ->
                open = null
                // Saved first: the moving wallpaper reads it as soon as the system starts it.
                up { it.copy(wallScene = scene.id, wallTones = i) }
                if (app.wallpaper.movingIsSet) SystemActions.toast(context, "Moving wallpaper changed")
                else if (runCatching { setMoving.launch(app.wallpaper.movingIntent()) }.isFailure && runCatching { setMoving.launch(app.wallpaper.movingListIntent()) }.isFailure) {
                    SystemActions.toast(context, "Your phone can't set moving wallpapers")
                }
            },
            onStill = { i ->
                open = null
                run { app.wallpaper.applyScene(scene, scene.tones[i], effective(target, s), samePicture = s.lockFollowsHome) }
            },
            onSystem = { i ->
                open = null
                scope.launch {
                    // Writing a full-screen PNG takes long enough to freeze the screen, so it's done off the main thread.
                    val intent = runCatching {
                        val art = app.wallpaper.renderFull(scene, scene.tones[i])
                        withContext(Dispatchers.IO) { app.wallpaper.systemSetIntent(art) }
                    }.getOrNull()
                    if (intent == null || !SystemActions.start(context, intent)) SystemActions.toast(context, "Your phone has no wallpaper app for this")
                }
            },
        )
    }
    Group("Lock screen") {
        Toggle("Keep lock screen matched", "What's on your home screen shows on the lock screen too, even if set from another app", s.lockFollowsHome) { v ->
            up { it.copy(lockFollowsHome = v) }
            if (v) run { app.wallpaper.makeLockFollowHome() }
        }
        if (!s.lockFollowsHome && separate) Note("Lock screen has its own wallpaper") {
            androidx.compose.material3.FilledTonalButton({ run { app.wallpaper.makeLockFollowHome() } }, enabled = !busy) { Text("Use home wallpaper once") }
        }
    }
    Group("Moving wallpaper") {
        // How quickly home's moment arrives after unlocking: a quick flash, or a slow reveal.
        Range("Unlock speed", s.wallUnlockMs.coerceIn(UNLOCK_RANGE) / 1000f, UNLOCK_RANGE.first / 1000f..UNLOCK_RANGE.last / 1000f, format = { v ->
            val label = when { v < .8f -> "Quick"; v < 2.2f -> "Normal"; else -> "Slow" }
            "$label · ${"%.1f".format(java.util.Locale.ROOT, v)} s"
        }) { v -> up { it.copy(wallUnlockMs = (v * 1000).roundToInt()) } }
    }
    Group("Adjust") {
        Range("Dim wallpaper", s.wallpaperDim, com.zpic.launcher.data.SettingBounds.wallpaperDim, format = { "${(it * 100).toInt()}%" }) { v -> up { it.copy(wallpaperDim = v) } }
    }
}

private fun WallpaperTarget.screens() = when (this) { WallpaperTarget.Both -> "Both"; WallpaperTarget.Home -> "Home"; WallpaperTarget.Lock -> "Lock screen" }

/** With matching on, a lock-only wallpaper would just be undone, so home is what really gets set. */
private fun effective(target: WallpaperTarget, s: Settings) =
    if (s.lockFollowsHome && target == WallpaperTarget.Lock) WallpaperTarget.Both else target

/** What goes through the accessibility service, and so needs it allowed. */
private val serviceGestures = setOf(Gesture.Lock, Gesture.Recents, Gesture.Screenshot)

private val gestureChoices = listOf(Gesture.None, Gesture.Notifications, Gesture.QuickSettings, Gesture.Drawer, Gesture.Search, Gesture.Recents, Gesture.Screenshot, Gesture.Lock, Gesture.Arrange, Gesture.Settings, Gesture.App)

@Composable
private fun GesturesPage(s: Settings, up: Up) {
    // Re-checked on return from Android's settings, where you may have just allowed what a note asks for.
    @Suppress("UNUSED_VARIABLE") val resumed = LocalResumes.current
    val context = LocalContext.current
    val pages = (LocalContext.current.applicationContext as ZpicApp).home.pageCount(s)
    Group("On the home screen") {
        GestureRow("Swipe up", GestureKind.SwipeUp, GestureBinding(Gesture.Drawer), s, fixed = "Always opens your apps") {}
        GestureRow("Swipe down", GestureKind.SwipeDown, s.swipeDown, s) { v -> up { it.copy(swipeDown = v) } }
        // With more than one page, sideways swipes turn pages; past the first or last page they run their gesture.
        val sideways = if (pages > 1) "With $pages pages: swipe right on the first page, left on the last" else null
        GestureRow("Swipe left", GestureKind.SwipeLeft, s.swipeLeft, s, note = sideways) { v -> up { it.copy(swipeLeft = v) } }
        GestureRow("Swipe right", GestureKind.SwipeRight, s.swipeRight, s, note = sideways) { v -> up { it.copy(swipeRight = v) } }
        GestureRow("Double-tap", GestureKind.DoubleTap, s.doubleTap, s) { v -> up { it.copy(doubleTap = v) } }
    }
    Group("With two fingers") {
        GestureRow("Pinch in", GestureKind.PinchIn, s.pinchIn, s) { v -> up { it.copy(pinchIn = v) } }
        GestureRow("Pinch out", GestureKind.PinchOut, s.pinchOut, s) { v -> up { it.copy(pinchOut = v) } }
        GestureRow("Two-finger swipe up", GestureKind.TwoUp, s.twoFingerUp, s) { v -> up { it.copy(twoFingerUp = v) } }
        GestureRow("Two-finger swipe down", GestureKind.TwoDown, s.twoFingerDown, s) { v -> up { it.copy(twoFingerDown = v) } }
        GestureRow("Two-finger swipe left", GestureKind.TwoLeft, s.twoFingerLeft, s) { v -> up { it.copy(twoFingerLeft = v) } }
        GestureRow("Two-finger swipe right", GestureKind.TwoRight, s.twoFingerRight, s) { v -> up { it.copy(twoFingerRight = v) } }
    }
    Group("Feel") {
        Toggle("Show what a gesture will do", "While you swipe or pinch, a small label says what letting go does: at the edge for a swipe, level with where your finger starts for left or right, in the middle for a pinch", s.gestureHints) { v -> up { it.copy(gestureHints = v) } }
        Toggle("Home follows your finger", "Home gives a little as you swipe, draws in or spreads as you pinch, then springs back", s.motionGestures) { v -> up { it.copy(motionGestures = v) } }
        if (Shown.GestureMotion(s)) GestureEachRow(s, up)
        Range("Swipe distance", s.gestureReach, com.zpic.launcher.data.SettingBounds.gestureReach, format = { when { it < .8f -> "Short"; it > 1.3f -> "Long"; else -> "Normal" } }) { v -> up { it.copy(gestureReach = v) } }
    }
    val uses = GestureKind.entries.any { s.binding(it)?.action in serviceGestures }
    if (uses && !SystemActions.isLockServiceOn(context)) Group("Permission") {
        Note("Needs one permission", "Turn on Zpic gestures and island in Accessibility. It only locks, shows recent apps or takes a screenshot when you ask, and never reads what's in your apps.") {
            FilledTonalButton({ SystemActions.start(context, Intent(AndroidSettings.ACTION_ACCESSIBILITY_SETTINGS)) }) { Text("Open Accessibility") }
        }
    }
}

/** Which gestures show as they're made (their hint, and home following), each on or off. */
@Composable
private fun GestureEachRow(s: Settings, up: Up) {
    val haptics = LocalHaptics.current
    // Only gestures that do something: one set to Nothing never shows anything to switch off.
    val all = listOf(
        Triple(GestureKind.SwipeDown, "Swipe down", s.swipeDown), Triple(GestureKind.SwipeLeft, "Swipe left", s.swipeLeft), Triple(GestureKind.SwipeRight, "Swipe right", s.swipeRight),
        Triple(GestureKind.PinchIn, "Pinch in", s.pinchIn), Triple(GestureKind.PinchOut, "Pinch out", s.pinchOut),
        Triple(GestureKind.TwoUp, "Two fingers up", s.twoFingerUp), Triple(GestureKind.TwoDown, "Two fingers down", s.twoFingerDown),
        Triple(GestureKind.TwoLeft, "Two fingers left", s.twoFingerLeft), Triple(GestureKind.TwoRight, "Two fingers right", s.twoFingerRight),
    ).filter { it.third.action != Gesture.None }.map { it.first to it.second }
    if (all.isEmpty()) return
    RowSurface(key = "Animate each gesture") {
        Column {
            TwoLine("Animate each gesture", "Tap one to make it run quietly, with no label and no movement as you make it")
            androidx.compose.foundation.layout.FlowRow(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                all.forEach { (kind, label) ->
                    val on = kind.name !in s.gestureQuiet
                    androidx.compose.material3.FilterChip(
                        on, { haptics?.tick(); up { it.copy(gestureQuiet = if (on) it.gestureQuiet + kind.name else it.gestureQuiet - kind.name) } },
                        { Text(label) },
                        leadingIcon = if (on) { { Icon(Icons.Outlined.Check, null, Modifier.size(18.dp)) } } else null,
                    )
                }
            }
        }
    }
}

/**
 * One gesture: a small phone shows it being made, over and over, next to what it does now. Tap to choose what it does;
 * "Open an app" goes straight on to a searchable list of apps.
 */
@Composable
private fun GestureRow(title: String, kind: GestureKind, binding: GestureBinding, s: Settings, fixed: String? = null, note: String? = null, onChange: (GestureBinding) -> Unit) {
    val app = LocalContext.current.applicationContext as ZpicApp
    val apps by app.apps.apps.collectAsState()
    val haptics = LocalHaptics.current
    var choosing by remember { mutableStateOf(false) }
    var picking by remember { mutableStateOf(false) }
    val appName = apps.firstOrNull { it.key == binding.app }?.label(s)
    val needsLock = binding.action in serviceGestures && !SystemActions.isLockServiceOn(LocalContext.current)
    RowSurface(if (fixed == null) Modifier.clickable { haptics?.tick(); choosing = true } else Modifier, key = title) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            GestureDemo(kind, binding.action, Modifier.size(width = 52.dp, height = 84.dp), apps.firstOrNull { it.key == binding.app }, s)
            Column(Modifier.weight(1f).padding(start = 18.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(
                    fixed ?: binding.action.title(appName) + if (needsLock) ". Needs Zpic gestures and island: allow it below" else "",
                    style = MaterialTheme.typography.bodyMedium, color = if (fixed == null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (note != null) Text(note, Modifier.padding(top = 2.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (fixed == null) Icon(Icons.Outlined.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    if (choosing) ModalBottomSheet({ choosing = false }, sheetState = rememberFullSheetState()) {
        Column(Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding().padding(bottom = 16.dp)) {
            Row(Modifier.padding(horizontal = 24.dp).padding(bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                GestureDemo(kind, binding.action, Modifier.size(width = 44.dp, height = 72.dp), apps.firstOrNull { it.key == binding.app }, s)
                Text(title, Modifier.padding(start = 16.dp), style = MaterialTheme.typography.headlineSmall)
            }
            gestureChoices.forEach { g ->
                val on = g == binding.action
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 12.dp).clip(RoundedCornerShape(20.dp))
                        .background(if (on) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent)
                        .selectable(on, role = androidx.compose.ui.semantics.Role.RadioButton) {
                            haptics?.tick()
                            if (g == Gesture.App) { choosing = false; picking = true } else { onChange(GestureBinding(g)); choosing = false }
                        }.padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(g.icon, null, tint = if (on) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(g.title(if (g == Gesture.App && on) appName else null), Modifier.padding(start = 16.dp).weight(1f), style = MaterialTheme.typography.bodyLarge)
                    if (g == Gesture.App) Icon(Icons.Outlined.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    else if (on) Icon(Icons.Outlined.Check, "Chosen", tint = MaterialTheme.colorScheme.onSecondaryContainer)
                }
            }
        }
    }
    if (picking) AppPickerSheet("$title opens", apps, s, { picking = false }, selected = binding.app.takeIf { binding.action == Gesture.App }) {
        onChange(GestureBinding(Gesture.App, it.key)); picking = false
    }
}

@Composable
private fun FocusPage(s: Settings, up: Up) {
    val context = LocalContext.current
    val app = context.applicationContext as ZpicApp
    val apps by app.apps.apps.collectAsState()
    var chooser by remember { mutableStateOf<String?>(null) }
    Group("Pause before opening") {
        Note("A short breath before distracting apps", "You can always continue.") {
            FilledTonalButton({ chooser = "pause" }) { Text("Choose apps (${s.distracting.size})") }
        }
        Range("Length", s.pauseSeconds.toFloat(), com.zpic.launcher.data.SettingBounds.pauseSeconds.floats, 16, { "${it.roundToInt()} s" }) { v -> up { it.copy(pauseSeconds = v.roundToInt()) } }
    }
    Group("Daily opens") {
        // Every app, not only the distracting ones above: said, so Phone or Messages pausing isn't a surprise.
        Note("Counts every app", "Any app opened more times than this in a day pauses first, Phone and Messages included.")
        Range("Pause after this many opens a day", s.openNudge.toFloat(), com.zpic.launcher.data.SettingBounds.openNudge.floats, 29, { if (it.roundToInt() < 1) "Off" else "${it.roundToInt()}" }) { v -> up { it.copy(openNudge = v.roundToInt()) } }
    }
    Group("Focus modes") {
        val onNow = com.zpic.launcher.data.AppVisibility.now(s).mode?.id
        s.modes.forEach { m ->
            val scheduled = m.startHour >= 0
            val byClock = scheduled && onNow == m.id && s.manualMode != m.id
            val hint = "${m.hidden.size} apps hidden" + when {
                !scheduled -> ""
                // Start and end on the same hour can never be "between" them, so it would silently never turn on.
                m.startHour == m.endHour -> ". Start and end are the same hour, so the schedule never turns it on"
                byClock -> ", ${m.startHour}:00 to ${m.endHour}:00. On now, by its schedule"
                s.modeOff == m.id && System.currentTimeMillis() < s.modeOffUntil -> ", ${m.startHour}:00 to ${m.endHour}:00. Off until ${m.endHour}:00, then back on schedule"
                else -> ", ${m.startHour}:00 to ${m.endHour}:00"
            }
            // Shows as on while its schedule has it on, not only when switched on by hand.
            Toggle(m.name, hint, s.manualMode == m.id || byClock) { v ->
                up {
                    when {
                        v -> it.copy(manualMode = m.id, modeOff = null)
                        // Its schedule has it on: off until the schedule would end it, then the schedule carries on as usual.
                        byClock -> it.copy(manualMode = null, modeOff = m.id, modeOffUntil = com.zpic.launcher.data.nextHour(m.endHour))
                        // Switched on by hand inside its own schedule: off means off too, until the schedule would end it.
                        // Clearing only the hand switch let the schedule turn it straight back on.
                        scheduled && com.zpic.launcher.data.activeMode(it.copy(manualMode = null, modeOff = null), java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY))?.id == m.id ->
                            it.copy(manualMode = null, modeOff = m.id, modeOffUntil = com.zpic.launcher.data.nextHour(m.endHour))
                        else -> it.copy(manualMode = null)
                    }
                }
            }
            Note("${m.name} options") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalButton({ chooser = "mode:${m.id}" }) { Text("Hide apps") }
                    FilledTonalButton({ up { it.copy(modes = it.modes.map { x -> if (x.id == m.id) x.copy(startHour = if (m.startHour >= 0) -1 else if (m.id == "sleep") 22 else 9, endHour = if (m.startHour >= 0) -1 else if (m.id == "sleep") 7 else 18) else x }) } }) { Text(if (m.startHour >= 0) "No schedule" else "Add schedule") }
                }
            }
            if (m.startHour >= 0) {
                Range("${m.name} starts", m.startHour.toFloat(), 0f..23f, 22, { "${it.roundToInt()}:00" }) { v -> up { it.copy(modes = it.modes.map { x -> if (x.id == m.id) x.copy(startHour = v.roundToInt()) else x }) } }
                Range("${m.name} ends", m.endHour.toFloat(), 0f..23f, 22, { "${it.roundToInt()}:00" }) { v -> up { it.copy(modes = it.modes.map { x -> if (x.id == m.id) x.copy(endHour = v.roundToInt()) else x }) } }
            }
        }
    }
    Group("Hidden apps") {
        Note("Gone from the list and search", "They stay installed.") {
            FilledTonalButton({ chooser = "hide" }) { Text("Choose apps (${s.hidden.size})") }
        }
    }
    chooser?.let { mode ->
        val initial = when { mode == "pause" -> s.distracting; mode.startsWith("mode:") -> s.modes.firstOrNull { it.id == mode.drop(5) }?.hidden.orEmpty(); else -> s.hidden }
        val title = when { mode == "pause" -> "Pause before opening"; mode.startsWith("mode:") -> "Hide during this mode"; else -> "Hidden apps" }
        AppPickDialog(title, apps, s, initial, { chooser = null }) { set ->
            up { when { mode == "pause" -> it.copy(distracting = set); mode.startsWith("mode:") -> it.copy(modes = it.modes.map { x -> if (x.id == mode.drop(5)) x.copy(hidden = set) else x }); else -> setHidden(it, set) } }
            chooser = null
        }
    }
}

@Composable
private fun AppPickDialog(title: String, apps: List<AppEntry>, s: Settings, initial: Set<String>, onDismiss: () -> Unit, onDone: (Set<String>) -> Unit) {
    AppMultiPickerSheet(title, apps, s, initial, onDismiss, done = { if (it == 0) "Done (none)" else "Done ($it)" }) { onDone(it.toSet()) }
}

/**
 * The dynamic island: a black shape that grows out of the camera to show what's playing, a new notification, charging
 * or the sound mode, over every app. It's drawn by Zpic's accessibility service, so it needs that on.
 */
/** The shelf's shape: the icons' own, or one picked here, each shown as a little shelf. */
@Composable
private fun ShelfShapeRow(s: Settings, up: Up) {
    val scheme = MaterialTheme.colorScheme
    val haptics = LocalHaptics.current
    RowSurface(key = "Shelf shape") {
        Column {
            TwoLine("Shelf shape", s.shelfShape?.let { "${it.title}, chosen here" } ?: "Follows your icon shape: ${s.iconShape.title}")
            Row(Modifier.padding(top = 12.dp).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                (listOf<IconShape?>(null) + IconShape.entries).forEach { shape ->
                    val on = shape == s.shelfShape
                    val drawn = shape ?: s.iconShape
                    val fill = if (on) scheme.primary else scheme.onSurfaceVariant.copy(alpha = .45f)
                    Column(
                        Modifier.clip(RoundedCornerShape(16.dp)).background(if (on) scheme.secondaryContainer else Color.Transparent)
                            .selectable(on, role = androidx.compose.ui.semantics.Role.RadioButton) { haptics?.tick(); up { it.copy(shelfShape = shape) } }
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        androidx.compose.foundation.Canvas(Modifier.size(width = 60.dp, height = 24.dp)) {
                            drawOutline(com.zpic.launcher.ui.ShelfShape(drawn, 3, true).createOutline(size, layoutDirection, this), fill)
                        }
                        Text(if (shape == null) "Icons" else shape.title, Modifier.padding(top = 6.dp), style = MaterialTheme.typography.labelMedium, color = if (on) scheme.onSecondaryContainer else scheme.onSurfaceVariant, maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
private fun IslandPage(s: Settings, up: Up) {
    @Suppress("UNUSED_VARIABLE") val resumed = LocalResumes.current
    val context = LocalContext.current
    val service = SystemActions.isLockServiceOn(context)
    Group("Dynamic island") {
        Toggle("Show the dynamic island", "Around your camera, in every app: what's playing, new notifications, charging and more. Tucked away when there's nothing to show", s.island) { v -> up { it.copy(island = v) } }
        if (Shown.Island(s)) Toggle("Follow Zpic's theme", "Takes your theme's colours, light or dark, like the rest of Zpic. Off, it's black with your phone's colours. Round the camera it always stays dark", s.islandTheme) { v -> up { it.copy(islandTheme = v) } }
        if (s.island && !service) Note("Needs one permission", "Turn on Zpic gestures and island in Accessibility: it draws the island over other apps. It notes which windows are showing, so the island can step aside for full-screen apps, and never reads what's in them.") {
            FilledTonalButton({ SystemActions.start(context, Intent(AndroidSettings.ACTION_ACCESSIBILITY_SETTINGS)) }) { Text("Open Accessibility") }
        }
        if (s.island && (s.islandMusic || s.islandAlerts) && !SystemActions.isDotsOn(context)) Note("Music and notifications need notification access") {
            FilledTonalButton({
                SystemActions.start(context, Intent(AndroidSettings.ACTION_NOTIFICATION_LISTENER_SETTINGS).putExtra("android.provider.extra.NOTIFICATION_LISTENER_COMPONENT_NAME", ComponentName(context, DotsService::class.java).flattenToString()))
            }) { Text("Allow notification access") }
        }
        if (s.island && service) Note("Try it", "Shows a sample on the island, as it would look now") {
            @OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
            androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                for ((kind, label) in listOf("note" to "Notification", "music" to "Music", "timer" to "Timer", "charge" to "Charging")) {
                    FilledTonalButton({ if (!com.zpic.launcher.system.LockService.islandDemo(kind)) SystemActions.toast(context, "Turn on Zpic gestures and island in Accessibility first") }) { Text(label) }
                }
            }
        }
    }
    if (Shown.Island(s)) Group("Size and place") {
        Range("Size", s.islandSize.coerceIn(.7f, 1.4f), .7f..1.4f, steps = 13, format = { v -> "${(v * 100).roundToInt()}%" }) { v -> up { it.copy(islandSize = (v * 20).roundToInt() / 20f) } }
        Range("Move left or right", s.islandNudgeX.coerceIn(-24, 24).toFloat(), -24f..24f, steps = 47, format = { v -> nudge(v.roundToInt(), "right", "left") }) { v -> up { it.copy(islandNudgeX = v.roundToInt()) } }
        Range("Move up or down", s.islandNudgeY.coerceIn(-16, 16).toFloat(), -16f..16f, steps = 31, format = { v -> nudge(v.roundToInt(), "down", "up") }) { v -> up { it.copy(islandNudgeY = v.roundToInt()) } }
        Range("Open card width", s.islandCardWidth.coerceIn(240, 480).toFloat(), 240f..480f, steps = 11, format = { v -> "${v.roundToInt()} dp" }) { v -> up { it.copy(islandCardWidth = (v / 20f).roundToInt() * 20) } }
    }
    if (Shown.Island(s)) Group("Behaviour") {
        Range("News stays for", s.islandAlertMs.coerceIn(1500, 10_000) / 1000f, 1.5f..10f, steps = 16, format = { v -> "%.1f s".format(v) }) { v -> up { it.copy(islandAlertMs = (v * 2).roundToInt() * 500) } }
        Range("Open card closes after", s.islandCloseMs.coerceIn(2000, 30_000) / 1000f, 2f..30f, steps = 27, format = { v -> "${v.roundToInt()} s" }) { v -> up { it.copy(islandCloseMs = v.roundToInt() * 1000) } }
        Toggle("Tap opens the app", "Tapping the island goes straight to the app playing or running, instead of opening its card first", s.islandTapOpensApp) { v -> up { it.copy(islandTapOpensApp = v) } }
        Toggle("Over full-screen apps", "Stays on screen over videos and games that hide the status bar, instead of stepping aside", s.islandFullScreen) { v -> up { it.copy(islandFullScreen = v) } }
        Toggle("Vibrate for news", "A light tap as something new shows", s.islandHaptic) { v -> up { it.copy(islandHaptic = v) } }
    }
    if (Shown.Island(s)) Group("What it shows") {
        Toggle("Live activity", "A call and its time, a timer or stopwatch counting, directions, a download's progress, live from the app. Tap to open it", s.islandLive) { v -> up { it.copy(islandLive = v) } }
        if (Shown.LiveActivity(s)) {
            Toggle("Calls", null, s.islandCalls) { v -> up { it.copy(islandCalls = v) } }
            Toggle("Timers and stopwatches", "The phone's clock app and Zpic's own timer widget", s.islandTimers) { v -> up { it.copy(islandTimers = v) } }
            Toggle("Directions", null, s.islandDirections) { v -> up { it.copy(islandDirections = v) } }
            Toggle("Downloads and progress", null, s.islandDownloads) { v -> up { it.copy(islandDownloads = v) } }
        }
        Toggle("Music", "The cover and how far through the track, around the camera. Tap to open the player, hold to open the app", s.islandMusic) { v -> up { it.copy(islandMusic = v) } }
        Toggle("New notifications", "Each new one for a moment, then it tucks away (silent ones don't). Tap to open it", s.islandAlerts) { v -> up { it.copy(islandAlerts = v) } }
        Toggle("Battery", "When you plug in, with how full it is, and when it's running low", s.islandCharging) { v -> up { it.copy(islandCharging = v) } }
        Toggle("Sound, devices and torch", "Silent, vibrate or sound on, do not disturb, headphones or a speaker connecting, and the torch while it's on (tap to turn it off)", s.islandSound) { v -> up { it.copy(islandSound = v) } }
    }
}

/** A nudge's reading: how many dp which way, or "Where the camera is". */
private fun nudge(v: Int, plus: String, minus: String) = when {
    v == 0 -> "Where the camera is"
    v > 0 -> "$v dp $plus"
    else -> "${-v} dp $minus"
}

@Composable
private fun NotificationsPage(s: Settings, up: Up) {
    // Re-checked on return from Android's settings, where you may have just allowed what a note asks for.
    @Suppress("UNUSED_VARIABLE") val resumed = LocalResumes.current
    val context = LocalContext.current
    val app = context.applicationContext as ZpicApp
    val apps by app.apps.apps.collectAsState()
    var chooser by remember { mutableStateOf<String?>(null) }
    Group("Notification shelf") {
        val shelf = Shown.Shelf(s)
        Toggle("Show on home screen", "Apps with notifications waiting sit in a small shelf you can move and resize", shelf) { v ->
            app.home.setShelf(v)
        }
        if (shelf) Choice("Look", com.zpic.launcher.data.ShelfLook.entries, s.shelfLook, { it.title },
            hint = if (s.shelfLook == com.zpic.launcher.data.ShelfLook.Deck) "Each notification is a card: flick the stack to go through it, tap it to fan the deck out" else null,
            onPick = { v -> up { it.copy(shelfLook = v) } })
        if (shelf) Choice("Order", listOf(true, false), s.shelfNewestFirst, { if (it) "Newest first" else "Oldest first" }, onPick = { v -> up { it.copy(shelfNewestFirst = v) } })
        if (shelf && s.shelfLook == com.zpic.launcher.data.ShelfLook.Pill) {
            Choice("Tapping an app", ShelfTap.entries, s.shelfTap, { when (it) { ShelfTap.Peek -> "Notifications"; ShelfTap.Open -> "Open app" } }, onPick = { v -> up { it.copy(shelfTap = v) } })
            Choice("Layout", com.zpic.launcher.data.ShelfLayout.entries, s.shelfLayout, { it.title }, hint = "Size the shelf to as little as half a row on home", onPick = { v -> up { it.copy(shelfLayout = v) } })
            Toggle("Join the screen edge", "Placed against the left or right side, the shelf reaches the edge of the screen and flows into it", s.shelfJoinEdge) { v -> up { it.copy(shelfJoinEdge = v) } }
            ShelfShapeRow(s, up)
            Choice("Alignment", HomeAlign.entries, s.shelfAlign, {
                when (it) { HomeAlign.Start -> "Start"; HomeAlign.Center -> "Middle"; HomeAlign.End -> "End" }
            }, hint = "Top to bottom on a tall shelf, left to right on a wide one", onPick = { v -> up { it.copy(shelfAlign = v) } })
        }
        if (shelf) Note("Leave some apps out", "${s.shelfExcluded.size} hidden from the shelf") {
            FilledTonalButton({ chooser = "shelf" }) { Text("Choose apps") }
        }
        if (shelf && !SystemActions.isDotsOn(context)) Note("Needs notification access") {
            FilledTonalButton({
                SystemActions.start(context, Intent(AndroidSettings.ACTION_NOTIFICATION_LISTENER_SETTINGS).putExtra("android.provider.extra.NOTIFICATION_LISTENER_COMPONENT_NAME", ComponentName(context, DotsService::class.java).flattenToString()))
            }) { Text("Allow notification access") }
        }
    }
    Group("Dots") {
        Toggle("Notification dots", "A small dot on apps with something waiting", s.dots) { v -> up { it.copy(dots = v) } }
        if (s.dots && !SystemActions.isDotsOn(context)) Note("Needs notification access") {
            FilledTonalButton({
                SystemActions.start(context, Intent(AndroidSettings.ACTION_NOTIFICATION_LISTENER_SETTINGS).putExtra("android.provider.extra.NOTIFICATION_LISTENER_COMPONENT_NAME", ComponentName(context, DotsService::class.java).flattenToString()))
            }) { Text("Allow notification access") }
        }
    }
    if (chooser == "shelf") AppPickDialog("Leave out of the shelf", apps, s, s.shelfExcluded, { chooser = null }) { set ->
        up { it.copy(shelfExcluded = set) }
        chooser = null
    }
}

/** "3 minutes ago": when the last check for updates ran. */
private fun ago(at: Long, now: Long = System.currentTimeMillis()): String {
    val minutes = ((now - at).coerceAtLeast(0) / 60_000).toInt()
    return when {
        minutes < 1 -> "just now"
        minutes < 60 -> "$minutes minute${if (minutes == 1) "" else "s"} ago"
        minutes < 24 * 60 -> (minutes / 60).let { "$it hour${if (it == 1) "" else "s"} ago" }
        else -> (minutes / (24 * 60)).let { "$it day${if (it == 1) "" else "s"} ago" }
    }
}

@Composable
private fun UpdatesPage(s: Settings, up: Up) {
    val context = LocalContext.current
    val app = context.applicationContext as ZpicApp
    val updater = app.updater
    val state by updater.state.collectAsState()
    val colors = MaterialTheme.colorScheme
    val haptics = LocalHaptics.current
    // Android's "Update Zpic?" screen opens from here, on screen, where Android allows it to.
    LaunchedEffect(state) {
        val confirm = (state as? UpdateState.Installing)?.confirm ?: return@LaunchedEffect
        updater.confirmShown()
        if (!SystemActions.start(context, confirm)) SystemActions.toast(context, "Couldn't open Android's installer")
    }
    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) {
            val ok = runCatching { context.contentResolver.openOutputStream(uri, "wt")!!.use { it.write(app.settings.export().toByteArray()) } }.isSuccess
            SystemActions.toast(context, if (ok) "Setup saved" else "Couldn't save")
        }
    }
    fun open(url: String) = SystemActions.start(context, Intent(Intent.ACTION_VIEW, url.toUri()))
    val current = updater.installed

    Group {
        val (hint, busy) = when (val st = state) {
            UpdateState.Idle -> "Not checked yet" to null
            UpdateState.Checking -> "Checking GitHub for a new version" to -1f
            is UpdateState.UpToDate -> "You have the latest version. Checked ${ago(st.at)}." to null
            is UpdateState.Available -> "A new version is ready below." to null
            is UpdateState.Downloading -> "Downloading ${st.update.version}: ${(st.progress * 100).roundToInt()}%" to st.progress
            is UpdateState.NeedsPermission -> "Downloaded ${st.update.version}. One more step." to null
            is UpdateState.Installing -> "Installing ${st.update.version}. Android will ask you to confirm." to -1f
            is UpdateState.SignedDifferently -> "${st.update.version} needs a fresh install." to null
            is UpdateState.Failed -> st.message to null
        }
        Note("Version $current", hint, key = "Version") {
            if (busy != null) {
                if (busy < 0) LinearProgressIndicator(Modifier.fillMaxWidth())
                else LinearProgressIndicator({ busy }, Modifier.fillMaxWidth())
            }
            when (val st = state) {
                UpdateState.Idle, is UpdateState.UpToDate -> FilledTonalButton({ haptics?.tick(); updater.check() }) { Text(if (st is UpdateState.Idle) "Check for updates" else "Check again") }
                is UpdateState.Downloading -> TextButton({ updater.cancel() }) { Text("Cancel") }
                is UpdateState.Failed -> FilledTonalButton({ haptics?.tick(); st.update?.let(updater::install) ?: updater.check() }) { Text("Try again") }
                // Android's screen may have been left without an answer: it can be brought back, or the update put off.
                is UpdateState.Installing -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalButton({ haptics?.tick(); updater.reopenConfirm() }) { Text("Confirm update") }
                    TextButton({ haptics?.tick(); updater.giveUp() }) { Text("Not now") }
                }
                else -> {}
            }
        }
        val shown = when (val st = state) {
            is UpdateState.Available -> st.update
            is UpdateState.Downloading -> st.update
            is UpdateState.NeedsPermission -> st.update
            is UpdateState.Installing -> st.update
            is UpdateState.SignedDifferently -> st.update
            is UpdateState.Failed -> st.update
            else -> null
        }
        if (shown != null) {
            RowSurface(key = "New version") {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Zpic ${shown.version}", style = MaterialTheme.typography.titleLarge, color = colors.onSurface)
                            Text(
                                listOfNotNull(if (shown.beta) null else "Stable", if (shown.size > 0) "%.1f MB download".format(shown.size / 1_048_576f) else null).joinToString(" · "),
                                style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant,
                            )
                        }
                        if (shown.beta) Text(
                            "Beta", Modifier.clip(CircleShape).background(colors.tertiaryContainer).padding(horizontal = 10.dp, vertical = 4.dp),
                            style = MaterialTheme.typography.labelMedium, color = colors.onTertiaryContainer,
                        )
                    }
                    ReleaseNotes(shown.notes)
                    when (val st = state) {
                        is UpdateState.Available -> {
                            st.note?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant) }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                Button({ haptics?.tick(); updater.install(st.update) }) { Text("Update now") }
                                TextButton({ open(st.update.page) }) { Text("Release page") }
                            }
                        }
                        is UpdateState.NeedsPermission -> {
                            Text(
                                "Allow Zpic to install apps. Android asks this once; Zpic uses it only to install its own updates, and you confirm each one.",
                                style = MaterialTheme.typography.bodyMedium, color = colors.onSurface,
                            )
                            Button({
                                SystemActions.start(context, Intent(android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, "package:${context.packageName}".toUri()))
                            }) { Text("Allow") }
                        }
                        is UpdateState.SignedDifferently -> {
                            Text(
                                "Android only installs an update signed with the same key as the app it replaces, and this version's key is different. " +
                                    "To move to it: save your setup, uninstall Zpic, install ${st.update.version} from the release page, then restore your setup. " +
                                    "Widgets need adding again.",
                                style = MaterialTheme.typography.bodyMedium, color = colors.onSurface,
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilledTonalButton({ save.launch("zpic-setup.json") }) { Text("Save setup") }
                                FilledTonalButton({ open(st.update.page) }) { Text("Release page") }
                            }
                        }
                        else -> {}
                    }
                }
            }
        }
    }
    Group("Options") {
        Toggle("Check automatically", "Once a day, Zpic asks GitHub whether there's a new version.", s.autoUpdateCheck) { v -> up { it.copy(autoUpdateCheck = v) } }
        Toggle("Beta versions", "New features sooner. They're less tested, so expect the odd rough edge.", updater.betas(s)) { v ->
            up { it.copy(betaUpdates = v) }
            // What's on offer changes with it.
            updater.check()
        }
    }
    Group("Privacy") {
        Note(
            "Straight from Zpic's GitHub",
            "Zpic goes online only for this: to read the list of releases at github.com/${Updates.REPO} and, when you choose, to download one. " +
                "Nothing about you or your phone is sent. Each download is checked against the file GitHub published before Android installs it.",
        ) {
            androidx.compose.material3.OutlinedButton({ open(Updates.RELEASES_PAGE) }) { Text("All releases") }
        }
    }
}

/** Bug reports and feature requests: a ready-made GitHub issue, opened in the browser. Free, and Zpic sends nothing. */
@Composable
private fun FeedbackPage() {
    val context = LocalContext.current
    val haptics = LocalHaptics.current
    val device = remember {
        val version = runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull() ?: "?"
        Feedback.Device(version, android.os.Build.VERSION.RELEASE, android.os.Build.VERSION.SDK_INT, android.os.Build.MANUFACTURER.replaceFirstChar { it.uppercase() }, android.os.Build.MODEL)
    }
    fun go(url: String) { haptics?.tick(); SystemActions.start(context, Intent(Intent.ACTION_VIEW, url.toUri())) }
    Group("Tell us") {
        Note("Report a bug", "Something doesn't work or looks wrong. Opens a report on Zpic's GitHub with your Zpic version and phone model already filled in.") {
            Button({ go(Feedback.url(Feedback.Kind.Bug, device)) }) { Text("Report a bug") }
        }
        Note("Request a feature", "An idea that would make Zpic better for you.") {
            FilledTonalButton({ go(Feedback.url(Feedback.Kind.Feature, device)) }) { Text("Request a feature") }
        }
        Note("See what others asked for", "A thumbs-up on a bug or an idea you care about helps the most wanted get done first.") {
            androidx.compose.material3.OutlinedButton({ go(Feedback.ISSUES_PAGE) }) { Text("Open bugs and ideas") }
        }
    }
    Group("Free, and private") {
        Note(
            "Zpic sends nothing",
            "Posting needs a free GitHub account. You see every word before you post it; Zpic fills in only its version and your phone model: ${device.summary}.",
        ) {
            androidx.compose.material3.FilledTonalButton({
                haptics?.tick()
                context.getSystemService(android.content.ClipboardManager::class.java)?.setPrimaryClip(android.content.ClipData.newPlainText("Zpic details", device.text))
                // Android 13 and later say so themselves.
                if (android.os.Build.VERSION.SDK_INT < 33) SystemActions.toast(context, "Copied")
            }) { Text("Copy these details") }
        }
    }
}

/** A release's notes, shortened until asked for in full. Markdown marks are dropped; the words are kept. */
@Composable
private fun ReleaseNotes(markdown: String) {
    val lines = remember(markdown) {
        markdown.lines().map { it.trim() }.filter { it.isNotEmpty() }.map { line ->
            line.replace(Regex("""\*\*|__|`"""), "").replace(Regex("""^#+\s*"""), "").replace(Regex("""^[-*]\s+"""), "• ")
        }
    }
    if (lines.isEmpty()) return
    var all by remember(markdown) { mutableStateOf(false) }
    val shown = if (all) lines else lines.take(6)
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        shown.forEach { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface) }
        if (lines.size > shown.size || all && lines.size > 6) {
            androidx.compose.material3.OutlinedButton({ all = !all }) { Text(if (all) "Show less" else "Show all ${lines.size} lines") }
        }
    }
}

@Composable
private fun BackupPage() {
    val context = LocalContext.current
    val app = context.applicationContext as ZpicApp
    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) {
            val ok = runCatching { context.contentResolver.openOutputStream(uri, "wt")!!.use { it.write(app.settings.export().toByteArray()) } }.isSuccess
            SystemActions.toast(context, if (ok) "Setup saved" else "Couldn't save")
        }
    }
    var restoring by remember { mutableStateOf(false) }
    val load = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val before = app.home.widgetIds()
            val ok = runCatching { app.settings.import(context.contentResolver.openInputStream(uri)!!.bufferedReader().use { it.readText() }) }.getOrDefault(false)
            // Widgets the restored layout no longer shows give their bindings back.
            if (ok) app.home.releaseGone(before)
            SystemActions.toast(context, if (ok) "Setup restored" else "That file isn't a Zpic setup")
        }
    }
    Group("Share your layout") {
        Note("Send your look to someone", "Includes your arrangement and style. Leaves out your apps, hidden list and anything personal.") {
            FilledTonalButton({
                val dir = java.io.File(context.cacheDir, "wallpapers").apply { mkdirs() }
                val file = java.io.File(dir, "zpic-layout.json").apply { writeText(app.settings.exportLayout()) }
                val uri = androidx.core.content.FileProvider.getUriForFile(context, "${context.packageName}.files", file)
                SystemActions.start(context, Intent.createChooser(Intent(Intent.ACTION_SEND).setType("application/json").putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION), "Share layout"))
            }) { Text("Share layout") }
        }
    }
    Group("Your setup, in one file") {
        Note("Includes all customization, pinned and hidden apps", "Widgets need adding again.") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton({ save.launch("zpic-setup.json") }) { Text("Save setup") }
                FilledTonalButton({ restoring = true }) { Text("Restore") }
            }
            // Asked first: a restore replaces the whole setup at once, with no way back.
            if (restoring) androidx.compose.material3.AlertDialog(
                onDismissRequest = { restoring = false },
                title = { Text("Replace your setup?") },
                text = { Text("Everything you've set up now is replaced by the file you pick. Save your setup first if you might want it back.") },
                confirmButton = { TextButton({ restoring = false; load.launch(arrayOf("application/json", "*/*")) }) { Text("Choose file") } },
                dismissButton = { TextButton({ restoring = false }) { Text("Cancel") } },
            )
        }
    }
}
