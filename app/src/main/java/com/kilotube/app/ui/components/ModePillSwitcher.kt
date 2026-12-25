package com.kilotube.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.compose.runtime.collectAsState
import com.kilotube.app.data.AppSettingsManager
import com.kilotube.app.data.LocalAppStrings
import com.kilotube.app.ui.theme.KiloMotion
import kotlin.math.PI
import kotlin.math.sin

@Composable
fun ModePillSwitcher(
    isShortsSelected: Boolean,
    onSelectVideo: () -> Unit,
    onSelectShorts: () -> Unit,
    modifier: Modifier = Modifier,
    isDarkOverlay: Boolean = false
) {
    val s = LocalAppStrings.current
    val appSettings by AppSettingsManager.settings.collectAsState()
    val transition = rememberInfiniteTransition(label = "pillBgPlay")
    val shimmer by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4200, easing = KiloMotion.Standard),
            repeatMode = RepeatMode.Restart
        ),
        label = "pillShimmer"
    )
    val floatPhase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3600, easing = KiloMotion.Spin),
            repeatMode = RepeatMode.Restart
        ),
        label = "pillFloat"
    )

    // Tiny ChompCat scurries smoothly between Video and Shorts side peeking above the pill rim!
    val peekX by animateDpAsState(
        targetValue = if (isShortsSelected) 114.dp else 26.dp,
        animationSpec = tween(durationMillis = 460, easing = KiloMotion.Enter),
        label = "chompPeekX"
    )

    val catBodyColor = if (isDarkOverlay) Color.White else MaterialTheme.colorScheme.onBackground
    val catDetailColor = if (isDarkOverlay) Color(0xFF101010) else MaterialTheme.colorScheme.background

    Box(modifier = modifier) {
        // Playful mini ChompCat peeking right behind the top rim (toggleable in FekaStudio!)
        if (appSettings.showPeekMascot) {
            ChompCatPeekMini(
                size = 28.dp,
                bodyColor = catBodyColor,
                detailColor = catDetailColor,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .offset(x = peekX, y = (-18).dp)
                    .zIndex(0f)
            )
        }

        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant,
            shape = RoundedCornerShape(50),
            modifier = Modifier.zIndex(1f)
        ) {
            Box {
                // Subtle playful animated background inside the switcher track
                Canvas(modifier = Modifier.matchParentSize()) {
                    val w = size.width
                    val h = size.height
                    // Gentle moving light sweep across the pill track
                    val sweepX = -w * 0.4f + shimmer * w * 1.8f
                    drawRect(
                        brush = Brush.linearGradient(
                            colors = listOf(
                                Color.Transparent,
                                Color.White.copy(alpha = 0.08f),
                                Color.Transparent
                            ),
                            start = Offset(sweepX, 0f),
                            end = Offset(sweepX + w * 0.38f, h)
                        )
                    )
                    // 3 tiny drifting playful dots floating softly in the pill track
                    val dotColor = if (isDarkOverlay) {
                        Color.White.copy(alpha = 0.22f)
                    } else {
                        Color.White.copy(alpha = 0.16f)
                    }
                    drawCircle(
                        color = dotColor,
                        radius = 2.2f.dp.toPx(),
                        center = Offset(w * 0.18f + sin(floatPhase) * 8f, h * 0.28f + sin(floatPhase * 2f) * 3f)
                    )
                    drawCircle(
                        color = dotColor,
                        radius = 1.8f.dp.toPx(),
                        center = Offset(w * 0.50f + sin(floatPhase + 2f) * 10f, h * 0.72f + sin(floatPhase * 1.5f) * 3f)
                    )
                    drawCircle(
                        color = dotColor,
                        radius = 2.4f.dp.toPx(),
                        center = Offset(w * 0.84f + sin(floatPhase + 4f) * 7f, h * 0.32f + sin(floatPhase * 2f + 1f) * 3f)
                    )
                }

                Row(
                    modifier = Modifier.padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PillTab(
                        label = s.tabVideo,
                        selected = !isShortsSelected,
                        icon = {
                            AnimatedPopIcon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                size = 16.dp,
                                trigger = !isShortsSelected,
                                active = !isShortsSelected
                            )
                        },
                        onClick = onSelectVideo
                    )
                    PillTab(
                        label = s.tabShorts,
                        selected = isShortsSelected,
                        icon = {
                            AnimatedShortsIcon(
                                active = isShortsSelected,
                                size = 16.dp
                            )
                        },
                        onClick = onSelectShorts
                    )
                }
            }
        }
    }
}

@Composable
private fun PillTab(
    label: String,
    selected: Boolean,
    icon: @Composable () -> Unit,
    onClick: () -> Unit
) {
    val bg by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
        animationSpec = tween(durationMillis = 380, easing = KiloMotion.Standard),
        label = "pillBg"
    )
    val fg by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = tween(durationMillis = 380, easing = KiloMotion.Standard),
        label = "pillFg"
    )

    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(bg)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            androidx.compose.runtime.CompositionLocalProvider(
                androidx.compose.material3.LocalContentColor provides fg
            ) {
                icon()
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    color = fg
                )
            }
        }
    }
}
