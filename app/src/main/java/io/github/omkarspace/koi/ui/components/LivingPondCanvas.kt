package io.github.omkarspace.koi.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.omkarspace.koi.core.util.StowHaptics
import io.github.omkarspace.koi.ui.theme.KoiEditorialSerif
import io.github.omkarspace.koi.ui.theme.LocalKoiDarkTheme
import io.github.omkarspace.koi.ui.theme.StowMonoFamily
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

private class PondKoiState(
    var nx: Float, // normalized -1..1 relative to pond radius
    var ny: Float,
    var angle: Float,
    var targetNx: Float,
    var targetNy: Float,
    var phase: Float,
    val wake: ArrayDeque<Pair<Float, Float>> = ArrayDeque()
)

private data class PondRipple(
    val nx: Float,
    val ny: Float,
    var radiusFraction: Float,
    var alpha: Float,
    val isCoral: Boolean
)

private data class AmbientMote(
    var fx: Float,
    var fy: Float,
    val radiusDp: Float,
    val dx: Float,
    val dy: Float,
    val alpha: Float
)

/**
 * 1:1 Native Jetpack Compose implementation of the Koi Spatial Living Zen Pond:
 * - Full-viewport stone/washi surround with gentle drifting ambient motes
 * - Organic slightly-imperfect clear jade-teal (Obsidian) / crystal celadon (Washi) water basin
 * - 5 smooth submerged river pebbles & 2 drifting underwater light caustics
 * - Two equal-size 6-facet Origami Koi (Molten Coral + Tancho Pearl/Indigo with crimson crown dot)
 * - Non-generic Yin-Yang Orbit wake-painted luminous progress arcs when catching/downloading
 * - Two gently bobbing Japanese lily pads resting right on the pond rim ABOVE the swimming Koi
 * - Transparent floating serif DROP / % / STILL ✓ trigger directly over the clear water
 */
@Composable
fun LivingPondCanvas(
    isLoading: Boolean,
    isIndeterminate: Boolean,
    progress: Float,
    isCompleteFlash: Boolean,
    centerPrimaryLabel: String,
    centerSubLabel: String,
    onCenterTap: () -> Unit,
    onSwipeUpToArchive: () -> Unit = {},
    onSwipeLeftToCinema: () -> Unit = {},
    modifier: Modifier = Modifier,
    pondCenterYFraction: Float = 0.565f,
    isPaused: Boolean = false
) {
    val isDark = LocalKoiDarkTheme.current
    val view = LocalView.current

    val currentOnCenterTap by rememberUpdatedState(onCenterTap)
    val currentOnSwipeUpToArchive by rememberUpdatedState(onSwipeUpToArchive)
    val currentOnSwipeLeftToCinema by rememberUpdatedState(onSwipeLeftToCinema)
    val currentIsLoading by rememberUpdatedState(isLoading)
    val scratchPath = remember { Path() }
    val cachedGeometry = remember {
        object {
            var size: Size = Size.Unspecified
            var rimPx: Float = 0f
            var yFrac: Float = -1f
            var outerRim: Path = Path()
            var pondPath: Path = Path()
        }
    }

    val koiCoral = remember {
        PondKoiState(nx = 0.38f, ny = -0.35f, angle = 2.1f, targetNx = -0.38f, targetNy = 0.30f, phase = 0f)
    }
    val koiContrast = remember {
        PondKoiState(nx = -0.38f, ny = 0.36f, angle = -1.0f, targetNx = 0.38f, targetNy = -0.34f, phase = 2.8f)
    }
    val ripples = remember { mutableStateListOf<PondRipple>() }
    val motes = remember {
        List(12) { i ->
            AmbientMote(
                fx = ((i * 73 + 29) % 336) / 336f,
                fy = ((i * 119 + 41) % 670) / 670f,
                radiusDp = 1f + (i % 3) * 0.55f,
                dx = (if (i % 2 == 0) 1f else -1f) * (0.008f + (i % 4) * 0.004f),
                dy = -0.006f - (i % 3) * 0.003f,
                alpha = 0.10f + (i % 4) * 0.04f
            )
        }
    }

    var waveTick by remember { mutableFloatStateOf(0f) }
    var orbitAngle by remember { mutableFloatStateOf(0f) }
    var frameTick by remember { mutableLongStateOf(0L) }
    var isCenterPressed by remember { mutableStateOf(false) }

    val scope = rememberCoroutineScope()
    val dragOffsetX = remember { Animatable(0f) }
    val dragOffsetY = remember { Animatable(0f) }
    val centerScale by animateFloatAsState(
        targetValue = if (isCenterPressed) 0.94f else 1f,
        animationSpec = KoiMotion.PressFloatSpring,
        label = "pond_center_press_scale"
    )

    LaunchedEffect(isCompleteFlash) {
        if (isCompleteFlash) {
            ripples.add(PondRipple(0f, 0f, 0.52f, 0.90f, isCoral = true))
            ripples.add(PondRipple(0f, 0f, 0.35f, 0.70f, isCoral = false))
        }
    }

    LaunchedEffect(isLoading, isIndeterminate, isPaused) {
        if (isPaused) return@LaunchedEffect
        var lastNanos = 0L
        while (true) {
            withFrameNanos { nowNanos ->
                val dt = if (lastNanos == 0L) 0.016f else ((nowNanos - lastNanos) / 1_000_000_000f).coerceIn(0.004f, 0.05f)
                lastNanos = nowNanos
                waveTick += dt * 2.7f

                val orbitR = 0.59f
                if (isLoading) {
                    orbitAngle = (orbitAngle + dt * (if (isIndeterminate) 3.1f else 2.65f)) % (2f * PI.toFloat())
                    steerKoiOrbit(koiCoral, orbitAngle, orbitR, dt)
                    steerKoiOrbit(koiContrast, orbitAngle + PI.toFloat(), orbitR, dt)
                } else {
                    stepFreeKoi(koiCoral, dt, speed = 0.44f, seed = 1.1f, waveTick = waveTick)
                    stepFreeKoi(koiContrast, dt, speed = 0.41f, seed = 3.7f, waveTick = waveTick)
                }

                // Smooth wake trail behind tail base
                listOf(koiCoral, koiContrast).forEach { f ->
                    val maxLen = if (isLoading) 26 else 16
                    f.wake.addFirst((f.nx - cos(f.angle) * 0.15f) to (f.ny - sin(f.angle) * 0.15f))
                    while (f.wake.size > maxLen) f.wake.removeLast()
                }

                // Expand surface ripples
                val iter = ripples.iterator()
                while (iter.hasNext()) {
                    val rp = iter.next()
                    rp.radiusFraction += dt * 0.72f
                    rp.alpha *= (1f - dt * 1.85f).coerceIn(0.85f, 0.99f)
                    if (rp.alpha < 0.018f || rp.radiusFraction > 1.35f) iter.remove()
                }

                // Drift ambient motes softly
                motes.forEach { m ->
                    m.fx = (m.fx + m.dx * dt + 1f) % 1f
                    m.fy = (m.fy + m.dy * dt + 1f) % 1f
                }

                frameTick = nowNanos
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                var totalDx = 0f
                var totalDy = 0f
                var hapticCrossed = false
                val velocityTracker = VelocityTracker()
                val commitThresholdPx = 88.dp.toPx()
                val rubberMaxPx = 42.dp.toPx()

                detectDragGestures(
                    onDragStart = {
                        totalDx = 0f
                        totalDy = 0f
                        hapticCrossed = false
                        velocityTracker.resetTracking()
                        // Interrupt any in-flight spring cleanly from live value
                        scope.launch {
                            dragOffsetX.stop()
                            dragOffsetY.stop()
                        }
                    },
                    onDrag = { change, dragAmount ->
                        totalDx += dragAmount.x
                        totalDy += dragAmount.y
                        velocityTracker.addPosition(change.uptimeMillis, change.position)

                        // 1:1 rubber-banded physical pull in valid navigation directions (Up = Archive, Left = Still)
                        val clampedUp = totalDy.coerceAtMost(0f)
                        val clampedLeft = totalDx.coerceAtMost(0f)
                        val rbY = KoiMotion.rubberBand(clampedUp, rubberMaxPx, coefficient = 0.55f)
                        val rbX = KoiMotion.rubberBand(clampedLeft, rubberMaxPx, coefficient = 0.55f)
                        scope.launch {
                            if (abs(totalDy) >= abs(totalDx)) {
                                dragOffsetY.snapTo(rbY)
                                dragOffsetX.snapTo(0f)
                            } else {
                                dragOffsetX.snapTo(rbX)
                                dragOffsetY.snapTo(0f)
                            }
                        }

                        // Subtle detent haptic the instant user crosses commit threshold
                        val crossedUp = totalDy < -commitThresholdPx && abs(totalDy) > abs(totalDx) * 1.2f
                        val crossedLeft = totalDx < -commitThresholdPx && abs(totalDx) > abs(totalDy) * 1.2f
                        if ((crossedUp || crossedLeft) && !hapticCrossed) {
                            hapticCrossed = true
                            StowHaptics.tick(view)
                        }
                    },
                    onDragCancel = {
                        scope.launch {
                            dragOffsetX.animateTo(0f, KoiMotion.FluidFloatSpring)
                        }
                        scope.launch {
                            dragOffsetY.animateTo(0f, KoiMotion.FluidFloatSpring)
                        }
                    },
                    onDragEnd = {
                        val vel = velocityTracker.calculateVelocity()
                        val projectedDy = totalDy + KoiMotion.projectMomentum(vel.y) * 0.22f
                        val projectedDx = totalDx + KoiMotion.projectMomentum(vel.x) * 0.22f

                        val commitUp = projectedDy < -commitThresholdPx && abs(projectedDy) > abs(projectedDx) * 1.15f
                        val commitLeft = projectedDx < -commitThresholdPx && abs(projectedDx) > abs(projectedDy) * 1.15f

                        if (commitUp) {
                            StowHaptics.snap(view)
                            currentOnSwipeUpToArchive()
                        } else if (commitLeft) {
                            StowHaptics.snap(view)
                            currentOnSwipeLeftToCinema()
                        }

                        // Spring back cleanly with velocity handoff
                        scope.launch {
                            dragOffsetX.animateTo(
                                targetValue = 0f,
                                animationSpec = KoiMotion.MomentumFloatSpring,
                                initialVelocity = vel.x * 0.15f
                            )
                        }
                        scope.launch {
                            dragOffsetY.animateTo(
                                targetValue = 0f,
                                animationSpec = KoiMotion.MomentumFloatSpring,
                                initialVelocity = vel.y * 0.15f
                            )
                        }
                    }
                )
            }
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = { offset ->
                        val cx = size.width / 2f
                        val cy = size.height * pondCenterYFraction
                        val pondR = minOf(size.width * 0.37f, size.height * 0.21f)
                        val dist = hypot(offset.x - cx, offset.y - cy)
                        if (dist <= pondR * 0.58f) {
                            isCenterPressed = true
                        }
                        try {
                            tryAwaitRelease()
                        } finally {
                            isCenterPressed = false
                        }
                    },
                    onTap = { offset ->
                        val cx = size.width / 2f
                        val cy = size.height * pondCenterYFraction
                        val pondR = minOf(size.width * 0.37f, size.height * 0.21f)
                        val dx = offset.x - cx
                        val dy = offset.y - cy
                        val dist = hypot(dx, dy)
                        val nx = (dx / pondR).coerceIn(-0.95f, 0.95f)
                        val ny = (dy / pondR).coerceIn(-0.95f, 0.95f)

                        if (dist <= pondR * 1.18f) {
                            StowHaptics.tick(view)
                            ripples.add(PondRipple(nx, ny, 0.05f, 0.75f, isCoral = true))
                            ripples.add(PondRipple(nx, ny, 0.01f, 0.48f, isCoral = false))
                            if (!currentIsLoading) {
                                val clampedR = minOf(dist / pondR, 0.74f)
                                val ang = atan2(dy, dx)
                                val tx = cos(ang) * clampedR
                                val ty = sin(ang) * clampedR
                                val dA = hypot(koiCoral.nx - tx, koiCoral.ny - ty)
                                val dB = hypot(koiContrast.nx - tx, koiContrast.ny - ty)
                                val nearest = if (dA <= dB) koiCoral else koiContrast
                                nearest.targetNx = tx
                                nearest.targetNy = ty
                            }
                            if (dist <= pondR * 0.54f) {
                                currentOnCenterTap()
                            }
                        }
                    }
                )
            }
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    translationX = dragOffsetX.value * 0.45f
                    translationY = dragOffsetY.value * 0.45f
                }
        ) {
            @Suppress("UNUSED_VARIABLE")
            val t = frameTick

            val cx = size.width / 2f
            val cy = size.height * pondCenterYFraction
            val pondR = minOf(size.width * 0.37f, size.height * 0.21f)

            // 1. Serene Surround Stone / Washi Background
            drawRect(color = if (isDark) Color(0xFF0D0C0B) else Color(0xFFF4EEE6))

            // 2. Natural Organic Stone Rim Shadow Around Pond Basin (cached per canvas Size)
            val rimPx = 7.dp.toPx()
            if (cachedGeometry.size != size || cachedGeometry.rimPx != rimPx || cachedGeometry.yFrac != pondCenterYFraction) {
                cachedGeometry.size = size
                cachedGeometry.rimPx = rimPx
                cachedGeometry.yFrac = pondCenterYFraction
                cachedGeometry.outerRim = buildOrganicPondPath(cx, cy, pondR + rimPx)
                cachedGeometry.pondPath = buildOrganicPondPath(cx, cy, pondR)
            }
            val outerRim = cachedGeometry.outerRim
            drawPath(
                path = outerRim,
                color = if (isDark) Color.White.copy(alpha = 0.04f) else Color(0xFF5A4E42).copy(alpha = 0.11f)
            )

            // 3. Clip Inside the Organic Pond Water Basin
            val pondPath = cachedGeometry.pondPath
            clipPath(pondPath) {
                // Deep Layered Translucent Clear Pond Water Gradient (Exact koi_spatial_ux.html stops!)
                drawRect(
                    brush = Brush.radialGradient(
                        colorStops = if (isDark) {
                            arrayOf(
                                0.0f to Color(0xFF163236),
                                0.55f to Color(0xFF0F2226),
                                0.88f to Color(0xFF0B1518),
                                1.0f to Color(0xFF070D0F)
                            )
                        } else {
                            arrayOf(
                                0.0f to Color(0xFFE3F2F0),
                                0.58f to Color(0xFFCBE2E0),
                                0.90f to Color(0xFFB2CFD0),
                                1.0f to Color(0xFF98B9BC)
                            )
                        },
                        center = Offset(cx - pondR * 0.11f, cy - pondR * 0.15f),
                        radius = pondR * 1.08f
                    )
                )

                // 5 Smooth Submerged River Pebbles on the pond floor
                drawSubmergedRiverPebbles(cx, cy, pondR, isDark)

                // 2 Soft Drifting Underwater Light Caustics
                val causticColor = if (isDark) Color(0xFF82D7D4).copy(alpha = 0.06f) else Color.White.copy(alpha = 0.28f)
                for (k in 0..1) {
                    val cr = pondR * (0.36f + k * 0.28f) + sin(waveTick * 0.7f + k) * pondR * 0.04f
                    val ox = cx + sin(waveTick * 0.4f + k) * pondR * 0.05f
                    val oy = cy + cos(waveTick * 0.35f + k) * pondR * 0.04f
                    rotate(degrees = (waveTick * 8.5f), pivot = Offset(ox, oy)) {
                        drawOval(
                            color = causticColor,
                            topLeft = Offset(ox - cr, oy - cr * 0.86f),
                            size = Size(cr * 2f, cr * 1.72f),
                            style = Stroke(width = 1.4.dp.toPx())
                        )
                    }
                }

                // NON-GENERIC LOADING ANIMATION: Twin-Koi Painted Luminous Yin-Yang Progress Arcs!
                val showArcs = isLoading || isCompleteFlash
                if (showArcs) {
                    val orbitR = pondR * 0.59f
                    val arcTopLeft = Offset(cx - orbitR, cy - orbitR)
                    val arcSize = Size(orbitR * 2f, orbitR * 2f)
                    val pct = when {
                        isCompleteFlash -> 1f
                        isIndeterminate -> 0.55f
                        else -> progress.coerceIn(0.06f, 1f)
                    }
                    val sweepDeg = pct * 180f // Each Koi paints half of the full 360° circle!
                    val headDegA = if (isLoading) (orbitAngle * 180f / PI.toFloat()) else -90f
                    val headDegB = headDegA + 180f

                    // Subtle recessed water-current track
                    drawCircle(
                        color = if (isDark) Color.White.copy(alpha = 0.08f) else Color(0xFF14373C).copy(alpha = 0.10f),
                        radius = orbitR,
                        center = Offset(cx, cy),
                        style = Stroke(width = 2.6.dp.toPx())
                    )

                    // Coral Koi's Painted Luminous Arc
                    drawArc(
                        color = Color(0xFFFF5E3A).copy(alpha = 0.26f),
                        startAngle = headDegA - sweepDeg,
                        sweepAngle = sweepDeg,
                        useCenter = false,
                        topLeft = arcTopLeft,
                        size = arcSize,
                        style = Stroke(width = 10.dp.toPx(), cap = StrokeCap.Round)
                    )
                    drawArc(
                        color = Color(0xFFFF5E3A),
                        startAngle = headDegA - sweepDeg,
                        sweepAngle = sweepDeg,
                        useCenter = false,
                        topLeft = arcTopLeft,
                        size = arcSize,
                        style = Stroke(width = 3.2.dp.toPx(), cap = StrokeCap.Round)
                    )

                    // Pearl/Indigo Koi's Opposing Painted Arc
                    val contrastArcCol = if (isDark) Color(0xFFE8F6F5) else Color(0xFF263C47)
                    drawArc(
                        color = contrastArcCol.copy(alpha = 0.24f),
                        startAngle = headDegB - sweepDeg,
                        sweepAngle = sweepDeg,
                        useCenter = false,
                        topLeft = arcTopLeft,
                        size = arcSize,
                        style = Stroke(width = 9.dp.toPx(), cap = StrokeCap.Round)
                    )
                    drawArc(
                        color = contrastArcCol,
                        startAngle = headDegB - sweepDeg,
                        sweepAngle = sweepDeg,
                        useCenter = false,
                        topLeft = arcTopLeft,
                        size = arcSize,
                        style = Stroke(width = 3.0.dp.toPx(), cap = StrokeCap.Round)
                    )
                }

                // Smooth Continuous Trailing Wake Ribbons
                drawSmoothWake(koiCoral, cx, cy, pondR, Color(0xFFFF6E48).copy(alpha = 0.26f), scratchPath)
                drawSmoothWake(
                    koiContrast,
                    cx,
                    cy,
                    pondR,
                    if (isDark) Color(0xFFE1F4F3).copy(alpha = 0.22f) else Color(0xFF263C47).copy(alpha = 0.16f),
                    scratchPath
                )

                // Scale unit matches koi_spatial_ux.html (0.92 * pondR / 122f) — Strictly identical for BOTH Koi!
                val koiUnit = (pondR / 122f) * 0.92f
                val ax = cx + koiCoral.nx * pondR
                val ay = cy + koiCoral.ny * pondR
                val bx = cx + koiContrast.nx * pondR
                val by = cy + koiContrast.ny * pondR
                val shX = 7f * (pondR / 122f)
                val shY = 10f * (pondR / 122f)

                // Underwater Offset Shadows
                drawFacetedOrigamiKoi(ax + shX, ay + shY, koiCoral.angle, koiCoral.phase, koiUnit, isCoral = true, isShadow = true, isDark = isDark, scratchPath = scratchPath)
                drawFacetedOrigamiKoi(bx + shX, by + shY, koiContrast.angle, koiContrast.phase, koiUnit, isCoral = false, isShadow = true, isDark = isDark, scratchPath = scratchPath)

                // Both Equal-Size Contrasting 6-Facet Origami Koi
                drawFacetedOrigamiKoi(bx, by, koiContrast.angle, koiContrast.phase, koiUnit, isCoral = false, isShadow = false, isDark = isDark, scratchPath = scratchPath)
                drawFacetedOrigamiKoi(ax, ay, koiCoral.angle, koiCoral.phase, koiUnit, isCoral = true, isShadow = false, isDark = isDark, scratchPath = scratchPath)

                // Expanding Dual Water-Surface Ripples inside pond
                ripples.forEach { rp ->
                    val rx = cx + rp.nx * pondR
                    val ry = cy + rp.ny * pondR
                    val col = when {
                        rp.isCoral -> Color(0xFFFF734E).copy(alpha = rp.alpha)
                        isDark -> Color(0xFFDCF5F5).copy(alpha = rp.alpha)
                        else -> Color(0xFF26484E).copy(alpha = rp.alpha)
                    }
                    drawCircle(
                        color = col,
                        radius = rp.radiusFraction * pondR,
                        center = Offset(rx, ry),
                        style = Stroke(width = 1.3.dp.toPx())
                    )
                }

                // Subtle Water Surface Specular Reflection Arc (Upper-Left Glass Water Sheen)
                val sheenR = pondR - 8.dp.toPx()
                drawArc(
                    color = if (isDark) Color(0xFFC8F0EE).copy(alpha = 0.11f) else Color.White.copy(alpha = 0.55f),
                    startAngle = 214f,
                    sweepAngle = 46f,
                    useCenter = false,
                    topLeft = Offset(cx - sheenR, cy - sheenR),
                    size = Size(sheenR * 2f, sheenR * 2f),
                    style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
                )
            }

            // 4. Crisp Natural Stone Rim Stroke
            drawPath(
                path = pondPath,
                color = if (isDark) Color(0xFFA5D7D4).copy(alpha = 0.16f) else Color(0xFF2A4E52).copy(alpha = 0.22f),
                style = Stroke(width = 1.5.dp.toPx())
            )

            // 5. Two Minimalist Floating Japanese Lily Pads Resting RIGHT ON THE POND RIM (drawn ABOVE clip & Koi!)
            val padUnit = pondR / 122f
            drawZenLilyPad(
                x = cx - 84f * padUnit,
                y = cy - 70f * padUnit,
                r = 24f * padUnit,
                notchRad = 0.7f,
                hasBud = false,
                waveTick = waveTick,
                isDark = isDark
            )
            drawZenLilyPad(
                x = cx + 86f * padUnit,
                y = cy + 72f * padUnit,
                r = 19f * padUnit,
                notchRad = -2.2f,
                hasBud = true,
                waveTick = waveTick,
                isDark = isDark
            )

            // 6. Gentle Drifting Ambient Motes across the full surround
            motes.forEach { m ->
                drawCircle(
                    color = if (isDark) Color(0xFFFFC8AF).copy(alpha = m.alpha) else Color(0xFFB45F37).copy(alpha = m.alpha * 0.65f),
                    radius = m.radiusDp.dp.toPx(),
                    center = Offset(m.fx * size.width, m.fy * size.height)
                )
            }
        }

        // Transparent Floating Water-Surface Trigger Centered Over the Pond (Zero Opaque Disc!)
        BoxWithConstraints(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .offset(y = maxHeight * (pondCenterYFraction - 0.5f))
                    .graphicsLayer {
                        translationX = dragOffsetX.value * 0.65f
                        translationY = dragOffsetY.value * 0.65f
                        scaleX = centerScale
                        scaleY = centerScale
                    },
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = centerPrimaryLabel,
                    style = TextStyle(
                        fontFamily = KoiEditorialSerif,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 27.sp,
                        letterSpacing = (-0.5).sp,
                        color = if (isCompleteFlash) {
                            if (isDark) Color(0xFF7CF0C4) else Color(0xFF14532D)
                        } else if (isDark) {
                            Color(0xFFF8F4EE)
                        } else {
                            Color(0xFF142325)
                        },
                        shadow = Shadow(
                            color = if (isDark) Color.Black.copy(alpha = 0.65f) else Color.White.copy(alpha = 0.65f),
                            offset = Offset(0f, 2f),
                            blurRadius = 10f
                        )
                    )
                )
                if (centerSubLabel.isNotBlank()) {
                    Text(
                        text = centerSubLabel,
                        style = TextStyle(
                            fontFamily = StowMonoFamily,
                            fontSize = 11.sp,
                            color = if (isDark) Color(0xFFB9CECF).copy(alpha = 0.85f) else Color(0xFF3C585C).copy(alpha = 0.88f),
                            shadow = Shadow(
                                color = if (isDark) Color.Black.copy(alpha = 0.55f) else Color.White.copy(alpha = 0.55f),
                                offset = Offset(0f, 1f),
                                blurRadius = 6f
                            )
                        )
                    )
                }
            }
        }
    }
}

private fun stepFreeKoi(f: PondKoiState, dt: Float, speed: Float, seed: Float, waveTick: Float) {
    f.phase += dt * 4.1f
    val dx = f.targetNx - f.nx
    val dy = f.targetNy - f.ny
    val dist = hypot(dx, dy)
    if (dist < 0.18f) {
        val ra = waveTick * 0.55f + seed * 2.7f + sin(waveTick * 0.9f + seed) * 1.4f
        val rr = 0.22f + 0.42f * ((sin(ra * 1.7f) + 1f) * 0.5f)
        f.targetNx = cos(ra) * rr
        f.targetNy = sin(ra) * rr
    }
    val desired = atan2(dy, dx)
    f.angle = lerpAngle(f.angle, desired, (dt * 2.8f).coerceAtMost(1f))
    f.nx += cos(f.angle) * speed * dt
    f.ny += sin(f.angle) * speed * dt
    val rad = hypot(f.nx, f.ny)
    if (rad > 0.76f) {
        f.nx = (f.nx / rad) * 0.76f
        f.ny = (f.ny / rad) * 0.76f
    }
}

private fun steerKoiOrbit(f: PondKoiState, targetOrbitAngle: Float, orbitR: Float, dt: Float) {
    f.phase += dt * 8.8f
    val tx = cos(targetOrbitAngle) * orbitR
    val ty = sin(targetOrbitAngle) * orbitR
    val tangentAngle = targetOrbitAngle + (PI.toFloat() / 2f)
    val dx = tx - f.nx
    val dy = ty - f.ny
    val dist = hypot(dx, dy)
    val lerp = (dt * 8.2f).coerceAtMost(1f)
    f.nx += dx * lerp
    f.ny += dy * lerp
    val desired = if (dist > 0.15f) atan2(dy, dx) else tangentAngle
    f.angle = lerpAngle(f.angle, desired, (dt * 11f).coerceAtMost(1f))
}

private fun lerpAngle(a: Float, b: Float, t: Float): Float {
    var diff = (b - a) % (2f * PI.toFloat())
    if (diff > PI) diff -= 2f * PI.toFloat()
    if (diff < -PI) diff += 2f * PI.toFloat()
    return a + diff * t
}

private fun buildOrganicPondPath(cx: Float, cy: Float, radius: Float): Path {
    val path = Path()
    val steps = 64
    for (i in 0..steps) {
        val a = (i.toFloat() / steps) * (2f * PI.toFloat())
        val wobble = (sin(a * 3f + 0.4f) * 0.026f + cos(a * 2f - 0.8f) * 0.020f)
        val r = radius * (1f + wobble)
        val x = cx + cos(a) * r
        val y = cy + sin(a) * r
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    return path
}

private val POND_PEBBLES = listOf(
    floatArrayOf(-48f, 52f, 16f, 11f, 23f),
    floatArrayOf(52f, -46f, 14f, 10f, -29f),
    floatArrayOf(26f, 66f, 11f, 8f, 46f),
    floatArrayOf(-62f, -22f, 12f, 9f, -12f),
    floatArrayOf(4f, -74f, 15f, 9f, 14f)
)

private fun DrawScope.drawSubmergedRiverPebbles(cx: Float, cy: Float, pondR: Float, isDark: Boolean) {
    val u = pondR / 122f
    val fill = if (isDark) Color(0xFF060C0E).copy(alpha = 0.45f) else Color(0xFF375C5F).copy(alpha = 0.16f)
    POND_PEBBLES.forEach { p ->
        val px = cx + p[0] * u
        val py = cy + p[1] * u
        val rx = p[2] * u
        val ry = p[3] * u
        rotate(degrees = p[4], pivot = Offset(px, py)) {
            drawOval(color = fill, topLeft = Offset(px - rx, py - ry), size = Size(rx * 2f, ry * 2f))
        }
    }
}

private fun DrawScope.drawSmoothWake(
    f: PondKoiState,
    cx: Float,
    cy: Float,
    pondR: Float,
    color: Color,
    scratchPath: Path
) {
    val pts = f.wake
    if (pts.size < 3) return
    scratchPath.reset()
    pts.forEachIndexed { idx, (nx, ny) ->
        val x = cx + nx * pondR
        val y = cy + ny * pondR
        if (idx == 0) scratchPath.moveTo(x, y) else scratchPath.lineTo(x, y)
    }
    drawPath(path = scratchPath, color = color, style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round))
}

private fun DrawScope.drawFacetedOrigamiKoi(
    cx: Float,
    cy: Float,
    angRad: Float,
    phase: Float,
    u: Float,
    isCoral: Boolean,
    isShadow: Boolean,
    isDark: Boolean,
    scratchPath: Path
) {
    val w1 = sin(phase) * 3.6f * u
    val w2 = sin(phase - 0.9f) * 6.2f * u

    val glowCol: Color
    val p1: Color
    val p2: Color
    val p3: Color
    val p4: Color
    val p5: Color
    val p6: Color
    val f1: Color
    val f2: Color
    val t1: Color
    val t2: Color
    val crownCol: Color?

    if (isCoral) {
        glowCol = Color(0xFFFF5E3A).copy(alpha = 0.28f)
        p1 = Color(0xFFFFA076); p2 = Color(0xFFFF5E3A); p3 = Color(0xFFFF7A52)
        p4 = Color(0xFFD9381C); p5 = Color(0xFFF44E2A); p6 = Color(0xFFB82512)
        f1 = Color(0xFFFF7C54).copy(alpha = 0.88f); f2 = Color(0xFFD6341A).copy(alpha = 0.88f)
        t1 = Color(0xFFFF825C); t2 = Color(0xFFCC2E16); crownCol = null
    } else if (isDark) {
        glowCol = Color(0xFFD2F2F0).copy(alpha = 0.22f)
        p1 = Color(0xFFFFFFFF); p2 = Color(0xFFE4ECEC); p3 = Color(0xFFF2F6F6)
        p4 = Color(0xFFB8C9CA); p5 = Color(0xFFD8E4E5); p6 = Color(0xFF94ABAD)
        f1 = Color(0xFFEBF6F6).copy(alpha = 0.88f); f2 = Color(0xFFAFC6C8).copy(alpha = 0.85f)
        t1 = Color(0xFFEFF6F6); t2 = Color(0xFFA8BCBE); crownCol = Color(0xFFFF4E2A)
    } else {
        glowCol = Color(0xFF1E4852).copy(alpha = 0.18f)
        p1 = Color(0xFF3A4F5C); p2 = Color(0xFF1F2F3A); p3 = Color(0xFF2E424E)
        p4 = Color(0xFF16232C); p5 = Color(0xFF253742); p6 = Color(0xFF111B22)
        f1 = Color(0xFF3A4F5C).copy(alpha = 0.86f); f2 = Color(0xFF192630).copy(alpha = 0.86f)
        t1 = Color(0xFF354A57); t2 = Color(0xFF18252E); crownCol = Color(0xFFFF5E3A)
    }

    val shadowCol = if (isDark) Color.Black.copy(alpha = 0.48f) else Color(0xFF0C2328).copy(alpha = 0.16f)

    withTransform({
        translate(left = cx, top = cy)
        rotate(degrees = angRad * 180f / PI.toFloat(), pivot = Offset.Zero)
    }) {
        if (!isShadow) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(glowCol, Color.Transparent),
                    center = Offset(2f * u, 0f),
                    radius = 38f * u
                ),
                radius = 38f * u,
                center = Offset.Zero
            )
        }

        fun tri(x0: Float, y0: Float, x1: Float, y1: Float, x2: Float, y2: Float, fill: Color) {
            scratchPath.reset()
            scratchPath.moveTo(x0, y0)
            scratchPath.lineTo(x1, y1)
            scratchPath.lineTo(x2, y2)
            scratchPath.close()
            drawPath(path = scratchPath, color = if (isShadow) shadowCol else fill)
        }

        // Exact 6-facet Origami Koi geometry from koi_spatial_ux.html!
        tri(24f * u, 0f, 8.5f * u, -9f * u, 3.5f * u, 0f, p1)
        tri(24f * u, 0f, 3.5f * u, 0f, 8.5f * u, 9f * u, p2)
        tri(8.5f * u, -9f * u, -9f * u, -7f * u + w1 * 0.45f, 3.5f * u, 0f, p3)
        tri(8.5f * u, 9f * u, 3.5f * u, 0f, -9f * u, 7f * u + w1 * 0.45f, p4)
        tri(3.5f * u, 0f, -9f * u, -7f * u + w1 * 0.45f, -22f * u, w2 * 0.62f, p5)
        tri(3.5f * u, 0f, -22f * u, w2 * 0.62f, -9f * u, 7f * u + w1 * 0.45f, p6)
        // Sweeping pectoral fins
        tri(6.5f * u, -8f * u, -3f * u, -18.5f * u + w1 * 0.3f, -5f * u, -6.5f * u, f1)
        tri(6.5f * u, 8f * u, -3f * u, 18.5f * u + w1 * 0.3f, -5f * u, 6.5f * u, f2)
        // Forked tail
        tri(-21f * u, w2 * 0.62f, -34f * u, -10f * u + w2, -27.5f * u, w2 * 0.82f, t1)
        tri(-21f * u, w2 * 0.62f, -27.5f * u, w2 * 0.82f, -34f * u, 10f * u + w2, t2)

        // Authentic Japanese Tancho crimson forehead jewel
        if (!isShadow && crownCol != null) {
            drawCircle(color = crownCol, radius = 2.8f * u, center = Offset(12.5f * u, 0f))
        }
    }
}

private fun DrawScope.drawZenLilyPad(
    x: Float,
    y: Float,
    r: Float,
    notchRad: Float,
    hasBud: Boolean,
    waveTick: Float,
    isDark: Boolean
) {
    val bobX = sin(waveTick * 0.6f + x * 0.02f) * 1.4.dp.toPx()
    val bobY = cos(waveTick * 0.5f + y * 0.02f) * 1.2.dp.toPx()
    val px = x + bobX
    val py = y + bobY
    val notchDeg = notchRad * 180f / PI.toFloat()

    // Soft underwater shadow beneath floating pad
    drawArc(
        color = if (isDark) Color.Black.copy(alpha = 0.42f) else Color(0xFF0F302D).copy(alpha = 0.16f),
        startAngle = notchDeg + 13f,
        sweepAngle = 334f,
        useCenter = true,
        topLeft = Offset(px + 3.dp.toPx() - r, py + 4.dp.toPx() - r),
        size = Size(r * 2f, r * 2f)
    )

    // Main serene sage-emerald leaf with radial shading
    drawArc(
        brush = Brush.radialGradient(
            colors = if (isDark) listOf(Color(0xFF3C6E58), Color(0xFF1E3C31)) else listOf(Color(0xFF6CA387), Color(0xFF44785E)),
            center = Offset(px - r * 0.25f, py - r * 0.25f),
            radius = r * 1.15f
        ),
        startAngle = notchDeg + 13f,
        sweepAngle = 334f,
        useCenter = true,
        topLeft = Offset(px - r, py - r),
        size = Size(r * 2f, r * 2f)
    )

    // Subtle radial leaf veins
    val veinCol = if (isDark) Color(0xFFA5DCC0).copy(alpha = 0.18f) else Color.White.copy(alpha = 0.28f)
    for (k in 1..5) {
        val va = notchRad + 0.55f + k * 0.95f
        drawLine(
            color = veinCol,
            start = Offset(px, py),
            end = Offset(px + cos(va) * r * 0.78f, py + sin(va) * r * 0.78f),
            strokeWidth = 0.9.dp.toPx(),
            cap = StrokeCap.Round
        )
    }

    // Tiny glowing coral lotus bud on secondary pad
    if (hasBud) {
        val bw = r * 0.56f
        val bh = r * 0.38f
        rotate(degrees = -22f, pivot = Offset(px + r * 0.15f, py - r * 0.10f)) {
            drawOval(
                color = Color(0xFFFF7B57),
                topLeft = Offset(px + r * 0.15f - bw / 2f, py - r * 0.10f - bh / 2f),
                size = Size(bw, bh)
            )
            drawOval(
                color = Color(0xFFFFD6C7),
                topLeft = Offset(px + r * 0.10f - bw * 0.25f, py - r * 0.13f - bh * 0.25f),
                size = Size(bw * 0.50f, bh * 0.50f)
            )
        }
    }
}
