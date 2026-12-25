package com.kilotube.app.ui.screens

import android.content.Intent
import android.os.Build
import android.view.ViewGroup
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import com.kilotube.app.data.AppSettingsManager
import kotlin.math.abs
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.key
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material3.OutlinedTextField
import com.kilotube.app.ui.components.ChompCatMood
import com.kilotube.app.ui.components.FekaMascot
import com.kilotube.app.data.LocalAppStrings
import com.kilotube.app.data.AppLanguageManager
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.hls.HlsMediaSource
import androidx.media3.exoplayer.source.MergingMediaSource
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.kilotube.app.data.CommentItem
import com.kilotube.app.data.FeedStore
import com.kilotube.app.data.InnerTubeClient
import com.kilotube.app.data.SessionManager
import com.kilotube.app.data.ShortsMediaCache
import com.kilotube.app.data.VideoCardItem
import com.kilotube.app.data.VideoDetail
import com.kilotube.app.data.VideoPlayerController
import com.kilotube.app.data.YouTubeExtrasApi
import com.kilotube.app.data.YouTubeRepository
import com.kilotube.app.data.formatCount
import com.kilotube.app.ui.components.AnimatedPopIcon
import com.kilotube.app.ui.components.AnimatedRefreshIcon
import com.kilotube.app.ui.components.ModePillSwitcher
import com.kilotube.app.ui.components.SaveToPlaylistSheet
import com.kilotube.app.ui.theme.KiloMotion
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(UnstableApi::class)
@kotlin.OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShortsScreen(
    isCoveredByOverlay: Boolean,
    onSwitchToVideo: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenChannel: (String) -> Unit,
    onOpenFullPlayer: (VideoCardItem) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val state by FeedStore.shorts.collectAsState()
    val session by SessionManager.session.collectAsState()
    val appSettings by AppSettingsManager.settings.collectAsState()
    val s = LocalAppStrings.current
    val currentLang by AppLanguageManager.language.collectAsState()

    val dataSourceFactory = remember {
        ShortsMediaCache.createDataSourceFactory(context.applicationContext)
    }
    val uncachedDataSourceFactory = remember {
        ShortsMediaCache.createUncachedDataSourceFactory()
    }
    val fastFailPolicy = remember {
        object : androidx.media3.exoplayer.upstream.DefaultLoadErrorHandlingPolicy() {
            override fun getRetryDelayMsFor(
                loadErrorInfo: androidx.media3.exoplayer.upstream.LoadErrorHandlingPolicy.LoadErrorInfo
            ): Long {
                val httpErr = loadErrorInfo.exception as? androidx.media3.datasource.HttpDataSource.InvalidResponseCodeException
                if (httpErr != null && httpErr.responseCode in listOf(400, 403, 404, 410)) {
                    return C.TIME_UNSET
                }
                if (loadErrorInfo.exception is java.io.EOFException) {
                    return C.TIME_UNSET
                }
                return super.getRetryDelayMsFor(loadErrorInfo)
            }

            override fun getMinimumLoadableRetryCount(dataType: Int): Int = 1
        }
    }

    val exoPlayer = remember {
        // Ultra-fast startup buffer (280ms) + compact heap cap keeps Shorts snappy & lightweight
        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(12_000, 30_000, 250, 900)
            .setTargetBufferBytes(18 * 1024 * 1024)
            .setPrioritizeTimeOverSizeThresholds(true)
            .build()

        ExoPlayer.Builder(context.applicationContext)
            .setLoadControl(loadControl)
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                    .setUsage(C.USAGE_MEDIA)
                    .build(),
                true
            )
            .setHandleAudioBecomingNoisy(true)
            .build()
            .apply {
                repeatMode = Player.REPEAT_MODE_ONE
            }
    }

    val detailCache = remember { mutableStateMapOf<String, VideoDetail>() }
    val likedUrls = remember { mutableStateMapOf<String, Boolean>() }
    var isMuted by remember { mutableStateOf(false) }
    var isPausedByUser by remember { mutableStateOf(false) }
    var isLifecyclePaused by remember { mutableStateOf(false) }
    var isBuffering by remember { mutableStateOf(true) }
    var activeError by remember { mutableStateOf<String?>(null) }
    val progressState = remember { mutableFloatStateOf(0f) }
    var activeUrlLoaded by remember { mutableStateOf<String?>(null) }
    var activeQualityLabel by remember { mutableStateOf<String?>(null) }
    var triedHlsForUrl by remember { mutableStateOf<String?>(null) }
    var retryOnceForUrl by remember { mutableStateOf<String?>(null) }
    var bypassCacheForUrl by remember { mutableStateOf<String?>(null) }
    var fallbackStepForUrl by remember { mutableStateOf<Pair<String, Int>?>(null) }
    var prefetchJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    var reloadNonce by remember { mutableIntStateOf(0) }
    var showHeartBurst by remember { mutableStateOf(false) }
    var toastMsg by remember { mutableStateOf<String?>(null) }

    // Interactive Comments & Save sheets
    var commentsForItem by remember { mutableStateOf<VideoCardItem?>(null) }
    var commentsList by remember { mutableStateOf<List<CommentItem>>(emptyList()) }
    var commentsLoading by remember { mutableStateOf(false) }
    var saveTargetItem by remember { mutableStateOf<VideoCardItem?>(null) }

    fun toggleShortLike(item: VideoCardItem, forceLike: Boolean = false) {
        val currentlyLiked = likedUrls[item.url] == true
        val nextLiked = if (forceLike) true else !currentlyLiked
        likedUrls[item.url] = nextLiked
        if (nextLiked) {
            showHeartBurst = true
        }
        val vid = YouTubeExtrasApi.extractVideoId(item.url) ?: return
        if (!session.isLoggedIn) {
            toastMsg = if (nextLiked) "Login untuk sinkronkan Like" else null
            return
        }
        scope.launch {
            val res = if (nextLiked) {
                InnerTubeClient.likeVideo(session, vid)
            } else {
                InnerTubeClient.removeLike(session, vid)
            }
            res.onFailure {
                likedUrls[item.url] = currentlyLiked
                toastMsg = "Gagal menyinkronkan Like"
            }
        }
    }

    LaunchedEffect(showHeartBurst) {
        if (showHeartBurst) {
            delay(750L)
            showHeartBurst = false
        }
    }
    LaunchedEffect(toastMsg) {
        if (toastMsg != null) {
            delay(2_200L)
            toastMsg = null
        }
    }

    LaunchedEffect(Unit) {
        VideoPlayerController.pause()
        FeedStore.ensureShortsLoaded(forceRefresh = false)
    }

    // Pause Shorts automatically when user switches app or turns screen off
    DisposableEffect(lifecycleOwner, exoPlayer) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> {
                    isLifecyclePaused = true
                    exoPlayer.pause()
                }
                Lifecycle.Event.ON_RESUME -> {
                    isLifecyclePaused = false
                    if (!isCoveredByOverlay && !isPausedByUser && activeUrlLoaded != null && activeError == null) {
                        exoPlayer.play()
                    }
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(state.refreshGeneration) {
        if (state.refreshGeneration > 0 && !state.activeTopicLabel.isNullOrBlank()) {
            toastMsg = "Topik baru: ${state.activeTopicLabel}"
        }
    }

    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                isBuffering = playbackState == Player.STATE_BUFFERING
                if (playbackState == Player.STATE_READY) {
                    activeError = null
                } else if (playbackState == Player.STATE_ENDED && !isPausedByUser && !isCoveredByOverlay && !isLifecyclePaused) {
                    // Safety loop in case REPEAT_MODE_ONE hiccups on merged adaptive streams
                    exoPlayer.seekTo(0L)
                    exoPlayer.play()
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                val url = activeUrlLoaded ?: return
                val detail = detailCache[url]
                val step = if (fallbackStepForUrl?.first == url) fallbackStepForUrl!!.second else 0

                if (detail != null) {
                    val audio = detail.audioTracks.firstOrNull { it.isOriginal } ?: detail.audioTracks.firstOrNull()
                    val preferred = ShortsMediaCache.pickPreferredStream(detail)
                    val hls = detail.hlsUrl
                    val muxed = detail.streamOptions.firstOrNull { it.isMuxed }
                    val altAdaptive = detail.streamOptions.firstOrNull {
                        !it.isMuxed && it.videoUrl != preferred?.videoUrl && ShortsMediaCache.effectiveQuality(it) in 480..1080
                    }

                    // Step 0 -> If we started on HLS, try adaptive; otherwise try HLS first (zero 403/NAL/EOF!)
                    if (step == 0 && !hls.isNullOrBlank()) {
                        fallbackStepForUrl = url to 1
                        activeQualityLabel = "HD"
                        val src = HlsMediaSource.Factory(uncachedDataSourceFactory)
                            .setLoadErrorHandlingPolicy(fastFailPolicy)
                            .createMediaSource(MediaItem.fromUri(hls))
                        exoPlayer.setMediaSource(src)
                        exoPlayer.prepare()
                        exoPlayer.playWhenReady = !isPausedByUser && !isCoveredByOverlay && !isLifecyclePaused
                        return
                    }

                    // Step <= 1 -> Try muxed stream (bypasses broken adaptive itag=140 audio completely!)
                    if (step <= 1 && muxed != null) {
                        fallbackStepForUrl = url to 2
                        activeQualityLabel = ShortsMediaCache.qualityBadge(muxed)
                        val src = ProgressiveMediaSource.Factory(uncachedDataSourceFactory)
                            .setLoadErrorHandlingPolicy(fastFailPolicy)
                            .createMediaSource(MediaItem.fromUri(muxed.videoUrl))
                        exoPlayer.setMediaSource(src)
                        exoPlayer.prepare()
                        exoPlayer.playWhenReady = !isPausedByUser && !isCoveredByOverlay && !isLifecyclePaused
                        return
                    }

                    // Step <= 2 -> Try alternate adaptive stream paired with NON-140 audio if available
                    if (step <= 2 && altAdaptive != null) {
                        fallbackStepForUrl = url to 3
                        val altAudio = detail.audioTracks.firstOrNull { !it.url.contains("itag=140") }
                            ?: audio
                        val aUrl = altAudio?.url ?: altAdaptive.audioUrl
                        if (!aUrl.isNullOrBlank()) {
                            activeQualityLabel = ShortsMediaCache.qualityBadge(altAdaptive)
                            val vSrc = ProgressiveMediaSource.Factory(uncachedDataSourceFactory)
                                .setLoadErrorHandlingPolicy(fastFailPolicy)
                                .createMediaSource(MediaItem.fromUri(altAdaptive.videoUrl))
                            val aSrc = ProgressiveMediaSource.Factory(uncachedDataSourceFactory)
                                .setLoadErrorHandlingPolicy(fastFailPolicy)
                                .createMediaSource(MediaItem.fromUri(aUrl))
                            exoPlayer.setMediaSource(MergingMediaSource(false, vSrc, aSrc))
                            exoPlayer.prepare()
                            exoPlayer.playWhenReady = !isPausedByUser && !isCoveredByOverlay && !isLifecyclePaused
                            return
                        }
                    }
                }

                // Step <= 3 -> Re-extract fresh signed URLs once (handles expired/403 streams!)
                if (step <= 3) {
                    fallbackStepForUrl = url to 4
                    scope.launch {
                        YouTubeRepository.getVideoDetail(url).onSuccess { fresh ->
                            if (activeUrlLoaded == url) {
                                detailCache[url] = fresh
                                val hls = fresh.hlsUrl
                                val muxed = fresh.streamOptions.firstOrNull { it.isMuxed }
                                val pref = ShortsMediaCache.pickPreferredStream(fresh)
                                val src = when {
                                    !hls.isNullOrBlank() -> {
                                        activeQualityLabel = "HD"
                                        HlsMediaSource.Factory(uncachedDataSourceFactory).createMediaSource(MediaItem.fromUri(hls))
                                    }
                                    muxed != null -> {
                                        activeQualityLabel = ShortsMediaCache.qualityBadge(muxed)
                                        ProgressiveMediaSource.Factory(uncachedDataSourceFactory).createMediaSource(MediaItem.fromUri(muxed.videoUrl))
                                    }
                                    pref != null && !pref.isMuxed && !(fresh.audioTracks.firstOrNull()?.url ?: pref.audioUrl).isNullOrBlank() -> {
                                        val aUrl = (fresh.audioTracks.firstOrNull { it.isOriginal } ?: fresh.audioTracks.firstOrNull())?.url ?: pref.audioUrl!!
                                        activeQualityLabel = ShortsMediaCache.qualityBadge(pref)
                                        MergingMediaSource(
                                            false,
                                            ProgressiveMediaSource.Factory(uncachedDataSourceFactory).createMediaSource(MediaItem.fromUri(pref.videoUrl)),
                                            ProgressiveMediaSource.Factory(uncachedDataSourceFactory).createMediaSource(MediaItem.fromUri(aUrl))
                                        )
                                    }
                                    else -> null
                                }
                                if (src != null) {
                                    exoPlayer.setMediaSource(src)
                                    exoPlayer.prepare()
                                    exoPlayer.playWhenReady = !isPausedByUser && !isCoveredByOverlay && !isLifecyclePaused
                                    return@onSuccess
                                }
                            }
                            isBuffering = false
                            activeError = error.localizedMessage ?: "Gagal memutar Short"
                        }.onFailure {
                            isBuffering = false
                            activeError = error.localizedMessage ?: "Gagal memutar Short"
                        }
                    }
                    return
                }

                isBuffering = false
                activeError = error.localizedMessage ?: "Gagal memutar Short"
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            prefetchJob?.cancel()
            exoPlayer.removeListener(listener)
            exoPlayer.stop()
            exoPlayer.clearMediaItems()
            exoPlayer.release()
        }
    }

    LaunchedEffect(isMuted) {
        exoPlayer.volume = if (isMuted) 0f else 1f
    }

    LaunchedEffect(isCoveredByOverlay, isPausedByUser, isLifecyclePaused) {
        if (isCoveredByOverlay || isPausedByUser || isLifecyclePaused) {
            exoPlayer.pause()
        } else if (activeUrlLoaded != null && activeError == null) {
            exoPlayer.play()
        }
    }

    // Isolated state update: only the thin bottom progress bar recomposes at 4Hz!
    LaunchedEffect(exoPlayer) {
        while (true) {
            val dur = exoPlayer.duration
            val pos = exoPlayer.currentPosition
            progressState.floatValue = if (dur > 0L) (pos.toFloat() / dur.toFloat()).coerceIn(0f, 1f) else 0f
            delay(250L)
        }
    }

    fun playDetail(detail: VideoDetail) {
        val preferred = ShortsMediaCache.pickPreferredStream(detail)
        val audio = detail.audioTracks.firstOrNull { it.isOriginal }
            ?: detail.audioTracks.firstOrNull()
        val effectiveAudioUrl = audio?.url ?: preferred?.audioUrl

        // Prefer YouTube HLS manifest first on Shorts (eliminates itag=140 HTTP 403, Invalid NAL, EOF & 416 loop bugs!)
        val hlsUrl = detail.hlsUrl
        val hasHls = !hlsUrl.isNullOrBlank()
        activeQualityLabel = if (hasHls) "HD" else ShortsMediaCache.qualityBadge(preferred)

        val source = when {
            hasHls -> HlsMediaSource.Factory(uncachedDataSourceFactory)
                .setLoadErrorHandlingPolicy(fastFailPolicy)
                .createMediaSource(MediaItem.fromUri(hlsUrl))
            preferred != null && !preferred.isMuxed && !effectiveAudioUrl.isNullOrBlank() -> {
                val vSrc = ProgressiveMediaSource.Factory(uncachedDataSourceFactory)
                    .setLoadErrorHandlingPolicy(fastFailPolicy)
                    .createMediaSource(MediaItem.fromUri(preferred.videoUrl))
                val aSrc = ProgressiveMediaSource.Factory(uncachedDataSourceFactory)
                    .setLoadErrorHandlingPolicy(fastFailPolicy)
                    .createMediaSource(MediaItem.fromUri(effectiveAudioUrl))
                MergingMediaSource(false, vSrc, aSrc)
            }
            preferred != null -> ProgressiveMediaSource.Factory(uncachedDataSourceFactory)
                .setLoadErrorHandlingPolicy(fastFailPolicy)
                .createMediaSource(MediaItem.fromUri(preferred.videoUrl))
            else -> null
        }

        if (source == null) {
            isBuffering = false
            activeError = "Stream Short tidak tersedia."
            return
        }

        exoPlayer.setMediaSource(source)
        exoPlayer.prepare()
        exoPlayer.playWhenReady = !isPausedByUser && !isCoveredByOverlay && !isLifecyclePaused
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        when {
            state.isLoading && state.items.isEmpty() -> {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        FekaMascot(
                            size = 86.dp,
                            mood = ChompCatMood.LOADING,
                            bodyColor = Color.White,
                            detailColor = Color.Black
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "Memuat Shorts...",
                            color = Color.White,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }

            state.errorMessage != null && state.items.isEmpty() -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "Gagal memuat Shorts",
                            color = Color.White,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = state.errorMessage.orEmpty(),
                            color = Color(0xCCFFFFFF),
                            style = MaterialTheme.typography.bodySmall,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        Button(onClick = { FeedStore.ensureShortsLoaded(forceRefresh = true) }) {
                            Text("Coba lagi")
                        }
                    }
                }
            }

            state.items.isNotEmpty() -> key(state.refreshGeneration) {
                val safeInitial = state.activeIndex.coerceIn(0, (state.items.size - 1).coerceAtLeast(0))
                val pagerState = rememberPagerState(initialPage = safeInitial) { state.items.size }
                val currentItem = state.items.getOrNull(pagerState.currentPage)

                LaunchedEffect(pagerState.currentPage, state.items.size) {
                    val idx = pagerState.currentPage
                    FeedStore.saveShortsIndex(idx)
                    if (state.items.isNotEmpty() && idx >= state.items.size - 3) {
                        FeedStore.loadMoreShorts()
                    }

                    // Cancel stale background prefetch to prevent buffer/thread buildup during fast scrolls!
                    prefetchJob?.cancel()
                    val next1 = state.items.getOrNull(idx + 1)
                    if (next1 != null) {
                        prefetchJob = launch {
                            val d1 = detailCache[next1.url]
                                ?: YouTubeRepository.getVideoDetail(next1.url).getOrNull()?.also {
                                    if (detailCache.size >= 8) {
                                        detailCache.keys.firstOrNull()?.let(detailCache::remove)
                                    }
                                    detailCache[next1.url] = it
                                }
                            if (d1 != null && !isCoveredByOverlay && !isLifecyclePaused) {
                                ShortsMediaCache.prefetchStreamHead(context.applicationContext, d1)
                            }
                        }
                    }
                }

                LaunchedEffect(currentItem?.url, reloadNonce) {
                    val item = currentItem ?: return@LaunchedEffect
                    val url = item.url
                    isPausedByUser = false
                    activeError = null
                    isBuffering = true
                    activeQualityLabel = null
                    progressState.floatValue = 0f
                    triedHlsForUrl = null
                    retryOnceForUrl = null
                    bypassCacheForUrl = null
                    fallbackStepForUrl = null
                    activeUrlLoaded = url

                    exoPlayer.stop()
                    exoPlayer.clearMediaItems()

                    val cached = detailCache[url]
                    val detailResult = if (cached != null && reloadNonce == 0) {
                        Result.success(cached)
                    } else {
                        YouTubeRepository.getVideoDetail(url)
                    }

                    if (activeUrlLoaded != url) return@LaunchedEffect

                    detailResult
                        .onSuccess { detail ->
                            if (detailCache.size >= 8) {
                                detailCache.keys.firstOrNull()?.let(detailCache::remove)
                            }
                            detailCache[url] = detail
                            playDetail(detail)
                        }
                        .onFailure { err ->
                            isBuffering = false
                            activeError = err.localizedMessage ?: "Gagal memuat Short"
                        }
                }

                val pagerBlurDp = if (appSettings.motionBlurEnabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    (abs(pagerState.currentPageOffsetFraction) * 11f).coerceIn(0f, 5.5f).dp
                } else 0.dp

                VerticalPager(
                    state = pagerState,
                    key = { state.items[it].url },
                    beyondViewportPageCount = 0,
                    modifier = Modifier
                        .fillMaxSize()
                        .then(
                            if (pagerBlurDp > 0.25.dp && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                Modifier.blur(pagerBlurDp, BlurredEdgeTreatment.Rectangle)
                            } else Modifier
                        )
                ) { page ->
                    val item = state.items[page]
                    val isCurrentPage = page == pagerState.currentPage
                    val detail = detailCache[item.url]
                    val isLiked = likedUrls[item.url] == true

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black)
                            .pointerInput(isCurrentPage, item.url) {
                                detectTapGestures(
                                    onTap = {
                                        if (isCurrentPage) {
                                            isPausedByUser = !isPausedByUser
                                        }
                                    },
                                    onDoubleTap = {
                                        if (isCurrentPage) {
                                            toggleShortLike(item, forceLike = true)
                                        }
                                    }
                                )
                            }
                    ) {
                        // Lightweight thumbnail backdrop (no crossfade overhead during fast flings)
                        if (!item.thumbnailUrl.isNullOrBlank()) {
                            val thumbReq = remember(item.thumbnailUrl, context) {
                                ImageRequest.Builder(context)
                                    .data(item.thumbnailUrl)
                                    .size(540, 960)
                                    .crossfade(false)
                                    .build()
                            }
                            AsyncImage(
                                model = thumbReq,
                                contentDescription = item.title,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.fillMaxSize()
                            )
                        }

                        if (isCurrentPage && activeError == null) {
                            AndroidView(
                                factory = { ctx ->
                                    PlayerView(ctx).apply {
                                        player = exoPlayer
                                        useController = false
                                        keepScreenOn = true
                                        resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                                        setShowBuffering(PlayerView.SHOW_BUFFERING_NEVER)
                                        layoutParams = ViewGroup.LayoutParams(
                                            ViewGroup.LayoutParams.MATCH_PARENT,
                                            ViewGroup.LayoutParams.MATCH_PARENT
                                        )
                                    }
                                },
                                update = { pv ->
                                    if (pv.player !== exoPlayer) pv.player = exoPlayer
                                },
                                onRelease = { pv ->
                                    // Detach ExoPlayer surface cleanly to stop QC2GrallocBuffer leaks across swipes!
                                    pv.player = null
                                },
                                modifier = Modifier.fillMaxSize()
                            )
                        }

                        // Subtle scrims
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(110.dp)
                                .align(Alignment.TopCenter)
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(Color(0x99000000), Color.Transparent)
                                    )
                                )
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(250.dp)
                                .align(Alignment.BottomCenter)
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(Color.Transparent, Color(0xCC000000))
                                    )
                                )
                        )

                        // Double-tap Heart burst animation (Bezier)
                        if (isCurrentPage) {
                            AnimatedVisibility(
                                visible = showHeartBurst,
                                enter = fadeIn(tween(240, easing = KiloMotion.Enter)) +
                                    scaleIn(tween(340, easing = KiloMotion.Enter), initialScale = 0.45f),
                                exit = fadeOut(tween(320, easing = KiloMotion.Exit)) +
                                    scaleOut(tween(320, easing = KiloMotion.Exit), targetScale = 1.25f),
                                modifier = Modifier.align(Alignment.Center)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Favorite,
                                    contentDescription = null,
                                    tint = Color(0xFFFF3B5C),
                                    modifier = Modifier.size(92.dp)
                                )
                            }

                            when {
                                activeError != null -> {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        modifier = Modifier
                                            .align(Alignment.Center)
                                            .background(Color(0xBB000000), RoundedCornerShape(16.dp))
                                            .padding(horizontal = 20.dp, vertical = 16.dp)
                                    ) {
                                        Text(
                                            text = activeError.orEmpty(),
                                            color = Color.White,
                                            style = MaterialTheme.typography.bodySmall,
                                            textAlign = TextAlign.Center
                                        )
                                        Spacer(modifier = Modifier.height(10.dp))
                                        Button(onClick = { reloadNonce++ }) {
                                            Text("Coba lagi")
                                        }
                                    }
                                }
                                isBuffering && !isPausedByUser -> {
                                    FekaMascot(
                                        size = 64.dp,
                                        mood = ChompCatMood.LOADING,
                                        interactive = false,
                                        bodyColor = Color.White,
                                        detailColor = Color.Black,
                                        modifier = Modifier.align(Alignment.Center)
                                    )
                                }
                                isPausedByUser -> {
                                    Surface(
                                        color = Color(0x88000000),
                                        shape = CircleShape,
                                        modifier = Modifier
                                            .size(66.dp)
                                            .align(Alignment.Center)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Rounded.PlayArrow,
                                                contentDescription = "Putar",
                                                tint = Color.White,
                                                modifier = Modifier.size(38.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Metadata & interactive action column
                        Row(
                            verticalAlignment = Alignment.Bottom,
                            modifier = Modifier
                                .fillMaxWidth()
                                .align(Alignment.BottomCenter)
                                .navigationBarsPadding()
                                .padding(start = 16.dp, end = 10.dp, bottom = 18.dp)
                        ) {
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.clickable(enabled = !detail?.uploaderUrl.isNullOrBlank()) {
                                        detail?.uploaderUrl?.let(onOpenChannel)
                                    }
                                ) {
                                    val avatarUrl = detail?.uploaderAvatarUrl ?: item.uploaderAvatarUrl
                                    if (!avatarUrl.isNullOrBlank()) {
                                        AsyncImage(
                                            model = avatarUrl,
                                            contentDescription = item.uploaderName,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .size(30.dp)
                                                .clip(CircleShape)
                                                .background(Color(0x44FFFFFF))
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                    }
                                    Text(
                                        text = detail?.uploaderName ?: item.uploaderName,
                                        color = Color.White,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                Text(
                                    text = detail?.title ?: item.title,
                                    color = Color.White,
                                    style = MaterialTheme.typography.bodyMedium,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )

                                val views = detail?.viewCount?.takeIf { it > 0 } ?: item.viewCount
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    if (views > 0) {
                                        Text(
                                            text = "${formatCount(views)} views",
                                            color = Color(0xCCFFFFFF),
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    }
                                    if (isCurrentPage && !activeQualityLabel.isNullOrBlank()) {
                                        Surface(
                                            color = Color(0x55FFFFFF),
                                            shape = RoundedCornerShape(5.dp)
                                        ) {
                                            Text(
                                                text = activeQualityLabel.orEmpty(),
                                                color = Color.White,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                ShortsActionButton(
                                    icon = if (isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                    label = when (currentLang.code) {
                                        "en" -> "Like"
                                        "ja" -> "高く評価"
                                        else -> "Suka"
                                    },
                                    tint = if (isLiked) Color(0xFFFF3B5C) else Color.White,
                                    trigger = isLiked,
                                    onClick = { toggleShortLike(item) }
                                )
                                ShortsActionButton(
                                    icon = Icons.AutoMirrored.Rounded.Chat,
                                    label = s.comments,
                                    onClick = {
                                        commentsForItem = item
                                        commentsLoading = true
                                        commentsList = emptyList()
                                        scope.launch {
                                            YouTubeRepository.getComments(item.url)
                                                .onSuccess { commentsList = it }
                                            commentsLoading = false
                                        }
                                    }
                                )
                                ShortsActionButton(
                                    icon = Icons.AutoMirrored.Rounded.PlaylistAdd,
                                    label = s.saveAction,
                                    onClick = {
                                        if (!session.isLoggedIn) {
                                            toastMsg = "Login dulu untuk simpan ke playlist"
                                        } else {
                                            saveTargetItem = item
                                        }
                                    }
                                )
                                ShortsActionButton(
                                    icon = if (isMuted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                                    label = if (isMuted) "Bisu" else "Suara",
                                    onClick = { isMuted = !isMuted }
                                )
                                ShortsActionButton(
                                    icon = Icons.Rounded.OpenInFull,
                                    label = "Detail",
                                    onClick = { onOpenFullPlayer(item) }
                                )
                                ShortsActionButton(
                                    icon = Icons.Rounded.Share,
                                    label = "Bagikan",
                                    onClick = {
                                        val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(Intent.EXTRA_TEXT, item.url)
                                        }
                                        context.startActivity(Intent.createChooser(sendIntent, "Bagikan Short"))
                                    }
                                )
                            }
                        }

                        if (isCurrentPage) {
                            ShortsProgressBar(
                                progressState = progressState,
                                onSeekFraction = { frac ->
                                    val dur = exoPlayer.duration
                                    if (dur > 0L) {
                                        exoPlayer.seekTo((dur * frac.coerceIn(0f, 1f)).toLong())
                                        progressState.floatValue = frac.coerceIn(0f, 1f)
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .align(Alignment.BottomCenter)
                                    .navigationBarsPadding()
                            )
                        }
                    }
                }
            }
        }

        // Transient toast pill
        AnimatedVisibility(
            visible = toastMsg != null,
            enter = fadeIn(tween(300, easing = KiloMotion.Enter)),
            exit = fadeOut(tween(260, easing = KiloMotion.Exit)),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 64.dp)
        ) {
            Surface(color = Color(0xDD000000), shape = RoundedCornerShape(50)) {
                Text(
                    text = toastMsg.orEmpty(),
                    color = Color.White,
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                )
            }
        }

        // Minimal clean top overlay: subtle topic pill left + crisp translucent icon pills right
        if (!state.activeTopicLabel.isNullOrBlank()) {
            Surface(
                color = Color(0x66000000),
                shape = RoundedCornerShape(50),
                modifier = Modifier
                    .statusBarsPadding()
                    .padding(start = 14.dp, top = 14.dp)
                    .align(Alignment.TopStart)
                    .clickable { FeedStore.ensureShortsLoaded(forceRefresh = true) }
            ) {
                Text(
                    text = state.activeTopicLabel.orEmpty(),
                    color = Color(0xEEFFFFFF),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .statusBarsPadding()
                .padding(end = 12.dp, top = 10.dp)
                .align(Alignment.TopEnd)
        ) {
            AnimatedVisibility(
                visible = state.isLoadingMore,
                enter = fadeIn(tween(320, easing = KiloMotion.Enter)),
                exit = fadeOut(tween(260, easing = KiloMotion.Exit))
            ) {
                CircularProgressIndicator(
                    color = Color.White,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(18.dp)
                )
            }
            Surface(
                color = Color(0x66000000),
                shape = CircleShape,
                modifier = Modifier
                    .size(38.dp)
                    .clickable { FeedStore.ensureShortsLoaded(forceRefresh = true) }
            ) {
                Box(contentAlignment = Alignment.Center) {
                    AnimatedRefreshIcon(
                        isSpinning = state.isLoading,
                        contentDescription = "Muat ulang Shorts",
                        tint = Color.White,
                        size = 20.dp
                    )
                }
            }
            Surface(
                color = Color(0x66000000),
                shape = CircleShape,
                modifier = Modifier
                    .size(38.dp)
                    .clickable(onClick = onOpenSearch)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = "Cari video",
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }

    // Comments Sheet for active Short (with inline composer)
    if (commentsForItem != null) {
        val activeShort = commentsForItem!!
        val shortVid = YouTubeExtrasApi.extractVideoId(activeShort.url)
        var shortDraft by remember { mutableStateOf("") }
        var postingShortComment by remember { mutableStateOf(false) }
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(onDismissRequest = { commentsForItem = null }, sheetState = sheetState) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 24.dp)
            ) {
                Text(
                    text = "${s.comments} (${commentsList.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
                if (!shortVid.isNullOrBlank()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = shortDraft,
                            onValueChange = { shortDraft = it },
                            placeholder = {
                                Text(
                                    when (currentLang.code) {
                                        "en" -> if (session.isLoggedIn) "Add a comment..." else "Login to comment"
                                        "ja" -> if (session.isLoggedIn) "コメントを追加..." else "コメントするにはログイン"
                                        else -> if (session.isLoggedIn) "Tulis komentar..." else "Login untuk berkomentar"
                                    }
                                )
                            },
                            singleLine = true,
                            enabled = session.isLoggedIn && !postingShortComment,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            enabled = session.isLoggedIn && shortDraft.isNotBlank() && !postingShortComment,
                            onClick = {
                                val text = shortDraft.trim()
                                postingShortComment = true
                                scope.launch {
                                    InnerTubeClient.postComment(session, shortVid, text)
                                        .onSuccess {
                                            shortDraft = ""
                                            toastMsg = when (currentLang.code) {
                                                "en" -> "Comment posted!"
                                                "ja" -> "コメントを投稿しました"
                                                else -> "Komentar terkirim!"
                                            }
                                        }
                                        .onFailure { err ->
                                            toastMsg = err.localizedMessage ?: "Gagal mengirim komentar"
                                        }
                                    postingShortComment = false
                                }
                            }
                        ) {
                            if (postingShortComment) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            } else {
                                Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Kirim")
                            }
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
                }
                when {
                    commentsLoading -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(200.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator()
                        }
                    }
                    commentsList.isEmpty() -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(150.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Tidak ada komentar atau komentar dinonaktifkan.",
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    else -> {
                        LazyColumn(
                            contentPadding = PaddingValues(vertical = 8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            items(commentsList, key = { it.id }) { comment ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.Top,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    if (!comment.authorAvatarUrl.isNullOrBlank()) {
                                        AsyncImage(
                                            model = comment.authorAvatarUrl,
                                            contentDescription = comment.authorName,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .size(32.dp)
                                                .clip(CircleShape)
                                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = comment.authorName,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = comment.text,
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Save Short to Playlist Sheet
    val targetSave = saveTargetItem
    if (targetSave != null) {
        val vid = YouTubeExtrasApi.extractVideoId(targetSave.url).orEmpty()
        SaveToPlaylistSheet(
            videoId = vid,
            videoTitle = targetSave.title,
            onDismiss = { saveTargetItem = null },
            onFeedback = { msg -> toastMsg = msg }
        )
    }
}

@Composable
private fun ShortsProgressBar(
    progressState: State<Float>,
    onSeekFraction: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .height(22.dp)
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    if (size.width > 0) onSeekFraction(offset.x / size.width.toFloat())
                }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures { change, _ ->
                    change.consume()
                    if (size.width > 0) onSeekFraction(change.position.x / size.width.toFloat())
                }
            },
        contentAlignment = Alignment.BottomCenter
    ) {
        LinearProgressIndicator(
            progress = { progressState.value },
            color = Color(0xFFFF3B30),
            trackColor = Color(0x55FFFFFF),
            modifier = Modifier
                .fillMaxWidth()
                .height(3.dp)
        )
    }
}

@Composable
private fun ShortsActionButton(
    icon: ImageVector,
    label: String,
    tint: Color = Color.White,
    trigger: Any? = null,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.clickable(onClick = onClick)
    ) {
        Surface(
            color = Color(0x78000000),
            shape = CircleShape,
            modifier = Modifier.size(46.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                AnimatedPopIcon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = tint,
                    size = 23.dp,
                    trigger = trigger
                )
            }
        }
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = label,
            color = Color.White,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Medium
        )
    }
}
