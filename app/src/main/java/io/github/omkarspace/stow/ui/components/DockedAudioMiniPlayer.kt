package io.github.omkarspace.stow.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.omkarspace.stow.core.util.FormatUtils
import io.github.omkarspace.stow.core.util.StowHaptics
import io.github.omkarspace.stow.data.player.AudioMiniPlayerState
import io.github.omkarspace.stow.ui.theme.StowCharcoal
import io.github.omkarspace.stow.ui.theme.StowGraphite
import io.github.omkarspace.stow.ui.theme.StowGunmetal
import io.github.omkarspace.stow.ui.theme.StowInkMutedOnDark
import io.github.omkarspace.stow.ui.theme.StowInkOnDark
import io.github.omkarspace.stow.ui.theme.StowOnVermilion
import io.github.omkarspace.stow.ui.theme.StowVermilion

/**
 * Floating Tactile Hardware audio mini-player docked above the bottom nav bar.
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
    val progress = if (state.durationMs > 0L) {
        (state.positionMs.toFloat() / state.durationMs.toFloat()).coerceIn(0f, 1f)
    } else 0f

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = StowCharcoal,
        border = BorderStroke(1.dp, StowGunmetal),
        shadowElevation = 10.dp
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AnimatedEqBars(isPlaying = state.isPlaying)
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.title.ifBlank { item.fileName.substringBeforeLast('.') },
                        style = MaterialTheme.typography.titleMedium,
                        color = StowInkOnDark,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val timeLabel = "${FormatUtils.formatTimeMs(state.positionMs)} / ${FormatUtils.formatTimeMs(state.durationMs)}"
                    val sleepLabel = if (state.sleepTimerRemainingSec > 0) {
                        " · ☾ ${(state.sleepTimerRemainingSec + 59) / 60}m"
                    } else ""
                    Text(
                        text = "$timeLabel$sleepLabel",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (state.sleepTimerRemainingSec > 0) StowVermilion else StowInkMutedOnDark,
                        maxLines = 1
                    )
                }
                Surface(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable {
                            StowHaptics.tick(view)
                            onSeekBack15s()
                        },
                    shape = RoundedCornerShape(8.dp),
                    color = StowGraphite,
                    border = BorderStroke(1.dp, StowGunmetal)
                ) {
                    Text(
                        text = "-15s",
                        style = MaterialTheme.typography.labelSmall,
                        color = StowInkMutedOnDark,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 5.dp)
                    )
                }
                Spacer(modifier = Modifier.width(4.dp))
                Surface(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable {
                            StowHaptics.tick(view)
                            onSeekForward15s()
                        },
                    shape = RoundedCornerShape(8.dp),
                    color = StowGraphite,
                    border = BorderStroke(1.dp, StowGunmetal)
                ) {
                    Text(
                        text = "+15s",
                        style = MaterialTheme.typography.labelSmall,
                        color = StowInkMutedOnDark,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 5.dp)
                    )
                }
                Spacer(modifier = Modifier.width(4.dp))
                Surface(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable {
                            StowHaptics.tick(view)
                            onCycleSleepTimer()
                        },
                    shape = RoundedCornerShape(8.dp),
                    color = if (state.sleepTimerRemainingSec > 0) StowVermilion.copy(alpha = 0.2f) else StowGraphite,
                    border = BorderStroke(1.dp, if (state.sleepTimerRemainingSec > 0) StowVermilion else StowGunmetal)
                ) {
                    Text(
                        text = if (state.sleepTimerRemainingSec > 0) "☾${(state.sleepTimerRemainingSec + 59) / 60}m" else "☾",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (state.sleepTimerRemainingSec > 0) StowVermilion else StowInkMutedOnDark,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 5.dp)
                    )
                }
                Spacer(modifier = Modifier.width(4.dp))
                Surface(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable {
                            StowHaptics.tick(view)
                            onCycleSpeed()
                        },
                    shape = RoundedCornerShape(8.dp),
                    color = StowGraphite,
                    border = BorderStroke(1.dp, StowGunmetal)
                ) {
                    val speedText = when (state.playbackSpeed) {
                        0.75f -> "0.75x"
                        1.25f -> "1.25x"
                        1.5f -> "1.5x"
                        1.75f -> "1.75x"
                        2f -> "2x"
                        else -> "1x"
                    }
                    Text(
                        text = speedText,
                        style = MaterialTheme.typography.labelSmall,
                        color = StowInkOnDark,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 5.dp)
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
                Surface(
                    shape = CircleShape,
                    color = StowVermilion,
                    modifier = Modifier.size(32.dp)
                ) {
                    IconButton(
                        onClick = {
                            StowHaptics.tick(view)
                            onTogglePlayPause()
                        },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = if (state.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = "Play or Pause",
                            tint = StowOnVermilion,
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
                        tint = StowInkMutedOnDark,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
            // Thin Vermilion playback scrubber rail along the bottom edge
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.5.dp)
                    .background(StowGunmetal)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progress)
                        .height(2.5.dp)
                        .background(StowVermilion)
                )
            }
        }
    }
}

@Composable
private fun AnimatedEqBars(isPlaying: Boolean) {
    val levels = if (isPlaying) {
        val transition = rememberInfiniteTransition(label = "eq_bars")
        val bar1 by transition.animateFloat(
            initialValue = 0.25f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(420, easing = LinearEasing), RepeatMode.Reverse),
            label = "eq1"
        )
        val bar2 by transition.animateFloat(
            initialValue = 0.9f,
            targetValue = 0.3f,
            animationSpec = infiniteRepeatable(tween(520, easing = LinearEasing), RepeatMode.Reverse),
            label = "eq2"
        )
        val bar3 by transition.animateFloat(
            initialValue = 0.4f,
            targetValue = 0.95f,
            animationSpec = infiniteRepeatable(tween(370, easing = LinearEasing), RepeatMode.Reverse),
            label = "eq3"
        )
        listOf(bar1, bar2, bar3)
    } else {
        listOf(0.25f, 0.25f, 0.25f)
    }
    Row(
        modifier = Modifier.height(16.dp),
        horizontalArrangement = Arrangement.spacedBy(2.5.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        levels.forEach { level ->
            val h = if (isPlaying) (16f * level).dp else 4.dp
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(h)
                    .clip(RoundedCornerShape(2.dp))
                    .background(StowVermilion)
            )
        }
    }
}
