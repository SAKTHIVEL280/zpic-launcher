package com.zpic.launcher.ui

import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.zIndex
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.height
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.ui.layout.onPlaced
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.zpic.launcher.ZpicApp
import com.zpic.launcher.data.AppEntry
import com.zpic.launcher.data.AppGroup
import com.zpic.launcher.data.GroupApp
import com.zpic.launcher.data.GroupSort
import com.zpic.launcher.data.GroupView
import com.zpic.launcher.data.Settings
import com.zpic.launcher.data.createGroup
import com.zpic.launcher.data.deleteGroup
import com.zpic.launcher.data.groupsFor
import com.zpic.launcher.data.label
import com.zpic.launcher.data.moveGroup
import com.zpic.launcher.data.moveToGroup
import com.zpic.launcher.data.renameGroup
import com.zpic.launcher.data.setGroupAppOrder
import com.zpic.launcher.data.setGroupSort
import com.zpic.launcher.icons.IconColors
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/** Which groups are collapsed. Kept for the app's lifetime, since the drawer leaves composition every time it closes. */
private val closedGroups = mutableStateMapOf<String, Boolean>()

/** True while a group's apps are being arranged, so the drawer around the page (its search bar) dims too. */
internal var arrangingGroup by mutableStateOf(false)
    private set

/** The one horizontal inset inside a group card, shared by its title row and its icons so they line up. */
private val CardInset = 12.dp

/** Extra margin on both sides of the list: the cards stay centred, and the scroll bar sits in the right-hand one. */
private val ScrollbarRoom = 12.dp

/**
 * Apps by what they're for. Groups keep one fixed order, which can be rearranged; each orders its own apps by
 * name, use, recency or by hand; and groups can be made, renamed and removed. A scroll bar at the side jumps
 * group by group, naming the group as it goes.
 */
@Composable
fun GroupsPage(
    apps: List<AppEntry>, s: Settings, dots: Set<String>, colors: IconColors, pad: PaddingValues,
    header: @Composable () -> Unit, onLaunch: Launch, onMenu: (AppEntry) -> Unit,
    /** Counts the app pages closing: arranging a group ends with them. */
    closes: Int = 0,
) {
    val repo = (LocalContext.current.applicationContext as ZpicApp).settings
    val byKey = remember(apps) { apps.associateBy { it.key } }
    // Recents are newest first, so the first time an app appears is when it was last used.
    val lastUsed = remember(s.recents) { HashMap<String, Long>().also { m -> s.recents.forEach { m.putIfAbsent(it.key, it.at) } } }
    val inputs = remember(apps, s.renamed, s.launchCounts, lastUsed) {
        apps.map { GroupApp(it.key, it.label(s), it.autoGroup, s.launchCounts[it.key] ?: 0, lastUsed[it.key] ?: 0L) }
    }
    val groups = remember(inputs, s.groupOverrides, s.customGroups, s.groupOrder, s.groupSort, s.groupAppOrder) { groupsFor(inputs, s) }
    val closed = closedGroups
    val state = rememberLazyListState()
    val scope = rememberCoroutineScope()
    var naming by remember { mutableStateOf<GroupView?>(null) }
    var creating by remember { mutableStateOf(false) }
    // A group just made is scrolled to, so you see it appear: it's added at the top, far from the button at the bottom.
    var justMade by remember { mutableStateOf<String?>(null) }
    androidx.compose.runtime.LaunchedEffect(justMade, groups) {
        val id = justMade ?: return@LaunchedEffect
        val i = groups.indexOfFirst { it.id == id }
        if (i >= 0) { state.animateScrollToItem((if (s.groupChips && groups.size > 1) 2 else 1) + i); justMade = null }
    }
    var deleting by remember { mutableStateOf<GroupView?>(null) }
    // The group being arranged in place, and its apps in their new order while you drag them.
    var arranging by remember { mutableStateOf<String?>(null) }
    val order = remember { mutableStateListOf<String>() }
    fun stopArranging() { arranging = null; order.clear() }
    androidx.activity.compose.BackHandler(arranging != null) { stopArranging() }
    androidx.compose.runtime.SideEffect { arrangingGroup = arranging != null }
    androidx.compose.runtime.DisposableEffect(Unit) { onDispose { arrangingGroup = false } }
    // The pages stay built while closed, so arranging left open when they closed was still on when they opened again:
    // everything but that group dimmed and out of reach, as if nothing could be scrolled or opened.
    androidx.compose.runtime.LaunchedEffect(closes) { if (closes > 0) stopArranging() }
    // The group opens where it is, under your finger: the list doesn't jump it to the top. Everything else dims, and
    // the list still scrolls if its apps run past the bottom of the screen.
    androidx.compose.runtime.LaunchedEffect(arranging) {
        val id = arranging ?: return@LaunchedEffect
        closedGroups[id] = false
    }
    var choosing by remember { mutableStateOf<GroupView?>(null) }
    // The group the chips have picked, shown on its own and open; null shows them all.
    var only by remember { mutableStateOf<String?>(null) }
    if (only != null && groups.none { it.id == only }) only = null
    val shownGroups = if (only == null) groups else groups.filter { it.id == only }
    val direction = LocalLayoutDirection.current
    val listPad = PaddingValues(
        start = pad.calculateStartPadding(direction) + ScrollbarRoom, top = pad.calculateTopPadding(),
        end = pad.calculateEndPadding(direction) + ScrollbarRoom, bottom = pad.calculateBottomPadding(),
    )

    Box(Modifier.fillMaxSize()) {
        var listBox by remember { mutableStateOf<androidx.compose.ui.layout.LayoutCoordinates?>(null) }
        androidx.compose.runtime.CompositionLocalProvider(LocalGroupList provides (state to { listBox })) {
        LazyColumn(Modifier.fillMaxSize().onPlaced { listBox = it }, state, listPad, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item(key = "header") { Dimmed(arranging != null) { header() } }
            if (s.groupChips && groups.size > 1) item(key = "chips") {
                Dimmed(arranging != null) { GroupChips(groups, only) { id -> only = id; scope.launch { state.animateScrollToItem(0) } } }
            }
            items(shownGroups, key = { it.id }) { g ->
                Dimmed(arranging != null && arranging != g.id) {
                    GroupCard(
                        g, byKey, s, dots, colors, closed[g.id] == true && arranging != g.id && only != g.id, Modifier.animateItem(),
                        onToggle = { closed[g.id] = closed[g.id] != true },
                        onSort = { sort -> repo.update { setGroupSort(it, g.id, sort) } },
                        // Starts from your own order, when there is one, whatever the group is sorted by now: starting from
                        // the current sort and pressing Done wrote over the order you'd made.
                        onArrange = {
                            val saved = s.groupAppOrder[g.id].orEmpty().filter { it in g.keys }
                            order.clear(); order.addAll(saved + g.keys.filter { it !in saved }); arranging = g.id
                        }, onChoose = { choosing = g },
                        onMove = { delta -> repo.update { moveGroup(it, g.id, delta, groups.map(GroupView::id)) } },
                        onRename = { naming = g }, onDelete = { deleting = g },
                        onLaunch = onLaunch, onMenu = onMenu,
                        arrangingOrder = if (arranging == g.id) order else null,
                        onArrangeDone = { save ->
                            if (save) {
                                // Apps not shown right now (hidden by a focus mode, a paused profile) keep their places after these.
                                val shown = order.toList()
                                repo.update { setGroupAppOrder(it, g.id, shown + it.groupAppOrder[g.id].orEmpty().filter { k -> k !in shown }) }
                            }
                            stopArranging()
                        },
                    )
                }
            }
            if (only == null) item(key = "new") {
                Dimmed(arranging != null) {
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).clickable { creating = true }.padding(horizontal = CardInset + 4.dp, vertical = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Outlined.Add, null, tint = MaterialTheme.colorScheme.primary)
                    Text("New group", Modifier.padding(start = 12.dp), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                }
                }
            }
        }
        }
        if (arranging == null && only == null) GroupScrollbar(state, groups, firstGroupItem = if (s.groupChips && groups.size > 1) 2 else 1, Modifier.fillMaxSize().padding(top = pad.calculateTopPadding(), bottom = pad.calculateBottomPadding()))
    }

    if (creating) NameDialog("New group", "") { name ->
        creating = false
        if (name != null) repo.update { val (next, id) = createGroup(it, name); justMade = id; next }
    }
    naming?.let { g -> NameDialog("Rename group", g.title) { name -> naming = null; if (name != null) repo.update { renameGroup(it, g.id, name) } } }
    deleting?.let { g ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text("Delete ${g.title}?") },
            text = { Text("Its apps go back to the groups they'd be in on their own.") },
            confirmButton = { TextButton({ repo.update { deleteGroup(it, g.id) }; deleting = null }) { Text("Delete") } },
            dismissButton = { TextButton({ deleting = null }) { Text("Cancel") } },
        )
    }
    // Arranging happens in place, in the group's own card.
    choosing?.let { g ->
        ChooseApps(g, apps, s, { choosing = null }) { added, removed ->
            // Out of a group made by hand, an app goes back to its own group; out of a built-in one, to Other.
            repo.update { moveToGroup(moveToGroup(it, added, g.id), removed, if (g.custom) null else AppGroup.Other.name) }
            choosing = null
        }
    }
}

/** The category chips: All, then each group with how many apps it holds. The one picked is filled. */
@Composable
private fun GroupChips(groups: List<GroupView>, only: String?, onPick: (String?) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val haptics = com.zpic.launcher.ui.LocalHaptics.current
    val chips = remember(groups) { listOf<Triple<String?, String, Int>>(Triple(null, "All", groups.sumOf { it.keys.size })) + groups.map { Triple(it.id, it.title, it.keys.size) } }
    androidx.compose.foundation.lazy.LazyRow(
        Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(horizontal = CardInset),
    ) {
        items(chips, key = { it.first ?: "all" }) { (id, title, count) ->
            val on = only == id
            val fill by androidx.compose.animation.animateColorAsState(if (on) scheme.primary else scheme.surfaceContainerHigh, LocalMotion.current.effects(), label = "chip")
            Row(
                Modifier.clip(RoundedCornerShape(50)).background(fill).clickable { haptics?.tick(); onPick(if (on && id != null) null else id) }
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(title, style = MaterialTheme.typography.labelLarge, color = if (on) scheme.onPrimary else scheme.onSurface, maxLines = 1)
                if (count > 0) Text(" $count", style = MaterialTheme.typography.labelLarge, color = (if (on) scheme.onPrimary else scheme.onSurfaceVariant).copy(alpha = .7f))
            }
        }
    }
}

@Composable
private fun GroupCard(
    g: GroupView, byKey: Map<String, AppEntry>, s: Settings, dots: Set<String>, colors: IconColors, isClosed: Boolean, modifier: Modifier,
    onToggle: () -> Unit, onSort: (GroupSort) -> Unit, onArrange: () -> Unit, onChoose: () -> Unit, onMove: (Int) -> Unit,
    onRename: () -> Unit, onDelete: () -> Unit, onLaunch: Launch, onMenu: (AppEntry) -> Unit,
    arrangingOrder: androidx.compose.runtime.snapshots.SnapshotStateList<String>? = null, onArrangeDone: (save: Boolean) -> Unit = {},
) {
    val hasOwnOrder = s.groupAppOrder[g.id].orEmpty().isNotEmpty()
    val motion = LocalMotion.current
    val scheme = MaterialTheme.colorScheme
    val arrangingHere = arrangingOrder != null
    val turn by animateFloatAsState(if (isClosed) -90f else 0f, motion.spatial(), label = "chevron")
    var menu by remember { mutableStateOf(false) }
    BoxWithConstraints(modifier.fillMaxWidth()) {
    // The title starts exactly where the first column's icon does, on any screen and at any icon size.
    val cell = (maxWidth - CardInset * 2) / s.columns
    val lead = CardInset + ((cell - s.iconSize.dp) / 2).coerceAtLeast(8.dp)
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(if (arrangingHere) scheme.surfaceContainerHigh else scheme.surfaceContainerLow)
            .then(if (arrangingHere) Modifier.border(2.dp, scheme.primary, RoundedCornerShape(28.dp)) else Modifier)
            .animateContentSize(motion.layout()),
    ) {
        if (arrangingHere) Row(
            Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(start = lead, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(g.title, style = MaterialTheme.typography.titleMedium, color = scheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("Hold an app and drag it anywhere", style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            TextButton({ onArrangeDone(false) }) { Text("Cancel") }
            androidx.compose.material3.Button({ onArrangeDone(true) }) { Text("Done") }
        }
        else Row(
            Modifier.fillMaxWidth().heightIn(min = 56.dp).clickable(onClick = onToggle).padding(start = lead, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(g.title, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, color = scheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
            // Count and chevron share one centred line with the title; the menu sits in its own 48dp target.
            Box(Modifier.clip(CircleShape).background(scheme.surfaceContainerHigh).padding(horizontal = 10.dp, vertical = 2.dp), Alignment.Center) {
                Text("${g.keys.size}", style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant)
            }
            Icon(Icons.Outlined.ExpandMore, if (isClosed) "Expand" else "Collapse", Modifier.padding(start = 8.dp).size(24.dp).graphicsLayer { rotationZ = turn }, tint = scheme.onSurfaceVariant)
            Box {
                IconButton({ menu = true }) { Icon(Icons.Outlined.MoreVert, "Group options", tint = scheme.onSurfaceVariant) }
                DropdownMenu(menu, { menu = false }) {
                    Text("Sort apps by", Modifier.padding(horizontal = 16.dp, vertical = 8.dp), style = MaterialTheme.typography.labelMedium, color = scheme.primary)
                    GroupSort.entries.forEach { sort ->
                        DropdownMenuItem(
                            // "My order" brings back the order you made; with none made yet, it's time to make one.
                            { Text(sort.title) }, { menu = false; if (sort == GroupSort.Custom && !hasOwnOrder) onArrange() else onSort(sort) },
                            trailingIcon = { if (g.sort == sort) Icon(Icons.Outlined.Check, "Current", tint = scheme.primary) },
                        )
                    }
                    HorizontalDivider()
                    DropdownMenuItem({ Text("Arrange apps") }, { menu = false; onArrange() })
                    DropdownMenuItem({ Text("Add or remove apps…") }, { menu = false; onChoose() })
                    DropdownMenuItem({ Text("Move group up") }, { menu = false; onMove(-1) }, leadingIcon = { Icon(Icons.Outlined.ArrowUpward, null) })
                    DropdownMenuItem({ Text("Move group down") }, { menu = false; onMove(1) }, leadingIcon = { Icon(Icons.Outlined.ArrowDownward, null) })
                    if (g.custom) {
                        HorizontalDivider()
                        DropdownMenuItem({ Text("Rename") }, { menu = false; onRename() })
                        DropdownMenuItem({ Text("Delete group") }, { menu = false; onDelete() })
                    }
                }
            }
        }
        AnimatedVisibility(!isClosed, enter = expandVertically(motion.layout()) + fadeIn(motion.effects()), exit = shrinkVertically(motion.layout()) + fadeOut(motion.effects())) {
            if (arrangingOrder != null) Box(Modifier.fillMaxWidth().padding(horizontal = CardInset).padding(bottom = 8.dp)) { ArrangeGrid(arrangingOrder, byKey, s, colors) }
            else if (g.keys.isEmpty()) Text(
                "Empty for now. Choose Add apps from the menu, or hold an app and pick this group.",
                Modifier.padding(start = lead, end = lead, bottom = 16.dp),
                style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant,
            )
            else Column(Modifier.fillMaxWidth().padding(horizontal = CardInset).padding(bottom = 8.dp)) {
                // Rows of exactly the chosen number of equal columns. Fixed-width cells in a flow row are rounded up to
                // whole pixels, so the last one no longer fit and wrapped, leaving a column fewer and an empty gap.
                g.keys.mapNotNull(byKey::get).chunked(s.columns.coerceAtLeast(1)).forEach { row ->
                    Row(Modifier.fillMaxWidth()) {
                        row.forEach { a ->
                            Box(Modifier.weight(1f), Alignment.TopCenter) {
                                GridCell(a, a.label(s), s, s.dots && a.dotKey in dots, null, colors, onLaunch, onMenu)
                            }
                        }
                        // A short last row keeps its cells in the same columns as the rows above.
                        repeat(s.columns - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
    }
    }
}

/**
 * A scroll bar for the groups. Dragging its thumb jumps group by group with a tick each time, and a label
 * beside it names the group you're on. It shows faintly at rest and fully while scrolling.
 */
@Composable
private fun GroupScrollbar(state: LazyListState, groups: List<GroupView>, firstGroupItem: Int, modifier: Modifier) {
    val scope = rememberCoroutineScope()
    val haptics = LocalHaptics.current
    val motion = LocalMotion.current
    val scheme = MaterialTheme.colorScheme
    val density = LocalDensity.current
    var dragging by remember { mutableStateOf(false) }
    var dragAt by remember { mutableFloatStateOf(0f) }
    var target by remember { mutableIntStateOf(-1) }
    val scrollable by remember { derivedStateOf { state.canScrollForward || state.canScrollBackward } }
    // How far down the list is, from its own layout: whole items passed plus the part of the first one shown.
    val position by remember {
        derivedStateOf {
            val info = state.layoutInfo
            val first = info.visibleItemsInfo.firstOrNull()
            val total = info.totalItemsCount
            if (first == null || total <= 1) 0f
            else {
                val visible = info.visibleItemsInfo.size.coerceAtLeast(1)
                val passed = first.index + (-first.offset).toFloat() / first.size.coerceAtLeast(1)
                (passed / (total - visible).coerceAtLeast(1)).coerceIn(0f, 1f)
            }
        }
    }
    if (!scrollable || groups.isEmpty()) return
    val shown by animateFloatAsState(if (dragging || state.isScrollInProgress) 1f else .4f, motion.effects(), label = "bar")
    val thumbWidth by animateDpAsState(if (dragging) 8.dp else 4.dp, motion.fastSpatial(), label = "thumb")
    val thumbHeight = 52.dp
    BoxWithConstraints(modifier) {
        val track = constraints.maxHeight.toFloat()
        val thumb = with(density) { thumbHeight.toPx() }
        val at = if (dragging) dragAt else position
        val y = ((track - thumb) * at).roundToInt()
        Box(
            Modifier.align(Alignment.TopEnd).offset { IntOffset(0, y) }.padding(end = 6.dp).size(thumbWidth, thumbHeight)
                .graphicsLayer { alpha = shown }.clip(CircleShape).background(if (dragging) scheme.primary else scheme.onSurfaceVariant),
        )
        // The grab area is the whole edge, wider than the thumb, so the bar is easy to catch.
        Box(
            // Keyed on the track too, so after a resize the thumb still follows the finger to the last group.
            Modifier.align(Alignment.TopEnd).fillMaxHeight().width(28.dp).pointerInput(groups.size, track, thumb, firstGroupItem) {
                fun jump(py: Float) {
                    dragAt = ((py - thumb / 2) / (track - thumb).coerceAtLeast(1f)).coerceIn(0f, 1f)
                    val group = (dragAt * (groups.size - 1)).roundToInt()
                    if (group != target) {
                        target = group
                        haptics?.tick()
                        scope.launch { state.scrollToItem(firstGroupItem + group) }
                    }
                }
                detectVerticalDragGestures(
                    onDragStart = { dragging = true; target = -1; jump(it.y) },
                    onDragEnd = { dragging = false },
                    onDragCancel = { dragging = false },
                ) { change, _ -> change.consume(); jump(change.position.y) }
            },
        )
        AnimatedVisibility(
            dragging && target in groups.indices,
            Modifier.align(Alignment.TopEnd).offset { IntOffset(0, (y + thumb / 2 - with(density) { 20.dp.toPx() }).roundToInt()) }.padding(end = 28.dp),
            enter = fadeIn(motion.effects()) + scaleIn(motion.spatial(), .8f), exit = fadeOut(motion.effects()) + scaleOut(motion.effects(), .8f),
        ) {
            Surface(shape = CircleShape, color = scheme.primaryContainer, shadowElevation = 4.dp) {
                Text(
                    groups.getOrNull(target)?.title.orEmpty(), Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    style = MaterialTheme.typography.titleSmall, color = scheme.onPrimaryContainer, maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun NameDialog(title: String, initial: String, onDone: (String?) -> Unit) {
    var text by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = { onDone(null) },
        title = { Text(title) },
        text = { OutlinedTextField(text, { text = it }, singleLine = true, modifier = Modifier.fillMaxWidth(), label = { Text("Name") }) },
        confirmButton = { TextButton({ onDone(text) }, enabled = text.isNotBlank()) { Text("Save") } },
        dismissButton = { TextButton({ onDone(null) }) { Text("Cancel") } },
    )
}

/** The groups list and where it is on screen, for an app carried to its edge to scroll it (see [ArrangeGrid]). */
private val LocalGroupList = androidx.compose.runtime.staticCompositionLocalOf<Pair<androidx.compose.foundation.lazy.LazyListState, () -> androidx.compose.ui.layout.LayoutCoordinates?>?> { null }

/** Faded and deaf to taps while a group is being arranged; it still scrolls, so every part of the list is reachable. */
@Composable
private fun Dimmed(on: Boolean, content: @Composable () -> Unit) {
    val fade by animateFloatAsState(if (on) .28f else 1f, LocalMotion.current.effects(), label = "dim")
    Box(Modifier.graphicsLayer { alpha = fade }) {
        content()
        if (on) Box(Modifier.matchParentSize().pointerInput(Unit) { detectTapGestures { } })
    }
}

/**
 * A group's apps while it's being arranged. Hold an app (or move it sideways) to pick it up, then drag it anywhere:
 * the others slide aside as it passes. A quick up or down swipe still scrolls the list instead.
 */
@Composable
private fun ArrangeGrid(order: androidx.compose.runtime.snapshots.SnapshotStateList<String>, byKey: Map<String, AppEntry>, s: Settings, colors: IconColors) {
    val haptics = LocalHaptics.current
    val motion = LocalMotion.current
    val density = LocalDensity.current
    val scheme = MaterialTheme.colorScheme
    val cols = s.columns.coerceAtLeast(1)
    val cellH = s.iconSize.dp + 20.dp + if (s.showLabels) 24.dp else 0.dp
    var dragKey by remember { mutableStateOf<String?>(null) }
    var finger by remember { mutableStateOf(androidx.compose.ui.geometry.Offset.Zero) }
    var grab by remember { mutableStateOf(androidx.compose.ui.geometry.Offset.Zero) }
    val rowsShown = (order.size + cols - 1) / cols
    val list = LocalGroupList.current
    var gridBox by remember { mutableStateOf<androidx.compose.ui.layout.LayoutCoordinates?>(null) }
    BoxWithConstraints(Modifier.fillMaxWidth().height(cellH * rowsShown.coerceAtLeast(1)).onPlaced { gridBox = it }) {
        val cw = constraints.maxWidth.toFloat() / cols
        val ch = with(density) { cellH.toPx() }
        fun slot(i: Int) = androidx.compose.ui.geometry.Offset((i % cols) * cw, (i / cols) * ch)
        fun indexAt(p: androidx.compose.ui.geometry.Offset): Int {
            val r = (p.y / ch).toInt().coerceIn(0, ((order.size - 1) / cols).coerceAtLeast(0))
            val c = (p.x / cw).toInt().coerceIn(0, cols - 1)
            return (r * cols + c).coerceIn(0, (order.size - 1).coerceAtLeast(0))
        }
        // Carried near the top or bottom of the list, an app scrolls it, faster the closer it gets, so a long group can
        // be arranged end to end.
        LaunchedEffect(dragKey) {
            val (state, box) = list ?: return@LaunchedEffect
            val edge = with(density) { 72.dp.toPx() }
            while (dragKey != null) {
                androidx.compose.runtime.withFrameNanos { }
                val g = gridBox; val v = box()
                if (g == null || v == null || !g.isAttached || !v.isAttached) continue
                val y = g.localToRoot(finger).y - v.localToRoot(androidx.compose.ui.geometry.Offset.Zero).y
                val h = v.size.height
                val speed = when { y < edge -> -(edge - y) / edge * 18f; y > h - edge -> (y - (h - edge)) / edge * 18f; else -> 0f }
                if (speed == 0f) continue
                val moved = state.scrollBy(speed)
                finger += androidx.compose.ui.geometry.Offset(0f, moved)
                val key = dragKey ?: break
                val from = order.indexOf(key); val to = indexAt(finger)
                if (from >= 0 && to != from) { order.add(to, order.removeAt(from)); haptics?.tick() }
            }
        }
        // The whole grid takes the touch, not each app: an app that moved under the finger would feed its own movement back.
        Box(
            Modifier.matchParentSize().pointerInput(cols, cw, ch) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val start = indexAt(down.position)
                    if (start !in order.indices) return@awaitEachGesture
                    // Held still for a moment, or moved sideways: it's a pick-up. Swiped up or down first: a scroll.
                    val pick = withTimeoutOrNull(220) {
                        while (true) {
                            val c = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: return@withTimeoutOrNull false
                            if (!c.pressed) return@withTimeoutOrNull false
                            val d = c.position - down.position
                            if (d.getDistance() > viewConfiguration.touchSlop) return@withTimeoutOrNull kotlin.math.abs(d.x) > kotlin.math.abs(d.y)
                        }
                        @Suppress("UNREACHABLE_CODE") false
                    } ?: true
                    if (!pick) return@awaitEachGesture
                    val key = order[start]
                    dragKey = key; grab = down.position - slot(start); finger = down.position
                    haptics?.longPress()
                    while (true) {
                        val c = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                        if (!c.pressed) break
                        c.consume()
                        finger = c.position
                        val from = order.indexOf(key)
                        val to = indexAt(finger)
                        if (from >= 0 && to != from) { order.add(to, order.removeAt(from)); haptics?.tick() }
                    }
                    dragKey = null
                    haptics?.confirm()
                }
            },
        )
        order.forEachIndexed { i, k ->
            val a = byKey[k] ?: return@forEachIndexed
            androidx.compose.runtime.key(k) {
                val lifted = dragKey == k
                val target = slot(i)
                val placed by androidx.compose.animation.core.animateIntOffsetAsState(IntOffset(target.x.roundToInt(), target.y.roundToInt()), motion.settle(), label = "slot")
                val lift by animateFloatAsState(if (lifted) 1.12f else 1f, motion.fastSpatial(), label = "lift")
                Column(
                    Modifier.offset { if (lifted) IntOffset((finger.x - grab.x).roundToInt(), (finger.y - grab.y).roundToInt()) else placed }
                        .zIndex(if (lifted) 1f else 0f).size(with(density) { cw.toDp() }, cellH)
                        .graphicsLayer { scaleX = lift; scaleY = lift; shadowElevation = if (lifted) 12f else 0f; shape = RoundedCornerShape(24.dp) }
                        .padding(vertical = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    AppIcon(a, s, s.iconSize, colors)
                    if (s.showLabels) Text(
                        a.label(s), Modifier.padding(top = 6.dp, start = 4.dp, end = 4.dp),
                        fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, color = scheme.onSurface,
                    )
                }
            }
        }
    }
}


/** Which apps are in a group. Other is where apps go when they have no group, so nothing can be taken out of it. */
@Composable
private fun ChooseApps(g: GroupView, apps: List<AppEntry>, s: Settings, onDismiss: () -> Unit, onDone: (added: Set<String>, removed: Set<String>) -> Unit) {
    val canRemove = g.custom || g.id != AppGroup.Other.name
    val picked = remember(g.id) { mutableStateListOf<String>().apply { addAll(g.keys) } }
    val sorted = remember(apps, s.renamed) { apps.sortedBy { it.label(s).lowercase() } }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(g.title) },
        text = {
            // Built as it scrolls: with a couple of hundred apps, every row at once stalled the dialog's opening.
            androidx.compose.foundation.lazy.LazyColumn(Modifier.heightIn(max = 420.dp)) {
                if (!canRemove) item { Text("To move an app out of Other, pick its group from the app's long-press menu.", Modifier.padding(bottom = 8.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                items(sorted.size, key = { sorted[it].key }) { i -> val a = sorted[i]
                    val on = a.key in picked
                    val locked = on && !canRemove && a.key in g.keys
                    Row(Modifier.fillMaxWidth().toggleable(on, enabled = !locked, role = androidx.compose.ui.semantics.Role.Checkbox) { if (on) picked.remove(a.key) else picked.add(a.key) }.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(a.label(s), Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Checkbox(on, null, enabled = !locked)
                    }
                }
            }
        },
        confirmButton = { TextButton({ onDone(picked.toSet() - g.keys.toSet(), g.keys.toSet() - picked.toSet()) }) { Text("Done") } },
        dismissButton = { TextButton(onDismiss) { Text("Cancel") } },
    )
}
