package io.github.omkarspace.koi.ui.components

import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import io.github.omkarspace.koi.core.util.StowHaptics
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.sign

/**
 * Fluid, physical motion & specular material primitives modeled on Apple's
 * Designing Fluid Interfaces (WWDC):
 * - Critically damped springs by default (dampingRatio = 1.0f, zero gratuitous overshoot)
 * - Under-damped springs reserved exclusively for momentum/flick gestures
 * - Instant pointer-down response via GPU-only graphicsLayer scale/alpha
 * - Apple's exact rubber-band resistance and momentum-projection equations
 * - Reduced-motion awareness via Android's ANIMATOR_DURATION_SCALE
 * - Top-lit specular glass hairline borders for floating spatial chrome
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
     * Top-lit specular glass hairline border for floating spatial chrome
     * (Audio Tape Puck, Pond shelf pills, snackbars, and sheets).
     */
    fun glassBorder(isDark: Boolean, width: Dp = 1.dp): BorderStroke {
        val brush = if (isDark) {
            Brush.verticalGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.18f),
                    Color.White.copy(alpha = 0.06f)
                )
            )
        } else {
            Brush.verticalGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.85f),
                    Color.Black.copy(alpha = 0.10f)
                )
            )
        }
        return BorderStroke(width, brush)
    }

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
 * Checks whether the user has disabled system animations (Reduced Motion)
 * via Android Accessibility / Developer Options (`ANIMATOR_DURATION_SCALE == 0f`).
 */
@Composable
fun rememberKoiReducedMotion(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        try {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            ) == 0f
        } catch (_: Exception) {
            false
        }
    }
}

fun <T> koiReducedSpec(reducedMotion: Boolean, normal: FiniteAnimationSpec<T>): FiniteAnimationSpec<T> {
    return if (reducedMotion) snap() else normal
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
    val reducedMotion = rememberKoiReducedMotion()
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled && !reducedMotion) pressedScale else 1f,
        animationSpec = koiReducedSpec(reducedMotion, KoiMotion.PressFloatSpring),
        label = "koi_press_scale"
    )
    val alpha by animateFloatAsState(
        targetValue = if (pressed && enabled) pressedAlpha else 1f,
        animationSpec = koiReducedSpec(reducedMotion, KoiMotion.PressFloatSpring),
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

/**
 * 1:1 rubber-banded pull-down-to-dismiss gesture for sheets and full-bleed headers.
 * Tracks release velocity with Apple's momentum projection so a quick flick dismisses
 * cleanly while a partial drag springs back from the live presentation value.
 */
fun Modifier.koiPullDownDismiss(
    enabled: Boolean = true,
    commitThresholdDp: Dp = 96.dp,
    onDismiss: () -> Unit
): Modifier = composed {
    if (!enabled) return@composed this
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val currentOnDismiss by rememberUpdatedState(onDismiss)
    val offsetY = remember { Animatable(0f) }

    this
        .graphicsLayer {
            translationY = offsetY.value
            val progress = (offsetY.value / 420f).coerceIn(0f, 1f)
            val s = 1f - (progress * 0.035f)
            scaleX = s
            scaleY = s
        }
        .pointerInput(enabled) {
            val thresholdPx = commitThresholdDp.toPx()
            val maxRubberPx = 150.dp.toPx()
            var totalDy = 0f
            var hapticCrossed = false
            val velocityTracker = VelocityTracker()

            detectVerticalDragGestures(
                onDragStart = {
                    totalDy = 0f
                    hapticCrossed = false
                    velocityTracker.resetTracking()
                    scope.launch { offsetY.stop() }
                },
                onVerticalDrag = { change, dragAmount ->
                    totalDy = (totalDy + dragAmount).coerceAtLeast(0f)
                    velocityTracker.addPosition(change.uptimeMillis, change.position)
                    val damped = KoiMotion.rubberBand(totalDy, maxRubberPx, coefficient = 0.65f)
                    scope.launch { offsetY.snapTo(damped) }
                    if (totalDy >= thresholdPx && !hapticCrossed) {
                        hapticCrossed = true
                        StowHaptics.tick(view)
                    }
                },
                onDragCancel = {
                    scope.launch { offsetY.animateTo(0f, KoiMotion.FluidFloatSpring) }
                },
                onDragEnd = {
                    val velY = velocityTracker.calculateVelocity().y
                    val projected = totalDy + KoiMotion.projectMomentum(velY) * 0.22f
                    if (projected >= thresholdPx) {
                        StowHaptics.snap(view)
                        currentOnDismiss()
                    }
                    scope.launch {
                        offsetY.animateTo(
                            targetValue = 0f,
                            animationSpec = KoiMotion.MomentumFloatSpring,
                            initialVelocity = velY * 0.15f
                        )
                    }
                }
            )
        }
}

/**
 * 1:1 rubber-banded horizontal edge-swipe-right gesture to return to the previous spatial layer
 * (e.g., Settings → Pond or Queue → Pond). Only engages when the drag starts near the left edge
 * so horizontal carousels and sliders inside the screen are never hijacked.
 */
fun Modifier.koiEdgeSwipeBack(
    enabled: Boolean = true,
    edgeWidthDp: Dp = 36.dp,
    commitThresholdDp: Dp = 84.dp,
    onBack: () -> Unit
): Modifier = composed {
    if (!enabled) return@composed this
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val currentOnBack by rememberUpdatedState(onBack)
    val offsetX = remember { Animatable(0f) }

    this
        .graphicsLayer {
            translationX = offsetX.value
        }
        .pointerInput(enabled) {
            val edgePx = edgeWidthDp.toPx()
            val thresholdPx = commitThresholdDp.toPx()
            val maxRubberPx = 120.dp.toPx()
            var activeEdgeDrag = false
            var totalDx = 0f
            var hapticCrossed = false
            val velocityTracker = VelocityTracker()

            detectHorizontalDragGestures(
                onDragStart = { startOffset ->
                    activeEdgeDrag = startOffset.x <= edgePx
                    totalDx = 0f
                    hapticCrossed = false
                    velocityTracker.resetTracking()
                    if (activeEdgeDrag) {
                        scope.launch { offsetX.stop() }
                    }
                },
                onHorizontalDrag = { change, dragAmount ->
                    if (!activeEdgeDrag) return@detectHorizontalDragGestures
                    totalDx = (totalDx + dragAmount).coerceAtLeast(0f)
                    velocityTracker.addPosition(change.uptimeMillis, change.position)
                    val damped = KoiMotion.rubberBand(totalDx, maxRubberPx, coefficient = 0.65f)
                    scope.launch { offsetX.snapTo(damped) }
                    if (totalDx >= thresholdPx && !hapticCrossed) {
                        hapticCrossed = true
                        StowHaptics.tick(view)
                    }
                },
                onDragCancel = {
                    if (activeEdgeDrag) {
                        scope.launch { offsetX.animateTo(0f, KoiMotion.FluidFloatSpring) }
                    }
                    activeEdgeDrag = false
                },
                onDragEnd = {
                    if (!activeEdgeDrag) return@detectHorizontalDragGestures
                    val velX = velocityTracker.calculateVelocity().x
                    val projected = totalDx + KoiMotion.projectMomentum(velX) * 0.22f
                    if (projected >= thresholdPx) {
                        StowHaptics.snap(view)
                        currentOnBack()
                    }
                    scope.launch {
                        offsetX.animateTo(
                            targetValue = 0f,
                            animationSpec = KoiMotion.MomentumFloatSpring,
                            initialVelocity = velX * 0.15f
                        )
                    }
                    activeEdgeDrag = false
                }
            )
        }
}
