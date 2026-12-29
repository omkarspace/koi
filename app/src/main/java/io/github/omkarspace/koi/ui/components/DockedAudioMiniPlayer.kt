package io.github.omkarspace.koi.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.omkarspace.koi.core.util.FormatUtils
import io.github.omkarspace.koi.core.util.StowHaptics
import io.github.omkarspace.koi.data.player.AudioMiniPlayerState
import io.github.omkarspace.koi.ui.theme.LocalKoiDarkTheme
import io.github.omkarspace.koi.ui.theme.StowMonoFamily

/**
 * 1:1 Koi Spatial Floating Spinning-Disc Audio Tape Puck:
 * - Pure rounded-full capsule with conic-gradient spinning vinyl micro-disc
 * - 12-bar animated progress waveform (played bars glow coral, unplayed stay muted)
 * - Tap the puck body to expand quick podcast controls (-15s, +15s, sleep timer, speed, close)
 */
@Composable
fun DockedAudioMiniPlayer(
    state: AudioMiniPlayerState,
    onTogglePlayPause: () -> Unit,
    onCycleSpeed: () -> Unit,
    onSeekBack15s: () -> Unit = {},
    onSeekForward15s: () -> Unit = {},
    onCycleSleepTimer: () -> Unit = {},
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val item = state.activeItem ?: return
    val view = LocalView.current
    val isDark = LocalKoiDarkTheme.current
    val accent = MaterialTheme.colorScheme.primary
    val onAccent = MaterialTheme.colorScheme.onPrimary
    val bg = MaterialTheme.colorScheme.background
    val surf2 = MaterialTheme.colorScheme.surfaceVariant
    val rim = if (isDark) Color.White.copy(alpha = 0.09f) else Color.Black.copy(alpha = 0.08f)
    val ink = MaterialTheme.colorScheme.onSurface
    val muted = MaterialTheme.colorScheme.onSurfaceVariant

    var controlsExpanded by remember { mutableStateOf(false) }

    val progress = if (state.durationMs > 0L) {
        (state.positionMs.toFloat() / state.durationMs.toFloat()).coerceIn(0f, 1f)
    } else 0f

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        // Optional expanded podcast tray (toggles cleanly on tap so the puck stays razor-minimal!)
        AnimatedVisibility(
            visible = controlsExpanded,
            enter = fadeIn(KoiMotion.FluidFloatSpring) + expandVertically(KoiMotion.SpatialIntSizeSpring),
            exit = fadeOut(KoiMotion.FluidFloatSpring) + shrinkVertically(KoiMotion.SpatialIntSizeSpring)
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                border = KoiMotion.glassBorder(isDark),
                shadowElevation = 10.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${FormatUtils.formatTimeMs(state.positionMs)} / ${FormatUtils.formatTimeMs(state.durationMs)}",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = StowMonoFamily,
                            fontSize = 10.sp,
                            fontFeatureSettings = "tnum"
                        ),
                        color = muted
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        PuckMiniBtn("-15s", surf2, rim, ink) {
                            StowHaptics.tick(view); onSeekBack15s()
                        }
                        PuckMiniBtn("+15s", surf2, rim, ink) {
                            StowHaptics.tick(view); onSeekForward15s()
                        }
                        PuckMiniBtn(
                            label = if (state.sleepTimerRemainingSec > 0) "☾${(state.sleepTimerRemainingSec + 59) / 60}m" else "☾",
                            bg = if (state.sleepTimerRemainingSec > 0) accent.copy(alpha = 0.18f) else surf2,
                            rim = if (state.sleepTimerRemainingSec > 0) accent else rim,
                            fg = if (state.sleepTimerRemainingSec > 0) accent else ink
                        ) {
                            StowHaptics.tick(view); onCycleSleepTimer()
                        }
                        val speedText = when (state.playbackSpeed) {
                            0.75f -> "0.75x"; 1.25f -> "1.25x"; 1.5f -> "1.5x"; 1.75f -> "1.75x"; 2f -> "2x"; else -> "1x"
                        }
                        PuckMiniBtn(speedText, surf2, rim, ink) {
                            StowHaptics.tick(view); onCycleSpeed()
                        }
                        IconButton(
                            onClick = { StowHaptics.tick(view); onDismiss() },
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "Close audio", tint = muted, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }

        // Main Floating Rounded-Full Tape Puck (Exact koi_spatial_ux.html geometry!)
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .clip(CircleShape)
                .koiPressable(pressedScale = 0.985f, pressedAlpha = 0.94f) {
                    StowHaptics.tick(view)
                    controlsExpanded = !controlsExpanded
                },
            shape = CircleShape,
            color = surf2.copy(alpha = 0.94f),
            border = KoiMotion.glassBorder(isDark),
            shadowElevation = 14.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ConicSpinningDisc(isPlaying = state.isPlaying, accent = accent, holeColor = bg)

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.title.ifBlank { item.fileName.substringBeforeLast('.') },
                        style = MaterialTheme.typography.titleMedium.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold),
                        color = ink,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    if (!state.errorMessage.isNullOrBlank()) {
                        Text(
                            text = state.errorMessage,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = MaterialTheme.colorScheme.error,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    } else {
                        TwelveBarTapeWaveform(
                            isPlaying = state.isPlaying,
                            progress = progress,
                            accent = accent,
                            muted = muted
                        )
                    }
                }

                Surface(
                    shape = CircleShape,
                    color = accent,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .koiPressable {
                            StowHaptics.tick(view)
                            onTogglePlayPause()
                        }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (state.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = "Play or Pause",
                            tint = onAccent,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PuckMiniBtn(label: String, bg: Color, rim: Color, fg: Color, onClick: () -> Unit) {
    Surface(
        modifier = Modifier
            .defaultMinSize(minHeight = 32.dp)
            .clip(CircleShape)
            .koiPressable(onClick = onClick),
        shape = CircleShape,
        color = bg,
        border = BorderStroke(1.dp, rim)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp)
        ) {
            Text(
                text = label,
                fontFamily = StowMonoFamily,
                fontSize = 10.sp,
                color = fg
            )
        }
    }
}

@Composable
private fun ConicSpinningDisc(isPlaying: Boolean, accent: Color, holeColor: Color) {
    var deg by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(isPlaying) {
        if (!isPlaying) return@LaunchedEffect
        var lastNanos = 0L
        while (true) {
            withFrameNanos { nowNanos ->
                if (lastNanos != 0L) {
                    val dtSec = ((nowNanos - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.1f)
                    deg = (deg + dtSec * 40f) % 360f
                }
                lastNanos = nowNanos
            }
        }
    }

    Canvas(modifier = Modifier.size(38.dp)) {
        val c = Offset(size.width / 2f, size.height / 2f)
        val r = size.minDimension / 2f
        rotate(degrees = deg, pivot = c) {
            drawCircle(
                brush = Brush.sweepGradient(
                    colors = listOf(accent, Color(0xFF24201E), accent, Color(0xFF24201E), accent),
                    center = c
                ),
                radius = r,
                center = c
            )
        }
        drawCircle(color = holeColor, radius = r * 0.34f, center = c)
    }
}

private val WAVEFORM_BASE_HEIGHTS = floatArrayOf(0.4f, 0.9f, 0.6f, 1.0f, 0.5f, 0.85f, 0.45f, 0.75f, 0.6f, 0.95f, 0.5f, 0.7f)

@Composable
private fun TwelveBarTapeWaveform(
    isPlaying: Boolean,
    progress: Float,
    accent: Color,
    muted: Color
) {
    val pulseState = if (isPlaying) {
        val tr = rememberInfiniteTransition(label = "wave12")
        tr.animateFloat(
            initialValue = 0f,
            targetValue = 6.283f,
            animationSpec = infiniteRepeatable(tween(1100, easing = LinearEasing), RepeatMode.Restart),
            label = "ph"
        )
    } else {
        null
    }

    val barCount = WAVEFORM_BASE_HEIGHTS.size
    val barWidthDp = 3.dp
    val gapDp = 3.dp
    val totalWidth = (barWidthDp * barCount) + (gapDp * (barCount - 1))
    val litCount = (progress * barCount).toInt().coerceIn(1, barCount)

    Canvas(
        modifier = Modifier
            .width(totalWidth)
            .height(13.dp)
    ) {
        val pulse = pulseState?.value ?: 0f
        val barW = barWidthDp.toPx()
        val gap = gapDp.toPx()
        val maxH = size.height
        val radius = CornerRadius(barW / 2f, barW / 2f)
        val unplayedColor = muted.copy(alpha = 0.35f)

        for (idx in 0 until barCount) {
            val base = WAVEFORM_BASE_HEIGHTS[idx]
            val mod = if (isPlaying) (0.55f + 0.45f * kotlin.math.sin(pulse + idx * 0.7f)) else 1f
            val h = (maxH * base * mod).coerceIn(3.dp.toPx(), maxH)
            val top = (maxH - h) / 2f
            drawRoundRect(
                color = if (idx < litCount) accent else unplayedColor,
                topLeft = Offset(idx * (barW + gap), top),
                size = Size(barW, h),
                cornerRadius = radius
            )
        }
    }
}
