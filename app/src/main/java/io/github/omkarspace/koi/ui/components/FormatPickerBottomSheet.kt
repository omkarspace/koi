package io.github.omkarspace.koi.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.ClosedCaption
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import io.github.omkarspace.koi.core.util.FormatUtils
import io.github.omkarspace.koi.core.util.StowHaptics
import io.github.omkarspace.koi.data.engine.StowFormatOption
import io.github.omkarspace.koi.data.engine.StowMediaInfo
import io.github.omkarspace.koi.data.engine.YtDlpEngine
import io.github.omkarspace.koi.ui.theme.KoiEditorialSerif
import io.github.omkarspace.koi.ui.theme.LocalKoiDarkTheme
import io.github.omkarspace.koi.ui.theme.StowMonoFamily
import kotlin.math.abs
import kotlin.math.roundToInt

private object FormatPickerMemory {
    var lastEmbedSubs: Boolean = false
    var lastEmbedVideoThumb: Boolean = false
    var lastEmbedAudioThumb: Boolean = true
}

/**
 * 1:1 Koi Spatial Tactile Rotary Catch Deck (Full-Height Editorial Sheet):
 * - Full-bleed moody poster header melting seamlessly into canvas background
 * - Oversized 44sp dynamic tabular numerals (`64.2 MB` / `<10 MB`)
 * - Leica / Teenage Engineering vertical tick-ruler format dial across Video + Audio stops
 * - 3 Equal-Width M3 Expressive Organic Shape Tokens (Clover · Squircle · Pure Pill)
 * - Expandable power drawer (Trim, MKV/MP4, Subtitles, Cover, Incognito, Stack Tags, Subs/Thumb Only)
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FormatPickerBottomSheet(
    mediaInfo: StowMediaInfo,
    defaultVideoContainer: String = "MP4",
    subtitleLang: String = "en",
    defaultIncognito: Boolean = false,
    onDownload: (format: StowFormatOption, embedSubtitles: Boolean, embedThumbnail: Boolean, incognito: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val view = LocalView.current
    val isDark = LocalKoiDarkTheme.current

    val bg = MaterialTheme.colorScheme.background
    val surf = MaterialTheme.colorScheme.surface
    val rim = if (isDark) Color.White.copy(alpha = 0.09f) else Color.Black.copy(alpha = 0.08f)
    val accent = MaterialTheme.colorScheme.primary
    val onAccent = MaterialTheme.colorScheme.onPrimary
    val ink = MaterialTheme.colorScheme.onBackground
    val muted = MaterialTheme.colorScheme.onSurfaceVariant

    var useMkvNative by remember(mediaInfo.id, defaultVideoContainer) {
        mutableStateOf(defaultVideoContainer.equals("MKV", ignoreCase = true) && mediaInfo.mkvVideoFormats.isNotEmpty())
    }
    var liveFromStart by remember(mediaInfo.id) { mutableStateOf(mediaInfo.isLive) }

    val videoPool = remember(mediaInfo.id, useMkvNative) {
        if (useMkvNative && mediaInfo.mkvVideoFormats.isNotEmpty()) mediaInfo.mkvVideoFormats else mediaInfo.videoFormats
    }

    // Unified Rotary Dial Stops: top video resolutions + top audio codecs on one tactile Leica ruler!
    val dialOptions = remember(videoPool, mediaInfo.audioFormats) {
        val pickedVideos = videoPool.take(4)
        val pickedAudios = mediaInfo.audioFormats.take(3)
        (pickedVideos + pickedAudios).ifEmpty { videoPool + mediaInfo.audioFormats }
    }

    var selectedIdx by remember(mediaInfo.id, useMkvNative) {
        val defIdx = dialOptions.indexOfFirst { it.id.endsWith("_1080") }
            .takeIf { it >= 0 } ?: 0
        mutableIntStateOf(defIdx.coerceIn(0, (dialOptions.size - 1).coerceAtLeast(0)))
    }
    val currentFormat = dialOptions.getOrNull(selectedIdx) ?: dialOptions.firstOrNull()
    val isAudioSelected = currentFormat?.isAudio == true

    var selectedSharePreset by remember(mediaInfo.id) { mutableStateOf<String?>(null) }
    var embedSubtitles by remember { mutableStateOf(FormatPickerMemory.lastEmbedSubs) }
    var embedThumbnail by remember(isAudioSelected) {
        mutableStateOf(if (isAudioSelected) FormatPickerMemory.lastEmbedAudioThumb else FormatPickerMemory.lastEmbedVideoThumb)
    }
    var incognito by remember(mediaInfo.id, defaultIncognito) { mutableStateOf(defaultIncognito) }
    var selectedCollectionTag by remember(mediaInfo.id) { mutableStateOf("") }
    var showAdvancedDrawer by remember { mutableStateOf(false) }
    var showTrim by remember { mutableStateOf(false) }
    var trimStart by remember { mutableStateOf("") }
    var trimEnd by remember { mutableStateOf("") }
    val hasSliderDuration = mediaInfo.durationSec > 10
    val maxDurationF = mediaInfo.durationSec.coerceAtLeast(10).toFloat()
    var trimRange by remember(mediaInfo.id, maxDurationF) { mutableStateOf(0f..maxDurationF) }

    var dragAccumPx by remember { mutableFloatStateOf(0f) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(bg)
                .imePadding()
                .verticalScroll(rememberScrollState())
        ) {
            // 1. Full-Bleed Moody Editorial Poster Top (40% height, melts seamlessly into bg + 1:1 pull-down dismiss!)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(290.dp)
                    .koiPullDownDismiss(onDismiss = onDismiss)
            ) {
                if (!mediaInfo.thumbnailUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = mediaInfo.thumbnailUrl,
                        contentDescription = mediaInfo.title,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.linearGradient(listOf(Color(0xFFB53B16), Color(0xFF3E160D), bg))
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (mediaInfo.videoFormats.isEmpty()) Icons.Default.AudioFile else Icons.Default.Videocam,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.7f),
                            modifier = Modifier.size(48.dp)
                        )
                    }
                }

                // Bottom fade directly into canvas background (exact koi_spatial_ux.html gradient!)
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colorStops = arrayOf(
                                    0.0f to Color.Black.copy(alpha = 0.45f),
                                    0.45f to Color.Black.copy(alpha = 0.25f),
                                    0.84f to bg.copy(alpha = 0.88f),
                                    1.0f to bg
                                )
                            )
                        )
                )

                // Top Row: "←" glass button + "CC · 08:24" glass pill
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .semantics {
                                contentDescription = "Close"
                                role = Role.Button
                            }
                            .koiPressable {
                                StowHaptics.tick(view)
                                onDismiss()
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Surface(
                            modifier = Modifier.size(38.dp),
                            shape = CircleShape,
                            color = Color.Black.copy(alpha = 0.42f)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text("←", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    val dur = mediaInfo.formattedDuration()
                    val statusTag = when {
                        mediaInfo.isLive -> "● LIVE"
                        mediaInfo.alreadyInLibrary && dur.isNotBlank() -> "IN POND · $dur"
                        dur.isNotBlank() -> "CC READY · $dur"
                        else -> mediaInfo.platform.ifBlank { "STREAM" }.uppercase()
                    }
                    Surface(
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.45f)
                    ) {
                        Text(
                            text = statusTag,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }

                // Bottom Poster Title + Platform / Creator
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .padding(horizontal = 22.dp, vertical = 14.dp)
                ) {
                    val metaLine = listOfNotNull(
                        mediaInfo.platform.takeIf { it.isNotBlank() }?.uppercase(),
                        mediaInfo.creator.takeIf { it.isNotBlank() }?.let { "@$it" }
                    ).joinToString(" · ")
                    if (metaLine.isNotBlank()) {
                        Text(
                            text = metaLine,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isDark) Color.White.copy(alpha = 0.82f) else ink.copy(alpha = 0.72f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                    }
                    Text(
                        text = mediaInfo.title,
                        fontFamily = KoiEditorialSerif,
                        fontSize = 25.sp,
                        lineHeight = 29.sp,
                        color = if (isDark) Color.White else ink,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // 2. Sculpted Tactile Control Deck
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 22.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                // Oversized 44sp Dynamic Numerals + Active Stop Pill
                val displaySize = when {
                    !isAudioSelected && selectedSharePreset == "DISCORD_10MB" -> "9.4" to "MB"
                    !isAudioSelected && selectedSharePreset == "WHATSAPP_16MB" -> "15.2" to "MB"
                    !isAudioSelected && selectedSharePreset == "CLIP_TO_GIF" -> "GIF" to "5s"
                    else -> splitSizeNumeral(currentFormat?.sizeLabel.orEmpty())
                }
                val codecDesc = when {
                    !isAudioSelected && selectedSharePreset == "DISCORD_10MB" -> "FFmpeg 2-Pass · <10MB Fit"
                    !isAudioSelected && selectedSharePreset == "WHATSAPP_16MB" -> "FFmpeg 2-Pass · <16MB Fit"
                    !isAudioSelected && selectedSharePreset == "CLIP_TO_GIF" -> "FFmpeg Palettegen · Animated GIF"
                    !isAudioSelected && selectedSharePreset == "CLEAN_SHARE" -> "Stripped EXIF · Zero Metadata"
                    currentFormat != null -> currentFormat.label.substringAfter(" · ", currentFormat.container.uppercase())
                    else -> "On-Device Stream"
                }
                val activeStopBadge = when {
                    !isAudioSelected && selectedSharePreset == "DISCORD_10MB" -> "DISCORD FIT"
                    !isAudioSelected && selectedSharePreset == "CLIP_TO_GIF" -> "5S GIF"
                    currentFormat != null -> currentFormat.label.substringBefore(" · ").uppercase()
                    else -> "AUTO"
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    Column {
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text(
                                text = displaySize.first,
                                style = MaterialTheme.typography.displaySmall.copy(
                                    fontFamily = StowMonoFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 44.sp,
                                    lineHeight = 44.sp,
                                    letterSpacing = (-1.6).sp,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = ink
                            )
                            if (displaySize.second.isNotBlank()) {
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = displaySize.second,
                                    fontFamily = StowMonoFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 16.sp,
                                    color = accent,
                                    modifier = Modifier.padding(bottom = 5.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = codecDesc,
                            fontFamily = StowMonoFamily,
                            fontSize = 12.sp,
                            color = muted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Surface(
                        shape = CircleShape,
                        color = accent.copy(alpha = 0.16f)
                    ) {
                        Text(
                            text = activeStopBadge,
                            style = MaterialTheme.typography.labelSmall,
                            color = accent,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }

                // 3. Leica / Teenage Engineering Tactile Vertical Tick-Ruler Scrubber (Exact koi_spatial_ux.html!)
                if (dialOptions.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .pointerInput(dialOptions.size, selectedIdx) {
                                    detectHorizontalDragGestures(
                                        onDragEnd = { dragAccumPx = 0f },
                                        onHorizontalDrag = { _, dragAmount ->
                                            dragAccumPx += dragAmount
                                            val stepPx = 42f
                                            if (abs(dragAccumPx) >= stepPx) {
                                                val delta = (dragAccumPx / stepPx).roundToInt()
                                                dragAccumPx = 0f
                                                val next = (selectedIdx + delta).coerceIn(0, dialOptions.lastIndex)
                                                if (next != selectedIdx) {
                                                    StowHaptics.tick(view)
                                                    selectedIdx = next
                                                }
                                            }
                                        }
                                    )
                                },
                            shape = RoundedCornerShape(18.dp),
                            color = surf,
                            border = BorderStroke(1.dp, rim)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 10.dp),
                                verticalAlignment = Alignment.Bottom
                            ) {
                                dialOptions.forEachIndexed { idx, _ ->
                                    val isActive = idx == selectedIdx
                                    val tickHeight by animateDpAsState(
                                        targetValue = if (isActive) 26.dp else 11.dp,
                                        animationSpec = spring(stiffness = Spring.StiffnessMedium),
                                        label = "tick_$idx"
                                    )
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxSize()
                                            .clickable {
                                                StowHaptics.tick(view)
                                                selectedIdx = idx
                                            }
                                            .padding(bottom = 10.dp),
                                        contentAlignment = Alignment.BottomCenter
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .width(if (isActive) 3.dp else 2.dp)
                                                .height(tickHeight)
                                                .clip(CircleShape)
                                                .background(if (isActive) accent else muted.copy(alpha = 0.45f))
                                        )
                                    }
                                }
                            }
                        }

                        // Stop Labels Directly Under Ticks
                        Row(modifier = Modifier.fillMaxWidth()) {
                            dialOptions.forEachIndexed { idx, option ->
                                val isActive = idx == selectedIdx
                                Text(
                                    text = shortDialStopLabel(option),
                                    fontFamily = StowMonoFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.sp,
                                    color = if (isActive) accent else muted,
                                    maxLines = 1,
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(CircleShape)
                                        .clickable {
                                            StowHaptics.tick(view)
                                            selectedIdx = idx
                                        }
                                        .padding(vertical = 2.dp),
                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                )
                            }
                        }
                    }
                }

                // 4. 3 Equal-Width M3 Expressive Organic Shape Tokens (Clover · Squircle · Pure Pill)
                if (!isAudioSelected) {
                    val cloverShape = RoundedCornerShape(topStart = 22.dp, topEnd = 8.dp, bottomEnd = 22.dp, bottomStart = 8.dp)
                    val squircleShape = RoundedCornerShape(14.dp)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(9.dp)
                    ) {
                        OrganicTokenButton(
                            title = "✦ Discord",
                            subtitle = "<10MB",
                            shape = cloverShape,
                            selected = selectedSharePreset == "DISCORD_10MB",
                            accent = accent,
                            surface = surf,
                            rim = rim,
                            muted = muted,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                StowHaptics.tick(view)
                                selectedSharePreset = if (selectedSharePreset == "DISCORD_10MB") null else "DISCORD_10MB"
                            }
                        )
                        OrganicTokenButton(
                            title = "◈ 5s GIF",
                            subtitle = "FFmpeg",
                            shape = squircleShape,
                            selected = selectedSharePreset == "CLIP_TO_GIF",
                            accent = accent,
                            surface = surf,
                            rim = rim,
                            muted = muted,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                StowHaptics.tick(view)
                                selectedSharePreset = if (selectedSharePreset == "CLIP_TO_GIF") null else "CLIP_TO_GIF"
                            }
                        )
                        OrganicTokenButton(
                            title = "◉ Clean",
                            subtitle = "No EXIF",
                            shape = CircleShape,
                            selected = selectedSharePreset == "CLEAN_SHARE",
                            accent = accent,
                            surface = surf,
                            rim = rim,
                            muted = muted,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                StowHaptics.tick(view)
                                selectedSharePreset = if (selectedSharePreset == "CLEAN_SHARE") null else "CLEAN_SHARE"
                            }
                        )
                    }
                }

                // 5. Primary Hardware Trigger Bar ("DROP INTO POND · 64.2 MB")
                val ctaSize = listOf(displaySize.first, displaySize.second).filter { it.isNotBlank() }.joinToString(" ")
                Button(
                    onClick = {
                        val baseFmt = currentFormat ?: return@Button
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
                            shareReadyPresetName = if (!isAudioSelected) selectedSharePreset else null
                        )
                        FormatPickerMemory.lastEmbedSubs = embedSubtitles
                        if (isAudioSelected) {
                            FormatPickerMemory.lastEmbedAudioThumb = embedThumbnail
                        } else {
                            FormatPickerMemory.lastEmbedVideoThumb = embedThumbnail
                        }
                        StowHaptics.snap(view)
                        onDownload(fmt, embedSubtitles, embedThumbnail, incognito)
                    },
                    enabled = currentFormat != null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp),
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = onAccent),
                    elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp)
                ) {
                    Text(
                        text = "DROP INTO POND · $ctaSize",
                        style = MaterialTheme.typography.labelLarge.copy(letterSpacing = 1.2.sp)
                    )
                }

                // 6. Quiet Collapsible Power Controls Toggle (keeps deck ultra-clean while keeping 100% power features!)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(CircleShape)
                        .clickable {
                            StowHaptics.tick(view)
                            showAdvancedDrawer = !showAdvancedDrawer
                        }
                        .padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Tune, contentDescription = null, tint = muted, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (showAdvancedDrawer) "HIDE TRIM, SUBS & STACKS ▲" else "TRIM · MKV · SUBS · STACKS · WHATSAPP ▼",
                        style = MaterialTheme.typography.labelSmall,
                        color = muted
                    )
                }

                AnimatedVisibility(
                    visible = showAdvancedDrawer,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically()
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                            verticalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            if (mediaInfo.mkvVideoFormats.isNotEmpty()) {
                                KoiControlPill(
                                    icon = Icons.Default.Videocam,
                                    label = if (useMkvNative) "MKV Native" else "MP4 Universal",
                                    checked = useMkvNative
                                ) {
                                    StowHaptics.tick(view)
                                    useMkvNative = !useMkvNative
                                }
                            }
                            if (!isAudioSelected) {
                                KoiControlPill(
                                    icon = Icons.Default.Videocam,
                                    label = "WhatsApp <16MB",
                                    checked = selectedSharePreset == "WHATSAPP_16MB"
                                ) {
                                    StowHaptics.tick(view)
                                    selectedSharePreset = if (selectedSharePreset == "WHATSAPP_16MB") null else "WHATSAPP_16MB"
                                }
                            }
                            if (mediaInfo.isLive) {
                                KoiControlPill(Icons.Default.Videocam, "Live from start", liveFromStart) {
                                    StowHaptics.tick(view)
                                    liveFromStart = !liveFromStart
                                }
                            } else {
                                KoiControlPill(Icons.Default.ContentCut, "Trim Clip", showTrim) {
                                    StowHaptics.tick(view)
                                    showTrim = !showTrim
                                }
                            }
                            if (!isAudioSelected) {
                                KoiControlPill(Icons.Default.ClosedCaption, "Subtitles", embedSubtitles) {
                                    StowHaptics.tick(view)
                                    embedSubtitles = !embedSubtitles
                                }
                            }
                            KoiControlPill(Icons.Default.Image, "Cover Art", embedThumbnail) {
                                StowHaptics.tick(view)
                                embedThumbnail = !embedThumbnail
                            }
                            KoiControlPill(Icons.Default.VisibilityOff, "Incognito", incognito) {
                                StowHaptics.tick(view)
                                incognito = !incognito
                            }
                            KoiControlPill(Icons.Default.Subtitles, "Subs Only", false) {
                                StowHaptics.snap(view)
                                onDownload(YtDlpEngine.subtitleOnlyFormat(subtitleLang), false, false, incognito)
                            }
                            KoiControlPill(Icons.Default.Image, "Thumb Only", false) {
                                StowHaptics.snap(view)
                                onDownload(YtDlpEngine.thumbnailOnlyFormat(), false, false, incognito)
                            }
                        }

                        if (showTrim) {
                            if (hasSliderDuration) {
                                val startSec = trimRange.start.toInt()
                                val endSec = trimRange.endInclusive.toInt()
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = surf,
                                    border = BorderStroke(1.dp, rim),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text("TRIM CLIP", style = MaterialTheme.typography.labelSmall, color = muted)
                                            Text("${formatTrimSec(startSec)} – ${formatTrimSec(endSec)}", style = MaterialTheme.typography.labelSmall, color = accent)
                                        }
                                        val clampedRange = trimRange.start.coerceIn(0f, maxDurationF)..trimRange.endInclusive.coerceIn(0f, maxDurationF)
                                        RangeSlider(
                                            value = clampedRange,
                                            onValueChange = { trimRange = it.start.coerceIn(0f, maxDurationF)..it.endInclusive.coerceIn(0f, maxDurationF) },
                                            valueRange = 0f..maxDurationF,
                                            colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent, inactiveTrackColor = rim)
                                        )
                                    }
                                }
                            } else {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    val tfColors = OutlinedTextFieldDefaults.colors(
                                        focusedTextColor = ink,
                                        unfocusedTextColor = ink,
                                        focusedBorderColor = accent,
                                        unfocusedBorderColor = rim,
                                        focusedContainerColor = surf,
                                        unfocusedContainerColor = surf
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
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                listOf("" to "Auto Stack", "Recipes" to "#Recipes", "Workouts" to "#Workouts", "Music" to "#Music", "WatchLater" to "#WatchLater", "Coding" to "#Coding")
                                    .forEach { (tagKey, label) ->
                                        val active = selectedCollectionTag == tagKey
                                        Surface(
                                            modifier = Modifier
                                                .clip(CircleShape)
                                                .clickable {
                                                    StowHaptics.tick(view)
                                                    selectedCollectionTag = tagKey
                                                },
                                            shape = CircleShape,
                                            color = if (active) accent.copy(alpha = 0.16f) else surf,
                                            border = BorderStroke(1.dp, if (active) accent else rim)
                                        ) {
                                            Text(
                                                text = label,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (active) accent else ink,
                                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp)
                                            )
                                        }
                                    }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
            }
        }
    }
}

@Composable
private fun OrganicTokenButton(
    title: String,
    subtitle: String,
    shape: Shape,
    selected: Boolean,
    accent: Color,
    surface: Color,
    rim: Color,
    muted: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier
            .defaultMinSize(minHeight = 48.dp)
            .clip(shape)
            .koiPressable(onClick = onClick),
        shape = shape,
        color = if (selected) accent.copy(alpha = 0.16f) else surface,
        border = BorderStroke(if (selected) 1.5.dp else 1.dp, if (selected) accent else rim)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 11.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(fontSize = 12.sp),
                color = if (selected) accent else muted,
                maxLines = 1
            )
            Text(
                text = subtitle,
                fontFamily = StowMonoFamily,
                fontSize = 10.sp,
                color = if (selected) accent.copy(alpha = 0.85f) else muted.copy(alpha = 0.75f),
                maxLines = 1
            )
        }
    }
}

@Composable
private fun KoiControlPill(
    icon: ImageVector,
    label: String,
    checked: Boolean,
    onClick: () -> Unit
) {
    val accent = MaterialTheme.colorScheme.primary
    Surface(
        modifier = Modifier
            .defaultMinSize(minHeight = 36.dp)
            .clip(CircleShape)
            .koiPressable(onClick = onClick),
        shape = CircleShape,
        color = if (checked) accent.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, if (checked) accent else MaterialTheme.colorScheme.outline)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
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

private fun shortDialStopLabel(option: StowFormatOption): String {
    val head = option.label.substringBefore(" · ").uppercase()
    return when {
        head.contains("2160") || head.contains("4K") -> "4K"
        head.contains("1440") || head.contains("2K") -> "2K"
        head.contains("1080") -> "1080P"
        head.contains("720") -> "720P"
        head.contains("480") -> "480P"
        head.contains("360") -> "360P"
        head.contains("FLAC") -> "FLAC"
        head.contains("OPUS") -> "OPUS"
        head.contains("MP3") -> "MP3"
        head.contains("M4A") -> "M4A"
        else -> head.take(5)
    }
}

private fun splitSizeNumeral(sizeLabel: String): Pair<String, String> {
    val clean = sizeLabel.replace("~", "").trim()
    val parts = clean.split(" ").filter { it.isNotBlank() }
    return if (parts.size >= 2) parts[0] to parts[1].uppercase()
    else if (clean.isNotBlank()) clean to ""
    else "AUTO" to ""
}

private fun formatTrimSec(sec: Int): String = FormatUtils.formatDurationSec(sec).ifBlank { "0:00" }
