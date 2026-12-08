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
import kotlinx.coroutines.launch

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
    w.kind == HomeKind.Search -> DpSize(260.dp, 64.dp)
    w.spanX >= w.spanY * 3 -> DpSize(250.dp, 72.dp)
    w.spanX > w.spanY -> DpSize(220.dp, 120.dp)
    w.spanX * 2 <= w.spanY -> DpSize(110.dp, 170.dp)
    w.spanX == 1 || w.spanY == 1 -> DpSize(110.dp, 110.dp)
    else -> DpSize(170.dp, 170.dp)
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
            in com.zpic.launcher.data.ZPIC_WIDGETS -> {
                val size = previewSize(w)
                FitBox(Modifier.fillMaxSize(), maxScale = 1f, alignX = .5f) {
                    Box(Modifier.size(size)) { BuiltInWidget(HomeCell("preview-${w.title}", w.kind, col = 0, row = 0, style = w.style.orEmpty()), size, Color.White, s, preview = true) }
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
            "Zpic's own fit any size and follow your theme. Apps' widgets keep the sizes their apps allow.",
            Modifier.padding(horizontal = 24.dp).padding(bottom = 12.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        PickerSearchField(query, { query = it }, "Search widgets", Modifier.padding(horizontal = 20.dp).padding(bottom = 16.dp))
        val ours = matching(listOf("Zpic" to zpic.map { it to it.title }), query).firstOrNull()?.second.orEmpty()
        val apps = matching(loaded.orEmpty(), query)
        // Two pages: Zpic's own widgets, and the ones your apps bring. Swipe between them or tap a tab; each tab says
        // how many match while searching, so a match on the other page is never missed.
        val pager = androidx.compose.foundation.pager.rememberPagerState(pageCount = { 2 })
        val scope = androidx.compose.runtime.rememberCoroutineScope()
        val appCount = apps.sumOf { it.second.size }
        val searching = query.isNotBlank()
        androidx.compose.material3.PrimaryTabRow(pager.currentPage, containerColor = androidx.compose.ui.graphics.Color.Transparent) {
            listOf(("Zpic" to ours.size), ("Android" to appCount)).forEachIndexed { i, (name, n) ->
                androidx.compose.material3.Tab(pager.currentPage == i, { scope.launch { pager.animateScrollToPage(i) } },
                    text = { Text(if (searching || (i == 1 && loaded != null)) "$name · $n" else name, style = MaterialTheme.typography.titleSmall) })
            }
        }
        androidx.compose.foundation.pager.HorizontalPager(pager, Modifier.fillMaxSize().padding(top = 12.dp)) { page ->
            // Zpic's own fill their page as a grid of cards; apps' widgets come app by app, a row for each.
            if (page == 0) androidx.compose.foundation.lazy.grid.LazyVerticalGrid(
                androidx.compose.foundation.lazy.grid.GridCells.Adaptive(164.dp), Modifier.fillMaxSize().navigationBarsPadding().imePadding(),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally), verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                if (ours.isEmpty()) item(key = "nozpic", span = { androidx.compose.foundation.lazy.grid.GridItemSpan(maxLineSpan) }) {
                    Text("No Zpic widget matches “${query.trim()}”.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                items(ours.size, key = { ours[it].first.title }) { i ->
                    val w = ours[i].first
                    // Centred in its column: the cards keep one size, and the columns are wider on most screens.
                    Box(Modifier.fillMaxWidth(), Alignment.TopCenter) {
                        PickerCard(if (w.onHome) "${w.title} · on home" else w.title, dim = w.onHome, onPick = { onZpic(w) }) { ZpicPreview(w, s) { onZpic(w) } }
                    }
                }
            } else LazyColumn(Modifier.fillMaxSize().navigationBarsPadding().imePadding(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                run {
                    if (loaded == null) item(key = "loading") { Text("Loading your apps' widgets…", Modifier.padding(horizontal = 24.dp), color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    else if (apps.isEmpty()) item(key = "none") {
                        Text(if (!searching) "None of your apps has a widget." else "No app widget matches “${query.trim()}”.", Modifier.padding(horizontal = 24.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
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
    }
}
