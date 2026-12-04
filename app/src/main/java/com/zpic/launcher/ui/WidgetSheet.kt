package com.zpic.launcher.ui

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.graphics.drawable.Drawable
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import android.appwidget.AppWidgetHostView
import android.content.pm.LauncherApps
import android.os.Build
import android.widget.RemoteViews
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.DpSize
import com.zpic.launcher.data.HomeCell
import com.zpic.launcher.data.HomeKind
import com.zpic.launcher.data.Settings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * The widget as its app shows it in a picker. Since Android 12 most widgets ship a preview layout rather than
 * an image; it's drawn live, at the widget's own size and scaled to fit, as the system picker does.
 */
@Composable
private fun Preview(p: AppWidgetProviderInfo, onPick: () -> Unit) {
    // A preview layout is read from the app's package in this profile; an app only in the work profile has none here,
    // and asking for it would crash, so its picture is used instead.
    if (Build.VERSION.SDK_INT >= 31 && p.previewLayout != 0 && p.profile == android.os.Process.myUserHandle()) {
        val density = LocalDensity.current
        Box(Modifier.size(164.dp, 124.dp).clip(RoundedCornerShape(20.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh), Alignment.Center) {
            val w = with(density) { p.minWidth.coerceAtLeast(1).toDp() }; val h = with(density) { p.minHeight.coerceAtLeast(1).toDp() }
            val fit = minOf(148.dp / w, 108.dp / h, 1f)
            AndroidView(
                factory = { c ->
                    // A preview the app gets wrong shows nothing, rather than taking the launcher down with it.
                    runCatching {
                        AppWidgetHostView(c).apply {
                            setAppWidget(-1, p)
                            // A preview is the widget's own content at its own size: the host's margin, added by
                            // setAppWidget, would squeeze it into 16 dp less and cut off its edges.
                            setPadding(0, 0, 0, 0)
                            updateAppWidget(RemoteViews(p.provider.packageName, p.previewLayout))
                        }
                    }.getOrElse { android.view.View(c) }
                },
                modifier = Modifier.requiredSize(w, h).graphicsLayer { scaleX = fit; scaleY = fit },
            )
            // A preview is a picture: the tap picks the widget, it never reaches the views inside.
            Box(Modifier.matchParentSize().clickable(onClick = onPick))
        }
        return
    }
    val context = LocalContext.current
    val image by produceState<ImageBitmap?>(null, p) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                val d: Drawable? = p.loadPreviewImage(context, 0) ?: p.loadIcon(context, 0)
                d?.let {
                    // Scaled down as a whole, so a wide or tall preview keeps its shape instead of being squashed.
                    val w = it.intrinsicWidth.coerceAtLeast(1); val h = it.intrinsicHeight.coerceAtLeast(1)
                    val f = minOf(1f, 600f / maxOf(w, h))
                    it.toBitmap((w * f).toInt().coerceAtLeast(1), (h * f).toInt().coerceAtLeast(1)).asImageBitmap()
                }
            }.getOrNull()
        }
    }
    Box(Modifier.size(164.dp, 124.dp).clip(RoundedCornerShape(20.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh).clickable(onClick = onPick), Alignment.Center) {
        image?.let { Image(it, null, Modifier.padding(8.dp), contentScale = ContentScale.Fit) }
    }
}

/** How big each of Zpic's widgets is drawn for its preview: the shape it has on home, so it's recognisable. */
private fun previewSize(w: ZpicWidget): DpSize = when {
    w.kind == HomeKind.Media && w.style == MusicStyle.Bar.name -> DpSize(250.dp, 72.dp)
    w.kind == HomeKind.Battery -> DpSize(120.dp, 120.dp)
    else -> DpSize(176.dp, 176.dp)
}

/** One of Zpic's widgets, drawn live as it will look on home, on the same card an app's widget gets. */
@Composable
private fun ZpicPreview(w: ZpicWidget, s: Settings, onPick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Box(
        Modifier.size(164.dp, 124.dp).clip(RoundedCornerShape(20.dp))
            // A deep wallpaper in the theme's colours, in light theme too, so the white of the widgets reads on it.
            .background(Brush.linearGradient(listOf(lerp(scheme.primary, Color.Black, .35f), lerp(scheme.tertiary, Color.Black, .5f), Color(0xFF15161A))))
            .padding(10.dp),
        Alignment.Center,
    ) {
        when (w.kind) {
            HomeKind.Clock -> FitBox(Modifier.fillMaxSize(), maxScale = 1.6f, alignX = .5f) { ClockFace(s, Color.White, 0, Alignment.CenterHorizontally) }
            HomeKind.Media, HomeKind.Battery, HomeKind.Calendar -> {
                val size = previewSize(w)
                FitBox(Modifier.fillMaxSize(), maxScale = 1f, alignX = .5f) {
                    Box(Modifier.size(size)) { BuiltInWidget(HomeCell("preview", w.kind, col = 0, row = 0, style = w.style.orEmpty()), size, Color.White, s, preview = true) }
                }
            }
            // These show your own apps and notifications, so their picture is their symbol.
            else -> Icon(w.icon, null, Modifier.size(44.dp), tint = Color.White)
        }
        // A preview is a picture: the tap picks the widget, it never reaches a button drawn inside it.
        Box(Modifier.matchParentSize().clickable(enabled = !w.onHome, onClick = onPick))
    }
}

/** A widget card in the picker: its preview, then its name, two lines at most. */
@Composable
private fun PickerCard(label: String, dim: Boolean = false, onPick: () -> Unit, preview: @Composable () -> Unit) {
    Column(Modifier.width(164.dp).clip(RoundedCornerShape(20.dp)).alpha(if (dim) .5f else 1f).clickable(enabled = !dim, onClick = onPick)) {
        preview()
        Text(label, Modifier.padding(6.dp).height(36.dp), style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun Section(name: String, content: LazyListScope.() -> Unit) = Column {
    Text(name, Modifier.padding(start = 24.dp, bottom = 8.dp), style = MaterialTheme.typography.titleMedium)
    LazyRow(contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), content = content)
}

/** What a search matches: an app's own name brings all its widgets, otherwise each widget by its name. */
internal fun <T> matching(groups: List<Pair<String, List<Pair<T, String>>>>, query: String): List<Pair<String, List<Pair<T, String>>>> {
    val q = query.trim()
    if (q.isEmpty()) return groups
    return groups.mapNotNull { (app, list) ->
        if (app.contains(q, ignoreCase = true)) app to list
        else list.filter { it.second.contains(q, ignoreCase = true) }.takeIf { it.isNotEmpty() }?.let { app to it }
    }
}

/**
 * Every widget there is in one place: Zpic's own first, then every app's, the ones that came with the phone included,
 * each under the app it belongs to, with a search over them all.
 */
@Composable
fun WidgetSheet(s: Settings, zpic: List<ZpicWidget>, onDismiss: () -> Unit, onZpic: (ZpicWidget) -> Unit, onPick: (AppWidgetProviderInfo) -> Unit) {
    val context = LocalContext.current
    val pm = context.packageManager
    // From every profile, so the work apps' widgets are here too. Read in the background: it's one system call
    // per widget and per app, too many to make the sheet wait for on the main thread.
    // Null while it loads, so an empty list really means none are installed.
    val loaded by produceState<List<Pair<String, List<Pair<AppWidgetProviderInfo, String>>>>?>(null) { value = withContext(Dispatchers.IO) {
        val manager = AppWidgetManager.getInstance(context)
        val me = android.os.Process.myUserHandle()
        val launcherApps = context.getSystemService(LauncherApps::class.java)
        context.getSystemService(LauncherApps::class.java).profiles.flatMap { user -> runCatching { manager.getInstalledProvidersForProfile(user) }.getOrDefault(emptyList()) }
            .groupBy { p ->
                // From the widget's own app info, which covers work-only apps: looked up by package in the personal
                // profile, those came out as a bare package name.
                val name = runCatching { launcherApps.getApplicationInfo(p.provider.packageName, 0, p.profile).loadLabel(pm).toString() }.getOrNull()?.takeIf { it.isNotBlank() }
                    ?: runCatching { pm.getApplicationLabel(pm.getApplicationInfo(p.provider.packageName, 0)).toString() }.getOrDefault(p.provider.packageName)
                if (p.profile == me) name else "$name (work)"
            }.toSortedMap(String.CASE_INSENSITIVE_ORDER)
            .map { (name, list) -> name to list.map { it to runCatching { it.loadLabel(pm) }.getOrNull().orEmpty() } }
    } }
    var query by rememberSaveable { mutableStateOf("") }
    ModalBottomSheet(onDismiss, sheetState = rememberFullSheetState()) {
        Text("Widgets", Modifier.padding(start = 24.dp, bottom = 4.dp), style = MaterialTheme.typography.headlineSmall)
        Text(
            "Zpic's own, and every app's, including the ones that came with your phone.",
            Modifier.padding(horizontal = 24.dp).padding(bottom = 12.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedTextField(
            query, { query = it }, Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 12.dp),
            placeholder = { Text("Search widgets") }, leadingIcon = { Icon(Icons.Outlined.Search, null) },
            trailingIcon = { if (query.isNotEmpty()) IconButton({ query = "" }) { Icon(Icons.Outlined.Close, "Clear") } },
            singleLine = true, shape = RoundedCornerShape(28.dp),
        )
        val ours = matching(listOf("Zpic" to zpic.map { it to it.title }), query).firstOrNull()?.second.orEmpty()
        val apps = matching(loaded.orEmpty(), query)
        LazyColumn(Modifier.navigationBarsPadding().imePadding(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            if (ours.isNotEmpty()) item(key = "zpic") {
                Section("Zpic") {
                    items(ours, key = { it.first.title }) { (w, _) ->
                        PickerCard(if (w.onHome) "${w.title} \u00b7 on home" else w.title, dim = w.onHome, onPick = { onZpic(w) }) { ZpicPreview(w, s) { onZpic(w) } }
                    }
                }
            }
            if (loaded == null) item(key = "loading") { Text("Loading your apps' widgets\u2026", Modifier.padding(horizontal = 24.dp), color = MaterialTheme.colorScheme.onSurfaceVariant) }
            else if (apps.isEmpty() && (query.isBlank() || ours.isEmpty())) item(key = "none") {
                Text(if (query.isBlank()) "None of your apps has a widget." else "No widget matches \u201c${query.trim()}\u201d.", Modifier.padding(horizontal = 24.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            items(apps, key = { it.first }) { (name, list) ->
                Section(name) {
                    items(list, key = { it.first.provider.flattenToString() + "#" + it.first.profile.hashCode() }) { (p, label) ->
                        PickerCard(label, onPick = { onPick(p) }) { Preview(p) { onPick(p) } }
                    }
                }
            }
        }
    }
}
