package com.zpic.launcher.ui

import androidx.compose.material.icons.outlined.Album
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.HourglassBottom
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Grid3x3
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.Casino
import androidx.compose.material.icons.outlined.ViewWeek
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.BatteryStd
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Today
import androidx.compose.material.icons.outlined.EventNote
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.AvTimer
import androidx.compose.material.icons.outlined.StickyNote2
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.HourglassTop
import androidx.compose.material.icons.outlined.FlashlightOn
import androidx.compose.material.icons.automirrored.outlined.Subject
import androidx.compose.material.icons.automirrored.outlined.ViewList
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.zpic.launcher.ZpicApp
import com.zpic.launcher.data.AppEntry
import com.zpic.launcher.data.AppVisibility
import com.zpic.launcher.data.Surface
import com.zpic.launcher.data.shownOn
import com.zpic.launcher.data.HomeArrangement
import com.zpic.launcher.data.HomeCell
import com.zpic.launcher.data.HomeKind
import com.zpic.launcher.data.Settings
import com.zpic.launcher.data.appSpanX
import com.zpic.launcher.data.appSpanY
import com.zpic.launcher.data.label
import com.zpic.launcher.data.rank

@Composable
internal fun AppChecklist(apps: List<AppEntry>, s: Settings, picked: MutableList<String>, modifier: Modifier = Modifier) {
    var query by remember { mutableStateOf("") }
    val colors = rememberIconColors(MaterialTheme.colorScheme.onSurface, s)
    val visibility = remember(s.modes, s.manualMode, s.hidden) { AppVisibility.now(s) }
    val shown = remember(apps, query, visibility, s.renamed) {
        val all = apps.shownOn(visibility, Surface.Pickers) { it.key }
        // Best matches first while searching (a renamed app found by its own name too, as on the app page); A to Z otherwise.
        if (query.isBlank()) all.sortedBy { it.label(s).lowercase() }
        else all.map { a -> a to a.label(s).let { l -> maxOf(rank(query, l), if (l != a.systemLabel) rank(query, a.systemLabel) else 0) } }
            .filter { it.second > 0 }.sortedByDescending { it.second }.map { it.first }
    }
    // Back to the top as the search changes, so the best match is the first thing seen.
    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    androidx.compose.runtime.LaunchedEffect(query) { listState.scrollToItem(0) }
    Column(modifier) {
        PickerSearchField(query, { query = it }, "Search apps", Modifier.padding(horizontal = 20.dp))
        LazyColumn(Modifier.fillMaxWidth().weight(1f).padding(top = 8.dp), listState) {
            items(shown, key = { it.key }) { a ->
                val on = a.key in picked
                Row(
                    Modifier.animateItem().fillMaxWidth().padding(horizontal = 12.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(20.dp))
                        .background(if (on) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent)
                        .toggleable(on, role = androidx.compose.ui.semantics.Role.Checkbox) { if (on) picked.remove(a.key) else picked.add(a.key) }.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AppIcon(a, s, 40, colors)
                    Text(a.label(s), Modifier.weight(1f).padding(start = 16.dp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Checkbox(on, null)
                }
            }
        }
    }
}

@Composable
private fun ElementRow(icon: ImageVector, title: String, hint: String, added: Boolean, onEdit: (() -> Unit)? = null, onAdd: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(40.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.primary.copy(alpha = .12f)), Alignment.Center) {
            Icon(icon, null, Modifier.size(21.dp), tint = MaterialTheme.colorScheme.primary)
        }
        Column(Modifier.weight(1f).padding(horizontal = 16.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(hint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (added && onEdit != null) FilledTonalButton(onEdit) { Text("Edit") }
        // There's one of each of these; say it's already there rather than show an unexplained tick.
        else if (added) Text("On home", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        else FilledTonalButton(onAdd) { Text("Add") }
    }
}

/** One of Zpic's own widgets as a picker offers it: what it is and the size it starts at. */
data class ZpicWidget(
    val icon: ImageVector, val title: String, val hint: String, val kind: HomeKind, val spanX: Int, val spanY: Int,
    val style: String? = null,
    /** There's only one of it, and it's on home already. */
    val onHome: Boolean = false,
)

/** Zpic's widgets, sized for this grid. Both the Add sheet and the Widgets picker offer them, so they always agree. */
fun zpicWidgets(s: Settings, items: List<HomeCell>): List<ZpicWidget> {
    // They start compact, in app spaces: a widget shouldn't take a whole slab of the page before you ask.
    val ax = appSpanX(s.homeColumns); val ay = appSpanY(s.homeRows)
    val wide = (s.homeColumns * 3 / 5).coerceAtLeast(2)
    fun placed(k: HomeKind) = items.any { it.kind == k }
    fun sx(n: Int) = (ax * n).coerceAtMost(s.homeColumns)
    fun sy(n: Int) = (ay * n).coerceAtMost(s.homeRows)
    return listOf(
        ZpicWidget(Icons.Outlined.Schedule, "Clock", "Time and date, in your chosen style", HomeKind.Clock, wide, s.homeRows / 3, onHome = placed(HomeKind.Clock)),
        ZpicWidget(Icons.Outlined.AutoAwesome, "Glance", "What matters now, in one stack: your next event, free time, music, battery", HomeKind.Glance, s.homeColumns, sy(2)),
        ZpicWidget(Icons.Outlined.Search, "Search", "A search bar: apps, the web and more", HomeKind.Search, s.homeColumns, ay, SearchStyle.Pill.name),
        // A slim bar by default: the record and album-art cards are a tap away under Style, and grow to fit.
        ZpicWidget(Icons.Outlined.MusicNote, "Music bar", "What's playing, with play and skip", HomeKind.Media, sx(4), ay, MusicStyle.Bar.name),
        ZpicWidget(Icons.Outlined.Album, "Music record", "A record that turns while music plays", HomeKind.Media, sx(2), sy(2), MusicStyle.Disc.name),
        ZpicWidget(Icons.Outlined.CalendarMonth, "Calendar", "This month, with today marked", HomeKind.Calendar, sx(2), sy(2), DateStyle.Month.name),
        ZpicWidget(Icons.Outlined.Today, "Date", "Today's date, big", HomeKind.Calendar, sx(2), sy(1), DateStyle.Big.name),
        ZpicWidget(Icons.Outlined.EventNote, "Agenda", "Your coming events, day by day", HomeKind.Agenda, sx(4), sy(2)),
        ZpicWidget(Icons.Outlined.Timer, "Timer", "Count down, with presets. Rings with your Clock app", HomeKind.Timer, sx(2), sy(2), TimerStyle.Timer.name),
        ZpicWidget(Icons.Outlined.AvTimer, "Stopwatch", "Start, pause, reset", HomeKind.Timer, sx(2), sy(1), TimerStyle.Stopwatch.name),
        ZpicWidget(Icons.Outlined.StickyNote2, "Note", "A note or a checklist, right on home", HomeKind.Note, sx(2), sy(2)),
        ZpicWidget(Icons.Outlined.Mic, "Voice notes", "Record short voice notes and play them back. Kept on your phone", HomeKind.Note, sx(2), sy(2), NoteStyle.Voice.name),
        ZpicWidget(Icons.Outlined.Public, "World clock", "Up to four cities", HomeKind.WorldClock, sx(2), sy(1)),
        ZpicWidget(Icons.Outlined.HourglassTop, "Countdown", "Days to go until a day that matters", HomeKind.Countdown, sx(2), sy(1)),
        ZpicWidget(Icons.Outlined.FlashlightOn, "Quick actions", "Torch, camera, alarms and more", HomeKind.Actions, sx(4), sy(1)),
        ZpicWidget(Icons.Outlined.Image, "Photo", "A photo you choose, edge to edge", HomeKind.Photo, sx(2), sy(2)),
        ZpicWidget(Icons.Outlined.Storage, "Storage", "How full storage and memory are", HomeKind.Storage, sx(2), sy(1)),
        ZpicWidget(Icons.Outlined.Grid3x3, "Noughts and crosses", "A quick game against your phone", HomeKind.Games, sx(2), sy(2), GameStyle.Noughts.name),
        ZpicWidget(Icons.Outlined.Extension, "Pairs", "Turn cards over two at a time and find the pairs", HomeKind.Games, sx(2), sy(2), GameStyle.Pairs.name),
        ZpicWidget(Icons.Outlined.Casino, "Dice", "Roll one, two or three dice", HomeKind.Games, sx(2), sy(1), GameStyle.Dice.name),
        ZpicWidget(Icons.Outlined.HourglassBottom, "Screen time", "Today's screen time and the apps you used most", HomeKind.ScreenTime, sx(2), sy(2)),
        ZpicWidget(Icons.Outlined.BatteryStd, "Battery", "Ring, capsule, bar or a big number", HomeKind.Battery, ax, ay, BatteryStyle.Ring.name),
        ZpicWidget(Icons.AutoMirrored.Outlined.ViewList, "Pinned list", "Your pinned apps as a tidy list", HomeKind.Pins, wide, s.homeRows / 3, onHome = placed(HomeKind.Pins)),
        ZpicWidget(Icons.Outlined.Notifications, "Notification shelf", "Apps with something waiting", HomeKind.Shelf, ax, ay * 2, onHome = placed(HomeKind.Shelf)),
        ZpicWidget(Icons.AutoMirrored.Outlined.Subject, "Today's intention", "The line you set in Settings", HomeKind.Intention, s.homeColumns, ay, onHome = placed(HomeKind.Intention)),
    )
}

/** Puts [w] on [page], or the nearest page with room, never smaller than it can draw at: the new item's id, or null. */
fun HomeArrangement.addZpicWidget(w: ZpicWidget, page: Int, s: Settings): String? =
    addElement(w.kind, w.spanX, w.spanY, page, builtInMinimum(HomeCell("?", w.kind, col = 0, row = 0, style = w.style.orEmpty()), s.homeColumns, s.homeRows), w.style)

/** Everything that can go on a home page, including whatever was removed earlier. [onAdded] gets the new items' ids. */
@Composable
fun AddToHomeSheet(apps: List<AppEntry>, s: Settings, items: List<HomeCell>, page: Int, onDismiss: () -> Unit, onDock: () -> Unit, onAdded: (List<String>) -> Unit) {
    val home = (LocalContext.current.applicationContext as ZpicApp).home
    var tab by remember { mutableIntStateOf(0) }
    val picked = remember { mutableStateListOf<String>() }
    // Apps already on home, on their own or in a folder, aren't offered again: adding them did nothing.
    val offered = remember(apps, items) { apps.filter { a -> items.none { it.app == a.key || a.key in it.apps } } }
    ModalBottomSheet(onDismiss, sheetState = rememberFullSheetState()) {
        Column(Modifier.fillMaxHeight(.92f).navigationBarsPadding()) {
            Text("Add to home", Modifier.padding(start = 24.dp, bottom = 8.dp), style = MaterialTheme.typography.headlineSmall)
            SecondaryTabRow(tab, containerColor = Color.Transparent) {
                Tab(tab == 0, { tab = 0 }, text = { Text("Apps") })
                Tab(tab == 1, { tab = 1 }, text = { Text("Zpic widgets") })
            }
            if (tab == 0) {
                if (offered.size < apps.size) Text(
                    "Apps already on your home screen aren't listed.", Modifier.padding(horizontal = 24.dp).padding(top = 8.dp),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                AppChecklist(offered, s, picked, Modifier.weight(1f).padding(top = 12.dp))
                Row(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button({ onAdded(home.addApps(picked.toList(), page)) }, Modifier.weight(1f), enabled = picked.isNotEmpty()) {
                        Text(if (picked.size > 1) "Add ${picked.size} apps" else "Add app", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    FilledTonalButton({ onAdded(listOfNotNull(home.addFolder(picked.toList(), "Folder", page))) }, Modifier.weight(1f), enabled = picked.size > 1) {
                        // Short, so it fits beside the other button even with large text.
                        Text("Make folder", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            } else LazyColumn(Modifier.weight(1f).padding(top = 8.dp)) {
                // On the page being looked at if at all possible; Home arrangement picks the size that fits there.
                items(zpicWidgets(s, items), key = { it.title }) { w -> ElementRow(w.icon, w.title, w.hint, w.onHome) { onAdded(listOfNotNull(home.addZpicWidget(w, page, s))) } }
                item { ElementRow(Icons.Outlined.ViewWeek, "Dock", "A row of apps on every page", s.showDock && s.dock.isNotEmpty(), onDock, onDock) }
            }
        }
    }
}

@Composable
fun DockSheet(apps: List<AppEntry>, s: Settings, onDismiss: () -> Unit, onDone: (List<String>) -> Unit) {
    val picked = remember { mutableStateListOf<String>().apply { addAll(s.dock) } }
    ModalBottomSheet(onDismiss, sheetState = rememberFullSheetState()) {
        Column(Modifier.fillMaxHeight(.92f).navigationBarsPadding()) {
            Text("Dock apps", Modifier.padding(start = 24.dp, bottom = 12.dp), style = MaterialTheme.typography.headlineSmall)
            AppChecklist(apps, s, picked, Modifier.weight(1f))
            val over = picked.size > DOCK_MAX
            Box(Modifier.padding(24.dp, 12.dp)) {
                Button({ onDone(picked.toList().take(DOCK_MAX)) }, Modifier.fillMaxWidth(), enabled = !over) {
                    Text(when { over -> "Pick up to $DOCK_MAX"; picked.isEmpty() -> "Save (empty removes the dock)"; else -> "Save ${picked.size} of $DOCK_MAX" })
                }
            }
        }
    }
}
