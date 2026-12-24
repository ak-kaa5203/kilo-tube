package com.kilotube.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.OfflinePin
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.kilotube.app.data.FeedStore
import com.kilotube.app.data.MusicPlayerController
import com.kilotube.app.data.MusicTrack
import com.kilotube.app.data.OfflineMusicManager
import com.kilotube.app.data.OfflineTrack
import com.kilotube.app.data.SessionManager
import com.kilotube.app.data.formatBytes
import com.kilotube.app.data.formatDuration
import com.kilotube.app.ui.components.ModePillSwitcher
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MusicScreen(
    onSwitchToVideo: () -> Unit,
    onOpenLogin: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val keyboard = LocalSoftwareKeyboardController.current
    val session by SessionManager.session.collectAsState()
    val musicState by FeedStore.music.collectAsState()
    val playerState by MusicPlayerController.state.collectAsState()
    val offlineTracks by OfflineMusicManager.tracks.collectAsState()
    val downloadingMap by OfflineMusicManager.downloading.collectAsState()
    val downloadErrors by OfflineMusicManager.errors.collectAsState()

    var showClearDialog by remember { mutableStateOf(false) }

    val showingOffline = !musicState.isSearchMode && musicState.selectedMood == FeedStore.MOOD_OFFLINE
    val listState = rememberLazyListState(
        initialFirstVisibleItemIndex = musicState.scrollIndex,
        initialFirstVisibleItemScrollOffset = musicState.scrollOffset
    )

    // Only fetches if current mood/search key is not cached yet
    LaunchedEffect(Unit) {
        FeedStore.ensureMusicLoaded(forceRefresh = false)
    }

    DisposableEffect(listState) {
        onDispose {
            FeedStore.saveMusicScroll(
                listState.firstVisibleItemIndex,
                listState.firstVisibleItemScrollOffset
            )
        }
    }

    // Infinite scroll: load next batch of songs near bottom
    LaunchedEffect(listState) {
        snapshotFlow {
            val info = listState.layoutInfo
            val last = info.visibleItemsInfo.lastOrNull()?.index ?: return@snapshotFlow null
            last to info.totalItemsCount
        }
            .filterNotNull()
            .distinctUntilChanged()
            .collect { (lastVisible, totalCount) ->
                if (totalCount > 0 && lastVisible >= totalCount - 5) {
                    FeedStore.loadMoreMusic()
                }
            }
    }

    fun triggerManualRefresh() {
        if (!showingOffline) {
            FeedStore.ensureMusicLoaded(forceRefresh = true)
            scope.launch { listState.animateScrollToItem(0) }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                ),
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // Tapping the logo triggers explicit refresh + scroll to top
                        Surface(
                            color = MaterialTheme.colorScheme.primary,
                            shape = CircleShape,
                            modifier = Modifier
                                .size(30.dp)
                                .clickable { triggerManualRefresh() }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.MusicNote,
                                    contentDescription = "Refresh musik",
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }

                        ModePillSwitcher(
                            isMusicSelected = true,
                            onSelectVideo = onSwitchToVideo,
                            onSelectMusic = { triggerManualRefresh() }
                        )
                    }
                },
                actions = {
                    if (session.isLoggedIn) {
                        Box(
                            modifier = Modifier
                                .padding(end = 10.dp)
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            if (!session.avatarUrl.isNullOrBlank()) {
                                AsyncImage(
                                    model = session.avatarUrl,
                                    contentDescription = "Akun",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Text(
                                    text = session.accountName.ifBlank { "Y" }.take(1).uppercase(),
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    } else {
                        IconButton(onClick = onOpenLogin) {
                            Icon(Icons.Rounded.AccountCircle, contentDescription = "Login")
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            TextField(
                value = musicState.searchQuery,
                onValueChange = { FeedStore.updateMusicSearchQuery(it) },
                placeholder = { Text("Cari lagu, artis, atau album...") },
                singleLine = true,
                shape = RoundedCornerShape(28.dp),
                colors = TextFieldDefaults.colors(
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant
                ),
                leadingIcon = {
                    Icon(Icons.Rounded.Search, contentDescription = null)
                },
                trailingIcon = {
                    if (musicState.searchQuery.isNotEmpty() || musicState.isSearchMode) {
                        IconButton(onClick = { FeedStore.resetMusicSearch() }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Reset")
                        }
                    }
                },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(
                    onSearch = {
                        keyboard?.hide()
                        FeedStore.searchMusic(musicState.searchQuery)
                    }
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp)
            )

            LazyRow(
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    FilterChip(
                        selected = showingOffline,
                        onClick = { FeedStore.selectMusicMood(FeedStore.MOOD_OFFLINE) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.OfflinePin,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = {
                            Text(
                                if (offlineTracks.isEmpty()) FeedStore.MOOD_OFFLINE
                                else "${FeedStore.MOOD_OFFLINE} (${offlineTracks.size})"
                            )
                        }
                    )
                }

                items(FeedStore.musicMoodQueries) { (label, _) ->
                    FilterChip(
                        selected = !musicState.isSearchMode && musicState.selectedMood == label,
                        onClick = {
                            FeedStore.selectMusicMood(label)
                            scope.launch { listState.scrollToItem(0) }
                        },
                        label = { Text(label) }
                    )
                }
            }

            if (showingOffline) {
                OfflineLibraryView(
                    offlineTracks = offlineTracks,
                    currentTrackUrl = playerState.currentTrack?.url,
                    onPlay = { track, queue ->
                        MusicPlayerController.playTrack(
                            track = track,
                            queue = queue,
                            openFullPlayer = true
                        )
                    },
                    onRemove = { OfflineMusicManager.cancelOrRemove(it) },
                    onClearAll = { showClearDialog = true }
                )
            } else {
                PullToRefreshBox(
                    isRefreshing = musicState.isRefreshing,
                    onRefresh = { FeedStore.ensureMusicLoaded(forceRefresh = true) },
                    modifier = Modifier.fillMaxSize()
                ) {
                    when {
                        musicState.isLoading && musicState.currentTracks.isEmpty() -> {
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    CircularProgressIndicator()
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Text(
                                        text = "Memuat lagu dari YouTube Music...",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        musicState.errorMessage != null && musicState.currentTracks.isEmpty() -> {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(24.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = musicState.errorMessage.orEmpty(),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center
                                    )
                                    Spacer(modifier = Modifier.height(14.dp))
                                    Button(onClick = { FeedStore.ensureMusicLoaded(forceRefresh = true) }) {
                                        Text("Coba lagi")
                                    }
                                }
                            }
                        }

                        else -> {
                            val tracks = musicState.currentTracks
                            LazyColumn(
                                state = listState,
                                contentPadding = PaddingValues(bottom = 16.dp),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                items(tracks, key = { it.url }) { track ->
                                    val isCurrent = playerState.currentTrack?.url == track.url
                                    val isSaved = offlineTracks.any { it.url == track.url }
                                    val dlProgress = downloadingMap[track.url]
                                    val dlError = downloadErrors[track.url]

                                    MusicTrackRow(
                                        track = track,
                                        isPlayingCurrent = isCurrent,
                                        isOfflineSaved = isSaved,
                                        downloadProgress = dlProgress,
                                        downloadError = dlError,
                                        onClick = {
                                            MusicPlayerController.playTrack(
                                                track = track,
                                                queue = tracks,
                                                openFullPlayer = true
                                            )
                                        },
                                        onDownloadClick = {
                                            if (dlProgress != null || isSaved) {
                                                OfflineMusicManager.cancelOrRemove(track.url)
                                            } else {
                                                OfflineMusicManager.downloadTrack(track)
                                            }
                                        }
                                    )
                                }
                                if (musicState.isLoadingMore) {
                                    item {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(vertical = 18.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.5.dp)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            title = { Text("Hapus semua lagu offline?") },
            text = {
                Text(
                    "Semua ${offlineTracks.size} lagu offline (${formatBytes(offlineTracks.sumOf { it.sizeBytes })}) akan dihapus dari penyimpanan HP."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        OfflineMusicManager.clearAll()
                        showClearDialog = false
                    }
                ) {
                    Text("Hapus semua", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) {
                    Text("Batal")
                }
            }
        )
    }
}

@Composable
private fun OfflineLibraryView(
    offlineTracks: List<OfflineTrack>,
    currentTrackUrl: String?,
    onPlay: (MusicTrack, List<MusicTrack>) -> Unit,
    onRemove: (String) -> Unit,
    onClearAll: () -> Unit
) {
    if (offlineTracks.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(28.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    imageVector = Icons.Rounded.Download,
                    contentDescription = null,
                    modifier = Modifier.size(48.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "Belum ada lagu offline",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Tap ikon download di lagu mana saja atau di Full Player untuk menyimpan audio + lirik offline (seperti Spotify).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        }
        return
    }

    val totalBytes = offlineTracks.sumOf { it.sizeBytes }
    val queue = offlineTracks.map { it.toMusicTrack() }

    Column(modifier = Modifier.fillMaxSize()) {
        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 4.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = "${offlineTracks.size} lagu tersimpan",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Terpakai ${formatBytes(totalBytes)} • Audio + Sampul + Lirik",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                TextButton(onClick = onClearAll) {
                    Text("Hapus semua", color = MaterialTheme.colorScheme.error)
                }
            }
        }

        LazyColumn(
            contentPadding = PaddingValues(top = 6.dp, bottom = 16.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            items(offlineTracks, key = { it.url }) { entry ->
                val musicTrack = entry.toMusicTrack()
                val isCurrent = currentTrackUrl == entry.url
                MusicTrackRow(
                    track = musicTrack,
                    isPlayingCurrent = isCurrent,
                    isOfflineSaved = true,
                    downloadProgress = null,
                    downloadError = null,
                    subtitleSuffix = " • ${formatBytes(entry.sizeBytes)}",
                    useTrashIcon = true,
                    onClick = { onPlay(musicTrack, queue) },
                    onDownloadClick = { onRemove(entry.url) }
                )
            }
        }
    }
}

@Composable
private fun MusicTrackRow(
    track: MusicTrack,
    isPlayingCurrent: Boolean,
    isOfflineSaved: Boolean,
    downloadProgress: Float?,
    downloadError: String?,
    subtitleSuffix: String = "",
    useTrashIcon: Boolean = false,
    onClick: () -> Unit,
    onDownloadClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(start = 14.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(54.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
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
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (isPlayingCurrent) {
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
                text = track.title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = if (isPlayingCurrent) FontWeight.Bold else FontWeight.Medium,
                color = if (isPlayingCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (isOfflineSaved) {
                    Icon(
                        imageVector = Icons.Rounded.OfflinePin,
                        contentDescription = null,
                        tint = Color(0xFF4CAF50),
                        modifier = Modifier
                            .size(14.dp)
                            .padding(end = 3.dp)
                    )
                }
                val durationText = formatDuration(track.durationSeconds)
                val sub = buildString {
                    if (downloadError != null) {
                        append(downloadError)
                    } else {
                        append(track.artist)
                        if (durationText.isNotEmpty()) append(" • $durationText")
                        append(subtitleSuffix)
                    }
                }
                Text(
                    text = sub,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (downloadError != null) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        if (downloadProgress != null) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clickable(onClick = onDownloadClick),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(
                    progress = { downloadProgress },
                    modifier = Modifier.size(22.dp),
                    strokeWidth = 2.5.dp
                )
            }
        } else {
            IconButton(onClick = onDownloadClick) {
                Icon(
                    imageVector = when {
                        useTrashIcon -> Icons.Rounded.DeleteOutline
                        isOfflineSaved -> Icons.Rounded.DownloadDone
                        else -> Icons.Rounded.Download
                    },
                    contentDescription = if (isOfflineSaved) "Hapus offline" else "Download offline",
                    tint = when {
                        useTrashIcon -> MaterialTheme.colorScheme.onSurfaceVariant
                        isOfflineSaved -> Color(0xFF4CAF50)
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
            }
        }
    }
}
