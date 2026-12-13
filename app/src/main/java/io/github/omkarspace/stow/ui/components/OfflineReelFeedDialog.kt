package io.github.omkarspace.stow.ui.components

import android.content.Intent
import android.net.Uri
import androidx.annotation.OptIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import io.github.omkarspace.stow.data.local.DownloadedMediaEntity
import io.github.omkarspace.stow.ui.theme.StowCharcoal
import io.github.omkarspace.stow.ui.theme.StowGunmetal
import io.github.omkarspace.stow.ui.theme.StowInkMutedOnDark
import io.github.omkarspace.stow.ui.theme.StowInkOnDark
import io.github.omkarspace.stow.ui.theme.StowVermilion

/**
 * Zero-Algorithm Offline Vertical Swipe Feed for saved Reels, Shorts, TikToks & videos.
 * Works completely offline (e.g. flights / subway) with zero ads and zero tracking.
 */
@OptIn(UnstableApi::class)
@Composable
fun OfflineReelFeedDialog(
    videos: List<DownloadedMediaEntity>,
    initialIndex: Int = 0,
    onDismiss: () -> Unit
) {
    if (videos.isEmpty()) {
        onDismiss()
        return
    }
    val context = LocalContext.current
    val pagerState = rememberPagerState(
        initialPage = initialIndex.coerceIn(0, videos.lastIndex),
        pageCount = { videos.size }
    )
    var isMuted by remember { mutableStateOf(false) }
    var playbackSpeed by remember { mutableFloatStateOf(1f) }
    var userPaused by remember { mutableStateOf(false) }

    val exoPlayer = remember {
        ExoPlayer.Builder(context.applicationContext)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                    .build(),
                true
            )
            .setHandleAudioBecomingNoisy(true)
            .build()
            .apply {
                repeatMode = Player.REPEAT_MODE_ONE
            }
    }

    DisposableEffect(exoPlayer) {
        onDispose { exoPlayer.release() }
    }

    LaunchedEffect(pagerState.currentPage, videos) {
        val current = videos.getOrNull(pagerState.currentPage) ?: return@LaunchedEffect
        userPaused = false
        exoPlayer.setMediaItem(MediaItem.fromUri(Uri.parse(current.mediaStoreUri)))
        exoPlayer.volume = if (isMuted) 0f else 1f
        exoPlayer.setPlaybackSpeed(playbackSpeed)
        exoPlayer.prepare()
        exoPlayer.playWhenReady = true
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
        ) {
            VerticalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize()
            ) { page ->
                val item = videos[page]
                val isCurrent = page == pagerState.currentPage

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clickable {
                            if (isCurrent) {
                                userPaused = !userPaused
                                if (userPaused) exoPlayer.pause() else exoPlayer.play()
                            }
                        }
                ) {
                    if (isCurrent) {
                        AndroidView(
                            factory = { ctx ->
                                PlayerView(ctx).apply {
                                    useController = false
                                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                                    player = exoPlayer
                                }
                            },
                            update = { pv -> pv.player = exoPlayer },
                            modifier = Modifier.fillMaxSize()
                        )
                    }

                    // Bottom gradient + caption/creator metadata overlay
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color.Transparent, Color.Black.copy(alpha = 0.85f))
                                )
                            )
                            .navigationBarsPadding()
                            .padding(horizontal = 20.dp, vertical = 22.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.Bottom,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (item.creatorHandle.isNotBlank()) {
                                        Text(
                                            text = "@${item.creatorHandle.removePrefix("@")}",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = StowInkOnDark
                                        )
                                    }
                                    if (item.tag.isNotBlank()) {
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = StowVermilion.copy(alpha = 0.22f),
                                            border = BorderStroke(1.dp, StowVermilion.copy(alpha = 0.7f))
                                        ) {
                                            Text(
                                                text = "#${item.tag.removePrefix("#")}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = StowVermilion,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = item.title.ifBlank { item.fileName.substringBeforeLast('.') },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = StowInkOnDark,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (item.caption.isNotBlank() && item.caption != item.title) {
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = item.caption,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = StowInkMutedOnDark,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.width(12.dp))

                            Column(
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = StowCharcoal.copy(alpha = 0.85f),
                                    border = BorderStroke(1.dp, StowGunmetal)
                                ) {
                                    IconButton(
                                        onClick = {
                                            isMuted = !isMuted
                                            exoPlayer.volume = if (isMuted) 0f else 1f
                                        }
                                    ) {
                                        Icon(
                                            imageVector = if (isMuted) Icons.Default.VolumeOff else Icons.Default.VolumeUp,
                                            contentDescription = "Mute",
                                            tint = StowInkOnDark
                                        )
                                    }
                                }
                                Surface(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .clickable {
                                            playbackSpeed = when (playbackSpeed) {
                                                1f -> 1.25f
                                                1.25f -> 1.5f
                                                1.5f -> 2f
                                                else -> 1f
                                            }
                                            exoPlayer.setPlaybackSpeed(playbackSpeed)
                                        },
                                    shape = CircleShape,
                                    color = StowCharcoal.copy(alpha = 0.85f),
                                    border = BorderStroke(1.dp, StowGunmetal)
                                ) {
                                    Text(
                                        text = if (playbackSpeed == 1f) "1x" else "${playbackSpeed}x",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = StowInkOnDark,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp)
                                    )
                                }
                                Surface(
                                    shape = CircleShape,
                                    color = StowCharcoal.copy(alpha = 0.85f),
                                    border = BorderStroke(1.dp, StowGunmetal)
                                ) {
                                    IconButton(
                                        onClick = {
                                            runCatching {
                                                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                                    type = "video/*"
                                                    putExtra(Intent.EXTRA_STREAM, Uri.parse(item.mediaStoreUri))
                                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                                }
                                                context.startActivity(Intent.createChooser(shareIntent, "Share Video"))
                                            }
                                        }
                                    ) {
                                        Icon(Icons.Default.Share, contentDescription = "Share", tint = StowInkOnDark)
                                    }
                                }
                            }
                        }
                    }

                    if (isCurrent && userPaused) {
                        Surface(
                            modifier = Modifier
                                .align(Alignment.Center)
                                .size(64.dp),
                            shape = CircleShape,
                            color = Color.Black.copy(alpha = 0.65f)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.PlayArrow,
                                    contentDescription = "Resume",
                                    tint = Color.White,
                                    modifier = Modifier.size(36.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Top bar: OFFLINE FEED indicator + close button
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = StowCharcoal.copy(alpha = 0.82f),
                    border = BorderStroke(1.dp, StowGunmetal)
                ) {
                    Text(
                        text = "OFFLINE FEED · ${pagerState.currentPage + 1}/${videos.size}",
                        style = MaterialTheme.typography.labelSmall,
                        color = StowInkOnDark,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
                Surface(
                    shape = CircleShape,
                    color = StowCharcoal.copy(alpha = 0.82f),
                    border = BorderStroke(1.dp, StowGunmetal)
                ) {
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close feed", tint = StowInkOnDark)
                    }
                }
            }
        }
    }
}
