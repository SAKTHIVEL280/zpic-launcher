package com.zpic.launcher.ui

import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics

import androidx.compose.foundation.rememberScrollState

import androidx.compose.foundation.horizontalScroll

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.draggable

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onPlaced
import android.content.ClipData
import android.content.ClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zpic.launcher.data.AppEntry
import com.zpic.launcher.data.AppVisibility
import com.zpic.launcher.data.Surface
import com.zpic.launcher.data.shownOn
import com.zpic.launcher.ZpicApp
import com.zpic.launcher.data.DrawerFolder
import com.zpic.launcher.data.DrawerMode
import com.zpic.launcher.data.HomeCell
import com.zpic.launcher.data.HomeKind
import com.zpic.launcher.data.RailSide
import com.zpic.launcher.data.SearchPosition
import com.zpic.launcher.data.Settings
import com.zpic.launcher.data.evalMath
import com.zpic.launcher.data.formatNumber
import com.zpic.launcher.data.label
import com.zpic.launcher.data.appChoices
import com.zpic.launcher.data.matching
import com.zpic.launcher.system.SystemActions
import com.zpic.launcher.data.sectionOf
import com.zpic.launcher.icons.IconColors
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.unit.toSize
import android.graphics.Rect as AndroidRect

private data class AppRow(val app: AppEntry, val label: String, val letter: Char, val firstOfLetter: Boolean)

/** Slot 0 of both lists holds the suggestions and search header, so app rows start at slot 1. */
private const val FIRST_ROW = 1

typealias Launch = (AppEntry, AndroidRect?) -> Unit

/** The app pages that are a moving field of apps rather than a list (see AppFields.kt). */
internal val FIELD_MODES = setOf(DrawerMode.Orbit, DrawerMode.Cloud, DrawerMode.Globe, DrawerMode.Current)

@Composable
fun AppDrawer(
    apps: List<AppEntry>,
    settings: Settings,
    visibility: AppVisibility,
    dots: Set<String>,
    controller: DrawerController,
    haptics: Haptics,
    onLaunch: Launch,
    onMenu: (AppEntry) -> Unit,
    onSearchWeb: (String) -> Unit,
    onSettings: () -> Unit,
    focusSearch: Boolean,
    onSearchFocused: () -> Unit,
    /** False when the sheet around it paints the background (so the sheet can fade in before its contents). */
    backdrop: Boolean = true,
    /** Opened part way up the screen, under home (see PagesHeight); [tall] once its handle has raised it all the way. */
    compact: Boolean = false,
    tall: Boolean = false,
    /** The handle was pulled: up (1) to raise the pages, down (-1) to lower or close them, or tapped (0). */
    onHandle: (Int) -> Unit = {},
) = DrawerColours(settings) {
    val colors = MaterialTheme.colorScheme
    // Glyph icons here sit on the drawer surface, not the wallpaper, so they take its ink.
    val iconColors = rememberIconColors(colors.onSurface, settings)
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf("") }
    var touched by remember { mutableStateOf<Char?>(null) }
    val isSearching = query.isNotBlank()
    var openFolder by remember { mutableStateOf<DrawerFolder?>(null) }

    // Listed and searched as every app list is (appChoices), so the pickers find what the app pages find.
    val visible = remember(apps, visibility, settings.renamed, isSearching) {
        appChoices(apps, settings, visibility, if (isSearching) Surface.Search else Surface.AppList)
    }
    val results = remember(visible, query, settings.launchCounts) { matching(visible, query, settings.launchCounts) }
    val rows = remember(visible, results, isSearching) {
        val source = if (isSearching) results else visible
        buildList {
            var last: Char? = null
            for ((a, l) in source) {
                val c = sectionOf(l)
                val first = c != last && !isSearching
                add(AppRow(a, l, c, first))
                last = c
            }
        }
    }
    val letters = remember(rows) { rows.filter { it.firstOfLetter }.map { it.letter } }
    val firstIndex = remember(rows) {
        buildMap { rows.forEachIndexed { i, r -> if (r.firstOfLetter) put(r.letter, i + FIRST_ROW) } }
    }
    val recent = rememberRecents(apps, settings, visibility)
    val pages = settings.drawerMode
    val listLike = pages == DrawerMode.Text
    val listState = rememberLazyListState()
    val gridState = rememberLazyGridState()
    val currentLetter by remember(rows, settings.drawerMode) {
        derivedStateOf {
            // The row at a line that runs from the top of the list down to its bottom as it's scrolled to the end:
            // read at the top only, the last few letters could never be reached, as the list stops before they do.
            val grid = settings.drawerMode != DrawerMode.Text
            val probe = if (grid) probeLine(gridState.layoutInfo.viewportEndOffset - gridState.layoutInfo.afterContentPadding, scrolledShare(gridState))
                else probeLine(listState.layoutInfo.viewportEndOffset - listState.layoutInfo.afterContentPadding, scrolledShare(listState))
            val at = if (grid) gridState.layoutInfo.visibleItemsInfo.lastOrNull { it.offset.y <= probe }?.index ?: gridState.firstVisibleItemIndex
                else listState.layoutInfo.visibleItemsInfo.lastOrNull { it.offset <= probe }?.index ?: listState.firstVisibleItemIndex
            rows.getOrNull((at - FIRST_ROW).coerceAtLeast(0))?.letter
        }
    }

    val keyboard = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val focus = remember { FocusRequester() }
    // Settled states, not the target: a finger dragging the sheet past halfway mustn't pop the keyboard up, and
    // pulling an open drawer partway down and back mustn't wipe the search or jump the list to the top.
    val fullyOpen by remember { derivedStateOf { controller.value >= .999f } }
    val fullyClosed by remember { derivedStateOf { controller.value <= .001f && !controller.isOpen } }
    LaunchedEffect(fullyOpen) { if (fullyOpen && settings.autoKeyboard) runCatching { focus.requestFocus() } }
    var closes by remember { androidx.compose.runtime.mutableIntStateOf(0) }
    LaunchedEffect(fullyClosed) {
        if (fullyClosed) {
            closes++
            query = ""
            openFolder = null; touched = null
            focusManager.clearFocus()
            keyboard?.hide()
            listState.scrollToItem(0); gridState.scrollToItem(0)
        }
    }
    // One-shot: the drawer is rebuilt on every open, so a request left standing would replay each time.
    LaunchedEffect(focusSearch) {
        if (focusSearch) {
            onSearchFocused()
            runCatching { focus.requestFocus(); keyboard?.show() }
        }
    }
    LaunchedEffect(query) { listState.scrollToItem(0); gridState.scrollToItem(0) }
    // Keyed on which app is the only match, not on the list: launching updates the launch counts, which
    // rebuilds the list, and keying on that relaunched the same app over and over until the drawer closed.
    val onlyMatch = if (isSearching && results.size == 1) results[0].app.key else null
    LaunchedEffect(onlyMatch) {
        if (onlyMatch != null && settings.autoLaunch) results.firstOrNull { it.app.key == onlyMatch }?.let { onLaunch(it.app, null) }
    }

    val nested = remember(controller) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.UserInput && available.y < 0 && controller.value < 1f) {
                    controller.drag(-available.y)
                    return available
                }
                return Offset.Zero
            }
            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                // Not while a group is being arranged: a flick past the top closed the pages and lost the new order.
                if (source == NestedScrollSource.UserInput && available.y > 0 && !arrangingGroup) {
                    controller.drag(-available.y)
                    return available
                }
                return Offset.Zero
            }
            override suspend fun onPreFling(available: Velocity): Velocity {
                if (controller.value < 1f && !arrangingGroup) {
                    controller.settle(-available.y)
                    return available
                }
                return Velocity.Zero
            }
        }
    }

    val onTouchLetter = { c: Char? ->
        touched = c
        if (c != null) {
            haptics.tick()
            firstIndex[c]?.let { i ->
                scope.launch {
                    if (settings.drawerMode != DrawerMode.Text) gridState.scrollToItem(i) else listState.scrollToItem(i)
                }
            }
        }
        Unit
    }
    // The status bar, or the camera cutout when the bar is hidden: with it hidden the bar's inset is nothing, and the
    // search bar and first row went under the punch-hole.
    // Compact, the sheet's top is nowhere near the status bar, so it keeps no room for it.
    val underBar = !compact || tall
    val statusPad = if (underBar) WindowInsets.statusBars.union(WindowInsets.displayCutout.only(androidx.compose.foundation.layout.WindowInsetsSides.Top)).asPaddingValues() else PaddingValues(0.dp)
    val railOn = settings.rail != RailSide.Off && !isSearching && (pages == DrawerMode.Text || pages == DrawerMode.Icons)
    val railEnd = settings.rail != RailSide.Start
    val searchTop = settings.searchPosition == SearchPosition.Top
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    // The bar takes the status bar inset when it sits on top, so the list only needs a little air there.
    val listTop = if (searchTop) 8.dp else statusPad.calculateTopPadding() + 16.dp
    // With the search bar below the list, the list ends just above it: the old 96dp left the last row floating in an
    // empty band, under a fade, at the end of the list.
    val contentPad = PaddingValues(
        top = listTop,
        bottom = if (searchTop) navBottom + 24.dp else 16.dp,
        start = if (railOn && !railEnd) 44.dp else 8.dp,
        end = if (railOn && railEnd) 44.dp else 8.dp,
    )
    // The list fades out under the search bar and the status bar. On a sheet that's (nearly) solid, the sheet's own
    // colour is laid over the two edges: masking the list instead drew the whole list into a buffer of its own and
    // masked it on every frame of a scroll, two extra full-screen passes. Only a see-through sheet (the Blur style, or
    // a low opacity), where a coloured edge would show, still masks.
    val sheetAlpha = settings.drawerOpacity * if (settings.surfaceStyle == com.zpic.launcher.data.SurfaceStyle.Blur) .86f else 1f
    // Each edge fades only while there's more of the list past it: at rest at the top, nothing covers the first row,
    // and at the end nothing covers the last. Before, both bands always showed, a dark bar over the first and last
    // rows (on a dark sheet) that had nothing behind it to hint at.
    val groupState = rememberLazyListState()
    val scroller: androidx.compose.foundation.gestures.ScrollableState = when {
        !isSearching && pages == DrawerMode.Groups -> groupState
        listLike -> listState
        else -> gridState
    }
    val moreAbove by remember(scroller) { derivedStateOf { scroller.canScrollBackward } }
    val moreBelow by remember(scroller) { derivedStateOf { scroller.canScrollForward } }
    val edgeMotion = LocalMotion.current.effects<Float>()
    val topFade by animateFloatAsState(if (moreAbove) 1f else 0f, edgeMotion, label = "topFade")
    val bottomFade by animateFloatAsState(if (moreBelow) 1f else 0f, edgeMotion, label = "bottomFade")
    // A shorter band on the compact sheet, where 48dp was a large share of the list.
    val edgeDp = if (compact && !tall) 32.dp else 48.dp
    val fade = if (sheetAlpha >= .9f) {
        val sheet = colors.surface.copy(alpha = sheetAlpha)
        Modifier.drawWithContent {
            drawContent()
            val edge = edgeDp.toPx()
            val top = if (searchTop) 0f else statusPad.calculateTopPadding().toPx()
            if (top > 0f) drawRect(sheet, size = androidx.compose.ui.geometry.Size(size.width, top))
            if (topFade > 0f) drawRect(Brush.verticalGradient(0f to sheet, 1f to sheet.copy(alpha = 0f), startY = top, endY = top + edge), androidx.compose.ui.geometry.Offset(0f, top), androidx.compose.ui.geometry.Size(size.width, edge), alpha = topFade)
            if (bottomFade > 0f) drawRect(Brush.verticalGradient(0f to sheet.copy(alpha = 0f), 1f to sheet, startY = size.height - edge, endY = size.height), androidx.compose.ui.geometry.Offset(0f, size.height - edge), androidx.compose.ui.geometry.Size(size.width, edge), alpha = bottomFade)
        }
    } else Modifier
        .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
        .drawWithContent {
            drawContent()
            val edge = edgeDp.toPx()
            val top = if (searchTop) 0f else statusPad.calculateTopPadding().toPx()
            // Masks: transparent hides, so a faded-out edge masks with black all the way (shows everything).
            val hideTop = Color.Black.copy(alpha = 1f - topFade)
            val hideBottom = Color.Black.copy(alpha = 1f - bottomFade)
            if (top > 0f) drawRect(hideTop, size = androidx.compose.ui.geometry.Size(size.width, top), blendMode = BlendMode.DstIn)
            drawRect(Brush.verticalGradient(0f to hideTop, 1f to Color.Black, startY = top, endY = top + edge), androidx.compose.ui.geometry.Offset(0f, top), androidx.compose.ui.geometry.Size(size.width, edge), blendMode = BlendMode.DstIn)
            drawRect(Brush.verticalGradient(0f to Color.Black, 1f to hideBottom, startY = size.height - edge, endY = size.height), androidx.compose.ui.geometry.Offset(0f, size.height - edge), androidx.compose.ui.geometry.Size(size.width, edge), blendMode = BlendMode.DstIn)
        }

    // The sheet owns every touch on it: taps in its gaps used to reach the faded home screen and dock below.
    // It also moves with a drag up or down on anything that doesn't scroll (the search bar, the gaps, sideways pages),
    // measured on the same axis as the list, so a scroll in the list always stays the list's.
    Box(
        Modifier.fillMaxSize().then(if (backdrop) Modifier.background((settings.drawerColor?.let { Color(it) } ?: colors.surface).copy(alpha = settings.drawerOpacity)) else Modifier)
            .draggable(
                androidx.compose.foundation.gestures.rememberDraggableState { d -> controller.drag(-d) }, androidx.compose.foundation.gestures.Orientation.Vertical,
                enabled = !arrangingGroup, onDragStopped = { v -> controller.settle(-v) },
            )
            .pointerInput(Unit) { detectTapGestures { } },
    ) {
        val searchBar: @Composable () -> Unit = {
            // While a smart group is being arranged, everything but that group dims, the search bar included.
            val dim by animateFloatAsState(if (arrangingGroup) .28f else 1f, LocalMotion.current.effects(), label = "searchDim")
            Box(Modifier.graphicsLayer { alpha = dim }.then(if (arrangingGroup) Modifier.pointerInput(Unit) { detectTapGestures { } } else Modifier)) {
            SearchBar(
                query, { query = it }, focus, searchTop, underBar,
                onSubmit = { results.firstOrNull()?.let { onLaunch(it.app, null) } ?: if (query.isNotBlank()) onSearchWeb(query) else Unit },
                onSettings = onSettings,
            )
            if (arrangingGroup) Box(Modifier.matchParentSize().pointerInput(Unit) { detectTapGestures { } })
            }
        }
        Column(Modifier.fillMaxSize().imePadding()) {
            if (compact) PagesHandle(tall, onHandle)
            if (searchTop) searchBar()
            // Custom pages never scroll, so the edge fade only dimmed their first row and their page dots.
            Box(Modifier.weight(1f).fillMaxWidth().nestedScroll(nested).then(if (!isSearching && (pages == DrawerMode.Custom || pages in FIELD_MODES)) Modifier else fade)) {
                val progress = { controller.value }
                // One list slot holds all of these, so they must stack or they'd draw over each other.
                val header: @Composable () -> Unit = { Column(Modifier.fillMaxWidth()) {
                    if (settings.suggestions && !isSearching) RecentsRow(recent, settings, iconColors, onLaunch, onMenu, slim = compact && !tall)
                    if (isSearching) evalMath(query)?.let { MathRow(formatNumber(it)) }
                    if (isSearching) SearchExtras(query, settings)
                    if (!isSearching && settings.drawerFolders.isNotEmpty()) FolderRow(settings, remember(apps, visibility) { apps.shownOn(visibility, Surface.AppPages) { it.key }.mapTo(HashSet()) { it.key } }) { openFolder = it }
                    if (isSearching && results.isEmpty()) NoResults(query, onSearchWeb)
                    else if (isSearching) WebRow(query, onSearchWeb)
                                } }
                when {
                    !isSearching && pages == DrawerMode.Custom -> CustomPages(apps.shownOn(visibility, Surface.AppPages) { it.key }, settings, dots, iconColors, controller, if (searchTop) 0.dp else statusPad.calculateTopPadding(), onLaunch, onMenu, bottom = if (searchTop) navBottom else 0.dp)
                    !isSearching && pages == DrawerMode.Groups -> GroupsPage(apps.shownOn(visibility, Surface.AppPages) { it.key }, settings, dots, iconColors, contentPad, header, onLaunch, onMenu, closes = closes, state = groupState)
                    !isSearching && pages in FIELD_MODES -> Column(Modifier.fillMaxSize().padding(top = if (searchTop) 0.dp else statusPad.calculateTopPadding())) {
                        // Recent apps first, as on the lists: the field is for finding, the row for what you just used.
                        if (settings.suggestions) RecentsRow(recent, settings, iconColors, onLaunch, onMenu, slim = true)
                        Box(Modifier.weight(1f).fillMaxWidth()) { AppField(pages, rows.map { it.app }, settings, dots, iconColors, onLaunch, onMenu, onPull = { controller.drag(-it) }, onPullEnd = { controller.settle(-it) }) }
                    }
                    listLike -> TextList(rows, listState, settings, dots, touched, contentPad, progress, onLaunch, onMenu, header, searching = isSearching)
                    else -> IconGrid(rows, gridState, settings, dots, touched, iconColors, contentPad, onLaunch, onMenu, header)
                }
                if (railOn) AlphabetRail(
                    letters, currentLetter, railEnd, onTouchLetter,
                    Modifier.align(if (railEnd) Alignment.CenterEnd else Alignment.CenterStart),
                )
            }
            if (!searchTop) searchBar()
        }
        // Last, so it draws above the list.
        openFolder?.let { f ->
            val repo = (LocalContext.current.applicationContext as ZpicApp).settings
            val live = settings.drawerFolders.firstOrNull { it.id == f.id }
            if (live == null) openFolder = null
            else FolderPopup(
                // Hidden apps and those of a focus mode that's on stay out of drawer folders too.
                HomeCell(live.id, HomeKind.Folder, col = 0, row = 0, apps = live.apps, title = live.title), apps.shownOn(visibility, Surface.AppPages) { it.key }, settings, iconColors, false, onLaunch,
                onRemove = { key -> repo.update { s -> s.copy(drawerFolders = s.drawerFolders.mapNotNull { d -> if (d.id != live.id) d else d.copy(apps = d.apps - key).takeIf { it.apps.isNotEmpty() } }) } },
                onRename = { t -> repo.update { s -> s.copy(drawerFolders = s.drawerFolders.map { if (it.id == live.id) it.copy(title = t) else it }) } },
                onClose = { openFolder = null },
            )
        }
    }
}

@Composable
private fun rowInteraction(active: Boolean?): Pair<Float, Color> {
    val colors = MaterialTheme.colorScheme
    val motion = LocalMotion.current
    val alpha by animateFloatAsState(if (active == false) .28f else 1f, motion.effects(), label = "dim")
    val tint by animateColorAsState(if (active == true) colors.primary else colors.onSurface, motion.effects(), label = "tint")
    return alpha to tint
}

@Composable
private fun TextRow(
    row: AppRow, settings: Settings, dot: Boolean, touched: Char?, index: Int, progress: () -> Float,
    onLaunch: Launch, onMenu: (AppEntry) -> Unit, letterColumn: Boolean = true,
) {
    val motion = LocalMotion.current
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val active = touched?.let { it == row.letter }
    val (alpha, tint) = rowInteraction(active)
    val shift by animateFloatAsState(if (active == true) 1f else if (pressed) .5f else 0f, motion.spatial(), label = "shift")
    val coords = remember { arrayOfNulls<LayoutCoordinates>(1) }
    val stagger = motion.stagger
    Row(
        Modifier.fillMaxWidth()
            .onPlaced { coords[0] = it }
            .graphicsLayer {
                val p = progress()
                // Rows catch up in sequence as the sheet rises, so the list lands instead of appearing.
                val t = if (stagger) ((p - (index.coerceAtMost(14) * .025f)) / .65f).coerceIn(0f, 1f) else 1f
                this.alpha = alpha * t
                translationY = (1f - t) * 48.dp.toPx()
                translationX = shift * 12.dp.toPx()
            }
            .clip(RoundedCornerShape(16.dp))
            .combinedClickable(source, null, onLongClick = { onMenu(row.app) }) { onLaunch(row.app, coords[0]?.toRect()) }
            .padding(vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // The letter column only where letters show; search results line up with the web and settings rows instead.
        if (letterColumn) Box(Modifier.width(36.dp), Alignment.Center) {
            if (row.firstOfLetter) Text(row.letter.toString(), color = MaterialTheme.colorScheme.primary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        } else Spacer(Modifier.width(8.dp))
        Text(
            row.label, color = tint, fontSize = settings.drawerTextSize.sp, lineHeight = (settings.drawerTextSize + 6).sp,
            maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false),
            fontWeight = FontWeight.Normal,
        )
        if (row.app.isWork) Text("  work", color = MaterialTheme.colorScheme.tertiary, fontSize = 12.sp)
        if (dot) Spacer(Modifier.padding(start = 8.dp).size(7.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary))
    }
}

@Composable
private fun TextList(
    rows: List<AppRow>, state: LazyListState, settings: Settings, dots: Set<String>, touched: Char?,
    pad: PaddingValues, progress: () -> Float, onLaunch: Launch, onMenu: (AppEntry) -> Unit, header: @Composable () -> Unit,
    searching: Boolean = false,
) {
    LazyColumn(Modifier.fillMaxSize(), state, pad) {
        // Rows share a content type apart from the header, so a row scrolled away is reused for the next one coming in,
        // never the header's composition rebuilt into a row.
        item(key = "header", contentType = "header") { header() }
        itemsIndexed(rows, key = { _, r -> r.app.key }, contentType = { _, _ -> "app" }) { i, r ->
            TextRow(r, settings, settings.dots && r.app.dotKey in dots, touched, i, progress, onLaunch, onMenu, letterColumn = searching.not())
        }
    }
}

@Composable
private fun IconGrid(
    rows: List<AppRow>, state: LazyGridState, settings: Settings, dots: Set<String>, touched: Char?,
    colors: IconColors, pad: PaddingValues, onLaunch: Launch, onMenu: (AppEntry) -> Unit, header: @Composable () -> Unit,
) {
    LazyVerticalGrid(GridCells.Fixed(settings.columns), Modifier.fillMaxSize(), state, pad) {
        item(key = "header", span = { GridItemSpan(maxLineSpan) }, contentType = "header") { header() }
        itemsIndexed(rows, key = { _, r -> r.app.key }, contentType = { _, _ -> "app" }) { _, r ->
            GridCell(r.app, r.label, settings, settings.dots && r.app.dotKey in dots, touched?.let { it == r.letter }, colors, onLaunch, onMenu)
        }
    }
}

@Composable
internal fun GridCell(
    app: AppEntry, label: String, settings: Settings, dot: Boolean, active: Boolean?, colors: IconColors,
    onLaunch: Launch, onMenu: (AppEntry) -> Unit,
) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val (alpha, tint) = rowInteraction(active)
    val coords = remember { arrayOfNulls<LayoutCoordinates>(1) }
    Column(
        Modifier.fillMaxWidth()
            .onPlaced { coords[0] = it }
            .graphicsLayer { this.alpha = alpha }
            .combinedClickable(source, null, onLongClick = { onMenu(app) }) { onLaunch(app, coords[0]?.toRect()) }
            .padding(vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box {
            AppIcon(app, settings, settings.iconSize, colors, pressed = pressed || active == true, named = !settings.showLabels)
            if (dot) Spacer(Modifier.align(Alignment.TopEnd).size(10.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary))
        }
        if (settings.showLabels) Text(
            label, color = tint, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 6.dp, start = 4.dp, end = 4.dp),
        )
    }
}

@Composable
private fun FolderRow(s: Settings, shown: Set<String>, onOpen: (DrawerFolder) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    // Scrolls sideways when there are more folders than fit, instead of squeezing the last ones away.
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp).padding(bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        s.drawerFolders.forEach { f ->
            // Counts only the apps it can show: hidden and uninstalled ones aren't there to open.
            Text("${f.title}  ${f.apps.count { it in shown }}", Modifier.clip(CircleShape).background(scheme.secondaryContainer).combinedClickable { onOpen(f) }.padding(horizontal = 16.dp, vertical = 10.dp), color = scheme.onSecondaryContainer, fontSize = 14.sp, maxLines = 1)
        }
    }
}

@Composable
private fun MathRow(answer: String) {
    val context = LocalContext.current
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp).clip(RoundedCornerShape(20.dp)).background(MaterialTheme.colorScheme.primaryContainer)
            .combinedClickable {
                context.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("Result", answer))
                SystemActions.toast(context, "Copied")
            }.padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("= $answer", Modifier.weight(1f), style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onPrimaryContainer, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text("Tap to copy", fontSize = 12.sp, color = MaterialTheme.colorScheme.onPrimaryContainer)
    }
}

@Composable
private fun WebRow(query: String, onSearchWeb: (String) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
            .combinedClickable(onClick = { onSearchWeb(query) }).padding(horizontal = 8.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Outlined.Language, null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.primary)
        Text("Search the web for “$query”", Modifier.padding(start = 12.dp), color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun NoResults(query: String, onSearchWeb: (String) -> Unit) {
    Column(Modifier.padding(horizontal = 8.dp, vertical = 16.dp)) {
        Text("No apps match", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyLarge)
        Spacer(Modifier.height(8.dp))
        WebRow(query, onSearchWeb)
    }
}

@Composable
private fun SearchBar(query: String, onChange: (String) -> Unit, focus: FocusRequester, top: Boolean, underBar: Boolean, onSubmit: () -> Unit, onSettings: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier.then(if (top && !underBar) Modifier else if (top) Modifier.windowInsetsPadding(WindowInsets.statusBars.union(WindowInsets.displayCutout.only(androidx.compose.foundation.layout.WindowInsetsSides.Top))) else Modifier.navigationBarsPadding()).padding(horizontal = 12.dp, vertical = 8.dp).fillMaxWidth().height(56.dp)
            .clip(CircleShape).background(colors.surfaceContainerHigh)
            // A tap anywhere on the bar starts typing, rather than falling through to what's behind it.
            .pointerInput(Unit) { detectTapGestures { runCatching { focus.requestFocus() } } }
            .padding(start = 18.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Outlined.Search, null, tint = colors.onSurfaceVariant)
        Box(Modifier.weight(1f).padding(start = 12.dp), Alignment.CenterStart) {
            if (query.isEmpty()) Text("Search apps", color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodyLarge)
            BasicTextField(
                query, onChange, Modifier.fillMaxWidth().focusRequester(focus), singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = colors.onSurface),
                cursorBrush = SolidColor(colors.primary),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go, autoCorrectEnabled = false),
                keyboardActions = KeyboardActions(onGo = { onSubmit() }),
            )
        }
        if (query.isNotEmpty()) IconButton({ onChange("") }) { Icon(Icons.Outlined.Close, "Clear", tint = colors.onSurfaceVariant) }
        else IconButton(onSettings) { Icon(Icons.Outlined.Tune, "Customize", tint = colors.onSurfaceVariant) }
    }
}

fun LayoutCoordinates.toRect(): AndroidRect? {
    if (!isAttached) return null
    val b = boundsInWindow()
    return AndroidRect(b.left.toInt(), b.top.toInt(), b.right.toInt(), b.bottom.toInt())
}

/**
 * The app pages in their own background colour, when one is set: every text, the rail and the search bar take
 * colours made from it (dark on a light one, light on a dark one), so nothing is left unreadable.
 */
@Composable
private fun DrawerColours(settings: Settings, content: @Composable () -> Unit) {
    val bg = settings.drawerColor ?: return content()
    val base = MaterialTheme.colorScheme
    val scheme = remember(base, bg) {
        val back = Color(bg)
        val on = if (back.luminance() > .5f) Color(0xFF1A1B20) else Color(0xFFF1F1F4)
        base.copy(
            surface = back, onSurface = on, onSurfaceVariant = on.copy(alpha = .72f), outlineVariant = on.copy(alpha = .18f),
            surfaceContainerLow = androidx.compose.ui.graphics.lerp(back, on, .04f), surfaceContainer = androidx.compose.ui.graphics.lerp(back, on, .06f),
            surfaceContainerHigh = androidx.compose.ui.graphics.lerp(back, on, .09f), surfaceContainerHighest = androidx.compose.ui.graphics.lerp(back, on, .13f),
        )
    }
    MaterialTheme(colorScheme = scheme, typography = MaterialTheme.typography, shapes = MaterialTheme.shapes, content = content)
}

/**
 * The grip along the top of compact app pages: drag it up to raise them to full height, down to lower them again or
 * put them away; a tap does the same as dragging it the way it isn't already.
 */
@Composable
private fun PagesHandle(tall: Boolean, onHandle: (Int) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    var pulled by remember { mutableStateOf(0f) }
    Box(
        Modifier.fillMaxWidth()
            // Below the status bar once raised to the top, so a pull on it isn't taken for the notification shade.
            .then(if (tall) Modifier.windowInsetsPadding(WindowInsets.statusBars) else Modifier).height(28.dp)
            .semantics { contentDescription = if (tall) "Lower the app pages" else "Raise the app pages to full height" }
            .pointerInput(tall) {
                detectTapGestures { onHandle(0) }
            }
            .pointerInput(tall) {
                detectVerticalDragGestures(
                    onDragStart = { pulled = 0f },
                    onDragEnd = { val t = 24.dp.toPx(); if (pulled < -t) onHandle(1) else if (pulled > t) onHandle(-1); pulled = 0f },
                    onDragCancel = { pulled = 0f },
                ) { change, dy -> change.consume(); pulled += dy }
            },
        Alignment.Center,
    ) {
        Box(Modifier.graphicsLayer { translationY = (pulled * .25f).coerceIn(-6.dp.toPx(), 6.dp.toPx()) }.size(40.dp, 4.dp).clip(CircleShape).background(scheme.onSurfaceVariant.copy(alpha = .4f)))
    }
}

/**
 * How far through its scroll a list is, 0 at the top to 1 at the end, from what's laid out: the rows passed above
 * the viewport and the rows still to come below it, both from the average row seen. Exact at both ends.
 */
internal fun scrolledShare(state: androidx.compose.foundation.lazy.LazyListState): Float {
    val info = state.layoutInfo
    val seen = info.visibleItemsInfo
    if (seen.isEmpty()) return 0f
    val step = seen.sumOf { it.size }.toFloat() / seen.size + info.mainAxisItemSpacing
    val first = seen.first(); val last = seen.last()
    val above = first.index * step - first.offset
    val below = (last.offset + last.size - (info.viewportEndOffset - info.afterContentPadding)) + (info.totalItemsCount - 1 - last.index) * step
    return shareOf(above, below)
}

internal fun scrolledShare(state: androidx.compose.foundation.lazy.grid.LazyGridState): Float {
    val info = state.layoutInfo
    val seen = info.visibleItemsInfo
    if (seen.isEmpty()) return 0f
    // Rows, not items: a grid places several items on one line.
    val lines = seen.groupBy { it.offset.y }
    val step = lines.keys.zipWithNext { a, b -> (b - a).toFloat() }.average().takeIf { !it.isNaN() }?.toFloat() ?: seen.first().size.height.toFloat()
    val perLine = lines.values.maxOf { it.size }.coerceAtLeast(1)
    val first = seen.first(); val last = seen.last()
    val above = first.index / perLine * step - first.offset.y
    val below = (last.offset.y + last.size.height - (info.viewportEndOffset - info.afterContentPadding)) + ((info.totalItemsCount - 1 - last.index) / perLine) * step
    return shareOf(above, below)
}

/** [above] over all there is to scroll, kept in 0..1; 0 when nothing scrolls. */
internal fun shareOf(above: Float, below: Float): Float {
    val a = above.coerceAtLeast(0f); val b = below.coerceAtLeast(0f)
    return if (a + b <= 0f) 0f else a / (a + b)
}

/** The line, in the list's own offsets, read as "here": at the top at the start, at the bottom ([end]) at the end. */
internal fun probeLine(end: Int, share: Float): Int = (end * share).toInt()
