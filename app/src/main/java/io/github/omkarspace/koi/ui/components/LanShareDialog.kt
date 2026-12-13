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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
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
import io.github.omkarspace.koi.core.util.FormatUtils
import io.github.omkarspace.koi.data.local.DownloadedMediaEntity
import io.github.omkarspace.koi.ui.theme.ErrorRedDark
import io.github.omkarspace.koi.ui.theme.KoiCoral
import io.github.omkarspace.koi.ui.theme.KoiEditorialSerif
import io.github.omkarspace.koi.ui.theme.KoiInkDark
import io.github.omkarspace.koi.ui.theme.KoiInkLight
import io.github.omkarspace.koi.ui.theme.KoiObsidianBg
import io.github.omkarspace.koi.ui.theme.KoiObsidianSurface
import io.github.omkarspace.koi.ui.theme.KoiWashiBg
import io.github.omkarspace.koi.ui.theme.LocalKoiDarkTheme
import io.github.omkarspace.koi.util.LanShareServer
import io.github.omkarspace.koi.util.LanShareSession

/**
 * Koi Ceramic Boarding-Pass QR Coaster:
 * - Sculptural notched ceramic ticket (warm ivory on Obsidian Dark, obsidian on Washi Light)
 * - Pulsing concentric local-Wi-Fi radar rings behind the coaster
 * - High-ECC QR matrix with the Obsidian Pond Koi emblem centered cleanly inside
 * - Zero cloud relays; ephemeral 128-bit session token torn down immediately on close
 */
@Composable
fun LanShareDialog(
    item: DownloadedMediaEntity,
    lanShareServer: LanShareServer,
    onCopied: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val isDark = LocalKoiDarkTheme.current
    var session by remember(item.id) { mutableStateOf<LanShareSession?>(null) }
    var errorMsg by remember(item.id) { mutableStateOf<String?>(null) }

    DisposableEffect(item.id) {
        val result = lanShareServer.start(item)
        if (result.isSuccess) {
            session = result.getOrNull()
        } else {
            errorMsg = result.exceptionOrNull()?.message ?: "Unable to start local Wi-Fi server"
        }
        onDispose {
            lanShareServer.stop()
        }
    }

    // Contrast-inverted ceramic boarding pass (Ivory ticket on Dark / Obsidian ticket on Light)
    val ticketBg = if (isDark) KoiWashiBg else KoiObsidianSurface
    val ticketFg = if (isDark) KoiInkLight else KoiInkDark
    val ticketMuted = if (isDark) Color(0xFF6B625B) else Color(0xFFA59D96)
    val notchColor = if (isDark) Color(0xFF0B0A09) else Color(0xFFDFD6CA)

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
                .fillMaxWidth()
                .padding(horizontal = 22.dp),
            contentAlignment = Alignment.Center
        ) {
            // Animated concentric Wi-Fi radar rings glowing softly behind the coaster
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(440.dp)
            ) {
                val center = Offset(size.width / 2f, size.height / 2f)
                val maxR = size.minDimension * 0.62f
                for (i in 0..2) {
                    val p = (radarPhase + i * 0.33f) % 1f
                    drawCircle(
                        color = KoiCoral.copy(alpha = (1f - p) * 0.28f),
                        radius = maxR * (0.45f + p * 0.62f),
                        center = center,
                        style = Stroke(width = 1.4.dp.toPx())
                    )
                }
            }

            // Sculptural Ceramic Boarding-Pass Coaster
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(30.dp),
                color = ticketBg,
                shadowElevation = 20.dp
            ) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 22.dp, vertical = 22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "KOI · WI-FI PASS",
                                style = MaterialTheme.typography.labelSmall,
                                color = KoiCoral
                            )
                            Text(
                                text = FormatUtils.formatBytes(item.fileSizeBytes),
                                style = MaterialTheme.typography.labelSmall,
                                color = ticketMuted
                            )
                        }

                        Spacer(modifier = Modifier.height(6.dp))

                        Text(
                            text = item.title.ifBlank { item.fileName },
                            fontFamily = KoiEditorialSerif,
                            fontSize = 21.sp,
                            lineHeight = 25.sp,
                            color = ticketFg,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center
                        )

                        Spacer(modifier = Modifier.height(16.dp))

                        val active = session
                        if (active != null) {
                            val qrMatrix = remember(active.url) { encodeQrMatrixHighEcc(active.url) }
                            if (qrMatrix != null) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(22.dp))
                                        .background(Color.White)
                                        .padding(14.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    QrMatrixCanvas(matrix = qrMatrix, modifier = Modifier.size(196.dp))
                                    // Centered Obsidian Pond Koi emblem inside QR (safe with ECC Level H!)
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = KoiObsidianBg,
                                        border = BorderStroke(2.5.dp, Color.White),
                                        modifier = Modifier.size(44.dp)
                                    ) {
                                        Image(
                                            painter = painterResource(id = R.drawable.ic_launcher_foreground),
                                            contentDescription = "Koi",
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(16.dp))

                            // Perforated Boarding-Pass Tear Line + Side Scallop Notches
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(20.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    drawLine(
                                        color = ticketMuted.copy(alpha = 0.4f),
                                        start = Offset(0f, size.height / 2f),
                                        end = Offset(size.width, size.height / 2f),
                                        strokeWidth = 1.2.dp.toPx(),
                                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f), 0f)
                                    )
                                    // Left & Right boarding-pass circular cutouts
                                    drawCircle(
                                        color = notchColor,
                                        radius = 10.dp.toPx(),
                                        center = Offset(-22.dp.toPx(), size.height / 2f)
                                    )
                                    drawCircle(
                                        color = notchColor,
                                        radius = 10.dp.toPx(),
                                        center = Offset(size.width + 22.dp.toPx(), size.height / 2f)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(14.dp),
                                color = ticketFg.copy(alpha = 0.06f),
                                border = BorderStroke(1.dp, ticketFg.copy(alpha = 0.12f))
                            ) {
                                Text(
                                    text = active.url,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = ticketFg,
                                    textAlign = TextAlign.Center,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                                )
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            Text(
                                text = "128-bit local LAN token · Same Wi-Fi · Auto-closes on dismiss",
                                style = MaterialTheme.typography.bodySmall,
                                color = ticketMuted,
                                textAlign = TextAlign.Center
                            )
                        } else {
                            Text(
                                text = errorMsg ?: "Starting local Wi-Fi pass…",
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (errorMsg != null) ErrorRedDark else ticketMuted,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(vertical = 24.dp)
                            )
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            session?.let { active ->
                                Button(
                                    onClick = {
                                        AndroidIntentHelper.copyToClipboard(context, "Koi LAN URL", active.url)
                                        onCopied()
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(46.dp),
                                    shape = CircleShape,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = KoiCoral,
                                        contentColor = Color.White
                                    ),
                                    elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp)
                                ) {
                                    Text("COPY LAN URL", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                            TextButton(
                                onClick = onDismiss,
                                modifier = Modifier.height(46.dp)
                            ) {
                                Text("CLOSE", style = MaterialTheme.typography.labelSmall, color = ticketMuted)
                            }
                        }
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
private fun QrMatrixCanvas(matrix: BitMatrix, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = matrix.width
        val h = matrix.height
        if (w <= 0 || h <= 0) return@Canvas
        val cellW = size.width / w
        val cellH = size.height / h
        for (y in 0 until h) {
            for (x in 0 until w) {
                if (matrix.get(x, y)) {
                    drawRect(
                        color = Color(0xFF141211),
                        topLeft = Offset(x * cellW, y * cellH),
                        size = Size(cellW + 0.5f, cellH + 0.5f)
                    )
                }
            }
        }
    }
}
