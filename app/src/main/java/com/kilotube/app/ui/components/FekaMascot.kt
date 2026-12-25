package com.kilotube.app.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.kilotube.app.data.AppSettingsManager
import com.kilotube.app.data.MascotAnimPref
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kilotube.app.ui.theme.KiloMotion
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

enum class ChompCatMood {
    LOADING,
    IDLE,
    ERROR
}

enum class ChompCatAnim {
    RANDOM,
    BOUNCE,
    WIGGLE,
    PEEK,
    ZOOMIES,
    SLEEPY,
    SPIN;

    companion object {
        val playable = listOf(BOUNCE, WIGGLE, PEEK, ZOOMIES, SLEEPY, SPIN)
    }
}

/**
 * Lightweight, pure black-and-white vector mascot ("ChompCat") drawn directly on Compose Canvas.
 * Supports 6 playful/cute animations, automatic random variety, and an optional tap-to-boop Easter egg.
 */
@Composable
fun FekaMascot(
    modifier: Modifier = Modifier,
    size: Dp = 76.dp,
    mood: ChompCatMood = ChompCatMood.LOADING,
    anim: ChompCatAnim = ChompCatAnim.RANDOM,
    interactive: Boolean = true,
    bodyColor: Color = MaterialTheme.colorScheme.onBackground,
    detailColor: Color = MaterialTheme.colorScheme.background
) {
    val appSettings by AppSettingsManager.settings.collectAsState()
    val preferred = appSettings.mascotAnimPref
    var activeAnim by remember(mood, anim, preferred) {
        mutableStateOf(
            when {
                anim != ChompCatAnim.RANDOM -> anim
                mood == ChompCatMood.ERROR -> ChompCatAnim.WIGGLE
                preferred != MascotAnimPref.RANDOM -> when (preferred) {
                    MascotAnimPref.BOUNCE -> ChompCatAnim.BOUNCE
                    MascotAnimPref.WIGGLE -> ChompCatAnim.WIGGLE
                    MascotAnimPref.PEEK -> ChompCatAnim.PEEK
                    MascotAnimPref.ZOOMIES -> ChompCatAnim.ZOOMIES
                    MascotAnimPref.SLEEPY -> ChompCatAnim.SLEEPY
                    MascotAnimPref.SPIN -> ChompCatAnim.SPIN
                    MascotAnimPref.RANDOM -> ChompCatAnim.BOUNCE
                }
                mood == ChompCatMood.IDLE -> if (Random.nextBoolean()) ChompCatAnim.SLEEPY else ChompCatAnim.WIGGLE
                else -> ChompCatAnim.playable.random()
            }
        )
    }

    val scope = rememberCoroutineScope()
    val boopProgress = remember { Animatable(0f) }

    val transition = rememberInfiniteTransition(label = "chompCat_${activeAnim.name}")

    val bouncePhase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when {
                    mood == ChompCatMood.ERROR -> 1600
                    activeAnim == ChompCatAnim.ZOOMIES -> 340
                    activeAnim == ChompCatAnim.BOUNCE -> 820
                    activeAnim == ChompCatAnim.WIGGLE -> 700
                    activeAnim == ChompCatAnim.PEEK -> 2200
                    activeAnim == ChompCatAnim.SLEEPY -> 2100
                    else -> 1350
                },
                easing = KiloMotion.Standard
            ),
            repeatMode = RepeatMode.Reverse
        ),
        label = "bounce"
    )

    val chompPhase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when (activeAnim) {
                    ChompCatAnim.ZOOMIES -> 380
                    ChompCatAnim.SLEEPY -> 1900
                    ChompCatAnim.PEEK -> 1500
                    else -> 620
                },
                easing = KiloMotion.Standard
            ),
            repeatMode = RepeatMode.Reverse
        ),
        label = "chomp"
    )

    val tailAngle by transition.animateFloat(
        initialValue = when (activeAnim) {
            ChompCatAnim.ZOOMIES -> -26f
            ChompCatAnim.SLEEPY -> -6f
            else -> -15f
        },
        targetValue = when (activeAnim) {
            ChompCatAnim.ZOOMIES -> 28f
            ChompCatAnim.SLEEPY -> 7f
            else -> 16f
        },
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when (activeAnim) {
                    ChompCatAnim.ZOOMIES -> 220
                    ChompCatAnim.SLEEPY -> 1650
                    else -> 480
                },
                easing = KiloMotion.Standard
            ),
            repeatMode = RepeatMode.Reverse
        ),
        label = "tail"
    )

    val eyePhase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when (activeAnim) {
                    ChompCatAnim.ZOOMIES -> 950
                    ChompCatAnim.SLEEPY -> 3800
                    ChompCatAnim.PEEK -> 2600
                    else -> 2100
                },
                easing = KiloMotion.Spin
            ),
            repeatMode = RepeatMode.Restart
        ),
        label = "eyes"
    )

    val zzzFloat by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = KiloMotion.Standard),
            repeatMode = RepeatMode.Restart
        ),
        label = "zzz"
    )

    val spinDeg by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1900, easing = KiloMotion.Standard),
            repeatMode = RepeatMode.Restart
        ),
        label = "spin"
    )

    // Smooth Boop spring punch when tapped
    val boop = boopProgress.value
    val boopHop = -sin(boop * PI).toFloat() * 0.2f
    val boopSquash = 1f + sin(boop * PI).toFloat() * 0.22f

    val tiltDeg = when {
        mood == ChompCatMood.ERROR -> -10f + bouncePhase * 6f
        activeAnim == ChompCatAnim.WIGGLE -> (bouncePhase - 0.5f) * 20f
        activeAnim == ChompCatAnim.ZOOMIES -> (bouncePhase - 0.5f) * 18f
        activeAnim == ChompCatAnim.PEEK -> (bouncePhase - 0.5f) * 8f
        activeAnim == ChompCatAnim.SLEEPY -> -4f + bouncePhase * 6f
        activeAnim == ChompCatAnim.SPIN -> spinDeg
        else -> (bouncePhase - 0.5f) * 9f
    }

    val hopY = when {
        mood == ChompCatMood.ERROR -> 0f
        activeAnim == ChompCatAnim.BOUNCE -> -bouncePhase * 0.11f
        activeAnim == ChompCatAnim.ZOOMIES -> -bouncePhase * 0.10f
        activeAnim == ChompCatAnim.PEEK -> (1f - bouncePhase) * 0.18f - 0.04f
        activeAnim == ChompCatAnim.SLEEPY -> bouncePhase * 0.03f
        activeAnim == ChompCatAnim.SPIN -> -sin(spinDeg * PI / 180.0).toFloat() * 0.05f
        else -> -bouncePhase * 0.04f
    } + boopHop

    val slideX = when {
        activeAnim == ChompCatAnim.ZOOMIES -> sin(eyePhase) * 0.14f
        activeAnim == ChompCatAnim.WIGGLE -> (bouncePhase - 0.5f) * 0.07f
        else -> 0f
    }

    val squashX = (when (activeAnim) {
        ChompCatAnim.BOUNCE -> 1.07f - bouncePhase * 0.13f
        ChompCatAnim.ZOOMIES -> 1.09f - bouncePhase * 0.16f
        ChompCatAnim.SLEEPY -> 1.05f - bouncePhase * 0.07f
        ChompCatAnim.WIGGLE -> 1.03f - bouncePhase * 0.05f
        ChompCatAnim.PEEK -> 0.96f + bouncePhase * 0.08f
        else -> 1f
    }) * (if (boop > 0f) boopSquash else 1f)

    val squashY = (when (activeAnim) {
        ChompCatAnim.BOUNCE -> 0.93f + bouncePhase * 0.13f
        ChompCatAnim.ZOOMIES -> 0.92f + bouncePhase * 0.14f
        ChompCatAnim.SLEEPY -> 0.95f + bouncePhase * 0.08f
        ChompCatAnim.WIGGLE -> 0.97f + bouncePhase * 0.05f
        ChompCatAnim.PEEK -> 1.04f - bouncePhase * 0.07f
        else -> 1f
    }) * (if (boop > 0f) (2f - boopSquash).coerceAtLeast(0.8f) else 1f)

    // Reuse Path instances across frames to avoid GC allocations
    val bodyPath = remember { Path() }
    val tailPath = remember { Path() }
    val fangPath = remember { Path() }
    val zzzPath = remember { Path() }

    val clickMod = if (interactive) {
        Modifier.clickable(
            indication = null,
            interactionSource = remember { MutableInteractionSource() }
        ) {
            // Tap-to-boop + cycle to the next playful animation!
            val idx = ChompCatAnim.playable.indexOf(activeAnim)
            activeAnim = ChompCatAnim.playable[(idx + 1) % ChompCatAnim.playable.size]
            scope.launch {
                boopProgress.snapTo(0f)
                boopProgress.animateTo(1f, animationSpec = tween(420, easing = KiloMotion.Enter))
                boopProgress.snapTo(0f)
            }
        }
    } else {
        Modifier
    }

    Canvas(
        modifier = modifier
            .size(size)
            .then(clickMod)
            .graphicsLayer {
                rotationZ = if (activeAnim == ChompCatAnim.SPIN) spinDeg else tiltDeg
            }
    ) {
        val unit = this.size.minDimension / 340f
        val cx = this.size.width / 2f - 10f * unit + slideX * this.size.width
        val cy = this.size.height / 2f + 12f * unit + hopY * this.size.height

        translate(left = cx, top = cy) {
            scale(scaleX = unit, scaleY = unit, pivot = Offset.Zero) {
                // === 1. Crooked lightning-bolt tail ===
                rotate(degrees = tailAngle, pivot = Offset(102f, 36f)) {
                    tailPath.reset()
                    tailPath.moveTo(98f, 36f)
                    tailPath.lineTo(146f, 8f)
                    tailPath.lineTo(128f, -36f)
                    tailPath.lineTo(154f, -56f)
                    drawPath(
                        path = tailPath,
                        color = bodyColor,
                        style = Stroke(
                            width = 18f,
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round
                        )
                    )
                }

                // === 2. Body + stubby feet with squash & stretch ===
                scale(scaleX = squashX, scaleY = squashY, pivot = Offset(0f, 100f)) {
                    val footAmp = when (activeAnim) {
                        ChompCatAnim.ZOOMIES -> 16f
                        ChompCatAnim.BOUNCE -> 10f
                        ChompCatAnim.WIGGLE -> 7f
                        else -> 0f
                    }
                    val leftFootLift = bouncePhase * footAmp
                    val rightFootLift = (1f - bouncePhase) * footAmp
                    drawRoundRect(
                        color = bodyColor,
                        topLeft = Offset(-72f, 92f - leftFootLift),
                        size = Size(28f, 38f),
                        cornerRadius = CornerRadius(14f, 14f)
                    )
                    drawRoundRect(
                        color = bodyColor,
                        topLeft = Offset(44f, 92f - rightFootLift),
                        size = Size(28f, 38f),
                        cornerRadius = CornerRadius(14f, 14f)
                    )

                    bodyPath.reset()
                    bodyPath.moveTo(-112f, -22f)
                    bodyPath.cubicTo(-112f, -52f, -106f, -68f, -102f, -80f)
                    bodyPath.lineTo(-94f, -138f)
                    bodyPath.cubicTo(-92f, -150f, -78f, -150f, -68f, -134f)
                    bodyPath.lineTo(-42f, -90f)
                    bodyPath.lineTo(-10f, -114f)
                    bodyPath.lineTo(12f, -90f)
                    bodyPath.lineTo(42f, -90f)
                    bodyPath.lineTo(72f, -136f)
                    bodyPath.cubicTo(82f, -150f, 96f, -148f, 96f, -134f)
                    bodyPath.lineTo(104f, -78f)
                    bodyPath.cubicTo(110f, -58f, 114f, -36f, 114f, -16f)
                    bodyPath.lineTo(114f, 36f)
                    bodyPath.cubicTo(114f, 82f, 82f, 104f, 0f, 104f)
                    bodyPath.cubicTo(-82f, 104f, -114f, 82f, -114f, 36f)
                    bodyPath.close()
                    drawPath(path = bodyPath, color = bodyColor)

                    // === 3. Eyes (expressive per animation!) ===
                    val leftEyeCenter = Offset(-48f, -18f)
                    val rightEyeCenter = Offset(48f, -24f)
                    val eyeRadius = 22f

                    if (activeAnim == ChompCatAnim.SLEEPY) {
                        // Cute sleepy curved closed eyes
                        drawLine(
                            color = detailColor,
                            start = leftEyeCenter + Offset(-16f, 2f),
                            end = leftEyeCenter + Offset(16f, 2f),
                            strokeWidth = 9f,
                            cap = StrokeCap.Round
                        )
                        drawLine(
                            color = detailColor,
                            start = rightEyeCenter + Offset(-16f, 2f),
                            end = rightEyeCenter + Offset(16f, 2f),
                            strokeWidth = 9f,
                            cap = StrokeCap.Round
                        )
                    } else {
                        drawCircle(color = detailColor, radius = eyeRadius, center = leftEyeCenter)
                        drawCircle(color = detailColor, radius = eyeRadius, center = rightEyeCenter)

                        val pupilRadius = when {
                            mood == ChompCatMood.ERROR -> 6.5f
                            activeAnim == ChompCatAnim.ZOOMIES -> 9f
                            else -> 8f
                        }
                        val orbit = when (activeAnim) {
                            ChompCatAnim.PEEK -> 10f
                            ChompCatAnim.ZOOMIES -> 10.5f
                            else -> 8.5f
                        }
                        val lpOffset = if (activeAnim == ChompCatAnim.PEEK) {
                            Offset(x = sin(eyePhase) * orbit, y = -2f)
                        } else {
                            Offset(
                                x = cos(eyePhase) * orbit + 2f,
                                y = sin(eyePhase) * orbit * 0.7f
                            )
                        }
                        val rpOffset = if (activeAnim == ChompCatAnim.PEEK) {
                            Offset(x = sin(eyePhase) * orbit, y = -2f)
                        } else {
                            Offset(
                                x = cos(eyePhase + PI.toFloat() * 0.85f) * orbit - 2f,
                                y = sin(eyePhase + PI.toFloat() * 1.15f) * orbit * 0.7f
                            )
                        }
                        drawCircle(color = bodyColor, radius = pupilRadius, center = leftEyeCenter + lpOffset)
                        drawCircle(color = bodyColor, radius = pupilRadius, center = rightEyeCenter + rpOffset)

                        // Periodic blink eyelid for WIGGLE & BOUNCE
                        val blinkClosed = (activeAnim == ChompCatAnim.WIGGLE || activeAnim == ChompCatAnim.BOUNCE) &&
                            sin(eyePhase * 2f) > 0.94f
                        if (blinkClosed) {
                            drawCircle(color = bodyColor, radius = eyeRadius + 1f, center = leftEyeCenter)
                            drawCircle(color = bodyColor, radius = eyeRadius + 1f, center = rightEyeCenter)
                            drawLine(
                                color = detailColor,
                                start = leftEyeCenter + Offset(-16f, 0f),
                                end = leftEyeCenter + Offset(16f, 0f),
                                strokeWidth = 8f,
                                cap = StrokeCap.Round
                            )
                            drawLine(
                                color = detailColor,
                                start = rightEyeCenter + Offset(-16f, 0f),
                                end = rightEyeCenter + Offset(16f, 0f),
                                strokeWidth = 8f,
                                cap = StrokeCap.Round
                            )
                        }
                    }

                    // === 4. Chomp-chomp mouth + 3 sharp monster fangs ===
                    val mouthHeight = when {
                        mood == ChompCatMood.ERROR -> 26f
                        activeAnim == ChompCatAnim.SLEEPY -> 24f + chompPhase * 12f
                        activeAnim == ChompCatAnim.ZOOMIES -> 32f + chompPhase * 24f
                        activeAnim == ChompCatAnim.PEEK -> 26f + chompPhase * 8f
                        else -> 34f + chompPhase * 18f
                    }
                    val mouthTop = 22f + (44f - mouthHeight) * 0.35f
                    val mouthBottom = mouthTop + mouthHeight
                    drawRoundRect(
                        color = detailColor,
                        topLeft = Offset(-64f, mouthTop),
                        size = Size(128f, mouthHeight),
                        cornerRadius = CornerRadius(mouthHeight / 2f, mouthHeight / 2f)
                    )

                    val fangDepth = (mouthHeight * 0.45f).coerceAtMost(21f)
                    fangPath.reset()
                    fangPath.moveTo(-40f, mouthTop - 1f)
                    fangPath.lineTo(-22f, mouthTop - 1f)
                    fangPath.lineTo(-31f, mouthTop + fangDepth)
                    fangPath.close()
                    drawPath(path = fangPath, color = bodyColor)

                    fangPath.reset()
                    fangPath.moveTo(22f, mouthTop - 1f)
                    fangPath.lineTo(40f, mouthTop - 1f)
                    fangPath.lineTo(31f, mouthTop + fangDepth)
                    fangPath.close()
                    drawPath(path = fangPath, color = bodyColor)

                    val bottomToothH = (mouthHeight * 0.40f).coerceAtMost(18f)
                    fangPath.reset()
                    fangPath.moveTo(-10f, mouthBottom + 1f)
                    fangPath.lineTo(10f, mouthBottom + 1f)
                    fangPath.lineTo(0f, mouthBottom - bottomToothH)
                    fangPath.close()
                    drawPath(path = fangPath, color = bodyColor)
                }

                // === 5. Floating little "z" bubbles for SLEEPY mood ===
                if (activeAnim == ChompCatAnim.SLEEPY) {
                    val drawTinyZ = { ox: Float, oy: Float, s: Float, alpha: Float ->
                        zzzPath.reset()
                        zzzPath.moveTo(ox - s, oy - s)
                        zzzPath.lineTo(ox + s, oy - s)
                        zzzPath.lineTo(ox - s, oy + s)
                        zzzPath.lineTo(ox + s, oy + s)
                        drawPath(
                            path = zzzPath,
                            color = bodyColor.copy(alpha = alpha),
                            style = Stroke(width = 7f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                        )
                    }
                    val z1Alpha = sin(zzzFloat * PI).toFloat().coerceIn(0f, 1f)
                    val z2Phase = (zzzFloat + 0.5f) % 1f
                    val z2Alpha = sin(z2Phase * PI).toFloat().coerceIn(0f, 1f)
                    drawTinyZ(112f + zzzFloat * 24f, -102f - zzzFloat * 44f, 12f, z1Alpha * 0.9f)
                    drawTinyZ(134f + z2Phase * 22f, -124f - z2Phase * 38f, 9f, z2Alpha * 0.7f)
                }
            }
        }
    }
}

/**
 * Tiny playful ChompCat peeking out from behind the Video/Shorts ModePillSwitcher rim.
 * Clings to the active tab, glances around, wags its tiny tail, and hops when tapped!
 */
@Composable
fun ChompCatPeekMini(
    modifier: Modifier = Modifier,
    size: Dp = 26.dp,
    bodyColor: Color = Color.White,
    detailColor: Color = Color(0xFF101010)
) {
    val transition = rememberInfiniteTransition(label = "peekMini")
    val peek by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2600, easing = KiloMotion.Standard),
            repeatMode = RepeatMode.Reverse
        ),
        label = "miniPeek"
    )
    val look by transition.animateFloat(
        initialValue = -1f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1900, easing = KiloMotion.Standard),
            repeatMode = RepeatMode.Reverse
        ),
        label = "miniLook"
    )
    val wag by transition.animateFloat(
        initialValue = -16f,
        targetValue = 18f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 520, easing = KiloMotion.Standard),
            repeatMode = RepeatMode.Reverse
        ),
        label = "miniWag"
    )

    val scope = rememberCoroutineScope()
    val boop = remember { Animatable(0f) }
    val bodyPath = remember { Path() }
    val tailPath = remember { Path() }
    val clipRectPath = remember { Path() }

    Canvas(
        modifier = modifier
            .size(size)
            .clickable(
                indication = null,
                interactionSource = remember { MutableInteractionSource() }
            ) {
                scope.launch {
                    boop.snapTo(0f)
                    boop.animateTo(1f, tween(380, easing = KiloMotion.Enter))
                    boop.snapTo(0f)
                }
            }
    ) {
        val w = this.size.width
        val h = this.size.height
        val unit = this.size.minDimension / 260f

        // Clip cleanly at the bottom edge so ChompCat truly peeks from BEHIND the pill
        clipRectPath.reset()
        clipRectPath.addRect(androidx.compose.ui.geometry.Rect(0f, -h * 0.45f, w, h))
        clipPath(clipRectPath) {
            val boopOffset = -sin(boop.value * PI).toFloat() * h * 0.24f
            val yPeek = (1f - peek) * h * 0.14f + boopOffset

            translate(left = w / 2f - 4f * unit, top = h * 0.62f + yPeek) {
                scale(scaleX = unit, scaleY = unit, pivot = Offset.Zero) {
                    rotate(degrees = wag, pivot = Offset(92f, 22f)) {
                        tailPath.reset()
                        tailPath.moveTo(86f, 20f)
                        tailPath.lineTo(126f, -6f)
                        tailPath.lineTo(112f, -44f)
                        tailPath.lineTo(136f, -60f)
                        drawPath(
                            tailPath,
                            bodyColor,
                            style = Stroke(width = 18f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                        )
                    }

                    bodyPath.reset()
                    bodyPath.moveTo(-104f, 60f)
                    bodyPath.lineTo(-104f, -38f)
                    bodyPath.lineTo(-90f, -124f)
                    bodyPath.cubicTo(-88f, -138f, -72f, -138f, -62f, -122f)
                    bodyPath.lineTo(-36f, -80f)
                    bodyPath.lineTo(-8f, -104f)
                    bodyPath.lineTo(14f, -80f)
                    bodyPath.lineTo(40f, -80f)
                    bodyPath.lineTo(66f, -124f)
                    bodyPath.cubicTo(76f, -138f, 92f, -136f, 92f, -122f)
                    bodyPath.lineTo(104f, -36f)
                    bodyPath.lineTo(104f, 60f)
                    bodyPath.close()
                    drawPath(bodyPath, bodyColor)

                    // Tiny wide curious eyes following left-right
                    val px = look * 8f
                    drawCircle(detailColor, radius = 22f, center = Offset(-44f, -14f))
                    drawCircle(detailColor, radius = 22f, center = Offset(44f, -18f))
                    drawCircle(bodyColor, radius = 8.5f, center = Offset(-44f + px, -14f))
                    drawCircle(bodyColor, radius = 8.5f, center = Offset(44f + px, -18f))
                }
            }
        }
    }
}

/**
 * Discord-style playful transition overlay driven 1:1 by HorizontalPager progress (0f..1f).
 * ChompCat physically leaps across the screen with speed lines and a gentle monochrome veil.
 */
@Composable
fun ChompCatSwipeRunner(
    progress: Float,
    movingForward: Boolean,
    modifier: Modifier = Modifier,
    bodyColor: Color = Color.White,
    detailColor: Color = Color(0xFF0E0E12)
) {
    val p = progress.coerceIn(0f, 1f)
    if (p <= 0.01f || p >= 0.99f) return

    // Smooth bell curve peaking at 1.0 when halfway between Video & Shorts
    val arc = sin(p * PI).toFloat()
    // Normalized gesture progress ALWAYS 0→1 from start to finish of the current swipe!
    val travel = if (movingForward) p else (1f - p)
    val dir = if (movingForward) 1f else -1f

    val bodyPath = remember { Path() }
    val tailPath = remember { Path() }
    val fangPath = remember { Path() }

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height

        // Subtle soft dark veil peeking at midpoint for seamless Discord-like blend
        drawRect(color = Color.Black.copy(alpha = arc * 0.36f))

        // Video→Shorts (movingForward): leaps RIGHT → LEFT with speed lines
        // Shorts→Video (!movingForward): cartwheel-rolls LEFT → RIGHT with sparkling stars!
        val startX = if (movingForward) w * 1.12f else -w * 0.12f
        val endX = if (movingForward) -w * 0.12f else w * 1.12f
        val catX = startX + (endX - startX) * travel
        val catY = h * 0.50f - arc * (h * 0.10f)
        val unit = (size.minDimension / 1080f) * 0.88f

        val trailDir = if (movingForward) 1f else -1f
        val lineAlpha = arc * 0.78f
        val lineColor = bodyColor.copy(alpha = lineAlpha)

        if (movingForward) {
            // Crisp speed lines trailing behind ChompCat's leap (Video → Shorts)
            drawLine(
                color = lineColor,
                start = Offset(catX + trailDir * 125f * unit, catY - 42f * unit),
                end = Offset(catX + trailDir * (215f + arc * 75f) * unit, catY - 42f * unit),
                strokeWidth = 9f * unit,
                cap = StrokeCap.Round
            )
            drawLine(
                color = lineColor,
                start = Offset(catX + trailDir * 140f * unit, catY + 8f * unit),
                end = Offset(catX + trailDir * (265f + arc * 95f) * unit, catY + 8f * unit),
                strokeWidth = 11f * unit,
                cap = StrokeCap.Round
            )
            drawLine(
                color = lineColor,
                start = Offset(catX + trailDir * 118f * unit, catY + 56f * unit),
                end = Offset(catX + trailDir * (198f + arc * 60f) * unit, catY + 56f * unit),
                strokeWidth = 8f * unit,
                cap = StrokeCap.Round
            )
        } else {
            // Playful twinkling 4-point sparkle stars trailing behind return cartwheel (Shorts → Video)
            val drawSpark = { ox: Float, oy: Float, s: Float ->
                drawLine(lineColor, Offset(ox - s, oy), Offset(ox + s, oy), strokeWidth = 6f * unit, cap = StrokeCap.Round)
                drawLine(lineColor, Offset(ox, oy - s), Offset(ox, oy + s), strokeWidth = 6f * unit, cap = StrokeCap.Round)
            }
            drawSpark(catX + trailDir * 145f * unit, catY - 52f * unit, (14f + arc * 8f) * unit)
            drawSpark(catX + trailDir * 210f * unit, catY + 12f * unit, (18f + arc * 10f) * unit)
            drawSpark(catX + trailDir * 155f * unit, catY + 62f * unit, (12f + arc * 7f) * unit)
            drawCircle(lineColor, radius = 6f * unit, center = Offset(catX + trailDir * 255f * unit, catY - 26f * unit))
        }

        // Forward: tilted speed-leap | Return: joyful 360° cartwheel roll back to YouTube!
        val tiltAngle = if (movingForward) {
            -dir * 16f * (0.4f + arc * 0.6f)
        } else {
            travel * 360f
        }

        // Draw leaping/rolling ChompCat around its own center (pivot = Offset.Zero)
        translate(left = catX, top = catY) {
            rotate(degrees = tiltAngle, pivot = Offset.Zero) {
                scale(
                    scaleX = unit * (1f + arc * 0.12f),
                    scaleY = unit * (1f - arc * 0.08f),
                    pivot = Offset.Zero
                ) {
                    // Whipping tail trailing behind
                    rotate(degrees = dir * (18f + sin(p * PI * 4f).toFloat() * 16f), pivot = Offset(102f, 36f)) {
                        tailPath.reset()
                        tailPath.moveTo(98f, 36f)
                        tailPath.lineTo(146f, 8f)
                        tailPath.lineTo(128f, -36f)
                        tailPath.lineTo(154f, -56f)
                        drawPath(
                            tailPath,
                            bodyColor,
                            style = Stroke(width = 18f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                        )
                    }

                    // Tucked flying feet
                    drawRoundRect(
                        color = bodyColor,
                        topLeft = Offset(-78f, 92f),
                        size = Size(30f, 36f),
                        cornerRadius = CornerRadius(15f, 15f)
                    )
                    drawRoundRect(
                        color = bodyColor,
                        topLeft = Offset(48f, 86f),
                        size = Size(30f, 36f),
                        cornerRadius = CornerRadius(15f, 15f)
                    )

                    // Body silhouette
                    bodyPath.reset()
                    bodyPath.moveTo(-112f, -22f)
                    bodyPath.cubicTo(-112f, -52f, -106f, -68f, -102f, -80f)
                    bodyPath.lineTo(-94f, -138f)
                    bodyPath.cubicTo(-92f, -150f, -78f, -150f, -68f, -134f)
                    bodyPath.lineTo(-42f, -90f)
                    bodyPath.lineTo(-10f, -114f)
                    bodyPath.lineTo(12f, -90f)
                    bodyPath.lineTo(42f, -90f)
                    bodyPath.lineTo(72f, -136f)
                    bodyPath.cubicTo(82f, -150f, 96f, -148f, 96f, -134f)
                    bodyPath.lineTo(104f, -78f)
                    bodyPath.cubicTo(110f, -58f, 114f, -36f, 114f, -16f)
                    bodyPath.lineTo(114f, 36f)
                    bodyPath.cubicTo(114f, 82f, 82f, 104f, 0f, 104f)
                    bodyPath.cubicTo(-82f, 104f, -114f, 82f, -114f, 36f)
                    bodyPath.close()
                    drawPath(bodyPath, bodyColor)

                    // Excited eyes looking toward travel direction
                    val lookX = -dir * 9f
                    drawCircle(detailColor, radius = 23f, center = Offset(-48f, -18f))
                    drawCircle(detailColor, radius = 23f, center = Offset(48f, -24f))
                    drawCircle(bodyColor, radius = 9f, center = Offset(-48f + lookX, -20f))
                    drawCircle(bodyColor, radius = 9f, center = Offset(48f + lookX, -26f))

                    // Big thrilled chomp grin mid-leap
                    val mh = 36f + arc * 22f
                    val mTop = 20f + (44f - mh) * 0.35f
                    val mBot = mTop + mh
                    drawRoundRect(
                        color = detailColor,
                        topLeft = Offset(-64f, mTop),
                        size = Size(128f, mh),
                        cornerRadius = CornerRadius(mh / 2f, mh / 2f)
                    )
                    val fd = (mh * 0.44f).coerceAtMost(21f)
                    fangPath.reset()
                    fangPath.moveTo(-40f, mTop - 1f); fangPath.lineTo(-22f, mTop - 1f); fangPath.lineTo(-31f, mTop + fd); fangPath.close()
                    drawPath(fangPath, bodyColor)
                    fangPath.reset()
                    fangPath.moveTo(22f, mTop - 1f); fangPath.lineTo(40f, mTop - 1f); fangPath.lineTo(31f, mTop + fd); fangPath.close()
                    drawPath(fangPath, bodyColor)
                    val bf = (mh * 0.38f).coerceAtMost(18f)
                    fangPath.reset()
                    fangPath.moveTo(-10f, mBot + 1f); fangPath.lineTo(10f, mBot + 1f); fangPath.lineTo(0f, mBot - bf); fangPath.close()
                    drawPath(fangPath, bodyColor)
                }
            }
        }
    }
}

/**
 * Alternative monochrome expanding circle "Portal" transition for FekaStudio.
 */
@Composable
fun PortalSwipeTransition(
    progress: Float,
    modifier: Modifier = Modifier
) {
    val p = progress.coerceIn(0f, 1f)
    if (p <= 0.01f || p >= 0.99f) return
    val arc = sin(p * PI).toFloat()

    Canvas(modifier = modifier) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val maxR = size.maxDimension * 0.72f
        drawCircle(
            color = Color.Black.copy(alpha = arc * 0.85f),
            radius = maxR * (0.15f + arc * 0.85f),
            center = Offset(cx, cy)
        )
        drawCircle(
            color = Color.White.copy(alpha = arc * 0.65f),
            radius = maxR * (0.15f + arc * 0.85f),
            center = Offset(cx, cy),
            style = Stroke(width = 4.dp.toPx() * arc)
        )
    }
}
