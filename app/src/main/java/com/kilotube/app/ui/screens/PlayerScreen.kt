package com.kilotube.app.ui.screens

import android.content.Context
import android.content.pm.ActivityInfo
import android.media.AudioManager
import android.net.Uri
import android.view.ViewGroup
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.automirrored.rounded.Comment
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Brightness6
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ClosedCaption
import androidx.compose.material.icons.rounded.ClosedCaptionOff
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.ThumbDown
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.hls.HlsMediaSource
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.source.MergingMediaSource
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import androidx.media3.exoplayer.source.SingleSampleMediaSource
import androidx.media3.ui.PlayerView
import coil3.compose.AsyncImage
import com.kilotube.app.MainActivity
import com.kilotube.app.data.AudioTrackOption
import com.kilotube.app.data.CommentItem
import com.kilotube.app.data.MusicPlayerController
import com.kilotube.app.data.OkHttpDownloader
import com.kilotube.app.data.SponsorSegment
import com.kilotube.app.data.SubtitleOption
import com.kilotube.app.data.VideoCardItem
import com.kilotube.app.data.VideoDetail
import com.kilotube.app.data.VideoStreamOption
import com.kilotube.app.data.YouTubeExtrasApi
import com.kilotube.app.data.YouTubeRepository
import com.kilotube.app.data.formatCount
import com.kilotube.app.ui.components.CompactVideoRow
import com.kilotube.app.ui.components.LiveChatPanel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val PLAYBACK_SPEEDS = listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 1.75f, 2.0f)

@OptIn(UnstableApi::class)
@kotlin.OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayerScreen(
    initialVideoUrl: String,
    activity: MainActivity,
    isInPip: Boolean,
    onOpenChannel: (String) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val audioManager = remember {
        context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    }

    var currentUrl by remember(initialVideoUrl) { mutableStateOf(initialVideoUrl) }
    var detail by remember { mutableStateOf<VideoDetail?>(null) }
    var selectedStream by remember { mutableStateOf<VideoStreamOption?>(null) }
    var selectedAudioTrack by remember { mutableStateOf<AudioTrackOption?>(null) }
    var selectedSubtitle by remember { mutableStateOf<SubtitleOption?>(null) }
    var playbackSpeed by remember { mutableFloatStateOf(1.0f) }
    var backgroundAudioEnabled by remember { mutableStateOf(false) }

    var isLoading by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var playerError by remember { mutableStateOf<String?>(null) }
    var isFullscreen by remember { mutableStateOf(false) }
    var expandDescription by remember { mutableStateOf(false) }
    var reloadNonce by remember { mutableStateOf(0) }

    // Sheets & panels
    var showQualitySheet by remember { mutableStateOf(false) }
    var showAudioSheet by remember { mutableStateOf(false) }
    var showSubtitleSheet by remember { mutableStateOf(false) }
    var showSpeedSheet by remember { mutableStateOf(false) }
    var showCommentsSheet by remember { mutableStateOf(false) }
    var showLiveChat by remember { mutableStateOf(false) }

    // Extras (SponsorBlock + RYD + Comments)
    var sponsorSegments by remember { mutableStateOf<List<SponsorSegment>>(emptyList()) }
    var skippedSegmentStarts by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var sponsorToastText by remember { mutableStateOf<String?>(null) }
    var dislikeCount by remember { mutableStateOf<Long?>(null) }
    var comments by remember { mutableStateOf<List<CommentItem>>(emptyList()) }
    var commentsLoading by remember { mutableStateOf(false) }
    var commentsLoadedForUrl by remember { mutableStateOf<String?>(null) }

    // Gesture feedback overlays
    var seekFeedback by remember { mutableStateOf<String?>(null) }
    var gestureFeedback by remember { mutableStateOf<Pair<Boolean, String>?>(null) } // true = brightness, false = volume
    var currentBrightness by remember {
        mutableFloatStateOf(
            activity.window.attributes.screenBrightness.takeIf { it in 0f..1f } ?: 0.5f
        )
    }

    var playerViewRef by remember { mutableStateOf<PlayerView?>(null) }

    val dataSourceFactory = remember {
        OkHttpDataSource.Factory(OkHttpDownloader.playbackClient)
    }

    val exoPlayer = remember {
        ExoPlayer.Builder(context)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                    .setUsage(C.USAGE_MEDIA)
                    .build(),
                true
            )
            .setHandleAudioBecomingNoisy(true)
            .build()
    }

    fun playOption(
        videoDetail: VideoDetail,
        option: VideoStreamOption?,
        subtitle: SubtitleOption?,
        preservePosition: Boolean,
        audioOverride: AudioTrackOption? = selectedAudioTrack
    ) {
        val resumePos = if (preservePosition) exoPlayer.currentPosition.coerceAtLeast(0L) else 0L
        playerError = null

        val effectiveAudioUrl = audioOverride?.url ?: option?.audioUrl
        val baseSource: MediaSource? = when {
            videoDetail.isLive && !videoDetail.hlsUrl.isNullOrBlank() -> {
                HlsMediaSource.Factory(dataSourceFactory)
                    .createMediaSource(MediaItem.fromUri(videoDetail.hlsUrl))
            }
            option != null && !option.isMuxed && !effectiveAudioUrl.isNullOrBlank() -> {
                val videoSource = ProgressiveMediaSource.Factory(dataSourceFactory)
                    .createMediaSource(MediaItem.fromUri(option.videoUrl))
                val audioSource = ProgressiveMediaSource.Factory(dataSourceFactory)
                    .createMediaSource(MediaItem.fromUri(effectiveAudioUrl))
                MergingMediaSource(true, videoSource, audioSource)
            }
            option != null -> {
                ProgressiveMediaSource.Factory(dataSourceFactory)
                    .createMediaSource(MediaItem.fromUri(option.videoUrl))
            }
            !videoDetail.hlsUrl.isNullOrBlank() -> {
                HlsMediaSource.Factory(dataSourceFactory)
                    .createMediaSource(MediaItem.fromUri(videoDetail.hlsUrl))
            }
            else -> null
        }

        if (baseSource == null) {
            playerError = "Stream video tidak tersedia."
            return
        }

        val finalSource: MediaSource = if (subtitle != null && !videoDetail.isLive) {
            val subConfig = MediaItem.SubtitleConfiguration.Builder(Uri.parse(subtitle.url))
                .setMimeType(subtitle.mimeType)
                .setLanguage(subtitle.languageTag)
                .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
                .build()
            val subSource = SingleSampleMediaSource.Factory(dataSourceFactory)
                .createMediaSource(subConfig, C.TIME_UNSET)
            MergingMediaSource(baseSource, subSource)
        } else {
            baseSource
        }

        exoPlayer.setMediaSource(finalSource)
        exoPlayer.playbackParameters = PlaybackParameters(playbackSpeed)
        exoPlayer.prepare()
        if (resumePos > 0L) {
            exoPlayer.seekTo(resumePos)
        }
        exoPlayer.playWhenReady = true
    }

    // Toggle auto-PiP when user is actively watching a video (and not background-audio-only)
    LaunchedEffect(backgroundAudioEnabled, detail) {
        activity.pipEnabledForPlayer = !backgroundAudioEnabled && detail != null
    }
    DisposableEffect(Unit) {
        onDispose { activity.pipEnabledForPlayer = false }
    }

    // Fallback: adaptive -> muxed -> HLS
    DisposableEffect(exoPlayer, detail, selectedStream, selectedSubtitle) {
        val listener = object : Player.Listener {
            override fun onPlayerError(error: PlaybackException) {
                val currentDetail = detail
                val currentOption = selectedStream
                if (currentDetail != null) {
                    if (selectedSubtitle != null) {
                        // Retry without subtitle if subtitle track caused error
                        selectedSubtitle = null
                        playOption(currentDetail, currentOption, null, preservePosition = true)
                        return
                    }
                    if (currentOption != null && !currentOption.isMuxed) {
                        val muxedFallback = currentDetail.streamOptions.firstOrNull { it.isMuxed }
                        if (muxedFallback != null) {
                            selectedStream = muxedFallback
                            playOption(currentDetail, muxedFallback, null, preservePosition = true)
                            return
                        }
                    }
                    if (!currentDetail.hlsUrl.isNullOrBlank() && currentOption != null) {
                        selectedStream = null
                        val hlsSource = HlsMediaSource.Factory(dataSourceFactory)
                            .createMediaSource(MediaItem.fromUri(currentDetail.hlsUrl))
                        exoPlayer.setMediaSource(hlsSource)
                        exoPlayer.prepare()
                        exoPlayer.playWhenReady = true
                        return
                    }
                }
                playerError = error.localizedMessage ?: "Gagal memutar stream"
            }
        }
        exoPlayer.addListener(listener)
        onDispose { exoPlayer.removeListener(listener) }
    }

    // Respect Background Audio & PiP on Lifecycle events
    DisposableEffect(lifecycleOwner, backgroundAudioEnabled) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE) {
                if (!backgroundAudioEnabled && !activity.isInPictureInPictureMode) {
                    exoPlayer.pause()
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            exoPlayer.release()
            activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            WindowCompat.getInsetsController(activity.window, activity.window.decorView)
                .show(WindowInsetsCompat.Type.systemBars())
        }
    }

    // Fullscreen orientation & system bars
    LaunchedEffect(isFullscreen) {
        val controller = WindowCompat.getInsetsController(activity.window, activity.window.decorView)
        if (isFullscreen) {
            activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.systemBars())
        } else {
            activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            val lp = activity.window.attributes
            lp.screenBrightness = android.view.WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
            activity.window.attributes = lp
            controller.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    // SponsorBlock auto-skip loop
    LaunchedEffect(sponsorSegments, detail?.url) {
        if (sponsorSegments.isEmpty()) return@LaunchedEffect
        while (true) {
            if (exoPlayer.isPlaying) {
                val pos = exoPlayer.currentPosition
                val hit = sponsorSegments.firstOrNull { seg ->
                    pos in seg.startMs until (seg.endMs - 400L) &&
                        seg.startMs !in skippedSegmentStarts
                }
                if (hit != null) {
                    skippedSegmentStarts = skippedSegmentStarts + hit.startMs
                    exoPlayer.seekTo(hit.endMs)
                    sponsorToastText = "${YouTubeExtrasApi.categoryLabel(hit.category)} dilewati"
                }
            }
            delay(500L)
        }
    }

    // Clear transient pills smoothly
    LaunchedEffect(seekFeedback) {
        if (seekFeedback != null) {
            delay(750L)
            seekFeedback = null
        }
    }
    LaunchedEffect(sponsorToastText) {
        if (sponsorToastText != null) {
            delay(2000L)
            sponsorToastText = null
        }
    }
    LaunchedEffect(gestureFeedback) {
        if (gestureFeedback != null) {
            delay(900L)
            gestureFeedback = null
        }
    }

    BackHandler(enabled = isFullscreen || showLiveChat) {
        when {
            isFullscreen -> isFullscreen = false
            showLiveChat -> showLiveChat = false
        }
    }

    // Load video + SponsorBlock + RYD in parallel
    LaunchedEffect(currentUrl, reloadNonce) {
        MusicPlayerController.pause()
        isLoading = true
        errorMessage = null
        playerError = null
        expandDescription = false
        showLiveChat = false
        selectedSubtitle = null
        sponsorSegments = emptyList()
        skippedSegmentStarts = emptySet()
        dislikeCount = null
        comments = emptyList()
        commentsLoadedForUrl = null
        exoPlayer.stop()

        YouTubeRepository.getVideoDetail(currentUrl)
            .onSuccess { fetched ->
                detail = fetched
                val preferred = fetched.streamOptions
                    .firstOrNull { !it.isMuxed && it.height in 720..1080 }
                    ?: fetched.streamOptions.firstOrNull { it.height <= 1080 }
                    ?: fetched.streamOptions.firstOrNull()
                selectedStream = preferred
                val defaultAudio = fetched.audioTracks.firstOrNull { it.isOriginal }
                    ?: fetched.audioTracks.firstOrNull()
                selectedAudioTrack = defaultAudio
                isLoading = false
                playOption(fetched, preferred, null, preservePosition = false, audioOverride = defaultAudio)

                val vid = fetched.videoId
                if (!vid.isNullOrBlank()) {
                    launch {
                        sponsorSegments = YouTubeExtrasApi.fetchSponsorSegments(vid)
                    }
                    launch {
                        dislikeCount = YouTubeExtrasApi.fetchDislikeCount(vid)
                    }
                }
            }
            .onFailure { err ->
                errorMessage = err.localizedMessage ?: "Gagal mengambil info video"
                isLoading = false
            }
    }

    fun openComments() {
        showCommentsSheet = true
        if (commentsLoadedForUrl != currentUrl && !commentsLoading) {
            scope.launch {
                commentsLoading = true
                YouTubeRepository.getComments(currentUrl)
                    .onSuccess {
                        comments = it
                        commentsLoadedForUrl = currentUrl
                    }
                commentsLoading = false
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(if (isFullscreen || isInPip) Color.Black else MaterialTheme.colorScheme.background)
            .then(
                if (isFullscreen || isInPip) Modifier else Modifier.statusBarsPadding().navigationBarsPadding()
            )
    ) {
        // Player Box with Double-Tap Seek & Swipe Brightness/Volume
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (isFullscreen || isInPip) Modifier.fillMaxSize() else Modifier.aspectRatio(16f / 9f)
                )
                .background(Color.Black)
                .pointerInput(isInPip, isFullscreen) {
                    if (isInPip) return@pointerInput
                    detectTapGestures(
                        onTap = {
                            val pv = playerViewRef ?: return@detectTapGestures
                            if (pv.isControllerFullyVisible) pv.hideController() else pv.showController()
                        },
                        onDoubleTap = { offset ->
                            val isRight = offset.x > size.width / 2f
                            val delta = if (isRight) 10_000L else -10_000L
                            val target = (exoPlayer.currentPosition + delta)
                                .coerceIn(0L, exoPlayer.duration.coerceAtLeast(0L))
                            exoPlayer.seekTo(target)
                            seekFeedback = if (isRight) "+10 dtk" else "-10 dtk"
                        }
                    )
                }
                .pointerInput(isFullscreen, isInPip) {
                    if (!isFullscreen || isInPip) return@pointerInput
                    detectVerticalDragGestures { change, dragAmount ->
                        change.consume()
                        val isRight = change.position.x > size.width / 2f
                        val deltaNorm = -dragAmount / size.height.coerceAtLeast(1)
                        if (isRight) {
                            val maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
                            val curVol = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
                            val nextVol = (curVol + deltaNorm * maxVol * 1.4f)
                                .toInt().coerceIn(0, maxVol)
                            audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, nextVol, 0)
                            val pct = ((nextVol.toFloat() / maxVol.coerceAtLeast(1)) * 100).toInt()
                            gestureFeedback = false to "$pct%"
                        } else {
                            val nextBright = (currentBrightness + deltaNorm * 1.4f).coerceIn(0.05f, 1.0f)
                            currentBrightness = nextBright
                            val lp = activity.window.attributes
                            lp.screenBrightness = nextBright
                            activity.window.attributes = lp
                            gestureFeedback = true to "${(nextBright * 100).toInt()}%"
                        }
                    }
                }
        ) {
            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        player = exoPlayer
                        useController = !isInPip
                        setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING)
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                        playerViewRef = this
                    }
                },
                update = { pv ->
                    pv.useController = !isInPip
                    if (isInPip) pv.hideController()
                },
                modifier = Modifier.fillMaxSize()
            )

            if (!isInPip) {
                // Top overlay controls
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(color = Color(0x88000000), shape = CircleShape) {
                        IconButton(
                            onClick = { if (isFullscreen) isFullscreen = false else onBack() },
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Kembali",
                                tint = Color.White
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        val currentDetail = detail
                        if (currentDetail != null && !currentDetail.isLive) {
                            if (currentDetail.subtitles.isNotEmpty()) {
                                Surface(color = Color(0x88000000), shape = CircleShape) {
                                    IconButton(
                                        onClick = { showSubtitleSheet = true },
                                        modifier = Modifier.size(36.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (selectedSubtitle != null) {
                                                Icons.Rounded.ClosedCaption
                                            } else {
                                                Icons.Rounded.ClosedCaptionOff
                                            },
                                            contentDescription = "Subtitle",
                                            tint = if (selectedSubtitle != null) MaterialTheme.colorScheme.primary else Color.White,
                                            modifier = Modifier.size(19.dp)
                                        )
                                    }
                                }
                            }

                            Surface(
                                color = Color(0x88000000),
                                shape = RoundedCornerShape(20.dp),
                                modifier = Modifier.clickable { showSpeedSheet = true }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Rounded.Speed, null, tint = Color.White, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(3.dp))
                                    Text(
                                        text = "${playbackSpeed}x",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White
                                    )
                                }
                            }
                        }

                        if (currentDetail != null && currentDetail.streamOptions.isNotEmpty() && !currentDetail.isLive) {
                            Surface(
                                color = Color(0x88000000),
                                shape = RoundedCornerShape(20.dp),
                                modifier = Modifier.clickable { showQualitySheet = true }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Rounded.HighQuality, null, tint = Color.White, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(3.dp))
                                    Text(
                                        text = selectedStream?.label ?: "Auto",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White
                                    )
                                }
                            }
                        }

                        Surface(color = Color(0x88000000), shape = CircleShape) {
                            IconButton(
                                onClick = { activity.enterVideoPip() },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PictureInPictureAlt,
                                    contentDescription = "PiP",
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }

                        Surface(color = Color(0x88000000), shape = CircleShape) {
                            IconButton(
                                onClick = { isFullscreen = !isFullscreen },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    imageVector = if (isFullscreen) Icons.Rounded.FullscreenExit else Icons.Rounded.Fullscreen,
                                    contentDescription = "Layar penuh",
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }

                // Double-tap seek feedback badge
                androidx.compose.animation.AnimatedVisibility(
                    visible = seekFeedback != null,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier.align(Alignment.Center)
                ) {
                    Surface(
                        color = Color(0xCC000000),
                        shape = RoundedCornerShape(24.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (seekFeedback?.startsWith("+") == true) {
                                    Icons.Rounded.FastForward
                                } else {
                                    Icons.Rounded.FastRewind
                                },
                                contentDescription = null,
                                tint = Color.White
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = seekFeedback.orEmpty(),
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                // Gesture feedback pill (Brightness / Volume)
                androidx.compose.animation.AnimatedVisibility(
                    visible = gestureFeedback != null,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 56.dp)
                ) {
                    val info = gestureFeedback
                    if (info != null) {
                        Surface(
                            color = Color(0xCC000000),
                            shape = RoundedCornerShape(20.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = if (info.first) Icons.Rounded.Brightness6 else Icons.AutoMirrored.Rounded.VolumeUp,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(info.second, color = Color.White, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }

                // SponsorBlock toast pill
                androidx.compose.animation.AnimatedVisibility(
                    visible = sponsorToastText != null,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 14.dp)
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.primary,
                        shape = RoundedCornerShape(20.dp)
                    ) {
                        Text(
                            text = sponsorToastText.orEmpty(),
                            color = MaterialTheme.colorScheme.onPrimary,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                        )
                    }
                }
            }

            if (isLoading) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0x99000000)),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = Color.White)
                }
            } else if (playerError != null && !isInPip) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xCC000000))
                        .padding(16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = playerError.orEmpty(),
                            color = Color.White,
                            style = MaterialTheme.typography.bodySmall,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Button(onClick = { reloadNonce++ }) {
                            Text("Muat ulang")
                        }
                    }
                }
            }
        }

        if (!isFullscreen && !isInPip) {
            if (showLiveChat && detail?.videoId != null) {
                LiveChatPanel(
                    videoId = detail!!.videoId!!,
                    onClose = { showLiveChat = false },
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                )
            } else {
                when {
                    isLoading -> {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Mengambil info video...",
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    errorMessage != null -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = "Gagal memuat video",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = errorMessage.orEmpty(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(14.dp))
                                Button(onClick = { reloadNonce++ }) {
                                    Text("Coba lagi")
                                }
                            }
                        }
                    }

                    detail != null -> {
                        val info = detail!!
                        LazyColumn(
                            contentPadding = PaddingValues(bottom = 24.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            item {
                                Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
                                    Text(
                                        text = info.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onBackground
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    val stats = buildList {
                                        if (info.viewCount >= 0) add("${formatCount(info.viewCount)} views")
                                        if (!info.uploadDate.isNullOrBlank()) add(info.uploadDate)
                                        selectedStream?.let { add(it.label) }
                                        if (sponsorSegments.isNotEmpty()) add("SponsorBlock (${sponsorSegments.size})")
                                    }.joinToString(" • ")
                                    Text(
                                        text = stats,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )

                                    Spacer(modifier = Modifier.height(12.dp))

                                    // Channel row (clickable -> ChannelScreen)
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable(enabled = !info.uploaderUrl.isNullOrBlank()) {
                                                info.uploaderUrl?.let(onOpenChannel)
                                            }
                                            .padding(vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(40.dp)
                                                    .clip(CircleShape)
                                                    .background(MaterialTheme.colorScheme.surfaceVariant),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                if (!info.uploaderAvatarUrl.isNullOrBlank()) {
                                                    AsyncImage(
                                                        model = info.uploaderAvatarUrl,
                                                        contentDescription = info.uploaderName,
                                                        contentScale = ContentScale.Crop,
                                                        modifier = Modifier.fillMaxSize()
                                                    )
                                                } else {
                                                    Text(
                                                        text = info.uploaderName.take(1).uppercase(),
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                }
                                            }
                                            Spacer(modifier = Modifier.width(10.dp))
                                            Column {
                                                Text(
                                                    text = info.uploaderName,
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.SemiBold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                if (info.subscriberCount >= 0) {
                                                    Text(
                                                        text = "${formatCount(info.subscriberCount)} subscribers",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                            }
                                        }

                                        // Like + Return YouTube Dislike pill
                                        if (info.likeCount >= 0 || dislikeCount != null) {
                                            Surface(
                                                color = MaterialTheme.colorScheme.surfaceVariant,
                                                shape = RoundedCornerShape(20.dp)
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    if (info.likeCount >= 0) {
                                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                                            Icon(Icons.Rounded.ThumbUp, "Like", modifier = Modifier.size(15.dp))
                                                            Spacer(modifier = Modifier.width(4.dp))
                                                            Text(formatCount(info.likeCount), style = MaterialTheme.typography.labelMedium)
                                                        }
                                                    }
                                                    val dis = dislikeCount
                                                    if (dis != null) {
                                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                                            Icon(Icons.Rounded.ThumbDown, "Dislike", modifier = Modifier.size(15.dp))
                                                            Spacer(modifier = Modifier.width(4.dp))
                                                            Text(formatCount(dis), style = MaterialTheme.typography.labelMedium)
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(10.dp))

                                    // Quick action chips row
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        if (info.isLive && !info.videoId.isNullOrBlank()) {
                                            item {
                                                FilterChip(
                                                    selected = showLiveChat,
                                                    onClick = { showLiveChat = true },
                                                    leadingIcon = {
                                                        Icon(Icons.AutoMirrored.Rounded.Chat, null, modifier = Modifier.size(16.dp))
                                                    },
                                                    label = { Text("Live Chat") }
                                                )
                                            }
                                        }
                                        item {
                                            FilterChip(
                                                selected = false,
                                                onClick = { openComments() },
                                                leadingIcon = {
                                                    Icon(Icons.AutoMirrored.Rounded.Comment, null, modifier = Modifier.size(16.dp))
                                                },
                                                label = { Text("Komentar") }
                                            )
                                        }
                                        if (info.audioTracks.size > 1) {
                                            item {
                                                FilterChip(
                                                    selected = false,
                                                    onClick = { showAudioSheet = true },
                                                    leadingIcon = {
                                                        Icon(Icons.Rounded.RecordVoiceOver, null, modifier = Modifier.size(16.dp))
                                                    },
                                                    label = { Text(selectedAudioTrack?.label ?: "Audio") }
                                                )
                                            }
                                        }
                                        item {
                                            FilterChip(
                                                selected = backgroundAudioEnabled,
                                                onClick = { backgroundAudioEnabled = !backgroundAudioEnabled },
                                                leadingIcon = {
                                                    Icon(Icons.Rounded.Headphones, null, modifier = Modifier.size(16.dp))
                                                },
                                                label = { Text("BG Audio") }
                                            )
                                        }
                                        item {
                                            FilterChip(
                                                selected = false,
                                                onClick = { activity.enterVideoPip() },
                                                leadingIcon = {
                                                    Icon(Icons.Rounded.PictureInPictureAlt, null, modifier = Modifier.size(16.dp))
                                                },
                                                label = { Text("PiP") }
                                            )
                                        }
                                    }

                                    if (info.description.isNotBlank()) {
                                        Spacer(modifier = Modifier.height(10.dp))
                                        Surface(
                                            color = MaterialTheme.colorScheme.surfaceVariant,
                                            shape = RoundedCornerShape(14.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable { expandDescription = !expandDescription }
                                        ) {
                                            Column(modifier = Modifier.padding(12.dp)) {
                                                Text(
                                                    text = if (expandDescription) info.description else info.description.take(220),
                                                    style = MaterialTheme.typography.bodySmall,
                                                    maxLines = if (expandDescription) Int.MAX_VALUE else 3,
                                                    overflow = TextOverflow.Ellipsis,
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                                if (info.description.length > 220) {
                                                    Spacer(modifier = Modifier.height(4.dp))
                                                    Text(
                                                        text = if (expandDescription) "Tutup" else "Selengkapnya",
                                                        style = MaterialTheme.typography.labelMedium,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = MaterialTheme.colorScheme.primary
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                                HorizontalDivider(
                                    modifier = Modifier.padding(vertical = 4.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant
                                )
                                Text(
                                    text = "Video terkait",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                                )
                            }

                            items(info.relatedVideos, key = { it.url }) { related: VideoCardItem ->
                                CompactVideoRow(
                                    item = related,
                                    onClick = { currentUrl = related.url }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Quality Sheet
    if (showQualitySheet && detail != null) {
        ModalBottomSheet(onDismissRequest = { showQualitySheet = false }) {
            Column(modifier = Modifier.padding(bottom = 24.dp)) {
                Text(
                    text = "Pilih Kualitas Video",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)
                )
                detail!!.streamOptions.forEach { option ->
                    val isSelected = option == selectedStream
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                selectedStream = option
                                showQualitySheet = false
                                playOption(detail!!, option, selectedSubtitle, preservePosition = true)
                            }
                            .padding(horizontal = 20.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = option.label,
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                            )
                            Text(
                                text = if (option.isMuxed) "Video + Audio jadi satu" else "Adaptive HD (video + audio digabung)",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (isSelected) {
                            Icon(Icons.Rounded.Check, "Aktif", tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
        }
    }

    // Audio Track Sheet (Original vs Dubbing)
    if (showAudioSheet && detail != null) {
        ModalBottomSheet(onDismissRequest = { showAudioSheet = false }) {
            Column(modifier = Modifier.padding(bottom = 24.dp)) {
                Text(
                    text = "Pilih Track Audio",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)
                )
                detail!!.audioTracks.forEach { track ->
                    val isSelected = track.id == selectedAudioTrack?.id
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                selectedAudioTrack = track
                                showAudioSheet = false
                                playOption(
                                    detail!!,
                                    selectedStream,
                                    selectedSubtitle,
                                    preservePosition = true,
                                    audioOverride = track
                                )
                            }
                            .padding(horizontal = 20.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = track.label,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                        )
                        if (isSelected) {
                            Icon(Icons.Rounded.Check, "Aktif", tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
        }
    }

    // Subtitle / CC Sheet
    if (showSubtitleSheet && detail != null) {
        ModalBottomSheet(onDismissRequest = { showSubtitleSheet = false }) {
            Column(modifier = Modifier.padding(bottom = 24.dp)) {
                Text(
                    text = "Subtitle / CC",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            selectedSubtitle = null
                            showSubtitleSheet = false
                            playOption(detail!!, selectedStream, null, preservePosition = true)
                        }
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Nonaktif", style = MaterialTheme.typography.bodyLarge)
                    if (selectedSubtitle == null) {
                        Icon(Icons.Rounded.Check, "Aktif", tint = MaterialTheme.colorScheme.primary)
                    }
                }
                LazyColumn(modifier = Modifier.fillMaxWidth()) {
                    items(detail!!.subtitles) { sub ->
                        val isSelected = sub == selectedSubtitle
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    selectedSubtitle = sub
                                    showSubtitleSheet = false
                                    playOption(detail!!, selectedStream, sub, preservePosition = true)
                                }
                                .padding(horizontal = 20.dp, vertical = 14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = sub.label,
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                            )
                            if (isSelected) {
                                Icon(Icons.Rounded.Check, "Aktif", tint = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
            }
        }
    }

    // Speed Sheet
    if (showSpeedSheet) {
        ModalBottomSheet(onDismissRequest = { showSpeedSheet = false }) {
            Column(modifier = Modifier.padding(bottom = 24.dp)) {
                Text(
                    text = "Kecepatan Putar",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)
                )
                PLAYBACK_SPEEDS.forEach { speed ->
                    val isSelected = speed == playbackSpeed
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                playbackSpeed = speed
                                exoPlayer.playbackParameters = PlaybackParameters(speed)
                                showSpeedSheet = false
                            }
                            .padding(horizontal = 20.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = if (speed == 1.0f) "1.0x (Normal)" else "${speed}x",
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                        )
                        if (isSelected) {
                            Icon(Icons.Rounded.Check, "Aktif", tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
        }
    }

    // Comments Sheet
    if (showCommentsSheet) {
        ModalBottomSheet(onDismissRequest = { showCommentsSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 24.dp)
            ) {
                Text(
                    text = "Komentar (${comments.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)

                when {
                    commentsLoading -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(220.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator()
                        }
                    }
                    comments.isEmpty() -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(160.dp),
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
                            items(comments, key = { it.id }) { comment ->
                                CommentRow(
                                    comment = comment,
                                    onAuthorClick = {
                                        comment.authorUrl?.let { url ->
                                            showCommentsSheet = false
                                            onOpenChannel(url)
                                        }
                                    }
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
private fun CommentRow(
    comment: CommentItem,
    onAuthorClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.Top
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .clickable(enabled = !comment.authorUrl.isNullOrBlank(), onClick = onAuthorClick),
            contentAlignment = Alignment.Center
        ) {
            if (!comment.authorAvatarUrl.isNullOrBlank()) {
                AsyncImage(
                    model = comment.authorAvatarUrl,
                    contentDescription = comment.authorName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Text(
                    text = comment.authorName.take(1).uppercase(),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold
                )
            }
        }
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (comment.isPinned) {
                    Icon(
                        imageVector = Icons.Rounded.PushPin,
                        contentDescription = "Pinned",
                        modifier = Modifier.size(13.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
                Text(
                    text = comment.authorName,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (comment.isChannelOwner) FontWeight.Bold else FontWeight.SemiBold,
                    color = if (comment.isChannelOwner) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!comment.uploadDate.isNullOrBlank()) {
                    Text(
                        text = "• ${comment.uploadDate}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = comment.text,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(5.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (comment.likeText.isNotEmpty()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.ThumbUp,
                            contentDescription = null,
                            modifier = Modifier.size(13.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = comment.likeText,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (comment.isHearted) {
                    Icon(
                        imageVector = Icons.Rounded.Favorite,
                        contentDescription = "Disukai creator",
                        modifier = Modifier.size(13.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
                if (comment.replyCount > 0) {
                    Text(
                        text = "${comment.replyCount} balasan",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}
