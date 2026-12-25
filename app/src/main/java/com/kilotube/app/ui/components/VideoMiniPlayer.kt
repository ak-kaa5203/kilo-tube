package com.kilotube.app.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import com.kilotube.app.ui.theme.KiloMotion
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import android.os.Build
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import com.kilotube.app.data.AppSettingsManager
import com.kilotube.app.data.LocalAppStrings
import com.kilotube.app.data.VideoPlayerController
import com.kilotube.app.data.VideoPlayerState
import kotlin.math.abs

@Composable
fun VideoMiniPlayer(
    state: VideoPlayerState,
    onExpand: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (state.activeUrl == null) return
    val s = LocalAppStrings.current
    val title = state.detail?.title ?: state.previewCard?.title ?: s.playingVideo
    val channel = state.detail?.uploaderName ?: state.previewCard?.uploaderName.orEmpty()
    val thumb = state.previewCard?.thumbnailUrl ?: state.detail?.uploaderAvatarUrl
    val progress = if (state.durationMs > 0L) {
        (state.positionMs.toFloat() / state.durationMs.toFloat()).coerceIn(0f, 1f)
    } else 0f

    var dragX by remember { mutableFloatStateOf(0f) }
    var dragY by remember { mutableFloatStateOf(0f) }
    var isDragging by remember { mutableFloatStateOf(0f) }
    val animatedX by animateFloatAsState(
        targetValue = dragX,
        animationSpec = if (isDragging > 0f) snap() else tween(durationMillis = 400, easing = KiloMotion.Enter),
        label = "miniDragX"
    )
    val animatedY by animateFloatAsState(
        targetValue = dragY,
        animationSpec = if (isDragging > 0f) snap() else tween(durationMillis = 400, easing = KiloMotion.Enter),
        label = "miniDragY"
    )
    val appSettings by AppSettingsManager.settings.collectAsState()
    val dismissAlpha = (1f - (abs(animatedX) / 360f) - (animatedY.coerceAtLeast(0f) / 180f)).coerceIn(0.25f, 1f)
    val swipeBlurDp = if (appSettings.motionBlurEnabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        (((abs(animatedX) / 120f) + (abs(animatedY) / 90f)) * 2.2f).coerceIn(0f, 5f).dp
    } else 0.dp

    Surface(
        tonalElevation = 6.dp,
        shadowElevation = 6.dp,
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp),
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                translationX = animatedX
                translationY = animatedY
                alpha = dismissAlpha
            }
            .then(
                if (swipeBlurDp > 0.2.dp && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    Modifier.blur(swipeBlurDp, BlurredEdgeTreatment.Unbounded)
                } else Modifier
            )
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = { isDragging = 1f },
                    onDragEnd = {
                        isDragging = 0f
                        when {
                            dragY < -75f -> onExpand()
                            dragY > 85f || abs(dragX) > 220f -> VideoPlayerController.close()
                        }
                        dragX = 0f
                        dragY = 0f
                    },
                    onDragCancel = {
                        isDragging = 0f
                        dragX = 0f
                        dragY = 0f
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        if (abs(dragAmount.x) > abs(dragAmount.y) || abs(dragX) > 12f) {
                            dragX += dragAmount.x
                        } else {
                            dragY = (dragY + dragAmount.y).coerceIn(-120f, 180f)
                        }
                    }
                )
            }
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
                    .padding(start = 10.dp, end = 4.dp, top = 7.dp, bottom = 7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .height(48.dp)
                        .aspectRatio(16f / 9f)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color.Black),
                    contentAlignment = Alignment.Center
                ) {
                    if (!thumb.isNullOrBlank()) {
                        AsyncImage(
                            model = thumb,
                            contentDescription = title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            tint = Color.White
                        )
                    }
                    if (state.detail?.isLive == true) {
                        AnimatedLiveBadge(
                            compact = true,
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(3.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.width(10.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (channel.isNotBlank()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (state.isPlaying && !state.isLoading) {
                                AnimatedAudioWaveIcon(
                                    isPlaying = true,
                                    size = 12.dp,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                            }
                            Text(
                                text = if (state.isLoading) s.preparing else channel,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                if (state.isLoading || state.isBuffering) {
                    CircularProgressIndicator(
                        modifier = Modifier
                            .padding(horizontal = 10.dp)
                            .size(20.dp),
                        strokeWidth = 2.5.dp
                    )
                } else {
                    IconButton(onClick = { VideoPlayerController.togglePlayPause() }) {
                        AnimatedPlayPauseIcon(
                            isPlaying = state.isPlaying,
                            size = 22.dp,
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                IconButton(onClick = { VideoPlayerController.close() }) {
                    AnimatedPopIcon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = s.close,
                        size = 22.dp
                    )
                }
            }
        }
    }
}
