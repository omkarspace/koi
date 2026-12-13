package io.github.omkarspace.koi.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.omkarspace.koi.core.util.FormatUtils
import io.github.omkarspace.koi.core.util.StowHaptics
import io.github.omkarspace.koi.data.player.AudioMiniPlayerState
import io.github.omkarspace.koi.ui.theme.KoiCoral
import io.github.omkarspace.koi.ui.theme.KoiCoralGlow
import io.github.omkarspace.koi.ui.theme.KoiObsidianBg

/**
 * Floating Spinning-Disc Audio Tape Puck docked above the Koi floating nav bar:
 * - Slowly rotating conic-gradient vinyl micro-disc while playing
 * - Animated multi-bar waveform + podcast resume timestamp + -15s / +15s / speed / sleep timer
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
    val accent = MaterialTheme.colorScheme.primary
    val onAccent = MaterialTheme.colorScheme.onPrimary
    val surface = MaterialTheme.colorScheme.surface
    val pillBg = MaterialTheme.colorScheme.surfaceVariant
    val border = MaterialTheme.colorScheme.outline
    val onSurface = MaterialTheme.colorScheme.onSurface
    val muted = MaterialTheme.colorScheme.onSurfaceVariant

    val progress = if (state.durationMs > 0L) {
        (state.positionMs.toFloat() / state.durationMs.toFloat()).coerceIn(0f, 1f)
    } else 0f

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(26.dp),
        color = surface,
        border = BorderStroke(1.dp, border),
        shadowElevation = 12.dp
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SpinningAudioDisc(isPlaying = state.isPlaying, accent = accent)
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        AnimatedTapeWaveform(isPlaying = state.isPlaying, accent = accent)
                        Text(
                            text = item.title.ifBlank { item.fileName.substringBeforeLast('.') },
                            style = MaterialTheme.typography.titleMedium,
                            color = onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    val timeLabel = "${FormatUtils.formatTimeMs(state.positionMs)} / ${FormatUtils.formatTimeMs(state.durationMs)}"
                    val sleepLabel = if (state.sleepTimerRemainingSec > 0) {
                        " · ☾ ${(state.sleepTimerRemainingSec + 59) / 60}m"
                    } else ""
                    Text(
                        text = "$timeLabel$sleepLabel",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (state.sleepTimerRemainingSec > 0) accent else muted,
                        maxLines = 1
                    )
                }

                // Compact -15s / +15s / Sleep / Speed capsules
                TapeChip(label = "-15", bg = pillBg, border = border, fg = muted) {
                    StowHaptics.tick(view)
                    onSeekBack15s()
                }
                Spacer(modifier = Modifier.width(4.dp))
                TapeChip(label = "+15", bg = pillBg, border = border, fg = muted) {
                    StowHaptics.tick(view)
                    onSeekForward15s()
                }
                Spacer(modifier = Modifier.width(4.dp))
                TapeChip(
                    label = if (state.sleepTimerRemainingSec > 0) "☾${(state.sleepTimerRemainingSec + 59) / 60}m" else "☾",
                    bg = if (state.sleepTimerRemainingSec > 0) accent.copy(alpha = 0.18f) else pillBg,
                    border = if (state.sleepTimerRemainingSec > 0) accent else border,
                    fg = if (state.sleepTimerRemainingSec > 0) accent else muted
                ) {
                    StowHaptics.tick(view)
                    onCycleSleepTimer()
                }
                Spacer(modifier = Modifier.width(4.dp))
                val speedText = when (state.playbackSpeed) {
                    0.75f -> "0.75x"
                    1.25f -> "1.25x"
                    1.5f -> "1.5x"
                    1.75f -> "1.75x"
                    2f -> "2x"
                    else -> "1x"
                }
                TapeChip(label = speedText, bg = pillBg, border = border, fg = onSurface) {
                    StowHaptics.tick(view)
                    onCycleSpeed()
                }
                Spacer(modifier = Modifier.width(6.dp))

                Surface(
                    shape = CircleShape,
                    color = accent,
                    modifier = Modifier.size(34.dp)
                ) {
                    IconButton(
                        onClick = {
                            StowHaptics.tick(view)
                            onTogglePlayPause()
                        },
                        modifier = Modifier.size(34.dp)
                    ) {
                        Icon(
                            imageVector = if (state.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = "Play or Pause",
                            tint = onAccent,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                IconButton(
                    onClick = {
                        StowHaptics.tick(view)
                        onDismiss()
                    },
                    modifier = Modifier.size(28.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Close audio player",
                        tint = muted,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            // Glowing coral water-line playback scrubber along bottom edge
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .background(border.copy(alpha = 0.55f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progress)
                        .height(3.dp)
                        .background(
                            Brush.horizontalGradient(listOf(accent, KoiCoralGlow))
                        )
                )
            }
        }
    }
}

@Composable
private fun TapeChip(
    label: String,
    bg: Color,
    border: Color,
    fg: Color,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .clip(CircleShape)
            .clickable(onClick = onClick),
        shape = CircleShape,
        color = bg,
        border = BorderStroke(1.dp, border)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = fg,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun SpinningAudioDisc(isPlaying: Boolean, accent: Color) {
    val angle = if (isPlaying) {
        val transition = rememberInfiniteTransition(label = "tape_disc_spin")
        val deg by transition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(tween(4200, easing = LinearEasing), RepeatMode.Restart),
            label = "disc_deg"
        )
        deg
    } else 0f

    Canvas(modifier = Modifier.size(36.dp)) {
        val c = Offset(size.width / 2f, size.height / 2f)
        val r = size.minDimension / 2f
        rotate(degrees = angle, pivot = c) {
            drawCircle(
                brush = Brush.sweepGradient(
                    colors = listOf(Color(0xFF1F1C1A), Color(0xFF3A332E), Color(0xFF181513), accent.copy(alpha = 0.45f), Color(0xFF1F1C1A)),
                    center = c
                ),
                radius = r,
                center = c
            )
            // Micro grooves
            drawCircle(
                color = Color.White.copy(alpha = 0.14f),
                radius = r * 0.72f,
                center = c,
                style = Stroke(width = 0.8.dp.toPx())
            )
            drawCircle(
                color = KoiCoral,
                radius = r * 0.34f,
                center = c
            )
            drawCircle(
                color = KoiObsidianBg,
                radius = r * 0.13f,
                center = c
            )
        }
    }
}

@Composable
private fun AnimatedTapeWaveform(isPlaying: Boolean, accent: Color) {
    val levels = if (isPlaying) {
        val transition = rememberInfiniteTransition(label = "tape_wave")
        val b1 by transition.animateFloat(0.25f, 1f, infiniteRepeatable(tween(380, easing = LinearEasing), RepeatMode.Reverse), label = "w1")
        val b2 by transition.animateFloat(0.95f, 0.3f, infiniteRepeatable(tween(490, easing = LinearEasing), RepeatMode.Reverse), label = "w2")
        val b3 by transition.animateFloat(0.4f, 0.9f, infiniteRepeatable(tween(340, easing = LinearEasing), RepeatMode.Reverse), label = "w3")
        val b4 by transition.animateFloat(0.8f, 0.25f, infiniteRepeatable(tween(440, easing = LinearEasing), RepeatMode.Reverse), label = "w4")
        listOf(b1, b2, b3, b4)
    } else {
        listOf(0.28f, 0.42f, 0.28f, 0.35f)
    }
    Row(
        modifier = Modifier.height(14.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        levels.forEach { level ->
            Box(
                modifier = Modifier
                    .width(2.2.dp)
                    .height((14f * level).dp)
                    .clip(CircleShape)
                    .background(accent)
            )
        }
    }
}
