package com.classiceditor.app

import android.content.ContentValues
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.MediaStore
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.Transformer
import androidx.media3.ui.PlayerView
import java.io.File

private val Screen = Color(0xFF101114)
private val Panel = Color(0xFF1B1D22)
private val Accent = Color(0xFF20C7B5)
private val Muted = Color(0xFF969BA5)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { ClassicEditorApp() }
    }
}

@Composable
fun ClassicEditorApp() {
    val context = androidx.compose.ui.platform.LocalContext.current
    var videoUri by remember { mutableStateOf<Uri?>(null) }
    var audioUri by remember { mutableStateOf<Uri?>(null) }
    var player by remember { mutableStateOf<ExoPlayer?>(null) }
    var durationMs by remember { mutableLongStateOf(0L) }
    var positionMs by remember { mutableLongStateOf(0L) }
    var trimStart by remember { mutableLongStateOf(0L) }
    var trimEnd by remember { mutableLongStateOf(0L) }
    var cutPoints by remember { mutableStateOf(listOf<Long>()) }
    var exporting by remember { mutableStateOf(false) }
    var exportStatus by remember { mutableStateOf("Ready") }
    var selectedTool by remember { mutableStateOf("Media") }
    var overlayText by remember { mutableStateOf("") }
    var showTextDialog by remember { mutableStateOf(false) }
    var playbackSpeed by remember { mutableFloatStateOf(1f) }

    val videoPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            try { context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) } catch (_: Exception) {}
            videoUri = uri
            cutPoints = emptyList()
            player?.release()
            player = ExoPlayer.Builder(context).build().also {
                it.setMediaItem(MediaItem.fromUri(uri))
                it.prepare()
                it.setPlaybackSpeed(playbackSpeed)
                it.addListener(object : Player.Listener {
                    override fun onPlaybackStateChanged(state: Int) {
                        if (state == Player.STATE_READY) {
                            val d = it.duration.coerceAtLeast(0L)
                            durationMs = d
                            trimStart = 0L
                            trimEnd = d
                        }
                    }
                })
            }
        }
    }
    val audioPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            try { context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) } catch (_: Exception) {}
            audioUri = uri
            Toast.makeText(context, "Audio selected. Audio mixing is coming in a later build.", Toast.LENGTH_LONG).show()
        }
    }

    DisposableEffect(Unit) { onDispose { player?.release() } }

    fun splitAtPlayhead() {
        val p = player?.currentPosition ?: positionMs
        if (p > trimStart && p < trimEnd && cutPoints.none { kotlin.math.abs(it-p) < 250 }) {
            cutPoints = (cutPoints + p).sorted()
            Toast.makeText(context, "Split marker added at ${timeLabel(p)}", Toast.LENGTH_SHORT).show()
        } else {
            Toast.makeText(context, "Move the playhead inside the selected clip first.", Toast.LENGTH_SHORT).show()
        }
    }

    fun exportTrim() {
        val source = videoUri ?: return
        if (trimEnd <= trimStart) {
            Toast.makeText(context, "Choose a valid trim range.", Toast.LENGTH_SHORT).show()
            return
        }
        exporting = true
        exportStatus = "Preparing export…"
        val output = File(context.cacheDir, "classic_editor_${System.currentTimeMillis()}.mp4")
        val clippedItem = MediaItem.Builder()
            .setUri(source)
            .setClippingConfiguration(
                MediaItem.ClippingConfiguration.Builder()
                    .setStartPositionMs(trimStart)
                    .setEndPositionMs(trimEnd)
                    .build()
            ).build()
        val transformer = Transformer.Builder(context).addListener(object : Transformer.Listener {
            override fun onCompleted(composition: androidx.media3.transformer.Composition, exportResult: ExportResult) {
                try {
                    val values = ContentValues().apply {
                        put(MediaStore.Video.Media.DISPLAY_NAME, "ClassicEditor_${System.currentTimeMillis()}.mp4")
                        put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                        put(MediaStore.Video.Media.RELATIVE_PATH, "Movies/ClassicEditor")
                    }
                    val dest = context.contentResolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
                    if (dest != null) {
                        context.contentResolver.openOutputStream(dest)?.use { out -> output.inputStream().use { it.copyTo(out) } }
                        exportStatus = "Export complete — saved in Movies/ClassicEditor"
                        Toast.makeText(context, exportStatus, Toast.LENGTH_LONG).show()
                    } else {
                        exportStatus = "Export finished, but could not save to gallery."
                    }
                } catch (e: Exception) {
                    exportStatus = "Save failed: ${e.message ?: "unknown error"}"
                } finally {
                    output.delete()
                    exporting = false
                }
            }
            override fun onError(composition: androidx.media3.transformer.Composition, exportResult: ExportResult, exportException: ExportException) {
                exporting = false
                exportStatus = "Export failed: ${exportException.message ?: "unsupported media"}"
                output.delete()
                Toast.makeText(context, exportStatus, Toast.LENGTH_LONG).show()
            }
        }).build()
        exportStatus = "Exporting trimmed video…"
        transformer.start(EditedMediaItem.Builder(clippedItem).build(), output.absolutePath)
    }

    MaterialTheme(colorScheme = darkColorScheme(background = Screen, surface = Panel, primary = Accent)) {
        Column(Modifier.fillMaxSize().background(Screen).padding(10.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Column {
                    Text("CLASSIC EDITOR", color = Accent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Text("Untitled Project", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                }
                Button(onClick = { if (videoUri != null && !exporting) exportTrim() },
                    enabled = videoUri != null && !exporting,
                    colors = ButtonDefaults.buttonColors(containerColor = Accent, disabledContainerColor = Color.DarkGray)) {
                    if (exporting) CircularProgressIndicator(Modifier.size(16.dp), color = Color.Black, strokeWidth = 2.dp)
                    else Text("Export", color = Color.Black, fontWeight = FontWeight.Bold)
                }
            }
            Spacer(Modifier.height(9.dp))
            Box(Modifier.fillMaxWidth().weight(1.1f).background(Color.Black, RoundedCornerShape(8.dp)), contentAlignment = Alignment.Center) {
                if (videoUri == null) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Default.VideoLibrary, null, tint = Muted, modifier = Modifier.size(42.dp))
                        Text("Preview Window", color = Color.White, fontWeight = FontWeight.SemiBold)
                        Text("Import a video to begin", color = Muted, fontSize = 12.sp)
                        Button(onClick = { videoPicker.launch(arrayOf("video/*")) }, colors = ButtonDefaults.buttonColors(containerColor = Accent)) {
                            Text("＋ Add Video", color = Color.Black)
                        }
                    }
                } else {
                    AndroidView(factory = { ctx -> PlayerView(ctx).apply { this.player = player; useController = true } },
                        update = { it.player = player }, modifier = Modifier.fillMaxSize())
                    if (overlayText.isNotBlank()) {
                        Text(
                            text = overlayText,
                            color = Color.White,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.align(Alignment.TopCenter).padding(18.dp)
                                .background(Color.Black.copy(alpha = 0.55f), RoundedCornerShape(6.dp))
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
            }
            Row(Modifier.fillMaxWidth().padding(vertical = 7.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                IconButton(onClick = { player?.let { if (it.isPlaying) it.pause() else it.play() } },
                    modifier = Modifier.size(44.dp).background(Accent, CircleShape)) {
                    Icon(if (player?.isPlaying == true) Icons.Default.Pause else Icons.Default.PlayArrow, null, tint = Color.Black)
                }
                Spacer(Modifier.width(14.dp))
                Text("${timeLabel(player?.currentPosition ?: positionMs)} / ${timeLabel(durationMs)}", color = Muted, fontSize = 12.sp)
            }
            Column(Modifier.fillMaxWidth().weight(1f).background(Panel, RoundedCornerShape(8.dp)).padding(10.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("TIMELINE", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Text(timeLabel(player?.currentPosition ?: 0L), color = Accent, fontSize = 12.sp)
                }
                Spacer(Modifier.height(7.dp))
                TrackRow("VIDEO", "Main clip", Accent)
                TrackRow("AUDIO", if (audioUri == null) "+ Add audio" else "Audio selected", Color(0xFFB58AE8))
                TrackRow("TEXT", if (overlayText.isBlank()) "＋ Add preview text" else overlayText, Color(0xFFE5B85C))
                if (cutPoints.isNotEmpty()) {
                    Text("Split markers: " + cutPoints.joinToString { timeLabel(it) }, color = Accent, fontSize = 10.sp)
                }
                Spacer(Modifier.height(7.dp))
                Text("PLAYBACK SPEED", color = Muted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(0.5f, 1f, 1.5f, 2f).forEach { speed ->
                        FilterChip(
                            selected = playbackSpeed == speed,
                            onClick = {
                                playbackSpeed = speed
                                player?.setPlaybackSpeed(speed)
                            },
                            label = { Text("${speed}x", fontSize = 10.sp) }
                        )
                    }
                }
                Spacer(Modifier.height(7.dp))
                Text("TRIM RANGE", color = Muted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                Text("Start: ${timeLabel(trimStart)}", color = Color.White, fontSize = 11.sp)
                Slider(value = trimStart.toFloat(), onValueChange = { trimStart = it.toLong().coerceAtMost(trimEnd-1) },
                    valueRange = 0f..durationMs.coerceAtLeast(1L).toFloat(), enabled = durationMs > 1L,
                    colors = SliderDefaults.colors(thumbColor = Accent, activeTrackColor = Accent))
                Text("End: ${timeLabel(trimEnd)}", color = Color.White, fontSize = 11.sp)
                Slider(value = trimEnd.toFloat(), onValueChange = { trimEnd = it.toLong().coerceAtLeast(trimStart+1).coerceAtMost(durationMs) },
                    valueRange = 1f..durationMs.coerceAtLeast(1L).toFloat(), enabled = durationMs > 1L,
                    colors = SliderDefaults.colors(thumbColor = Accent, activeTrackColor = Accent))
                Text(exportStatus, color = if (exportStatus.startsWith("Export failed")) Color(0xFFFF8A80) else Muted, fontSize = 10.sp)
            }
            Spacer(Modifier.height(7.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                ToolButton(Modifier.weight(1f), "Media", Icons.Default.VideoLibrary, selectedTool == "Media") { selectedTool = "Media"; videoPicker.launch(arrayOf("video/*")) }
                ToolButton(Modifier.weight(1f), "Audio", Icons.Default.MusicNote, selectedTool == "Audio") { selectedTool = "Audio"; audioPicker.launch(arrayOf("audio/*")) }
                ToolButton(Modifier.weight(1f), "Split", Icons.Default.ContentCut, selectedTool == "Split") { selectedTool = "Split"; splitAtPlayhead() }
                ToolButton(Modifier.weight(1f), "Trim", Icons.Default.Tune, selectedTool == "Trim") { selectedTool = "Trim"; Toast.makeText(context, "Adjust the Start and End sliders above.", Toast.LENGTH_SHORT).show() }
                ToolButton(Modifier.weight(1f), "Text", Icons.Default.TextFields, selectedTool == "Text") { selectedTool = "Text"; showTextDialog = true }
            }
            Text("v0.4 • Trim/export • Preview text layer • Playback speed preview",
                color = Muted, fontSize = 9.sp, modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 5.dp))
        }
        if (showTextDialog) {
            AlertDialog(
                onDismissRequest = { showTextDialog = false },
                title = { Text("Preview text layer") },
                text = {
                    OutlinedTextField(
                        value = overlayText,
                        onValueChange = { overlayText = it },
                        label = { Text("Text shown over preview") },
                        singleLine = false
                    )
                },
                confirmButton = {
                    TextButton(onClick = { showTextDialog = false }) { Text("Done") }
                },
                dismissButton = {
                    TextButton(onClick = { overlayText = ""; showTextDialog = false }) { Text("Clear") }
                }
            )
        }
    }
}

@Composable
private fun TrackRow(label: String, content: String, tint: Color) {
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = Muted, fontSize = 9.sp, modifier = Modifier.width(48.dp))
        Box(Modifier.weight(1f).height(25.dp).background(Color(0xFF2A2D34), RoundedCornerShape(4.dp))
            .border(1.dp, tint.copy(alpha = 0.7f), RoundedCornerShape(4.dp)).padding(horizontal = 8.dp),
            contentAlignment = Alignment.CenterStart) {
            Text(content, color = Color.White, fontSize = 10.sp)
        }
    }
}

@Composable
private fun ToolButton(modifier: Modifier, label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, active: Boolean, onClick: () -> Unit) {
    Column(modifier.background(if (active) Color(0xFF263D3B) else Panel, RoundedCornerShape(7.dp))
        .clickable(onClick = onClick).padding(vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(icon, null, tint = if (active) Accent else Color.White)
        Text(label, color = if (active) Accent else Color.White, fontSize = 10.sp)
    }
}

private fun timeLabel(ms: Long): String {
    val safe = ms.coerceAtLeast(0L)
    val total = safe / 1000
    return "%02d:%02d".format(total / 60, total % 60)
}
