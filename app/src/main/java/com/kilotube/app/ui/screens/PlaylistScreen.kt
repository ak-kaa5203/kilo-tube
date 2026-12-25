package com.kilotube.app.ui.screens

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.OutlinedButton
import androidx.compose.foundation.layout.width
import com.kilotube.app.data.VideoPlayerController
import com.kilotube.app.ui.components.ChompCatMood
import com.kilotube.app.ui.components.FekaMascot
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kilotube.app.data.InnerTubeClient
import com.kilotube.app.data.LibraryStore
import com.kilotube.app.data.LocalAppStrings
import com.kilotube.app.data.PlaylistPrivacy
import com.kilotube.app.data.SessionManager
import com.kilotube.app.data.VideoCardItem
import com.kilotube.app.data.YouTubeExtrasApi
import com.kilotube.app.ui.components.AnimatedPopIcon
import com.kilotube.app.ui.components.AnimatedRefreshIcon
import com.kilotube.app.ui.components.CompactVideoRow
import com.kilotube.app.ui.components.DeletePlaylistConfirmDialog
import com.kilotube.app.ui.components.PlaylistFormDialog
import com.kilotube.app.ui.components.SaveToPlaylistSheet
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlaylistScreen(
    playlistId: String,
    playlistTitle: String,
    onBack: () -> Unit,
    onVideoClick: (VideoCardItem) -> Unit
) {
    val s = LocalAppStrings.current
    val scope = rememberCoroutineScope()
    val session by SessionManager.session.collectAsState()
    val libState by LibraryStore.state.collectAsState()
    val listState = rememberLazyListState()
    val snackbarHostState = remember { SnackbarHostState() }

    val cleanId = remember(playlistId) { playlistId.removePrefix("VL") }
    val isSystemPlaylist = cleanId == "WL" || cleanId == "LL" || cleanId == "HL"
    val storedPlaylist = remember(libState.playlists, cleanId) {
        libState.playlists.firstOrNull { it.cleanId == cleanId }
    }

    var currentTitle by remember(playlistId) { mutableStateOf(playlistTitle) }
    var currentPrivacy by remember(playlistId, storedPlaylist?.privacy) {
        mutableStateOf(storedPlaylist?.privacy ?: PlaylistPrivacy.PRIVATE)
    }

    var videos by remember(playlistId) { mutableStateOf<List<VideoCardItem>>(emptyList()) }
    var nextToken by remember(playlistId) { mutableStateOf<String?>(null) }
    var isLoading by remember(playlistId) { mutableStateOf(true) }
    var isRefreshing by remember(playlistId) { mutableStateOf(false) }
    var isLoadingMore by remember(playlistId) { mutableStateOf(false) }
    var errorMessage by remember(playlistId) { mutableStateOf<String?>(null) }
    var reloadNonce by remember(playlistId) { mutableIntStateOf(0) }

    var showHeaderMenu by remember { mutableStateOf(false) }
    var showEditDialog by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var dialogBusy by remember { mutableStateOf(false) }
    var dialogError by remember { mutableStateOf<String?>(null) }
    var menuVideo by remember { mutableStateOf<VideoCardItem?>(null) }
    var saveVideoTarget by remember { mutableStateOf<VideoCardItem?>(null) }

    fun showToast(msg: String) {
        scope.launch { snackbarHostState.showSnackbar(msg) }
    }

    LaunchedEffect(playlistId, session.cookies, reloadNonce) {
        if (!session.isLoggedIn) {
            isLoading = false
            isRefreshing = false
            errorMessage = "Silakan login untuk membuka playlist ini."
            return@LaunchedEffect
        }
        val hasItems = videos.isNotEmpty()
        isLoading = !hasItems
        isRefreshing = hasItems
        errorMessage = null
        InnerTubeClient.fetchPlaylistVideos(session, playlistId, continuationToken = null)
            .onSuccess { page ->
                videos = page.items
                nextToken = page.continuationToken
                isLoading = false
                isRefreshing = false
            }
            .onFailure { err ->
                errorMessage = err.localizedMessage ?: "Gagal memuat playlist"
                isLoading = false
                isRefreshing = false
            }
    }

    LaunchedEffect(listState, nextToken, isLoadingMore, session) {
        snapshotFlow {
            val info = listState.layoutInfo
            val last = info.visibleItemsInfo.lastOrNull()?.index ?: return@snapshotFlow null
            last to info.totalItemsCount
        }
            .filterNotNull()
            .distinctUntilChanged()
            .collect { (lastVisible, totalCount) ->
                val token = nextToken ?: return@collect
                if (!isLoadingMore && totalCount > 0 && lastVisible >= totalCount - 4) {
                    isLoadingMore = true
                    scope.launch {
                        InnerTubeClient.fetchPlaylistVideos(session, playlistId, continuationToken = token)
                            .onSuccess { page ->
                                videos = (videos + page.items).distinctBy { it.url }
                                nextToken = page.continuationToken
                                isLoadingMore = false
                            }
                            .onFailure {
                                isLoadingMore = false
                            }
                    }
                }
            }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                ),
                title = {
                    Column {
                        Text(
                            text = currentTitle.ifBlank { "Playlist" },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            fontWeight = FontWeight.SemiBold
                        )
                        if (videos.isNotEmpty()) {
                            Text(
                                text = "${videos.size} ${s.videoCountSuffix}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        AnimatedPopIcon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = s.back,
                            size = 22.dp
                        )
                    }
                },
                actions = {
                    IconButton(onClick = { reloadNonce++ }) {
                        AnimatedRefreshIcon(
                            isSpinning = isLoading || isRefreshing,
                            contentDescription = s.refresh,
                            size = 22.dp
                        )
                    }
                    if (!isSystemPlaylist && session.isLoggedIn) {
                        Box {
                            IconButton(onClick = { showHeaderMenu = true }) {
                                Icon(
                                    imageVector = Icons.Rounded.MoreVert,
                                    contentDescription = "Kelola playlist"
                                )
                            }
                            DropdownMenu(
                                expanded = showHeaderMenu,
                                onDismissRequest = { showHeaderMenu = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Edit nama & privasi") },
                                    leadingIcon = { Icon(Icons.Rounded.Edit, null) },
                                    onClick = {
                                        showHeaderMenu = false
                                        dialogError = null
                                        showEditDialog = true
                                    }
                                )
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = "Hapus playlist",
                                            color = MaterialTheme.colorScheme.error
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(Icons.Rounded.Delete, null, tint = MaterialTheme.colorScheme.error)
                                    },
                                    onClick = {
                                        showHeaderMenu = false
                                        dialogError = null
                                        showDeleteDialog = true
                                    }
                                )
                            }
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = { reloadNonce++ },
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when {
                isLoading && videos.isEmpty() -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        FekaMascot(size = 82.dp, mood = ChompCatMood.LOADING)
                    }
                }

                errorMessage != null && videos.isEmpty() -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = errorMessage.orEmpty(),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Button(onClick = { reloadNonce++ }) {
                                Text("Coba lagi")
                            }
                        }
                    }
                }

                videos.isEmpty() -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(
                            text = "Playlist ini masih kosong.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                else -> {
                    LazyColumn(
                        state = listState,
                        contentPadding = PaddingValues(top = 6.dp, bottom = 24.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        item {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Button(
                                    onClick = { VideoPlayerController.openQueue(videos, startIndex = 0, shuffle = false) },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(s.play)
                                }
                                OutlinedButton(
                                    onClick = { VideoPlayerController.openQueue(videos, startIndex = 0, shuffle = true) },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Rounded.Shuffle, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Acak")
                                }
                            }
                        }
                        items(videos, key = { it.url }) { item ->
                            CompactVideoRow(
                                item = item,
                                onClick = { onVideoClick(item) },
                                trailingAction = {
                                    IconButton(
                                        onClick = { menuVideo = item },
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.MoreVert,
                                            contentDescription = "Opsi video",
                                            modifier = Modifier.size(18.dp),
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            )
                        }
                        if (isLoadingMore) {
                            item {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 20.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    CircularProgressIndicator(modifier = Modifier.size(26.dp), strokeWidth = 2.5.dp)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showEditDialog) {
        PlaylistFormDialog(
            dialogTitle = "Edit Playlist",
            confirmLabel = "Simpan",
            initialTitle = currentTitle,
            initialPrivacy = currentPrivacy,
            showDescription = false,
            isBusy = dialogBusy,
            errorText = dialogError,
            onDismiss = { if (!dialogBusy) showEditDialog = false },
            onConfirm = { newTitle, _, newPrivacy ->
                dialogBusy = true
                dialogError = null
                scope.launch {
                    LibraryStore.editPlaylist(session, cleanId, newTitle, null, newPrivacy)
                        .onSuccess {
                            currentTitle = newTitle
                            currentPrivacy = newPrivacy
                            dialogBusy = false
                            showEditDialog = false
                            showToast("Playlist diperbarui")
                        }
                        .onFailure { err ->
                            dialogBusy = false
                            dialogError = err.localizedMessage ?: "Gagal mengedit playlist"
                        }
                }
            }
        )
    }

    if (showDeleteDialog) {
        DeletePlaylistConfirmDialog(
            playlistTitle = currentTitle,
            isBusy = dialogBusy,
            errorText = dialogError,
            onDismiss = { if (!dialogBusy) showDeleteDialog = false },
            onConfirm = {
                dialogBusy = true
                dialogError = null
                scope.launch {
                    LibraryStore.deletePlaylist(session, cleanId)
                        .onSuccess {
                            dialogBusy = false
                            showDeleteDialog = false
                            onBack()
                        }
                        .onFailure { err ->
                            dialogBusy = false
                            dialogError = err.localizedMessage ?: "Gagal menghapus playlist"
                        }
                }
            }
        )
    }

    menuVideo?.let { target ->
        val canRemove = cleanId != "LL" && cleanId != "HL"
        ModalBottomSheet(onDismissRequest = { menuVideo = null }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 24.dp)
            ) {
                Text(
                    text = target.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            menuVideo = null
                            saveVideoTarget = target
                        }
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Icon(Icons.AutoMirrored.Rounded.PlaylistAdd, contentDescription = null)
                    Text("Simpan ke playlist lain...", style = MaterialTheme.typography.bodyLarge)
                }
                if (canRemove) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                menuVideo = null
                                val vid = YouTubeExtrasApi.extractVideoId(target.url) ?: return@clickable
                                scope.launch {
                                    InnerTubeClient.removeVideoFromPlaylist(session, cleanId, vid, target.setVideoId)
                                        .onSuccess {
                                            videos = videos.filterNot { it.url == target.url }
                                            showToast("Video dihapus dari playlist")
                                        }
                                        .onFailure { err ->
                                            showToast(err.localizedMessage ?: "Gagal menghapus video")
                                        }
                                }
                            }
                            .padding(horizontal = 20.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Icon(Icons.Rounded.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                        Text(
                            text = "Hapus dari playlist",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }
    }

    saveVideoTarget?.let { target ->
        val vid = YouTubeExtrasApi.extractVideoId(target.url)
        if (!vid.isNullOrBlank()) {
            SaveToPlaylistSheet(
                videoId = vid,
                videoTitle = target.title,
                onDismiss = { saveVideoTarget = null },
                onFeedback = { showToast(it) }
            )
        } else {
            saveVideoTarget = null
        }
    }
}
