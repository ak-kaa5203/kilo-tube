package com.kilotube.app.ui.components

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

/** Standard fluid ease-in-out curve (calm, no overshoot/jitter). */
private val FluidEasing = CubicBezierEasing(0.4f, 0.0f, 0.2f, 1.0f)

/** Gentle decelerating curve for interactive state transitions. */
private val SmoothOutEasing = CubicBezierEasing(0.2f, 0.0f, 0.0f, 1.0f)

/**
 * Minimalist fluid icon wrapper — gentle ease scale without bouncy overshoot.
 */
@Composable
fun AnimatedPopIcon(
    imageVector: ImageVector,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    size: Dp = 24.dp,
    tint: Color = LocalContentColor.current,
    trigger: Any? = null,
    active: Boolean = false
) {
    var pressed by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(trigger) {
        if (trigger != null) {
            pressed = 1f
            delay(180L)
            pressed = 0f
        }
    }
    val scale by animateFloatAsState(
        targetValue = when {
            pressed > 0f -> 1.09f
            active -> 1.03f
            else -> 1f
        },
        animationSpec = tween(durationMillis = 280, easing = FluidEasing),
        label = "fluidIconScale"
    )
    Icon(
        imageVector = imageVector,
        contentDescription = contentDescription,
        tint = tint,
        modifier = modifier
            .size(size)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
    )
}

/**
 * Clean, fluid Play triangle <-> Pause bars morph without rotation wobble.
 */
@Composable
fun AnimatedPlayPauseIcon(
    isPlaying: Boolean,
    modifier: Modifier = Modifier,
    size: Dp = 26.dp,
    tint: Color = LocalContentColor.current
) {
    val progress by animateFloatAsState(
        targetValue = if (isPlaying) 1f else 0f,
        animationSpec = tween(durationMillis = 280, easing = FluidEasing),
        label = "playPauseMorph"
    )
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        if (progress < 0.04f) {
            val path = Path().apply {
                moveTo(w * 0.25f, h * 0.15f)
                lineTo(w * 0.85f, h * 0.50f)
                lineTo(w * 0.25f, h * 0.85f)
                close()
            }
            drawPath(path, color = tint)
        } else if (progress > 0.96f) {
            val barW = w * 0.22f
            val barH = h * 0.70f
            val top = (h - barH) / 2f
            val corner = CornerRadius(w * 0.06f, w * 0.06f)
            drawRoundRect(
                color = tint,
                topLeft = Offset(w * 0.20f, top),
                size = Size(barW, barH),
                cornerRadius = corner
            )
            drawRoundRect(
                color = tint,
                topLeft = Offset(w * 0.58f, top),
                size = Size(barW, barH),
                cornerRadius = corner
            )
        } else {
            val leftPath = Path().apply {
                moveTo(lerp(w * 0.25f, w * 0.20f, progress), h * 0.15f)
                lineTo(lerp(w * 0.55f, w * 0.42f, progress), lerp(h * 0.325f, h * 0.15f, progress))
                lineTo(lerp(w * 0.55f, w * 0.42f, progress), lerp(h * 0.675f, h * 0.85f, progress))
                lineTo(lerp(w * 0.25f, w * 0.20f, progress), h * 0.85f)
                close()
            }
            val rightPath = Path().apply {
                moveTo(lerp(w * 0.55f, w * 0.58f, progress), lerp(h * 0.325f, h * 0.15f, progress))
                lineTo(lerp(w * 0.85f, w * 0.80f, progress), lerp(h * 0.50f, h * 0.15f, progress))
                lineTo(lerp(w * 0.85f, w * 0.80f, progress), lerp(h * 0.50f, h * 0.85f, progress))
                lineTo(lerp(w * 0.55f, w * 0.58f, progress), lerp(h * 0.675f, h * 0.85f, progress))
                close()
            }
            drawPath(leftPath, color = tint)
            drawPath(rightPath, color = tint)
        }
    }
}

/**
 * Calm, continuous refresh rotation while loading.
 */
@Composable
fun AnimatedRefreshIcon(
    isSpinning: Boolean,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    size: Dp = 24.dp,
    tint: Color = LocalContentColor.current
) {
    val infinite = rememberInfiniteTransition(label = "refreshSpin")
    val spinAngle by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1250, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "refreshAngle"
    )
    Icon(
        imageVector = Icons.Rounded.Refresh,
        contentDescription = contentDescription,
        tint = tint,
        modifier = modifier
            .size(size)
            .graphicsLayer {
                rotationZ = if (isSpinning) spinAngle else 0f
            }
    )
}

/**
 * Minimalist smooth gear rotation when Settings sheet opens.
 */
@Composable
fun AnimatedGearIcon(
    rotated: Boolean,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    size: Dp = 24.dp,
    tint: Color = LocalContentColor.current
) {
    val angle by animateFloatAsState(
        targetValue = if (rotated) 60f else 0f,
        animationSpec = tween(durationMillis = 340, easing = SmoothOutEasing),
        label = "gearAngle"
    )
    Icon(
        imageVector = Icons.Rounded.Settings,
        contentDescription = contentDescription,
        tint = tint,
        modifier = modifier
            .size(size)
            .graphicsLayer { rotationZ = angle }
    )
}

/**
 * Fluid chevron rotation for expandable descriptions.
 */
@Composable
fun AnimatedChevronIcon(
    expanded: Boolean,
    contentDescription: String? = null,
    modifier: Modifier = Modifier,
    size: Dp = 20.dp,
    tint: Color = LocalContentColor.current
) {
    val angle by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = tween(durationMillis = 300, easing = FluidEasing),
        label = "chevronAngle"
    )
    Icon(
        imageVector = Icons.Rounded.ExpandMore,
        contentDescription = contentDescription,
        tint = tint,
        modifier = modifier
            .size(size)
            .graphicsLayer { rotationZ = angle }
    )
}

/**
 * Minimalist smooth plus rotation without overshoot.
 */
@Composable
fun AnimatedPlusIcon(
    contentDescription: String?,
    modifier: Modifier = Modifier,
    size: Dp = 24.dp,
    tint: Color = LocalContentColor.current,
    rotated: Boolean = false
) {
    val angle by animateFloatAsState(
        targetValue = if (rotated) 45f else 0f,
        animationSpec = tween(durationMillis = 280, easing = FluidEasing),
        label = "plusSpin"
    )
    Icon(
        imageVector = Icons.Rounded.Add,
        contentDescription = contentDescription,
        tint = tint,
        modifier = modifier
            .size(size)
            .graphicsLayer { rotationZ = angle }
    )
}

/**
 * Calm Shorts bolt icon — subtle one-shot scale on selection (no restless wobble).
 */
@Composable
fun AnimatedShortsIcon(
    active: Boolean,
    modifier: Modifier = Modifier,
    size: Dp = 16.dp,
    tint: Color = LocalContentColor.current
) {
    val scale by animateFloatAsState(
        targetValue = if (active) 1.06f else 1f,
        animationSpec = tween(durationMillis = 260, easing = FluidEasing),
        label = "shortsScale"
    )
    Icon(
        imageVector = Icons.Rounded.Bolt,
        contentDescription = null,
        tint = tint,
        modifier = modifier
            .size(size)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
    )
}

/**
 * Calm, smooth 3-bar audio level indicator.
 */
@Composable
fun AnimatedAudioWaveIcon(
    isPlaying: Boolean,
    modifier: Modifier = Modifier,
    size: Dp = 18.dp,
    tint: Color = LocalContentColor.current
) {
    val infinite = rememberInfiniteTransition(label = "eqWave")
    val b1 by infinite.animateFloat(
        initialValue = 0.34f,
        targetValue = 0.86f,
        animationSpec = infiniteRepeatable(tween(780, easing = FluidEasing), RepeatMode.Reverse),
        label = "eq1"
    )
    val b2 by infinite.animateFloat(
        initialValue = 0.84f,
        targetValue = 0.32f,
        animationSpec = infiniteRepeatable(tween(920, easing = FluidEasing), RepeatMode.Reverse),
        label = "eq2"
    )
    val b3 by infinite.animateFloat(
        initialValue = 0.44f,
        targetValue = 0.82f,
        animationSpec = infiniteRepeatable(tween(680, easing = FluidEasing), RepeatMode.Reverse),
        label = "eq3"
    )
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val barW = w * 0.20f
        val gap = (w - barW * 3f) / 2f
        val corner = CornerRadius(barW / 2f, barW / 2f)
        val heights = if (isPlaying) listOf(b1, b2, b3) else listOf(0.32f, 0.50f, 0.32f)
        heights.forEachIndexed { idx, frac ->
            val bh = (h * frac).coerceAtLeast(barW)
            drawRoundRect(
                color = tint,
                topLeft = Offset(idx * (barW + gap), h - bh),
                size = Size(barW, bh),
                cornerRadius = corner
            )
        }
    }
}

/**
 * Minimalist, calm ON AIR recording dot — slow fluid breathing fade + soft halo.
 */
@Composable
fun AnimatedLiveDot(
    modifier: Modifier = Modifier,
    dotSize: Dp = 7.dp,
    color: Color = Color(0xFFFF3B30)
) {
    val infinite = rememberInfiniteTransition(label = "liveDot")
    val breath by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1600, easing = FluidEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "liveBreath"
    )
    val dotAlpha = lerp(1.0f, 0.32f, breath)
    val haloScale = lerp(1.0f, 1.55f, breath)
    val haloAlpha = lerp(0.06f, 0.30f, 1f - breath)

    Canvas(modifier = modifier.size(dotSize * 1.9f)) {
        val r = dotSize.toPx() / 2f
        drawCircle(
            color = color.copy(alpha = haloAlpha),
            radius = r * haloScale,
            center = center
        )
        drawCircle(
            color = color.copy(alpha = dotAlpha),
            radius = r,
            center = center
        )
    }
}

/**
 * Clean, minimalist LIVE pill — solid broadcast red background with only the inner dot gently breathing.
 */
@Composable
fun AnimatedLiveBadge(
    modifier: Modifier = Modifier,
    label: String = "LIVE",
    compact: Boolean = false
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(if (compact) 2.dp else 3.dp),
        modifier = modifier
            .clip(RoundedCornerShape(if (compact) 4.dp else 6.dp))
            .background(Color(0xFFD92626))
            .padding(
                horizontal = if (compact) 5.dp else 7.dp,
                vertical = if (compact) 1.5.dp else 2.5.dp
            )
    ) {
        AnimatedLiveDot(
            dotSize = if (compact) 4.5.dp else 5.dp,
            color = Color.White
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = if (compact) 9.sp else 11.sp,
                letterSpacing = 0.5.sp
            ),
            fontWeight = FontWeight.Bold,
            color = Color.White
        )
    }
}

/**
 * Clean subtle lock icon for encrypted session indicator.
 */
@Composable
fun AnimatedLockIcon(
    modifier: Modifier = Modifier,
    size: Dp = 13.dp,
    tint: Color = LocalContentColor.current
) {
    Icon(
        imageVector = Icons.Rounded.Lock,
        contentDescription = null,
        tint = tint,
        modifier = modifier.size(size)
    )
}

/**
 * Minimalist translate icon with gentle fluid feedback on language change.
 */
@Composable
fun AnimatedLanguageIcon(
    trigger: Any? = null,
    contentDescription: String? = null,
    modifier: Modifier = Modifier,
    size: Dp = 22.dp,
    tint: Color = LocalContentColor.current
) {
    AnimatedPopIcon(
        imageVector = Icons.Rounded.Translate,
        contentDescription = contentDescription,
        modifier = modifier,
        size = size,
        tint = tint,
        trigger = trigger
    )
}

private fun lerp(start: Float, stop: Float, fraction: Float): Float =
    start + (stop - start) * fraction
