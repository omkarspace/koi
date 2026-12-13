package io.github.omkarspace.stow.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.common.BitMatrix
import com.google.zxing.qrcode.QRCodeWriter
import io.github.omkarspace.stow.core.util.AndroidIntentHelper
import io.github.omkarspace.stow.data.local.DownloadedMediaEntity
import io.github.omkarspace.stow.ui.theme.ErrorRedDark
import io.github.omkarspace.stow.ui.theme.StowCharcoal
import io.github.omkarspace.stow.ui.theme.StowGraphite
import io.github.omkarspace.stow.ui.theme.StowGunmetal
import io.github.omkarspace.stow.ui.theme.StowInkMutedOnDark
import io.github.omkarspace.stow.ui.theme.StowInkOnDark
import io.github.omkarspace.stow.ui.theme.StowOnVermilion
import io.github.omkarspace.stow.ui.theme.StowVermilion
import io.github.omkarspace.stow.util.LanShareServer
import io.github.omkarspace.stow.util.LanShareSession

/**
 * 100% Local Wi-Fi LAN Transfer dialog: spins up an ephemeral HTTP server on the phone's Wi-Fi IP
 * and renders a scannable QR code so any PC/Mac/Linux browser on the same Wi-Fi can pull the file
 * directly without USB cables, cloud uploads, or companion PC software.
 */
@Composable
fun LanShareDialog(
    item: DownloadedMediaEntity,
    lanShareServer: LanShareServer,
    onCopied: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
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

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = StowCharcoal,
        title = {
            Column {
                Text("SEND TO PC (WI-FI QR)", style = MaterialTheme.typography.labelSmall, color = StowVermilion)
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = item.title.ifBlank { item.fileName },
                    style = MaterialTheme.typography.titleLarge,
                    color = StowInkOnDark,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                val active = session
                if (active != null) {
                    val qrMatrix = remember(active.url) { encodeQrMatrix(active.url) }
                    if (qrMatrix != null) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(16.dp))
                                .background(Color.White)
                                .padding(12.dp)
                        ) {
                            QrMatrixCanvas(matrix = qrMatrix, modifier = Modifier.size(188.dp))
                        }
                    }
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                        color = StowGraphite,
                        border = BorderStroke(1.dp, StowGunmetal)
                    ) {
                        Text(
                            text = active.url,
                            style = MaterialTheme.typography.bodySmall,
                            color = StowInkOnDark,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                    Text(
                        text = "Scan or open this address on any PC browser on the same Wi-Fi. Server stops automatically when you close this window.",
                        style = MaterialTheme.typography.bodySmall,
                        color = StowInkMutedOnDark,
                        textAlign = TextAlign.Center
                    )
                } else {
                    Text(
                        text = errorMsg ?: "Starting local server...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (errorMsg != null) ErrorRedDark else StowInkMutedOnDark,
                        textAlign = TextAlign.Center
                    )
                }
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                session?.let { active ->
                    Button(
                        onClick = {
                            AndroidIntentHelper.copyToClipboard(context, "Stow LAN URL", active.url)
                            onCopied()
                        },
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = StowVermilion,
                            contentColor = StowOnVermilion
                        ),
                        elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp)
                    ) {
                        Text("COPY URL", style = MaterialTheme.typography.labelSmall)
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text("STOP & CLOSE", style = MaterialTheme.typography.labelSmall, color = StowInkMutedOnDark)
                }
            }
        },
        shape = RoundedCornerShape(22.dp)
    )
}

private fun encodeQrMatrix(content: String): BitMatrix? = runCatching {
    QRCodeWriter().encode(
        content,
        BarcodeFormat.QR_CODE,
        1,
        1,
        mapOf(EncodeHintType.MARGIN to 0)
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
                        color = Color(0xFF111214),
                        topLeft = Offset(x * cellW, y * cellH),
                        size = Size(cellW + 0.5f, cellH + 0.5f)
                    )
                }
            }
        }
    }
}
