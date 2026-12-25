package com.kilotube.app.ui.screens

import android.content.Context
import android.content.pm.ActivityInfo
import android.media.AudioManager
import android.os.Build
import android.view.LayoutInflater
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import coil3.size.Precision
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import com.kilotube.app.ui.theme.KiloMotion
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import kotlinx.coroutines.Job
import kotlin.math.abs
import com.kilotube.app.ui.components.AnimatedLiveBadge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Update
import androidx.compose.material.icons.rounded.ThumbDown
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.zIndex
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
import com.kilotube.app.R
import com.kilotube.app.data.CommentItem
import com.kilotube.app.data.VideoCardItem
import com.kilotube.app.data.VideoPlayerController
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import com.kilotube.app.ui.components.MemberBadge
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.Translate
import com.kilotube.app.data.AppLanguageManager
import com.kilotube.app.data.LocalAppStrings
import com.kilotube.app.data.SessionManager
import com.kilotube.app.ui.components.AnimatedAudioWaveIcon
import com.kilotube.app.ui.components.AnimatedChevronIcon
import com.kilotube.app.ui.components.AnimatedGearIcon
import com.kilotube.app.ui.components.AnimatedLiveDot
import com.kilotube.app.ui.components.AnimatedPlayPauseIcon
import com.kilotube.app.ui.components.AnimatedPopIcon
import androidx.compose.material.icons.automirrored.rounded.List
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material3.OutlinedTextField
import com.kilotube.app.data.InnerTubeClient
import androidx.media3.ui.CaptionStyleCompat
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.kilotube.app.data.AudioEffectsManager
import com.kilotube.app.data.EqPreset
import com.kilotube.app.data.VideoChapter
import androidx.compose.material.icons.rounded.Tune
import com.kilotube.app.data.AppSettingsManager
import androidx.compose.material.icons.rounded.ContentCut
import com.kilotube.app.ui.components.CreatorClipSheet
import com.kilotube.app.ui.components.AppSettingsSheet
import com.kilotube.app.ui.components.LanguagePickerSheet
import com.kilotube.app.ui.components.SaveToPlaylistSheet
import com.kilotube.app.data.YouTubeExtrasApi
import com.kilotube.app.data.formatCount
import com.kilotube.app.ui.components.CompactVideoRow
import com.kilotube.app.ui.components.LiveChatPanel
import com.kilotube.app.ui.components.VideoDetailSkeleton
import com.kilotube.app.ui.components.VideoStageLoader
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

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
    var showSaveSheet by remember { mutableStateOf(false) }
    var showCreatorClipSheet by remember { mutableStateOf(false) }
    var showLanguageSheet by remember { mutableStateOf(false) }
    var showAppSettingsSheet by remember { mutableStateOf(false) }
    var showSleepTimerSheet by remember { mutableStateOf(false) }
    var showDownloadSheet by remember { mutableStateOf(false) }
    var showChaptersSheet by remember { mutableStateOf(false) }
    var showAudioFxSheet by remember { mutableStateOf(false) }
    val appSettings by AppSettingsManager.settings.collectAsState()
    val session by SessionManager.session.collectAsState()
    val s = LocalAppStrings.current
    val currentLang by AppLanguageManager.language.collectAsState()
    var showSettingsSheet by remember { mutableStateOf(false) }
    var liveChatKeepAlive by remember(state.activeUrl) { mutableStateOf(false) }
    LaunchedEffect(showLiveChat) {
        if (showLiveChat) liveChatKeepAlive = true
    }

    var seekFeedback by remember { mutableStateOf<String?>(null) }
    var seekAccumSeconds by remember { mutableIntStateOf(0) }
    var gestureFeedback by remember { mutableStateOf<Pair<Boolean, String>?>(null) }
    var isHoldingSpeedBoost by remember { mutableStateOf(false) }
    var savedSpeedBeforeHold by remember { mutableFloatStateOf(1.0f) }
    var swipeSeekTargetMs by remember { mutableStateOf<Long?>(null) }
    var swipeSeekDeltaSec by remember { mutableIntStateOf(0) }
    var zoomScale by remember { mutableFloatStateOf(1.0f) }
    var zoomFeedback by remember { mutableStateOf<String?>(null) }
    var isDraggingSeek by remember { mutableStateOf(false) }
    var dragSeekFraction by remember { mutableFloatStateOf(0f) }
    val gestureScope = rememberCoroutineScope()
    var currentBrightness by remember {
        mutableFloatStateOf(
            activity.window.attributes.screenBrightness.takeIf { it in 0f..1f } ?: 0.5f
        )
    }
    var playerViewRef by remember { mutableStateOf<PlayerView?>(null) }

    // Auto-hide custom playback controls after 3.2s while actively playing
    LaunchedEffect(controllerVisible, state.isPlaying, isDraggingSeek, state.isEnded) {
        if (controllerVisible && state.isPlaying && !isDraggingSeek && !state.isEnded && !state.isLoading) {
            delay(3_200L)
            controllerVisible = false
        }
    }

    // Keep-screen-on is enforced at the MainActivity window level whenever KiloTube is open.
    val shouldKeepAwake = state.isExpanded && (state.isPlaying || state.isBuffering || state.isLoading)

    var autoOpenedLiveChatForUrl by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(state.activeUrl) {
        expandDescription = false
        showLiveChat = false
        controllerVisible = true
        autoOpenedLiveChatForUrl = null
    }

    // Default behavior: automatically open Live Chat in portrait when enabled in AppSettings
    LaunchedEffect(state.activeUrl, state.detail?.isLive, state.previewCard?.isLive, isFullscreen, state.isWaitingRoom, appSettings.autoOpenLiveChat) {
        val url = state.activeUrl ?: return@LaunchedEffect
        val isActiveLive = (state.detail?.isLive == true || state.previewCard?.isLive == true) && !state.isWaitingRoom
        if (appSettings.autoOpenLiveChat && isActiveLive && !isFullscreen && autoOpenedLiveChatForUrl != url) {
            autoOpenedLiveChatForUrl = url
            showLiveChat = true
        }
    }

    LaunchedEffect(state.backgroundAudioEnabled, state.detail, state.isExpanded, state.isPlaying, appSettings.autoPipEnabled) {
        activity.pipEnabledForPlayer = state.isExpanded && !state.backgroundAudioEnabled && state.detail != null
        activity.updatePipParams(state.isPlaying)
    }

    // Apply live Subtitle Styling (scale + background opacity) without rebuilding MediaSource
    LaunchedEffect(playerViewRef, appSettings.subtitleScale, appSettings.subtitleBgOpacity) {
        val subView = playerViewRef?.subtitleView ?: return@LaunchedEffect
        val bgAlpha = (appSettings.subtitleBgOpacity * 255).toInt().coerceIn(0, 255)
        val bgColor = android.graphics.Color.argb(bgAlpha, 0, 0, 0)
        subView.setStyle(
            CaptionStyleCompat(
                android.graphics.Color.WHITE,
                bgColor,
                android.graphics.Color.TRANSPARENT,
                CaptionStyleCompat.EDGE_TYPE_DROP_SHADOW,
                android.graphics.Color.BLACK,
                null
            )
        )
        subView.setFractionalTextSize(0.0533f * appSettings.subtitleScale)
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
            delay(850L)
            seekFeedback = null
            seekAccumSeconds = 0
        }
    }
    LaunchedEffect(gestureFeedback) {
        if (gestureFeedback != null) {
            delay(900L)
            gestureFeedback = null
        }
    }
    LaunchedEffect(zoomFeedback) {
        if (zoomFeedback != null) {
            delay(750L)
            zoomFeedback = null
        }
    }
    LaunchedEffect(state.activeUrl, isFullscreen) {
        if (!isFullscreen) zoomScale = 1.0f
    }

    BackHandler {
        when {
            showSettingsSheet -> showSettingsSheet = false
            showLiveChat -> showLiveChat = false
            isFullscreen -> isFullscreen = false
            else -> onMinimize()
        }
    }

    val activeVideoId = state.detail?.videoId ?: state.activeUrl?.let { YouTubeExtrasApi.extractVideoId(it) }
    val showFullscreenSideChat = isFullscreen && !isInPip && showLiveChat && !activeVideoId.isNullOrBlank()
    val sideChatWidth = 320.dp

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(if (isFullscreen || isInPip) Color.Black else MaterialTheme.colorScheme.background)
            .then(
                if (isFullscreen || isInPip) Modifier else Modifier.statusBarsPadding().navigationBarsPadding()
            )
    ) {
        Column(modifier = Modifier.fillMaxSize().zIndex(1f)) {
        // 16:9 / Fullscreen Video Stage (shrinks cleanly on right when fullscreen Live Chat is docked)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    when {
                        showFullscreenSideChat -> Modifier.fillMaxSize().padding(end = sideChatWidth)
                        isFullscreen || isInPip -> Modifier.fillMaxSize()
                        else -> Modifier.aspectRatio(16f / 9f)
                    }
                )
                .background(Color.Black)
                .clipToBounds()
                .pointerInput(isInPip, state.detail?.isLive, state.errorMessage, state.isLoading, state.playbackSpeed) {
                    if (isInPip) return@pointerInput
                    var holdJob: Job? = null
                    detectTapGestures(
                        onPress = {
                            if (state.errorMessage != null || state.isLoading || state.detail?.isLive == true) {
                                tryAwaitRelease()
                                return@detectTapGestures
                            }
                            var activated = false
                            holdJob?.cancel()
                            holdJob = gestureScope.launch {
                                delay(320L)
                                savedSpeedBeforeHold = state.playbackSpeed
                                if (state.playbackSpeed < 2.0f) {
                                    isHoldingSpeedBoost = true
                                    activated = true
                                    VideoPlayerController.setPlaybackSpeed(2.0f)
                                }
                            }
                            try {
                                tryAwaitRelease()
                            } finally {
                                holdJob?.cancel()
                                if (activated) {
                                    isHoldingSpeedBoost = false
                                    VideoPlayerController.setPlaybackSpeed(savedSpeedBeforeHold)
                                }
                            }
                        },
                        onTap = {
                            if (!isHoldingSpeedBoost && state.errorMessage == null && !state.isLoading) {
                                controllerVisible = !controllerVisible
                            }
                        },
                        onDoubleTap = { offset ->
                            if (state.errorMessage == null && state.detail?.isLive != true) {
                                val isRight = offset.x > size.width / 2f
                                val step = if (isRight) 10 else -10
                                seekAccumSeconds = if ((step > 0 && seekAccumSeconds > 0) || (step < 0 && seekAccumSeconds < 0)) {
                                    seekAccumSeconds + step
                                } else step
                                VideoPlayerController.seekBy(step * 1000L)
                                seekFeedback = if (seekAccumSeconds > 0) "+$seekAccumSeconds dtk" else "$seekAccumSeconds dtk"
                            }
                        }
                    )
                }
                .pointerInput(isFullscreen, isInPip, state.detail?.isLive, state.durationMs, state.errorMessage) {
                    if (isInPip || state.errorMessage != null) return@pointerInput
                    val touchSlop = viewConfiguration.touchSlop
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        val w = size.width.toFloat().coerceAtLeast(1f)
                        var mode = 0 // 0=none, 1=horizSeek, 4=verticalSwipe, 5=pinch
                        var totalDx = 0f
                        var totalDy = 0f
                        val startPosMs = state.positionMs
                        val durMs = state.durationMs

                        do {
                            val event = awaitPointerEvent()
                            val pressed = event.changes.filter { it.pressed }
                            if (pressed.size >= 2) {
                                val zoomChange = event.calculateZoom()
                                if (zoomChange != 1f) {
                                    mode = 5
                                    val nextZoom = (zoomScale * zoomChange).coerceIn(1.0f, 2.2f)
                                    zoomScale = if (nextZoom < 1.08f) 1.0f else nextZoom
                                    zoomFeedback = "${"%.1f".format(zoomScale)}x"
                                    event.changes.forEach { it.consume() }
                                }
                                continue
                            }
                            if (pressed.isEmpty()) break
                            val change = pressed.first()
                            val dx = change.position.x - change.previousPosition.x
                            val dy = change.position.y - change.previousPosition.y
                            totalDx += dx
                            totalDy += dy

                            if (mode == 0 && (abs(totalDx) > touchSlop || abs(totalDy) > touchSlop)) {
                                mode = if (abs(totalDx) > abs(totalDy) * 1.15f && state.detail?.isLive != true && durMs > 0L) {
                                    1
                                } else {
                                    4
                                }
                            }

                            when (mode) {
                                1 -> {
                                    change.consume()
                                    val deltaMs = ((totalDx / w) * 90_000L).toLong()
                                    val target = (startPosMs + deltaMs).coerceIn(0L, durMs)
                                    swipeSeekTargetMs = target
                                    swipeSeekDeltaSec = ((target - startPosMs) / 1000L).toInt()
                                }
                                4 -> {
                                    change.consume()
                                }
                            }
                        } while (event.changes.any { it.pressed })

                        when (mode) {
                            1 -> {
                                swipeSeekTargetMs?.let { VideoPlayerController.seekTo(it) }
                                swipeSeekTargetMs = null
                                swipeSeekDeltaSec = 0
                            }
                            4 -> {
                                if (totalDy > 110f) {
                                    if (isFullscreen) isFullscreen = false else onMinimize()
                                } else if (totalDy < -110f && !isFullscreen) {
                                    isFullscreen = true
                                }
                            }
                        }
                    }
                }
        ) {
            AndroidView(
                factory = { ctx ->
                    // TextureView eliminates SurfaceView hole-punching flicker when toggling WebView Live Chat or animating overlays
                    (LayoutInflater.from(ctx).inflate(R.layout.kilotube_player_view, null) as PlayerView).apply {
                        player = exoPlayer
                        useController = false
                        keepScreenOn = shouldKeepAwake
                        setShowBuffering(PlayerView.SHOW_BUFFERING_NEVER)
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                        playerViewRef = this
                    }
                },
                update = { pv ->
                    pv.useController = false
                    pv.keepScreenOn = shouldKeepAwake
                },
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = zoomScale
                        scaleY = zoomScale
                    }
            )

            // Opaque stage cover prevents stale frames from a previous video bleeding through
            if (state.errorMessage != null) {
                val wrInfo = state.waitingRoomInfo
                val targetEpochSec = wrInfo?.scheduledStartEpochSec
                var nowEpochSec by remember(targetEpochSec) {
                    mutableLongStateOf(System.currentTimeMillis() / 1000L)
                }
                if (state.isWaitingRoom && targetEpochSec != null) {
                    LaunchedEffect(targetEpochSec) {
                        while (true) {
                            nowEpochSec = System.currentTimeMillis() / 1000L
                            delay(1_000L)
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xFF0B0B0D)),
                    contentAlignment = Alignment.Center
                ) {
                    if (state.isMembersOnlyGate) {
                        val thumbUrl = state.previewCard?.thumbnailUrl
                        if (!thumbUrl.isNullOrBlank()) {
                            AsyncImage(
                                model = thumbUrl,
                                contentDescription = state.previewCard?.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.verticalGradient(
                                            colors = listOf(Color(0x99000000), Color(0xDD000000))
                                        )
                                    )
                            )
                        }
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(horizontal = 24.dp)
                        ) {
                            MemberBadge(label = s.memberBadge)
                            Spacer(modifier = Modifier.height(10.dp))
                            Icon(
                                imageVector = Icons.Rounded.WorkspacePremium,
                                contentDescription = null,
                                tint = Color(0xFF69F0AE),
                                modifier = Modifier.size(38.dp)
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = s.membersOnlyTitle,
                                color = Color.White,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center
                            )
                        }
                    } else if (state.isWaitingRoom) {
                        val thumbUrl = wrInfo?.thumbnailUrl ?: state.previewCard?.thumbnailUrl
                        if (!thumbUrl.isNullOrBlank()) {
                            AsyncImage(
                                model = thumbUrl,
                                contentDescription = wrInfo?.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.verticalGradient(
                                            colors = listOf(Color(0x88000000), Color(0xBB000000))
                                        )
                                    )
                            )
                        }

                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(horizontal = 24.dp)
                        ) {
                            Surface(
                                color = Color(0xFFE53935),
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text(
                                    text = "MENDATANG",
                                    color = Color.White,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            if (targetEpochSec != null) {
                                Text(
                                    text = YouTubeExtrasApi.formatCountdown(targetEpochSec - nowEpochSec),
                                    color = Color.White,
                                    style = MaterialTheme.typography.headlineMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                if (!wrInfo.mainText.isNullOrBlank()) {
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = wrInfo.mainText,
                                        color = Color(0xDDFFFFFF),
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.Schedule,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(44.dp)
                                )
                                Spacer(modifier = Modifier.height(8.dp))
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
            }

            // Show ChompCat loader immediately on frame 0 when opening a video (prevents blank flash)
            if (state.isLoading || (state.isBuffering && state.playerError == null && state.errorMessage == null)) {
                VideoStageLoader(
                    label = if (state.isLoading) "Menyiapkan video..." else "Buffering..."
                )
            }

            val topActiveVideoId = state.detail?.videoId ?: state.activeUrl?.let { YouTubeExtrasApi.extractVideoId(it) }
            // Sleek custom Compose video controls overlay (zero clutter, zero duplicate pills)
            androidx.compose.animation.AnimatedVisibility(
                visible = !isInPip && (controllerVisible || state.isEnded || state.isLoading || state.playerError != null || state.errorMessage != null),
                enter = fadeIn(tween(320, easing = KiloMotion.Enter)),
                exit = fadeOut(tween(260, easing = KiloMotion.Exit)),
                modifier = Modifier.fillMaxSize()
            ) {
                val showFullControls = state.errorMessage == null && !state.isLoading && state.playerError == null
                val currentDetail = state.detail
                val isLiveStream = currentDetail?.isLive == true

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            if (showFullControls) Color(0x66000000) else Color.Transparent
                        )
                ) {
                    // Top bar: minimize on left, subtle CC & PiP on right
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.TopCenter)
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(Color(0x99000000), Color.Transparent)
                                )
                            )
                            .padding(
                                start = if (isFullscreen) 20.dp else 8.dp,
                                end = if (isFullscreen) 20.dp else 8.dp,
                                top = if (isFullscreen) 14.dp else 4.dp,
                                bottom = 4.dp
                            ),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = { if (isFullscreen) isFullscreen = false else onMinimize() },
                            modifier = Modifier
                                .size(36.dp)
                                .background(Color(0x66000000), CircleShape)
                        ) {
                            Icon(
                                imageVector = if (isFullscreen) Icons.Rounded.FullscreenExit else Icons.Rounded.KeyboardArrowDown,
                                contentDescription = if (isFullscreen) "Keluar layar penuh" else "Perkecil video",
                                tint = Color.White,
                                modifier = Modifier.size(24.dp)
                            )
                        }

                        if (showFullControls) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (!isLiveStream && currentDetail != null && currentDetail.subtitles.isNotEmpty()) {
                                    IconButton(
                                        onClick = { showSubtitleSheet = true },
                                        modifier = Modifier
                                            .size(34.dp)
                                            .background(Color(0x66000000), CircleShape)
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
                                            modifier = Modifier.size(19.dp)
                                        )
                                    }
                                }

                                if (isLiveStream && !topActiveVideoId.isNullOrBlank()) {
                                    IconButton(
                                        onClick = {
                                            showLiveChat = !showLiveChat
                                        },
                                        modifier = Modifier
                                            .size(34.dp)
                                            .background(Color(0x66000000), CircleShape)
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.Chat,
                                            contentDescription = if (showLiveChat) "Tutup Live Chat" else "Buka Live Chat",
                                            tint = if (showLiveChat) MaterialTheme.colorScheme.primary else Color.White,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }

                                IconButton(
                                    onClick = { activity.enterVideoPip() },
                                    modifier = Modifier
                                        .size(34.dp)
                                        .background(Color(0x66000000), CircleShape)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.PictureInPictureAlt,
                                        contentDescription = "PiP",
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }

                                IconButton(
                                    onClick = {
                                        showSettingsSheet = true
                                        controllerVisible = true
                                    },
                                    modifier = Modifier
                                        .size(34.dp)
                                        .background(Color(0x66000000), CircleShape)
                                ) {
                                    AnimatedGearIcon(
                                        rotated = showSettingsSheet,
                                        contentDescription = s.playerSettings,
                                        tint = Color.White,
                                        size = 18.dp
                                    )
                                }
                            }
                        }
                    }

                    // Center controls: -10s | Play/Pause/Replay | +10s (clean, balanced sizing)
                    if (showFullControls && !state.isBuffering) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(28.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.align(Alignment.Center)
                        ) {
                            if (!isLiveStream) {
                                Surface(
                                    color = Color(0x55000000),
                                    shape = CircleShape,
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .clickable {
                                            VideoPlayerController.seekBy(-10_000L)
                                            controllerVisible = true
                                        }
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Rounded.Replay10,
                                            contentDescription = "Mundur 10 detik",
                                            tint = Color.White,
                                            modifier = Modifier.size(24.dp)
                                        )
                                    }
                                }
                            }

                            Surface(
                                color = Color(0x88000000),
                                shape = CircleShape,
                                modifier = Modifier
                                    .size(58.dp)
                                    .clip(CircleShape)
                                    .clickable {
                                        VideoPlayerController.togglePlayPause()
                                        controllerVisible = true
                                    }
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    if (state.isEnded) {
                                        AnimatedPopIcon(
                                            imageVector = Icons.Rounded.Replay,
                                            contentDescription = s.play,
                                            tint = Color.White,
                                            size = 34.dp,
                                            trigger = state.isEnded,
                                            active = true
                                        )
                                    } else {
                                        AnimatedPlayPauseIcon(
                                            isPlaying = state.isPlaying,
                                            tint = Color.White,
                                            size = 32.dp
                                        )
                                    }
                                }
                            }

                            if (!isLiveStream) {
                                Surface(
                                    color = Color(0x55000000),
                                    shape = CircleShape,
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .clickable {
                                            VideoPlayerController.seekBy(10_000L)
                                            controllerVisible = true
                                        }
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Rounded.Forward10,
                                            contentDescription = "Maju 10 detik",
                                            tint = Color.White,
                                            modifier = Modifier.size(24.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Bottom bar: timestamp / LIVE pill on left, Fullscreen on right, sleek Slider below
                    if (showFullControls) {
                        val durMs = state.durationMs.coerceAtLeast(0L)
                        val displayPosMs = if (isDraggingSeek && durMs > 0L) {
                            (dragSeekFraction * durMs).toLong()
                        } else {
                            state.positionMs.coerceIn(0L, if (durMs > 0L) durMs else Long.MAX_VALUE)
                        }
                        val sliderValue = if (isDraggingSeek) {
                            dragSeekFraction
                        } else if (durMs > 0L) {
                            (state.positionMs.toFloat() / durMs.toFloat()).coerceIn(0f, 1f)
                        } else 0f

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .align(Alignment.BottomCenter)
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(Color.Transparent, Color(0xAA000000))
                                    )
                                )
                                .padding(horizontal = 12.dp, vertical = 2.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (isLiveStream) {
                                    AnimatedLiveBadge()
                                } else {
                                    val activeChapters = state.detail?.chapters.orEmpty()
                                    val curChapter = remember(activeChapters, displayPosMs) {
                                        activeChapters.lastOrNull { displayPosMs >= it.startMs }
                                    }
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text(
                                            text = "${formatPlayerTime(displayPosMs)} / ${formatPlayerTime(durMs)}",
                                            color = Color.White,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Medium
                                        )
                                        if (curChapter != null) {
                                            Text(
                                                text = "• ${curChapter.title}",
                                                color = Color(0xDDFFFFFF),
                                                style = MaterialTheme.typography.labelSmall,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(4.dp))
                                                    .clickable { showChaptersSheet = true }
                                            )
                                        }
                                    }
                                }

                                IconButton(
                                    onClick = { isFullscreen = !isFullscreen },
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Icon(
                                        imageVector = if (isFullscreen) Icons.Rounded.FullscreenExit else Icons.Rounded.Fullscreen,
                                        contentDescription = "Layar penuh",
                                        tint = Color.White,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }

                            if (!isLiveStream && durMs > 0L) {
                                // Sleek custom YouTube-style thin seekbar (3.5dp track + 12dp circular red thumb)
                                val clampedFrac = sliderValue.coerceIn(0f, 1f)
                                Box(
                                    contentAlignment = Alignment.CenterStart,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(22.dp)
                                        .pointerInput(durMs) {
                                            detectTapGestures { offset ->
                                                val frac = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                                                VideoPlayerController.seekTo((frac * durMs).toLong())
                                                controllerVisible = true
                                            }
                                        }
                                        .pointerInput(durMs) {
                                            detectHorizontalDragGestures(
                                                onDragStart = { offset ->
                                                    isDraggingSeek = true
                                                    dragSeekFraction = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                                                    controllerVisible = true
                                                },
                                                onHorizontalDrag = { change, _ ->
                                                    change.consume()
                                                    dragSeekFraction = (change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                                                    controllerVisible = true
                                                },
                                                onDragEnd = {
                                                    VideoPlayerController.seekTo((dragSeekFraction * durMs).toLong())
                                                    isDraggingSeek = false
                                                },
                                                onDragCancel = {
                                                    isDraggingSeek = false
                                                }
                                            )
                                        }
                                ) {
                                    androidx.compose.foundation.Canvas(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(14.dp)
                                    ) {
                                        val centerY = size.height / 2f
                                        val trackH = 3.5.dp.toPx()
                                        val radius = trackH / 2f
                                        val thumbRadius = if (isDraggingSeek) 7.dp.toPx() else 5.5.dp.toPx()
                                        val activeW = size.width * clampedFrac
                                        drawRoundRect(
                                            color = Color(0x55FFFFFF),
                                            topLeft = androidx.compose.ui.geometry.Offset(0f, centerY - radius),
                                            size = androidx.compose.ui.geometry.Size(size.width, trackH),
                                            cornerRadius = androidx.compose.ui.geometry.CornerRadius(radius, radius)
                                        )
                                        if (activeW > 0f) {
                                            drawRoundRect(
                                                color = Color(0xFFFF3B30),
                                                topLeft = androidx.compose.ui.geometry.Offset(0f, centerY - radius),
                                                size = androidx.compose.ui.geometry.Size(activeW, trackH),
                                                cornerRadius = androidx.compose.ui.geometry.CornerRadius(radius, radius)
                                            )
                                        }
                                        // Chapter boundary ticks on seekbar
                                        val chapterMarks = state.detail?.chapters.orEmpty()
                                        if (chapterMarks.size > 1 && durMs > 0L) {
                                            chapterMarks.drop(1).forEach { ch ->
                                                val tickX = ((ch.startMs.toFloat() / durMs.toFloat()).coerceIn(0f, 1f)) * size.width
                                                drawRect(
                                                    color = Color(0xEE000000),
                                                    topLeft = androidx.compose.ui.geometry.Offset(tickX - 1.dp.toPx(), centerY - radius),
                                                    size = androidx.compose.ui.geometry.Size(2.dp.toPx(), trackH)
                                                )
                                            }
                                        }
                                        drawCircle(
                                            color = Color(0xFFFF3B30),
                                            radius = thumbRadius,
                                            center = androidx.compose.ui.geometry.Offset(activeW.coerceIn(thumbRadius, size.width - thumbRadius), centerY)
                                        )
                                    }
                                }
                            } else {
                                Spacer(modifier = Modifier.height(6.dp))
                            }
                        }
                    }
                }
            }

            // Ultra-thin edge progress indicator while VOD controls are hidden
            if (!isInPip && !controllerVisible && state.errorMessage == null && !state.isLoading && state.detail?.isLive != true && state.durationMs > 0L) {
                LinearProgressIndicator(
                    progress = { (state.positionMs.toFloat() / state.durationMs.toFloat()).coerceIn(0f, 1f) },
                    color = Color(0xFFFF3B30),
                    trackColor = Color(0x33FFFFFF),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.dp)
                        .align(Alignment.BottomCenter)
                )
            }

            if (!isInPip) {
                // Hold-for-2x Speed Boost pill (YouTube style!)
                androidx.compose.animation.AnimatedVisibility(
                    visible = isHoldingSpeedBoost,
                    enter = fadeIn(tween(320, easing = KiloMotion.Enter)),
                    exit = fadeOut(tween(260, easing = KiloMotion.Exit)),
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 18.dp)
                ) {
                    Surface(color = Color(0xCC000000), shape = RoundedCornerShape(20.dp)) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.FastForward,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "2.0x",
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }
                }

                // Horizontal Swipe-to-Seek live preview pill
                androidx.compose.animation.AnimatedVisibility(
                    visible = swipeSeekTargetMs != null,
                    enter = fadeIn(tween(320, easing = KiloMotion.Enter)),
                    exit = fadeOut(tween(260, easing = KiloMotion.Exit)),
                    modifier = Modifier.align(Alignment.Center)
                ) {
                    val target = swipeSeekTargetMs ?: 0L
                    val deltaLabel = if (swipeSeekDeltaSec >= 0) "+${swipeSeekDeltaSec}s" else "${swipeSeekDeltaSec}s"
                    Surface(color = Color(0xDD000000), shape = RoundedCornerShape(20.dp)) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = if (swipeSeekDeltaSec >= 0) Icons.Rounded.FastForward else Icons.Rounded.FastRewind,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "${formatPlayerTime(target)}  ($deltaLabel)",
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                }

                // Pinch-to-Zoom feedback pill
                androidx.compose.animation.AnimatedVisibility(
                    visible = zoomFeedback != null,
                    enter = fadeIn(tween(320, easing = KiloMotion.Enter)),
                    exit = fadeOut(tween(260, easing = KiloMotion.Exit)),
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 56.dp)
                ) {
                    Surface(color = Color(0xCC000000), shape = RoundedCornerShape(20.dp)) {
                        Text(
                            text = "Zoom ${zoomFeedback.orEmpty()}",
                            color = Color.White,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                        )
                    }
                }

                // Double-tap seek feedback
                androidx.compose.animation.AnimatedVisibility(
                    visible = seekFeedback != null,
                    enter = fadeIn(tween(320, easing = KiloMotion.Enter)),
                    exit = fadeOut(tween(260, easing = KiloMotion.Exit)),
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
                    enter = fadeIn(tween(320, easing = KiloMotion.Enter)),
                    exit = fadeOut(tween(260, easing = KiloMotion.Exit)),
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
                    enter = fadeIn(tween(320, easing = KiloMotion.Enter)),
                    exit = fadeOut(tween(260, easing = KiloMotion.Exit)),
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

        // Sleek Modern Metadata & Related Content + Persistent LiveChat (zIndex/alpha -> zero unmount/reflow flicker!)
        if (!isFullscreen && !isInPip) {
            val chatVisiblePortrait = showLiveChat && !activeVideoId.isNullOrBlank()
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .zIndex(if (chatVisiblePortrait) -1f else 1f)
                        .graphicsLayer { alpha = if (chatVisiblePortrait) 0f else 1f }
                        .background(MaterialTheme.colorScheme.background)
                ) {
                    // True abstract Ambient Mode Glow (distinct memoryCacheKey + EXACT 12x7 + GPU blur = zero readable text!)
                    val ambientThumb = state.previewCard?.thumbnailUrl
                    if (appSettings.ambientModeEnabled && !ambientThumb.isNullOrBlank()) {
                        val ambientReq = remember(ambientThumb, context) {
                            ImageRequest.Builder(context)
                                .data(ambientThumb)
                                .memoryCacheKey("${ambientThumb}_amb_12x7")
                                .size(12, 7)
                                .precision(Precision.EXACT)
                                .crossfade(650)
                                .build()
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(260.dp)
                                .align(Alignment.TopCenter)
                        ) {
                            AsyncImage(
                                model = ambientReq,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .then(
                                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                            Modifier.blur(54.dp, BlurredEdgeTreatment.Rectangle)
                                        } else Modifier
                                    )
                                    .graphicsLayer { alpha = 0.42f }
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.verticalGradient(
                                            colors = listOf(
                                                MaterialTheme.colorScheme.background.copy(alpha = 0.36f),
                                                MaterialTheme.colorScheme.background.copy(alpha = 0.86f),
                                                MaterialTheme.colorScheme.background
                                            )
                                        )
                                    )
                            )
                        }
                    }
                    when {
                    state.isLoading -> {
                        VideoDetailSkeleton(modifier = Modifier.fillMaxSize())
                    }

                    state.isWaitingRoom -> {
                        val wrInfo = state.waitingRoomInfo
                        val targetEpochSec = wrInfo?.scheduledStartEpochSec
                        var nowEpochSec by remember(targetEpochSec) {
                            mutableLongStateOf(System.currentTimeMillis() / 1000L)
                        }
                        if (targetEpochSec != null) {
                            LaunchedEffect(targetEpochSec) {
                                while (true) {
                                    nowEpochSec = System.currentTimeMillis() / 1000L
                                    delay(1_000L)
                                }
                            }
                        }

                        val localScheduleText = remember(targetEpochSec) {
                            targetEpochSec?.let { epoch ->
                                val fmt = SimpleDateFormat("EEEE, d MMM yyyy • HH:mm z", Locale.forLanguageTag("id-ID"))
                                fmt.format(Date(epoch * 1000L))
                            }
                        }
                        val pollSec = ((wrInfo?.pollDelayMs ?: 15_000L) / 1000L).coerceAtLeast(10L)

                        LazyColumn(
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 18.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            item {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    val displayTitle = wrInfo?.title ?: state.previewCard?.title
                                    if (!displayTitle.isNullOrBlank()) {
                                        Text(
                                            text = displayTitle,
                                            style = MaterialTheme.typography.titleLarge,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    val displayChannel = wrInfo?.channelName ?: state.previewCard?.uploaderName
                                    if (!displayChannel.isNullOrBlank()) {
                                        Text(
                                            text = displayChannel,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            fontWeight = FontWeight.Medium
                                        )
                                    }
                                }
                            }

                            state.waitingRoomScheduleDeltaSec?.takeIf { it != 0L }?.let { delta ->
                                item {
                                    Surface(
                                        color = Color(0x33FFA000),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Update,
                                                contentDescription = null,
                                                tint = Color(0xFFFFB74D),
                                                modifier = Modifier.size(20.dp)
                                            )
                                            Column {
                                                Text(
                                                    text = "Jadwal diperbarui host",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = Color(0xFFFFCC80),
                                                    fontWeight = FontWeight.Bold
                                                )
                                                Text(
                                                    text = YouTubeExtrasApi.formatScheduleDelta(delta),
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = Color.White
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            item {
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.padding(16.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Schedule,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(20.dp)
                                            )
                                            Text(
                                                text = if (targetEpochSec != null && targetEpochSec - nowEpochSec <= 0L) {
                                                    "Menunggu host memulai live..."
                                                } else {
                                                    "Live belum dimulai"
                                                },
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }

                                        if (targetEpochSec != null) {
                                            Text(
                                                text = YouTubeExtrasApi.formatCountdown(targetEpochSec - nowEpochSec),
                                                style = MaterialTheme.typography.headlineSmall,
                                                color = MaterialTheme.colorScheme.primary,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }

                                        if (!localScheduleText.isNullOrBlank()) {
                                            Text(
                                                text = "Jadwal: $localScheduleText",
                                                style = MaterialTheme.typography.bodyMedium
                                            )
                                        } else {
                                            Text(
                                                text = state.waitingRoomMessage
                                                    ?: "Live streaming ini masih di waiting room.",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }

                                        if (!wrInfo?.subtitleText.isNullOrBlank()) {
                                            Text(
                                                text = "Info channel: ${wrInfo.subtitleText}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }

                                        Text(
                                            text = "Auto-cek tiap ${pollSec} dtk • otomatis putar saat host live",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }

                            item {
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

                    state.isMembersOnlyGate -> {
                        val preview = state.previewCard
                        val watchUrl = state.activeUrl
                        LazyColumn(
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 20.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            item {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    MemberBadge(label = s.memberBadge)
                                    if (!preview?.title.isNullOrBlank()) {
                                        Text(
                                            text = preview!!.title,
                                            style = MaterialTheme.typography.titleLarge,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    if (!preview?.uploaderName.isNullOrBlank()) {
                                        Text(
                                            text = preview!!.uploaderName,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            fontWeight = FontWeight.Medium
                                        )
                                    }
                                }
                            }

                            item {
                                Surface(
                                    color = Color(0x22157347),
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        verticalArrangement = Arrangement.spacedBy(10.dp),
                                        modifier = Modifier.padding(16.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.WorkspacePremium,
                                                contentDescription = null,
                                                tint = Color(0xFF69F0AE),
                                                modifier = Modifier.size(22.dp)
                                            )
                                            Text(
                                                text = s.membersOnlyTitle,
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = Color.White
                                            )
                                        }
                                        Text(
                                            text = if (session.isLoggedIn) {
                                                s.membersOnlyNotJoinedDesc
                                            } else {
                                                s.membersOnlyLoginDesc
                                            },
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.88f)
                                        )
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                            modifier = Modifier.padding(top = 4.dp)
                                        ) {
                                            if (!watchUrl.isNullOrBlank()) {
                                                Button(
                                                    onClick = {
                                                        runCatching {
                                                            activity.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(watchUrl)))
                                                        }
                                                    }
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                                        contentDescription = null,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                    Text(if (session.isLoggedIn) s.joinOnYouTube else s.openInYouTube)
                                                }
                                            }
                                            OutlinedButton(onClick = { VideoPlayerController.reloadCurrent() }) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Refresh,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text(s.checkAgain)
                                            }
                                        }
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
                                    // Member badge when playing a members-only video with active access
                                    if (state.previewCard?.isMembersOnly == true) {
                                        MemberBadge(label = s.memberAccessActive)
                                        Spacer(modifier = Modifier.height(8.dp))
                                    }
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
                                        val prettyDate = formatUploadDate(info.uploadDate)
                                        if (!prettyDate.isNullOrBlank()) add(prettyDate)
                                        if (info.isLive) add("LIVE")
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
                                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                                                    ) {
                                                        val liked = state.userRating == "LIKE"
                                                        val disliked = state.userRating == "DISLIKE"
                                                        if (info.likeCount >= 0) {
                                                            Row(
                                                                verticalAlignment = Alignment.CenterVertically,
                                                                modifier = Modifier
                                                                    .clip(RoundedCornerShape(50))
                                                                    .clickable { VideoPlayerController.toggleLike() }
                                                                    .padding(horizontal = 6.dp, vertical = 4.dp)
                                                            ) {
                                                                AnimatedPopIcon(
                                                                    imageVector = Icons.Rounded.ThumbUp,
                                                                    contentDescription = "Like",
                                                                    size = 14.dp,
                                                                    tint = if (liked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                                                    trigger = liked,
                                                                    active = liked
                                                                )
                                                                Spacer(modifier = Modifier.width(4.dp))
                                                                Text(
                                                                    text = formatCount(info.likeCount + if (liked) 1 else 0),
                                                                    style = MaterialTheme.typography.labelSmall,
                                                                    fontWeight = FontWeight.SemiBold,
                                                                    color = if (liked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                                                )
                                                            }
                                                        }
                                                        val dis = state.dislikeCount
                                                        if (dis != null) {
                                                            Row(
                                                                verticalAlignment = Alignment.CenterVertically,
                                                                modifier = Modifier
                                                                    .clip(RoundedCornerShape(50))
                                                                    .clickable { VideoPlayerController.toggleDislike() }
                                                                    .padding(horizontal = 6.dp, vertical = 4.dp)
                                                            ) {
                                                                AnimatedPopIcon(
                                                                    imageVector = Icons.Rounded.ThumbDown,
                                                                    contentDescription = "Dislike",
                                                                    size = 14.dp,
                                                                    tint = if (disliked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                                                    trigger = disliked,
                                                                    active = disliked
                                                                )
                                                                Spacer(modifier = Modifier.width(4.dp))
                                                                Text(
                                                                    text = formatCount(dis),
                                                                    style = MaterialTheme.typography.labelSmall,
                                                                    fontWeight = FontWeight.SemiBold,
                                                                    color = if (disliked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                                                )
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                            if (session.isLoggedIn && !info.uploaderUrl.isNullOrBlank()) {
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Surface(
                                                    color = if (state.isSubscribed) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.primary,
                                                    shape = RoundedCornerShape(50),
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(50))
                                                        .clickable { VideoPlayerController.toggleSubscribe() }
                                                ) {
                                                    Text(
                                                        text = if (state.isSubscribed) "Subscribed" else "Subscribe",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = FontWeight.Bold,
                                                        color = if (state.isSubscribed) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onPrimary,
                                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(12.dp))

                                    // Uniform, compact Action Pills (no duplicate PiP/speed/quality clutter!)
                                    LazyRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        contentPadding = PaddingValues(end = 12.dp)
                                    ) {
                                        if (info.isLive && !activeVideoId.isNullOrBlank()) {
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
                                                label = s.comments,
                                                selected = false,
                                                onClick = {
                                                    showCommentsSheet = true
                                                    VideoPlayerController.loadCommentsIfNeeded()
                                                }
                                            )
                                        }
                                        if (session.isLoggedIn && !activeVideoId.isNullOrBlank()) {
                                            item {
                                                ActionPill(
                                                    icon = Icons.AutoMirrored.Rounded.PlaylistAdd,
                                                    label = s.saveAction,
                                                    selected = false,
                                                    onClick = { showSaveSheet = true }
                                                )
                                            }
                                        }
                                        if (!info.isLive && info.streamOptions.isNotEmpty()) {
                                            item {
                                                ActionPill(
                                                    icon = Icons.Rounded.ContentCut,
                                                    label = "Klip / Unduh",
                                                    selected = false,
                                                    onClick = { showCreatorClipSheet = true }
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
                                        if (!info.isLive && (info.streamOptions.isNotEmpty() || info.audioTracks.isNotEmpty())) {
                                            item {
                                                ActionPill(
                                                    icon = Icons.Rounded.Download,
                                                    label = "Unduh",
                                                    selected = false,
                                                    onClick = { showDownloadSheet = true }
                                                )
                                            }
                                        }
                                        item {
                                            ActionPill(
                                                icon = Icons.Rounded.Headphones,
                                                label = s.bgAudio,
                                                selected = state.backgroundAudioEnabled,
                                                onClick = { VideoPlayerController.toggleBackgroundAudio() }
                                            )
                                        }
                                        if (info.audioTracks.size > 1) {
                                            item {
                                                ActionPill(
                                                    icon = Icons.Rounded.RecordVoiceOver,
                                                    label = state.selectedAudioTrack?.label ?: "Bahasa",
                                                    selected = false,
                                                    onClick = { showAudioSheet = true }
                                                )
                                            }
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
                                                .animateContentSize(tween(440, easing = KiloMotion.Standard))
                                                .clickable { expandDescription = !expandDescription }
                                        ) {
                                            Column(modifier = Modifier.padding(14.dp)) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Text(
                                                        text = s.description,
                                                        style = MaterialTheme.typography.labelMedium,
                                                        fontWeight = FontWeight.Bold,
                                                        color = MaterialTheme.colorScheme.onSurface
                                                    )
                                                    if (info.description.length > 160) {
                                                        AnimatedChevronIcon(
                                                            expanded = expandDescription,
                                                            size = 18.dp,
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
                                    text = s.upNext,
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
                } // end metadata Box

                if (liveChatKeepAlive && !activeVideoId.isNullOrBlank()) {
                    LiveChatPanel(
                        videoId = activeVideoId,
                        onClose = { showLiveChat = false },
                        modifier = Modifier
                            .fillMaxSize()
                            .zIndex(if (chatVisiblePortrait) 2f else -1f)
                            .graphicsLayer { alpha = if (chatVisiblePortrait) 1f else 0f }
                            .background(Color(0xFF0F0F0F))
                    )
                }
            } // end portrait lower Box
        }
        } // end Column

        // Docked side-by-side Live Chat panel in landscape fullscreen mode (constant 320.dp kept alive -> zero flicker/reflow!)
        if (isFullscreen && !isInPip && liveChatKeepAlive && !activeVideoId.isNullOrBlank()) {
            val chatVisible = showFullscreenSideChat
            Row(
                modifier = Modifier
                    .width(sideChatWidth)
                    .fillMaxHeight()
                    .align(Alignment.CenterEnd)
                    .zIndex(if (chatVisible) 2f else -1f)
                    .graphicsLayer { alpha = if (chatVisible) 1f else 0f }
                    .background(Color(0xFF0F0F0F))
            ) {
                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .fillMaxHeight()
                        .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                )
                LiveChatPanel(
                    videoId = activeVideoId,
                    onClose = { showLiveChat = false },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                )
            }
        }
    } // end root Box

    // Quality Sheet
    if (showCreatorClipSheet && state.detail != null) {
        val d = state.detail!!
        CreatorClipSheet(
            title = d.title,
            videoUrl = state.activeUrl ?: "",
            thumbnailUrl = state.previewCard?.thumbnailUrl,
            detail = d,
            currentPositionMs = state.positionMs,
            durationMs = state.durationMs,
            onDismiss = { showCreatorClipSheet = false }
        )
    }

    if (showSaveSheet && !activeVideoId.isNullOrBlank()) {
        SaveToPlaylistSheet(
            videoId = activeVideoId,
            videoTitle = state.detail?.title ?: state.previewCard?.title,
            onDismiss = { showSaveSheet = false },
            onFeedback = { msg ->
                Toast.makeText(activity, msg, Toast.LENGTH_SHORT).show()
            }
        )
    }

    if (showQualitySheet && state.detail != null) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(onDismissRequest = { showQualitySheet = false }, sheetState = sheetState) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = 24.dp)
            ) {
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

    // Unified Player Settings Sheet (Resolution, Speed, Captions, Audio, BG Audio, PiP, Live Chat)
    if (showSettingsSheet) {
        val d = state.detail
        val settingsVideoId = d?.videoId ?: state.activeUrl?.let { YouTubeExtrasApi.extractVideoId(it) }
        val isLiveHere = d?.isLive == true

        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(onDismissRequest = { showSettingsSheet = false }, sheetState = sheetState) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = 24.dp)
            ) {
                Text(
                    text = s.playerSettings,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
                )

                if (d != null && !d.isLive && d.streamOptions.isNotEmpty()) {
                    PlayerSettingRow(
                        icon = Icons.Rounded.HighQuality,
                        title = s.quality,
                        value = state.selectedStream?.label ?: "Auto",
                        onClick = {
                            showSettingsSheet = false
                            showQualitySheet = true
                        }
                    )
                }

                PlayerSettingRow(
                    icon = Icons.Rounded.Speed,
                    title = s.playbackSpeed,
                    value = if (state.playbackSpeed == 1.0f) s.normalSpeed else "${state.playbackSpeed}x",
                    onClick = {
                        showSettingsSheet = false
                        showSpeedSheet = true
                    }
                )

                if (d != null && !d.isLive) {
                    PlayerSettingRow(
                        icon = if (state.selectedSubtitle != null) Icons.Rounded.ClosedCaption else Icons.Rounded.ClosedCaptionOff,
                        title = s.subtitles,
                        value = if (d.subtitles.isEmpty()) {
                            s.unavailable
                        } else {
                            state.selectedSubtitle?.label ?: s.off
                        },
                        enabled = d.subtitles.isNotEmpty(),
                        onClick = {
                            showSettingsSheet = false
                            showSubtitleSheet = true
                        }
                    )
                }

                if (d != null && d.audioTracks.isNotEmpty()) {
                    PlayerSettingRow(
                        icon = Icons.Rounded.RecordVoiceOver,
                        title = s.audioTrack,
                        value = state.selectedAudioTrack?.label ?: "Original",
                        enabled = d.audioTracks.size > 1,
                        onClick = {
                            showSettingsSheet = false
                            showAudioSheet = true
                        }
                    )
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp, horizontal = 20.dp))

                PlayerSettingRow(
                    icon = Icons.Rounded.Translate,
                    title = s.language,
                    value = currentLang.nativeName,
                    onClick = {
                        showSettingsSheet = false
                        showLanguageSheet = true
                    }
                )

                PlayerSettingRow(
                    icon = if (state.isLooping) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                    title = "Ulangi video (Loop)",
                    value = if (state.isLooping) "Aktif" else s.off,
                    onClick = { VideoPlayerController.toggleLoop() }
                )

                PlayerSettingRow(
                    icon = Icons.Rounded.Bedtime,
                    title = "Sleep Timer",
                    value = when {
                        state.sleepTimerEndOfVideo -> "Akhir video"
                        state.sleepTimerRemainingSec != null -> {
                            val rem = state.sleepTimerRemainingSec!!
                            "%02d:%02d".format(rem / 60L, rem % 60L)
                        }
                        else -> s.off
                    },
                    onClick = {
                        showSettingsSheet = false
                        showSleepTimerSheet = true
                    }
                )

                PlayerSettingRow(
                    icon = Icons.Rounded.GraphicEq,
                    title = "Equalizer & Boost Audio",
                    value = "${EqPreset.fromIndex(appSettings.eqPreset).label}${if (appSettings.audioBoostDb > 0) " +${appSettings.audioBoostDb / 100}dB" else ""}",
                    onClick = {
                        showSettingsSheet = false
                        showAudioFxSheet = true
                    }
                )

                if (d != null && d.chapters.isNotEmpty()) {
                    PlayerSettingRow(
                        icon = Icons.AutoMirrored.Rounded.List,
                        title = when (currentLang.code) {
                            "en" -> "Video Chapters"
                            "ja" -> "チャプター"
                            else -> "Chapter Video"
                        },
                        value = "${d.chapters.size}",
                        onClick = {
                            showSettingsSheet = false
                            showChaptersSheet = true
                        }
                    )
                }

                PlayerSettingRow(
                    icon = Icons.Rounded.Tune,
                    title = s.appSettings,
                    value = appSettings.themeMode.name,
                    onClick = {
                        showSettingsSheet = false
                        showAppSettingsSheet = true
                    }
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { VideoPlayerController.toggleBackgroundAudio() }
                        .padding(horizontal = 20.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        modifier = Modifier.weight(1f).padding(end = 12.dp)
                    ) {
                        if (state.backgroundAudioEnabled) {
                            AnimatedAudioWaveIcon(
                                isPlaying = state.isPlaying,
                                size = 20.dp,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Headphones,
                                contentDescription = null,
                                modifier = Modifier.size(22.dp),
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Column {
                            Text(s.bgAudioTitle, style = MaterialTheme.typography.bodyLarge)
                            Text(
                                text = s.bgAudioDesc,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Switch(
                        checked = state.backgroundAudioEnabled,
                        onCheckedChange = { VideoPlayerController.toggleBackgroundAudio() }
                    )
                }

                PlayerSettingRow(
                    icon = Icons.Rounded.PictureInPictureAlt,
                    title = s.pipTitle,
                    value = s.open,
                    onClick = {
                        showSettingsSheet = false
                        activity.enterVideoPip()
                    }
                )

                if (isLiveHere && !settingsVideoId.isNullOrBlank()) {
                    PlayerSettingRow(
                        icon = Icons.AutoMirrored.Rounded.Chat,
                        title = s.liveChat,
                        value = if (showLiveChat) s.close else s.open,
                        onClick = {
                            showSettingsSheet = false
                            showLiveChat = !showLiveChat
                        }
                    )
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

    if (showChaptersSheet && state.detail != null) {
        val chapters = state.detail!!.chapters
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(onDismissRequest = { showChaptersSheet = false }, sheetState = sheetState) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 24.dp)
            ) {
                Text(
                    text = "Chapter (${chapters.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
                LazyColumn(modifier = Modifier.fillMaxWidth()) {
                    items(chapters) { ch ->
                        val activeChapter = chapters.lastOrNull { state.positionMs >= it.startMs }
                        val isCurrent = ch == activeChapter
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    if (isCurrent) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                                    else Color.Transparent
                                )
                                .clickable {
                                    VideoPlayerController.seekTo(ch.startMs)
                                    showChaptersSheet = false
                                }
                                .padding(horizontal = 20.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Surface(
                                color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text(
                                    text = formatPlayerTime(ch.startMs),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isCurrent) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                            Text(
                                text = ch.title,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }
    }

    if (showAudioFxSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(onDismissRequest = { showAudioFxSheet = false }, sheetState = sheetState) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = "Equalizer & Boost Audio",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text("Preset Equalizer", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(EqPreset.entries) { preset ->
                        FilterChip(
                            selected = appSettings.eqPreset == preset.index,
                            onClick = {
                                AppSettingsManager.setEqPreset(preset.index)
                                AudioEffectsManager.attach(exoPlayer.audioSessionId)
                            },
                            label = { Text(preset.label) }
                        )
                    }
                }
                Text("Volume / Loudness Boost", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(listOf(0 to "Off", 300 to "+3 dB", 600 to "+6 dB", 900 to "+9 dB")) { (mb, label) ->
                        FilterChip(
                            selected = appSettings.audioBoostDb == mb,
                            onClick = {
                                AppSettingsManager.setAudioBoostDb(mb)
                                AudioEffectsManager.attach(exoPlayer.audioSessionId)
                            },
                            label = { Text(label) }
                        )
                    }
                }
                Text(
                    text = "Efek audio diproses native oleh Android DSP (hemat baterai & bebas delay).",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }

    if (showSleepTimerSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(onDismissRequest = { showSleepTimerSheet = false }, sheetState = sheetState) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = 24.dp)
            ) {
                Text(
                    text = "Sleep Timer",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)
                )
                listOf(15, 30, 45, 60).forEach { mins ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                VideoPlayerController.setSleepTimerMinutes(mins)
                                showSleepTimerSheet = false
                            }
                            .padding(horizontal = 20.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("$mins menit", style = MaterialTheme.typography.bodyLarge)
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            VideoPlayerController.setSleepTimerEndOfVideo()
                            showSleepTimerSheet = false
                        }
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Akhir video", style = MaterialTheme.typography.bodyLarge)
                }
                if (state.sleepTimerRemainingSec != null || state.sleepTimerEndOfVideo) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                VideoPlayerController.cancelSleepTimer()
                                showSleepTimerSheet = false
                            }
                            .padding(horizontal = 20.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Matikan Sleep Timer",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }
    }

    if (showDownloadSheet && state.detail != null) {
        val d = state.detail!!
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(onDismissRequest = { showDownloadSheet = false }, sheetState = sheetState) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = 24.dp)
            ) {
                Text(
                    text = "Unduh Offline",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)
                )
                val audioTrack = state.selectedAudioTrack ?: d.audioTracks.firstOrNull()
                if (audioTrack != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                showDownloadSheet = false
                                VideoPlayerController.enqueueDownload(activity, d.title, audioTrack.url, isAudio = true)
                            }
                            .padding(horizontal = 20.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Audio (M4A)", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                            Text(audioTrack.label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Icon(Icons.Rounded.Download, contentDescription = null)
                    }
                }
                d.streamOptions.filter { it.isMuxed }.take(3).forEach { opt ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                showDownloadSheet = false
                                VideoPlayerController.enqueueDownload(activity, d.title, opt.videoUrl, isAudio = false)
                            }
                            .padding(horizontal = 20.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Video ${opt.label} (MP4)", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                            Text("Audio + Video jadi satu", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Icon(Icons.Rounded.Download, contentDescription = null)
                    }
                }
                Text(
                    text = "Tersimpan di folder Downloads/FekaTube",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
                )
            }
        }
    }

    // Audio Track Sheet
    if (showAudioSheet && state.detail != null) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(onDismissRequest = { showAudioSheet = false }, sheetState = sheetState) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = 24.dp)
            ) {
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
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(onDismissRequest = { showSubtitleSheet = false }, sheetState = sheetState) {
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
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(onDismissRequest = { showSpeedSheet = false }, sheetState = sheetState) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = 24.dp)
            ) {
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

    // Comments Sheet with inline comment composer
    if (showCommentsSheet) {
        var commentDraft by remember { mutableStateOf("") }
        var postingComment by remember { mutableStateOf(false) }
        var postFeedback by remember { mutableStateOf<String?>(null) }
        val commentVid = state.detail?.videoId ?: state.activeUrl?.let { YouTubeExtrasApi.extractVideoId(it) }

        ModalBottomSheet(onDismissRequest = { showCommentsSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 24.dp)
            ) {
                Text(
                    text = "${s.comments} (${state.comments.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)

                // Inline comment composer
                if (!commentVid.isNullOrBlank()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = commentDraft,
                            onValueChange = { commentDraft = it },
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
                            enabled = session.isLoggedIn && !postingComment,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            enabled = session.isLoggedIn && commentDraft.isNotBlank() && !postingComment,
                            onClick = {
                                val text = commentDraft.trim()
                                postingComment = true
                                postFeedback = null
                                gestureScope.launch {
                                    InnerTubeClient.postComment(session, commentVid, text)
                                        .onSuccess {
                                            commentDraft = ""
                                            postFeedback = when (currentLang.code) {
                                                "en" -> "Comment posted!"
                                                "ja" -> "コメントを投稿しました"
                                                else -> "Komentar terkirim!"
                                            }
                                        }
                                        .onFailure { err ->
                                            postFeedback = err.localizedMessage ?: "Gagal mengirim komentar"
                                        }
                                    postingComment = false
                                }
                            }
                        ) {
                            if (postingComment) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            } else {
                                Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Kirim")
                            }
                        }
                    }
                    if (!postFeedback.isNullOrBlank()) {
                        Text(
                            text = postFeedback.orEmpty(),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 2.dp)
                        )
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
                }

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

private fun formatPlayerTime(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val h = totalSec / 3600L
    val m = (totalSec % 3600L) / 60L
    val s = totalSec % 60L
    return if (h > 0L) "%d:%02d:%02d".format(h, m, s) else "%02d:%02d".format(m, s)
}

private fun formatUploadDate(raw: String?): String? {
    if (raw.isNullOrBlank()) return null
    val isoDate = Regex("""^(\d{4})-(\d{2})-(\d{2})""").find(raw.trim()) ?: return raw
    val year = isoDate.groupValues[1]
    val month = isoDate.groupValues[2].toIntOrNull() ?: return raw
    val day = isoDate.groupValues[3].toIntOrNull() ?: return raw
    val months = listOf("", "Jan", "Feb", "Mar", "Apr", "Mei", "Jun", "Jul", "Agu", "Sep", "Okt", "Nov", "Des")
    val mLabel = months.getOrNull(month) ?: return raw
    return "$day $mLabel $year"
}

@Composable
private fun PlayerSettingRow(
    icon: ImageVector,
    title: String,
    value: String,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val contentAlpha = if (enabled) 1f else 0.45f
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 13.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.weight(1f)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(22.dp),
                tint = MaterialTheme.colorScheme.onSurface.copy(alpha = contentAlpha)
            )
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = contentAlpha)
            )
        }
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = contentAlpha),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.widthIn(max = 140.dp).padding(start = 10.dp)
        )
    }
}
