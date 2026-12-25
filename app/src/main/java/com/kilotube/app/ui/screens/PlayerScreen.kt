package com.kilotube.app.ui.screens

import android.content.Context
import android.content.pm.ActivityInfo
import android.media.AudioManager
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.animation.animateContentSize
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
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.automirrored.rounded.Comment
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Brightness6
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ClosedCaption
import androidx.compose.material.icons.rounded.ClosedCaptionOff
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.ThumbDown
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.PlayerView
import coil3.compose.AsyncImage
import com.kilotube.app.MainActivity
import com.kilotube.app.data.CommentItem
import com.kilotube.app.data.VideoCardItem
import com.kilotube.app.data.VideoPlayerController
import com.kilotube.app.data.YouTubeExtrasApi
import com.kilotube.app.data.formatCount
import com.kilotube.app.ui.components.CompactVideoRow
import com.kilotube.app.ui.components.LiveChatPanel
import com.kilotube.app.ui.components.VideoDetailSkeleton
import com.kilotube.app.ui.components.VideoStageLoader
import kotlinx.coroutines.delay

private val PLAYBACK_SPEEDS = listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 1.75f, 2.0f)

@OptIn(UnstableApi::class)
@kotlin.OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayerScreen(
    activity: MainActivity,
    isInPip: Boolean,
    onOpenChannel: (String) -> Unit,
    onMinimize: () -> Unit
) {
    val context = LocalContext.current
    val state by VideoPlayerController.state.collectAsState()
    val exoPlayer = remember { VideoPlayerController.getOrCreatePlayer(context) }
    val audioManager = remember {
        context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    }

    var isFullscreen by remember { mutableStateOf(false) }
    var controllerVisible by remember { mutableStateOf(true) }
    var expandDescription by remember { mutableStateOf(false) }
    var showQualitySheet by remember { mutableStateOf(false) }
    var showAudioSheet by remember { mutableStateOf(false) }
    var showSubtitleSheet by remember { mutableStateOf(false) }
    var showSpeedSheet by remember { mutableStateOf(false) }
    var showCommentsSheet by remember { mutableStateOf(false) }
    var showLiveChat by remember { mutableStateOf(false) }

    var seekFeedback by remember { mutableStateOf<String?>(null) }
    var gestureFeedback by remember { mutableStateOf<Pair<Boolean, String>?>(null) }
    var currentBrightness by remember {
        mutableFloatStateOf(
            activity.window.attributes.screenBrightness.takeIf { it in 0f..1f } ?: 0.5f
        )
    }
    var playerViewRef by remember { mutableStateOf<PlayerView?>(null) }

    // Keep-screen-on is enforced at the MainActivity window level whenever KiloTube is open.
    val shouldKeepAwake = state.isExpanded && (state.isPlaying || state.isBuffering || state.isLoading)

    LaunchedEffect(state.activeUrl) {
        expandDescription = false
        showLiveChat = false
        controllerVisible = true
    }

    LaunchedEffect(state.backgroundAudioEnabled, state.detail, state.isExpanded) {
        activity.pipEnabledForPlayer = state.isExpanded && !state.backgroundAudioEnabled && state.detail != null
    }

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
            lp.screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
            activity.window.attributes = lp
            controller.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            activity.pipEnabledForPlayer = false
            activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            val lp = activity.window.attributes
            lp.screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
            activity.window.attributes = lp
            WindowCompat.getInsetsController(activity.window, activity.window.decorView)
                .show(WindowInsetsCompat.Type.systemBars())
        }
    }

    LaunchedEffect(seekFeedback) {
        if (seekFeedback != null) {
            delay(750L)
            seekFeedback = null
        }
    }
    LaunchedEffect(gestureFeedback) {
        if (gestureFeedback != null) {
            delay(900L)
            gestureFeedback = null
        }
    }

    BackHandler {
        when {
            isFullscreen -> isFullscreen = false
            showLiveChat -> showLiveChat = false
            else -> onMinimize()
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
        // 16:9 / Fullscreen Video Stage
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
                            VideoPlayerController.seekBy(if (isRight) 10_000L else -10_000L)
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
                        useController = !isInPip && state.errorMessage == null && !state.isLoading
                        keepScreenOn = shouldKeepAwake
                        controllerShowTimeoutMs = 3000
                        setShowBuffering(PlayerView.SHOW_BUFFERING_NEVER)
                        setControllerVisibilityListener(
                            PlayerView.ControllerVisibilityListener { visibility ->
                                controllerVisible = visibility == View.VISIBLE
                            }
                        )
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                        playerViewRef = this
                    }
                },
                update = { pv ->
                    val allowControls = !isInPip && state.errorMessage == null && !state.isLoading
                    pv.useController = allowControls
                    pv.keepScreenOn = shouldKeepAwake
                    if (!allowControls) pv.hideController()
                },
                modifier = Modifier.fillMaxSize()
            )

            // Opaque stage cover prevents stale frames from a previous video bleeding through
            if (state.errorMessage != null) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xFF0B0B0D)),
                    contentAlignment = Alignment.Center
                ) {
                    if (state.isWaitingRoom) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(horizontal = 24.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Schedule,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(44.dp)
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = "WAITING ROOM",
                                color = Color.White,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            // Custom animated halo + equalizer wave loader
            androidx.compose.animation.AnimatedVisibility(
                visible = state.isLoading || (state.isBuffering && state.playerError == null && state.errorMessage == null),
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                VideoStageLoader(
                    label = if (state.isLoading) "Menyiapkan video..." else "Buffering..."
                )
            }

            // Auto-hiding clean top scrim + compact controls synced with PlayerView!
            androidx.compose.animation.AnimatedVisibility(
                visible = !isInPip && (controllerVisible || state.isLoading || state.playerError != null || state.errorMessage != null),
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.align(Alignment.TopCenter)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color(0xAA000000), Color.Transparent)
                            )
                        )
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = { if (isFullscreen) isFullscreen = false else onMinimize() },
                            modifier = Modifier.size(38.dp)
                        ) {
                            Icon(
                                imageVector = if (isFullscreen) Icons.Rounded.FullscreenExit else Icons.Rounded.KeyboardArrowDown,
                                contentDescription = if (isFullscreen) "Keluar layar penuh" else "Perkecil video",
                                tint = Color.White,
                                modifier = Modifier.size(26.dp)
                            )
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val currentDetail = state.detail
                            if (currentDetail != null && !currentDetail.isLive) {
                                if (currentDetail.subtitles.isNotEmpty()) {
                                    IconButton(
                                        onClick = { showSubtitleSheet = true },
                                        modifier = Modifier.size(36.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (state.selectedSubtitle != null) {
                                                Icons.Rounded.ClosedCaption
                                            } else {
                                                Icons.Rounded.ClosedCaptionOff
                                            },
                                            contentDescription = "Subtitle",
                                            tint = if (state.selectedSubtitle != null) {
                                                MaterialTheme.colorScheme.primary
                                            } else Color.White,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }

                                Surface(
                                    color = Color(0x55000000),
                                    shape = RoundedCornerShape(50),
                                    modifier = Modifier.clickable { showSpeedSheet = true }
                                ) {
                                    Text(
                                        text = "${state.playbackSpeed}x",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                                    )
                                }

                                if (currentDetail.streamOptions.isNotEmpty()) {
                                    Surface(
                                        color = Color(0x55000000),
                                        shape = RoundedCornerShape(50),
                                        modifier = Modifier.clickable { showQualitySheet = true }
                                    ) {
                                        Text(
                                            text = state.selectedStream?.label?.substringBefore(" ") ?: "Auto",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = Color.White,
                                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                                        )
                                    }
                                }
                            }

                            IconButton(
                                onClick = { activity.enterVideoPip() },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PictureInPictureAlt,
                                    contentDescription = "PiP",
                                    tint = Color.White,
                                    modifier = Modifier.size(19.dp)
                                )
                            }

                            IconButton(
                                onClick = { isFullscreen = !isFullscreen },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    imageVector = if (isFullscreen) Icons.Rounded.FullscreenExit else Icons.Rounded.Fullscreen,
                                    contentDescription = "Layar penuh",
                                    tint = Color.White,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    }
                }
            }

            if (!isInPip) {
                // Double-tap seek feedback
                androidx.compose.animation.AnimatedVisibility(
                    visible = seekFeedback != null,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier.align(Alignment.Center)
                ) {
                    Surface(color = Color(0xCC000000), shape = RoundedCornerShape(24.dp)) {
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
                            Text(seekFeedback.orEmpty(), color = Color.White, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                // Brightness / Volume gesture pill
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
                        Surface(color = Color(0xCC000000), shape = RoundedCornerShape(20.dp)) {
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
                    visible = state.sponsorToastText != null,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 14.dp)
                ) {
                    Surface(color = MaterialTheme.colorScheme.primary, shape = RoundedCornerShape(50)) {
                        Text(
                            text = state.sponsorToastText.orEmpty(),
                            color = MaterialTheme.colorScheme.onPrimary,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                        )
                    }
                }

                if (state.playerError != null && !state.isLoading) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color(0xDD000000))
                            .padding(18.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = state.playerError.orEmpty(),
                                color = Color.White,
                                style = MaterialTheme.typography.bodySmall,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Button(onClick = { VideoPlayerController.reloadCurrent() }) {
                                Text("Muat ulang")
                            }
                        }
                    }
                }
            }
        }

        // Sleek Modern Metadata & Related Content
        val activeVideoId = state.detail?.videoId ?: state.activeUrl?.let { YouTubeExtrasApi.extractVideoId(it) }
        if (!isFullscreen && !isInPip) {
            if (showLiveChat && !activeVideoId.isNullOrBlank()) {
                LiveChatPanel(
                    videoId = activeVideoId,
                    onClose = { showLiveChat = false },
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                )
            } else {
                when {
                    state.isLoading -> {
                        VideoDetailSkeleton(modifier = Modifier.fillMaxSize())
                    }

                    state.isWaitingRoom -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(
                                    imageVector = Icons.Rounded.Schedule,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(40.dp)
                                )
                                Spacer(modifier = Modifier.height(12.dp))
                                Text(
                                    text = "Live belum dimulai",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = state.waitingRoomMessage
                                        ?: "Live streaming ini masih di waiting room.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(18.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    if (!activeVideoId.isNullOrBlank()) {
                                        Button(onClick = { showLiveChat = true }) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Rounded.Chat,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Live Chat")
                                        }
                                    }
                                    OutlinedButton(onClick = { VideoPlayerController.reloadCurrent() }) {
                                        Icon(
                                            imageVector = Icons.Rounded.Refresh,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Cek lagi")
                                    }
                                }
                            }
                        }
                    }

                    state.errorMessage != null -> {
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
                                    text = state.errorMessage.orEmpty(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(14.dp))
                                Button(onClick = { VideoPlayerController.reloadCurrent() }) {
                                    Text("Coba lagi")
                                }
                            }
                        }
                    }

                    state.detail != null -> {
                        val info = state.detail!!
                        LazyColumn(
                            contentPadding = PaddingValues(bottom = 28.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            item {
                                Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp)) {
                                    // Crisp Title
                                    Text(
                                        text = info.title,
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onBackground
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    val stats = buildList {
                                        if (info.viewCount >= 0) add("${formatCount(info.viewCount)} views")
                                        if (!info.uploadDate.isNullOrBlank()) add(info.uploadDate)
                                        state.selectedStream?.let { add(it.label.substringBefore(" ")) }
                                        if (state.sponsorSegments.isNotEmpty()) add("SponsorBlock")
                                    }.joinToString(" • ")
                                    Text(
                                        text = stats,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )

                                    Spacer(modifier = Modifier.height(14.dp))

                                    // Elevated Creator Card + Like/Dislike Pill
                                    Surface(
                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                                        shape = RoundedCornerShape(16.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable(enabled = !info.uploaderUrl.isNullOrBlank()) {
                                                    info.uploaderUrl?.let { url ->
                                                        onMinimize()
                                                        onOpenChannel(url)
                                                    }
                                                }
                                                .padding(horizontal = 12.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(42.dp)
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
                                                        fontWeight = FontWeight.Bold,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    if (info.subscriberCount >= 0) {
                                                        Text(
                                                            text = "${formatCount(info.subscriberCount)} subscriber",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                                        )
                                                    }
                                                }
                                            }

                                            if (info.likeCount >= 0 || state.dislikeCount != null) {
                                                Surface(
                                                    color = MaterialTheme.colorScheme.background,
                                                    shape = RoundedCornerShape(50)
                                                ) {
                                                    Row(
                                                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                    ) {
                                                        if (info.likeCount >= 0) {
                                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                                Icon(Icons.Rounded.ThumbUp, "Like", modifier = Modifier.size(14.dp))
                                                                Spacer(modifier = Modifier.width(4.dp))
                                                                Text(formatCount(info.likeCount), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold)
                                                            }
                                                        }
                                                        val dis = state.dislikeCount
                                                        if (dis != null) {
                                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                                Icon(Icons.Rounded.ThumbDown, "Dislike", modifier = Modifier.size(14.dp))
                                                                Spacer(modifier = Modifier.width(4.dp))
                                                                Text(formatCount(dis), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold)
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(12.dp))

                                    // Uniform Action Pills
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        if (info.isLive && !info.videoId.isNullOrBlank()) {
                                            item {
                                                ActionPill(
                                                    icon = Icons.AutoMirrored.Rounded.Chat,
                                                    label = "Live Chat",
                                                    selected = showLiveChat,
                                                    onClick = { showLiveChat = true }
                                                )
                                            }
                                        }
                                        item {
                                            ActionPill(
                                                icon = Icons.AutoMirrored.Rounded.Comment,
                                                label = "Komentar",
                                                selected = false,
                                                onClick = {
                                                    showCommentsSheet = true
                                                    VideoPlayerController.loadCommentsIfNeeded()
                                                }
                                            )
                                        }
                                        if (info.audioTracks.size > 1) {
                                            item {
                                                ActionPill(
                                                    icon = Icons.Rounded.RecordVoiceOver,
                                                    label = state.selectedAudioTrack?.label ?: "Audio",
                                                    selected = false,
                                                    onClick = { showAudioSheet = true }
                                                )
                                            }
                                        }
                                        if (!info.isLive && info.streamOptions.isNotEmpty()) {
                                            item {
                                                ActionPill(
                                                    icon = Icons.Rounded.HighQuality,
                                                    label = state.selectedStream?.label?.substringBefore(" ") ?: "Kualitas",
                                                    selected = false,
                                                    onClick = { showQualitySheet = true }
                                                )
                                            }
                                        }
                                        item {
                                            ActionPill(
                                                icon = Icons.Rounded.Speed,
                                                label = "${state.playbackSpeed}x",
                                                selected = state.playbackSpeed != 1.0f,
                                                onClick = { showSpeedSheet = true }
                                            )
                                        }
                                        item {
                                            ActionPill(
                                                icon = Icons.Rounded.Headphones,
                                                label = "BG Audio",
                                                selected = state.backgroundAudioEnabled,
                                                onClick = { VideoPlayerController.toggleBackgroundAudio() }
                                            )
                                        }
                                        item {
                                            ActionPill(
                                                icon = Icons.Rounded.PictureInPictureAlt,
                                                label = "PiP",
                                                selected = false,
                                                onClick = { activity.enterVideoPip() }
                                            )
                                        }
                                    }

                                    // Smooth Expandable Description Card
                                    if (info.description.isNotBlank()) {
                                        Spacer(modifier = Modifier.height(12.dp))
                                        Surface(
                                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                                            shape = RoundedCornerShape(16.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .animateContentSize()
                                                .clickable { expandDescription = !expandDescription }
                                        ) {
                                            Column(modifier = Modifier.padding(14.dp)) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Text(
                                                        text = "Deskripsi",
                                                        style = MaterialTheme.typography.labelMedium,
                                                        fontWeight = FontWeight.Bold,
                                                        color = MaterialTheme.colorScheme.onSurface
                                                    )
                                                    if (info.description.length > 160) {
                                                        Icon(
                                                            imageVector = if (expandDescription) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                                            contentDescription = null,
                                                            modifier = Modifier.size(18.dp),
                                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                                        )
                                                    }
                                                }
                                                Spacer(modifier = Modifier.height(6.dp))
                                                Text(
                                                    text = if (expandDescription) info.description else info.description.take(220),
                                                    style = MaterialTheme.typography.bodySmall,
                                                    maxLines = if (expandDescription) Int.MAX_VALUE else 3,
                                                    overflow = TextOverflow.Ellipsis,
                                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.88f)
                                                )
                                            }
                                        }
                                    }
                                }

                                HorizontalDivider(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant
                                )
                                Text(
                                    text = "Berikutnya",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                                )
                            }

                            items(info.relatedVideos, key = { it.url }) { related: VideoCardItem ->
                                CompactVideoRow(
                                    item = related,
                                    onClick = { VideoPlayerController.openVideo(related.url, related) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Quality Sheet
    if (showQualitySheet && state.detail != null) {
        ModalBottomSheet(onDismissRequest = { showQualitySheet = false }) {
            Column(modifier = Modifier.padding(bottom = 24.dp)) {
                Text(
                    text = "Pilih Kualitas Video",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)
                )
                state.detail!!.streamOptions.forEach { option ->
                    val isSelected = option == state.selectedStream
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                showQualitySheet = false
                                VideoPlayerController.selectStream(option)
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
                                text = if (option.isMuxed) "Video + Audio jadi satu" else "Adaptive HD (chunked anti-buffer)",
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

    // Audio Track Sheet
    if (showAudioSheet && state.detail != null) {
        ModalBottomSheet(onDismissRequest = { showAudioSheet = false }) {
            Column(modifier = Modifier.padding(bottom = 24.dp)) {
                Text(
                    text = "Pilih Track Audio",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)
                )
                state.detail!!.audioTracks.forEach { track ->
                    val isSelected = track.id == state.selectedAudioTrack?.id
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                showAudioSheet = false
                                VideoPlayerController.selectAudioTrack(track)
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
    if (showSubtitleSheet && state.detail != null) {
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
                            showSubtitleSheet = false
                            VideoPlayerController.selectSubtitle(null)
                        }
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Nonaktif", style = MaterialTheme.typography.bodyLarge)
                    if (state.selectedSubtitle == null) {
                        Icon(Icons.Rounded.Check, "Aktif", tint = MaterialTheme.colorScheme.primary)
                    }
                }
                LazyColumn(modifier = Modifier.fillMaxWidth()) {
                    items(state.detail!!.subtitles) { sub ->
                        val isSelected = sub == state.selectedSubtitle
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    showSubtitleSheet = false
                                    VideoPlayerController.selectSubtitle(sub)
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
                    val isSelected = speed == state.playbackSpeed
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                showSpeedSheet = false
                                VideoPlayerController.setPlaybackSpeed(speed)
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
                    text = "Komentar (${state.comments.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)

                when {
                    state.commentsLoading -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(220.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator()
                        }
                    }
                    state.comments.isEmpty() -> {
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
                            items(state.comments, key = { it.id }) { comment ->
                                CommentRow(
                                    comment = comment,
                                    onAuthorClick = {
                                        comment.authorUrl?.let { url ->
                                            showCommentsSheet = false
                                            onMinimize()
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
private fun ActionPill(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val bg = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.75f)
    val fg = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface

    Surface(
        color = bg,
        shape = RoundedCornerShape(50),
        modifier = Modifier.clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 13.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = fg,
                maxLines = 1
            )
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
