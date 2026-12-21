package com.zpic.launcher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import com.zpic.launcher.ZpicApp
import com.zpic.launcher.data.HomeCell
import com.zpic.launcher.data.HomeKind
import com.zpic.launcher.data.Settings
import com.zpic.launcher.system.SystemActions
import java.util.TimeZone
import kotlin.math.roundToInt

/** What a Zpic widget is called, for sheets and Undo. */
fun HomeKind.widgetName(): String = when (this) {
    HomeKind.Media -> "Music"
    HomeKind.Battery -> "Battery"
    HomeKind.Calendar -> "Date"
    HomeKind.Search -> "Search"
    HomeKind.Agenda -> "Agenda"
    HomeKind.Timer -> "Timer"
    HomeKind.Note -> "Note"
    HomeKind.WorldClock -> "World clock"
    HomeKind.Countdown -> "Countdown"
    HomeKind.Actions -> "Quick actions"
    HomeKind.Glance -> "Glance"
    HomeKind.Storage -> "Storage"
    HomeKind.Photo -> "Photo"
    HomeKind.ScreenTime -> "Screen time"
    HomeKind.Games -> "Games"
    else -> "Widget"
}

/** The designs a widget kind comes in, by name and label. */
fun HomeKind.widgetStyles(): List<Pair<String, String>> = when (this) {
    HomeKind.Media -> MusicStyle.entries.map { it.name to it.label }
    HomeKind.Battery -> BatteryStyle.entries.map { it.name to it.label }
    HomeKind.Calendar -> DateStyle.entries.map { it.name to it.label }
    HomeKind.Search -> SearchStyle.entries.map { it.name to it.label }
    HomeKind.Timer -> TimerStyle.entries.map { it.name to it.label }
    HomeKind.Note -> NoteStyle.entries.map { it.name to it.label }
    HomeKind.WorldClock -> WorldStyle.entries.map { it.name to it.label }
    HomeKind.Games -> GameStyle.entries.map { it.name to it.label }
    else -> emptyList()
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, Modifier.padding(start = 24.dp, top = 22.dp, bottom = 10.dp), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
}

/** A choice in a sheet: a rounded tile, filled when it's the one. */
@Composable
private fun Option(label: String, on: Boolean, modifier: Modifier = Modifier, leading: (@Composable () -> Unit)? = null, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val haptics = LocalHaptics.current
    Row(
        modifier.clip(CircleShape).background(if (on) scheme.secondaryContainer else scheme.surfaceContainerHighest)
            .then(if (on) Modifier.border(1.5.dp, scheme.primary.copy(alpha = .5f), CircleShape) else Modifier)
            .clickable { haptics?.tick(); onClick() }.padding(start = if (leading != null) 8.dp else 16.dp, end = 16.dp, top = 9.dp, bottom = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leading != null) { leading(); Spacer(Modifier.width(8.dp)) }
        Text(label, style = MaterialTheme.typography.labelLarge, color = if (on) scheme.onSecondaryContainer else scheme.onSurface, maxLines = 1)
    }
}

/** A slider with its name and value above it, kept local while dragging so the layout is written once, on release. */
@Composable
private fun LabeledSlider(title: String, value: Float, range: ClosedFloatingPointRange<Float>, format: (Float) -> String, onLive: (Float) -> Unit, onDone: (Float) -> Unit) {
    var live by remember(value) { mutableFloatStateOf(value) }
    Column(Modifier.padding(horizontal = 24.dp)) {
        Row {
            Text(title, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
            Text(format(live), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        }
        Slider(live, { live = it; onLive(it) }, valueRange = range, onValueChangeFinished = { onDone(live) })
    }
}

/**
 * Everything about one of Zpic's widgets in one sheet, with the widget itself at the top, at its real shape on home,
 * changing as each choice is made. [box] is its size on home.
 */
@Composable
fun WidgetStyleSheet(cell: HomeCell, box: DpSize, s: Settings, ink: Color, onDismiss: () -> Unit, onChange: (HomeCell) -> Unit) {
    val context = LocalContext.current
    val app = context.applicationContext as ZpicApp
    val scheme = MaterialTheme.colorScheme
    // Sliders change this as they move; it's saved when they let go.
    var draft by remember(cell) { mutableStateOf(cell) }
    fun save(c: HomeCell) { draft = c; onChange(c) }
    var pickingTint by remember { mutableStateOf(false) }
    var pickingBg by remember { mutableStateOf(false) }
    var pickingMusic by remember { mutableStateOf(false) }
    var pickingZone by remember { mutableStateOf(false) }
    var editingNote by remember { mutableStateOf(false) }
    var editingCountdown by remember { mutableStateOf(false) }
    ModalBottomSheet(onDismiss, sheetState = rememberFullSheetState(), containerColor = scheme.surfaceContainerLow) {
        Column(Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding().padding(bottom = 20.dp)) {
            Row(Modifier.padding(start = 24.dp, end = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(cell.kind.widgetName(), Modifier.weight(1f), style = MaterialTheme.typography.headlineSmall)
                FilledTonalButton(onDismiss) { Text("Done") }
            }
            // The stage: a stand-in for the wallpaper in the theme's colours, and the widget on it at its own proportions.
            Box(
                Modifier.padding(horizontal = 20.dp, vertical = 14.dp).fillMaxWidth().height(220.dp).clip(RoundedCornerShape(32.dp))
                    .background(Brush.linearGradient(listOf(lerp(scheme.primary, Color.Black, .25f), lerp(scheme.tertiary, Color.Black, .45f), lerp(scheme.secondary, Color.Black, .7f))))
                    .padding(18.dp),
                Alignment.Center,
            ) {
                val w = box.width.coerceAtLeast(40.dp); val h = box.height.coerceAtLeast(40.dp)
                FitBox(Modifier.fillMaxSize(), maxScale = 1.6f, alignX = .5f) {
                    Box(Modifier.size(w, h)) { BuiltInWidget(draft, DpSize(w, h), Color.White, s, preview = true) }
                }
            }
            val styles = cell.kind.widgetStyles()
            if (styles.size > 1) {
                SectionTitle("Design")
                val current = draft.style.ifEmpty { styles.first().first }
                Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    styles.forEach { (name, label) -> Option(label, name == current) { save(draft.copy(style = name)) } }
                }
            }
            SectionTitle("Background")
            FlowRow(Modifier.padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val base = LocalWidgetBaseLook.current
                val look = draft.currentLook(base)
                // Automatic follows the look picked for all widgets in Look and feel, and changes with it.
                Option("Automatic", draft.look.isEmpty() && draft.bg == null) { save(draft.copy(look = "", bg = null)) }
                WidgetLook.entries.forEach { l ->
                    val sample = widgetColors(draft.copy(look = l.name, bg = null, opts = draft.opts - "alpha"), Color.White, scheme)
                    Option(l.label, draft.look.isNotEmpty() && look == l && draft.bg == null, leading = {
                        // A tiny card in that look, with a stroke of its accent: a preview, not a radio button.
                        val tile = RoundedCornerShape(7.dp)
                        Box(
                            Modifier.size(30.dp, 22.dp).clip(tile)
                                .background(if (l == WidgetLook.Clear) Color.Transparent else sample.surface)
                                .border(1.dp, sample.glow ?: scheme.outline.copy(alpha = if (l == WidgetLook.Clear) .8f else .35f), tile),
                            Alignment.BottomStart,
                        ) { Box(Modifier.padding(start = 5.dp, bottom = 5.dp).size(12.dp, 3.dp).clip(CircleShape).background(sample.accent)) }
                    }) { save(draft.copy(look = l.name, bg = null)) }
                }
                Option("My colour", draft.bg != null, leading = { Swatch(draft.bg) }) { pickingBg = true }
            }
            SectionTitle("Accent")
            Row(Modifier.padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                WidgetAccent.entries.forEach { a ->
                    val c = when (a) { WidgetAccent.Primary -> scheme.primary; WidgetAccent.Secondary -> scheme.secondary; WidgetAccent.Tertiary -> scheme.tertiary }
                    Option(a.label, draft.accent() == a, leading = { Box(Modifier.size(22.dp).clip(CircleShape).background(c)) }) { save(draft.withOpt("accent", a.name.takeIf { it != "Primary" })) }
                }
            }
            Spacer(Modifier.height(18.dp))
            if (draft.currentLook(LocalWidgetBaseLook.current) != WidgetLook.Clear) LabeledSlider("Background strength", draft.bgAlpha(), .1f..1f, { "${(it * 100).roundToInt()}%" },
                onLive = { draft = draft.withOpt("alpha", "%.2f".format(java.util.Locale.ROOT, it)) }) { save(draft.withOpt("alpha", if (it > .99f) null else "%.2f".format(java.util.Locale.ROOT, it))) }
            LabeledSlider("Text size", draft.textScale(), .75f..1.4f, { "${(it * 100).roundToInt()}%" },
                onLive = { draft = draft.withOpt("scale", "%.2f".format(java.util.Locale.ROOT, it)) }) { save(draft.withOpt("scale", if (kotlin.math.abs(it - 1f) < .02f) null else "%.2f".format(java.util.Locale.ROOT, it))) }
            SectionTitle("Corners")
            Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf<Pair<Int?, String>>(null to "Automatic", 0 to "Square", 8 to "Small", 16 to "Medium", 26 to "Large", 48 to "Round").forEach { (r, name) ->
                    Option(name, draft.radius == r) { save(draft.copy(radius = r)) }
                }
            }
            SectionTitle("Text colour")
            Row(Modifier.padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Option("Automatic", draft.tint == null) { save(draft.copy(tint = null)) }
                Option("My colour", draft.tint != null, leading = { Swatch(draft.tint) }) { pickingTint = true }
            }
            // What this widget alone has.
            KindOptions(draft, s, ::save, onMusic = { pickingMusic = true }, onZone = { pickingZone = true }, onNote = { editingNote = true }, onCountdown = { editingCountdown = true })
            val home = app.home
            androidx.compose.material3.FilledTonalButton({
                home.updateAll { c -> if (c.kind.isBuiltInWidget && c.id != cell.id) c.copy(look = draft.look, tint = draft.tint, bg = draft.bg, radius = draft.radius, opts = c.opts + draft.opts.filterKeys { it in SHARED_OPTS } - SHARED_OPTS.filter { it !in draft.opts }.toSet()) else c }
                SystemActions.toast(context, "Applied to all your Zpic widgets")
            }, Modifier.padding(start = 12.dp, top = 16.dp)) { Text("Use this look on all Zpic widgets") }
        }
    }
    // Backing out of a picker puts back the colour it opened with: its live preview only changed the draft.
    if (pickingTint) ColorPickerSheet("Text colour", draft.tint, { pickingTint = false; draft = draft.copy(tint = cell.tint) }, autoLabel = "Automatic", live = { c -> draft = draft.copy(tint = c) }) { c -> pickingTint = false; save(draft.copy(tint = c)) }
    if (pickingBg) ColorPickerSheet("Background colour", draft.bg, { pickingBg = false; draft = draft.copy(bg = cell.bg) }, autoLabel = null, withAlpha = true, live = { c -> draft = draft.copy(bg = c) }) { c -> pickingBg = false; save(draft.copy(bg = c)) }
    if (pickingMusic) MusicAppPicker(s.musicApp, s, { pickingMusic = false }) { pkg -> pickingMusic = false; app.settings.update { it.copy(musicApp = pkg) } }
    if (pickingZone) ZonePickerSheet({ pickingZone = false }) { id -> pickingZone = false; save(draft.withOpt("zones", (draft.zones().filter { it != id } + id).take(4).joinToString(","))) }
    if (editingNote) NoteEditorSheet(draft, { editingNote = false }) { save(it); editingNote = false }
    if (editingCountdown) CountdownEditor(draft, { editingCountdown = false }) { save(it); editingCountdown = false }
}

/** Options every widget has, which "Use this look on all" carries over. */
private val SHARED_OPTS = setOf("accent", "alpha", "scale")

@Composable
private fun Swatch(color: Int?) {
    val scheme = MaterialTheme.colorScheme
    Box(Modifier.size(22.dp).clip(CircleShape).background(color?.let { Color(it) } ?: scheme.surfaceVariant).border(1.dp, scheme.outline.copy(alpha = .6f), CircleShape))
}

@Composable
private fun SettingRow(title: String, value: String?, action: String, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 24.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            if (value != null) Text(value, style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        androidx.compose.material3.FilledTonalButton(onClick) { Text(action) }
    }
}

@Composable
private fun KindOptions(cell: HomeCell, s: Settings, save: (HomeCell) -> Unit, onMusic: () -> Unit, onZone: () -> Unit, onNote: () -> Unit, onCountdown: () -> Unit) {
    val context = LocalContext.current
    when (cell.kind) {
        HomeKind.Media -> {
            SectionTitle("Music")
            val label = s.musicApp?.let { remember(it) { MusicControl.label(context, it) } }
            SettingRow("Music app", label ?: "Asks the first time you tap play", if (label == null) "Choose" else "Change", onMusic)
        }
        HomeKind.Search -> {
            SectionTitle("Searches with")
            Row(Modifier.padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SearchEngine.entries.forEach { e -> Option(e.label, cell.searchEngine() == e) { save(cell.withOpt("engine", e.name.takeIf { it != "Zpic" })) } }
            }
            if (remember { hasLens(context) }) Row(Modifier.fillMaxWidth().clickable { save(cell.withOpt("lens", if (cell.opts["lens"] == "0") null else "0")) }.padding(horizontal = 24.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Google Lens button", style = MaterialTheme.typography.bodyLarge)
                    Text("Search with your camera, at the end of the bar", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(cell.opts["lens"] != "0", null)
            }
        }
        HomeKind.Agenda -> {
            SectionTitle("Looks ahead")
            val days = cell.opts["days"]?.toIntOrNull() ?: 3
            Row(Modifier.padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(1 to "Today", 3 to "3 days", 7 to "A week", 14 to "2 weeks").forEach { (d, name) -> Option(name, days == d) { save(cell.withOpt("days", "$d".takeIf { d != 3 })) } }
            }
        }
        HomeKind.Timer -> if (cell.timerStyle() == TimerStyle.Timer) {
            SectionTitle("Timer")
            val mins = (cell.opts["dur"]?.toLongOrNull() ?: 300_000L) / 60_000f
            val ticking = cell.opts["end"]?.toLongOrNull()?.let { it > System.currentTimeMillis() } == true
            LabeledSlider("Length", mins, 1f..120f, { "${it.roundToInt()} min" }, onLive = {}) {
                // A new length starts over; the Clock app's copy of a running timer can't be stopped from here, so say so.
                if (ticking && cell.opts["ring"] != "0") SystemActions.toast(context, "Your Clock app is running the old timer too: stop it there")
                save(cell.withOpt("dur", "${it.roundToInt() * 60_000L}").withOpt("end", null).withOpt("rem", null))
            }
            Row(Modifier.fillMaxWidth().clickable { save(cell.withOpt("ring", if (cell.opts["ring"] == "0") null else "0")) }.padding(horizontal = 24.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Ring with the Clock app", style = MaterialTheme.typography.bodyLarge)
                    Text("Rings when it's done even if Zpic isn't open. Off, it only counts down here.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(cell.opts["ring"] != "0", null)
            }
        }
        HomeKind.Note -> if (cell.noteStyle() != NoteStyle.Voice) {
            SectionTitle("Note")
            SettingRow(if (cell.noteStyle() == NoteStyle.Checklist) "Items" else "Text", cell.opts["text"]?.ifBlank { null }?.lines()?.take(2)?.joinToString(" · ") ?: "Empty", "Edit", onNote)
        }
        HomeKind.Games -> {
            SectionTitle("Game")
            when (cell.gameStyle()) {
                GameStyle.Noughts -> Row(Modifier.padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GameSkill.entries.forEach { k -> Option("Phone: ${k.label}", cell.gameSkill() == k) { save(cell.withOpt("skill", k.name.takeIf { it != "Fair" })) } }
                }
                GameStyle.Dice -> Row(Modifier.padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    (1..3).forEach { n -> Option(if (n == 1) "1 die" else "$n dice", cell.diceCount() == n) { save(cell.withOpt("dice", "$n".takeIf { n != 2 }).withOpt("roll", null)) } }
                }
                GameStyle.Pairs -> Unit
            }
            if (cell.gameStyle() != GameStyle.Dice) SettingRow("New game", "Start this game again from the beginning", "Start") { save(cell.withOpt("board", null).withOpt("pairs", null)) }
        }
        HomeKind.Photo -> {
            SectionTitle("Photo")
            val pick = rememberPhotoPicker { uri -> save(cell.withOpt("uri", uri.toString())) }
            SettingRow("Photo", if (cell.opts["uri"] == null) "None yet" else "Shown edge to edge", if (cell.opts["uri"] == null) "Choose" else "Change", pick)
        }
        HomeKind.Countdown -> {
            SectionTitle("Counting down to")
            val date = cell.opts["date"]?.toLongOrNull()?.let { java.text.DateFormat.getDateInstance(java.text.DateFormat.LONG).apply { timeZone = TimeZone.getTimeZone("UTC") }.format(java.util.Date(it * 86_400_000L)) }
            SettingRow(cell.opts["title"]?.ifBlank { null } ?: "Countdown", date ?: "No date yet", "Edit", onCountdown)
        }
        HomeKind.WorldClock -> {
            SectionTitle("Cities")
            val zones = cell.zones()
            zones.forEach { z ->
                Row(Modifier.fillMaxWidth().padding(start = 24.dp, end = 12.dp, top = 2.dp, bottom = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(cityOf(z), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                    if (zones.size > 1) IconButton({ save(cell.withOpt("zones", (zones - z).joinToString(","))) }) { Icon(Icons.Outlined.Close, "Remove ${cityOf(z)}") }
                }
            }
            if (zones.size < 4) androidx.compose.material3.FilledTonalButton(onZone, Modifier.padding(start = 12.dp)) { Icon(Icons.Outlined.Add, null); Spacer(Modifier.width(6.dp)); Text("Add a city") }
        }
        HomeKind.Actions -> {
            SectionTitle("Buttons")
            val chosen = cell.actions()
            FlowRow(Modifier.padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                QuickAction.entries.forEach { a ->
                    val on = a in chosen
                    Option(a.label, on, leading = { Icon(if (on) Icons.Outlined.Check else a.icon, null, Modifier.size(18.dp)) }) {
                        val next = if (on) chosen - a else chosen + a
                        if (next.isNotEmpty()) save(cell.withOpt("items", next.joinToString(",") { it.name }))
                    }
                }
            }
        }
        else -> Unit
    }
}

/** Every city time zone, searchable by city, region or offset. */
@Composable
fun ZonePickerSheet(onDismiss: () -> Unit, onPick: (String) -> Unit) {
    val items = remember {
        val now = System.currentTimeMillis()
        val regions = setOf("Africa", "America", "Asia", "Atlantic", "Australia", "Europe", "Indian", "Pacific")
        TimeZone.getAvailableIDs().filter { it.substringBefore('/') in regions && '/' in it }.map { id ->
            val z = TimeZone.getTimeZone(id)
            val off = z.getOffset(now) / 60_000
            val gmt = "GMT${if (off >= 0) "+" else "−"}${kotlin.math.abs(off) / 60}${if (off % 60 != 0) ":%02d".format(kotlin.math.abs(off) % 60) else ""}"
            PickItem(id, cityOf(id), "$gmt · ${id.substringBefore('/').replace('_', ' ')}", also = "${id.replace('/', ' ').replace('_', ' ')} $gmt")
        }.sortedBy { it.label }
    }
    SearchPickerSheet("Add a city", items, onDismiss, placeholder = "Search cities") { onPick(it.key) }
}

/** Writing a note, or a checklist, one item a line. */
@Composable
fun NoteEditorSheet(cell: HomeCell, onDismiss: () -> Unit, onSave: (HomeCell) -> Unit) {
    var text by remember { mutableStateOf(cell.opts["text"].orEmpty()) }
    val list = cell.noteStyle() == NoteStyle.Checklist
    // Swiped away or tapped outside, what was written is kept: it used to be thrown away unless Save was pressed.
    val keep = {
        val t = text.trimEnd().ifEmpty { null }
        if (t != cell.opts["text"]) onSave(cell.withOpt("text", t)) else onDismiss()
    }
    ModalBottomSheet(keep, sheetState = rememberFullSheetState()) {
        Column(Modifier.navigationBarsPadding().imePadding().padding(horizontal = 24.dp).padding(bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.Edit, null, tint = MaterialTheme.colorScheme.primary)
                Text(if (list) "Checklist" else "Note", Modifier.padding(start = 12.dp), style = MaterialTheme.typography.headlineSmall)
            }
            OutlinedTextField(
                text, { text = it }, Modifier.fillMaxWidth().height(260.dp),
                placeholder = { Text(if (list) "One item a line" else "Write anything") }, shape = RoundedCornerShape(20.dp),
            )
            if (list) Text("Tap an item on home to tick it off.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button({ onSave(cell.withOpt("text", text.trimEnd().ifEmpty { null })) }, Modifier.weight(1f)) { Text("Save") }
                if (text.isNotEmpty()) TextButton({ text = "" }) { Text("Clear") }
            }
        }
    }
}

/** A name and a day to count down to. */
@Composable
fun CountdownEditor(cell: HomeCell, onDismiss: () -> Unit, onSave: (HomeCell) -> Unit) {
    var title by remember { mutableStateOf(cell.opts["title"].orEmpty()) }
    var choosing by remember { mutableStateOf(false) }
    val initial = cell.opts["date"]?.toLongOrNull()?.let { it * 86_400_000L }
    val state = rememberDatePickerState(initialSelectedDateMillis = initial ?: (System.currentTimeMillis() + 30L * 86_400_000L))
    val day = state.selectedDateMillis?.div(86_400_000L)
    val save = {
        val today = (System.currentTimeMillis() + TimeZone.getDefault().getOffset(System.currentTimeMillis())) / 86_400_000L
        // The ring measures from when it was set, so it fills as the day comes closer.
        onSave(cell.withOpt("title", title.trim().ifEmpty { null }).withOpt("date", day?.toString()).withOpt("from", if (day != null && "$day" != cell.opts["date"]) "$today" else cell.opts["from"]))
    }
    // Swiped away, what was typed is kept, as the note editor does: it used to be lost unless Save was pressed.
    val keep = { if (day != null && (title.trim() != cell.opts["title"].orEmpty() || "$day" != cell.opts["date"])) save() else onDismiss() }
    ModalBottomSheet(keep, sheetState = rememberFullSheetState()) {
        Column(Modifier.navigationBarsPadding().imePadding().padding(horizontal = 24.dp).padding(bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Countdown", style = MaterialTheme.typography.headlineSmall)
            OutlinedTextField(title, { title = it }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("What's coming") }, placeholder = { Text("Holiday, birthday, launch…") }, shape = RoundedCornerShape(20.dp))
            SettingRow("Day", day?.let { java.text.DateFormat.getDateInstance(java.text.DateFormat.LONG).apply { timeZone = TimeZone.getTimeZone("UTC") }.format(java.util.Date(it * 86_400_000L)) } ?: "Choose a day", "Choose") { choosing = true }
            Button({ save() }, Modifier.fillMaxWidth(), enabled = day != null) { Text("Save") }
        }
    }
    if (choosing) DatePickerDialog({ choosing = false }, confirmButton = { TextButton({ choosing = false }) { Text("OK") } }) { DatePicker(state) }
}
