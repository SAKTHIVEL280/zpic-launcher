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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * The widget as its app shows it in a picker. Since Android 12 most widgets ship a preview layout rather than
 * an image; it's drawn live, at the widget's own size and scaled to fit, as the system picker does.
 */
@Composable
private fun Preview(p: AppWidgetProviderInfo, onPick: () -> Unit) {
    if (Build.VERSION.SDK_INT >= 31 && p.previewLayout != 0) {
        val density = LocalDensity.current
        Box(Modifier.size(164.dp, 124.dp).clip(RoundedCornerShape(20.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh), Alignment.Center) {
            val w = with(density) { p.minWidth.coerceAtLeast(1).toDp() }; val h = with(density) { p.minHeight.coerceAtLeast(1).toDp() }
            val fit = minOf(148.dp / w, 108.dp / h, 1f)
            AndroidView(
                factory = { c ->
                    AppWidgetHostView(c).apply {
                        setAppWidget(-1, p)
                        // A preview is the widget's own content at its own size: the host's margin, added by
                        // setAppWidget, would squeeze it into 16 dp less and cut off its edges.
                        setPadding(0, 0, 0, 0)
                        updateAppWidget(RemoteViews(p.provider.packageName, p.previewLayout))
                    }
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

/** Every widget, with its preview, under the app it belongs to. */
@Composable
fun WidgetSheet(onDismiss: () -> Unit, onPick: (AppWidgetProviderInfo) -> Unit) {
    val context = LocalContext.current
    val pm = context.packageManager
    // From every profile, so the work apps' widgets are here too. Read in the background: it's one system call
    // per widget and per app, too many to make the sheet wait for on the main thread.
    // Null while it loads, so an empty list really means none are installed.
    val loaded by produceState<List<Pair<String, List<AppWidgetProviderInfo>>>?>(null) { value = withContext(Dispatchers.IO) {
        val manager = AppWidgetManager.getInstance(context)
        val me = android.os.Process.myUserHandle()
        context.getSystemService(LauncherApps::class.java).profiles.flatMap { user -> runCatching { manager.getInstalledProvidersForProfile(user) }.getOrDefault(emptyList()) }
            .groupBy { p ->
                val name = runCatching { pm.getApplicationLabel(pm.getApplicationInfo(p.provider.packageName, 0)).toString() }.getOrDefault(p.provider.packageName)
                if (p.profile == me) name else "$name (work)"
            }.toSortedMap().toList()
    } }
    ModalBottomSheet(onDismiss, sheetState = rememberFullSheetState()) {
        Text("Widgets", Modifier.padding(start = 24.dp, bottom = 4.dp), style = MaterialTheme.typography.headlineSmall)
        // Zpic's own widgets live in the Add sheet; say so here, where people look for them first.
        Text(
            "From your apps. Zpic's own clock, music, battery and date widgets are under Add.",
            Modifier.padding(horizontal = 24.dp).padding(bottom = 12.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        val byApp = loaded.orEmpty()
        if (loaded == null) Text("Loading widgets…", Modifier.padding(24.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
        else if (byApp.isEmpty()) Text("None of your apps has a widget.", Modifier.padding(24.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
        LazyColumn(Modifier.navigationBarsPadding(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            items(byApp, key = { it.first }) { (name, list) ->
                Column {
                    Text(name, Modifier.padding(start = 24.dp, bottom = 8.dp), style = MaterialTheme.typography.titleMedium)
                    LazyRow(contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(list, key = { it.provider.flattenToString() + "#" + it.profile.hashCode() }) { p ->
                            Column(Modifier.width(164.dp).clip(RoundedCornerShape(20.dp)).clickable { onPick(p) }) {
                                Preview(p) { onPick(p) }
                                Text(p.loadLabel(pm), Modifier.padding(6.dp).height(36.dp), style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
        }
    }
}
