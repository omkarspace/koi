package io.github.omkarspace.koi.ui.home

import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import io.github.omkarspace.koi.KoiApplication
import io.github.omkarspace.koi.R
import io.github.omkarspace.koi.core.error.AppErrorMapper
import io.github.omkarspace.koi.core.util.AndroidIntentHelper
import io.github.omkarspace.koi.core.util.FormatUtils
import io.github.omkarspace.koi.core.util.StowHaptics
import io.github.omkarspace.koi.data.engine.QueueTaskStatus
import io.github.omkarspace.koi.data.local.DownloadedMediaEntity
import io.github.omkarspace.koi.domain.model.AppError
import io.github.omkarspace.koi.domain.model.DownloadProgress
import io.github.omkarspace.koi.domain.model.MediaCandidate
import io.github.omkarspace.koi.domain.model.MediaType
import io.github.omkarspace.koi.ui.common.UiEffect
import io.github.omkarspace.koi.ui.components.FormatPickerBottomSheet
import io.github.omkarspace.koi.ui.components.LanShareDialog
import io.github.omkarspace.koi.ui.components.LivingPondCanvas
import io.github.omkarspace.koi.ui.components.MediaPreviewDialog
import io.github.omkarspace.koi.ui.components.OfflineReelFeedDialog
import io.github.omkarspace.koi.ui.components.PlaylistPickerBottomSheet
import io.github.omkarspace.koi.ui.components.StowActionButton
import io.github.omkarspace.koi.ui.components.StowDarkBlock
import io.github.omkarspace.koi.ui.components.StowLavenderBadge
import io.github.omkarspace.koi.ui.components.StowSegmentedProgressBar
import io.github.omkarspace.koi.ui.home.components.HomeErrorCard
import io.github.omkarspace.koi.ui.library.LibraryViewModel
import io.github.omkarspace.koi.ui.theme.ErrorRedDark
import io.github.omkarspace.koi.ui.theme.KoiCoral
import io.github.omkarspace.koi.ui.theme.KoiEditorialSerif
import io.github.omkarspace.koi.ui.theme.KoiHeadlineSerifStyle
import io.github.omkarspace.koi.ui.theme.KoiObsidianBg
import io.github.omkarspace.koi.ui.theme.LocalKoiDarkTheme
import io.github.omkarspace.koi.ui.theme.StowCharcoal
import io.github.omkarspace.koi.ui.theme.StowGraphite
import io.github.omkarspace.koi.ui.theme.StowGunmetal
import io.github.omkarspace.koi.ui.theme.StowInkMutedOnDark
import io.github.omkarspace.koi.ui.theme.StowInkOnDark
import io.github.omkarspace.koi.ui.theme.StowOnVermilion
import io.github.omkarspace.koi.ui.theme.StowVermilion
import io.github.omkarspace.koi.ui.theme.SuccessGreenDark
import io.github.omkarspace.koi.ui.theme.platformAuraColor
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    libraryViewModel: LibraryViewModel,
    snackbarHostState: SnackbarHostState,
    clipboardSuggestion: String? = null,
    onUseClipboardSuggestion: (String) -> Unit = {},
    onDismissClipboardSuggestion: () -> Unit = {},
    onOpenQueue: () -> Unit = {},
    onOpenLibrary: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
    onUpdateYtDlp: () -> Unit = {},
    onPlayAudio: (DownloadedMediaEntity) -> Unit = {},
    hasMiniPlayer: Boolean = false,
    bottomBarPadding: Dp = 96.dp,
    isVaultLocked: Boolean = false
) {
    val state by viewModel.uiState.collectAsState()
    val libraryState by libraryViewModel.uiState.collectAsState()
    val queueTasks by viewModel.queueTasks.collectAsState()
    val presets by viewModel.presets.collectAsState()
    val defaultVideoContainer by viewModel.defaultVideoContainer.collectAsState()
    val subtitleLang by viewModel.subtitleLang.collectAsState()
    val defaultIncognito by viewModel.defaultIncognito.collectAsState()

    val isDark = LocalKoiDarkTheme.current
    val context = LocalContext.current
    val view = LocalView.current
    val keyboard = LocalSoftwareKeyboardController.current
    val scope = rememberCoroutineScope()

    val activeTask = remember(queueTasks) {
        queueTasks.firstOrNull {
            it.status == QueueTaskStatus.DOWNLOADING || it.status == QueueTaskStatus.QUEUED
        }
    }
    val completedCount = remember(queueTasks) {
        queueTasks.count { it.status == QueueTaskStatus.COMPLETED }
    }

    var isCompleteFlash by remember { mutableStateOf(false) }
    var lastSeenCompleted by remember { mutableStateOf(completedCount) }
    LaunchedEffect(completedCount) {
        if (completedCount > lastSeenCompleted) {
            isCompleteFlash = true
            delay(2200L)
            isCompleteFlash = false
        }
        lastSeenCompleted = completedCount
    }

    val detectedPlatform = remember(state.inputUrl) { FormatUtils.detectPlatformLabel(state.inputUrl) }
    val clipboardPlatform = remember(clipboardSuggestion) {
        clipboardSuggestion?.let { FormatUtils.detectPlatformLabel(it) }
    }

    var showDirectInput by remember { mutableStateOf(false) }
    var previewCandidate by remember { mutableStateOf<MediaCandidate?>(null) }
    var showStillCinema by remember { mutableStateOf(false) }
    var quickQrItem by remember { mutableStateOf<DownloadedMediaEntity?>(null) }

    LaunchedEffect(state.inputUrl) {
        if (state.inputUrl.isNotBlank()) showDirectInput = true
    }

    LaunchedEffect(Unit) {
        viewModel.effects.collect { effect ->
            when (effect) {
                is UiEffect.ShowSnackbar -> snackbarHostState.showSnackbar(effect.message)
            }
        }
    }

    LaunchedEffect(state.actionBannerMessage) {
        state.actionBannerMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearBanner()
        }
    }

    fun copyWithSnackbar(label: String, text: String) {
        StowHaptics.tick(view)
        AndroidIntentHelper.copyToClipboard(context, label, text)
        scope.launch { snackbarHostState.showSnackbar("$label copied to clipboard") }
    }

    val isPondLoading = state.isValidating || state.isExtracting || activeTask != null
    val isPondIndeterminate = state.isValidating || state.isExtracting || (activeTask != null && activeTask.percent <= 0)
    val pondProgress = when {
        activeTask != null -> (activeTask.percent / 100f).coerceIn(0f, 1f)
        state.isValidating || state.isExtracting -> 0.35f
        else -> 0f
    }

    val centerPrimary = when {
        isCompleteFlash -> "STILL ✓"
        activeTask != null && activeTask.percent > 0 -> "${activeTask.percent}%"
        state.isValidating || state.isExtracting -> "CATCH"
        else -> "DROP"
    }
    val centerSub = when {
        isCompleteFlash -> "SAVED"
        activeTask != null -> activeTask.speed.ifBlank { activeTask.status.name }
        state.isValidating || state.isExtracting -> "TAP CANCEL"
        !clipboardSuggestion.isNullOrBlank() -> clipboardPlatform ?: "CLIPBOARD"
        else -> "PASTE LINK"
    }

    val whisperText = when {
        state.isValidating || state.isExtracting ->
            state.extractionStatus ?: "Inspecting stream on-device…"
        activeTask != null -> buildString {
            append(activeTask.mediaInfo.title.ifBlank { "Catching stream…" })
            if (activeTask.percent > 0) append(" · ${activeTask.percent}%")
            if (activeTask.speed.isNotBlank()) append(" · ${activeTask.speed}")
        }
        isCompleteFlash -> "Caught cleanly and saved to your Pond & Gallery."
        !clipboardSuggestion.isNullOrBlank() -> "Link detected on clipboard — tap the pond or pill to catch."
        else -> "Tap the pond to paste · zero ads, 100% on-device."
    }

    val imeBottomPx = WindowInsets.ime.getBottom(LocalDensity.current)
    val contentBottomPad = if (imeBottomPx > 0) 16.dp else (bottomBarPadding + 24.dp).coerceAtLeast(if (hasMiniPlayer) 168.dp else 108.dp)
    val surfaceColor = MaterialTheme.colorScheme.surface
    val outlineColor = MaterialTheme.colorScheme.outline
    val onBg = MaterialTheme.colorScheme.onBackground
    val onSurface = MaterialTheme.colorScheme.onSurface
    val mutedText = MaterialTheme.colorScheme.onSurfaceVariant

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Subtle atmospheric ambient glow behind the pond
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(340.dp)
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            MaterialTheme.colorScheme.primary.copy(alpha = if (isDark) 0.08f else 0.06f),
                            Color.Transparent
                        )
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(start = 18.dp, end = 18.dp, top = 12.dp, bottom = contentBottomPad),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // 1. Minimalist Spatial Top Bar (koi emblem + quiet QR shortcut + Settings gear)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = KoiObsidianBg,
                        border = BorderStroke(1.dp, outlineColor.copy(alpha = 0.6f)),
                        modifier = Modifier.size(34.dp)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.ic_launcher_foreground),
                            contentDescription = "Koi",
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "koi",
                            fontFamily = KoiEditorialSerif,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Normal,
                            letterSpacing = (-0.5).sp,
                            color = onBg
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(
                                    if (activeTask != null) MaterialTheme.colorScheme.primary
                                    else if (isDark) Color(0xFF34D399) else Color(0xFF15803D)
                                )
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val latestShareable = libraryState.allItems.firstOrNull()
                    if (!isVaultLocked && latestShareable != null) {
                        Surface(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .clickable {
                                    StowHaptics.tick(view)
                                    quickQrItem = latestShareable
                                },
                            shape = CircleShape,
                            color = surfaceColor,
                            border = BorderStroke(1.dp, outlineColor)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.QrCode2,
                                    contentDescription = "Send latest to PC via QR",
                                    tint = onSurface,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }

                    Surface(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .clickable {
                                StowHaptics.tick(view)
                                onOpenSettings()
                            },
                        shape = CircleShape,
                        color = surfaceColor,
                        border = BorderStroke(1.dp, outlineColor)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.Settings,
                                contentDescription = "Settings",
                                tint = onSurface,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // 2. Editorial Serif Hero Headline
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "Drop a stream.",
                    style = KoiHeadlineSerifStyle,
                    color = onBg,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = "Keep it still.",
                    style = KoiHeadlineSerifStyle.copy(fontStyle = FontStyle.Italic),
                    color = MaterialTheme.colorScheme.primary,
                    textAlign = TextAlign.Center
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // 3. Centerpiece Living Zen Pond Canvas (Twin Equal-Size Koi + Lily Pads + Yin-Yang Loader)
            LivingPondCanvas(
                isLoading = isPondLoading,
                isIndeterminate = isPondIndeterminate,
                progress = pondProgress,
                isCompleteFlash = isCompleteFlash,
                centerPrimaryLabel = centerPrimary,
                centerSubLabel = centerSub,
                onCenterTap = {
                    when {
                        state.isValidating || state.isExtracting -> {
                            viewModel.cancelFetch()
                        }
                        activeTask != null -> {
                            onOpenQueue()
                        }
                        state.inputUrl.isNotBlank() -> {
                            keyboard?.hide()
                            viewModel.onExtract()
                        }
                        !clipboardSuggestion.isNullOrBlank() -> {
                            onUseClipboardSuggestion(clipboardSuggestion)
                        }
                        else -> {
                            val clip = AndroidIntentHelper.readClipboardText(context)
                            val found = FormatUtils.extractUrls(clip).firstOrNull()
                            if (!found.isNullOrBlank()) {
                                viewModel.onPaste(found)
                            } else {
                                showDirectInput = true
                                scope.launch { snackbarHostState.showSnackbar("Paste any video, audio, or post link below") }
                            }
                        }
                    }
                },
                modifier = Modifier.size(282.dp)
            )

            // 4. Quiet Phase Whisper Line (tap during active download to view Queue)
            Text(
                text = whisperText,
                style = MaterialTheme.typography.bodySmall,
                color = mutedText,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(enabled = activeTask != null) { onOpenQueue() }
                    .padding(horizontal = 12.dp, vertical = 4.dp)
            )

            Spacer(modifier = Modifier.height(10.dp))

            // 5. Smart Clipboard Ripple Pill + Compact "+" Direct Paste Morph Trigger
            AnimatedVisibility(
                visible = !clipboardSuggestion.isNullOrBlank() && state.inputUrl.isBlank(),
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                clipboardSuggestion?.let { clipUrl ->
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 10.dp),
                        shape = RoundedCornerShape(22.dp),
                        color = surfaceColor,
                        border = BorderStroke(
                            1.dp,
                            platformAuraColor(clipboardPlatform).copy(alpha = 0.65f)
                        )
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    StowLavenderBadge(text = clipboardPlatform ?: "LINK")
                                    Text(
                                        text = clipUrl.removePrefix("https://").removePrefix("http://"),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                IconButton(
                                    onClick = onDismissClipboardSuggestion,
                                    modifier = Modifier.size(26.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "Dismiss",
                                        tint = mutedText,
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(7.dp)
                            ) {
                                Button(
                                    onClick = {
                                        StowHaptics.snap(view)
                                        onUseClipboardSuggestion(clipUrl)
                                    },
                                    modifier = Modifier
                                        .weight(1.3f)
                                        .height(36.dp),
                                    shape = CircleShape,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.primary,
                                        contentColor = MaterialTheme.colorScheme.onPrimary
                                    ),
                                    elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp)
                                ) {
                                    Text("CATCH", style = MaterialTheme.typography.labelSmall)
                                }
                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(36.dp)
                                        .clip(CircleShape)
                                        .clickable {
                                            StowHaptics.tick(view)
                                            onDismissClipboardSuggestion()
                                            viewModel.onUrlChanged(clipUrl)
                                            viewModel.onQuickExtract("AUDIO_MP3")
                                        },
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    border = BorderStroke(1.dp, outlineColor)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text("MP3", style = MaterialTheme.typography.labelSmall, color = onSurface)
                                    }
                                }
                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(36.dp)
                                        .clip(CircleShape)
                                        .clickable {
                                            StowHaptics.tick(view)
                                            onDismissClipboardSuggestion()
                                            viewModel.onUrlChanged(clipUrl)
                                            viewModel.onQuickExtract("VIDEO_720")
                                        },
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    border = BorderStroke(1.dp, outlineColor)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text("720P", style = MaterialTheme.typography.labelSmall, color = onSurface)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Direct Paste Morph Pill / Expanded Input
            if (!showDirectInput) {
                Surface(
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable {
                            StowHaptics.tick(view)
                            showDirectInput = true
                        },
                    shape = CircleShape,
                    color = surfaceColor,
                    border = BorderStroke(1.dp, outlineColor)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = "Paste link",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "PASTE OR TYPE ANY LINK",
                            style = MaterialTheme.typography.labelSmall,
                            color = onSurface
                        )
                    }
                }
            } else {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    color = surfaceColor,
                    border = BorderStroke(
                        width = 1.2.dp,
                        color = if (detectedPlatform != null) platformAuraColor(detectedPlatform) else outlineColor
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // Presets row
                        if (presets.isNotEmpty() || detectedPlatform != null) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (detectedPlatform != null) {
                                    StowLavenderBadge(text = detectedPlatform)
                                }
                                presets.forEach { preset ->
                                    Surface(
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .clickable {
                                                StowHaptics.tick(view)
                                                keyboard?.hide()
                                                if (state.inputUrl.isBlank()) {
                                                    val clip = AndroidIntentHelper.readClipboardText(context)
                                                    val clipUrl = FormatUtils.extractUrls(clip).firstOrNull()
                                                    if (!clipUrl.isNullOrBlank()) {
                                                        viewModel.onUrlChanged(clipUrl)
                                                        viewModel.onQuickPreset(preset)
                                                    } else {
                                                        scope.launch { snackbarHostState.showSnackbar("Paste or copy a media link first") }
                                                    }
                                                } else {
                                                    viewModel.onQuickPreset(preset)
                                                }
                                            },
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.surfaceVariant,
                                        border = BorderStroke(1.dp, outlineColor)
                                    ) {
                                        Text(
                                            text = "⚡ ${preset.name.uppercase()}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = onSurface,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                        )
                                    }
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = state.inputUrl,
                                onValueChange = { viewModel.onUrlChanged(it) },
                                placeholder = {
                                    Text(
                                        text = "https://youtube.com, instagram, tiktok…",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = mutedText,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                trailingIcon = {
                                    if (state.inputUrl.isNotEmpty()) {
                                        IconButton(
                                            onClick = {
                                                StowHaptics.tick(view)
                                                viewModel.onUrlChanged("")
                                            },
                                            modifier = Modifier.size(30.dp)
                                        ) {
                                            Icon(Icons.Default.Clear, contentDescription = "Clear", tint = mutedText, modifier = Modifier.size(16.dp))
                                        }
                                    } else {
                                        IconButton(
                                            onClick = {
                                                StowHaptics.tick(view)
                                                val text = AndroidIntentHelper.readClipboardText(context)
                                                if (text.isNotBlank()) viewModel.onPaste(text)
                                            },
                                            modifier = Modifier.size(32.dp)
                                        ) {
                                            Icon(Icons.Default.ContentPaste, contentDescription = "Paste", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(17.dp))
                                        }
                                    }
                                },
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(16.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedTextColor = onSurface,
                                    unfocusedTextColor = onSurface,
                                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                                    unfocusedBorderColor = outlineColor,
                                    cursorColor = MaterialTheme.colorScheme.primary,
                                    focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant
                                ),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                keyboardActions = KeyboardActions(
                                    onDone = {
                                        keyboard?.hide()
                                        viewModel.onExtract()
                                    }
                                )
                            )

                            StowActionButton(
                                text = if (state.isValidating || state.isExtracting) "…" else "Catch",
                                onClick = {
                                    keyboard?.hide()
                                    viewModel.onExtract()
                                },
                                enabled = state.inputUrl.isNotBlank(),
                                isLoading = state.isValidating || state.isExtracting
                            )
                        }
                    }
                }
            }

            // 6. Error Card
            AnimatedVisibility(
                visible = state.error != null,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                state.error?.let { err ->
                    Spacer(modifier = Modifier.height(12.dp))
                    HomeErrorCard(
                        error = err,
                        onUpdateYtDlp = {
                            viewModel.dismissError()
                            onUpdateYtDlp()
                        },
                        onOpenSettings = {
                            viewModel.dismissError()
                            onOpenSettings()
                        },
                        onRetry = { viewModel.onExtract() },
                        onDismiss = { viewModel.dismissError() }
                    )
                }
            }

            // 7. Spatial Bottom Shelf (`↑ N IN POND` + `STILL →`)
            if (!isVaultLocked && state.extractedCandidates.isEmpty()) {
                Spacer(modifier = Modifier.height(16.dp))
                val reelItems = remember(libraryState.allItems) {
                    libraryState.allItems.filter { it.mediaType == "VIDEO" || it.mediaType == "IMAGE" }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        modifier = Modifier
                            .weight(1.25f)
                            .clip(RoundedCornerShape(18.dp))
                            .clickable {
                                StowHaptics.tick(view)
                                onOpenLibrary()
                            },
                        shape = RoundedCornerShape(18.dp),
                        color = surfaceColor,
                        border = BorderStroke(1.dp, outlineColor)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 13.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "↑ ${libraryState.totalCount} IN POND",
                                style = MaterialTheme.typography.labelLarge,
                                color = onSurface
                            )
                            Text(
                                text = FormatUtils.formatBytes(libraryState.totalSizeBytes),
                                style = MaterialTheme.typography.labelSmall,
                                color = mutedText
                            )
                        }
                    }

                    Surface(
                        modifier = Modifier
                            .weight(0.85f)
                            .clip(RoundedCornerShape(18.dp))
                            .clickable {
                                StowHaptics.tick(view)
                                if (reelItems.isNotEmpty()) {
                                    showStillCinema = true
                                } else {
                                    onOpenLibrary()
                                }
                            },
                        shape = RoundedCornerShape(18.dp),
                        color = if (reelItems.isNotEmpty()) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f) else surfaceColor,
                        border = BorderStroke(
                            1.dp,
                            if (reelItems.isNotEmpty()) MaterialTheme.colorScheme.primary.copy(alpha = 0.65f) else outlineColor
                        )
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 13.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "STILL →",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (reelItems.isNotEmpty()) MaterialTheme.colorScheme.primary else mutedText
                            )
                        }
                    }
                }
            }

            // 8. Multi-Slide Carousel / Highlight Cherry-Picker (preserved 100%)
            AnimatedVisibility(
                visible = state.extractedCandidates.isNotEmpty(),
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                val pagerState = rememberPagerState(pageCount = { state.extractedCandidates.size })

                Column(
                    modifier = Modifier.padding(top = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (state.extractedCandidates.size > 1) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "SLIDE ${pagerState.currentPage + 1}/${state.extractedCandidates.size} · ${state.selectedIndices.size} SELECTED",
                                style = MaterialTheme.typography.labelSmall,
                                color = onBg
                            )
                            TextButton(
                                onClick = {
                                    if (state.selectedIndices.size == state.extractedCandidates.size) {
                                        viewModel.deselectAllCandidates()
                                    } else {
                                        viewModel.selectAllCandidates()
                                    }
                                }
                            ) {
                                Text(
                                    text = if (state.selectedIndices.size == state.extractedCandidates.size) "DESELECT ALL" else "SELECT ALL",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = KoiCoral
                                )
                            }
                        }
                    }

                    HorizontalPager(
                        state = pagerState,
                        pageSpacing = 10.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) { index ->
                        val candidate = state.extractedCandidates[index]
                        val isSelected = state.selectedIndices.contains(index)
                        val progress = state.downloadProgressMap[candidate.slideIndex]

                        StowDarkBlock {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Checkbox(
                                        checked = isSelected,
                                        onCheckedChange = { viewModel.toggleCandidateSelection(index) },
                                        colors = CheckboxDefaults.colors(
                                            checkedColor = StowVermilion,
                                            uncheckedColor = StowInkMutedOnDark,
                                            checkmarkColor = StowOnVermilion
                                        )
                                    )
                                    Column {
                                        Text(
                                            text = if (candidate.mediaType == MediaType.VIDEO) "Video" else "Photo",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = StowInkOnDark
                                        )
                                        Text(
                                            text = candidate.creatorHandle?.let { "@$it" } ?: candidate.platform.displayName,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = StowInkMutedOnDark
                                        )
                                    }
                                }
                                StowLavenderBadge(text = candidate.platform.displayName)
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(16f / 10f)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(StowGraphite)
                                    .clickable { previewCandidate = candidate },
                                contentAlignment = Alignment.Center
                            ) {
                                AsyncImage(
                                    model = candidate.thumbnailUrl ?: candidate.downloadUrl,
                                    contentDescription = "Media preview",
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = ContentScale.Crop
                                )
                                if (candidate.mediaType == MediaType.VIDEO) {
                                    Surface(shape = CircleShape, color = StowCharcoal.copy(alpha = 0.8f)) {
                                        Icon(
                                            imageVector = Icons.Default.PlayArrow,
                                            contentDescription = "Preview",
                                            tint = StowVermilion,
                                            modifier = Modifier
                                                .padding(10.dp)
                                                .size(28.dp)
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (candidate.mediaType == MediaType.VIDEO) {
                                    TextButton(onClick = { viewModel.onDownloadAudio(candidate) }) {
                                        Icon(Icons.Default.AudioFile, contentDescription = null, tint = StowVermilion, modifier = Modifier.size(15.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("AUDIO", style = MaterialTheme.typography.labelSmall, color = StowInkOnDark)
                                    }
                                }
                                if (!candidate.thumbnailUrl.isNullOrBlank()) {
                                    TextButton(onClick = { viewModel.onDownloadCover(candidate) }) {
                                        Icon(Icons.Default.Image, contentDescription = null, tint = StowVermilion, modifier = Modifier.size(15.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("COVER", style = MaterialTheme.typography.labelSmall, color = StowInkOnDark)
                                    }
                                }
                                if (!candidate.caption.isNullOrBlank()) {
                                    TextButton(onClick = { copyWithSnackbar("Caption", candidate.caption) }) {
                                        Icon(Icons.Default.ContentCopy, contentDescription = null, tint = StowVermilion, modifier = Modifier.size(15.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("CAPTION", style = MaterialTheme.typography.labelSmall, color = StowInkOnDark)
                                    }
                                }
                            }

                            if (progress != null) {
                                Spacer(modifier = Modifier.height(8.dp))
                                when (progress) {
                                    is DownloadProgress.Running -> StowSegmentedProgressBar(percent = progress.percent)
                                    is DownloadProgress.Completed -> {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Icon(Icons.Default.CheckCircle, contentDescription = null, tint = SuccessGreenDark, modifier = Modifier.size(16.dp))
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text("Saved", style = MaterialTheme.typography.bodySmall, color = SuccessGreenDark)
                                            }
                                            Row {
                                                val mime = if (candidate.mediaType == MediaType.VIDEO) "video/*" else "image/*"
                                                IconButton(
                                                    onClick = { AndroidIntentHelper.openMedia(context, progress.mediaStoreUri, mime) },
                                                    modifier = Modifier.size(30.dp)
                                                ) {
                                                    Icon(Icons.Default.OpenInNew, contentDescription = "Open", tint = StowInkOnDark, modifier = Modifier.size(16.dp))
                                                }
                                                IconButton(
                                                    onClick = { AndroidIntentHelper.shareMedia(context, progress.mediaStoreUri, mime) },
                                                    modifier = Modifier.size(30.dp)
                                                ) {
                                                    Icon(Icons.Default.Share, contentDescription = "Share", tint = StowInkOnDark, modifier = Modifier.size(16.dp))
                                                }
                                            }
                                        }
                                    }
                                    is DownloadProgress.Failed -> Text(formatAppError(progress.error), style = MaterialTheme.typography.bodySmall, color = ErrorRedDark)
                                    else -> {}
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "${state.selectedIndices.size} slide${if (state.selectedIndices.size != 1) "s" else ""} ready",
                            style = MaterialTheme.typography.titleMedium,
                            color = onBg
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            TextButton(
                                onClick = {
                                    StowHaptics.snap(view)
                                    viewModel.enqueueSelectedCandidatesToQueue()
                                    onOpenQueue()
                                },
                                enabled = state.selectedIndices.isNotEmpty()
                            ) {
                                Text("QUEUE STACK", style = MaterialTheme.typography.labelSmall, color = KoiCoral)
                            }
                            StowActionButton(
                                text = if (state.isDownloading) "Saving" else "Catch",
                                onClick = { viewModel.onDownload(force = false) },
                                enabled = state.selectedIndices.isNotEmpty(),
                                isLoading = state.isDownloading
                            )
                        }
                    }
                }
            }
        }
    }

    // Tactile Rotary Catch Deck Format Picker Bottom Sheet
    state.pendingMediaInfo?.let { info ->
        FormatPickerBottomSheet(
            mediaInfo = info,
            defaultVideoContainer = defaultVideoContainer,
            subtitleLang = subtitleLang,
            defaultIncognito = defaultIncognito,
            onDownload = { format, subs, thumb, incognito ->
                viewModel.enqueueDownload(info, format, subs, thumb, incognito)
            },
            onDismiss = { viewModel.dismissFormatSheet() }
        )
    }

    state.pendingPlaylistInfo?.let { playlist ->
        PlaylistPickerBottomSheet(
            playlist = playlist,
            onQueueSelected = { entries, mode ->
                viewModel.enqueuePlaylistEntries(playlist, entries, mode)
            },
            onDismiss = { viewModel.dismissPlaylistSheet() }
        )
    }

    previewCandidate?.let { candidate ->
        MediaPreviewDialog(
            mediaUriOrUrl = candidate.downloadUrl,
            isVideo = candidate.mediaType == MediaType.VIDEO,
            title = if (candidate.mediaType == MediaType.VIDEO) "Video Preview" else "Photo Preview",
            onDismiss = { previewCandidate = null }
        )
    }

    if (showStillCinema) {
        val reelItems = libraryState.allItems.filter { it.mediaType == "VIDEO" }
        if (reelItems.isNotEmpty()) {
            OfflineReelFeedDialog(
                videos = reelItems,
                initialIndex = 0,
                onDismiss = { showStillCinema = false }
            )
        } else {
            showStillCinema = false
        }
    }

    quickQrItem?.let { item ->
        val lanServer = remember(context) {
            (context.applicationContext as KoiApplication).container.lanShareServer
        }
        LanShareDialog(
            item = item,
            lanShareServer = lanServer,
            onCopied = {
                scope.launch { snackbarHostState.showSnackbar("Local Wi-Fi URL copied") }
            },
            onDismiss = { quickQrItem = null }
        )
    }

    if (state.showDuplicatePrompt) {
        AlertDialog(
            onDismissRequest = { viewModel.dismissDuplicatePrompt() },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Already in Pond", style = MaterialTheme.typography.titleLarge, color = onSurface) },
            text = {
                Text(
                    text = "This post is already saved in your Koi pond. Catch another copy?",
                    style = MaterialTheme.typography.bodyMedium,
                    color = mutedText
                )
            },
            confirmButton = {
                Button(
                    onClick = { viewModel.onDownload(force = true) },
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp)
                ) {
                    Text("CATCH AGAIN", style = MaterialTheme.typography.labelSmall)
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.dismissDuplicatePrompt() }) {
                    Text("CANCEL", color = mutedText, style = MaterialTheme.typography.labelSmall)
                }
            },
            shape = RoundedCornerShape(24.dp)
        )
    }
}

internal fun formatAppError(err: AppError): String = AppErrorMapper.toUserMessage(err)

internal fun formatBytes(bytes: Long): String = FormatUtils.formatBytes(bytes)
