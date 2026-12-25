package com.kilotube.app.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kilotube.app.data.AvatarEffect
import com.kilotube.app.ui.theme.KiloMotion
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Discord-style lightweight animated decoration rendered neatly behind/around the circular profile avatar.
 */
@Composable
fun AvatarWithEffect(
    avatarSize: Dp,
    effect: AvatarEffect,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val primary = MaterialTheme.colorScheme.primary
    val mono = MaterialTheme.colorScheme.onBackground

    val outerSize = avatarSize + 14.dp

    if (effect == AvatarEffect.NONE) {
        Box(
            modifier = modifier.size(outerSize),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(avatarSize)
                    .clip(CircleShape),
                contentAlignment = Alignment.Center,
                content = content
            )
        }
        return
    }

    val transition = rememberInfiniteTransition(label = "avatarEffect_${effect.name}")
    val spin by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3800, easing = KiloMotion.Spin),
            repeatMode = RepeatMode.Restart
        ),
        label = "avatarSpin"
    )
    val pulse by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1900, easing = KiloMotion.Standard),
            repeatMode = RepeatMode.Reverse
        ),
        label = "avatarPulse"
    )

    val earPath = remember { Path() }
    val tailPath = remember { Path() }

    Box(
        modifier = modifier.size(outerSize),
        contentAlignment = Alignment.Center
    ) {
        // Animated decoration drawn behind the circular avatar
        Canvas(modifier = Modifier.size(outerSize)) {
            val w = size.width
            val h = size.height
            val cx = w / 2f
            val cy = h / 2f
            val avR = avatarSize.toPx() / 2f

            when (effect) {
                AvatarEffect.CAT_EARS -> {
                    val twitch = (pulse - 0.5f) * 8f
                    // Tiny wagging tail behind bottom-right
                    rotate(degrees = twitch * 2.2f, pivot = Offset(cx + avR * 0.65f, cy + avR * 0.55f)) {
                        tailPath.reset()
                        tailPath.moveTo(cx + avR * 0.55f, cy + avR * 0.6f)
                        tailPath.lineTo(cx + avR * 1.15f, cy + avR * 0.35f)
                        tailPath.lineTo(cx + avR * 0.98f, cy - avR * 0.05f)
                        drawPath(
                            tailPath,
                            mono,
                            style = Stroke(
                                width = (avatarSize.toPx() * 0.11f).coerceAtLeast(3f),
                                cap = StrokeCap.Round,
                                join = StrokeJoin.Round
                            )
                        )
                    }
                    // Left & right cute ChompCat ears peeking above the avatar
                    rotate(degrees = -twitch, pivot = Offset(cx - avR * 0.5f, cy - avR * 0.5f)) {
                        earPath.reset()
                        earPath.moveTo(cx - avR * 0.85f, cy - avR * 0.35f)
                        earPath.lineTo(cx - avR * 0.72f, cy - avR * 1.28f)
                        earPath.lineTo(cx - avR * 0.22f, cy - avR * 0.72f)
                        earPath.close()
                        drawPath(earPath, mono)
                    }
                    rotate(degrees = twitch, pivot = Offset(cx + avR * 0.5f, cy - avR * 0.5f)) {
                        earPath.reset()
                        earPath.moveTo(cx + avR * 0.85f, cy - avR * 0.35f)
                        earPath.lineTo(cx + avR * 0.72f, cy - avR * 1.28f)
                        earPath.lineTo(cx + avR * 0.22f, cy - avR * 0.72f)
                        earPath.close()
                        drawPath(earPath, mono)
                    }
                }

                AvatarEffect.SPIN_RING -> {
                    val strokeW = (avatarSize.toPx() * 0.085f).coerceAtLeast(2.4f)
                    rotate(degrees = spin, pivot = Offset(cx, cy)) {
                        drawCircle(
                            brush = Brush.sweepGradient(
                                colors = listOf(primary, mono, primary.copy(alpha = 0.25f), primary),
                                center = Offset(cx, cy)
                            ),
                            radius = avR + strokeW * 1.25f,
                            center = Offset(cx, cy),
                            style = Stroke(width = strokeW, cap = StrokeCap.Round)
                        )
                    }
                }

                AvatarEffect.ORBIT_STARS -> {
                    val orbitR = avR + (outerSize.toPx() - avatarSize.toPx()) * 0.34f
                    val baseRad = spin * (PI / 180.0)
                    listOf(0.0, 2.1, 4.2).forEachIndexed { idx, offset ->
                        val angle = baseRad + offset
                        val sx = cx + (cos(angle) * orbitR).toFloat()
                        val sy = cy + (sin(angle) * orbitR).toFloat()
                        val dotR = when (idx) {
                            0 -> 3.0.dp.toPx()
                            1 -> 2.3.dp.toPx()
                            else -> 1.9.dp.toPx()
                        }
                        val col = if (idx == 0) primary else mono
                        drawCircle(
                            color = col.copy(alpha = 0.78f + pulse * 0.22f),
                            radius = dotR * (0.85f + pulse * 0.2f),
                            center = Offset(sx, sy)
                        )
                    }
                    // Subtle faint guide track
                    drawCircle(
                        color = mono.copy(alpha = 0.14f),
                        radius = orbitR,
                        center = Offset(cx, cy),
                        style = Stroke(width = 1.dp.toPx())
                    )
                }

                AvatarEffect.PULSE_AURA -> {
                    val r1 = avR + (2.dp.toPx() + pulse * 5.dp.toPx())
                    val r2 = avR + (1.dp.toPx() + (1f - pulse) * 4.dp.toPx())
                    drawCircle(
                        color = primary.copy(alpha = 0.38f * (1f - pulse * 0.65f)),
                        radius = r1,
                        center = Offset(cx, cy)
                    )
                    drawCircle(
                        color = mono.copy(alpha = 0.24f * pulse),
                        radius = r2,
                        center = Offset(cx, cy)
                    )
                }

                AvatarEffect.HALO -> {
                    val bob = -pulse * 3.dp.toPx()
                    drawOval(
                        color = mono.copy(alpha = 0.9f),
                        topLeft = Offset(cx - avR * 0.72f, cy - avR * 1.32f + bob),
                        size = Size(avR * 1.44f, avR * 0.36f),
                        style = Stroke(width = (avatarSize.toPx() * 0.075f).coerceAtLeast(2.2f))
                    )
                }

                AvatarEffect.NONE -> Unit
            }
        }

        Box(
            modifier = Modifier
                .size(avatarSize)
                .clip(CircleShape),
            contentAlignment = Alignment.Center,
            content = content
        )
    }
}
