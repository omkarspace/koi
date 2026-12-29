package io.github.omkarspace.koi.ui.share

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import io.github.omkarspace.koi.KoiApplication
import io.github.omkarspace.koi.core.util.StowHaptics
import io.github.omkarspace.koi.domain.model.DownloadProgress
import io.github.omkarspace.koi.domain.model.MediaType
import io.github.omkarspace.koi.ui.components.FormatPickerBottomSheet
import io.github.omkarspace.koi.ui.components.KoiMotion
import io.github.omkarspace.koi.ui.components.PlaylistPickerBottomSheet
import io.github.omkarspace.koi.ui.components.StowSegmentedProgressBar
import io.github.omkarspace.koi.ui.home.formatAppError
import io.github.omkarspace.koi.ui.state.ShareSheetUiState
import io.github.omkarspace.koi.ui.theme.ErrorRedDark
import io.github.omkarspace.koi.ui.theme.KoiEditorialSerif
import io.github.omkarspace.koi.ui.theme.LocalKoiDarkTheme
import io.github.omkarspace.koi.ui.theme.StowMonoFamily
import io.github.omkarspace.koi.ui.theme.StowTheme
import io.github.omkarspace.koi.ui.theme.SuccessGreenDark
import kotlinx.coroutines.delay

class ShareReceiverActivity : ComponentActivity() {

    private val viewModel: ShareReceiverViewModel by viewModels {
        val app = application as KoiApplication
        ShareReceiverViewModel.provideFactory(app.container)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val sharedText = if (intent?.action == Intent.ACTION_SEND && intent.type?.startsWith("text/plain") == true) {
            intent.getStringExtra(Intent.EXTRA_TEXT)
        } else {
            null
        }

        viewModel.handleSharedContent(sharedText)

        setContent {
            val prefs = (application as KoiApplication).container.userPrefsRepository
            val themeMode by prefs.themeMode.collectAsState(initial = "SYSTEM")
            val amoledDark by prefs.amoledDark.collectAsState(initial = false)
            val dynamicColor by prefs.dynamicColor.collectAsState(initial = false)
            val defaultContainer by prefs.videoContainerPreference.collectAsState(initial = "MP4")
            val subtitleLang by prefs.subtitleLang.collectAsState(initial = "en")
            val defaultIncognito by prefs.incognitoMode.collectAsState(initial = false)
            val systemDark = isSystemInDarkTheme()
            val darkTheme = when (themeMode) {
                "LIGHT" -> false
                "DARK" -> true
                else -> systemDark
            }
            StowTheme(
                darkTheme = darkTheme,
                amoledDark = amoledDark,
                dynamicColor = dynamicColor
            ) {
                ShareReceiverSheet(
                    viewModel = viewModel,
                    defaultVideoContainer = defaultContainer,
                    subtitleLang = subtitleLang,
                    defaultIncognito = defaultIncognito,
                    onDismiss = { finish() }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShareReceiverSheet(
    viewModel: ShareReceiverViewModel,
    defaultVideoContainer: String = "MP4",
    subtitleLang: String = "en",
    defaultIncognito: Boolean = false,
    onDismiss: () -> Unit
) {
    val state by viewModel.uiState.collectAsState()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val view = LocalView.current
    val isDark = LocalKoiDarkTheme.current

    val accent = MaterialTheme.colorScheme.primary
    val onAccent = MaterialTheme.colorScheme.onPrimary
    val surfaceElevated = MaterialTheme.colorScheme.surfaceVariant
    val ink = MaterialTheme.colorScheme.onSurface
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val rim = if (isDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.08f)

    LaunchedEffect(state) {
        if (state is ShareSheetUiState.Completed || state is ShareSheetUiState.Enqueued) {
            StowHaptics.snap(view)
            delay(1000)
            onDismiss()
        }
    }

    if (state is ShareSheetUiState.FormatPickerReady) {
        val info = (state as ShareSheetUiState.FormatPickerReady).mediaInfo
        FormatPickerBottomSheet(
            mediaInfo = info,
            defaultVideoContainer = defaultVideoContainer,
            subtitleLang = subtitleLang,
            defaultIncognito = defaultIncognito,
            onDownload = { format, subs, thumb, incognito ->
                viewModel.enqueueFormat(info, format, subs, thumb, incognito)
            },
            onDismiss = onDismiss
        )
        return
    }

    if (state is ShareSheetUiState.PlaylistPickerReady) {
        val playlist = (state as ShareSheetUiState.PlaylistPickerReady).playlist
        PlaylistPickerBottomSheet(
            playlist = playlist,
            onQueueSelected = { entries, mode ->
                viewModel.enqueuePlaylist(playlist, entries, mode)
            },
            onDismiss = onDismiss
        )
        return
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = MaterialTheme.colorScheme.surface,
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 12.dp, bottom = 4.dp)
                    .size(width = 36.dp, height = 4.dp)
                    .clip(CircleShape)
                    .background(ink.copy(alpha = 0.22f))
            )
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 22.dp, vertical = 10.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(accent)
                    )
                    Text(
                        text = "Koi Catch",
                        fontFamily = KoiEditorialSerif,
                        fontSize = 22.sp,
                        color = ink
                    )
                }
                val badgeText = when (state) {
                    is ShareSheetUiState.Idle, is ShareSheetUiState.Loading -> "RESOLVING"
                    is ShareSheetUiState.PreviewReady -> "READY"
                    is ShareSheetUiState.Downloading -> "SAVING"
                    is ShareSheetUiState.Enqueued, is ShareSheetUiState.Completed -> "CAUGHT"
                    is ShareSheetUiState.Error -> "ERROR"
                    else -> "QUICK SAVE"
                }
                Surface(
                    shape = CircleShape,
                    color = accent.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, accent.copy(alpha = 0.28f))
                ) {
                    Text(
                        text = badgeText,
                        fontFamily = StowMonoFamily,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = accent,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            AnimatedContent(
                targetState = state,
                transitionSpec = {
                    (fadeIn(KoiMotion.FluidFloatSpring) + scaleIn(KoiMotion.FluidFloatSpring, initialScale = 0.98f)) togetherWith
                        fadeOut(KoiMotion.FluidFloatSpring) using
                        SizeTransform(clip = false) { _, _ -> KoiMotion.SpatialIntSizeSpring }
                },
                label = "share_sheet_state"
            ) { s ->
                Column(modifier = Modifier.fillMaxWidth()) {
                    when (s) {
                        is ShareSheetUiState.Idle, is ShareSheetUiState.Loading -> {
                            val pulse = rememberInfiniteTransition(label = "koi_share_pulse")
                            val dotAlpha by pulse.animateFloat(
                                initialValue = 0.35f,
                                targetValue = 1f,
                                animationSpec = infiniteRepeatable(
                                    animation = tween(750, easing = FastOutSlowInEasing),
                                    repeatMode = RepeatMode.Reverse
                                ),
                                label = "dot_alpha"
                            )

                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(20.dp),
                                color = surfaceElevated,
                                border = KoiMotion.glassBorder(isDark)
                            ) {
                                Column(
                                    modifier = Modifier.padding(18.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "Catching your link...",
                                                style = MaterialTheme.typography.titleMedium,
                                                color = ink
                                            )
                                            Spacer(modifier = Modifier.height(2.dp))
                                            Text(
                                                text = "Checking native extractors & stream qualities",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = muted
                                            )
                                        }
                                        Box(
                                            modifier = Modifier
                                                .size(12.dp)
                                                .alpha(dotAlpha)
                                                .clip(CircleShape)
                                                .background(accent)
                                        )
                                    }
                                    LinearProgressIndicator(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(4.dp)
                                            .clip(CircleShape),
                                        color = accent,
                                        trackColor = ink.copy(alpha = 0.10f)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
                                TextButton(
                                    onClick = {
                                        StowHaptics.tick(view)
                                        onDismiss()
                                    }
                                ) {
                                    Text("CANCEL", style = MaterialTheme.typography.labelSmall, color = muted)
                                }
                            }
                        }

                        is ShareSheetUiState.Enqueued -> {
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(20.dp),
                                color = SuccessGreenDark.copy(alpha = 0.12f),
                                border = BorderStroke(1.dp, SuccessGreenDark.copy(alpha = 0.30f))
                            ) {
                                Row(
                                    modifier = Modifier.padding(16.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        Icons.Default.CheckCircle,
                                        contentDescription = null,
                                        tint = SuccessGreenDark,
                                        modifier = Modifier.size(22.dp)
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Added to Pond Queue",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = SuccessGreenDark
                                        )
                                        Text(
                                            text = s.title,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = ink.copy(alpha = 0.85f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }

                        is ShareSheetUiState.PreviewReady -> {
                            val candidatesKey = s.candidates.firstOrNull()?.downloadUrl.orEmpty()
                            var selectedArray by rememberSaveable(s.candidates.size, candidatesKey) {
                                mutableStateOf(s.candidates.indices.toList().toIntArray())
                            }
                            val selectedIndices = selectedArray.toSet()
                            val allSelected = selectedIndices.size == s.candidates.size

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (s.candidates.size == 1) {
                                        "Ready to catch"
                                    } else {
                                        "${selectedIndices.size} of ${s.candidates.size} slides selected"
                                    },
                                    style = MaterialTheme.typography.titleMedium,
                                    color = ink
                                )
                                if (s.candidates.size > 1) {
                                    TextButton(
                                        onClick = {
                                            StowHaptics.tick(view)
                                            selectedArray = if (allSelected) {
                                                intArrayOf()
                                            } else {
                                                s.candidates.indices.toList().toIntArray()
                                            }
                                        }
                                    ) {
                                        Text(
                                            text = if (allSelected) "CLEAR" else "SELECT ALL",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = accent
                                        )
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(6.dp))

                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 310.dp)
                                    .verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                s.candidates.forEachIndexed { idx, candidate ->
                                    val isSelected = idx in selectedIndices
                                    val toggleSlide = {
                                        StowHaptics.tick(view)
                                        val next = if (isSelected) selectedIndices - idx else selectedIndices + idx
                                        selectedArray = next.toIntArray()
                                    }
                                    Surface(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(16.dp))
                                            .clickable(enabled = s.candidates.size > 1, onClick = toggleSlide),
                                        shape = RoundedCornerShape(16.dp),
                                        color = if (isSelected) accent.copy(alpha = if (isDark) 0.14f else 0.08f) else surfaceElevated,
                                        border = BorderStroke(
                                            width = if (isSelected) 1.5.dp else 1.dp,
                                            color = if (isSelected) accent.copy(alpha = 0.65f) else rim
                                        )
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.padding(10.dp)
                                        ) {
                                            val thumb = candidate.thumbnailUrl ?: candidate.downloadUrl.takeIf { candidate.mediaType == MediaType.IMAGE }
                                            Box(
                                                modifier = Modifier
                                                    .size(56.dp)
                                                    .clip(RoundedCornerShape(12.dp))
                                                    .background(ink.copy(alpha = 0.08f)),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                if (!thumb.isNullOrBlank()) {
                                                    AsyncImage(
                                                        model = thumb,
                                                        contentDescription = null,
                                                        contentScale = ContentScale.Crop,
                                                        modifier = Modifier.matchParentSize()
                                                    )
                                                } else {
                                                    Icon(
                                                        imageVector = if (candidate.mediaType == MediaType.VIDEO) Icons.Default.Videocam else Icons.Default.Image,
                                                        contentDescription = null,
                                                        tint = accent,
                                                        modifier = Modifier.size(22.dp)
                                                    )
                                                }
                                                if (candidate.mediaType == MediaType.VIDEO) {
                                                    Surface(
                                                        shape = CircleShape,
                                                        color = Color.Black.copy(alpha = 0.65f),
                                                        modifier = Modifier
                                                            .align(Alignment.BottomEnd)
                                                            .padding(4.dp)
                                                    ) {
                                                        Icon(
                                                            Icons.Default.Videocam,
                                                            contentDescription = null,
                                                            tint = Color.White,
                                                            modifier = Modifier
                                                                .padding(3.dp)
                                                                .size(11.dp)
                                                        )
                                                    }
                                                }
                                            }
                                            Spacer(modifier = Modifier.width(12.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = buildString {
                                                        append(candidate.platform.displayName)
                                                        append(" · ")
                                                        append(if (candidate.mediaType == MediaType.VIDEO) "Video" else "Photo")
                                                        if (s.candidates.size > 1) append(" #${idx + 1}")
                                                    },
                                                    style = MaterialTheme.typography.titleSmall,
                                                    color = ink,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                val sub = candidate.creatorHandle?.takeIf { it.isNotBlank() }?.let { "@$it" }
                                                    ?: candidate.caption?.takeIf { it.isNotBlank() }
                                                if (!sub.isNullOrBlank()) {
                                                    Spacer(modifier = Modifier.height(2.dp))
                                                    Text(
                                                        text = sub,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = muted,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            }
                                            if (s.candidates.size > 1) {
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Surface(
                                                    shape = CircleShape,
                                                    color = if (isSelected) accent else Color.Transparent,
                                                    border = BorderStroke(
                                                        1.5.dp,
                                                        if (isSelected) accent else ink.copy(alpha = 0.25f)
                                                    ),
                                                    modifier = Modifier.size(24.dp)
                                                ) {
                                                    if (isSelected) {
                                                        Icon(
                                                            imageVector = Icons.Default.Check,
                                                            contentDescription = "Selected",
                                                            tint = onAccent,
                                                            modifier = Modifier
                                                                .padding(4.dp)
                                                                .size(16.dp)
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(16.dp))

                            val chosen = s.candidates.filterIndexed { idx, _ -> idx in selectedIndices }
                            Button(
                                onClick = {
                                    if (chosen.isNotEmpty()) {
                                        StowHaptics.snap(view)
                                        viewModel.startDownload(chosen)
                                    }
                                },
                                enabled = chosen.isNotEmpty(),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp),
                                shape = CircleShape,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = accent,
                                    contentColor = onAccent
                                ),
                                elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp)
                            ) {
                                Text(
                                    text = when {
                                        s.candidates.size == 1 -> "CATCH TO POND"
                                        chosen.size == s.candidates.size -> "CATCH ALL ${chosen.size} SLIDES"
                                        else -> "CATCH ${chosen.size} SELECTED"
                                    },
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                        }

                        is ShareSheetUiState.Downloading -> {
                            val active = s.progressMap.values.filterIsInstance<DownloadProgress.Running>().firstOrNull()
                            val pct = active?.percent ?: 10
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(20.dp),
                                color = surfaceElevated,
                                border = KoiMotion.glassBorder(isDark)
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Saving to gallery...",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = ink
                                        )
                                        Text(
                                            text = "$pct%",
                                            fontFamily = StowMonoFamily,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = accent
                                        )
                                    }
                                    StowSegmentedProgressBar(percent = pct)
                                }
                            }
                        }

                        is ShareSheetUiState.Completed -> {
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(20.dp),
                                color = SuccessGreenDark.copy(alpha = 0.12f),
                                border = BorderStroke(1.dp, SuccessGreenDark.copy(alpha = 0.30f))
                            ) {
                                Row(
                                    modifier = Modifier.padding(16.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        Icons.Default.CheckCircle,
                                        contentDescription = null,
                                        tint = SuccessGreenDark,
                                        modifier = Modifier.size(22.dp)
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Text(
                                        text = "Caught ${s.savedCount} item${if (s.savedCount > 1) "s" else ""} to gallery",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = SuccessGreenDark
                                    )
                                }
                            }
                        }

                        is ShareSheetUiState.Error -> {
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(20.dp),
                                color = ErrorRedDark.copy(alpha = 0.10f),
                                border = BorderStroke(1.dp, ErrorRedDark.copy(alpha = 0.28f))
                            ) {
                                Row(
                                    modifier = Modifier.padding(16.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        Icons.Default.ErrorOutline,
                                        contentDescription = null,
                                        tint = ErrorRedDark,
                                        modifier = Modifier.size(22.dp)
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Text(
                                        text = formatAppError(s.appError),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = ink
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
                                TextButton(
                                    onClick = {
                                        StowHaptics.tick(view)
                                        onDismiss()
                                    }
                                ) {
                                    Text("CLOSE", style = MaterialTheme.typography.labelSmall, color = muted)
                                }
                            }
                        }

                        is ShareSheetUiState.FormatPickerReady,
                        is ShareSheetUiState.PlaylistPickerReady -> {}
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))
        }
    }
}
