package com.zpic.launcher.ui

import android.Manifest
import android.content.Context
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.zpic.launcher.data.HomeCell
import kotlinx.coroutines.delay
import java.io.File
import java.text.DateFormat
import java.util.Date

/*
 * Voice notes: short clips recorded on home, kept in Zpic's own storage (never shared, never online), one folder per
 * note widget. A clip's file is named by when it was made and how long it runs, so listing them reads nothing else.
 */

/** One recorded clip. */
internal data class VoiceClip(val file: File, val at: Long, val length: Long)

/** The clip a file name describes ("<made>_<length ms>.m4a"), or null for anything else in the folder. */
internal fun clipOf(file: File): VoiceClip? {
    val parts = file.nameWithoutExtension.split('_')
    if (file.extension != "m4a" || parts.size != 2) return null
    val at = parts[0].toLongOrNull() ?: return null
    val length = parts[1].toLongOrNull() ?: return null
    return VoiceClip(file, at, length)
}

/** A clip's length as a timer shows it: 0:07, 1:32, 12:05. */
internal fun clipLength(ms: Long): String { val s = (ms / 1000).coerceAtLeast(0); return "${s / 60}:${(s % 60).toString().padStart(2, '0')}" }

private fun folderOf(context: Context, cellId: String) = File(context.filesDir, "voice/${cellId.filter { it.isLetterOrDigit() || it == '-' }}")

internal fun clipsOf(context: Context, cellId: String): List<VoiceClip> =
    folderOf(context, cellId).listFiles().orEmpty().mapNotNull(::clipOf).sortedByDescending { it.at }

/** Deletes the clips of note widgets no longer on home. [live] is every home item's id. */
internal fun pruneVoiceNotes(context: Context, live: Set<String>) {
    val keep = live.map { id -> id.filter { it.isLetterOrDigit() || it == '-' } }.toSet()
    File(context.filesDir, "voice").listFiles().orEmpty().filter { it.isDirectory && it.name !in keep }.forEach { it.deleteRecursively() }
}

/** The one recording and the one playback Zpic runs at a time, whichever voice note started them. */
private object Voice {
    var recorder: MediaRecorder? = null
    var recording by mutableStateOf<String?>(null)
    var started by mutableLongStateOf(0L)
    private var file: File? = null

    var player: MediaPlayer? = null
    var playing by mutableStateOf<File?>(null)

    private var appContext: Context? = null

    /** Lists change when a clip is saved or deleted. */
    var version by mutableLongStateOf(0L)

    fun record(context: Context, cellId: String): Boolean {
        stop(); stopPlaying()
        val dir = folderOf(context, cellId).apply { mkdirs() }
        val f = File(dir, "recording.tmp")
        val r = if (Build.VERSION.SDK_INT >= 31) MediaRecorder(context) else @Suppress("DEPRECATION") MediaRecorder()
        return runCatching {
            r.setAudioSource(MediaRecorder.AudioSource.MIC)
            r.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            r.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            r.setAudioEncodingBitRate(96_000); r.setAudioSamplingRate(44_100)
            // Ten minutes at most: a note, not a lecture.
            r.setMaxDuration(10 * 60_000)
            r.setOnInfoListener { _, what, _ -> if (what == MediaRecorder.MEDIA_RECORDER_INFO_MAX_DURATION_REACHED) stop() }
            // A call or another app taking the microphone: stop and keep what there is, rather than show "Recording" over
            // silence.
            r.setOnErrorListener { _, _, _ -> stop() }
            r.setOutputFile(f.path)
            r.prepare(); r.start()
            recorder = r; file = f; recording = cellId; started = System.currentTimeMillis(); appContext = context.applicationContext
        }.onFailure { runCatching { r.release() }; f.delete() }.isSuccess
    }

    /** Stops recording and keeps the clip, unless it's too short to be anything. */
    fun stop() {
        val r = recorder ?: return
        val f = file
        val length = System.currentTimeMillis() - started
        val ok = runCatching { r.stop() }.isSuccess
        runCatching { r.release() }
        recorder = null; file = null; recording = null
        if (f != null) {
            if (ok && length >= 700) f.renameTo(File(f.parentFile, "${started}_$length.m4a")) else f.delete()
            // Said, not lost in silence: a take long enough to matter that couldn't be finished.
            if (!ok && length >= 700) appContext?.let { com.zpic.launcher.system.SystemActions.toast(it, "That recording couldn't be saved") }
        }
        version++
    }

    fun play(clip: VoiceClip, context: Context) {
        stopPlaying()
        val p = MediaPlayer()
        runCatching {
            p.setDataSource(clip.file.path)
            p.setOnCompletionListener { stopPlaying() }
            p.prepare(); p.start()
            player = p; playing = clip.file
        }.onFailure { runCatching { p.release() }; com.zpic.launcher.system.SystemActions.toast(context, "That clip can't be played") }
    }

    fun stopPlaying() {
        player?.let { runCatching { it.stop() }; runCatching { it.release() } }
        player = null; playing = null
    }

    fun delete(clip: VoiceClip) {
        if (playing == clip.file) stopPlaying()
        clip.file.delete(); version++
    }
}

/**
 * The Voice design of the note widget: a record button and the clips made with it, newest first, each with play and
 * delete (tapped twice, so a stray tap can't lose one). Recording asks for the microphone the first time. A launcher
 * can't use the microphone once it's behind an app, so leaving home stops the recording and keeps what was said.
 */
@Composable
fun VoiceNoteWidget(cell: HomeCell, ink: Color) {
    val colors = rememberWidgetColors(cell, ink)
    val context = LocalContext.current
    val onScreen = rememberOnScreen()
    val mine = Voice.recording == cell.id
    val clips = remember(Voice.version, cell.id) { clipsOf(context, cell.id) }
    var elapsed by remember { mutableLongStateOf(0L) }
    LaunchedEffect(mine) { while (mine) { elapsed = System.currentTimeMillis() - Voice.started; delay(250) } }
    LaunchedEffect(onScreen) { if (!onScreen) { if (Voice.recording == cell.id) Voice.stop(); Voice.stopPlaying() } }
    DisposableEffect(cell.id) { onDispose { if (Voice.recording == cell.id) Voice.stop() } }
    // Refused for good, the next tap opens Zpic's page in Android's settings where the microphone can be allowed: a toast
    // alone told the user to allow it but never where.
    val askMic = rememberPermissionAsk(Manifest.permission.RECORD_AUDIO) { granted ->
        if (granted) Voice.record(context, cell.id) else com.zpic.launcher.system.SystemActions.toast(context, "Zpic needs the microphone to record")
    }
    val toggle = {
        when {
            mine -> Voice.stop()
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == android.content.pm.PackageManager.PERMISSION_GRANTED -> { Voice.record(context, cell.id) }
            else -> askMic()
        }
        Unit
    }
    var confirming by remember { mutableStateOf<File?>(null) }
    LaunchedEffect(confirming) { if (confirming != null) { delay(3000); confirming = null } }
    WidgetFrame(cell, colors, padding = .08f) { ws ->
        @Composable
        fun RecordButton(side: Dp) {
            val on by animateFloatAsState(if (mine) 1f else 0f, LocalMotion.current.settle(), label = "rec")
            Box(Modifier.size(side).clip(CircleShape).background(if (mine) colors.alert else colors.accent).widgetTap(toggle), Alignment.Center) {
                Icon(if (mine) Icons.Outlined.Stop else Icons.Outlined.Mic, if (mine) "Stop recording" else "Record", Modifier.size(side * .5f).graphicsLayer { rotationZ = on * 90f },
                    tint = if (mine) Color.White else colors.onAccent)
            }
        }
        if (ws.tiny) { Box(Modifier.fillMaxSize(), Alignment.Center) { RecordButton(ws.min * .8f) }; return@WidgetFrame }
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                RecordButton(minOf(ws.height * .45f, 52.dp).coerceAtLeast(32.dp))
                Column(Modifier.padding(start = 10.dp)) {
                    Text(if (mine) "Recording ${clipLength(elapsed)}" else "Voice notes", color = colors.content, fontSize = ws.text(.085f, 12f, 18f), fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(if (mine) "Tap to stop" else if (clips.isEmpty()) "Tap the mic to record" else "${clips.size} ${if (clips.size == 1) "clip" else "clips"}",
                        color = colors.muted, fontSize = ws.text(.065f, 9f, 13f), maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
            val rows = ((ws.height.value - 64f) / 34f).toInt().coerceAtLeast(0)
            val time = remember { DateFormat.getTimeInstance(DateFormat.SHORT) }
            clips.take(rows).forEach { c ->
                val playingThis = Voice.playing == c.file
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(colors.soft).widgetTap { if (playingThis) Voice.stopPlaying() else Voice.play(c, context) }.padding(start = 8.dp, end = 2.dp, top = 2.dp, bottom = 2.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Icon(if (playingThis) Icons.Outlined.Stop else Icons.Outlined.PlayArrow, if (playingThis) "Stop" else "Play", Modifier.size(18.dp), tint = colors.accent)
                    Text(time.format(Date(c.at)), Modifier.weight(1f).padding(start = 6.dp), color = colors.content, fontSize = ws.text(.06f, 10f, 14f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(clipLength(c.length), color = colors.muted, fontSize = ws.text(.055f, 9f, 13f))
                    val asking = confirming == c.file
                    // A full finger's width, so a tap meant for delete doesn't play the clip instead.
                    Box(Modifier.padding(start = 4.dp).size(36.dp).clip(CircleShape).background(if (asking) colors.alert else Color.Transparent)
                        .widgetTap { if (asking) { Voice.delete(c); confirming = null } else confirming = c.file }, Alignment.Center) {
                        Icon(Icons.Outlined.Delete, if (asking) "Tap again to delete" else "Delete", Modifier.size(16.dp), tint = if (asking) Color.White else colors.muted)
                    }
                }
            }
            if (clips.size > rows && rows > 0) Text("+${clips.size - rows} more", color = colors.muted, fontSize = ws.text(.055f, 9f, 12f))
        }
    }
}
