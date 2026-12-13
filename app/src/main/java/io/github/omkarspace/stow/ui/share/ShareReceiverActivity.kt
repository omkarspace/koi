package io.github.omkarspace.stow.ui.share

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import io.github.omkarspace.stow.StowApplication
import io.github.omkarspace.stow.domain.model.DownloadProgress
import io.github.omkarspace.stow.domain.model.MediaType
import io.github.omkarspace.stow.ui.components.FormatPickerBottomSheet
import io.github.omkarspace.stow.ui.components.PlaylistPickerBottomSheet
import io.github.omkarspace.stow.ui.components.StowLavenderBadge
import io.github.omkarspace.stow.ui.components.StowSegmentedProgressBar
import io.github.omkarspace.stow.ui.home.formatAppError
import io.github.omkarspace.stow.ui.state.ShareSheetUiState
import io.github.omkarspace.stow.ui.theme.StowTheme
import io.github.omkarspace.stow.ui.theme.ErrorRedDark
import io.github.omkarspace.stow.ui.theme.StowInkMutedOnDark
import io.github.omkarspace.stow.ui.theme.StowInkOnDark
import io.github.omkarspace.stow.ui.theme.StowLavender
import io.github.omkarspace.stow.ui.theme.StowOnVermilion
import io.github.omkarspace.stow.ui.theme.StowPineDark
import io.github.omkarspace.stow.ui.theme.StowPineElevated
import io.github.omkarspace.stow.ui.theme.SuccessGreenDark
import kotlinx.coroutines.delay

class ShareReceiverActivity : ComponentActivity() {

    private val viewModel: ShareReceiverViewModel by viewModels {
        val app = application as StowApplication
        ShareReceiverViewModel.provideFactory(app.container)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val sharedText = if (intent?.action == Intent.ACTION_SEND && intent.type == "text/plain") {
            intent.getStringExtra(Intent.EXTRA_TEXT)
        } else {
            null
        }

        viewModel.handleSharedContent(sharedText)

        setContent {
            val prefs = (application as StowApplication).container.userPrefsRepository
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

    LaunchedEffect(state) {
        if (state is ShareSheetUiState.Completed || state is ShareSheetUiState.Enqueued) {
            delay(1100)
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
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(text = "STOW", style = MaterialTheme.typography.headlineMedium, color = StowInkOnDark)
                StowLavenderBadge(text = "QUICK SAVE")
            }

            Spacer(modifier = Modifier.height(18.dp))

            when (val s = state) {
                is ShareSheetUiState.Idle, is ShareSheetUiState.Loading -> {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = StowPineElevated
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                color = StowLavender,
                                strokeWidth = 2.dp
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text("Fetching formats via yt-dlp...", style = MaterialTheme.typography.bodyMedium, color = StowInkOnDark)
                        }
                    }
                }

                is ShareSheetUiState.Enqueued -> {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = StowPineElevated
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.CheckCircle, contentDescription = null, tint = SuccessGreenDark, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "Downloading: ${s.title}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = SuccessGreenDark,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                is ShareSheetUiState.PreviewReady -> {
                    var selectedIndices by remember(s.candidates) {
                        mutableStateOf(s.candidates.indices.toSet())
                    }
                    val allSelected = selectedIndices.size == s.candidates.size

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (s.candidates.size == 1) {
                                "1 item ready"
                            } else {
                                "${selectedIndices.size}/${s.candidates.size} slides selected"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            color = StowInkOnDark
                        )
                        if (s.candidates.size > 1) {
                            TextButton(
                                onClick = {
                                    selectedIndices = if (allSelected) emptySet() else s.candidates.indices.toSet()
                                }
                            ) {
                                Text(
                                    text = if (allSelected) "NONE" else "SELECT ALL",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = StowLavender
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 280.dp)
                            .verticalScroll(rememberScrollState())
                    ) {
                        s.candidates.forEachIndexed { idx, candidate ->
                            val isSelected = idx in selectedIndices
                            val toggleSlide = {
                                selectedIndices = if (isSelected) selectedIndices - idx else selectedIndices + idx
                            }
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 3.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable(enabled = s.candidates.size > 1, onClick = toggleSlide),
                                shape = RoundedCornerShape(12.dp),
                                color = StowPineElevated
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                                ) {
                                    if (s.candidates.size > 1) {
                                        Checkbox(
                                            checked = isSelected,
                                            onCheckedChange = { toggleSlide() },
                                            colors = CheckboxDefaults.colors(
                                                checkedColor = StowLavender,
                                                checkmarkColor = StowOnVermilion,
                                                uncheckedColor = StowInkMutedOnDark
                                            )
                                        )
                                    }
                                    val thumb = candidate.thumbnailUrl ?: candidate.downloadUrl.takeIf { candidate.mediaType == MediaType.IMAGE }
                                    if (!thumb.isNullOrBlank()) {
                                        AsyncImage(
                                            model = thumb,
                                            contentDescription = null,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .size(40.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                        )
                                        Spacer(modifier = Modifier.width(10.dp))
                                    } else {
                                        Icon(
                                            imageVector = if (candidate.mediaType == MediaType.VIDEO) Icons.Default.Videocam else Icons.Default.Image,
                                            contentDescription = null,
                                            tint = StowLavender,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Spacer(modifier = Modifier.width(10.dp))
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${candidate.platform.displayName} · ${if (candidate.mediaType == MediaType.VIDEO) "Video" else "Photo"} ${if (s.candidates.size > 1) "#${idx + 1}" else ""}".trim(),
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = StowInkOnDark,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        val sub = candidate.creatorHandle?.takeIf { it.isNotBlank() }?.let { "@$it" }
                                            ?: candidate.caption?.takeIf { it.isNotBlank() }
                                        if (!sub.isNullOrBlank()) {
                                            Text(
                                                text = sub,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = StowInkMutedOnDark,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    val chosen = s.candidates.filterIndexed { idx, _ -> idx in selectedIndices }
                    Button(
                        onClick = { if (chosen.isNotEmpty()) viewModel.startDownload(chosen) },
                        enabled = chosen.isNotEmpty(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = StowLavender, contentColor = StowOnVermilion),
                        elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp)
                    ) {
                        Text(
                            text = when {
                                s.candidates.size == 1 -> "STOW TO GALLERY"
                                chosen.size == s.candidates.size -> "STOW ALL ${chosen.size} SLIDES"
                                else -> "STOW ${chosen.size} SELECTED"
                            },
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }

                is ShareSheetUiState.Downloading -> {
                    val active = s.progressMap.values.filterIsInstance<DownloadProgress.Running>().firstOrNull()
                    Text("Saving to gallery", style = MaterialTheme.typography.titleMedium, color = StowInkOnDark)
                    Spacer(modifier = Modifier.height(12.dp))
                    StowSegmentedProgressBar(percent = active?.percent ?: 10)
                }

                is ShareSheetUiState.Completed -> {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = StowPineElevated
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.CheckCircle, contentDescription = null, tint = SuccessGreenDark, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "Stowed ${s.savedCount} item${if (s.savedCount > 1) "s" else ""} to gallery",
                                style = MaterialTheme.typography.bodyMedium,
                                color = SuccessGreenDark
                            )
                        }
                    }
                }

                is ShareSheetUiState.Error -> {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = StowPineElevated
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.ErrorOutline, contentDescription = null, tint = ErrorRedDark, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = formatAppError(s.appError),
                                style = MaterialTheme.typography.bodySmall,
                                color = StowInkMutedOnDark
                            )
                        }
                    }
                }

                is ShareSheetUiState.FormatPickerReady,
                is ShareSheetUiState.PlaylistPickerReady -> {}
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}
