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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.VideoLibrary
import com.kilotube.app.data.AppSettingsManager
import com.kilotube.app.data.AvatarEffect
import com.kilotube.app.ui.components.AvatarWithEffect
import com.kilotube.app.ui.components.ChompCatMood
import com.kilotube.app.ui.components.FekaMascot
import com.kilotube.app.ui.components.FekaProfileBanner
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.kilotube.app.data.AppLanguageManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Subscriptions
import com.kilotube.app.data.FeedStore
import com.kilotube.app.data.LiveFilterMode
import com.kilotube.app.ui.theme.KiloMotion
import com.kilotube.app.data.InnerTubeClient
import com.kilotube.app.data.LibraryStore
import com.kilotube.app.data.LocalAppStrings
import com.kilotube.app.data.SessionManager
import com.kilotube.app.data.VideoCardItem
import com.kilotube.app.data.homeCategoryLabel
import com.kilotube.app.ui.components.AnimatedLanguageIcon
import com.kilotube.app.ui.components.AnimatedLiveDot
import com.kilotube.app.ui.components.AnimatedLockIcon
import com.kilotube.app.ui.components.AnimatedPopIcon
import com.kilotube.app.ui.components.AppSettingsSheet
import com.kilotube.app.ui.components.LanguagePickerSheet
import com.kilotube.app.ui.components.ModePillSwitcher
import com.kilotube.app.ui.components.VideoCard
import kotlinx.coroutines.launch

private val GUEST_CATEGORIES = listOf(
    FeedStore.CATEGORY_TRENDING,
    FeedStore.CATEGORY_LIVE,
    FeedStore.CATEGORY_NEW_TO_YOU,
    "Musik",
    "Gaming",
    "Tech",
    "Podcast"
)

private val LOGGED_IN_CATEGORIES = listOf(FeedStore.CATEGORY_PERSONAL) + GUEST_CATEGORIES

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    onSwitchToShorts: () -> Unit,
    onOpenLibrary: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenLogin: () -> Unit,
    onOpenChannel: (String) -> Unit,
    onVideoClick: (VideoCardItem) -> Unit
) {
    val s = LocalAppStrings.current
    val scope = rememberCoroutineScope()
    val session by SessionManager.session.collectAsState()
    val currentLang by AppLanguageManager.language.collectAsState()
    val appSettings by AppSettingsManager.settings.collectAsState()
    val feedState by FeedStore.home.collectAsState()
    val categories = if (session.isLoggedIn) LOGGED_IN_CATEGORIES else GUEST_CATEGORIES
    var showAccountSheet by remember { mutableStateOf(false) }
    var showLanguageSheet by remember { mutableStateOf(false) }
    var showAppSettingsSheet by remember { mutableStateOf(false) }

    val listState = rememberLazyListState(
        initialFirstVisibleItemIndex = feedState.scrollIndex,
        initialFirstVisibleItemScrollOffset = feedState.scrollOffset
    )

    // Sync login/logout transitions and only fetch if this category is not cached yet
    LaunchedEffect(session.isLoggedIn, session.cookies) {
        FeedStore.syncAuthState(session)
        LibraryStore.syncAuthState(session)
        FeedStore.ensureHomeLoaded(session, forceRefresh = false)
        if (session.isLoggedIn && (session.accountName.isBlank() || session.accountEmail.isBlank())) {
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

    // Persist scroll position when leaving Home so returning feels instant
    DisposableEffect(listState) {
        onDispose {
            FeedStore.saveHomeScroll(
                listState.firstVisibleItemIndex,
                listState.firstVisibleItemScrollOffset
            )
        }
    }

    // Infinite scroll: load next batch when nearing bottom of list
    LaunchedEffect(listState, session) {
        snapshotFlow {
            val info = listState.layoutInfo
            val last = info.visibleItemsInfo.lastOrNull()?.index ?: return@snapshotFlow null
            last to info.totalItemsCount
        }
            .filterNotNull()
            .distinctUntilChanged()
            .collect { (lastVisible, totalCount) ->
                if (totalCount > 0 && lastVisible >= totalCount - 4) {
                    FeedStore.loadMoreHome(session)
                }
            }
    }

    fun triggerManualRefresh() {
        FeedStore.ensureHomeLoaded(session, forceRefresh = true)
        scope.launch { listState.animateScrollToItem(0) }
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
                        // Tapping the logo triggers an explicit manual refresh + scroll to top
                        Surface(
                            color = MaterialTheme.colorScheme.primary,
                            shape = RoundedCornerShape(9.dp),
                            modifier = Modifier
                                .size(30.dp)
                                .clickable { triggerManualRefresh() }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.PlayArrow,
                                    contentDescription = "Refresh beranda",
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }

                        ModePillSwitcher(
                            isShortsSelected = false,
                            onSelectVideo = { triggerManualRefresh() },
                            onSelectShorts = onSwitchToShorts
                        )
                    }
                },
                actions = {
                    IconButton(onClick = onOpenLibrary) {
                        AnimatedPopIcon(
                            imageVector = Icons.Rounded.VideoLibrary,
                            contentDescription = s.library,
                            size = 22.dp
                        )
                    }
                    IconButton(onClick = onOpenSearch) {
                        AnimatedPopIcon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = s.searchVideos,
                            size = 22.dp
                        )
                    }
                    if (session.isLoggedIn) {
                        AvatarWithEffect(
                            avatarSize = 32.dp,
                            effect = appSettings.avatarEffect,
                            modifier = Modifier
                                .padding(end = 6.dp, start = 2.dp)
                                .clickable { showAccountSheet = true }
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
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
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                            }
                        }
                    } else {
                        IconButton(onClick = onOpenLogin) {
                            Icon(
                                imageVector = Icons.Rounded.AccountCircle,
                                contentDescription = "Login"
                            )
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
            LazyRow(
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(categories) { categoryKey ->
                    val isLiveChip = categoryKey == FeedStore.CATEGORY_LIVE
                    val selected = feedState.selectedCategory == categoryKey
                    FilterChip(
                        selected = selected,
                        onClick = {
                            FeedStore.selectHomeCategory(categoryKey, session)
                            scope.launch { listState.scrollToItem(0) }
                        },
                        leadingIcon = when {
                            isLiveChip -> {
                                {
                                    AnimatedLiveDot(
                                        dotSize = 6.dp,
                                        color = if (selected) MaterialTheme.colorScheme.primary else androidx.compose.ui.graphics.Color(0xFFFF3B30)
                                    )
                                }
                            }
                            categoryKey == FeedStore.CATEGORY_NEW_TO_YOU -> {
                                {
                                    Icon(
                                        imageVector = Icons.Rounded.Explore,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                            else -> null
                        },
                        label = {
                            Text(
                                text = homeCategoryLabel(categoryKey, s),
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                            )
                        }
                    )
                }
            }

            // Sub-filter when Live tab is selected: Subscribed Channels vs Random Discovery
            AnimatedVisibility(
                visible = feedState.selectedCategory == FeedStore.CATEGORY_LIVE,
                enter = fadeIn(tween(300, easing = KiloMotion.Enter)),
                exit = fadeOut(tween(220, easing = KiloMotion.Exit))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = feedState.liveFilterMode == LiveFilterMode.SUBSCRIBED,
                        onClick = {
                            FeedStore.selectLiveFilter(LiveFilterMode.SUBSCRIBED, session)
                            scope.launch { listState.scrollToItem(0) }
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Subscriptions,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = {
                            Text(
                                text = "Subscribe",
                                fontWeight = if (feedState.liveFilterMode == LiveFilterMode.SUBSCRIBED) FontWeight.Bold else FontWeight.Normal
                            )
                        }
                    )
                    FilterChip(
                        selected = feedState.liveFilterMode == LiveFilterMode.RANDOM,
                        onClick = {
                            FeedStore.selectLiveFilter(LiveFilterMode.RANDOM, session)
                            scope.launch { listState.scrollToItem(0) }
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Shuffle,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = {
                            Text(
                                text = "Random",
                                fontWeight = if (feedState.liveFilterMode == LiveFilterMode.RANDOM) FontWeight.Bold else FontWeight.Normal
                            )
                        }
                    )
                }
            }

            PullToRefreshBox(
                isRefreshing = feedState.isRefreshing,
                onRefresh = { triggerManualRefresh() },
                modifier = Modifier.fillMaxSize()
            ) {
                when {
                    feedState.isLoading && feedState.currentVideos.isEmpty() -> {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                FekaMascot(size = 86.dp, mood = ChompCatMood.LOADING)
                                Spacer(modifier = Modifier.height(10.dp))
                                Text(
                                    text = "${s.loadingCategory} ${homeCategoryLabel(feedState.selectedCategory, s)}...",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    feedState.errorMessage != null && feedState.currentVideos.isEmpty() -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                FekaMascot(size = 82.dp, mood = ChompCatMood.ERROR)
                                Spacer(modifier = Modifier.height(10.dp))
                                Text(
                                    text = s.loadFailedTitle,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = feedState.errorMessage.orEmpty(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(16.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Button(onClick = { FeedStore.ensureHomeLoaded(session, forceRefresh = true) }) {
                                        Text(s.retry)
                                    }
                                    if (feedState.selectedCategory == FeedStore.CATEGORY_PERSONAL) {
                                        OutlinedButton(onClick = onOpenLogin) {
                                            Text(s.relogin)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    feedState.currentVideos.isEmpty() && feedState.selectedCategory == FeedStore.CATEGORY_LIVE && feedState.liveFilterMode == LiveFilterMode.SUBSCRIBED -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                FekaMascot(size = 80.dp, mood = ChompCatMood.IDLE)
                                Text(
                                    text = when (currentLang.code) {
                                        "en" -> "No subscribed channels are live right now"
                                        "ja" -> "現在ライブ中の登録チャンネルはありません"
                                        else -> "Belum ada channel subscription yang live sekarang"
                                    },
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    textAlign = TextAlign.Center
                                )
                                Text(
                                    text = when (currentLang.code) {
                                        "en" -> "Try browsing Random live streams to discover something new."
                                        "ja" -> "ランダムライブから新しい配信を探してみてください。"
                                        else -> "Coba lihat tab Random untuk menemukan livestream lain."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                                Button(onClick = { FeedStore.selectLiveFilter(LiveFilterMode.RANDOM, session) }) {
                                    Text(
                                        when (currentLang.code) {
                                            "en" -> "Explore Random Live"
                                            "ja" -> "ランダムライブを見る"
                                            else -> "Lihat Live Random"
                                        }
                                    )
                                }
                            }
                        }
                    }

                    else -> {
                        LazyColumn(
                            state = listState,
                            contentPadding = PaddingValues(top = 6.dp, bottom = 24.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(feedState.currentVideos, key = { it.url }) { item ->
                                VideoCard(
                                    item = item,
                                    onClick = { onVideoClick(item) },
                                    onChannelClick = onOpenChannel
                                )
                            }
                            if (feedState.isLoadingMore) {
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

    if (showAccountSheet) {
        ModalBottomSheet(onDismissRequest = { showAccountSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp)
            ) {
                // Discord-style customizable animated Profile Card Banner
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                ) {
                    FekaProfileBanner(
                        style = appSettings.profileBannerStyle,
                        modifier = Modifier.matchParentSize()
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 14.dp)
                    ) {
                        AvatarWithEffect(
                            avatarSize = 52.dp,
                            effect = appSettings.avatarEffect,
                            modifier = Modifier.clickable {
                                // Quick tap to cycle Discord-style avatar effect live!
                                val entries = AvatarEffect.entries
                                val next = entries[(entries.indexOf(appSettings.avatarEffect) + 1) % entries.size]
                                AppSettingsManager.setAvatarEffect(next)
                            }
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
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
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = session.accountName.ifBlank { "Akun YouTube" },
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = androidx.compose.ui.graphics.Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val accountSub = listOf(session.accountEmail, session.accountHandle)
                                .filter { it.isNotBlank() }
                                .distinct()
                                .joinToString(" • ")
                            if (accountSub.isNotBlank()) {
                                Text(
                                    text = accountSub,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = androidx.compose.ui.graphics.Color(0xDDFFFFFF),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                AnimatedLockIcon(
                                    size = 13.dp,
                                    tint = androidx.compose.ui.graphics.Color(0xFFE5E5E5)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = s.connectedEncrypted,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = androidx.compose.ui.graphics.Color(0xFFE5E5E5)
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
                Spacer(modifier = Modifier.height(14.dp))

                OutlinedButton(
                    onClick = {
                        showAccountSheet = false
                        showAppSettingsSheet = true
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(s.appSettings)
                }

                Spacer(modifier = Modifier.height(10.dp))

                OutlinedButton(
                    onClick = {
                        showAccountSheet = false
                        showLanguageSheet = true
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    AnimatedLanguageIcon(trigger = currentLang, size = 18.dp)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("${s.language}: ${currentLang.nativeName}")
                }

                Spacer(modifier = Modifier.height(10.dp))

                Button(
                    onClick = {
                        showAccountSheet = false
                        onOpenLibrary()
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    AnimatedPopIcon(
                        imageVector = Icons.Rounded.VideoLibrary,
                        contentDescription = null,
                        size = 18.dp
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(s.openAccountLibrary)
                }

                Spacer(modifier = Modifier.height(10.dp))

                OutlinedButton(
                    onClick = {
                        showAccountSheet = false
                        onOpenLogin()
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    AnimatedPopIcon(
                        imageVector = Icons.Rounded.SwapHoriz,
                        contentDescription = null,
                        size = 18.dp
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(s.switchAccount)
                }

                Spacer(modifier = Modifier.height(10.dp))

                Button(
                    onClick = {
                        showAccountSheet = false
                        SessionManager.logout()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer,
                        contentColor = MaterialTheme.colorScheme.onErrorContainer
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Logout,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(s.logout)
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
}
