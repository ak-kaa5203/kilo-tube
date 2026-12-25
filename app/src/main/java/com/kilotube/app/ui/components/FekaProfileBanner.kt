package com.kilotube.app.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.dp
import com.kilotube.app.data.ProfileBannerStyle
import com.kilotube.app.ui.theme.KiloMotion
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Discord-style animated banner background rendered cleanly inside the Account profile card.
 */
@Composable
fun FekaProfileBanner(
    style: ProfileBannerStyle,
    modifier: Modifier = Modifier
) {
    if (style == ProfileBannerStyle.NONE) {
        Box(
            modifier = modifier
                .clip(RoundedCornerShape(18.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
        )
        return
    }

    val transition = rememberInfiniteTransition(label = "profileBanner_${style.name}")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 6200, easing = KiloMotion.Spin),
            repeatMode = RepeatMode.Restart
        ),
        label = "bannerPhase"
    )
    val drift by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3600, easing = KiloMotion.Standard),
            repeatMode = RepeatMode.Reverse
        ),
        label = "bannerDrift"
    )

    val earPath = remember { Path() }

    Box(modifier = modifier.clip(RoundedCornerShape(18.dp))) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            when (style) {
                ProfileBannerStyle.CHOMPCAT -> {
                    drawRect(
                        brush = Brush.linearGradient(
                            colors = listOf(Color(0xFF141418), Color(0xFF232329)),
                            start = Offset.Zero,
                            end = Offset(w, h)
                        )
                    )
                    // Subtle floating ChompCat silhouette stamps drifting peacefully
                    val stamps = listOf(
                        Triple(0.18f, 0.30f, -12f),
                        Triple(0.54f, 0.65f, 14f),
                        Triple(0.84f, 0.34f, -8f),
                        Triple(0.76f, 0.80f, 18f)
                    )
                    stamps.forEachIndexed { idx, (fx, fy, deg) ->
                        val dy = sin(phase + idx * 1.4f) * 8f
                        translate(left = w * fx, top = h * fy + dy) {
                            rotate(degrees = deg + (drift - 0.5f) * 10f, pivot = Offset.Zero) {
                                earPath.reset()
                                earPath.moveTo(-22f, 16f)
                                earPath.lineTo(-20f, -14f)
                                earPath.lineTo(-10f, -2f)
                                earPath.lineTo(0f, -10f)
                                earPath.lineTo(10f, -2f)
                                earPath.lineTo(20f, -14f)
                                earPath.lineTo(22f, 16f)
                                earPath.close()
                                drawPath(earPath, Color.White.copy(alpha = 0.08f + (idx % 2) * 0.04f))
                            }
                        }
                    }
                }

                ProfileBannerStyle.AURORA -> {
                    drawRect(Color(0xFF0E1018))
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(Color(0xFF6C5CE7).copy(alpha = 0.55f), Color.Transparent),
                            center = Offset(w * (0.2f + drift * 0.25f), h * 0.35f),
                            radius = w * 0.55f
                        ),
                        radius = w * 0.55f,
                        center = Offset(w * (0.2f + drift * 0.25f), h * 0.35f)
                    )
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(Color(0xFF00D2D3).copy(alpha = 0.42f), Color.Transparent),
                            center = Offset(w * (0.85f - drift * 0.22f), h * 0.65f),
                            radius = w * 0.5f
                        ),
                        radius = w * 0.5f,
                        center = Offset(w * (0.85f - drift * 0.22f), h * 0.65f)
                    )
                }

                ProfileBannerStyle.COFFEE -> {
                    drawRect(
                        brush = Brush.linearGradient(
                            colors = listOf(Color(0xFF1B120C), Color(0xFF3E2723), Color(0xFF1B120C)),
                            start = Offset(0f, h * drift),
                            end = Offset(w, h * (1f - drift))
                        )
                    )
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(Color(0xFFD9A066).copy(alpha = 0.36f), Color.Transparent),
                            center = Offset(w * 0.78f, h * (0.35f + drift * 0.3f)),
                            radius = w * 0.48f
                        ),
                        radius = w * 0.48f,
                        center = Offset(w * 0.78f, h * (0.35f + drift * 0.3f))
                    )
                }

                ProfileBannerStyle.SUNSET -> {
                    drawRect(
                        brush = Brush.linearGradient(
                            colors = listOf(Color(0xFF2B1055), Color(0xFFB33939), Color(0xFFF39C12)),
                            start = Offset(0f, 0f),
                            end = Offset(w * (0.7f + drift * 0.3f), h)
                        )
                    )
                }

                ProfileBannerStyle.MONO_DOTS -> {
                    drawRect(Color(0xFF151515))
                    val cols = 8
                    val rows = 3
                    for (r in 0 until rows) {
                        for (c in 0 until cols) {
                            val x = (c + 0.5f) * (w / cols)
                            val y = (r + 0.5f) * (h / rows)
                            val pulse = 0.5f + 0.5f * cos(phase + c * 0.7f + r * 1.1f)
                            drawCircle(
                                color = Color.White.copy(alpha = 0.06f + pulse * 0.14f),
                                radius = (2.5f + pulse * 2.5f).dp.toPx(),
                                center = Offset(x, y)
                            )
                        }
                    }
                }

                ProfileBannerStyle.NONE -> Unit
            }

            // Soft bottom scrim so profile text stays razor-sharp on every banner
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.55f))
                )
            )
        }
    }
}
