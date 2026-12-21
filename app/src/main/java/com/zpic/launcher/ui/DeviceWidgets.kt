package com.zpic.launcher.ui

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Environment
import android.os.StatFs
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import com.zpic.launcher.data.HomeCell
import com.zpic.launcher.system.SystemActions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

// ---------------------------------------------------------------- Storage and memory

/** How full the phone is: storage and memory, each as used / total bytes. */
internal data class DeviceUse(val storageUsed: Long, val storageTotal: Long, val memUsed: Long, val memTotal: Long) {
    val storage get() = if (storageTotal > 0) storageUsed.toFloat() / storageTotal else 0f
    val memory get() = if (memTotal > 0) memUsed.toFloat() / memTotal else 0f
}

internal fun readDeviceUse(context: Context): DeviceUse {
    val fs = runCatching { StatFs(Environment.getDataDirectory().path) }.getOrNull()
    val total = fs?.totalBytes ?: 0L
    val mem = ActivityManager.MemoryInfo().also { context.getSystemService(ActivityManager::class.java)?.getMemoryInfo(it) }
    return DeviceUse(total - (fs?.availableBytes ?: 0L), total, mem.totalMem - mem.availMem, mem.totalMem)
}

/** Bytes as people say them: 41 GB, 3.2 GB, 512 MB. */
internal fun bytesText(b: Long): String {
    val gb = b / 1_000_000_000.0
    return when { gb >= 10 -> "${gb.roundToInt()} GB"; gb >= 1 -> "%.1f GB".format(gb); else -> "${(b / 1_000_000.0).roundToInt()} MB" }
}

/**
 * Storage and memory in two still wavy rings. It reads them when home comes on screen and every half minute while
 * it stays there, and never while home is hidden. A tap opens Android's storage page.
 */
@Composable
fun StorageWidget(cell: HomeCell, ink: Color) {
    val colors = rememberWidgetColors(cell, ink)
    val context = LocalContext.current
    val onScreen = rememberOnScreen()
    val intro = LocalWidgetIntro.current
    var use by remember { mutableStateOf<DeviceUse?>(null) }
    LaunchedEffect(onScreen) {
        while (onScreen) {
            use = withContext(Dispatchers.IO) { readDeviceUse(context) }
            delay(30_000)
        }
    }
    WidgetFrame(cell, colors, onClick = { SystemActions.start(context, Intent(android.provider.Settings.ACTION_INTERNAL_STORAGE_SETTINGS)) }) { ws ->
        val u = use ?: return@WidgetFrame
        val storage by animateFloatAsState(u.storage, LocalMotion.current.settle(), label = "storage")
        val memory by animateFloatAsState(u.memory, LocalMotion.current.settle(), label = "memory")
        @Composable
        fun Meter(m: Modifier, progress: Float, label: String, detail: String, big: Boolean) {
            if (big) Column(m, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(), Alignment.Center) {
                    val side = min(maxWidth, maxHeight)
                    WavyRing({ progress * FastOutSlowInEasing.transform(intro().coerceIn(0f, 1f)) }, colors.accent, colors.track, active = true, still = true, side = side)
                    Text("${(progress * 100).roundToInt()}%", color = colors.content, fontSize = (side.value * .22f).coerceIn(10f, 40f).sp, fontWeight = FontWeight.Medium, maxLines = 1)
                }
                Text(label, color = colors.content, fontSize = ws.text(.075f, 10f, 16f), fontWeight = FontWeight.SemiBold, maxLines = 1)
                if (ws.height > 150.dp) Text(detail, color = colors.muted, fontSize = ws.text(.06f, 9f, 13f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            } else Row(m, verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(ringSide(ws)), Alignment.Center) {
                    WavyRing({ progress * FastOutSlowInEasing.transform(intro().coerceIn(0f, 1f)) }, colors.accent, colors.track, active = true, still = true, side = ringSide(ws))
                }
                Column(Modifier.padding(start = 10.dp)) {
                    Text("$label · ${(progress * 100).roundToInt()}%", color = colors.content, fontSize = ws.textByHeight(.17f, 11f, 18f), fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(detail, color = colors.muted, fontSize = ws.textByHeight(.13f, 9f, 14f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        val sDetail = "${bytesText(u.storageUsed)} of ${bytesText(u.storageTotal)}"
        val mDetail = "${bytesText(u.memUsed)} of ${bytesText(u.memTotal)}"
        when {
            // About an icon's size: storage alone, the one people check.
            ws.tiny -> Meter(Modifier.fillMaxSize(), storage, "Storage", sDetail, big = true)
            ws.slim || ws.wide -> Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                Meter(Modifier.weight(1f), storage, "Storage", sDetail, big = false)
                Meter(Modifier.weight(1f), memory, "Memory", mDetail, big = false)
            }
            ws.height > ws.width * 1.5f -> Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Meter(Modifier.weight(1f).fillMaxWidth(), storage, "Storage", sDetail, big = true)
                Meter(Modifier.weight(1f).fillMaxWidth(), memory, "Memory", mDetail, big = true)
            }
            else -> Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Meter(Modifier.weight(1f).fillMaxSize(), storage, "Storage", sDetail, big = true)
                Meter(Modifier.weight(1f).fillMaxSize(), memory, "Memory", mDetail, big = true)
            }
        }
    }
}

private fun ringSide(ws: WidgetSize): Dp = min(ws.height, 64.dp)

// ---------------------------------------------------------------- Photo

/**
 * A photo you chose, filling the card edge to edge and cropped to it. The photo is read through Android's document
 * picker with a lasting permission, decoded at the card's size on a background thread, and kept only in memory.
 * Empty, a tap picks one; after that, Style has "Change photo".
 */
@Composable
fun PhotoWidget(cell: HomeCell, ink: Color) {
    val colors = rememberWidgetColors(cell, ink)
    val context = LocalContext.current
    val update = LocalWidgetUpdate.current
    val pick = rememberPhotoPicker { uri -> update(cell.id) { it.withOpt("uri", uri.toString()) } }
    val uri = cell.opts["uri"]
    var missing by remember(uri) { mutableStateOf(false) }
    // A photo replaced, or this widget removed: the permission kept for a photo nothing shows any more is given back.
    // Android allows only so many; kept for ever, older photo widgets would end up "Photo not found".
    androidx.compose.runtime.DisposableEffect(uri) { onDispose { releaseUnusedPhotos(context) } }
    // No margin: the photo is the card. A tap picks one while there's none, or while the chosen one can't be read.
    WidgetFrame(cell, colors, onClick = if (uri == null || missing) pick else null, padding = 0f, maxPadding = 0.dp) { ws ->
        val density = LocalDensity.current
        // Decoded to cover the card, in steps of 128 px, so resizing doesn't decode it again at every step.
        fun step(d: Dp) = ((with(density) { d.roundToPx() } + 127) / 128 * 128).coerceIn(128, 2048)
        val tw = step(ws.width); val th = step(ws.height)
        val bitmap by produceState<ImageBitmap?>(null, uri, tw, th) {
            value = if (uri == null) null else withContext(Dispatchers.IO) { decodePhoto(context, uri.toUri(), tw, th) }
            missing = uri != null && value == null
        }
        val shown by animateFloatAsState(if (bitmap != null) 1f else 0f, LocalMotion.current.effects(), label = "photo")
        val b = bitmap
        if (b != null) Image(b, null, Modifier.fillMaxSize().graphicsLayer { alpha = shown }, contentScale = ContentScale.Crop)
        else Column(Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(Icons.Outlined.AddPhotoAlternate, null, Modifier.size(ws.min * .28f), tint = colors.accent)
            if (!ws.tiny) Text(if (uri == null) "Tap to choose a photo" else "Photo not found", color = colors.muted, fontSize = ws.text(.08f, 11f, 15f), textAlign = TextAlign.Center, maxLines = 2)
        }
    }
}

/**
 * Gives back the lasting read permissions of photos no item on home shows any more. Only the photo widget keeps such
 * permissions (see [rememberPhotoPicker]); one still in use is never touched. Off the main thread, a moment later, so
 * the change that prompted it (a new photo, a removed widget) has been saved first.
 */
internal fun releaseUnusedPhotos(context: android.content.Context) {
    val app = context.applicationContext as? com.zpic.launcher.ZpicApp ?: return
    kotlinx.coroutines.CoroutineScope(Dispatchers.IO).launch {
        kotlinx.coroutines.delay(1500)
        val used = runCatching { app.home.items.mapNotNull { it.opts["uri"] }.toSet() }.getOrNull() ?: return@launch
        runCatching {
            val resolver = context.applicationContext.contentResolver
            resolver.persistedUriPermissions.filter { it.isReadPermission && it.uri.toString() !in used }
                .forEach { runCatching { resolver.releasePersistableUriPermission(it.uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) } }
        }
    }
}

/** Opens the document picker for an image and keeps permission to read it. [onPicked] gets the photo. */
@Composable
internal fun rememberPhotoPicker(onPicked: (Uri) -> Unit): () -> Unit {
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching { context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            onPicked(uri)
        }
    }
    return { runCatching { launcher.launch(arrayOf("image/*")) } }
}

/**
 * The photo, scaled down just enough to still cover a [w] by [h] px card when cropped to it: sharp, and never the
 * full camera image in memory.
 */
private fun decodePhoto(context: Context, uri: Uri, w: Int, h: Int): ImageBitmap? = runCatching {
    ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { d, info, _ ->
        val k = maxOf(w.toFloat() / info.size.width, h.toFloat() / info.size.height)
        if (k < 1f) d.setTargetSize((info.size.width * k).roundToInt().coerceAtLeast(1), (info.size.height * k).roundToInt().coerceAtLeast(1))
    }.asImageBitmap()
}.getOrNull()
