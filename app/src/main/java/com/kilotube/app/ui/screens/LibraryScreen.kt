package com.kilotube.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import com.kilotube.app.ui.theme.KiloMotion
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PlayCircleOutline
import androidx.compose.material.icons.rounded.Subscriptions
import androidx.compose.ui.platform.LocalContext
import com.kilotube.app.data.OfflineDownloadsManager
import com.kilotube.app.data.OfflineMediaItem
import com.kilotube.app.data.VideoPlayerController
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material.icons.rounded.WatchLater
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.kilotube.app.data.AppLanguageManager
import com.kilotube.app.data.InnerTubeClient
import com.kilotube.app.data.LibraryStore
import com.kilotube.app.data.LibraryTab
import com.kilotube.app.data.LocalAppStrings
import com.kilotube.app.data.PlaylistCardItem
import com.kilotube.app.data.SessionManager
import com.kilotube.app.data.VideoCardItem
import com.kilotube.app.data.YouTubeExtrasApi
import com.kilotube.app.data.localizedLabel
import com.kilotube.app.ui.components.AnimatedGearIcon
import com.kilotube.app.ui.components.AnimatedLanguageIcon
import com.kilotube.app.ui.components.AnimatedLockIcon
import com.kilotube.app.ui.components.AnimatedPlusIcon
import com.kilotube.app.ui.components.AnimatedPopIcon
import com.kilotube.app.ui.components.AnimatedRefreshIcon
import com.kilotube.app.ui.components.AppSettingsSheet
import com.kilotube.app.ui.components.CompactVideoRow
import com.kilotube.app.ui.components.DeletePlaylistConfirmDialog
import com.kilotube.app.ui.components.LanguagePickerSheet
import com.kilotube.app.ui.components.PlaylistFormDialog
import com.kilotube.app.ui.components.SaveToPlaylistSheet
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(
    onBack: () -> Unit,
    onOpenLogin: () -> Unit,
    onOpenPlaylist: (PlaylistCardItem) -> Unit,
    onVideoClick: (VideoCardItem) -> Unit
) {
    val s = LocalAppStrings.current
    val scope = rememberCoroutineScope()
    val session by SessionManager.session.collectAsState()
    val libState by LibraryStore.state.collectAsState()
    val currentLang by AppLanguageManager.language.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }

    // Management dialogs/sheets state
    var showCreateDialog by remember { mutableStateOf(false) }
    var showLanguageSheet by remember { mutableStateOf(false) }
    var showAppSettingsSheet by remember { mutableStateOf(false) }
    var editingPlaylist by remember { mutableStateOf<PlaylistCardItem?>(null) }
    var deletingPlaylist by remember { mutableStateOf<PlaylistCardItem?>(null) }
    var menuPlaylist by remember { mutableStateOf<PlaylistCardItem?>(null) }
    var menuVideo by remember { mutableStateOf<VideoCardItem?>(null) }
    var saveVideoTarget by remember { mutableStateOf<VideoCardItem?>(null) }
    var dialogBusy by remember { mutableStateOf(false) }
    var dialogError by remember { mutableStateOf<String?>(null) }

    val context = LocalContext.current
    var offlineItems by remember { mutableStateOf<List<OfflineMediaItem>>(emptyList()) }
    var offlineLoading by remember { mutableStateOf(false) }

    fun refreshOffline() {
        scope.launch {
            offlineLoading = true
            offlineItems = OfflineDownloadsManager.listDownloads(context)
            offlineLoading = false
        }
    }

    LaunchedEffect(libState.selectedTab) {
        if (libState.selectedTab == LibraryTab.DOWNLOADS) {
            refreshOffline()
        }
    }

    // Per-tab independent scroll state so switching tabs never jumps scroll
    val listState = key(libState.selectedTab) { rememberLazyListState() }
    val fabExpanded by remember(listState) {
        derivedStateOf { listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset < 40 }
    }

    fun showToast(msg: String) {
        scope.launch { snackbarHostState.showSnackbar(msg) }
    }

    LaunchedEffect(session.isLoggedIn, session.cookies) {
        LibraryStore.syncAuthState(session)
        if (session.isLoggedIn) {
            LibraryStore.ensureLoaded(session, forceRefresh = false)
            if (session.accountEmail.isBlank() || session.accountName.isBlank()) {
                InnerTubeClient.fetchAccountProfile(session)
                    .onSuccess { profile ->
                        SessionManager.updateProfile(
                            name = profile.name,
                            handle = profile.handle,
                            email = profile.email,
                            avatarUrl = profile.avatarUrl
                        )
                    }
            }
        }
    }

    LaunchedEffect(listState, session, libState.selectedTab) {
        snapshotFlow {
            val info = listState.layoutInfo
            val last = info.visibleItemsInfo.lastOrNull()?.index ?: return@snapshotFlow null
            last to info.totalItemsCount
        }
            .filterNotNull()
            .distinctUntilChanged()
            .collect { (lastVisible, totalCount) ->
                if (totalCount > 0 && lastVisible >= totalCount - 4 && libState.canLoadMore) {
                    LibraryStore.loadMore(session)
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
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AnimatedPopIcon(
                            imageVector = Icons.Rounded.VideoLibrary,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            trigger = libState.selectedTab,
                            active = true,
                            size = 22.dp
                        )
                        Text(
                            text = s.library,
                            fontWeight = FontWeight.Bold
                        )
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
                    IconButton(onClick = { showAppSettingsSheet = true }) {
                        AnimatedGearIcon(
                            rotated = showAppSettingsSheet,
                            contentDescription = s.appSettings,
                            size = 21.dp
                        )
                    }
                    IconButton(onClick = { showLanguageSheet = true }) {
                        AnimatedLanguageIcon(
                            trigger = currentLang,
                            contentDescription = s.language,
                            size = 21.dp
                        )
                    }
                    if (session.isLoggedIn) {
                        IconButton(
                            onClick = { LibraryStore.ensureLoaded(session, forceRefresh = true) }
                        ) {
                            AnimatedRefreshIcon(
                                isSpinning = libState.isLoading || libState.isRefreshing,
                                contentDescription = s.refresh,
                                size = 22.dp
                            )
                        }
                    }
                }
            )
        },
        floatingActionButton = {
            AnimatedVisibility(
                visible = session.isLoggedIn && libState.selectedTab == LibraryTab.PLAYLISTS,
                enter = fadeIn(tween(340, easing = KiloMotion.Enter)) +
                    scaleIn(tween(380, easing = KiloMotion.Enter), initialScale = 0.85f),
                exit = fadeOut(tween(260, easing = KiloMotion.Exit)) +
                    scaleOut(tween(300, easing = KiloMotion.Exit), targetScale = 0.85f)
            ) {
                ExtendedFloatingActionButton(
                    expanded = fabExpanded,
                    onClick = {
                        dialogError = null
                        showCreateDialog = true
                    },
                    icon = {
                        AnimatedPlusIcon(
                            contentDescription = null,
                            rotated = showCreateDialog,
                            size = 22.dp
                        )
                    },
                    text = { Text(s.newPlaylist, fontWeight = FontWeight.SemiBold) }
                )
            }
        }
    ) { innerPadding ->
        if (!session.isLoggedIn) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    AnimatedPopIcon(
                        imageVector = Icons.Rounded.VideoLibrary,
                        contentDescription = null,
                        size = 58.dp,
                        tint = MaterialTheme.colorScheme.primary,
                        active = true
                    )
                    Text(
                        text = s.loginLibraryTitle,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = s.loginLibraryDesc,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Button(onClick = onOpenLogin) {
                        AnimatedPopIcon(
                            imageVector = Icons.Rounded.AccountCircle,
                            contentDescription = null,
                            size = 18.dp
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(s.loginGoogle)
                    }
                }
            }
            return@Scaffold
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Compact Connected Account Card with subtle border + quick loaded stats
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp)
            ) {
                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            if (!session.avatarUrl.isNullOrBlank()) {
                                AsyncImage(
                                    model = session.avatarUrl,
                                    contentDescription = session.accountName,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Text(
                                    text = session.accountName.ifBlank { "Y" }.take(1).uppercase(),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(12.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = session.accountName.ifBlank { "YouTube" },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val accountSub = session.accountEmail.ifBlank { session.accountHandle }
                            if (accountSub.isNotBlank()) {
                                Text(
                                    text = accountSub,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        IconButton(onClick = onOpenLogin) {
                            AnimatedPopIcon(
                                imageVector = Icons.Rounded.SwapHoriz,
                                contentDescription = s.switchAccount,
                                size = 20.dp
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            AnimatedLockIcon(size = 12.dp, tint = MaterialTheme.colorScheme.primary)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = s.connectedToLibrary,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }

                        val statParts = buildList {
                            if (LibraryTab.PLAYLISTS in libState.loadedTabs) add("${libState.playlists.size} ${s.libPlaylists}")
                            if (LibraryTab.WATCH_LATER in libState.loadedTabs) add("${libState.videosByTab[LibraryTab.WATCH_LATER]?.size ?: 0} WL")
                        }
                        if (statParts.isNotEmpty()) {
                            Text(
                                text = statParts.joinToString(" • "),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Library tabs with animated icons
            LazyRow(
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(LibraryTab.entries) { tab ->
                    val selected = libState.selectedTab == tab
                    val icon = when (tab) {
                        LibraryTab.HISTORY -> Icons.Rounded.History
                        LibraryTab.WATCH_LATER -> Icons.Rounded.WatchLater
                        LibraryTab.LIKED -> Icons.Rounded.ThumbUp
                        LibraryTab.PLAYLISTS -> Icons.AutoMirrored.Rounded.PlaylistPlay
                        LibraryTab.SUBSCRIPTIONS -> Icons.Rounded.Subscriptions
                        LibraryTab.DOWNLOADS -> Icons.Rounded.DownloadDone
                    }
                    FilterChip(
                        selected = selected,
                        onClick = { LibraryStore.selectTab(tab, session) },
                        leadingIcon = {
                            AnimatedPopIcon(
                                imageVector = icon,
                                contentDescription = null,
                                size = 16.dp,
                                trigger = if (selected) tab else null,
                                active = selected
                            )
                        },
                        label = {
                            Text(
                                text = tab.localizedLabel(s),
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                            )
                        }
                    )
                }
            }

            PullToRefreshBox(
                isRefreshing = if (libState.selectedTab == LibraryTab.DOWNLOADS) offlineLoading else libState.isRefreshing,
                onRefresh = {
                    if (libState.selectedTab == LibraryTab.DOWNLOADS) {
                        refreshOffline()
                    } else {
                        LibraryStore.ensureLoaded(session, forceRefresh = true)
                    }
                },
                modifier = Modifier.fillMaxSize()
            ) {
                val isDownloadsTab = libState.selectedTab == LibraryTab.DOWNLOADS
                val isPlaylistTab = libState.selectedTab == LibraryTab.PLAYLISTS
                val isEmpty = when {
                    isDownloadsTab -> offlineItems.isEmpty()
                    isPlaylistTab -> libState.playlists.isEmpty()
                    else -> libState.currentVideos.isEmpty()
                }

                when {
                    isDownloadsTab && offlineLoading && isEmpty -> {
                        LibraryShimmerSkeleton()
                    }

                    isDownloadsTab && isEmpty -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DownloadDone,
                                    contentDescription = null,
                                    modifier = Modifier.size(48.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = when (currentLang.code) {
                                        "en" -> "No offline files yet"
                                        "ja" -> "オフラインファイルはまだありません"
                                        else -> "Belum ada file offline"
                                    },
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = when (currentLang.code) {
                                        "en" -> "Download videos or audio from the Player to watch offline."
                                        "ja" -> "プレーヤーからダウンロードするとオフラインで再生できます。"
                                        else -> "Unduh video atau audio dari Player untuk memutarnya tanpa internet."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }

                    isDownloadsTab -> {
                        LazyColumn(
                            contentPadding = PaddingValues(top = 6.dp, bottom = 84.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(offlineItems, key = { it.id }) { dl ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { VideoPlayerController.openLocalMedia(dl) }
                                        .padding(horizontal = 16.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.size(48.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = if (dl.isAudio) Icons.Rounded.AudioFile else Icons.Rounded.PlayCircleOutline,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(26.dp)
                                            )
                                        }
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = dl.title,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${if (dl.isAudio) "Audio" else "Video"} • ${OfflineDownloadsManager.formatBytes(dl.sizeBytes)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            scope.launch {
                                                val ok = OfflineDownloadsManager.deleteDownload(context, dl)
                                                if (ok) {
                                                    offlineItems = offlineItems.filterNot { it.id == dl.id }
                                                    snackbarHostState.showSnackbar("File dihapus")
                                                } else {
                                                    snackbarHostState.showSnackbar("Gagal menghapus file")
                                                }
                                            }
                                        }
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Delete,
                                            contentDescription = "Hapus",
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                    }
                                }
                            }
                        }
                    }

                    libState.isLoading && isEmpty -> {
                        LibraryShimmerSkeleton()
                    }

                    libState.currentError != null && isEmpty -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = s.loadFailedTitle,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = libState.currentError.orEmpty(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(16.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Button(onClick = { LibraryStore.ensureLoaded(session, forceRefresh = true) }) {
                                        Text(s.retry)
                                    }
                                    OutlinedButton(onClick = onOpenLogin) {
                                        Text(s.relogin)
                                    }
                                }
                            }
                        }
                    }

                    isEmpty -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = "${s.emptyLibraryPrefix} ${libState.selectedTab.localizedLabel(s)}",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = if (isPlaylistTab) s.emptyPlaylistHint else s.pullToRefreshHint,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }

                    isPlaylistTab -> {
                        LazyColumn(
                            state = listState,
                            contentPadding = PaddingValues(top = 4.dp, bottom = 96.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(libState.playlists, key = { it.playlistId }) { playlist ->
                                PlaylistRow(
                                    item = playlist,
                                    emptyLabel = s.emptyPlaylistBadge,
                                    onClick = { onOpenPlaylist(playlist) },
                                    onMoreClick = if (!playlist.isSystemPlaylist) {
                                        { menuPlaylist = playlist }
                                    } else null
                                )
                            }
                            if (libState.isLoadingMore) {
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

                    else -> {
                        LazyColumn(
                            state = listState,
                            contentPadding = PaddingValues(top = 4.dp, bottom = 24.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(libState.currentVideos, key = { it.url }) { item ->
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
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp),
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                )
                            }
                            if (libState.isLoadingMore) {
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
    }

    if (showLanguageSheet) {
        LanguagePickerSheet(onDismiss = { showLanguageSheet = false })
    }
    if (showAppSettingsSheet) {
        AppSettingsSheet(onDismiss = { showAppSettingsSheet = false })
    }

    // Create Playlist Dialog
    if (showCreateDialog) {
        PlaylistFormDialog(
            dialogTitle = s.createNewPlaylist,
            confirmLabel = s.create,
            isBusy = dialogBusy,
            errorText = dialogError,
            onDismiss = { if (!dialogBusy) showCreateDialog = false },
            onConfirm = { title, desc, privacy ->
                dialogBusy = true
                dialogError = null
                scope.launch {
                    LibraryStore.createPlaylist(session, title, privacy, desc)
                        .onSuccess {
                            dialogBusy = false
                            showCreateDialog = false
                            LibraryStore.selectTab(LibraryTab.PLAYLISTS, session)
                            scope.launch { listState.animateScrollToItem(0) }
                            showToast("\"$title\" ${s.playlistCreated}")
                        }
                        .onFailure { err ->
                            dialogBusy = false
                            dialogError = err.localizedMessage ?: "Error"
                        }
                }
            }
        )
    }

    // Edit Playlist Dialog
    editingPlaylist?.let { target ->
        PlaylistFormDialog(
            dialogTitle = s.editPlaylist,
            confirmLabel = s.save,
            initialTitle = target.title,
            initialPrivacy = target.privacy,
            showDescription = false,
            isBusy = dialogBusy,
            errorText = dialogError,
            onDismiss = { if (!dialogBusy) editingPlaylist = null },
            onConfirm = { title, _, privacy ->
                dialogBusy = true
                dialogError = null
                scope.launch {
                    LibraryStore.editPlaylist(session, target.cleanId, title, null, privacy)
                        .onSuccess {
                            dialogBusy = false
                            editingPlaylist = null
                            showToast("${s.playlistUpdated} \"$title\"")
                        }
                        .onFailure { err ->
                            dialogBusy = false
                            dialogError = err.localizedMessage ?: "Error"
                        }
                }
            }
        )
    }

    // Delete Playlist Confirm Dialog
    deletingPlaylist?.let { target ->
        DeletePlaylistConfirmDialog(
            playlistTitle = target.title,
            isBusy = dialogBusy,
            errorText = dialogError,
            onDismiss = { if (!dialogBusy) deletingPlaylist = null },
            onConfirm = {
                dialogBusy = true
                dialogError = null
                scope.launch {
                    LibraryStore.deletePlaylist(session, target.cleanId)
                        .onSuccess {
                            dialogBusy = false
                            deletingPlaylist = null
                            showToast("\"${target.title}\" ${s.playlistDeleted}")
                        }
                        .onFailure { err ->
                            dialogBusy = false
                            dialogError = err.localizedMessage ?: "Error"
                        }
                }
            }
        )
    }

    // Playlist Action Sheet
    menuPlaylist?.let { target ->
        ModalBottomSheet(onDismissRequest = { menuPlaylist = null }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 24.dp)
            ) {
                Text(
                    text = target.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            menuPlaylist = null
                            dialogError = null
                            editingPlaylist = target
                        }
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    AnimatedPopIcon(Icons.Rounded.Edit, contentDescription = null, size = 20.dp)
                    Text(s.editNamePrivacy, style = MaterialTheme.typography.bodyLarge)
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            menuPlaylist = null
                            dialogError = null
                            deletingPlaylist = target
                        }
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    AnimatedPopIcon(
                        Icons.Rounded.Delete,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        size = 20.dp
                    )
                    Text(
                        text = s.deletePlaylist,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }

    // Video Action Sheet
    menuVideo?.let { target ->
        val currentTab = libState.selectedTab
        val canRemove = currentTab == LibraryTab.WATCH_LATER || currentTab == LibraryTab.LIKED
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
                    AnimatedPopIcon(Icons.AutoMirrored.Rounded.PlaylistAdd, contentDescription = null, size = 22.dp)
                    Text("${s.saveToPlaylist}...", style = MaterialTheme.typography.bodyLarge)
                }
                if (canRemove) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                menuVideo = null
                                scope.launch {
                                    LibraryStore.removeVideoFromTab(session, currentTab, target)
                                        .onSuccess { showToast(s.videoRemoved) }
                                        .onFailure { err -> showToast(err.localizedMessage ?: "Error") }
                                }
                            }
                            .padding(horizontal = 20.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        AnimatedPopIcon(
                            Icons.Rounded.Delete,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            size = 20.dp
                        )
                        Text(
                            text = "${s.delete} (${currentTab.localizedLabel(s)})",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }
    }

    // Save to Playlist Sheet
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

@Composable
private fun PlaylistRow(
    item: PlaylistCardItem,
    emptyLabel: String,
    onClick: () -> Unit,
    onMoreClick: (() -> Unit)? = null
) {
    // Strip redundant "Playlist" / "再生リスト" word inside the Playlists tab for cleaner single-line metadata
    val cleanSubtitle = remember(item.subtitle) {
        item.subtitle
            .split("•")
            .map { it.trim() }
            .filter {
                it.isNotBlank() &&
                    !it.equals("Playlist", ignoreCase = true) &&
                    !it.equals("再生リスト", ignoreCase = true)
            }
            .joinToString(" • ")
            .ifBlank { item.privacy.apiValue }
    }

    val isEmptyPlaylist = item.thumbnailUrl.isNullOrBlank() &&
        (item.videoCountText.isNullOrBlank() ||
            item.videoCountText.contains("Tidak ada", ignoreCase = true) ||
            item.videoCountText.startsWith("0"))

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(start = 14.dp, end = if (onMoreClick != null) 4.dp else 14.dp, top = 8.dp, bottom = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .width(146.dp)
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(10.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            if (!item.thumbnailUrl.isNullOrBlank()) {
                AsyncImage(
                    model = item.thumbnailUrl,
                    contentDescription = item.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.PlaylistPlay,
                        contentDescription = null,
                        modifier = Modifier.size(28.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                    )
                    if (isEmptyPlaylist) {
                        Text(
                            text = emptyLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                        )
                    }
                }
            }

            if (!isEmptyPlaylist && !item.videoCountText.isNullOrBlank()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(6.dp)
                        .clip(RoundedCornerShape(5.dp))
                        .background(Color(0xCC000000))
                        .padding(horizontal = 5.dp, vertical = 2.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.PlaylistPlay,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(modifier = Modifier.width(2.dp))
                    Text(
                        text = item.videoCountText,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                }
            }
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = cleanSubtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (onMoreClick != null) {
            IconButton(onClick = onMoreClick) {
                Icon(
                    imageVector = Icons.Rounded.MoreVert,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun LibraryShimmerSkeleton() {
    val infinite = rememberInfiniteTransition(label = "libSkeleton")
    val alpha by infinite.animateFloat(
        initialValue = 0.25f,
        targetValue = 0.55f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = KiloMotion.Standard),
            repeatMode = RepeatMode.Reverse
        ),
        label = "libSkeletonAlpha"
    )
    val baseColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = alpha)

    LazyColumn(
        contentPadding = PaddingValues(top = 6.dp, bottom = 24.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        items(6) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.Top
            ) {
                Box(
                    modifier = Modifier
                        .width(146.dp)
                        .aspectRatio(16f / 9f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(baseColor)
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.9f)
                            .height(14.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(baseColor)
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.6f)
                            .height(12.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(baseColor)
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.4f)
                            .height(10.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(baseColor)
                    )
                }
            }
        }
    }
}
