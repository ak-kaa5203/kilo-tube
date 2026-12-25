package com.kilotube.app.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.kilotube.app.data.CreatorToolsManager
import com.kilotube.app.data.VideoDetail
import com.kilotube.app.data.VideoStreamOption
import kotlinx.coroutines.launch

/**
 * Content Creator Clip & Download Modal Sheet:
 * - Download Video (1080p/720p/360p) or Audio (M4A) straight to Downloads/FekaTube/
 * - Lossless In/Out MP4 Clip Trimmer (MediaExtractor + MediaMuxer, zero FFmpeg bloat!)
 * - Save High-Res Thumbnail PNG to Pictures/FekaTube/
 * - Copy exact timestamp share link (youtu.be/<id>?t=<sec>)
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CreatorClipSheet(
    title: String,
    videoUrl: String,
    thumbnailUrl: String?,
    detail: VideoDetail,
    currentPositionMs: Long,
    durationMs: Long,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Unduh, 1 = Potong Klip
    val maxMs = durationMs.coerceAtLeast(10_000L)
    var clipStartMs by remember { mutableLongStateOf(currentPositionMs.coerceIn(0L, (maxMs - 1000L).coerceAtLeast(0L))) }
    var clipEndMs by remember { mutableLongStateOf((clipStartMs + 15_000L).coerceAtMost(maxMs)) }

    val audioUrl = detail.audioTracks.firstOrNull { it.isOriginal && !it.isDubbed }?.url
        ?: detail.audioTracks.firstOrNull { !it.isDubbed }?.url
        ?: detail.audioTracks.firstOrNull()?.url

    // Distinct download presets prioritizing crisp MP4 muxed or adaptive HD
    val downloadOptions = remember(detail) {
        val opts = mutableListOf<Pair<String, VideoStreamOption>>()
        listOf(1080, 720, 480, 360).forEach { target ->
            val best = detail.streamOptions.firstOrNull { !it.isMuxed && com.kilotube.app.data.ShortsMediaCache.effectiveQuality(it) == target }
                ?: detail.streamOptions.firstOrNull { it.isMuxed && com.kilotube.app.data.ShortsMediaCache.effectiveQuality(it) == target }
            if (best != null) {
                val suffix = if (best.isMuxed) "Cepat" else "HD"
                opts.add("${target}p ($suffix)" to best)
            }
        }
        if (opts.isEmpty()) {
            detail.streamOptions.firstOrNull()?.let { opts.add("${it.height}p" to it) }
        }
        opts
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.ContentCut, contentDescription = null, modifier = Modifier.size(22.dp))
                Text(
                    text = "Creator Tools • Klip & Unduh",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }

            // Tab switcher
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    leadingIcon = { Icon(Icons.Rounded.Download, null, Modifier.size(16.dp)) },
                    label = { Text("Unduh") }
                )
                FilterChip(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    leadingIcon = { Icon(Icons.Rounded.ContentCut, null, Modifier.size(16.dp)) },
                    label = { Text("Potong Klip") }
                )
            }

            if (selectedTab == 0) {
                Text(
                    text = "Pilih Kualitas Video / Audio",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    downloadOptions.forEach { (label, opt) ->
                        Button(
                            onClick = {
                                CreatorToolsManager.startDownload(context, title, opt, audioUrl, audioOnly = false)
                                Toast.makeText(context, "Mengunduh $label di notifikasi...", Toast.LENGTH_SHORT).show()
                                onDismiss()
                            },
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Rounded.Download, null, Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(label)
                        }
                    }

                    val fallbackAudioOpt = detail.streamOptions.firstOrNull()
                    if (fallbackAudioOpt != null && (!audioUrl.isNullOrBlank() || fallbackAudioOpt.isMuxed)) {
                        OutlinedButton(
                            onClick = {
                                CreatorToolsManager.startDownload(context, title, fallbackAudioOpt, audioUrl, audioOnly = true)
                                Toast.makeText(context, "Mengunduh Audio M4A...", Toast.LENGTH_SHORT).show()
                                onDismiss()
                            },
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Rounded.MusicNote, null, Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Audio M4A")
                        }
                    }
                }

                HorizontalDivider()

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    if (!thumbnailUrl.isNullOrBlank()) {
                        OutlinedButton(
                            onClick = {
                                scope.launch {
                                    CreatorToolsManager.saveThumbnailImage(context, title, thumbnailUrl)
                                        .onSuccess { path ->
                                            Toast.makeText(context, "Tersimpan: $path", Toast.LENGTH_SHORT).show()
                                        }
                                        .onFailure {
                                            Toast.makeText(context, "Gagal simpan thumbnail", Toast.LENGTH_SHORT).show()
                                        }
                                }
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.Image, null, Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Thumbnail")
                        }
                    }

                    OutlinedButton(
                        onClick = {
                            val tsUrl = CreatorToolsManager.buildTimestampUrl(videoUrl, currentPositionMs)
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("FekaTube Timestamp", tsUrl))
                            Toast.makeText(context, "Link disalin: $tsUrl", Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Link, null, Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Link ${CreatorToolsManager.formatMs(currentPositionMs)}")
                    }
                }
            } else {
                // Tab 1: Lossless In/Out MP4 Clip Trimmer
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Rentang: ${CreatorToolsManager.formatMs(clipStartMs)} → ${CreatorToolsManager.formatMs(clipEndMs)}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${((clipEndMs - clipStartMs) / 1000L).coerceAtLeast(1L)}s",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { clipStartMs = (clipStartMs - 1000L).coerceAtLeast(0L) },
                                modifier = Modifier.weight(1f)
                            ) { Text("-1s Awal") }
                            Button(
                                onClick = {
                                    clipStartMs = currentPositionMs.coerceIn(0L, (maxMs - 1000L).coerceAtLeast(0L))
                                    if (clipEndMs <= clipStartMs + 1000L) {
                                        clipEndMs = (clipStartMs + 10_000L).coerceAtMost(maxMs)
                                    }
                                },
                                modifier = Modifier.weight(1.4f)
                            ) { Text("Awal (${CreatorToolsManager.formatMs(currentPositionMs)})") }
                            OutlinedButton(
                                onClick = { clipStartMs = (clipStartMs + 1000L).coerceAtMost((clipEndMs - 1000L).coerceAtLeast(0L)) },
                                modifier = Modifier.weight(1f)
                            ) { Text("+1s") }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { clipEndMs = (clipEndMs - 1000L).coerceAtLeast(clipStartMs + 1000L) },
                                modifier = Modifier.weight(1f)
                            ) { Text("-1s Akhir") }
                            Button(
                                onClick = {
                                    clipEndMs = currentPositionMs.coerceIn(clipStartMs + 1000L, maxMs)
                                },
                                modifier = Modifier.weight(1.4f)
                            ) { Text("Akhir (${CreatorToolsManager.formatMs(currentPositionMs)})") }
                            OutlinedButton(
                                onClick = { clipEndMs = (clipEndMs + 1000L).coerceAtMost(maxMs) },
                                modifier = Modifier.weight(1f)
                            ) { Text("+1s") }
                        }
                    }
                }

                val clipSourceOpt = downloadOptions.firstOrNull { it.second.isMuxed }?.second
                    ?: downloadOptions.firstOrNull { it.first.startsWith("720p") }?.second
                    ?: downloadOptions.firstOrNull()?.second

                if (clipSourceOpt != null) {
                    Button(
                        onClick = {
                            CreatorToolsManager.startExportClip(
                                context = context,
                                title = title,
                                option = clipSourceOpt,
                                audioUrl = audioUrl,
                                startMs = clipStartMs,
                                endMs = clipEndMs
                            )
                            Toast.makeText(
                                context,
                                "Memotong klip ${CreatorToolsManager.formatMs(clipStartMs)}–${CreatorToolsManager.formatMs(clipEndMs)}...",
                                Toast.LENGTH_SHORT
                            ).show()
                            onDismiss()
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Rounded.ContentCut, null, Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Export Klip MP4 (Lossless)")
                    }
                    Text(
                        text = "Disimpan di Downloads/FekaTube/ — dipotong lokal dengan MediaMuxer tanpa render ulang.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
