package io.github.omkarspace.koi.ui.library

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Label
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlayCircleFilled
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Sort
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import io.github.omkarspace.koi.KoiApplication
import io.github.omkarspace.koi.core.util.AndroidIntentHelper
import io.github.omkarspace.koi.core.util.FormatUtils
import io.github.omkarspace.koi.core.util.StowHaptics
import io.github.omkarspace.koi.data.engine.ShareReadyPreset
import io.github.omkarspace.koi.data.local.DownloadedMediaEntity
import io.github.omkarspace.koi.ui.components.KoiMotion
import io.github.omkarspace.koi.ui.components.LanShareDialog
import io.github.omkarspace.koi.ui.components.MediaPreviewDialog
import io.github.omkarspace.koi.ui.components.OfflineReelFeedDialog
import io.github.omkarspace.koi.ui.components.StowCanvasHeader
import io.github.omkarspace.koi.ui.components.StowDarkBlock
import io.github.omkarspace.koi.ui.components.StowLavenderBadge
import io.github.omkarspace.koi.ui.components.StowTactileBackground
import io.github.omkarspace.koi.ui.components.koiPressable
import io.github.omkarspace.koi.ui.home.formatBytes
import io.github.omkarspace.koi.ui.library.components.LibrarySelectionBar
import io.github.omkarspace.koi.ui.library.components.LibraryStorageBreakdownBar
import io.github.omkarspace.koi.ui.theme.ErrorRedDark
import io.github.omkarspace.koi.ui.theme.KoiCoral
import io.github.omkarspace.koi.ui.theme.KoiEditorialSerif
import io.github.omkarspace.koi.ui.theme.KoiQuoteSerifStyle
import io.github.omkarspace.koi.ui.theme.StowInkMutedOnDark
import io.github.omkarspace.koi.ui.theme.StowInkOnDark
import io.github.omkarspace.koi.ui.theme.StowLavender
import io.github.omkarspace.koi.ui.theme.StowOnVermilion
import io.github.omkarspace.koi.ui.theme.StowPineDark
import io.github.omkarspace.koi.ui.theme.StowPineElevated
import io.github.omkarspace.koi.ui.theme.StowPineMuted
import io.github.omkarspace.koi.ui.theme.SuccessGreenDark
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(
    viewModel: LibraryViewModel,
    snackbarHostState: SnackbarHostState,
    onRedownloadUrl: (String) -> Unit = {},
    onBackToPond: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
    onPlayAudio: ((DownloadedMediaEntity) -> Unit)? = null,
    bottomBarPadding: Dp = 112.dp
) {
    val state by viewModel.uiState.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()
    val pendingDeleteIds by viewModel.pendingDeleteIds.collectAsState()
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val rootView = LocalView.current
    val scope = rememberCoroutineScope()

    var previewItem by remember { mutableStateOf<DownloadedMediaEntity?>(null) }
    var previewStartMs by remember { mutableStateOf(0L) }
    var actionSheetItem by remember { mutableStateOf<DownloadedMediaEntity?>(null) }
    var itemToTag by remember { mutableStateOf<DownloadedMediaEntity?>(null) }
    var lanShareItem by remember { mutableStateOf<DownloadedMediaEntity?>(null) }
    var showOfflineFeed by remember { mutableStateOf(false) }
    var processingLabel by remember { mutableStateOf<String?>(null) }
    var showBulkDeleteConfirm by remember { mutableStateOf(false) }
    var showSortMenu by remember { mutableStateOf(false) }
    var isRefreshing by remember { mutableStateOf(false) }
    var activePosterIdx by remember { mutableIntStateOf(0) }
    val appContainer = remember(context) { (context.applicationContext as KoiApplication).container }

    val visibleItems = remember(state.items, pendingDeleteIds) {
        state.items.filterNot { pendingDeleteIds.contains(it.id) }
    }
    val inSelectionMode = state.selectedIds.isNotEmpty()
    val smartPlatforms = state.availablePlatforms

    BackHandler(enabled = inSelectionMode) {
        viewModel.clearSelection()
    }

    fun deleteWithUndo(item: DownloadedMediaEntity) {
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        viewModel.scheduleDeleteWithUndo(item)
        scope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            val label = item.title.ifBlank { item.fileName }.take(28)
            val result = snackbarHostState.showSnackbar(
                message = "Removed $label",
                actionLabel = "Undo",
                duration = SnackbarDuration.Short
            )
            if (result == SnackbarResult.ActionPerformed) {
                viewModel.undoScheduledDelete(item.id)
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                isRefreshing = true
                viewModel.pruneStaleEntries()
                scope.launch {
                    delay(550L)
                    isRefreshing = false
                }
            },
            modifier = Modifier.fillMaxSize()
        ) {
            LazyVerticalStaggeredGrid(
                columns = StaggeredGridCells.Adaptive(minSize = 156.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
                verticalItemSpacing = 12.dp,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(top = 16.dp, bottom = bottomBarPadding + 28.dp)
            ) {
                // Lightweight Canvas-Direct Header (or Selection Bar)
                item(span = StaggeredGridItemSpan.FullLine) {
                    if (inSelectionMode) {
                        LibrarySelectionBar(
                            selectedCount = state.selectedIds.size,
                            onCancel = { viewModel.clearSelection() },
                            onSelectAll = { viewModel.selectAllVisible() },
                            onShareSelected = {
                                val uris = viewModel.getSelectedItems()
                                    .filterNot { pendingDeleteIds.contains(it.id) }
                                    .map { it.mediaStoreUri }
                                AndroidIntentHelper.shareMultipleMedia(context, uris)
                            },
                            onDeleteSelected = { showBulkDeleteConfirm = true }
                        )
                    } else {
                        // Quiet Koi Spatial Archive Top Bar ("↓ POND" · "Archive" · "BEAM")
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 2.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 44.dp)
                                    .clip(CircleShape)
                                    .koiPressable {
                                        StowHaptics.tick(rootView)
                                        onBackToPond()
                                    }
                                    .padding(horizontal = 10.dp, vertical = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "↓ POND",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = "Archive",
                                fontFamily = KoiEditorialSerif,
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            val beamTarget = visibleItems.getOrNull(activePosterIdx) ?: visibleItems.firstOrNull()
                            Box(
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 44.dp)
                                    .clip(CircleShape)
                                    .koiPressable {
                                        StowHaptics.tick(rootView)
                                        if (beamTarget != null) lanShareItem = beamTarget else onOpenSettings()
                                    }
                                    .padding(horizontal = 10.dp, vertical = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = if (beamTarget != null) "BEAM" else "SETTINGS",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }

                // 1:1 MUBI Expanding Accordion 3:4 Editorial Poster Fan (matches koi_spatial_ux.html!)
                if (!inSelectionMode && searchQuery.isBlank() && visibleItems.isNotEmpty()) {
                    item(span = StaggeredGridItemSpan.FullLine) {
                        val fanItems = remember(visibleItems) { visibleItems.take(3) }
                        val clampedIdx = activePosterIdx.coerceIn(0, fanItems.lastIndex)
                        val activePoster = fanItems[clampedIdx]
                        val fallbackGradients = remember {
                            listOf(
                                listOf(Color(0xFFBA3B17), Color(0xFF4A180D), Color(0xFF150E0C)),
                                listOf(Color(0xFF4B3886), Color(0xFF1F183B), Color(0xFF0E0C18)),
                                listOf(Color(0xFF275E3B), Color(0xFF132C1D), Color(0xFF0B140E))
                            )
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(252.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                fanItems.forEachIndexed { idx, poster ->
                                    val isExpanded = idx == clampedIdx
                                    val animatedWeight by animateFloatAsState(
                                        targetValue = if (isExpanded) 3.4f else 0.85f,
                                        animationSpec = KoiMotion.FluidFloatSpring,
                                        label = "poster_w_$idx"
                                    )
                                    val isAudioPoster = poster.mediaType == "AUDIO"
                                    val isVideoPoster = poster.mediaType == "VIDEO"

                                    Surface(
                                        modifier = Modifier
                                            .weight(animatedWeight)
                                            .fillMaxSize()
                                            .clip(RoundedCornerShape(26.dp))
                                            .koiPressable(pressedScale = 0.98f, pressedAlpha = 0.95f) {
                                                StowHaptics.tick(rootView)
                                                if (!isExpanded) {
                                                    activePosterIdx = idx
                                                } else if (isAudioPoster && onPlayAudio != null) {
                                                    onPlayAudio(poster)
                                                } else {
                                                    previewStartMs = 0L
                                                    previewItem = poster
                                                }
                                            },
                                        shape = RoundedCornerShape(26.dp),
                                        color = StowPineElevated,
                                        shadowElevation = if (isExpanded) 12.dp else 4.dp
                                    ) {
                                        Box(modifier = Modifier.fillMaxSize()) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .background(Brush.verticalGradient(fallbackGradients[idx % fallbackGradients.size]))
                                            )
                                            if (!isAudioPoster) {
                                                AsyncImage(
                                                    model = Uri.parse(poster.mediaStoreUri),
                                                    contentDescription = poster.title,
                                                    modifier = Modifier.fillMaxSize(),
                                                    contentScale = ContentScale.Crop,
                                                    alpha = if (isExpanded) 1f else 0.62f
                                                )
                                            }
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .background(
                                                        Brush.verticalGradient(
                                                            listOf(
                                                                Color.Black.copy(alpha = if (isExpanded) 0.15f else 0.38f),
                                                                Color.Black.copy(alpha = if (isExpanded) 0.22f else 0.45f),
                                                                Color.Black.copy(alpha = if (isExpanded) 0.90f else 0.72f)
                                                            )
                                                        )
                                                    )
                                            )

                                            // Top badge or dimmed strip indicator dot
                                            if (isExpanded) {
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .align(Alignment.TopCenter)
                                                        .padding(14.dp),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    val tagText = poster.tag.takeIf { it.isNotBlank() }?.let { "#${it.removePrefix("#")}" }
                                                        ?: poster.platform.ifBlank { "POND" }.uppercase()
                                                    Surface(shape = CircleShape, color = Color.Black.copy(alpha = 0.48f)) {
                                                        Text(
                                                            text = tagText,
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = Color.White,
                                                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                                        )
                                                    }
                                                    val tsText = when {
                                                        poster.durationSec > 0 -> formatDuration(poster.durationSec)
                                                        isAudioPoster -> "AUDIO"
                                                        isVideoPoster -> "REEL"
                                                        else -> "STILL"
                                                    }
                                                    Text(
                                                        text = tsText,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = Color.White
                                                    )
                                                }

                                                Column(
                                                    modifier = Modifier
                                                        .align(Alignment.BottomStart)
                                                        .padding(16.dp)
                                                ) {
                                                    Text(
                                                        text = poster.title.ifBlank { poster.fileName.substringBeforeLast('.') },
                                                        fontFamily = KoiEditorialSerif,
                                                        style = MaterialTheme.typography.titleLarge,
                                                        color = Color.White,
                                                        maxLines = 2,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    Spacer(modifier = Modifier.height(3.dp))
                                                    val subLine = listOfNotNull(
                                                        poster.creatorHandle.takeIf { it.isNotBlank() }?.let { "@${it.removePrefix("@")}" },
                                                        formatBytes(poster.fileSizeBytes)
                                                    ).joinToString(" · ")
                                                    Text(
                                                        text = subLine,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = Color.White.copy(alpha = 0.80f),
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            } else {
                                                Box(
                                                    modifier = Modifier
                                                        .align(Alignment.TopCenter)
                                                        .padding(top = 16.dp)
                                                        .size(8.dp)
                                                        .clip(CircleShape)
                                                        .background(Color.White.copy(alpha = 0.72f))
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            // Spoken Moment Filmstrip Preview Card for the Active Expanded Poster (when captions exist!)
                            val activeCue = remember(activePoster.id, activePoster.transcriptCuesJson) {
                                io.github.omkarspace.koi.util.TranscriptParser.decodeCues(activePoster.transcriptCuesJson).firstOrNull()
                            }
                            if (activeCue != null) {
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(26.dp))
                                        .clickable {
                                            StowHaptics.snap(rootView)
                                            previewStartMs = activeCue.startSec * 1000L
                                            previewItem = activePoster
                                        },
                                    shape = RoundedCornerShape(26.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                                ) {
                                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "SPOKEN MOMENT · INDEXED",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primary) {
                                                Text(
                                                    text = "JUMP ${formatDuration(activeCue.startSec)}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onPrimary,
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                                )
                                            }
                                        }
                                        Text(
                                            text = "“${activeCue.text}”",
                                            style = KoiQuoteSerifStyle,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (state.totalCount > 0 && state.totalSizeBytes > 0L) {
                    item(span = StaggeredGridItemSpan.FullLine) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            LibraryStorageBreakdownBar(
                                totalSizeBytes = state.totalSizeBytes,
                                videoSizeBytes = state.videoSizeBytes,
                                audioSizeBytes = state.audioSizeBytes,
                                imageSizeBytes = state.imageSizeBytes
                            )
                            if (state.videoCount > 0) {
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable {
                                            StowHaptics.snap(rootView)
                                            showOfflineFeed = true
                                        },
                                    shape = RoundedCornerShape(14.dp),
                                    color = StowPineDark,
                                    border = BorderStroke(1.dp, StowLavender.copy(alpha = 0.55f))
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 14.dp, vertical = 10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.PlayCircleFilled,
                                                contentDescription = null,
                                                tint = StowLavender,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Text(
                                                text = "OFFLINE SWIPE FEED · ${state.videoCount} VIDEOS",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = StowInkOnDark
                                            )
                                        }
                                        Text(
                                            text = "WATCH →",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = StowLavender
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (state.totalCount > 0) {
                    item(span = StaggeredGridItemSpan.FullLine) {
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = searchQuery,
                                onValueChange = { viewModel.setSearchQuery(it) },
                                placeholder = {
                                    Text(
                                        text = "Search title, @creator, tag, or spoken words...",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.55f)
                                    )
                                },
                                leadingIcon = {
                                    Icon(Icons.Default.Search, contentDescription = null, tint = MaterialTheme.colorScheme.onBackground, modifier = Modifier.size(18.dp))
                                },
                                trailingIcon = {
                                    if (searchQuery.isNotEmpty()) {
                                        IconButton(onClick = { viewModel.setSearchQuery("") }) {
                                            Icon(Icons.Default.Clear, contentDescription = "Clear", modifier = Modifier.size(18.dp))
                                        }
                                    }
                                },
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(14.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedTextColor = MaterialTheme.colorScheme.onBackground,
                                    unfocusedTextColor = MaterialTheme.colorScheme.onBackground,
                                    focusedBorderColor = StowPineDark,
                                    unfocusedBorderColor = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.18f),
                                    focusedContainerColor = Color.Transparent,
                                    unfocusedContainerColor = Color.Transparent
                                )
                            )

                            Box {
                                Surface(shape = RoundedCornerShape(14.dp), color = StowPineDark) {
                                    IconButton(onClick = { showSortMenu = true }) {
                                        Icon(Icons.Default.Sort, contentDescription = "Sort", tint = StowLavender)
                                    }
                                }
                                DropdownMenu(expanded = showSortMenu, onDismissRequest = { showSortMenu = false }) {
                                    listOf(
                                        "NEWEST" to "Newest first",
                                        "OLDEST" to "Oldest first",
                                        "LARGEST" to "Largest file",
                                        "DURATION" to "Longest duration",
                                        "PLATFORM" to "Platform A–Z",
                                        "CREATOR" to "Creator A–Z"
                                    ).forEach { (key, label) ->
                                        DropdownMenuItem(
                                            text = { Text(if (state.sortBy == key) "• $label" else label) },
                                            onClick = {
                                                viewModel.setSortBy(key)
                                                showSortMenu = false
                                            }
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        val chipColors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = StowPineDark,
                            selectedLabelColor = StowLavender,
                            containerColor = Color.Transparent,
                            labelColor = MaterialTheme.colorScheme.onBackground
                        )

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(
                                "ALL" to "ALL (${state.totalCount})",
                                "VIDEO" to "VIDEOS (${state.videoCount})",
                                "AUDIO" to "MUSIC (${state.audioCount})",
                                "IMAGE" to "PHOTOS (${state.imageCount})",
                                "FAVORITES" to "FAVS (${state.favoriteCount})"
                            ).forEach { (type, label) ->
                                FilterChip(
                                    selected = state.filterType == type,
                                    onClick = {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        viewModel.setFilter(type)
                                    },
                                    label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                                    shape = RoundedCornerShape(10.dp),
                                    colors = chipColors,
                                    border = FilterChipDefaults.filterChipBorder(
                                        enabled = true,
                                        selected = state.filterType == type,
                                        borderColor = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.18f)
                                    )
                                )
                            }
                            // Smart Platform Auto-Collections (independent of text search)
                            smartPlatforms.forEach { (plat, count) ->
                                val isPlatActive = state.selectedPlatform.equals(plat, ignoreCase = true)
                                FilterChip(
                                    selected = isPlatActive,
                                    onClick = {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        viewModel.setPlatformFilter(plat)
                                    },
                                    label = { Text("$plat ($count)", style = MaterialTheme.typography.labelSmall) },
                                    shape = RoundedCornerShape(10.dp),
                                    colors = chipColors,
                                    border = FilterChipDefaults.filterChipBorder(
                                        enabled = true,
                                        selected = isPlatActive,
                                        borderColor = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.18f)
                                    )
                                )
                            }
                        }

                        if (state.availableTags.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                state.availableTags.forEach { tag ->
                                    FilterChip(
                                        selected = state.selectedTag == tag,
                                        onClick = { viewModel.setSelectedTag(tag) },
                                        label = { Text("#$tag", style = MaterialTheme.typography.labelSmall) },
                                        shape = RoundedCornerShape(8.dp),
                                        colors = chipColors
                                    )
                                }
                            }
                        }
                    }
                }
            }

                // Editorial Spoken Moment Transcript Cards (when searching spoken dialogue)
                if (searchQuery.isNotBlank() && state.transcriptMatches.isNotEmpty()) {
                    item(span = StaggeredGridItemSpan.FullLine) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "SPOKEN MOMENTS (${state.transcriptMatches.size})",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                            visibleItems.mapNotNull { item ->
                                state.transcriptMatches[item.id]?.let { match -> item to match }
                            }.take(3).forEach { (item, match) ->
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(20.dp))
                                        .clickable {
                                            StowHaptics.snap(rootView)
                                            previewStartMs = match.startSec * 1000L
                                            previewItem = item
                                        },
                                    shape = RoundedCornerShape(20.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.48f))
                                ) {
                                    Column(modifier = Modifier.padding(14.dp)) {
                                        Text(
                                            text = "“${match.snippet}”",
                                            style = KoiQuoteSerifStyle,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Spacer(modifier = Modifier.height(10.dp))
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = item.title.ifBlank { item.fileName.substringBeforeLast('.') },
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Surface(
                                                shape = CircleShape,
                                                color = MaterialTheme.colorScheme.primary
                                            ) {
                                                Text(
                                                    text = "JUMP ${match.formattedTime}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onPrimary,
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

            if (visibleItems.isEmpty()) {
                item(span = StaggeredGridItemSpan.FullLine) {
                    StowDarkBlock(modifier = Modifier.padding(top = 6.dp)) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 32.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = StowLavender,
                                modifier = Modifier.size(54.dp)
                            ) {
                                Icon(Icons.Default.FolderOpen, contentDescription = null, tint = StowPineDark, modifier = Modifier.padding(14.dp))
                            }
                            Spacer(modifier = Modifier.height(14.dp))
                            Text(
                                text = if (state.totalCount == 0) "Still water — nothing caught yet." else "No matching catches.",
                                style = MaterialTheme.typography.titleLarge,
                                color = StowInkOnDark
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = if (state.totalCount == 0) {
                                    "Drop a link in the Pond tab or share from any app."
                                } else {
                                    "Try clearing your search or switching filters."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = StowInkMutedOnDark,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            } else {
                items(visibleItems, key = { it.id }) { item ->
                    val isVideo = item.mediaType == "VIDEO"
                    val isAudio = item.mediaType == "AUDIO"
                    val isSelected = state.selectedIds.contains(item.id)
                    val isMissing = state.missingFileIds.contains(item.id)
                    val tileAspectRatio = when {
                        isAudio -> 1f // Square album-art cover
                        isVideo && (item.platform.contains("YOUTUBE", true) ||
                            item.platform.contains("VIMEO", true) ||
                            item.platform.contains("TWITCH", true)) &&
                            !item.sourceUrl.contains("/shorts/", true) -> 16f / 10f // Cinematic landscape
                        else -> 4f / 5f // Tall editorial Reels / Shorts / Photos
                    }

                    // Aspect-Ratio-Aware Masonry Vault Tile
                    Surface(
                        modifier = Modifier
                            .animateItem()
                            .fillMaxWidth()
                            .aspectRatio(tileAspectRatio)
                            .combinedClickable(
                                onClick = {
                                    if (inSelectionMode) {
                                        viewModel.toggleSelect(item.id)
                                    } else if (isMissing) {
                                        if (item.sourceUrl.isNotBlank()) {
                                            onRedownloadUrl(item.sourceUrl)
                                        } else {
                                            scope.launch { snackbarHostState.showSnackbar("File removed from device (no source link)") }
                                        }
                                    } else if (isAudio && onPlayAudio != null) {
                                        onPlayAudio(item)
                                    } else {
                                        previewStartMs = (state.transcriptMatches[item.id]?.startSec ?: 0) * 1000L
                                        previewItem = item
                                    }
                                },
                                onLongClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    viewModel.toggleSelect(item.id)
                                }
                            ),
                        shape = RoundedCornerShape(18.dp),
                        color = StowPineElevated,
                        border = if (isSelected) BorderStroke(2.5.dp, StowLavender) else null
                    ) {
                        Box(modifier = Modifier.fillMaxSize()) {
                            if (isAudio) {
                                Icon(
                                    imageVector = Icons.Default.AudioFile,
                                    contentDescription = item.title,
                                    tint = StowLavender,
                                    modifier = Modifier
                                        .size(44.dp)
                                        .align(Alignment.Center)
                                )
                            } else {
                                AsyncImage(
                                    model = Uri.parse(item.mediaStoreUri),
                                    contentDescription = item.title.ifBlank { item.fileName },
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = ContentScale.Crop
                                )
                                if (isVideo) {
                                    Surface(
                                        shape = CircleShape,
                                        color = StowPineDark.copy(alpha = 0.65f),
                                        modifier = Modifier
                                            .size(34.dp)
                                            .align(Alignment.Center)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.PlayArrow,
                                            contentDescription = null,
                                            tint = StowLavender,
                                            modifier = Modifier.padding(7.dp)
                                        )
                                    }
                                }
                            }

                            // Bottom dark gradient scrim
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(104.dp)
                                    .align(Alignment.BottomCenter)
                                    .background(
                                        Brush.verticalGradient(
                                            colors = listOf(Color.Transparent, StowPineDark.copy(alpha = 0.94f))
                                        )
                                    )
                            )

                            // Top-left: opens sleek Stow Swiss Action Bottom Sheet
                            IconButton(
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    actionSheetItem = item
                                },
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .padding(6.dp)
                                    .size(28.dp)
                                    .background(StowPineDark.copy(alpha = 0.62f), CircleShape)
                            ) {
                                Icon(
                                    imageVector = if (item.isFavorite) Icons.Filled.Star else Icons.Default.MoreVert,
                                    contentDescription = "Options",
                                    tint = if (item.isFavorite) StowLavender else StowInkOnDark,
                                    modifier = Modifier.size(15.dp)
                                )
                            }

                            // Top-right: Duration / Type badge or Selected check
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = "Selected",
                                    tint = StowLavender,
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(8.dp)
                                        .size(22.dp)
                                )
                            } else {
                                val badgeText = when {
                                    isMissing -> "RE-DOWNLOAD"
                                    item.durationSec > 0 -> formatDuration(item.durationSec)
                                    isAudio -> "AUDIO"
                                    isVideo -> "VIDEO"
                                    else -> "PHOTO"
                                }
                                Surface(
                                    shape = RoundedCornerShape(7.dp),
                                    color = if (isMissing) ErrorRedDark else StowPineDark.copy(alpha = 0.78f),
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(8.dp)
                                ) {
                                    Text(
                                        text = badgeText,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = StowInkOnDark,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                                    )
                                }
                            }

                            // Bottom Scrim Text: Real Title + Creator · Size
                            Column(
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .fillMaxWidth()
                                    .padding(horizontal = 11.dp, vertical = 10.dp)
                            ) {
                                val displayTitle = item.title.takeIf { it.isNotBlank() }
                                    ?: item.fileName.substringBeforeLast('.')
                                Text(
                                    text = displayTitle,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = StowInkOnDark,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                val sub = listOfNotNull(
                                    item.creatorHandle.takeIf { it.isNotBlank() }?.let { "@$it" },
                                    formatBytes(item.fileSizeBytes)
                                ).joinToString(" · ")
                                Text(
                                    text = sub,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = StowInkMutedOnDark,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                state.transcriptMatches[item.id]?.let { match ->
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = StowLavender.copy(alpha = 0.2f),
                                        border = BorderStroke(1.dp, StowLavender.copy(alpha = 0.7f))
                                    ) {
                                        Text(
                                            text = "⏱ ${match.formattedTime} · ${match.snippet}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = StowLavender,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    }

    // Modern Stow Swiss Media Action Bottom Sheet (replaces plain DropdownMenu)
    actionSheetItem?.let { item ->
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val isVideo = item.mediaType == "VIDEO"
        val isAudio = item.mediaType == "AUDIO"
        ModalBottomSheet(
            onDismissRequest = { actionSheetItem = null },
            sheetState = sheetState,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            containerColor = StowPineDark
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 22.dp, vertical = 8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StowLavenderBadge(text = item.platform.ifBlank { item.mediaType })
                    Text(
                        text = formatBytes(item.fileSizeBytes),
                        style = MaterialTheme.typography.labelSmall,
                        color = StowInkMutedOnDark
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = item.title.ifBlank { item.fileName },
                    style = MaterialTheme.typography.titleLarge,
                    color = StowInkOnDark,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (item.creatorHandle.isNotBlank()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "@${item.creatorHandle}",
                        style = MaterialTheme.typography.bodySmall,
                        color = StowInkMutedOnDark
                    )
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 14.dp), color = StowPineMuted)

                ActionSheetRow(
                    icon = if (item.isFavorite) Icons.Filled.Star else Icons.Outlined.StarBorder,
                    label = if (item.isFavorite) "Remove from Favorites" else "Add to Favorites",
                    tint = StowLavender,
                    onClick = {
                        viewModel.toggleFavorite(item)
                        actionSheetItem = null
                    }
                )
                ActionSheetRow(
                    icon = Icons.Default.Label,
                    label = if (item.tag.isBlank()) "Add collection tag" else "Edit tag (#${item.tag})",
                    onClick = {
                        actionSheetItem = null
                        itemToTag = item
                    }
                )
                if (item.caption.isNotBlank()) {
                    ActionSheetRow(
                        icon = Icons.Default.ContentCopy,
                        label = "Copy caption",
                        onClick = {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            cm?.setPrimaryClip(ClipData.newPlainText("Caption", item.caption))
                            actionSheetItem = null
                            scope.launch { snackbarHostState.showSnackbar("Caption copied") }
                        }
                    )
                }
                ActionSheetRow(
                    icon = Icons.Default.Share,
                    label = "Send to PC (Wi-Fi QR · Local LAN)",
                    tint = StowLavender,
                    onClick = {
                        actionSheetItem = null
                        lanShareItem = item
                    }
                )
                if (isVideo && onPlayAudio != null) {
                    ActionSheetRow(
                        icon = Icons.Default.PlayCircleFilled,
                        label = "Listen in background (Podcast Mini-Player)",
                        onClick = {
                            actionSheetItem = null
                            onPlayAudio(item)
                        }
                    )
                }
                if (isVideo) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "SHARE-READY FFMPEG TOOLS (100% OFFLINE)",
                        style = MaterialTheme.typography.labelSmall,
                        color = StowInkMutedOnDark,
                        modifier = Modifier.padding(vertical = 4.dp)
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(ShareReadyPreset.DISCORD_10MB, ShareReadyPreset.WHATSAPP_16MB).forEach { preset ->
                            OutlinedButton(
                                onClick = {
                                    actionSheetItem = null
                                    processingLabel = preset.label
                                    scope.launch {
                                        val res = appContainer.mediaProcessor.processLocalMedia(
                                            sourceUri = item.mediaStoreUri,
                                            baseTitle = item.title.ifBlank { item.fileName },
                                            preset = preset,
                                            durationSecHint = item.durationSec
                                        )
                                        processingLabel = null
                                        if (res.isSuccess) {
                                            appContainer.mediaProcessor.shareProcessedOutput(res.getOrThrow())
                                        } else {
                                            snackbarHostState.showSnackbar(res.exceptionOrNull()?.message ?: "Processing failed")
                                        }
                                    }
                                },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, StowPineMuted)
                            ) {
                                Text(preset.badge, style = MaterialTheme.typography.labelSmall, color = StowInkOnDark)
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(ShareReadyPreset.CLIP_TO_GIF, ShareReadyPreset.CLEAN_SHARE).forEach { preset ->
                            OutlinedButton(
                                onClick = {
                                    actionSheetItem = null
                                    processingLabel = preset.label
                                    scope.launch {
                                        val res = appContainer.mediaProcessor.processLocalMedia(
                                            sourceUri = item.mediaStoreUri,
                                            baseTitle = item.title.ifBlank { item.fileName },
                                            preset = preset,
                                            durationSecHint = item.durationSec
                                        )
                                        processingLabel = null
                                        if (res.isSuccess) {
                                            appContainer.mediaProcessor.shareProcessedOutput(res.getOrThrow())
                                        } else {
                                            snackbarHostState.showSnackbar(res.exceptionOrNull()?.message ?: "Processing failed")
                                        }
                                    }
                                },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, StowPineMuted)
                            ) {
                                Text(
                                    if (preset == ShareReadyPreset.CLIP_TO_GIF) "TO GIF" else "STRIP META",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = StowInkOnDark
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                }
                ActionSheetRow(
                    icon = Icons.Default.Share,
                    label = "Share media",
                    onClick = {
                        actionSheetItem = null
                        try {
                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                type = when {
                                    isVideo -> "video/*"
                                    isAudio -> "audio/*"
                                    else -> "image/*"
                                }
                                putExtra(Intent.EXTRA_STREAM, Uri.parse(item.mediaStoreUri))
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            context.startActivity(Intent.createChooser(shareIntent, "Share Media"))
                        } catch (_: Exception) {}
                    }
                )
                if (item.sourceUrl.startsWith("http")) {
                    ActionSheetRow(
                        icon = Icons.Default.Download,
                        label = "Re-download from source",
                        onClick = {
                            actionSheetItem = null
                            onRedownloadUrl(item.sourceUrl)
                        }
                    )
                    ActionSheetRow(
                        icon = Icons.Default.OpenInNew,
                        label = "Open original link",
                        onClick = {
                            actionSheetItem = null
                            try {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(item.sourceUrl)))
                            } catch (_: Exception) {}
                        }
                    )
                }
                ActionSheetRow(
                    icon = Icons.Default.Delete,
                    label = "Delete from device",
                    tint = ErrorRedDark,
                    onClick = {
                        actionSheetItem = null
                        deleteWithUndo(item)
                    }
                )
                Spacer(modifier = Modifier.height(14.dp))
            }
        }
    }

    previewItem?.let { item ->
        val currentIdx = visibleItems.indexOfFirst { it.id == item.id }
        val prevItem = if (currentIdx > 0) visibleItems[currentIdx - 1] else null
        val nextItem = if (currentIdx in 0 until visibleItems.lastIndex) visibleItems[currentIdx + 1] else null
        val posLabel = if (currentIdx >= 0 && visibleItems.size > 1) "${currentIdx + 1} / ${visibleItems.size}" else null
        MediaPreviewDialog(
            mediaUriOrUrl = item.mediaStoreUri,
            isVideo = item.mediaType == "VIDEO",
            isAudio = item.mediaType == "AUDIO",
            title = item.title.ifBlank { item.fileName },
            initialPositionMs = previewStartMs,
            positionLabel = posLabel,
            onPrevious = prevItem?.let {
                {
                    previewStartMs = 0L
                    previewItem = it
                }
            },
            onNext = nextItem?.let {
                {
                    previewStartMs = 0L
                    previewItem = it
                }
            },
            onDismiss = {
                previewStartMs = 0L
                previewItem = null
            }
        )
    }

    if (showOfflineFeed) {
        val offlineVideos = remember(visibleItems) {
            visibleItems.filter { it.mediaType == "VIDEO" && it.mediaStoreUri.isNotBlank() }
        }
        val activePondLabel = state.selectedTag?.let { "#${it.removePrefix("#")}" }
            ?: state.selectedPlatform?.uppercase()
        OfflineReelFeedDialog(
            videos = offlineVideos,
            pondLabel = activePondLabel,
            onBeamQr = { item -> lanShareItem = item },
            onPlayAudio = onPlayAudio,
            onDismiss = { showOfflineFeed = false }
        )
    }

    lanShareItem?.let { item ->
        LanShareDialog(
            item = item,
            lanShareServer = appContainer.lanShareServer,
            onCopied = {
                scope.launch { snackbarHostState.showSnackbar("Copied local Wi-Fi URL") }
            },
            onDismiss = { lanShareItem = null }
        )
    }

    processingLabel?.let { label ->
        AlertDialog(
            onDismissRequest = {},
            containerColor = StowPineDark,
            title = { Text("Processing on-device", style = MaterialTheme.typography.titleLarge, color = StowInkOnDark) },
            text = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    androidx.compose.material3.CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                        color = StowLavender
                    )
                    Text(label, style = MaterialTheme.typography.bodyMedium, color = StowInkMutedOnDark)
                }
            },
            confirmButton = {},
            shape = RoundedCornerShape(22.dp)
        )
    }

    itemToTag?.let { item ->
        var tagInput by remember(item.id) { mutableStateOf(item.tag) }
        AlertDialog(
            onDismissRequest = { itemToTag = null },
            containerColor = StowPineDark,
            title = { Text("Collection tag", style = MaterialTheme.typography.titleLarge, color = StowInkOnDark) },
            text = {
                OutlinedTextField(
                    value = tagInput,
                    onValueChange = { tagInput = it },
                    placeholder = { Text("Design, Recipes, Workouts", color = StowInkMutedOnDark) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = StowInkOnDark,
                        unfocusedTextColor = StowInkOnDark,
                        focusedBorderColor = StowLavender,
                        unfocusedBorderColor = StowPineMuted
                    )
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.setTag(item, tagInput)
                        itemToTag = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = StowLavender, contentColor = StowOnVermilion),
                    shape = RoundedCornerShape(10.dp),
                    elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp)
                ) {
                    Text("SAVE", style = MaterialTheme.typography.labelSmall)
                }
            },
            dismissButton = {
                TextButton(onClick = { itemToTag = null }) {
                    Text("CANCEL", color = StowInkMutedOnDark, style = MaterialTheme.typography.labelSmall)
                }
            },
            shape = RoundedCornerShape(22.dp)
        )
    }

    if (showBulkDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showBulkDeleteConfirm = false },
            containerColor = StowPineDark,
            title = { Text("Delete ${state.selectedIds.size} items?", style = MaterialTheme.typography.titleLarge, color = StowInkOnDark) },
            text = {
                Text(
                    text = "Selected files will be removed from your gallery and library.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = StowInkMutedOnDark
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteSelected()
                        showBulkDeleteConfirm = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ErrorRedDark, contentColor = StowPineDark),
                    shape = RoundedCornerShape(10.dp),
                    elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp)
                ) {
                    Text("DELETE ALL", style = MaterialTheme.typography.labelSmall)
                }
            },
            dismissButton = {
                TextButton(onClick = { showBulkDeleteConfirm = false }) {
                    Text("CANCEL", color = StowInkMutedOnDark, style = MaterialTheme.typography.labelSmall)
                }
            },
            shape = RoundedCornerShape(22.dp)
        )
    }
}

@Composable
private fun ActionSheetRow(
    icon: ImageVector,
    label: String,
    tint: Color = StowInkOnDark,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
        Spacer(modifier = Modifier.width(14.dp))
        Text(text = label, style = MaterialTheme.typography.titleMedium, color = tint)
    }
}

private fun formatDuration(seconds: Int): String = FormatUtils.formatDurationSec(seconds)
