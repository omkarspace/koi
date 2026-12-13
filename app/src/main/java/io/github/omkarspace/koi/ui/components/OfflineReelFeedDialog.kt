package io.github.omkarspace.koi.ui.components

import android.content.Intent
import android.net.Uri
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.material.icons.filled.ClosedCaption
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
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import io.github.omkarspace.koi.data.local.DownloadedMediaEntity
import io.github.omkarspace.koi.ui.theme.KoiCoral
import io.github.omkarspace.koi.ui.theme.KoiCoralGlow
import io.github.omkarspace.koi.ui.theme.KoiEditorialSerif
import io.github.omkarspace.koi.ui.theme.KoiInkDark
import io.github.omkarspace.koi.ui.theme.KoiObsidianSurface
import io.github.omkarspace.koi.util.TranscriptParser
import kotlinx.coroutines.delay

/**
 * Koi Zero-Chrome Still Cinema:
 * - Finite offline vertical swipe feed ("01/14 · 0 ALGO")
 * - Tap anywhere to fade chrome completely down to a whisper-thin 3dp glowing coral water-line scrubber
 * - Synced italic serif offline captions overlay when indexed transcript cues are available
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
    var showChrome by remember { mutableStateOf(true) }
    var showCaptions by remember { mutableStateOf(true) }
    var positionMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(1L) }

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

    // Track playback position smoothly for the 3dp coral water-line scrubber & synced offline captions
    LaunchedEffect(exoPlayer) {
        while (true) {
            positionMs = exoPlayer.currentPosition.coerceAtLeast(0L)
            durationMs = exoPlayer.duration.takeIf { it > 0L } ?: 1L
            delay(180L)
        }
    }

    val currentItem = videos.getOrNull(pagerState.currentPage)
    val currentCues = remember(currentItem?.id, currentItem?.transcriptCuesJson) {
        currentItem?.transcriptCuesJson?.let { TranscriptParser.decodeCues(it) }.orEmpty()
    }
    val activeCaptionText = remember(currentCues, positionMs) {
        val sec = (positionMs / 1000L).toInt()
        val cue = currentCues.lastOrNull { it.startSec <= sec }
        if (cue != null && sec - cue.startSec <= 6) cue.text else null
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
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {
                            if (isCurrent) {
                                showChrome = !showChrome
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

                    // Synced italic editorial offline captions (stays visible even in zero-chrome mode if enabled!)
                    if (isCurrent && showCaptions && !activeCaptionText.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = Color.Black.copy(alpha = 0.62f),
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .navigationBarsPadding()
                                .padding(
                                    start = 24.dp,
                                    end = 24.dp,
                                    bottom = if (showChrome) 128.dp else 32.dp
                                )
                        ) {
                            Text(
                                text = "“$activeCaptionText”",
                                fontFamily = KoiEditorialSerif,
                                fontStyle = FontStyle.Italic,
                                fontSize = 17.sp,
                                lineHeight = 23.sp,
                                color = KoiInkDark,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                            )
                        }
                    }

                    // Collapsible Bottom Metadata & Minimalist Floating Action Pills
                    AnimatedVisibility(
                        visible = showChrome,
                        enter = fadeIn(),
                        exit = fadeOut(),
                        modifier = Modifier.align(Alignment.BottomCenter)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    Brush.verticalGradient(
                                        listOf(Color.Transparent, Color.Black.copy(alpha = 0.86f))
                                    )
                                )
                                .navigationBarsPadding()
                                .padding(start = 20.dp, end = 20.dp, top = 28.dp, bottom = 22.dp)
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
                                                color = KoiInkDark
                                            )
                                        }
                                        if (item.tag.isNotBlank()) {
                                            Surface(
                                                shape = CircleShape,
                                                color = KoiCoral.copy(alpha = 0.22f),
                                                border = BorderStroke(1.dp, KoiCoral.copy(alpha = 0.7f))
                                            ) {
                                                Text(
                                                    text = "#${item.tag.removePrefix("#")}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = KoiCoral,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = item.title.ifBlank { item.fileName.substringBeforeLast('.') },
                                        fontFamily = KoiEditorialSerif,
                                        fontSize = 18.sp,
                                        lineHeight = 22.sp,
                                        color = KoiInkDark,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                Spacer(modifier = Modifier.width(12.dp))

                                Column(
                                    verticalArrangement = Arrangement.spacedBy(9.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    StillPillButton(
                                        onClick = {
                                            userPaused = !userPaused
                                            if (userPaused) exoPlayer.pause() else exoPlayer.play()
                                        }
                                    ) {
                                        Icon(
                                            imageVector = if (userPaused) Icons.Default.PlayArrow else Icons.Default.Pause,
                                            contentDescription = "Play or Pause",
                                            tint = KoiInkDark,
                                            modifier = Modifier.size(19.dp)
                                        )
                                    }
                                    StillPillButton(
                                        onClick = {
                                            isMuted = !isMuted
                                            exoPlayer.volume = if (isMuted) 0f else 1f
                                        }
                                    ) {
                                        Icon(
                                            imageVector = if (isMuted) Icons.Default.VolumeOff else Icons.Default.VolumeUp,
                                            contentDescription = "Mute",
                                            tint = KoiInkDark,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    if (currentCues.isNotEmpty()) {
                                        StillPillButton(
                                            highlighted = showCaptions,
                                            onClick = { showCaptions = !showCaptions }
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.ClosedCaption,
                                                contentDescription = "Toggle Captions",
                                                tint = if (showCaptions) KoiCoral else KoiInkDark,
                                                modifier = Modifier.size(18.dp)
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
                                        color = KoiObsidianSurface.copy(alpha = 0.78f),
                                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f))
                                    ) {
                                        Text(
                                            text = if (playbackSpeed == 1f) "1x" else "${playbackSpeed}x",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = KoiInkDark,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp)
                                        )
                                    }
                                    StillPillButton(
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
                                        Icon(
                                            imageVector = Icons.Default.Share,
                                            contentDescription = "Share",
                                            tint = KoiInkDark,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Whisper-thin 3dp glowing coral water-line scrubber (ALWAYS visible even in Zero-Chrome mode!)
            val progressFrac = (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .fillMaxWidth()
                    .height(3.dp)
                    .background(Color.White.copy(alpha = 0.14f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progressFrac)
                        .height(3.dp)
                        .background(Brush.horizontalGradient(listOf(KoiCoral, KoiCoralGlow)))
                )
            }

            // Collapsible Top Bar: Finite "01/14 · 0 ALGO" badge + Close
            AnimatedVisibility(
                visible = showChrome,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.align(Alignment.TopCenter)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val idxFormatted = (pagerState.currentPage + 1).toString().padStart(2, '0')
                    val totalFormatted = videos.size.toString().padStart(2, '0')
                    Surface(
                        shape = CircleShape,
                        color = KoiObsidianSurface.copy(alpha = 0.78f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f))
                    ) {
                        Text(
                            text = "STILL · $idxFormatted/$totalFormatted · 0 ALGO",
                            style = MaterialTheme.typography.labelSmall,
                            color = KoiInkDark,
                            modifier = Modifier.padding(horizontal = 13.dp, vertical = 7.dp)
                        )
                    }
                    StillPillButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close cinema",
                            tint = KoiInkDark,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StillPillButton(
    highlighted: Boolean = false,
    onClick: () -> Unit,
    content: @Composable () -> Unit
) {
    Surface(
        shape = CircleShape,
        color = KoiObsidianSurface.copy(alpha = 0.78f),
        border = BorderStroke(
            1.dp,
            if (highlighted) KoiCoral else Color.White.copy(alpha = 0.14f)
        ),
        modifier = Modifier.size(40.dp)
    ) {
        IconButton(onClick = onClick) {
            content()
        }
    }
}
