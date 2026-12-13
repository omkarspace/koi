package io.github.omkarspace.koi.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.omkarspace.koi.core.util.StowHaptics
import io.github.omkarspace.koi.ui.theme.KoiCoral
import io.github.omkarspace.koi.ui.theme.KoiCoralDeep
import io.github.omkarspace.koi.ui.theme.KoiCoralGlow
import io.github.omkarspace.koi.ui.theme.KoiCoralLightMode
import io.github.omkarspace.koi.ui.theme.KoiIndigoBody
import io.github.omkarspace.koi.ui.theme.KoiIndigoFin
import io.github.omkarspace.koi.ui.theme.KoiInkDark
import io.github.omkarspace.koi.ui.theme.KoiInkLight
import io.github.omkarspace.koi.ui.theme.KoiLilyPadDark
import io.github.omkarspace.koi.ui.theme.KoiLilyPadLight
import io.github.omkarspace.koi.ui.theme.KoiLilyVeinDark
import io.github.omkarspace.koi.ui.theme.KoiLilyVeinLight
import io.github.omkarspace.koi.ui.theme.KoiPearlBody
import io.github.omkarspace.koi.ui.theme.KoiPearlFin
import io.github.omkarspace.koi.ui.theme.KoiPondRimDark
import io.github.omkarspace.koi.ui.theme.KoiPondRimLight
import io.github.omkarspace.koi.ui.theme.KoiPondStoneDark
import io.github.omkarspace.koi.ui.theme.KoiPondStoneLight
import io.github.omkarspace.koi.ui.theme.KoiPondWaterDeepDark
import io.github.omkarspace.koi.ui.theme.KoiPondWaterDeepLight
import io.github.omkarspace.koi.ui.theme.KoiPondWaterMidDark
import io.github.omkarspace.koi.ui.theme.KoiPondWaterMidLight
import io.github.omkarspace.koi.ui.theme.KoiPondWaterShallowDark
import io.github.omkarspace.koi.ui.theme.KoiPondWaterShallowLight
import io.github.omkarspace.koi.ui.theme.KoiTanchoCrown
import io.github.omkarspace.koi.ui.theme.LocalKoiDarkTheme
import io.github.omkarspace.koi.ui.theme.StowMonoFamily
import kotlin.math.PI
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
    var speed: Float,
    val wake: ArrayDeque<Pair<Float, Float>> = ArrayDeque()
)

private data class PondRipple(
    val nx: Float,
    val ny: Float,
    var radiusFraction: Float,
    var alpha: Float
)

/**
 * Interactive 60–120Hz Living Zen Pond Canvas:
 * - Organic stone-rimmed translucent jade-teal (Dark) / sunlit celadon (Light) water pond
 * - Submerged smooth river pebbles & drifting underwater sunlight caustics
 * - Two equal-size contrasting Origami Koi (Molten Coral + Tancho Pearl/Indigo) swimming visibly beneath water
 * - Non-generic Yin-Yang Orbit wake-painted progress loader when catching/downloading
 * - Two gently bobbing Japanese lily pads (one with coral lotus bud) floating above the Koi
 */
@Composable
fun LivingPondCanvas(
    isLoading: Boolean,
    isIndeterminate: Boolean,
    progress: Float, // 0f..1f
    isCompleteFlash: Boolean,
    centerPrimaryLabel: String,
    centerSubLabel: String,
    onCenterTap: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = LocalKoiDarkTheme.current
    val view = LocalView.current

    val koiCoral = remember {
        PondKoiState(nx = -0.34f, ny = -0.18f, angle = 0.4f, targetNx = 0.36f, targetNy = 0.22f, phase = 0f, speed = 0.38f)
    }
    val koiContrast = remember {
        PondKoiState(nx = 0.34f, ny = 0.24f, angle = -2.4f, targetNx = -0.32f, targetNy = -0.20f, phase = 2.6f, speed = 0.36f)
    }
    val ripples = remember { mutableStateListOf<PondRipple>() }
    var elapsedSec by remember { mutableFloatStateOf(0f) }
    var orbitAngle by remember { mutableFloatStateOf(0f) }
    var frameTick by remember { mutableLongStateOf(0L) }

    // Spawn a celebration ripple wave whenever a catch completes
    LaunchedEffect(isCompleteFlash) {
        if (isCompleteFlash) {
            ripples.add(PondRipple(0f, 0f, 0.08f, 0.85f))
            ripples.add(PondRipple(0f, 0f, 0.02f, 0.55f))
        }
    }

    LaunchedEffect(isLoading, isIndeterminate) {
        var lastNanos = 0L
        while (true) {
            withFrameNanos { nowNanos ->
                val dt = if (lastNanos == 0L) 0.016f else ((nowNanos - lastNanos) / 1_000_000_000f).coerceIn(0.004f, 0.05f)
                lastNanos = nowNanos
                elapsedSec += dt

                if (isLoading) {
                    // Synchronized Yin-Yang Orbit around pond center
                    orbitAngle = (orbitAngle + dt * (if (isIndeterminate) 2.15f else 1.75f)) % (2f * PI.toFloat())
                    val orbitR = 0.50f
                    updateKoiOrbit(koiCoral, orbitAngle, orbitR, dt)
                    updateKoiOrbit(koiContrast, orbitAngle + PI.toFloat(), orbitR, dt)
                } else {
                    updateKoiFreeSwim(koiCoral, dt, elapsedSec, seed = 1.1f)
                    updateKoiFreeSwim(koiContrast, dt, elapsedSec, seed = 3.7f)
                }

                // Update water ripples
                val iter = ripples.iterator()
                while (iter.hasNext()) {
                    val r = iter.next()
                    r.radiusFraction += dt * 0.52f
                    r.alpha -= dt * 0.65f
                    if (r.alpha <= 0.01f || r.radiusFraction > 1.15f) {
                        iter.remove()
                    }
                }
                frameTick = nowNanos
            }
        }
    }

    Box(
        modifier = modifier
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    val cx = size.width / 2f
                    val cy = size.height / 2f
                    val pondR = minOf(size.width, size.height) * 0.44f
                    val nx = ((offset.x - cx) / pondR).coerceIn(-0.85f, 0.85f)
                    val ny = ((offset.y - cy) / pondR).coerceIn(-0.85f, 0.85f)
                    val distFromCenter = hypot(nx, ny)
                    StowHaptics.tick(view)
                    ripples.add(PondRipple(nx, ny, 0.04f, 0.72f))
                    // Attract nearest Koi toward the water ripple
                    val d1 = hypot(koiCoral.nx - nx, koiCoral.ny - ny)
                    val d2 = hypot(koiContrast.nx - nx, koiContrast.ny - ny)
                    val chosen = if (d1 <= d2) koiCoral else koiContrast
                    chosen.targetNx = nx.coerceIn(-0.62f, 0.62f)
                    chosen.targetNy = ny.coerceIn(-0.62f, 0.62f)

                    // Tapping the central trigger zone triggers drop/catch/cancel
                    if (distFromCenter < 0.42f) {
                        onCenterTap()
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            // Read frameTick so Canvas invalidates every animation frame cleanly
            @Suppress("UNUSED_VARIABLE")
            val tick = frameTick

            val cx = size.width / 2f
            val cy = size.height / 2f
            val pondR = minOf(size.width, size.height) * 0.44f
            val pondPath = buildOrganicPondPath(cx, cy, pondR)
            val rimPath = buildOrganicPondPath(cx, cy, pondR * 1.055f)

            // 1. Outer ambient pond shadow & mossy stone rim
            drawPath(
                path = rimPath,
                brush = Brush.radialGradient(
                    colors = if (isDark) {
                        listOf(KoiPondRimDark.copy(alpha = 0.9f), KoiPondStoneDark.copy(alpha = 0.55f), Color.Transparent)
                    } else {
                        listOf(KoiPondStoneLight.copy(alpha = 0.85f), KoiPondRimLight.copy(alpha = 0.5f), Color.Transparent)
                    },
                    center = Offset(cx, cy),
                    radius = pondR * 1.15f
                )
            )
            drawPath(
                path = rimPath,
                color = if (isDark) KoiPondStoneDark.copy(alpha = 0.82f) else KoiPondStoneLight.copy(alpha = 0.72f),
                style = Stroke(width = pondR * 0.045f)
            )

            // Natural border river stones resting along the pond edge
            drawBankStones(cx, cy, pondR, isDark)

            // 2. Translucent jade-teal (Dark) / sunlit celadon (Light) water basin
            clipPath(pondPath) {
                drawRect(
                    brush = Brush.radialGradient(
                        colors = if (isDark) {
                            listOf(KoiPondWaterShallowDark, KoiPondWaterMidDark, KoiPondWaterDeepDark)
                        } else {
                            listOf(KoiPondWaterShallowLight, KoiPondWaterMidLight, KoiPondWaterDeepLight)
                        },
                        center = Offset(cx - pondR * 0.14f, cy - pondR * 0.18f),
                        radius = pondR * 1.18f
                    )
                )

                // Submerged river pebbles on the pond bed
                drawSubmergedPebbles(cx, cy, pondR, isDark)

                // Gently drifting underwater sunlight caustics
                drawCaustics(cx, cy, pondR, elapsedSec, isDark)

                // 3. Yin-Yang Orbit Wake-Painted Progress Arcs (when loading/catching)
                val coralMain = if (isDark) KoiCoral else KoiCoralLightMode
                val contrastMain = if (isDark) KoiPearlBody else KoiIndigoBody
                if (isLoading) {
                    val arcR = pondR * 0.50f
                    val arcTopLeft = Offset(cx - arcR, cy - arcR)
                    val arcSize = Size(arcR * 2f, arcR * 2f)
                    val sweepDeg = if (isIndeterminate) 118f else (progress.coerceIn(0.05f, 1f) * 168f)
                    val headDeg1 = (orbitAngle * 180f / PI.toFloat())
                    val headDeg2 = headDeg1 + 180f

                    // Subtle orbital guide track
                    drawCircle(
                        color = if (isDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.08f),
                        radius = arcR,
                        center = Offset(cx, cy),
                        style = Stroke(width = 2.dp.toPx())
                    )

                    // Glowing coral wake arc trailing Koi 1
                    drawArc(
                        color = coralMain.copy(alpha = 0.25f),
                        startAngle = headDeg1 - sweepDeg,
                        sweepAngle = sweepDeg,
                        useCenter = false,
                        topLeft = arcTopLeft,
                        size = arcSize,
                        style = Stroke(width = 11.dp.toPx(), cap = StrokeCap.Round)
                    )
                    drawArc(
                        color = coralMain.copy(alpha = 0.92f),
                        startAngle = headDeg1 - sweepDeg,
                        sweepAngle = sweepDeg,
                        useCenter = false,
                        topLeft = arcTopLeft,
                        size = arcSize,
                        style = Stroke(width = 3.8.dp.toPx(), cap = StrokeCap.Round)
                    )

                    // Glowing pearl/indigo wake arc trailing Koi 2 (opposing Yin-Yang arc)
                    drawArc(
                        color = contrastMain.copy(alpha = 0.22f),
                        startAngle = headDeg2 - sweepDeg,
                        sweepAngle = sweepDeg,
                        useCenter = false,
                        topLeft = arcTopLeft,
                        size = arcSize,
                        style = Stroke(width = 10.dp.toPx(), cap = StrokeCap.Round)
                    )
                    drawArc(
                        color = contrastMain.copy(alpha = 0.88f),
                        startAngle = headDeg2 - sweepDeg,
                        sweepAngle = sweepDeg,
                        useCenter = false,
                        topLeft = arcTopLeft,
                        size = arcSize,
                        style = Stroke(width = 3.5.dp.toPx(), cap = StrokeCap.Round)
                    )
                }

                // 4. Two Equal-Size Contrasting Origami Koi (swimming beneath the lily pads!)
                val koiSize = pondR * 0.215f // Strictly identical size for both Koi!
                drawKoiWake(koiCoral, cx, cy, pondR, coralMain)
                drawKoiWake(koiContrast, cx, cy, pondR, contrastMain)

                drawOrigamiKoi(
                    cx = cx + koiCoral.nx * pondR,
                    cy = cy + koiCoral.ny * pondR,
                    angleRad = koiCoral.angle,
                    phase = koiCoral.phase,
                    sizePx = koiSize,
                    bodyColor = coralMain,
                    dorsalColor = KoiCoralGlow,
                    finColor = KoiCoralDeep,
                    crownDotColor = null,
                    isDark = isDark
                )

                drawOrigamiKoi(
                    cx = cx + koiContrast.nx * pondR,
                    cy = cy + koiContrast.ny * pondR,
                    angleRad = koiContrast.angle,
                    phase = koiContrast.phase,
                    sizePx = koiSize,
                    bodyColor = if (isDark) KoiPearlBody else KoiIndigoBody,
                    dorsalColor = if (isDark) Color.White else KoiIndigoFin,
                    finColor = if (isDark) KoiPearlFin else Color(0xFF1A2C40),
                    crownDotColor = KoiTanchoCrown, // Signature crimson Tancho crown jewel!
                    isDark = isDark
                )

                // 5. Interactive surface water ripples
                ripples.forEach { ripple ->
                    val rx = cx + ripple.nx * pondR
                    val ry = cy + ripple.ny * pondR
                    drawCircle(
                        color = (if (isDark) Color(0xFFA7F3D0) else Color.White).copy(alpha = ripple.alpha * 0.55f),
                        radius = ripple.radiusFraction * pondR,
                        center = Offset(rx, ry),
                        style = Stroke(width = 1.6.dp.toPx())
                    )
                }

                // 6. Subtle curved surface water sheen highlight
                drawArc(
                    color = Color.White.copy(alpha = if (isDark) 0.08f else 0.24f),
                    startAngle = 205f,
                    sweepAngle = 62f,
                    useCenter = false,
                    topLeft = Offset(cx - pondR * 0.84f, cy - pondR * 0.84f),
                    size = Size(pondR * 1.68f, pondR * 1.68f),
                    style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round)
                )

                // 7. Two gently bobbing Japanese lily pads floating ABOVE the Koi!
                val bob1 = sin(elapsedSec * 1.15f) * pondR * 0.014f
                val bob2 = cos(elapsedSec * 0.95f + 1.2f) * pondR * 0.012f
                drawLilyPad(
                    cx = cx - pondR * 0.62f + bob1,
                    cy = cy - pondR * 0.44f - bob1 * 0.6f,
                    radius = pondR * 0.24f,
                    notchAngleDeg = 35f + sin(elapsedSec * 0.6f) * 4f,
                    hasLotusBud = true,
                    isDark = isDark
                )
                drawLilyPad(
                    cx = cx + pondR * 0.66f + bob2,
                    cy = cy + pondR * 0.48f + bob2 * 0.5f,
                    radius = pondR * 0.19f,
                    notchAngleDeg = 215f + cos(elapsedSec * 0.55f) * 4f,
                    hasLotusBud = false,
                    isDark = isDark
                )
            }

            // Crisp translucent inner water rim edge
            drawPath(
                path = pondPath,
                color = if (isDark) Color(0xFF4FD1C5).copy(alpha = 0.16f) else Color.White.copy(alpha = 0.42f),
                style = Stroke(width = 1.2.dp.toPx())
            )
        }

        // Transparent floating center trigger badge (never covers the swimming Koi!)
        Surface(
            shape = CircleShape,
            color = if (isDark) Color(0xFF0A171A).copy(alpha = 0.54f) else Color(0xFFF6F1EA).copy(alpha = 0.68f),
            modifier = Modifier.size(92.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = centerPrimaryLabel,
                        fontFamily = StowMonoFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = if (centerPrimaryLabel.length > 4) 15.sp else 18.sp,
                        letterSpacing = 1.2.sp,
                        color = if (isCompleteFlash) {
                            if (isDark) Color(0xFF34D399) else Color(0xFF15803D)
                        } else if (isDark) {
                            KoiInkDark
                        } else {
                            KoiInkLight
                        }
                    )
                    if (centerSubLabel.isNotBlank()) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = centerSubLabel,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, letterSpacing = 0.9.sp),
                            color = if (isDark) KoiInkDark.copy(alpha = 0.72f) else KoiInkLight.copy(alpha = 0.72f)
                        )
                    }
                }
            }
        }
    }
}

private fun updateKoiOrbit(koi: PondKoiState, targetOrbitAngle: Float, orbitR: Float, dt: Float) {
    val tx = cos(targetOrbitAngle) * orbitR
    val ty = sin(targetOrbitAngle) * orbitR
    val lerpFactor = (dt * 6.5f).coerceAtMost(1f)
    val prevX = koi.nx
    val prevY = koi.ny
    koi.nx += (tx - koi.nx) * lerpFactor
    koi.ny += (ty - koi.ny) * lerpFactor
    val dx = koi.nx - prevX
    val dy = koi.ny - prevY
    if (hypot(dx, dy) > 0.0005f) {
        koi.angle = lerpAngle(koi.angle, atan2(dy, dx), (dt * 12f).coerceAtMost(1f))
    } else {
        koi.angle = targetOrbitAngle + (PI.toFloat() / 2f)
    }
    koi.phase += dt * 11.5f
    pushWake(koi)
}

private fun updateKoiFreeSwim(koi: PondKoiState, dt: Float, elapsed: Float, seed: Float) {
    val dx = koi.targetNx - koi.nx
    val dy = koi.targetNy - koi.ny
    val dist = hypot(dx, dy)
    if (dist < 0.14f) {
        // Pick next graceful curved waypoint inside the pond basin
        val a = elapsed * 0.7f + seed * 2.3f
        val r = 0.28f + 0.34f * ((sin(a * 1.7f) + 1f) * 0.5f)
        koi.targetNx = cos(a) * r
        koi.targetNy = sin(a * 1.15f) * r
    }
    val desiredAngle = atan2(dy, dx)
    koi.angle = lerpAngle(koi.angle, desiredAngle, (dt * 2.4f).coerceAtMost(1f))
    val step = koi.speed * dt
    koi.nx = (koi.nx + cos(koi.angle) * step).coerceIn(-0.74f, 0.74f)
    koi.ny = (koi.ny + sin(koi.angle) * step).coerceIn(-0.74f, 0.74f)
    // Keep smoothly inside circular pond radius
    val rad = hypot(koi.nx, koi.ny)
    if (rad > 0.72f) {
        koi.nx = (koi.nx / rad) * 0.72f
        koi.ny = (koi.ny / rad) * 0.72f
    }
    koi.phase += dt * 7.2f
    pushWake(koi)
}

private fun pushWake(koi: PondKoiState) {
    koi.wake.addFirst(koi.nx to koi.ny)
    while (koi.wake.size > 16) {
        koi.wake.removeLast()
    }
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
        val theta = (i.toFloat() / steps) * (2f * PI.toFloat())
        // Gentle organic natural water basin wobble
        val wobble = 1f + 0.038f * sin(theta * 3f + 0.4f) + 0.024f * cos(theta * 2f - 0.8f)
        val r = radius * wobble
        val x = cx + cos(theta) * r
        val y = cy + sin(theta) * r
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    return path
}

private fun DrawScope.drawBankStones(cx: Float, cy: Float, pondR: Float, isDark: Boolean) {
    val stoneAngles = listOf(0.35f, 1.15f, 2.25f, 3.05f, 4.18f, 5.15f, 5.88f)
    val stoneColor = if (isDark) Color(0xFF2B2724) else Color(0xFFCBBBA9)
    val stoneHighlight = if (isDark) Color(0xFF3E3833) else Color(0xFFE1D5C7)
    stoneAngles.forEachIndexed { idx, a ->
        val dist = pondR * (1.035f + (idx % 2) * 0.015f)
        val sx = cx + cos(a) * dist
        val sy = cy + sin(a) * dist
        val rx = pondR * (0.062f + (idx % 3) * 0.014f)
        val ry = rx * 0.66f
        rotate(degrees = a * 180f / PI.toFloat() + 90f, pivot = Offset(sx, sy)) {
            drawOval(
                color = stoneColor,
                topLeft = Offset(sx - rx, sy - ry),
                size = Size(rx * 2f, ry * 2f)
            )
            drawOval(
                color = stoneHighlight.copy(alpha = 0.55f),
                topLeft = Offset(sx - rx * 0.65f, sy - ry * 0.65f),
                size = Size(rx * 1.1f, ry * 0.8f)
            )
        }
    }
}

private fun DrawScope.drawSubmergedPebbles(cx: Float, cy: Float, pondR: Float, isDark: Boolean) {
    val pebbles = listOf(
        Triple(-0.36f, 0.42f, 0.085f),
        Triple(-0.22f, 0.52f, 0.058f),
        Triple(0.38f, -0.35f, 0.075f),
        Triple(0.18f, -0.52f, 0.052f),
        Triple(0.45f, 0.14f, 0.068f),
        Triple(-0.48f, -0.08f, 0.062f)
    )
    val color = if (isDark) Color(0xFF071215).copy(alpha = 0.55f) else Color(0xFF6B8F86).copy(alpha = 0.30f)
    pebbles.forEachIndexed { idx, (nx, ny, rFrac) ->
        val px = cx + nx * pondR
        val py = cy + ny * pondR
        val r = pondR * rFrac
        rotate(degrees = idx * 34f, pivot = Offset(px, py)) {
            drawOval(
                color = color,
                topLeft = Offset(px - r, py - r * 0.72f),
                size = Size(r * 2f, r * 1.44f)
            )
        }
    }
}

private fun DrawScope.drawCaustics(cx: Float, cy: Float, pondR: Float, elapsed: Float, isDark: Boolean) {
    val causticColor = if (isDark) Color(0xFF5EEAD4).copy(alpha = 0.065f) else Color.White.copy(alpha = 0.18f)
    for (i in 0..2) {
        val driftX = sin(elapsed * 0.45f + i * 2.1f) * pondR * 0.18f
        val driftY = cos(elapsed * 0.38f + i * 1.7f) * pondR * 0.16f
        val rx = pondR * (0.34f + i * 0.08f)
        val ry = rx * 0.52f
        rotate(degrees = elapsed * 6f + i * 52f, pivot = Offset(cx + driftX, cy + driftY)) {
            drawOval(
                color = causticColor,
                topLeft = Offset(cx + driftX - rx, cy + driftY - ry),
                size = Size(rx * 2f, ry * 2f),
                style = Stroke(width = 1.8.dp.toPx())
            )
        }
    }
}

private fun DrawScope.drawKoiWake(koi: PondKoiState, cx: Float, cy: Float, pondR: Float, tint: Color) {
    val pts = koi.wake
    if (pts.size < 3) return
    pts.forEachIndexed { idx, (nx, ny) ->
        val fade = (1f - idx.toFloat() / pts.size) * 0.24f
        drawCircle(
            color = tint.copy(alpha = fade),
            radius = (1f - idx.toFloat() / pts.size) * pondR * 0.032f,
            center = Offset(cx + nx * pondR, cy + ny * pondR)
        )
    }
}

private fun DrawScope.drawOrigamiKoi(
    cx: Float,
    cy: Float,
    angleRad: Float,
    phase: Float,
    sizePx: Float,
    bodyColor: Color,
    dorsalColor: Color,
    finColor: Color,
    crownDotColor: Color?,
    isDark: Boolean
) {
    val deg = angleRad * 180f / PI.toFloat()
    val tailWag = sin(phase) * sizePx * 0.22f
    val finFlutter = sin(phase + 1.1f) * sizePx * 0.08f

    // Underwater drop shadow (gives genuine water depth!)
    rotate(degrees = deg, pivot = Offset(cx + sizePx * 0.12f, cy + sizePx * 0.24f)) {
        val shadow = Path().apply {
            moveTo(cx + sizePx * 0.85f, cy + sizePx * 0.24f)
            lineTo(cx + sizePx * 0.12f, cy + sizePx * 0.24f - sizePx * 0.30f)
            lineTo(cx - sizePx * 0.88f, cy + sizePx * 0.24f + tailWag)
            lineTo(cx + sizePx * 0.12f, cy + sizePx * 0.24f + sizePx * 0.30f)
            close()
        }
        drawPath(
            path = shadow,
            color = if (isDark) Color.Black.copy(alpha = 0.34f) else Color(0xFF1F423B).copy(alpha = 0.20f)
        )
    }

    rotate(degrees = deg, pivot = Offset(cx, cy)) {
        // Left & Right Origami Pectoral Fins
        val leftFin = Path().apply {
            moveTo(cx + sizePx * 0.28f, cy - sizePx * 0.16f)
            lineTo(cx - sizePx * 0.06f, cy - sizePx * 0.56f - finFlutter)
            lineTo(cx - sizePx * 0.22f, cy - sizePx * 0.12f)
            close()
        }
        val rightFin = Path().apply {
            moveTo(cx + sizePx * 0.28f, cy + sizePx * 0.16f)
            lineTo(cx - sizePx * 0.06f, cy + sizePx * 0.56f + finFlutter)
            lineTo(cx - sizePx * 0.22f, cy + sizePx * 0.12f)
            close()
        }
        drawPath(leftFin, color = finColor.copy(alpha = 0.88f))
        drawPath(rightFin, color = finColor.copy(alpha = 0.88f))

        // Forked Origami Tail Fin (animated wag)
        val tail = Path().apply {
            moveTo(cx - sizePx * 0.52f, cy + tailWag * 0.35f)
            lineTo(cx - sizePx * 1.12f, cy - sizePx * 0.36f + tailWag)
            lineTo(cx - sizePx * 0.86f, cy + tailWag * 0.72f)
            lineTo(cx - sizePx * 1.12f, cy + sizePx * 0.36f + tailWag)
            close()
        }
        drawPath(tail, color = finColor)

        // Faceted Diamond Koi Body (Top & Bottom facets for origami light play)
        val upperBody = Path().apply {
            moveTo(cx + sizePx * 0.82f, cy) // Nose
            lineTo(cx + sizePx * 0.22f, cy - sizePx * 0.30f) // Upper shoulder
            lineTo(cx - sizePx * 0.58f, cy + tailWag * 0.35f) // Tail joint
            lineTo(cx + sizePx * 0.16f, cy) // Center spine ridge
            close()
        }
        val lowerBody = Path().apply {
            moveTo(cx + sizePx * 0.82f, cy)
            lineTo(cx + sizePx * 0.16f, cy)
            lineTo(cx - sizePx * 0.58f, cy + tailWag * 0.35f)
            lineTo(cx + sizePx * 0.22f, cy + sizePx * 0.30f)
            close()
        }
        drawPath(upperBody, color = dorsalColor)
        drawPath(lowerBody, color = bodyColor)

        // Crisp center dorsal ridge
        drawLine(
            color = Color.White.copy(alpha = 0.28f),
            start = Offset(cx + sizePx * 0.76f, cy),
            end = Offset(cx - sizePx * 0.45f, cy + tailWag * 0.3f),
            strokeWidth = 1.2.dp.toPx(),
            cap = StrokeCap.Round
        )

        // Optional Tancho crimson crown jewel on forehead
        if (crownDotColor != null) {
            drawCircle(
                color = crownDotColor,
                radius = sizePx * 0.135f,
                center = Offset(cx + sizePx * 0.40f, cy)
            )
        }
    }
}

private fun DrawScope.drawLilyPad(
    cx: Float,
    cy: Float,
    radius: Float,
    notchAngleDeg: Float,
    hasLotusBud: Boolean,
    isDark: Boolean
) {
    // Soft underwater shadow beneath floating leaf
    drawCircle(
        color = Color.Black.copy(alpha = if (isDark) 0.26f else 0.14f),
        radius = radius * 0.96f,
        center = Offset(cx + radius * 0.08f, cy + radius * 0.14f)
    )

    val padColor = if (isDark) KoiLilyPadDark else KoiLilyPadLight
    val veinColor = if (isDark) KoiLilyVeinDark else KoiLilyVeinLight

    // Notched Japanese lily pad (328° sweep leaving natural V-notch)
    drawArc(
        color = padColor,
        startAngle = notchAngleDeg + 16f,
        sweepAngle = 328f,
        useCenter = true,
        topLeft = Offset(cx - radius, cy - radius),
        size = Size(radius * 2f, radius * 2f)
    )

    // Subtle botanical veins
    for (v in 0..4) {
        val va = ((notchAngleDeg + 55f + v * 62f) * PI.toFloat() / 180f)
        drawLine(
            color = veinColor.copy(alpha = 0.55f),
            start = Offset(cx, cy),
            end = Offset(cx + cos(va) * radius * 0.78f, cy + sin(va) * radius * 0.78f),
            strokeWidth = 1.dp.toPx(),
            cap = StrokeCap.Round
        )
    }

    // Small glowing coral lotus bud on the primary lily pad
    if (hasLotusBud) {
        val bx = cx - radius * 0.18f
        val by = cy - radius * 0.12f
        val br = radius * 0.24f
        for (p in 0..5) {
            val pa = (p * 60f) * PI.toFloat() / 180f
            drawCircle(
                color = KoiCoralGlow.copy(alpha = 0.85f),
                radius = br * 0.55f,
                center = Offset(bx + cos(pa) * br * 0.42f, by + sin(pa) * br * 0.42f)
            )
        }
        drawCircle(
            color = Color(0xFFFFD8C8),
            radius = br * 0.42f,
            center = Offset(bx, by)
        )
    }
}
