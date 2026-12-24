package com.kilotube.app.ui.screens

import android.content.Context
import android.content.pm.ActivityInfo
import android.media.AudioManager
import android.view.ViewGroup
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.PlayerView
import coil3.compose.AsyncImage
import com.kilotube.app.MainActivity
import com.kilotube.app.data.CommentItem
import com.kilotube.app.data.VideoCardItem
import com.kilotube.app.data.VideoPlayerController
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

    // Reset transient UI state whenever a different video is opened
    LaunchedEffect(state.activeUrl) {
        expandDescription = false
        showLiveChat = false
    }

    // Enable auto-PiP when user is actively watching a video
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

    // Back always minimizes instead of destroying playback!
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
        // 16:9 / Fullscreen Player Stage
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
                        useController = !isInPip
                        setShowBuffering(PlayerView.SHOW_BUFFERING_NEVER)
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

            // Custom animated wave + pulse loader when opening or buffering a video!
            androidx.compose.animation.AnimatedVisibility(
                visible = state.isLoading || (state.isBuffering && state.playerError == null),
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                VideoStageLoader(
                    label = if (state.isLoading) "Menyiapkan video..." else "Buffering..."
                )
            }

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
                            onClick = { if (isFullscreen) isFullscreen = false else onMinimize() },
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(
                                imageVector = if (isFullscreen) Icons.Rounded.FullscreenExit else Icons.Rounded.KeyboardArrowDown,
                                contentDescription = if (isFullscreen) "Keluar layar penuh" else "Perkecil video",
                                tint = Color.White
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        val currentDetail = state.detail
                        if (currentDetail != null && !currentDetail.isLive) {
                            if (currentDetail.subtitles.isNotEmpty()) {
                                Surface(color = Color(0x88000000), shape = CircleShape) {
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
                                            tint = if (state.selectedSubtitle != null) MaterialTheme.colorScheme.primary else Color.White,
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
                                        text = "${state.playbackSpeed}x",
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
                                        text = state.selectedStream?.label ?: "Auto",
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
                    Surface(color = MaterialTheme.colorScheme.primary, shape = RoundedCornerShape(20.dp)) {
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
                            .background(Color(0xCC000000))
                            .padding(16.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = state.playerError.orEmpty(),
                                color = Color.White,
                                style = MaterialTheme.typography.bodySmall,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Button(onClick = { VideoPlayerController.reloadCurrent() }) {
                                Text("Muat ulang")
                            }
                        }
                    }
                }
            }
        }

        if (!isFullscreen && !isInPip) {
            if (showLiveChat && state.detail?.videoId != null) {
                LiveChatPanel(
                    videoId = state.detail!!.videoId!!,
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
                                        state.selectedStream?.let { add(it.label) }
                                        if (state.sponsorSegments.isNotEmpty()) {
                                            add("SponsorBlock (${state.sponsorSegments.size})")
                                        }
                                    }.joinToString(" • ")
                                    Text(
                                        text = stats,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )

                                    Spacer(modifier = Modifier.height(12.dp))

                                    // Channel row
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable(enabled = !info.uploaderUrl.isNullOrBlank()) {
                                                info.uploaderUrl?.let { url ->
                                                    onMinimize()
                                                    onOpenChannel(url)
                                                }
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

                                        if (info.likeCount >= 0 || state.dislikeCount != null) {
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
                                                    val dis = state.dislikeCount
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
                                                onClick = {
                                                    showCommentsSheet = true
                                                    VideoPlayerController.loadCommentsIfNeeded()
                                                },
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
                                                    label = { Text(state.selectedAudioTrack?.label ?: "Audio") }
                                                )
                                            }
                                        }
                                        item {
                                            FilterChip(
                                                selected = state.backgroundAudioEnabled,
                                                onClick = { VideoPlayerController.toggleBackgroundAudio() },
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
