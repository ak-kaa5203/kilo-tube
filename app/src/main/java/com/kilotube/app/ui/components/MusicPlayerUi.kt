package com.kilotube.app.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.media3.common.Player
import coil3.compose.AsyncImage
import com.kilotube.app.data.MusicPlayerController
import com.kilotube.app.data.MusicPlayerState
import com.kilotube.app.data.OfflineMusicManager
import com.kilotube.app.data.formatDuration
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import com.kilotube.app.data.LyricLine
import com.kilotube.app.data.LyricsSource

@Composable
fun MusicMiniPlayer(
    state: MusicPlayerState,
    onExpand: () -> Unit,
    modifier: Modifier = Modifier
) {
    val track = state.currentTrack ?: return
    val progress = if (state.durationMs > 0L) {
        (state.positionMs.toFloat() / state.durationMs.toFloat()).coerceIn(0f, 1f)
    } else 0f

    Surface(
        tonalElevation = 6.dp,
        shadowElevation = 4.dp,
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp),
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onExpand)
    ) {
        Column {
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.5.dp),
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceVariant
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.background),
                    contentAlignment = Alignment.Center
                ) {
                    if (!track.artworkUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = track.artworkUrl,
                            contentDescription = track.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.MusicNote,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = track.title,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (state.isLoadingTrack) "Memuat audio..." else track.artist,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (state.isLoadingTrack || state.isBuffering) {
                    CircularProgressIndicator(
                        modifier = Modifier
                            .padding(horizontal = 10.dp)
                            .size(22.dp),
                        strokeWidth = 2.5.dp
                    )
                } else {
                    IconButton(onClick = { MusicPlayerController.togglePlayPause() }) {
                        Icon(
                            imageVector = if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (state.isPlaying) "Jeda" else "Putar"
                        )
                    }
                }

                IconButton(onClick = { MusicPlayerController.playNext() }) {
                    Icon(
                        imageVector = Icons.Rounded.SkipNext,
                        contentDescription = "Berikutnya"
                    )
                }

                IconButton(onClick = { MusicPlayerController.stopAndDismiss() }) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Tutup"
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FullMusicPlayerSheet(
    state: MusicPlayerState,
    onCollapse: () -> Unit
) {
    val track = state.currentTrack ?: return
    val offlineTracks by OfflineMusicManager.tracks.collectAsState()
    val downloadingMap by OfflineMusicManager.downloading.collectAsState()
    val isOfflineSaved = offlineTracks.any { it.url == track.url }
    val downloadProgress = downloadingMap[track.url]
    var showLyrics by remember { mutableStateOf(false) }
    var showQueueSheet by remember { mutableStateOf(false) }
    var isDraggingSlider by remember { mutableStateOf(false) }
    var sliderValue by remember { mutableFloatStateOf(0f) }

    BackHandler { onCollapse() }

    val durationFloat = state.durationMs.coerceAtLeast(1L).toFloat()
    val displayedPosition = if (isDraggingSlider) {
        (sliderValue * durationFloat).toLong()
    } else {
        state.positionMs
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Soft blurred artwork backdrop
        if (!track.artworkUrl.isNullOrBlank()) {
            AsyncImage(
                model = track.artworkUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .blur(64.dp)
                    .alpha(0.35f)
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color(0xAA0E0E14),
                            Color(0xE80E0E14),
                            Color(0xFF0E0E14)
                        )
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(onClick = onCollapse) {
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowDown,
                        contentDescription = "Tutup player",
                        tint = Color.White,
                        modifier = Modifier.size(30.dp)
                    )
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "NOW PLAYING",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xCCFFFFFF)
                    )
                    if (state.isPlayingOffline) {
                        Text(
                            text = "Offline • 0 KB kuota",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFF81C784)
                        )
                    } else if (state.bitrateKbps > 0) {
                        Text(
                            text = "${state.bitrateKbps} kbps • Audio-only",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0x99FFFFFF)
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (downloadProgress != null) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clickable { OfflineMusicManager.cancelOrRemove(track.url) },
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(
                                progress = { downloadProgress },
                                color = MaterialTheme.colorScheme.primary,
                                strokeWidth = 2.5.dp,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    } else {
                        IconButton(
                            onClick = {
                                if (isOfflineSaved) {
                                    OfflineMusicManager.cancelOrRemove(track.url)
                                } else {
                                    OfflineMusicManager.downloadTrack(track)
                                }
                            }
                        ) {
                            Icon(
                                imageVector = if (isOfflineSaved) {
                                    Icons.Rounded.DownloadDone
                                } else {
                                    Icons.Rounded.Download
                                },
                                contentDescription = if (isOfflineSaved) "Hapus offline" else "Simpan offline",
                                tint = if (isOfflineSaved) Color(0xFF81C784) else Color.White
                            )
                        }
                    }

                    IconButton(onClick = { showQueueSheet = true }) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.QueueMusic,
                            contentDescription = "Antrean",
                            tint = Color.White
                        )
                    }
                }
            }

            // Toggle Artwork / Lyrics
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                FilterChip(
                    selected = !showLyrics,
                    onClick = { showLyrics = false },
                    label = { Text("Sampul") },
                    leadingIcon = {
                        Icon(Icons.Rounded.MusicNote, null, modifier = Modifier.size(16.dp))
                    }
                )
                FilterChip(
                    selected = showLyrics,
                    onClick = { showLyrics = true },
                    label = { Text("Lirik") },
                    leadingIcon = {
                        Icon(Icons.Rounded.Lyrics, null, modifier = Modifier.size(16.dp))
                    }
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Main center area: Album art or synced lyrics
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                if (!showLyrics) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.88f)
                            .aspectRatio(1f)
                            .clip(RoundedCornerShape(24.dp))
                            .background(Color(0xFF1F1F28)),
                        contentAlignment = Alignment.Center
                    ) {
                        if (!track.artworkUrl.isNullOrBlank()) {
                            AsyncImage(
                                model = track.artworkUrl,
                                contentDescription = track.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.MusicNote,
                                contentDescription = null,
                                tint = Color(0x88FFFFFF),
                                modifier = Modifier.size(72.dp)
                            )
                        }
                    }
                } else {
                    LyricsPanel(state = state)
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Track title & artist
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = track.title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = state.errorMessage ?: track.artist,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (state.errorMessage != null) MaterialTheme.colorScheme.error else Color(0xBBFFFFFF),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Seek slider
            val normalizedPos = if (isDraggingSlider) {
                sliderValue
            } else {
                (state.positionMs.toFloat() / durationFloat).coerceIn(0f, 1f)
            }
            Slider(
                value = normalizedPos,
                onValueChange = { value ->
                    isDraggingSlider = true
                    sliderValue = value
                },
                onValueChangeFinished = {
                    val targetMs = (sliderValue * durationFloat).toLong()
                    MusicPlayerController.seekTo(targetMs)
                    isDraggingSlider = false
                },
                modifier = Modifier.fillMaxWidth()
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = formatDuration(displayedPosition / 1000L).ifEmpty { "0:00" },
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xAAFFFFFF)
                )
                Text(
                    text = formatDuration(state.durationMs / 1000L).ifEmpty { "0:00" },
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xAAFFFFFF)
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Playback controls
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 24.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { MusicPlayerController.toggleShuffle() }) {
                    Icon(
                        imageVector = Icons.Rounded.Shuffle,
                        contentDescription = "Acak",
                        tint = if (state.shuffleEnabled) MaterialTheme.colorScheme.primary else Color(0xAAFFFFFF)
                    )
                }

                IconButton(
                    onClick = { MusicPlayerController.playPrevious() },
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SkipPrevious,
                        contentDescription = "Sebelumnya",
                        tint = Color.White,
                        modifier = Modifier.size(36.dp)
                    )
                }

                FilledIconButton(
                    onClick = { MusicPlayerController.togglePlayPause() },
                    modifier = Modifier.size(72.dp),
                    shape = CircleShape
                ) {
                    if (state.isLoadingTrack || state.isBuffering) {
                        CircularProgressIndicator(
                            color = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(30.dp),
                            strokeWidth = 3.dp
                        )
                    } else {
                        Icon(
                            imageVector = if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (state.isPlaying) "Jeda" else "Putar",
                            modifier = Modifier.size(38.dp)
                        )
                    }
                }

                IconButton(
                    onClick = { MusicPlayerController.playNext() },
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SkipNext,
                        contentDescription = "Berikutnya",
                        tint = Color.White,
                        modifier = Modifier.size(36.dp)
                    )
                }

                IconButton(onClick = { MusicPlayerController.cycleRepeatMode() }) {
                    val icon = if (state.repeatMode == Player.REPEAT_MODE_ONE) {
                        Icons.Rounded.RepeatOne
                    } else {
                        Icons.Rounded.Repeat
                    }
                    val tint = if (state.repeatMode != Player.REPEAT_MODE_OFF) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        Color(0xAAFFFFFF)
                    }
                    Icon(imageVector = icon, contentDescription = "Ulangi", tint = tint)
                }
            }
        }
    }

    if (showQueueSheet) {
        ModalBottomSheet(onDismissRequest = { showQueueSheet = false }) {
            Column(modifier = Modifier.padding(bottom = 24.dp)) {
                Text(
                    text = "Antrean Berikutnya (${state.queue.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
                LazyColumn(
                    contentPadding = PaddingValues(vertical = 8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    itemsIndexed(state.queue) { index, item ->
                        val isCurrent = index == state.currentIndex
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    MusicPlayerController.playTrack(item, state.queue, openFullPlayer = true)
                                    showQueueSheet = false
                                }
                                .padding(horizontal = 20.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant),
                                contentAlignment = Alignment.Center
                            ) {
                                if (!item.artworkUrl.isNullOrBlank()) {
                                    AsyncImage(
                                        model = item.artworkUrl,
                                        contentDescription = item.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                                if (isCurrent) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(Color(0x88000000)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.GraphicEq,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = item.artist,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            val dur = formatDuration(item.durationSeconds)
                            if (dur.isNotEmpty()) {
                                Text(
                                    text = dur,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LyricsPanel(state: MusicPlayerState) {
    when {
        state.isLoadingLyrics -> {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                CircularProgressIndicator(color = Color.White)
                Spacer(modifier = Modifier.height(10.dp))
                Text("Mencari lirik (Better Lyrics)...", color = Color(0xAAFFFFFF))
            }
        }
        state.lyrics == null -> {
            Text(
                text = "Lirik belum tersedia untuk lagu ini.",
                color = Color(0xAAFFFFFF),
                textAlign = TextAlign.Center
            )
        }
        state.lyrics.syncedLines.isNotEmpty() -> {
            val lines = state.lyrics.syncedLines
            val activeIndex = lines.indexOfLast { it.timestampMs <= state.positionMs }.coerceAtLeast(0)
            val listState = rememberLazyListState()

            LaunchedEffect(activeIndex) {
                listState.animateScrollToItem((activeIndex - 2).coerceAtLeast(0))
            }

            Column(modifier = Modifier.fillMaxSize()) {
                // Source pill badge
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp),
                    horizontalArrangement = Arrangement.Center
                ) {
                    Surface(
                        color = Color(0x28FFFFFF),
                        shape = RoundedCornerShape(50)
                    ) {
                        Text(
                            text = state.lyrics.source.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xDDFFFFFF),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }

                LazyColumn(
                    state = listState,
                    contentPadding = PaddingValues(vertical = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    itemsIndexed(lines) { index, line ->
                        val isActive = index == activeIndex
                        val isPast = index < activeIndex
                        val scale by animateFloatAsState(
                            targetValue = if (isActive) 1.04f else 1.0f,
                            label = "lyricScale"
                        )

                        BetterLyricLineView(
                            line = line,
                            positionMs = state.positionMs,
                            isActive = isActive,
                            isPast = isPast,
                            modifier = Modifier
                                .fillMaxWidth()
                                .graphicsLayer {
                                    scaleX = scale
                                    scaleY = scale
                                    transformOrigin = TransformOrigin(0f, 0.5f)
                                }
                                .clickable { MusicPlayerController.seekTo(line.timestampMs) }
                                .padding(horizontal = 10.dp)
                        )
                    }
                }
            }
        }
        !state.lyrics.plainText.isNullOrBlank() -> {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(vertical = 12.dp, horizontal = 8.dp)
            ) {
                Surface(
                    color = Color(0x28FFFFFF),
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.padding(bottom = 14.dp)
                ) {
                    Text(
                        text = state.lyrics.source.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xDDFFFFFF),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
                Text(
                    text = state.lyrics.plainText,
                    style = MaterialTheme.typography.bodyLarge,
                    color = Color(0xEEFFFFFF)
                )
            }
        }
    }
}

@Composable
private fun BetterLyricLineView(
    line: LyricLine,
    positionMs: Long,
    isActive: Boolean,
    isPast: Boolean,
    modifier: Modifier = Modifier
) {
    val style = if (isActive) {
        MaterialTheme.typography.headlineSmall
    } else {
        MaterialTheme.typography.titleLarge
    }

    if (line.words.isNotEmpty() && isActive) {
        val annotated = buildAnnotatedString {
            line.words.forEachIndexed { idx, word ->
                val wordColor = when {
                    positionMs >= word.endMs -> Color.White
                    positionMs >= word.startMs -> {
                        val frac = ((positionMs - word.startMs).toFloat() /
                            (word.endMs - word.startMs).coerceAtLeast(1L).toFloat()).coerceIn(0f, 1f)
                        Color.White.copy(alpha = 0.45f + 0.55f * frac)
                    }
                    else -> Color.White.copy(alpha = 0.35f)
                }
                withStyle(
                    SpanStyle(
                        color = wordColor,
                        fontWeight = FontWeight.ExtraBold
                    )
                ) {
                    append(word.text)
                }
                if (idx < line.words.lastIndex && word.trailingSpace) {
                    append(" ")
                }
            }
        }
        Text(
            text = annotated,
            style = style,
            modifier = modifier
        )
    } else {
        val color = when {
            isActive -> Color.White
            isPast -> Color.White.copy(alpha = 0.32f)
            else -> Color.White.copy(alpha = 0.45f)
        }
        Text(
            text = line.text,
            style = style,
            fontWeight = if (isActive) FontWeight.ExtraBold else FontWeight.SemiBold,
            color = color,
            modifier = modifier
        )
    }
}
