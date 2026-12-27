package io.github.omkarspace.koi.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.common.BitMatrix
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import io.github.omkarspace.koi.R
import io.github.omkarspace.koi.core.util.AndroidIntentHelper
import io.github.omkarspace.koi.core.util.StowHaptics
import io.github.omkarspace.koi.data.local.DownloadedMediaEntity
import io.github.omkarspace.koi.ui.theme.ErrorRedDark
import io.github.omkarspace.koi.ui.theme.KoiEditorialSerif
import io.github.omkarspace.koi.ui.theme.KoiObsidianBg
import io.github.omkarspace.koi.ui.theme.LocalKoiDarkTheme
import io.github.omkarspace.koi.ui.theme.StowMonoFamily
import io.github.omkarspace.koi.util.LanShareServer
import io.github.omkarspace.koi.util.LanShareSession
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 1:1 Koi Spatial Full-Screen Ceramic Boarding-Pass Wi-Fi QR Coaster:
 * - Spatial top bar ("← POND" / "● LAN LIVE")
 * - Concentric pulsing coral radar rings radiating behind the ceramic ticket
 * - Contrast-inverted notched ceramic boarding pass (warm ivory on Obsidian Dark, obsidian on Washi Light)
 * - Rounded-dot high-ECC QR matrix with centered Obsidian Koi emblem + dashed divider + mono LAN URL
 */
@Composable
fun LanShareDialog(
    item: DownloadedMediaEntity,
    lanShareServer: LanShareServer,
    onCopied: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val view = LocalView.current
    val isDark = LocalKoiDarkTheme.current
    var session by remember(item.id) { mutableStateOf<LanShareSession?>(null) }
    var qrMatrix by remember(item.id) { mutableStateOf<BitMatrix?>(null) }
    var errorMsg by remember(item.id) { mutableStateOf<String?>(null) }
    val transferProgress by lanShareServer.transferProgress.collectAsState()
    val isTransferring by lanShareServer.isTransferring.collectAsState()

    LaunchedEffect(item.id) {
        val result = withContext(Dispatchers.IO) { lanShareServer.start(item) }
        if (result.isSuccess) {
            val activeSession = result.getOrNull()
            session = activeSession
            if (activeSession != null) {
                qrMatrix = withContext(Dispatchers.Default) {
                    encodeQrMatrixHighEcc(activeSession.url)
                }
            }
        } else {
            errorMsg = result.exceptionOrNull()?.message ?: "Unable to start local Wi-Fi server"
        }
    }

    DisposableEffect(item.id) {
        onDispose {
            CoroutineScope(Dispatchers.IO).launch {
                lanShareServer.stop()
            }
        }
    }

    val bg = MaterialTheme.colorScheme.background
    val surf = MaterialTheme.colorScheme.surface
    val ink = MaterialTheme.colorScheme.onBackground
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val accent = MaterialTheme.colorScheme.primary
    val rim = if (isDark) Color.White.copy(alpha = 0.09f) else Color.Black.copy(alpha = 0.08f)

    // Contrast-inverted sculptural ceramic boarding pass (exact koi_spatial_ux.html colors!)
    val ticketBg = if (isDark) Color(0xFFF6F1EA) else Color(0xFF161413)
    val ticketInk = if (isDark) Color(0xFF171412) else Color(0xFFF6F1EA)

    val pulseTransition = rememberInfiniteTransition(label = "radar_pulse")
    val radarPhase by pulseTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2600, easing = LinearEasing), RepeatMode.Restart),
        label = "radar_phase"
    )

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(bg)
        ) {
            // Ambient pulsing radar rings centered behind the boarding pass
            Canvas(modifier = Modifier.fillMaxSize()) {
                val center = Offset(size.width / 2f, size.height * 0.49f)
                val baseR = size.minDimension * 0.34f
                for (i in 0..1) {
                    val p = (radarPhase + i * 0.5f) % 1f
                    drawCircle(
                        color = accent.copy(alpha = (1f - p) * 0.52f),
                        radius = baseR * (0.84f + p * 0.56f),
                        center = center,
                        style = Stroke(width = 1.6.dp.toPx())
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(horizontal = 24.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // 1. Minimal Spatial Top Bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "← POND",
                        style = MaterialTheme.typography.labelLarge,
                        color = muted,
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable {
                                StowHaptics.tick(view)
                                onDismiss()
                            }
                            .padding(horizontal = 6.dp, vertical = 4.dp)
                    )
                    val liveLabel = when {
                        transferProgress >= 0.999f -> "● DELIVERED ✓"
                        isTransferring -> "● SENDING ${(transferProgress * 100).toInt()}%"
                        session != null -> "● LAN LIVE"
                        else -> "● STARTING"
                    }
                    Text(
                        text = liveLabel,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (transferProgress >= 0.999f) Color(0xFF34D399) else accent
                    )
                }

                // 2. Sculptural Notched Ceramic Boarding-Pass Ticket
                Box(modifier = Modifier.fillMaxWidth()) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(32.dp),
                        color = ticketBg,
                        border = if (transferProgress > 0.01f) {
                            BorderStroke(2.2.dp, if (transferProgress >= 0.999f) Color(0xFF34D399) else accent)
                        } else null,
                        shadowElevation = 24.dp
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 22.dp, vertical = 22.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "LOCAL WI-FI PASS",
                                    fontFamily = StowMonoFamily,
                                    fontSize = 10.sp,
                                    color = ticketInk.copy(alpha = 0.65f)
                                )
                                Text(
                                    text = "128-BIT TOKEN",
                                    fontFamily = StowMonoFamily,
                                    fontSize = 10.sp,
                                    color = ticketInk.copy(alpha = 0.65f)
                                )
                            }

                            Spacer(modifier = Modifier.height(18.dp))

                            val active = session
                            if (active != null) {
                                val matrix = qrMatrix
                                if (matrix != null) {
                                    Box(
                                        modifier = Modifier.size(204.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        RoundedQrMatrixCanvas(
                                            matrix = matrix,
                                            dotColor = ticketInk,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                        // Centered Obsidian Pond Koi seal inside the QR code
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = KoiObsidianBg,
                                            border = BorderStroke(3.dp, ticketBg),
                                            shadowElevation = 6.dp,
                                            modifier = Modifier.size(46.dp)
                                        ) {
                                            Image(
                                                painter = painterResource(id = R.drawable.ic_launcher_foreground),
                                                contentDescription = "Koi",
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(18.dp))

                                // Dashed Boarding-Pass Tear Line + Real Side Scallop Cutouts
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(24.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Canvas(modifier = Modifier.fillMaxSize()) {
                                        drawLine(
                                            color = ticketInk.copy(alpha = 0.25f),
                                            start = Offset(0f, size.height / 2f),
                                            end = Offset(size.width, size.height / 2f),
                                            strokeWidth = 1.2.dp.toPx(),
                                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f), 0f)
                                        )
                                        drawCircle(
                                            color = bg,
                                            radius = 12.dp.toPx(),
                                            center = Offset(-22.dp.toPx(), size.height / 2f)
                                        )
                                        drawCircle(
                                            color = bg,
                                            radius = 12.dp.toPx(),
                                            center = Offset(size.width + 22.dp.toPx(), size.height / 2f)
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(10.dp))

                                Text(
                                    text = item.title.ifBlank { item.fileName },
                                    fontFamily = KoiEditorialSerif,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 18.sp,
                                    color = ticketInk,
                                    textAlign = TextAlign.Center,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = active.url.removePrefix("http://"),
                                    fontFamily = StowMonoFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    color = accent,
                                    textAlign = TextAlign.Center,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .clickable {
                                            StowHaptics.tick(view)
                                            AndroidIntentHelper.copyToClipboard(context, "Koi LAN URL", active.url)
                                            onCopied()
                                        }
                                        .padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                                if (transferProgress > 0.01f) {
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(4.dp)
                                            .clip(CircleShape)
                                            .background(ticketInk.copy(alpha = 0.12f))
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth(transferProgress.coerceIn(0f, 1f))
                                                .height(4.dp)
                                                .clip(CircleShape)
                                                .background(if (transferProgress >= 0.999f) Color(0xFF34D399) else accent)
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "Tap address to copy · Scan on PC, Mac, iPhone, or TV · 0 Cloud",
                                    fontFamily = StowMonoFamily,
                                    fontSize = 10.sp,
                                    color = ticketInk.copy(alpha = 0.65f),
                                    textAlign = TextAlign.Center
                                )
                            } else {
                                Text(
                                    text = errorMsg ?: "Starting local Wi-Fi pass…",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (errorMsg != null) ErrorRedDark else ticketInk.copy(alpha = 0.7f),
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(vertical = 48.dp)
                                )
                            }
                        }
                    }
                }

                // 3. Full-Width Bottom Close Pill ("CLOSE LOCAL SESSION")
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(CircleShape)
                        .clickable {
                            StowHaptics.tick(view)
                            onDismiss()
                        },
                    shape = CircleShape,
                    color = surf,
                    border = BorderStroke(1.dp, rim)
                ) {
                    Box(
                        modifier = Modifier.padding(vertical = 15.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "CLOSE LOCAL SESSION",
                            style = MaterialTheme.typography.labelLarge.copy(letterSpacing = 1.4.sp),
                            color = ink
                        )
                    }
                }
            }
        }
    }
}

private fun encodeQrMatrixHighEcc(content: String): BitMatrix? = runCatching {
    QRCodeWriter().encode(
        content,
        BarcodeFormat.QR_CODE,
        1,
        1,
        mapOf(
            EncodeHintType.MARGIN to 0,
            EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.H
        )
    )
}.getOrNull()

@Composable
private fun RoundedQrMatrixCanvas(
    matrix: BitMatrix,
    dotColor: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = matrix.width
        val h = matrix.height
        if (w <= 0 || h <= 0) return@Canvas
        val cellW = size.width / w
        val cellH = size.height / h
        val corner = CornerRadius(cellW * 0.3f, cellH * 0.3f)
        for (y in 0 until h) {
            for (x in 0 until w) {
                if (matrix.get(x, y)) {
                    drawRoundRect(
                        color = dotColor,
                        topLeft = Offset(x * cellW, y * cellH),
                        size = Size(cellW * 0.92f, cellH * 0.92f),
                        cornerRadius = corner
                    )
                }
            }
        }
    }
}
