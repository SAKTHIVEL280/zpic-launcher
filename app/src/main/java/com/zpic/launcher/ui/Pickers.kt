package com.zpic.launcher.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import com.zpic.launcher.data.AppEntry
import com.zpic.launcher.data.AppVisibility
import com.zpic.launcher.data.appChoices
import com.zpic.launcher.data.matching
import com.zpic.launcher.data.Settings
import com.zpic.launcher.data.Surface
import com.zpic.launcher.data.label
import com.zpic.launcher.data.rank
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/*
 * Every place that asks for one app (or a music app, a city, a time zone) asks the same way: a full-height sheet
 * with a search field at the top, the best matches first, and the current choice ticked. With a hundred apps
 * installed, scrolling an unsorted dialog for one of them was the slowest part of setting a gesture.
 */

/** One thing a picker offers. Give [app] for a launcher app (its themed icon), [packageIcon] for any installed package, or [icon]. */
data class PickItem(
    val key: String, val label: String, val hint: String? = null,
    val app: AppEntry? = null, val packageIcon: String? = null, val icon: ImageVector? = null,
    /** More words that find it: a city's country, a zone's offset. */
    val also: String = "",
)

/** A search field in the pill shape used across Zpic: settings, pickers and the widget sheet. */
@Composable
fun PickerSearchField(query: String, onQuery: (String) -> Unit, placeholder: String, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val focus = LocalFocusManager.current
    BasicTextField(
        query, onQuery, modifier.fillMaxWidth().semantics { contentDescription = placeholder },
        singleLine = true,
        textStyle = MaterialTheme.typography.bodyLarge.copy(color = scheme.onSurface),
        cursorBrush = SolidColor(scheme.primary),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { focus.clearFocus() }),
    ) { field ->
        Row(
            Modifier.fillMaxWidth().height(52.dp).clip(CircleShape).background(scheme.surfaceContainerHighest).padding(start = 16.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Outlined.Search, null, Modifier.size(20.dp), tint = scheme.onSurfaceVariant)
            Box(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                if (query.isEmpty()) Text(placeholder, style = MaterialTheme.typography.bodyLarge, color = scheme.onSurfaceVariant, maxLines = 1)
                field()
            }
            if (query.isNotEmpty()) IconButton({ onQuery("") }) { Icon(Icons.Outlined.Close, "Clear search", tint = scheme.onSurfaceVariant) }
        }
    }
}

/** [items] that match [query], best first; all of them, in their order, without one. */
internal fun filtered(items: List<PickItem>, query: String): List<PickItem> {
    if (query.isBlank()) return items
    return items.map { it to maxOf(rank(query, it.label), if (it.also.isNotEmpty()) rank(query, it.also) - 5 else 0) }
        .filter { it.second > 0 }.sortedByDescending { it.second }.map { it.first }
}

@Composable
private fun PickIcon(item: PickItem, s: Settings?) {
    val context = LocalContext.current
    when {
        item.app != null && s != null -> {
            val colors = rememberIconColors(MaterialTheme.colorScheme.onSurface, s)
            AppIcon(item.app, s, 40, colors)
        }
        item.packageIcon != null -> {
            val icon by produceState<ImageBitmap?>(null, item.packageIcon) {
                value = withContext(Dispatchers.IO) { runCatching { context.packageManager.getApplicationIcon(item.packageIcon).toBitmap(120, 120).asImageBitmap() }.getOrNull() }
            }
            Box(Modifier.size(40.dp)) { icon?.let { Image(it, null, Modifier.size(40.dp)) } }
        }
        item.icon != null -> Box(Modifier.size(40.dp).clip(CircleShape).background(MaterialTheme.colorScheme.secondaryContainer), Alignment.Center) {
            Icon(item.icon, null, Modifier.size(22.dp), tint = MaterialTheme.colorScheme.onSecondaryContainer)
        }
        else -> Spacer(Modifier.size(0.dp))
    }
}

@Composable
private fun PickRowItem(item: PickItem, s: Settings?, on: Boolean, modifier: Modifier = Modifier, trailing: @Composable () -> Unit = {}) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier.fillMaxWidth().padding(horizontal = 12.dp).clip(RoundedCornerShape(20.dp))
            .background(if (on) scheme.secondaryContainer else androidx.compose.ui.graphics.Color.Transparent)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PickIcon(item, s)
        Column(Modifier.weight(1f).padding(start = if (item.app != null || item.packageIcon != null || item.icon != null) 16.dp else 4.dp)) {
            Text(item.label, style = MaterialTheme.typography.bodyLarge, fontWeight = if (on) FontWeight.Medium else FontWeight.Normal, color = if (on) scheme.onSecondaryContainer else scheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (item.hint != null) Text(item.hint, style = MaterialTheme.typography.bodySmall, color = if (on) scheme.onSecondaryContainer.copy(alpha = .75f) else scheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        trailing()
    }
}

/**
 * Picks one of [items] (null while they load). [noneLabel] adds a first row for choosing nothing. [header] goes under
 * the title, for a line about what's being picked.
 */
@Composable
fun SearchPickerSheet(
    title: String, items: List<PickItem>?, onDismiss: () -> Unit, selected: Set<String> = emptySet(), s: Settings? = null,
    empty: String = "Nothing to choose from.", noneLabel: String? = null, onNone: (() -> Unit)? = null, placeholder: String = "Search",
    /** The items matching a search, best first. */
    match: (List<PickItem>, String) -> List<PickItem> = ::filtered,
    onPick: (PickItem) -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    val scheme = MaterialTheme.colorScheme
    val haptics = LocalHaptics.current
    ModalBottomSheet(onDismiss, sheetState = rememberFullSheetState()) {
        Column(Modifier.fillMaxHeight(.94f).navigationBarsPadding().imePadding()) {
            Text(title, Modifier.padding(start = 24.dp, end = 24.dp, bottom = 14.dp), style = MaterialTheme.typography.headlineSmall)
            PickerSearchField(query, { query = it }, placeholder, Modifier.padding(horizontal = 20.dp))
            val list = items
            if (list == null) Box(Modifier.fillMaxWidth().padding(40.dp), Alignment.Center) { CircularProgressIndicator() }
            else {
                val shown = remember(list, query) { if (query.isBlank()) list else match(list, query) }
                // A list keeps its place by the row that was at the top: without this the best match, moved above that
                // row, sat out of sight and the search looked as if it hadn't found it.
                val state = rememberLazyListState()
                LaunchedEffect(query) { state.scrollToItem(0) }
                LazyColumn(Modifier.fillMaxWidth().weight(1f), state, contentPadding = PaddingValues(top = 10.dp, bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    if (noneLabel != null && onNone != null && query.isBlank()) item(key = "\u0000none") {
                        PickRowItem(PickItem("", noneLabel, icon = Icons.Outlined.Block), s, selected.isEmpty(), Modifier.clickable { haptics?.tick(); onNone() })
                    }
                    if (shown.isEmpty()) item(key = "\u0000empty") {
                        Text(if (list.isEmpty()) empty else "Nothing matches “${query.trim()}”", Modifier.padding(24.dp), color = scheme.onSurfaceVariant)
                    }
                    items(shown, key = { it.key }) { item ->
                        val on = item.key in selected
                        PickRowItem(item, s, on, Modifier.animateItem().clickable { haptics?.tick(); onPick(item) }) {
                            if (on) Icon(Icons.Outlined.Check, "Chosen", tint = scheme.onSecondaryContainer)
                        }
                    }
                }
            }
        }
    }
}

/** Picks one app, with search: listed and found as on the app pages (appChoices). */
@Composable
fun AppPickerSheet(
    title: String, apps: List<AppEntry>, s: Settings, onDismiss: () -> Unit, selected: String? = null,
    noneLabel: String? = null, onNone: (() -> Unit)? = null, exclude: String? = null, onPick: (AppEntry) -> Unit,
) {
    val visibility = remember(s.modes, s.manualMode, s.hidden) { AppVisibility.now(s) }
    val choices = remember(apps, visibility, s.renamed, exclude) { appChoices(apps, s, visibility, Surface.Pickers).filter { it.app.key != exclude } }
    val items = remember(choices) { choices.map { PickItem(it.app.key, it.label, app = it.app) } }
    val match = remember(choices, s.launchCounts) {
        { list: List<PickItem>, q: String -> val byKey = list.associateBy { it.key }; matching(choices, q, s.launchCounts).mapNotNull { byKey[it.app.key] } }
    }
    SearchPickerSheet(title, items, onDismiss, setOfNotNull(selected), s, "No apps to choose from.", noneLabel, onNone, "Search apps", match) { it.app?.let(onPick) }
}

/** Picks any number of apps, with search; the picked ones are kept in the order they were picked. */
@Composable
fun AppMultiPickerSheet(title: String, apps: List<AppEntry>, s: Settings, initial: Collection<String>, onDismiss: () -> Unit, hint: String? = null, done: (Int) -> String = { "Done" }, onDone: (List<String>) -> Unit) {
    val picked = remember { mutableStateListOf<String>().apply { addAll(initial) } }
    ModalBottomSheet(onDismiss, sheetState = rememberFullSheetState()) {
        Column(Modifier.fillMaxHeight(.94f).navigationBarsPadding().imePadding()) {
            Row(Modifier.padding(start = 24.dp, end = 12.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(title, Modifier.weight(1f), style = MaterialTheme.typography.headlineSmall)
                if (picked.isNotEmpty()) TextButton({ picked.clear() }) { Text("Clear") }
            }
            if (hint != null) Text(hint, Modifier.padding(horizontal = 24.dp).padding(bottom = 8.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            AppChecklist(apps, s, picked, Modifier.weight(1f).padding(top = 6.dp))
            Box(Modifier.padding(horizontal = 24.dp, vertical = 12.dp)) {
                Button({ onDone(picked.toList()) }, Modifier.fillMaxWidth()) { Text(done(picked.size)) }
            }
        }
    }
}

