package io.github.omkarspace.koi.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.ClosedCaption
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import io.github.omkarspace.koi.core.util.FormatUtils
import io.github.omkarspace.koi.core.util.StowHaptics
import io.github.omkarspace.koi.data.engine.StowFormatOption
import io.github.omkarspace.koi.data.engine.StowMediaInfo
import io.github.omkarspace.koi.data.engine.YtDlpEngine
import io.github.omkarspace.koi.ui.theme.ErrorRedDark
import io.github.omkarspace.koi.ui.theme.KoiEditorialSerif
import io.github.omkarspace.koi.ui.theme.StowMonoFamily
import kotlin.math.abs
import kotlin.math.roundToInt

private object FormatPickerMemory {
    var lastTab: Int = 0 // 0 = VIDEO, 1 = AUDIO
    var lastEmbedSubs: Boolean = false
    var lastEmbedVideoThumb: Boolean = false
    var lastEmbedAudioThumb: Boolean = true
}

/**
 * Koi Tactile Rotary Catch Deck:
 * - Full-bleed poster header + live platform/duration badges
 * - Oversized tabular file-size readout (with Share-Ready target arrow when active)
 * - Leica / Teenage Engineering curved tick-ruler format dial with haptic detents
 * - Material 3 Expressive organic shape tokens for FFmpeg Share-Ready presets
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun FormatPickerBottomSheet(
    mediaInfo: StowMediaInfo,
    defaultVideoContainer: String = "MP4",
    subtitleLang: String = "en",
    defaultIncognito: Boolean = false,
    onDownload: (format: StowFormatOption, embedSubtitles: Boolean, embedThumbnail: Boolean, incognito: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val view = LocalView.current

    val sheetBg = MaterialTheme.colorScheme.surface
    val cardBg = MaterialTheme.colorScheme.surfaceVariant
    val borderColor = MaterialTheme.colorScheme.outline
    val accent = MaterialTheme.colorScheme.primary
    val onAccent = MaterialTheme.colorScheme.onPrimary
    val onSurface = MaterialTheme.colorScheme.onSurface
    val muted = MaterialTheme.colorScheme.onSurfaceVariant

    var activeTab by remember(mediaInfo.id) {
        mutableIntStateOf(if (mediaInfo.videoFormats.isEmpty()) 1 else FormatPickerMemory.lastTab)
    }
    var useMkvNative by remember(mediaInfo.id, defaultVideoContainer) {
        mutableStateOf(defaultVideoContainer.equals("MKV", ignoreCase = true) && mediaInfo.mkvVideoFormats.isNotEmpty())
    }
    var liveFromStart by remember(mediaInfo.id) { mutableStateOf(mediaInfo.isLive) }
    val videoPool = if (useMkvNative && mediaInfo.mkvVideoFormats.isNotEmpty()) {
        mediaInfo.mkvVideoFormats
    } else {
        mediaInfo.videoFormats
    }
    val options = if (activeTab == 0) videoPool else mediaInfo.audioFormats
    var selectedFormat by remember(activeTab, useMkvNative, mediaInfo.id) {
        mutableStateOf(
            if (activeTab == 0) {
                options.firstOrNull { it.id.endsWith("_1080") } ?: options.firstOrNull()
            } else {
                options.firstOrNull()
            }
        )
    }
    var embedSubtitles by remember { mutableStateOf(FormatPickerMemory.lastEmbedSubs) }
    var embedThumbnail by remember(activeTab) {
        mutableStateOf(
            if (activeTab == 0) FormatPickerMemory.lastEmbedVideoThumb else FormatPickerMemory.lastEmbedAudioThumb
        )
    }
    var incognito by remember(mediaInfo.id, defaultIncognito) { mutableStateOf(defaultIncognito) }
    var selectedCollectionTag by remember(mediaInfo.id) { mutableStateOf("") }
    var selectedSharePreset by remember(mediaInfo.id, activeTab) { mutableStateOf<String?>(null) }
    var showTrim by remember { mutableStateOf(false) }
    var trimStart by remember { mutableStateOf("") }
    var trimEnd by remember { mutableStateOf("") }
    val hasSliderDuration = mediaInfo.durationSec > 10
    val maxDurationF = mediaInfo.durationSec.coerceAtLeast(10).toFloat()
    var trimRange by remember(mediaInfo.id, maxDurationF) {
        mutableStateOf(0f..maxDurationF)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp),
        containerColor = sheetBg
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 4.dp)
        ) {
            // 1. Full-Bleed Cinematic Poster Header
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 8.8f)
                    .clip(RoundedCornerShape(22.dp))
                    .background(cardBg)
            ) {
                if (!mediaInfo.thumbnailUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = mediaInfo.thumbnailUrl,
                        contentDescription = mediaInfo.title,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                } else {
                    Icon(
                        imageVector = if (mediaInfo.videoFormats.isEmpty()) Icons.Default.AudioFile else Icons.Default.Videocam,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier
                            .size(44.dp)
                            .align(Alignment.Center)
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color.Black.copy(alpha = 0.25f),
                                    Color.Transparent,
                                    Color.Black.copy(alpha = 0.88f)
                                )
                            )
                        )
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .padding(10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        StowLavenderBadge(text = mediaInfo.platform.ifBlank { "STREAM" })
                        if (mediaInfo.isLive) {
                            Surface(shape = CircleShape, color = ErrorRedDark) {
                                Text(
                                    text = "● LIVE",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                        if (mediaInfo.alreadyInLibrary) {
                            Surface(
                                shape = CircleShape,
                                color = Color.Black.copy(alpha = 0.75f),
                                border = BorderStroke(1.dp, accent)
                            ) {
                                Text(
                                    text = "IN POND",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = accent,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }

                    val dur = mediaInfo.formattedDuration()
                    if (dur.isNotBlank() && !mediaInfo.isLive) {
                        Surface(shape = CircleShape, color = Color.Black.copy(alpha = 0.72f)) {
                            Text(
                                text = dur,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .padding(14.dp)
                ) {
                    Text(
                        text = mediaInfo.title,
                        fontFamily = KoiEditorialSerif,
                        fontSize = 19.sp,
                        lineHeight = 23.sp,
                        color = Color.White,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (mediaInfo.creator.isNotBlank()) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "@${mediaInfo.creator}",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.78f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // 2. Oversized Dynamic File-Size Readout + VIDEO/AUDIO + Container Switcher
            val currentFmt = selectedFormat ?: options.firstOrNull()
            val rawSizeText = currentFmt?.sizeLabel?.ifBlank { "AUTO" } ?: "AUTO"
            val targetFitLabel = when (selectedSharePreset) {
                "DISCORD_10MB" -> "→ <10 MB"
                "WHATSAPP_16MB" -> "→ <16 MB"
                "CLIP_TO_GIF" -> "→ GIF"
                "CLEAN_SHARE" -> "· CLEAN"
                else -> null
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Column {
                    Text(
                        text = "ESTIMATED CATCH",
                        style = MaterialTheme.typography.labelSmall,
                        color = muted
                    )
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            text = rawSizeText,
                            fontFamily = StowMonoFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 28.sp,
                            letterSpacing = (-0.8).sp,
                            color = onSurface
                        )
                        if (targetFitLabel != null) {
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = targetFitLabel,
                                fontFamily = StowMonoFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 18.sp,
                                color = accent,
                                modifier = Modifier.padding(bottom = 3.dp)
                            )
                        }
                    }
                }

                // Compact VIDEO / AUDIO pill switcher
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (activeTab == 0 && mediaInfo.mkvVideoFormats.isNotEmpty()) {
                        Surface(
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable {
                                    StowHaptics.tick(view)
                                    useMkvNative = !useMkvNative
                                },
                            shape = CircleShape,
                            color = if (useMkvNative) accent.copy(alpha = 0.16f) else cardBg,
                            border = BorderStroke(1.dp, if (useMkvNative) accent else borderColor)
                        ) {
                            Text(
                                text = if (useMkvNative) "MKV" else "MP4",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (useMkvNative) accent else onSurface,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                            )
                        }
                    }

                    Surface(
                        shape = CircleShape,
                        color = cardBg,
                        border = BorderStroke(1.dp, borderColor)
                    ) {
                        Row(modifier = Modifier.padding(3.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                            val tabs = if (mediaInfo.videoFormats.isNotEmpty()) {
                                listOf(0 to "VID", 1 to "AUD")
                            } else {
                                listOf(1 to "AUD")
                            }
                            tabs.forEach { (idx, label) ->
                                val selected = activeTab == idx
                                val bg by animateColorAsState(
                                    targetValue = if (selected) accent else Color.Transparent,
                                    animationSpec = tween(160),
                                    label = "tab_$idx"
                                )
                                Surface(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .clickable {
                                            StowHaptics.tick(view)
                                            activeTab = idx
                                        },
                                    shape = CircleShape,
                                    color = bg
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (selected) onAccent else muted,
                                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // 3. Leica / Teenage Engineering Curved Tick-Ruler Rotary Format Dial
            if (options.isNotEmpty()) {
                val selectedIdx = options.indexOfFirst { it.id == selectedFormat?.id }.coerceAtLeast(0)
                RotaryFormatTickDial(
                    options = options,
                    selectedIndex = selectedIdx,
                    accent = accent,
                    onAccent = onAccent,
                    surfaceColor = cardBg,
                    borderColor = borderColor,
                    onSurface = onSurface,
                    muted = muted,
                    onSelectIndex = { newIdx ->
                        if (newIdx in options.indices && options[newIdx].id != selectedFormat?.id) {
                            StowHaptics.tick(view)
                            selectedFormat = options[newIdx]
                        }
                    }
                )
            }

            // 4. Material 3 Expressive Organic Shape Tokens for FFmpeg Share-Ready Presets
            if (activeTab == 0) {
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = "SHARE-READY FFMPEG TOKENS",
                    style = MaterialTheme.typography.labelSmall,
                    color = muted
                )
                Spacer(modifier = Modifier.height(8.dp))
                val organicPresets: List<Triple<String?, String, Shape>> = listOf(
                    Triple(null, "Original", RoundedCornerShape(14.dp)),
                    Triple(
                        "DISCORD_10MB",
                        "Discord <10MB",
                        RoundedCornerShape(topStart = 20.dp, topEnd = 7.dp, bottomEnd = 20.dp, bottomStart = 7.dp)
                    ),
                    Triple("WHATSAPP_16MB", "WhatsApp <16MB", RoundedCornerShape(14.dp)),
                    Triple("CLIP_TO_GIF", "Clip → GIF", CircleShape),
                    Triple(
                        "CLEAN_SHARE",
                        "Strip EXIF",
                        RoundedCornerShape(topStart = 7.dp, topEnd = 20.dp, bottomEnd = 7.dp, bottomStart = 20.dp)
                    )
                )
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    organicPresets.forEach { (presetKey, label, shape) ->
                        val active = selectedSharePreset == presetKey
                        Surface(
                            modifier = Modifier
                                .clip(shape)
                                .clickable {
                                    StowHaptics.tick(view)
                                    selectedSharePreset = presetKey
                                },
                            shape = shape,
                            color = if (active) accent.copy(alpha = 0.18f) else cardBg,
                            border = BorderStroke(if (active) 1.3.dp else 1.dp, if (active) accent else borderColor)
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (active) accent else onSurface,
                                modifier = Modifier.padding(horizontal = 13.dp, vertical = 9.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // 5. Compact Controls (Trim, Subtitles, Cover, Incognito, Subs Only, Thumb Only)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(7.dp),
                verticalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                if (mediaInfo.isLive) {
                    KoiTogglePill(
                        icon = Icons.Default.Videocam,
                        label = "Live from start",
                        checked = liveFromStart,
                        onClick = {
                            StowHaptics.tick(view)
                            liveFromStart = !liveFromStart
                        }
                    )
                }
                if (!mediaInfo.isLive) {
                    KoiTogglePill(
                        icon = Icons.Default.ContentCut,
                        label = "Trim",
                        checked = showTrim,
                        onClick = {
                            StowHaptics.tick(view)
                            showTrim = !showTrim
                        }
                    )
                }
                if (activeTab == 0) {
                    KoiTogglePill(
                        icon = Icons.Default.ClosedCaption,
                        label = "Subtitles",
                        checked = embedSubtitles,
                        onClick = {
                            StowHaptics.tick(view)
                            embedSubtitles = !embedSubtitles
                        }
                    )
                }
                KoiTogglePill(
                    icon = Icons.Default.Image,
                    label = "Cover",
                    checked = embedThumbnail,
                    onClick = {
                        StowHaptics.tick(view)
                        embedThumbnail = !embedThumbnail
                    }
                )
                KoiTogglePill(
                    icon = Icons.Default.VisibilityOff,
                    label = "Incognito",
                    checked = incognito,
                    onClick = {
                        StowHaptics.tick(view)
                        incognito = !incognito
                    }
                )
                KoiTogglePill(
                    icon = Icons.Default.Subtitles,
                    label = "Subs Only",
                    checked = false,
                    onClick = {
                        StowHaptics.snap(view)
                        onDownload(YtDlpEngine.subtitleOnlyFormat(subtitleLang), false, false, incognito)
                    }
                )
                KoiTogglePill(
                    icon = Icons.Default.Image,
                    label = "Thumb Only",
                    checked = false,
                    onClick = {
                        StowHaptics.snap(view)
                        onDownload(YtDlpEngine.thumbnailOnlyFormat(), false, false, incognito)
                    }
                )
            }

            if (showTrim) {
                Spacer(modifier = Modifier.height(10.dp))
                if (hasSliderDuration) {
                    val startSec = trimRange.start.toInt()
                    val endSec = trimRange.endInclusive.toInt()
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = cardBg,
                        border = BorderStroke(1.dp, borderColor),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("TRIM CLIP", style = MaterialTheme.typography.labelSmall, color = muted)
                                Text(
                                    text = "${formatTrimSec(startSec)} – ${formatTrimSec(endSec)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = accent
                                )
                            }
                            val clampedRange = trimRange.start.coerceIn(0f, maxDurationF)..trimRange.endInclusive.coerceIn(0f, maxDurationF)
                            RangeSlider(
                                value = clampedRange,
                                onValueChange = { trimRange = it.start.coerceIn(0f, maxDurationF)..it.endInclusive.coerceIn(0f, maxDurationF) },
                                valueRange = 0f..maxDurationF,
                                colors = SliderDefaults.colors(
                                    thumbColor = accent,
                                    activeTrackColor = accent,
                                    inactiveTrackColor = borderColor
                                )
                            )
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val tfColors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = onSurface,
                            unfocusedTextColor = onSurface,
                            focusedBorderColor = accent,
                            unfocusedBorderColor = borderColor,
                            focusedContainerColor = cardBg,
                            unfocusedContainerColor = cardBg
                        )
                        OutlinedTextField(
                            value = trimStart,
                            onValueChange = { trimStart = it },
                            placeholder = { Text("Start (0:00)", style = MaterialTheme.typography.bodySmall, color = muted) },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp),
                            colors = tfColors
                        )
                        OutlinedTextField(
                            value = trimEnd,
                            onValueChange = { trimEnd = it },
                            placeholder = { Text("End (1:30)", style = MaterialTheme.typography.bodySmall, color = muted) },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp),
                            colors = tfColors
                        )
                    }
                }
            }

            if (!incognito) {
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "FILE INTO POND STACK",
                    style = MaterialTheme.typography.labelSmall,
                    color = muted
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val quickTags = listOf("" to "Auto", "Recipes" to "#Recipes", "Workouts" to "#Workouts", "Music" to "#Music", "WatchLater" to "#WatchLater", "Coding" to "#Coding")
                    quickTags.forEach { (tagKey, label) ->
                        val active = selectedCollectionTag == tagKey
                        Surface(
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable {
                                    StowHaptics.tick(view)
                                    selectedCollectionTag = tagKey
                                },
                            shape = CircleShape,
                            color = if (active) accent.copy(alpha = 0.16f) else cardBg,
                            border = BorderStroke(1.dp, if (active) accent else borderColor)
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (active) accent else onSurface,
                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // 6. Molten Coral Primary Catch CTA
            Button(
                onClick = {
                    val baseFmt = selectedFormat ?: return@Button
                    val trim = if (showTrim) {
                        if (hasSliderDuration) {
                            val s = trimRange.start.toInt()
                            val e = trimRange.endInclusive.toInt()
                            if (e > s && (s > 0 || e < mediaInfo.durationSec)) {
                                YtDlpEngine.buildTrimSection(formatTrimSec(s), formatTrimSec(e))
                            } else null
                        } else {
                            val timeRegex = Regex("""^\d{1,2}:\d{2}(?::\d{2})?$""")
                            val validStart = trimStart.trim().takeIf { it.isEmpty() || timeRegex.matches(it) } ?: ""
                            val validEnd = trimEnd.trim().takeIf { it.isEmpty() || timeRegex.matches(it) } ?: ""
                            YtDlpEngine.buildTrimSection(validStart, validEnd)
                        }
                    } else null
                    val fmt = baseFmt.copy(
                        trimSection = trim,
                        liveFromStart = mediaInfo.isLive && liveFromStart,
                        customTag = selectedCollectionTag,
                        shareReadyPresetName = if (activeTab == 0) selectedSharePreset else null
                    )
                    FormatPickerMemory.lastTab = activeTab
                    FormatPickerMemory.lastEmbedSubs = embedSubtitles
                    if (activeTab == 0) {
                        FormatPickerMemory.lastEmbedVideoThumb = embedThumbnail
                    } else {
                        FormatPickerMemory.lastEmbedAudioThumb = embedThumbnail
                    }
                    StowHaptics.snap(view)
                    onDownload(fmt, embedSubtitles, embedThumbnail, incognito)
                },
                enabled = selectedFormat != null,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp),
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = accent,
                    contentColor = onAccent
                ),
                elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp)
            ) {
                Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = selectedFormat?.let { "CATCH · ${it.label.substringBefore(" · ").uppercase()}" } ?: "CATCH NOW",
                    style = MaterialTheme.typography.labelLarge
                )
            }

            Spacer(modifier = Modifier.height(14.dp))
        }
    }
}

@Composable
private fun RotaryFormatTickDial(
    options: List<StowFormatOption>,
    selectedIndex: Int,
    accent: Color,
    onAccent: Color,
    surfaceColor: Color,
    borderColor: Color,
    onSurface: Color,
    muted: Color,
    onSelectIndex: (Int) -> Unit
) {
    var dragAccumPx by remember { mutableFloatStateOf(0f) }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = surfaceColor,
        border = BorderStroke(1.dp, borderColor)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .pointerInput(options.size, selectedIndex) {
                    detectHorizontalDragGestures(
                        onDragEnd = { dragAccumPx = 0f },
                        onHorizontalDrag = { _, dragAmount ->
                            dragAccumPx += dragAmount
                            val stepPx = 44f
                            if (abs(dragAccumPx) >= stepPx) {
                                val delta = -(dragAccumPx / stepPx).roundToInt()
                                dragAccumPx = 0f
                                val next = (selectedIndex + delta).coerceIn(0, options.lastIndex)
                                if (next != selectedIndex) onSelectIndex(next)
                            }
                        }
                    )
                }
                .padding(horizontal = 12.dp, vertical = 12.dp)
        ) {
            // Curved Leica-inspired precision tick ruler
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(32.dp)
            ) {
                val tickCount = 33
                val centerX = size.width / 2f
                val spacing = size.width / (tickCount + 1)
                val normalizedOffset = if (options.size > 1) {
                    (selectedIndex.toFloat() / options.lastIndex) - 0.5f
                } else 0f

                for (i in 0 until tickCount) {
                    val x = spacing * (i + 1)
                    val distFromCenter = abs(x - centerX) / (size.width * 0.5f)
                    val archDrop = distFromCenter * distFromCenter * 10.dp.toPx()
                    val isMajor = ((i + (normalizedOffset * 8f).roundToInt()) % 4 == 0)
                    val tickH = if (isMajor) 14.dp.toPx() else 7.dp.toPx()
                    val alpha = (1f - distFromCenter * 0.72f).coerceIn(0.18f, 0.9f)
                    drawLine(
                        color = muted.copy(alpha = alpha),
                        start = Offset(x, archDrop + (if (isMajor) 2f else 6f)),
                        end = Offset(x, archDrop + tickH + 4f),
                        strokeWidth = if (isMajor) 1.6.dp.toPx() else 1.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }

                // Glowing coral center pointer needle
                drawLine(
                    color = accent,
                    start = Offset(centerX, 0f),
                    end = Offset(centerX, 24.dp.toPx()),
                    strokeWidth = 2.6.dp.toPx(),
                    cap = StrokeCap.Round
                )
                drawCircle(
                    color = accent,
                    radius = 3.2.dp.toPx(),
                    center = Offset(centerX, 26.dp.toPx())
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Horizontal snapping format capsules (tap or scrub across the dial!)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                options.forEachIndexed { idx, option ->
                    val isSelected = idx == selectedIndex
                    val primaryTitle = option.label.substringBefore(" · ")
                    val codecMeta = option.label.substringAfter(
                        " · ",
                        if (option.isAudio) option.audioExt.uppercase() else option.container.uppercase()
                    )
                    val pillBg by animateColorAsState(
                        targetValue = if (isSelected) accent else Color.Transparent,
                        animationSpec = tween(150),
                        label = "dial_pill_$idx"
                    )

                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onSelectIndex(idx) },
                        shape = RoundedCornerShape(14.dp),
                        color = pillBg,
                        border = BorderStroke(
                            width = if (isSelected) 1.2.dp else 1.dp,
                            color = if (isSelected) accent else borderColor
                        )
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 13.dp, vertical = 9.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = primaryTitle,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (isSelected) onAccent else onSurface,
                                maxLines = 1
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "$codecMeta · ${option.sizeLabel}",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                                color = if (isSelected) onAccent.copy(alpha = 0.86f) else muted,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun KoiTogglePill(
    icon: ImageVector,
    label: String,
    checked: Boolean,
    onClick: () -> Unit
) {
    val accent = MaterialTheme.colorScheme.primary
    Surface(
        modifier = Modifier
            .clip(CircleShape)
            .clickable(onClick = onClick),
        shape = CircleShape,
        color = if (checked) accent.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, if (checked) accent else MaterialTheme.colorScheme.outline)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (checked) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(13.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = if (checked) accent else MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

private fun formatTrimSec(sec: Int): String = FormatUtils.formatDurationSec(sec).ifBlank { "0:00" }
