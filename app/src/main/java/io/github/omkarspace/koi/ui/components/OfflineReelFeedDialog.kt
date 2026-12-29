package io.github.omkarspace.koi.ui.components

import android.content.Intent
import android.net.Uri
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.QrCode2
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
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import io.github.omkarspace.koi.core.util.StowHaptics
import io.github.omkarspace.koi.data.local.DownloadedMediaEntity
import io.github.omkarspace.koi.ui.theme.KoiCoral
import io.github.omkarspace.koi.ui.theme.KoiCoralGlow
import io.github.omkarspace.koi.ui.theme.KoiEditorialSerif
import io.github.omkarspace.koi.ui.theme.KoiInkDark
import io.github.omkarspace.koi.ui.theme.KoiObsidianSurface
import io.github.omkarspace.koi.util.TranscriptParser
import kotlinx.coroutines.delay

/**
 * Koi Zero-Chrome Still Cinema Pro:
 * - Finite offline vertical swipe feed ("STILL · 01/14 · 0 ALGO")
 * - Single tap toggles chrome completely down to the 3dp glowing coral water-line scrubber
 * - Double-tap left/right edges to seek -10s / +10s; drag along bottom water-line to scrub
 * - Direct floating QR Beam & Audio Puck handoff + synced offline italic captions
 */
@OptIn(UnstableApi::class)
@Composable
fun OfflineReelFeedDialog(
    videos: List<DownloadedMediaEntity>,
    initialIndex: Int = 0,
    pondLabel: String? = null,
    onBeamQr: ((DownloadedMediaEntity) -> Unit)? = null,
    onPlayAudio: ((DownloadedMediaEntity) -> Unit)? = null,
    onDismiss: () -> Unit
) {
    LaunchedEffect(videos.isEmpty()) {
        if (videos.isEmpty()) onDismiss()
    }
    if (videos.isEmpty()) return

    val context = LocalContext.current
    val view = LocalView.current
    val lifecycleOwner = LocalLifecycleOwner.current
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
    var seekFlashLabel by remember { mutableStateOf<String?>(null) }
    var playbackError by remember { mutableStateOf<String?>(null) }
    val currentDurationMs by rememberUpdatedState(durationMs)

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
                addListener(object : Player.Listener {
                    override fun onPlayerError(error: PlaybackException) {
                        playbackError = "Unable to play this video"
                    }
                })
            }
    }

    DisposableEffect(exoPlayer, lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE || event == Lifecycle.Event.ON_STOP) {
                exoPlayer.pause()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            exoPlayer.release()
        }
    }

    val currentItem = videos.getOrNull(pagerState.currentPage)
    LaunchedEffect(currentItem?.id, currentItem?.mediaStoreUri) {
        val current = currentItem ?: return@LaunchedEffect
        userPaused = false
        playbackError = null
        exoPlayer.setMediaItem(MediaItem.fromUri(Uri.parse(current.mediaStoreUri)))
        exoPlayer.volume = if (isMuted) 0f else 1f
        exoPlayer.setPlaybackSpeed(playbackSpeed)
        exoPlayer.prepare()
        exoPlayer.playWhenReady = true
    }

    LaunchedEffect(seekFlashLabel) {
        if (seekFlashLabel != null) {
            delay(650L)
            seekFlashLabel = null
        }
    }

    LaunchedEffect(exoPlayer, userPaused) {
        if (userPaused) return@LaunchedEffect
        while (true) {
            positionMs = exoPlayer.currentPosition.coerceAtLeast(0L)
            durationMs = exoPlayer.duration.takeIf { it > 0L } ?: 1L
            delay(160L)
        }
    }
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
                .koiEdgeSwipeBack(onBack = onDismiss)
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
                        .pointerInput(isCurrent) {
                            detectTapGestures(
                                onTap = {
                                    if (isCurrent) showChrome = !showChrome
                                },
                                onDoubleTap = { offset ->
                                    if (!isCurrent) return@detectTapGestures
                                    val deltaMs = if (offset.x < size.width / 2f) -10_000L else 10_000L
                                    val target = (exoPlayer.currentPosition + deltaMs).coerceIn(0L, durationMs)
                                    exoPlayer.seekTo(target)
                                    positionMs = target
                                    StowHaptics.tick(view)
                                    seekFlashLabel = if (deltaMs < 0) "« 10s" else "10s »"
                                }
                            )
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

                    // Playback error message
                    if (isCurrent && playbackError != null) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = Color.Black.copy(alpha = 0.72f),
                            modifier = Modifier
                                .align(Alignment.Center)
                                .padding(horizontal = 32.dp)
                        ) {
                            Text(
                                text = playbackError.orEmpty(),
                                style = MaterialTheme.typography.bodyMedium,
                                color = KoiInkDark,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp)
                            )
                        }
                    }

                    // Transient double-tap seek indicator
                    AnimatedVisibility(
                        visible = isCurrent && seekFlashLabel != null,
                        enter = fadeIn(KoiMotion.PressFloatSpring) + scaleIn(KoiMotion.PressFloatSpring, initialScale = 0.92f),
                        exit = fadeOut(KoiMotion.FluidFloatSpring) + scaleOut(KoiMotion.FluidFloatSpring, targetScale = 0.95f),
                        modifier = Modifier.align(Alignment.Center)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = Color.Black.copy(alpha = 0.68f),
                            border = BorderStroke(1.dp, KoiCoral.copy(alpha = 0.7f))
                        ) {
                            Text(
                                text = seekFlashLabel.orEmpty(),
                                style = MaterialTheme.typography.labelLarge,
                                color = KoiInkDark,
                                modifier = Modifier.padding(horizontal = 18.dp, vertical = 9.dp)
                            )
                        }
                    }

                    // Synced italic editorial offline captions
                    if (isCurrent && showCaptions && !activeCaptionText.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = Color.Black.copy(alpha = 0.62f),
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .navigationBarsPadding()
                                .padding(
                                    start = 24.dp,
                                    end = 24.dp,
                                    bottom = if (showChrome) 136.dp else 36.dp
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
                        enter = fadeIn(KoiMotion.FluidFloatSpring),
                        exit = fadeOut(KoiMotion.FluidFloatSpring),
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
                                .padding(start = 20.dp, end = 20.dp, top = 28.dp, bottom = 26.dp)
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
                                        fontSize = 19.sp,
                                        lineHeight = 23.sp,
                                        color = KoiInkDark,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "0 ALGO · DOUBLE-TAP ±10S · DRAG LINE TO SCRUB",
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                        color = KoiInkDark.copy(alpha = 0.62f)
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
                                    if (onPlayAudio != null) {
                                        StillPillButton(
                                            onClick = {
                                                StowHaptics.tick(view)
                                                exoPlayer.pause()
                                                onDismiss()
                                                onPlayAudio(item)
                                            }
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.MusicNote,
                                                contentDescription = "Listen in background",
                                                tint = KoiInkDark,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                    if (onBeamQr != null) {
                                        StillPillButton(
                                            onClick = {
                                                StowHaptics.tick(view)
                                                exoPlayer.pause()
                                                onDismiss()
                                                onBeamQr(item)
                                            }
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.QrCode2,
                                                contentDescription = "Beam via Wi-Fi QR",
                                                tint = KoiInkDark,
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

            // Interactive Draggable 3dp Glowing Coral Water-Line Scrubber (ALWAYS accessible even in Zero-Chrome mode!)
            val progressFrac = (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .fillMaxWidth()
                    .height(22.dp)
                    .pointerInput(Unit) {
                        detectTapGestures { offset ->
                            val frac = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                            val target = (frac * currentDurationMs).toLong()
                            exoPlayer.seekTo(target)
                            positionMs = target
                        }
                    }
                    .pointerInput(Unit) {
                        detectHorizontalDragGestures { change, _ ->
                            val frac = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                            val target = (frac * currentDurationMs).toLong()
                            exoPlayer.seekTo(target)
                            positionMs = target
                        }
                    },
                contentAlignment = Alignment.BottomCenter
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .background(Color.White.copy(alpha = 0.16f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(progressFrac)
                            .height(3.dp)
                            .background(Brush.horizontalGradient(listOf(KoiCoral, KoiCoralGlow)))
                    )
                }
            }

            // Collapsible Top Bar: Finite "STILL · 01/14 · #TAG" badge + Close
            AnimatedVisibility(
                visible = showChrome,
                enter = fadeIn(KoiMotion.FluidFloatSpring),
                exit = fadeOut(KoiMotion.FluidFloatSpring),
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
                    val scopeSuffix = pondLabel?.takeIf { it.isNotBlank() }?.let { " · $it" } ?: " · 0 ALGO"
                    Surface(
                        shape = CircleShape,
                        color = KoiObsidianSurface.copy(alpha = 0.78f),
                        border = KoiMotion.glassBorder(isDark = true)
                    ) {
                        Text(
                            text = "STILL · $idxFormatted/$totalFormatted$scopeSuffix",
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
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
        border = if (highlighted) BorderStroke(1.dp, KoiCoral) else KoiMotion.glassBorder(isDark = true),
        modifier = Modifier
            .size(44.dp)
            .clip(CircleShape)
            .koiPressable(onClick = onClick)
    ) {
        Box(contentAlignment = Alignment.Center) {
            content()
        }
    }
}
