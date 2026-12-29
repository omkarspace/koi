package io.github.omkarspace.koi.ui.home

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.PlayArrow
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
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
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
import io.github.omkarspace.koi.ui.components.KoiMotion
import io.github.omkarspace.koi.ui.components.LanShareDialog
import io.github.omkarspace.koi.ui.components.LivingPondCanvas
import io.github.omkarspace.koi.ui.components.MediaPreviewDialog
import io.github.omkarspace.koi.ui.components.OfflineReelFeedDialog
import io.github.omkarspace.koi.ui.components.PlaylistPickerBottomSheet
import io.github.omkarspace.koi.ui.components.StowActionButton
import io.github.omkarspace.koi.ui.components.StowDarkBlock
import io.github.omkarspace.koi.ui.components.StowLavenderBadge
import io.github.omkarspace.koi.ui.components.StowSegmentedProgressBar
import io.github.omkarspace.koi.ui.components.koiPressable
import io.github.omkarspace.koi.ui.home.components.HomeErrorCard
import io.github.omkarspace.koi.ui.library.LibraryViewModel
import io.github.omkarspace.koi.ui.theme.ErrorRedDark
import io.github.omkarspace.koi.ui.theme.KoiCoral
import io.github.omkarspace.koi.ui.theme.KoiEditorialSerif
import io.github.omkarspace.koi.ui.theme.KoiObsidianBg
import io.github.omkarspace.koi.ui.theme.LocalKoiDarkTheme
import io.github.omkarspace.koi.ui.theme.StowCharcoal
import io.github.omkarspace.koi.ui.theme.StowGraphite
import io.github.omkarspace.koi.ui.theme.StowInkMutedOnDark
import io.github.omkarspace.koi.ui.theme.StowInkOnDark
import io.github.omkarspace.koi.ui.theme.StowMonoFamily
import io.github.omkarspace.koi.ui.theme.StowOnVermilion
import io.github.omkarspace.koi.ui.theme.StowVermilion
import io.github.omkarspace.koi.ui.theme.SuccessGreenDark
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
    audioTimeLabel: String? = null,
    hasMiniPlayer: Boolean = false,
    bottomBarPadding: Dp = 18.dp,
    isVaultLocked: Boolean = false,
    isObscured: Boolean = false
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

    val activeTasks = remember(queueTasks) {
        queueTasks.filter {
            it.status == QueueTaskStatus.DOWNLOADING || it.status == QueueTaskStatus.QUEUED
        }
    }
    val activeTask = activeTasks.firstOrNull()
    val completedCount = remember(queueTasks) {
        queueTasks.count { it.status == QueueTaskStatus.COMPLETED }
    }

    var isCompleteFlash by remember { mutableStateOf(false) }
    var lastSeenCompleted by remember { mutableIntStateOf(completedCount) }
    LaunchedEffect(completedCount) {
        if (completedCount > lastSeenCompleted) {
            isCompleteFlash = true
            delay(2600L)
            isCompleteFlash = false
        }
        lastSeenCompleted = completedCount
    }

    var pasteOpen by remember { mutableStateOf(false) }
    var previewCandidate by remember { mutableStateOf<MediaCandidate?>(null) }
    var showStillCinema by remember { mutableStateOf(false) }
    var quickQrItem by remember { mutableStateOf<DownloadedMediaEntity?>(null) }

    LaunchedEffect(state.inputUrl) {
        if (state.inputUrl.isNotBlank()) pasteOpen = true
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
        state.isValidating || state.isExtracting -> 0.42f
        else -> 0f
    }

    val centerPrimary = when {
        isCompleteFlash -> "STILL ✓"
        activeTask != null && activeTask.percent > 0 -> "${activeTask.percent}%"
        state.isValidating || state.isExtracting -> "CATCH"
        else -> "DROP"
    }
    val centerSub = when {
        isCompleteFlash -> "saved in pond"
        activeTask != null -> activeTask.speed.ifBlank { activeTask.phase.ifBlank { "catching stream…" } }
        state.isValidating || state.isExtracting -> "tap to cancel"
        else -> "tap pond to catch"
    }

    val whisperText = when {
        state.isValidating || state.isExtracting ->
            state.extractionStatus ?: "yt-dlp inspecting stream…"
        activeTask != null -> buildString {
            append(activeTask.mediaInfo.title.ifBlank { "yt-dlp catching stream…" }.take(28))
            if (activeTask.percent > 0) append(" · ${activeTask.percent}%")
            if (activeTask.speed.isNotBlank()) append(" · ${activeTask.speed}")
        }
        isCompleteFlash -> "saved in pond · subtitles searchable"
        else -> "1,000+ sites · 100% on-device"
    }

    val surfaceColor = MaterialTheme.colorScheme.surface
    val rimColor = if (isDark) Color.White.copy(alpha = 0.09f) else Color.Black.copy(alpha = 0.08f)
    val accent = MaterialTheme.colorScheme.primary
    val onAccent = MaterialTheme.colorScheme.onPrimary
    val onBg = MaterialTheme.colorScheme.onBackground
    val muted = MaterialTheme.colorScheme.onSurfaceVariant

    Box(modifier = Modifier.fillMaxSize()) {
        // 1. Full-Viewport Living Zen Pond Canvas (Twin Equal-Size Koi + Clear Pond + Floating Lily Pads + Motes)
        LivingPondCanvas(
            isLoading = isPondLoading,
            isIndeterminate = isPondIndeterminate,
            progress = pondProgress,
            isCompleteFlash = isCompleteFlash,
            centerPrimaryLabel = centerPrimary,
            centerSubLabel = centerSub,
            onCenterTap = {
                when {
                    state.isValidating || state.isExtracting -> viewModel.cancelFetch()
                    activeTask != null -> onOpenQueue()
                    state.inputUrl.isNotBlank() -> {
                        keyboard?.hide()
                        viewModel.onExtract()
                    }
                    !clipboardSuggestion.isNullOrBlank() -> onUseClipboardSuggestion(clipboardSuggestion)
                    else -> {
                        val clip = AndroidIntentHelper.readClipboardText(context)
                        val found = FormatUtils.extractUrls(clip).firstOrNull()
                        if (!found.isNullOrBlank()) {
                            viewModel.onPaste(found)
                        } else {
                            pasteOpen = true
                        }
                    }
                }
            },
            onSwipeUpToArchive = { onOpenLibrary() },
            onSwipeLeftToCinema = {
                val hasReels = libraryState.allItems.any { it.mediaType == "VIDEO" }
                if (!isVaultLocked && hasReels) showStillCinema = true else onOpenLibrary()
            },
            modifier = Modifier.fillMaxSize(),
            pondCenterYFraction = 0.56f,
            isPaused = isObscured || showStillCinema || state.extractedCandidates.isNotEmpty()
        )

        // 2. Top Minimal Chrome + Left-Aligned Editorial Headline + Smart Clipboard / "+" Morph Pill
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 24.dp, vertical = 10.dp)
        ) {
            // Minimal Top Edge Header (exact koi_spatial_ux.html rhythm)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = KoiObsidianBg,
                        border = BorderStroke(1.dp, rimColor),
                        modifier = Modifier.size(26.dp)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.ic_launcher_foreground),
                            contentDescription = "Koi",
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    Text(
                        text = "koi",
                        fontFamily = KoiEditorialSerif,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 20.sp,
                        letterSpacing = (-0.4).sp,
                        color = onBg
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    // Quiet live Queue or Podcast indicator pill
                    val statusPillText = when {
                        activeTasks.isNotEmpty() -> "${activeTasks.size} LIVE"
                        audioTimeLabel != null -> audioTimeLabel
                        else -> null
                    }
                    if (statusPillText != null) {
                        Surface(
                            modifier = Modifier
                                .defaultMinSize(minHeight = 36.dp)
                                .clip(CircleShape)
                                .koiPressable {
                                    StowHaptics.tick(view)
                                    if (activeTasks.isNotEmpty()) onOpenQueue() else onOpenLibrary()
                                },
                            shape = CircleShape,
                            color = surfaceColor.copy(alpha = 0.88f),
                            border = KoiMotion.glassBorder(isDark)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(accent)
                                )
                                Text(
                                    text = statusPillText,
                                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                    color = muted
                                )
                            }
                        }
                    }

                    // QR ◉ Pill (instant Boarding-Pass LAN Beam for latest saved file)
                    val latestShareable = libraryState.allItems.firstOrNull()
                    if (!isVaultLocked && latestShareable != null) {
                        Surface(
                            modifier = Modifier
                                .defaultMinSize(minHeight = 36.dp)
                                .clip(CircleShape)
                                .koiPressable {
                                    StowHaptics.tick(view)
                                    quickQrItem = latestShareable
                                },
                            shape = CircleShape,
                            color = accent.copy(alpha = 0.16f)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                                Text(
                                    text = "QR ◉",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = accent
                                )
                            }
                        }
                    }

                    // Quiet Settings Gear (36dp visual inside 44dp accessible hit target)
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .koiPressable {
                                StowHaptics.tick(view)
                                onOpenSettings()
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Surface(
                            modifier = Modifier.size(34.dp),
                            shape = CircleShape,
                            color = surfaceColor.copy(alpha = 0.85f),
                            border = BorderStroke(1.dp, rimColor)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.Settings,
                                    contentDescription = "Settings",
                                    tint = muted,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Left-Aligned Editorial Serif Headline ("Drop a stream.\nKeep it still.")
            Text(
                text = buildAnnotatedString {
                    append("Drop a stream.\nKeep it ")
                    withStyle(SpanStyle(fontStyle = FontStyle.Italic, color = accent)) {
                        append("still.")
                    }
                },
                style = TextStyle(
                    fontFamily = KoiEditorialSerif,
                    fontSize = 34.sp,
                    lineHeight = 37.sp,
                    letterSpacing = (-0.7).sp,
                    color = onBg
                )
            )

            Spacer(modifier = Modifier.height(14.dp))

            // Single-Row Smart Clipboard Ripple Pill + Circular "+" Direct Paste Morph
            AnimatedContent(
                targetState = pasteOpen,
                transitionSpec = {
                    (fadeIn(KoiMotion.FluidFloatSpring) + scaleIn(KoiMotion.FluidFloatSpring, initialScale = 0.97f)) togetherWith
                        fadeOut(KoiMotion.FluidFloatSpring) using
                        SizeTransform(clip = false) { _, _ -> KoiMotion.SpatialIntSizeSpring }
                },
                label = "paste_bar_morph"
            ) { isPasteOpen ->
                if (isPasteOpen) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = CircleShape,
                            color = surfaceColor.copy(alpha = 0.94f),
                            border = BorderStroke(1.dp, accent)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 15.dp, end = 6.dp, top = 5.dp, bottom = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(modifier = Modifier.weight(1f)) {
                                    if (state.inputUrl.isEmpty()) {
                                        Text(
                                            text = "Paste YouTube, Reels, Bluesky URL…",
                                            fontFamily = StowMonoFamily,
                                            fontSize = 12.sp,
                                            color = muted,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    BasicTextField(
                                        value = state.inputUrl,
                                        onValueChange = { viewModel.onUrlChanged(it) },
                                        singleLine = true,
                                        textStyle = TextStyle(
                                            fontFamily = StowMonoFamily,
                                            fontSize = 12.sp,
                                            color = onBg
                                        ),
                                        cursorBrush = SolidColor(accent),
                                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                        keyboardActions = KeyboardActions(
                                            onDone = {
                                                keyboard?.hide()
                                                viewModel.onExtract()
                                            }
                                        ),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                                Surface(
                                    modifier = Modifier
                                        .defaultMinSize(minHeight = 36.dp)
                                        .clip(CircleShape)
                                        .koiPressable {
                                            StowHaptics.snap(view)
                                            keyboard?.hide()
                                            if (state.inputUrl.isBlank()) {
                                                val clip = AndroidIntentHelper.readClipboardText(context)
                                                if (clip.isNotBlank()) viewModel.onPaste(clip)
                                            } else {
                                                viewModel.onExtract()
                                            }
                                        },
                                    shape = CircleShape,
                                    color = accent
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier.padding(horizontal = 13.dp, vertical = 8.dp)
                                    ) {
                                        Text(
                                            text = if (state.inputUrl.isBlank()) "PASTE" else "DIAL →",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = onAccent
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = {
                                        StowHaptics.tick(view)
                                        keyboard?.hide()
                                        viewModel.onUrlChanged("")
                                        pasteOpen = false
                                    },
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Icon(Icons.Default.Close, contentDescription = "Close", tint = muted, modifier = Modifier.size(16.dp))
                                }
                            }
                        }

                        // Quick 1-tap Presets tucked cleanly right below expanded paste bar
                        if (presets.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(7.dp))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                presets.forEach { preset ->
                                    Surface(
                                        modifier = Modifier
                                            .defaultMinSize(minHeight = 36.dp)
                                            .clip(CircleShape)
                                            .koiPressable {
                                                StowHaptics.tick(view)
                                                keyboard?.hide()
                                                if (state.inputUrl.isBlank()) {
                                                    val clip = AndroidIntentHelper.readClipboardText(context)
                                                    val clipUrl = FormatUtils.extractUrls(clip).firstOrNull()
                                                    if (!clipUrl.isNullOrBlank()) {
                                                        viewModel.onUrlChanged(clipUrl)
                                                        viewModel.onQuickPreset(preset)
                                                    }
                                                } else {
                                                    viewModel.onQuickPreset(preset)
                                                }
                                            },
                                        shape = CircleShape,
                                        color = surfaceColor.copy(alpha = 0.88f),
                                        border = BorderStroke(1.dp, rimColor)
                                    ) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                        ) {
                                            Text(
                                                text = "⚡ ${preset.name.uppercase()}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = onBg
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val hasClip = !clipboardSuggestion.isNullOrBlank()
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 44.dp)
                                .clip(CircleShape)
                                .koiPressable {
                                    StowHaptics.tick(view)
                                    if (hasClip && clipboardSuggestion != null) {
                                        onUseClipboardSuggestion(clipboardSuggestion)
                                    } else {
                                        val clip = AndroidIntentHelper.readClipboardText(context)
                                        val found = FormatUtils.extractUrls(clip).firstOrNull()
                                        if (!found.isNullOrBlank()) {
                                            viewModel.onPaste(found)
                                        } else {
                                            pasteOpen = true
                                        }
                                    }
                                },
                            shape = CircleShape,
                            color = surfaceColor.copy(alpha = 0.90f),
                            border = BorderStroke(1.dp, rimColor)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(7.dp)
                                            .clip(CircleShape)
                                            .background(accent)
                                    )
                                    Text(
                                        text = if (hasClip && clipboardSuggestion != null) {
                                            clipboardSuggestion.removePrefix("https://").removePrefix("http://").removePrefix("www.")
                                        } else {
                                            "paste any link · 1,000+ sites"
                                        },
                                        fontFamily = StowMonoFamily,
                                        fontSize = 12.sp,
                                        color = onBg.copy(alpha = if (hasClip) 0.92f else 0.65f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "DIAL →",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = accent
                                )
                            }
                        }

                        // Circular "+" Direct Paste Morph Trigger (44dp Apple HIG hit target)
                        Surface(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .koiPressable {
                                    StowHaptics.tick(view)
                                    pasteOpen = true
                                },
                            shape = CircleShape,
                            color = surfaceColor.copy(alpha = 0.90f),
                            border = BorderStroke(1.dp, rimColor)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.Add,
                                    contentDescription = "Paste custom link",
                                    tint = onBg,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Floating Error Card if extraction failed
            AnimatedVisibility(
                visible = state.error != null,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                state.error?.let { err ->
                    Spacer(modifier = Modifier.height(10.dp))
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
        }

        // 3. Quiet Phase Whisper Pill + Spatial Bottom Water-Line Shelf (`[●●● ↑ N IN POND]` & `[STILL →]`)
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(start = 20.dp, end = 20.dp, bottom = bottomBarPadding),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Phase Whisper Pill directly beneath the Pond Basin
            Surface(
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable(enabled = activeTask != null) { onOpenQueue() },
                shape = CircleShape,
                color = if (isDark) Color(0xFF0E0D0C).copy(alpha = 0.66f) else Color(0xFFF6F1EA).copy(alpha = 0.82f),
                border = KoiMotion.glassBorder(isDark)
            ) {
                Text(
                    text = whisperText,
                    style = TextStyle(
                        fontFamily = StowMonoFamily,
                        fontSize = 11.sp,
                        fontFeatureSettings = "tnum",
                        color = muted
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                )
            }

            // Spatial Bottom Water-Line Shelf (Zero Generic 3-Tab Bottom Bar!)
            val reelItems = remember(libraryState.allItems) {
                libraryState.allItems.filter { it.mediaType == "VIDEO" }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    modifier = Modifier
                        .defaultMinSize(minHeight = 44.dp)
                        .clip(CircleShape)
                        .koiPressable {
                            StowHaptics.tick(view)
                            onOpenLibrary()
                        },
                    shape = CircleShape,
                    color = surfaceColor.copy(alpha = 0.90f),
                    border = KoiMotion.glassBorder(isDark)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 15.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(9.dp)
                    ) {
                        // 3 overlapping colorful poster micro-dots (exact koi_spatial_ux.html touch!)
                        Box(modifier = Modifier.width(30.dp).height(14.dp)) {
                            Box(
                                modifier = Modifier
                                    .size(14.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFFC8461C))
                            )
                            Box(
                                modifier = Modifier
                                    .offset(x = 8.dp)
                                    .size(14.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF4B3886))
                            )
                            Box(
                                modifier = Modifier
                                    .offset(x = 16.dp)
                                    .size(14.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF275E3B))
                            )
                        }
                        Text(
                            text = if (isVaultLocked) "↑ ARCHIVE" else "↑ ${libraryState.totalCount} IN POND",
                            style = MaterialTheme.typography.labelLarge,
                            color = onBg
                        )
                    }
                }

                Surface(
                    modifier = Modifier
                        .defaultMinSize(minHeight = 44.dp)
                        .clip(CircleShape)
                        .koiPressable {
                            StowHaptics.tick(view)
                            if (!isVaultLocked && reelItems.isNotEmpty()) {
                                showStillCinema = true
                            } else {
                                onOpenLibrary()
                            }
                        },
                    shape = CircleShape,
                    color = accent.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, accent.copy(alpha = 0.32f))
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp)
                    ) {
                        Text(
                            text = "STILL →",
                            style = MaterialTheme.typography.labelLarge,
                            color = accent
                        )
                    }
                }
            }
        }

        // 4. Multi-Slide Carousel / Highlight Cherry-Picker Floating Overlay (only when multi-slide candidates exist)
        BackHandler(enabled = state.extractedCandidates.isNotEmpty()) {
            viewModel.dismissExtractedCandidates()
        }
        AnimatedVisibility(
            visible = state.extractedCandidates.isNotEmpty(),
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            val pagerState = rememberPagerState(pageCount = { state.extractedCandidates.size })
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background.copy(alpha = 0.96f))
                    .statusBarsPadding()
                    .navigationBarsPadding()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val totalSlides = state.extractedCandidates.size
                        val currentSlide = if (totalSlides > 0) (pagerState.currentPage + 1).coerceIn(1, totalSlides) else 0
                        Text(
                            text = if (totalSlides > 0) {
                                "SLIDE $currentSlide/$totalSlides · ${state.selectedIndices.size} SELECTED"
                            } else {
                                "0 SLIDES"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = onBg
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (totalSlides > 1) {
                                TextButton(
                                    onClick = {
                                        if (state.selectedIndices.size == totalSlides) {
                                            viewModel.deselectAllCandidates()
                                        } else {
                                            viewModel.selectAllCandidates()
                                        }
                                    }
                                ) {
                                    Text(
                                        text = if (state.selectedIndices.size == totalSlides) "NONE" else "ALL",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = KoiCoral
                                    )
                                }
                            }
                            TextButton(onClick = { viewModel.dismissExtractedCandidates() }) {
                                Text("CLOSE", style = MaterialTheme.typography.labelSmall, color = muted)
                            }
                        }
                    }

                    HorizontalPager(
                        state = pagerState,
                        pageSpacing = 10.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) { index ->
                        val candidate = state.extractedCandidates.getOrNull(index) ?: return@HorizontalPager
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
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = candidate.creatorHandle?.let { "@$it" } ?: candidate.platform.displayName,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = muted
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
                                    .clip(RoundedCornerShape(16.dp))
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
                                        Text("AUDIO", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface)
                                    }
                                }
                                if (!candidate.thumbnailUrl.isNullOrBlank()) {
                                    TextButton(onClick = { viewModel.onDownloadCover(candidate) }) {
                                        Icon(Icons.Default.Image, contentDescription = null, tint = StowVermilion, modifier = Modifier.size(15.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("COVER", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface)
                                    }
                                }
                                if (!candidate.caption.isNullOrBlank()) {
                                    TextButton(onClick = { copyWithSnackbar("Caption", candidate.caption) }) {
                                        Icon(Icons.Default.ContentCopy, contentDescription = null, tint = StowVermilion, modifier = Modifier.size(15.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("CAPTION", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface)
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
                        modifier = Modifier.fillMaxWidth(),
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

    val cinemaReelItems = remember(libraryState.allItems) {
        libraryState.allItems.filter { it.mediaType == "VIDEO" }
    }
    LaunchedEffect(showStillCinema, cinemaReelItems.isEmpty()) {
        if (showStillCinema && cinemaReelItems.isEmpty()) {
            showStillCinema = false
        }
    }
    if (showStillCinema && cinemaReelItems.isNotEmpty()) {
        OfflineReelFeedDialog(
            videos = cinemaReelItems,
            initialIndex = 0,
            onBeamQr = { item -> quickQrItem = item },
            onPlayAudio = { item -> onPlayAudio(item) },
            onDismiss = { showStillCinema = false }
        )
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
            title = { Text("Already in Pond", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface) },
            text = {
                Text(
                    text = "This post is already saved in your Koi pond. Catch another copy?",
                    style = MaterialTheme.typography.bodyMedium,
                    color = muted
                )
            },
            confirmButton = {
                Button(
                    onClick = { viewModel.onDownload(force = true) },
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accent,
                        contentColor = onAccent
                    ),
                    elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp)
                ) {
                    Text("CATCH AGAIN", style = MaterialTheme.typography.labelSmall)
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.dismissDuplicatePrompt() }) {
                    Text("CANCEL", color = muted, style = MaterialTheme.typography.labelSmall)
                }
            },
            shape = RoundedCornerShape(24.dp)
        )
    }
}

internal fun formatAppError(err: AppError): String = AppErrorMapper.toUserMessage(err)

internal fun formatBytes(bytes: Long): String = FormatUtils.formatBytes(bytes)
