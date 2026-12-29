package io.github.omkarspace.koi.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.omkarspace.koi.data.local.DownloadedMediaEntity
import io.github.omkarspace.koi.data.player.AudioMiniPlayerState
import io.github.omkarspace.koi.ui.theme.StowTheme

@Preview(name = "Obsidian Pond (Dark)", widthDp = 390, heightDp = 844, showBackground = true)
@Composable
fun LivingPondDarkPreview() {
    StowTheme(darkTheme = true) {
        Box(modifier = Modifier.fillMaxSize()) {
            LivingPondCanvas(
                isLoading = false,
                isIndeterminate = false,
                progress = 0f,
                isCompleteFlash = false,
                centerPrimaryLabel = "DROP",
                centerSubLabel = "tap pond to catch",
                onCenterTap = {},
                isPaused = true
            )
        }
    }
}

@Preview(name = "Washi Pond (Light)", widthDp = 390, heightDp = 844, showBackground = true)
@Composable
fun LivingPondLightPreview() {
    StowTheme(darkTheme = false) {
        Box(modifier = Modifier.fillMaxSize()) {
            LivingPondCanvas(
                isLoading = true,
                isIndeterminate = false,
                progress = 0.64f,
                isCompleteFlash = false,
                centerPrimaryLabel = "64%",
                centerSubLabel = "4.8 MB/s",
                onCenterTap = {},
                isPaused = true
            )
        }
    }
}

@Preview(name = "Components & Audio Puck (Light)", widthDp = 390, showBackground = true)
@Preview(name = "Components & Audio Puck (Dark)", widthDp = 390, showBackground = true)
@Composable
fun KoiComponentsPreview() {
    val sampleItem = DownloadedMediaEntity(
        id = 1L,
        shortcode = "koi-demo",
        slideIndex = 0,
        mediaType = "AUDIO",
        mediaStoreUri = "content://media/external/audio/1",
        fileName = "designing_fluid_interfaces.m4a",
        fileSizeBytes = 14_200_000L,
        sourceUrl = "https://example.com/talk",
        createdAtMs = 1_700_000_000_000L,
        title = "Designing Fluid Interfaces — Spatial Audio"
    )
    val sampleAudioState = AudioMiniPlayerState(
        activeItem = sampleItem,
        isPlaying = true,
        positionMs = 185_000L,
        durationMs = 640_000L,
        playbackSpeed = 1.25f,
        sleepTimerRemainingSec = 900
    )

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        StowTheme(darkTheme = true) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.background)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                StowCanvasHeader(
                    title = "Koi",
                    badgeText = "OBSIDIAN",
                    showLiveDot = true,
                    onOpenSettings = {}
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StowLavenderBadge(text = "4K HDR")
                    StowDarkBadge(text = "OFFLINE")
                }
                StowSegmentedProgressBar(percent = 72)
                StowActionButton(
                    text = "Catch Stream",
                    onClick = {},
                    modifier = Modifier.fillMaxWidth()
                )
                DockedAudioMiniPlayer(
                    state = sampleAudioState,
                    onTogglePlayPause = {},
                    onCycleSpeed = {},
                    onDismiss = {}
                )
            }
        }
        StowTheme(darkTheme = false) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.background)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                StowCanvasHeader(
                    title = "Koi",
                    badgeText = "WASHI",
                    showLiveDot = true,
                    onOpenSettings = {}
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StowLavenderBadge(text = "4K HDR")
                    StowDarkBadge(text = "OFFLINE")
                }
                StowSegmentedProgressBar(percent = 72)
                StowActionButton(
                    text = "Catch Stream",
                    onClick = {},
                    modifier = Modifier.fillMaxWidth()
                )
                DockedAudioMiniPlayer(
                    state = sampleAudioState,
                    onTogglePlayPause = {},
                    onCycleSpeed = {},
                    onDismiss = {}
                )
            }
        }
    }
}
