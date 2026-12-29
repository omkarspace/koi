package io.github.omkarspace.koi.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlin.math.abs
import kotlin.math.sign

/**
 * Fluid, physical motion primitives modeled on Apple's Designing Fluid Interfaces (WWDC):
 * - Critically damped springs by default (dampingRatio = 1.0f, zero gratuitous overshoot)
 * - Under-damped springs reserved exclusively for momentum/flick gestures
 * - Instant pointer-down response via GPU-only graphicsLayer scale/alpha
 * - Apple's exact rubber-band resistance and momentum-projection equations
 */
object KoiMotion {
    /** Critically damped default UI spring (~0.35s response, zero bounce). */
    val FluidFloatSpring = spring<Float>(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = 420f
    )

    /** Snappy critically damped spring for press-down & micro-interactions. */
    val PressFloatSpring = spring<Float>(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = Spring.StiffnessHigh
    )

    /** Momentum-carrying spring with subtle physical settle after a flick/drag release. */
    val MomentumFloatSpring = spring<Float>(
        dampingRatio = 0.82f,
        stiffness = 380f
    )

    /** Critically damped spatial transition spring for screen & sheet slides. */
    val SpatialIntOffsetSpring = spring<IntOffset>(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = 400f
    )

    /** Critically damped size morph spring for expanding/collapsing bars & trays. */
    val SpatialIntSizeSpring = spring<IntSize>(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = 440f
    )

    /**
     * Apple's rubber-band resistance equation for continuous 1:1 boundary pull:
     * returns a smoothly asymptotic displacement that never hits a harsh wall.
     */
    fun rubberBand(offset: Float, dimension: Float, coefficient: Float = 0.55f): Float {
        if (dimension <= 0f || offset == 0f) return 0f
        val magnitude = abs(offset)
        val damped = (1f - (1f / ((magnitude * coefficient / dimension) + 1f))) * dimension
        return damped * sign(offset)
    }

    /**
     * Apple's momentum projection formula from Designing Fluid Interfaces:
     * predicts the natural resting offset from release velocity (px/s).
     */
    fun projectMomentum(velocityPxPerSec: Float, decelerationRate: Float = 0.998f): Float {
        return (velocityPxPerSec / 1000f) * decelerationRate / (1f - decelerationRate)
    }
}

/**
 * Instant pointer-down tactile feedback modifier:
 * responds on touch-down (not release) using GPU-only [graphicsLayer] scaling
 * so buttons, pills, and chips feel physically grounded with zero layout churn.
 */
fun Modifier.koiPressable(
    enabled: Boolean = true,
    pressedScale: Float = 0.965f,
    pressedAlpha: Float = 0.88f,
    role: Role? = null,
    onClick: () -> Unit
): Modifier = composed {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) pressedScale else 1f,
        animationSpec = KoiMotion.PressFloatSpring,
        label = "koi_press_scale"
    )
    val alpha by animateFloatAsState(
        targetValue = if (pressed && enabled) pressedAlpha else 1f,
        animationSpec = KoiMotion.PressFloatSpring,
        label = "koi_press_alpha"
    )
    this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
            this.alpha = alpha
        }
        .clickable(
            interactionSource = interactionSource,
            indication = null,
            enabled = enabled,
            role = role,
            onClick = onClick
        )
}
