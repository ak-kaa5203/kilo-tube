package com.kilotube.app.ui.theme

import androidx.compose.animation.core.CubicBezierEasing

/**
 * Unified Cubic-Bezier motion curves used across KiloTube so every movement,
 * transition, overlay, and micro-interaction feels fluid and consistent.
 */
object KiloMotion {
    /** Balanced fluid ease-in-out curve (calm, no overshoot/jitter). */
    val Standard = CubicBezierEasing(0.4f, 0.0f, 0.2f, 1.0f)

    /** Emphasized decelerate curve for incoming sheets, screens, and player overlays. */
    val Enter = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1.0f)

    /** Smooth accelerate curve for dismissing sheets, screens, and player overlays. */
    val Exit = CubicBezierEasing(0.3f, 0.0f, 0.8f, 0.15f)

    /** Gentle decelerating curve for interactive controls (e.g., gear rotation). */
    val SmoothOut = CubicBezierEasing(0.2f, 0.0f, 0.0f, 1.0f)

    /** Subtle fluid Bezier curve for continuous looping rotation (spinner). */
    val Spin = CubicBezierEasing(0.4f, 0.22f, 0.6f, 0.78f)
}
