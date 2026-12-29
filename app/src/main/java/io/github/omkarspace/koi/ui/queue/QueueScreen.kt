package io.github.omkarspace.koi.ui.queue

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.omkarspace.koi.core.util.AndroidIntentHelper
import io.github.omkarspace.koi.core.util.StowHaptics
import io.github.omkarspace.koi.data.engine.QueueTask
import io.github.omkarspace.koi.data.engine.QueueTaskStatus
import io.github.omkarspace.koi.domain.model.MediaType
import io.github.omkarspace.koi.ui.components.KoiMotion
import io.github.omkarspace.koi.ui.components.StowCanvasHeader
import io.github.omkarspace.koi.ui.components.StowDarkBlock
import io.github.omkarspace.koi.ui.components.StowTactileBackground
import io.github.omkarspace.koi.ui.components.koiPressable
import io.github.omkarspace.koi.ui.home.HomeViewModel
import io.github.omkarspace.koi.ui.queue.components.GroupedQueueStackCard
import io.github.omkarspace.koi.ui.queue.components.QueueEmptyState
import io.github.omkarspace.koi.ui.queue.components.QueueTaskCard
import io.github.omkarspace.koi.ui.theme.ErrorRedDark
import io.github.omkarspace.koi.ui.theme.KoiEditorialSerif
import io.github.omkarspace.koi.ui.theme.LocalKoiDarkTheme
import io.github.omkarspace.koi.ui.theme.StowInkMutedOnDark
import io.github.omkarspace.koi.ui.theme.StowVermilion

private sealed interface QueueEntry {
    val key: String
    data class Single(val task: QueueTask) : QueueEntry {
        override val key: String = task.id
    }
    data class Stack(val groupId: String, val title: String, val tasks: List<QueueTask>) : QueueEntry {
        override val key: String = "stack_$groupId"
    }
}

private enum class QueueFilter(val label: String) {
    ALL("ALL"),
    ACTIVE("ACTIVE"),
    FAILED("FAILED"),
    DONE("DONE")
}

private fun parseSpeedBytesPerSec(raw: String): Double {
    val match = Regex("""([\d.]+)\s*(B|Ki?B|Mi?B|Gi?B)/s""", RegexOption.IGNORE_CASE).find(raw) ?: return 0.0
    val value = match.groupValues[1].toDoubleOrNull() ?: return 0.0
    return when (match.groupValues[2].lowercase()) {
        "b" -> value
        "kb", "kib" -> value * 1024.0
        "mb", "mib" -> value * 1024.0 * 1024.0
        "gb", "gib" -> value * 1024.0 * 1024.0 * 1024.0
        else -> 0.0
    }
}

private fun formatCombinedSpeed(bytesPerSec: Double): String {
    if (bytesPerSec <= 0.0) return ""
    return when {
        bytesPerSec >= 1024.0 * 1024.0 * 1024.0 -> String.format("%.2f GB/s", bytesPerSec / (1024.0 * 1024.0 * 1024.0))
        bytesPerSec >= 1024.0 * 1024.0 -> String.format("%.2f MB/s", bytesPerSec / (1024.0 * 1024.0))
        bytesPerSec >= 1024.0 -> String.format("%.0f KB/s", bytesPerSec / 1024.0)
        else -> String.format("%.0f B/s", bytesPerSec)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QueueScreen(
    homeViewModel: HomeViewModel,
    onOpenSettings: () -> Unit = {},
    bottomBarPadding: Dp = 112.dp
) {
    val tasks by homeViewModel.queueTasks.collectAsState()
    val context = LocalContext.current
    val view = LocalView.current
    val isDark = LocalKoiDarkTheme.current
    var activeFilter by remember { mutableStateOf(QueueFilter.ALL) }

    val activeCount = tasks.count {
        it.status == QueueTaskStatus.DOWNLOADING || it.status == QueueTaskStatus.QUEUED
    }
    val failedCount = tasks.count {
        it.status == QueueTaskStatus.FAILED ||
            it.status == QueueTaskStatus.CANCELLED ||
            it.status == QueueTaskStatus.PAUSED ||
            it.status == QueueTaskStatus.WAITING_WIFI ||
            it.status == QueueTaskStatus.WAITING_CHARGING
    }
    val doneCount = tasks.count { it.status == QueueTaskStatus.COMPLETED }
    val hasRetryable = failedCount > 0
    val hasFinished = tasks.any {
        it.status == QueueTaskStatus.COMPLETED ||
            it.status == QueueTaskStatus.FAILED ||
            it.status == QueueTaskStatus.CANCELLED
    }

    val liveSpeed = remember(tasks) {
        val totalBps = tasks
            .filter { it.status == QueueTaskStatus.DOWNLOADING && it.speed.isNotBlank() }
            .sumOf { parseSpeedBytesPerSec(it.speed) }
        val combined = formatCombinedSpeed(totalBps)
        if (combined.isNotBlank()) combined
        else if (activeCount > 0) "ACTIVE"
        else "IDLE"
    }

    val filteredTasks = remember(tasks, activeFilter) {
        when (activeFilter) {
            QueueFilter.ALL -> tasks
            QueueFilter.ACTIVE -> tasks.filter { it.status == QueueTaskStatus.DOWNLOADING || it.status == QueueTaskStatus.QUEUED }
            QueueFilter.FAILED -> tasks.filter {
                it.status == QueueTaskStatus.FAILED ||
                    it.status == QueueTaskStatus.CANCELLED ||
                    it.status == QueueTaskStatus.PAUSED ||
                    it.status == QueueTaskStatus.WAITING_WIFI ||
                    it.status == QueueTaskStatus.WAITING_CHARGING
            }
            QueueFilter.DONE -> tasks.filter { it.status == QueueTaskStatus.COMPLETED }
        }
    }

    // Group multi-slide carousels, highlights, galleries & playlists into collapsible Stack Cards
    val entries = remember(filteredTasks) {
        val grouped = LinkedHashMap<String, MutableList<QueueTask>>()
        val result = mutableListOf<QueueEntry>()
        val emittedGroups = HashSet<String>()

        filteredTasks.forEach { t ->
            val gid = t.groupId
            if (!gid.isNullOrBlank()) {
                grouped.getOrPut(gid) { mutableListOf() }.add(t)
            }
        }
        filteredTasks.forEach { t ->
            val gid = t.groupId
            if (!gid.isNullOrBlank() && (grouped[gid]?.size ?: 0) > 1) {
                if (emittedGroups.add(gid)) {
                    val members = grouped[gid]!!.sortedBy { it.createdAtMs }
                    result.add(
                        QueueEntry.Stack(
                            groupId = gid,
                            title = t.groupTitle ?: "Media Stack",
                            tasks = members
                        )
                    )
                }
            } else {
                result.add(QueueEntry.Single(t))
            }
        }
        result
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            contentPadding = PaddingValues(top = 16.dp, bottom = bottomBarPadding + 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                StowCanvasHeader(
                    title = "Activity",
                    badgeText = if (activeCount > 0) "$activeCount LIVE" else "IDLE",
                    showLiveDot = activeCount > 0,
                    onOpenSettings = onOpenSettings
                )
            }

            if (tasks.isNotEmpty()) {
                item {
                    StowDarkBlock {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "LIVE THROUGHPUT",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = liveSpeed,
                                    style = MaterialTheme.typography.headlineMedium.copy(fontFeatureSettings = "tnum"),
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (activeCount > 0) {
                                    TextButton(onClick = { StowHaptics.tick(view); homeViewModel.pauseAllQueue() }) {
                                        Text("PAUSE", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                                    }
                                }
                                if (hasRetryable) {
                                    TextButton(onClick = { StowHaptics.tick(view); homeViewModel.retryAllFailedQueue() }) {
                                        Text("RESUME", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                    }
                                }
                                if (hasFinished) {
                                    TextButton(onClick = { StowHaptics.tick(view); homeViewModel.clearCompletedQueue() }) {
                                        Text("CLEAR", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }
                }
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        QueueFilter.entries.forEach { filter ->
                            val count = when (filter) {
                                QueueFilter.ALL -> tasks.size
                                QueueFilter.ACTIVE -> activeCount
                                QueueFilter.FAILED -> failedCount
                                QueueFilter.DONE -> doneCount
                            }
                            val selected = activeFilter == filter
                            val accent = MaterialTheme.colorScheme.primary
                            Surface(
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 36.dp)
                                    .clip(CircleShape)
                                    .koiPressable {
                                        StowHaptics.tick(view)
                                        activeFilter = filter
                                    },
                                shape = CircleShape,
                                color = if (selected) accent.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surface,
                                border = if (selected) BorderStroke(1.dp, accent.copy(alpha = 0.45f)) else KoiMotion.glassBorder(isDark)
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                                ) {
                                    Text(
                                        text = "${filter.label} ($count)",
                                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                        color = if (selected) accent else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (entries.isEmpty()) {
                item {
                    QueueEmptyState(
                        onPasteFromClipboard = if (activeFilter == QueueFilter.ALL) {
                            {
                                val clip = AndroidIntentHelper.readClipboardText(context)
                                if (clip.isNotBlank()) homeViewModel.onPaste(clip)
                            }
                        } else null
                    )
                }
            } else {
                items(entries, key = { it.key }) { entry ->
                    when (entry) {
                        is QueueEntry.Stack -> {
                            Box(modifier = Modifier.animateItem()) {
                                GroupedQueueStackCard(
                                    groupId = entry.groupId,
                                    title = entry.title,
                                    tasks = entry.tasks,
                                    onPauseAll = {
                                        entry.tasks.forEach { t ->
                                            if (t.status == QueueTaskStatus.DOWNLOADING || t.status == QueueTaskStatus.QUEUED) {
                                                homeViewModel.pauseQueueTask(t.id)
                                            }
                                        }
                                    },
                                    onResumeAll = {
                                        entry.tasks.forEach { t ->
                                            when (t.status) {
                                                QueueTaskStatus.PAUSED -> homeViewModel.resumeQueueTask(t.id)
                                                QueueTaskStatus.FAILED,
                                                QueueTaskStatus.CANCELLED,
                                                QueueTaskStatus.WAITING_WIFI,
                                                QueueTaskStatus.WAITING_CHARGING -> homeViewModel.retryQueueTask(t.id)
                                                else -> Unit
                                            }
                                        }
                                    },
                                    onRemoveStack = {
                                        entry.tasks.forEach { t -> homeViewModel.removeQueueTask(t.id) }
                                    },
                                    onOpenTask = { t ->
                                        val mime = when {
                                            t.format.isSubtitleOnly -> "text/plain"
                                            t.format.isThumbnailOnly || t.directCandidate?.mediaType == MediaType.IMAGE -> "image/*"
                                            t.format.isAudio || t.directCandidate?.mediaType == MediaType.AUDIO -> "audio/*"
                                            else -> "video/*"
                                        }
                                        t.savedUri?.let { AndroidIntentHelper.openMedia(context, it, mime) }
                                    },
                                    onRetryTask = { t ->
                                        if (t.status == QueueTaskStatus.PAUSED) homeViewModel.resumeQueueTask(t.id)
                                        else homeViewModel.retryQueueTask(t.id)
                                    }
                                )
                            }
                        }

                        is QueueEntry.Single -> {
                            val task = entry.task
                            val canSwipeDismiss = task.status == QueueTaskStatus.COMPLETED ||
                                task.status == QueueTaskStatus.FAILED ||
                                task.status == QueueTaskStatus.CANCELLED
                            val mime = when {
                                task.format.isSubtitleOnly -> "text/plain"
                                task.format.isThumbnailOnly || task.directCandidate?.mediaType == MediaType.IMAGE -> "image/*"
                                task.format.isAudio || task.directCandidate?.mediaType == MediaType.AUDIO -> "audio/*"
                                else -> "video/*"
                            }
                            val cardContent: @Composable () -> Unit = {
                                QueueTaskCard(
                                    task = task,
                                    onPause = { homeViewModel.pauseQueueTask(task.id) },
                                    onResume = { homeViewModel.resumeQueueTask(task.id) },
                                    onCancel = { homeViewModel.cancelQueueTask(task.id) },
                                    onRetry = { homeViewModel.retryQueueTask(task.id) },
                                    onRemove = { homeViewModel.removeQueueTask(task.id) },
                                    onOpen = { task.savedUri?.let { AndroidIntentHelper.openMedia(context, it, mime) } },
                                    onShare = { task.savedUri?.let { AndroidIntentHelper.shareMedia(context, it, mime) } }
                                )
                            }

                            if (canSwipeDismiss) {
                                val dismissState = rememberSwipeToDismissBoxState(
                                    confirmValueChange = { value ->
                                        if (value != SwipeToDismissBoxValue.Settled) {
                                            homeViewModel.removeQueueTask(task.id)
                                            true
                                        } else {
                                            false
                                        }
                                    }
                                )
                                SwipeToDismissBox(
                                    state = dismissState,
                                    enableDismissFromStartToEnd = false,
                                    enableDismissFromEndToStart = true,
                                    backgroundContent = {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .clip(RoundedCornerShape(20.dp))
                                                .background(ErrorRedDark.copy(alpha = 0.22f))
                                                .padding(horizontal = 22.dp),
                                            contentAlignment = Alignment.CenterEnd
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Delete,
                                                contentDescription = "Remove",
                                                tint = ErrorRedDark
                                            )
                                        }
                                    },
                                    modifier = Modifier.animateItem(),
                                    content = { cardContent() }
                                )
                            } else {
                                Box(modifier = Modifier.animateItem()) {
                                    cardContent()
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
