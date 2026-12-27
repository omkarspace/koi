package io.github.omkarspace.koi.util

import android.content.Context
import android.net.Uri
import io.github.omkarspace.koi.data.local.DownloadedMediaEntity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.InputStream
import java.net.Inet4Address
import java.net.InetAddress
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.net.URLEncoder
import java.security.SecureRandom
import java.util.Locale
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

data class LanShareSession(
    val url: String,
    val directDownloadUrl: String,
    val ipAddress: String,
    val port: Int,
    val fileName: String
)

/**
 * Ephemeral 100% local Wi-Fi HTTP/1.1 file server ("Send to PC via QR").
 * Streams any saved Vault file directly from MediaStore to a PC browser on the same Wi-Fi network
 * using a random 128-bit session token, with zero cloud relays and automatic teardown on close.
 */
class LanShareServer(
    private val context: Context
) {
    private var serverSocket: ServerSocket? = null
    private var executor: ExecutorService? = null
    private val running = AtomicBoolean(false)
    private val activeTransfers = AtomicInteger(0)
    private val _transferProgress = MutableStateFlow(0f)
    val transferProgress: StateFlow<Float> = _transferProgress.asStateFlow()
    private val _isTransferring = MutableStateFlow(false)
    val isTransferring: StateFlow<Boolean> = _isTransferring.asStateFlow()

    companion object {
        fun findLocalWifiIpv4(): String? {
            return try {
                val interfaces = NetworkInterface.getNetworkInterfaces() ?: return null
                val candidates = mutableListOf<Pair<Int, String>>()
                for (ni in interfaces) {
                    if (!ni.isUp || ni.isLoopback || ni.isVirtual) continue
                    val name = ni.name.lowercase()
                    val priority = when {
                        name.startsWith("wlan") -> 0
                        name.startsWith("ap") || name.startsWith("swlan") -> 1
                        name.startsWith("eth") -> 2
                        else -> 3
                    }
                    for (addr in ni.inetAddresses) {
                        if (addr is Inet4Address && !addr.isLoopbackAddress && addr.isSiteLocalAddress) {
                            candidates.add(priority to (addr.hostAddress ?: continue))
                        }
                    }
                }
                candidates.minByOrNull { it.first }?.second
            } catch (_: Exception) {
                null
            }
        }

        fun generateSessionToken(): String {
            val bytes = ByteArray(16)
            SecureRandom().nextBytes(bytes)
            return bytes.joinToString("") { "%02x".format(it) }
        }
    }

    @Synchronized
    fun start(item: DownloadedMediaEntity): Result<LanShareSession> {
        stop()
        val ip = findLocalWifiIpv4()
            ?: return Result.failure(IllegalStateException("Connect your phone to Wi-Fi or Hotspot first."))

        val token = generateSessionToken()
        val socket = try {
            ServerSocket(0, 16, InetAddress.getByName(ip))
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val port = socket.localPort
        serverSocket = socket
        running.set(true)
        val pool = Executors.newFixedThreadPool(6)
        executor = pool

        val safeName = item.fileName.ifBlank { "koi_media.mp4" }
        val baseUrl = "http://$ip:$port/$token/"
        val dlUrl = "http://$ip:$port/$token/download"

        pool.execute {
            while (running.get() && !socket.isClosed) {
                try {
                    val client = socket.accept()
                    pool.execute { handleClient(client, token, item, safeName) }
                } catch (_: Exception) {
                    break
                }
            }
        }

        return Result.success(
            LanShareSession(
                url = baseUrl,
                directDownloadUrl = dlUrl,
                ipAddress = ip,
                port = port,
                fileName = safeName
            )
        )
    }

    private fun readLineBounded(input: InputStream, maxLen: Int = 8192): String? {
        val sb = StringBuilder()
        while (true) {
            val ch = input.read()
            if (ch == -1) {
                return if (sb.isEmpty()) null else sb.toString()
            }
            if (ch == '\n'.code) {
                if (sb.isNotEmpty() && sb[sb.length - 1] == '\r') {
                    sb.setLength(sb.length - 1)
                }
                return sb.toString()
            }
            if (sb.length >= maxLen) {
                throw IllegalArgumentException("Header line exceeds $maxLen bytes")
            }
            sb.append(ch.toChar())
        }
    }

    private fun resolveMimeType(fileName: String, mediaType: String): String {
        val ext = fileName.substringAfterLast('.', "").lowercase(Locale.US)
        return when (ext) {
            "mp4" -> "video/mp4"
            "mkv" -> "video/x-matroska"
            "webm" -> "video/webm"
            "mov" -> "video/quicktime"
            "mp3" -> "audio/mpeg"
            "m4a" -> "audio/mp4"
            "opus" -> "audio/opus"
            "ogg" -> "audio/ogg"
            "flac" -> "audio/flac"
            "wav" -> "audio/wav"
            "jpg", "jpeg" -> "image/jpeg"
            "png" -> "image/png"
            "webp" -> "image/webp"
            "gif" -> "image/gif"
            "srt" -> "text/plain"
            "vtt" -> "text/vtt"
            else -> when (mediaType.uppercase(Locale.US)) {
                "VIDEO" -> "video/mp4"
                "AUDIO" -> "audio/mpeg"
                "IMAGE" -> "image/jpeg"
                else -> "application/octet-stream"
            }
        }
    }

    private fun handleClient(
        socket: Socket,
        expectedToken: String,
        item: DownloadedMediaEntity,
        fileName: String
    ) {
        socket.use { client ->
            client.soTimeout = 15_000
            val inputStream = client.getInputStream()
            val requestLine = try {
                readLineBounded(inputStream, 8192) ?: return
            } catch (_: Exception) {
                return
            }
            val parts = requestLine.split(" ")
            val method = parts.getOrNull(0)?.uppercase(Locale.US) ?: "GET"
            val path = parts.getOrNull(1)?.substringBefore("?") ?: "/"
            val isHead = method == "HEAD"

            // Drain up to 64 bounded header lines
            var headerCount = 0
            try {
                while (true) {
                    val h = readLineBounded(inputStream, 8192) ?: break
                    if (h.isEmpty()) break
                    headerCount++
                    if (headerCount > 64) {
                        val out = client.getOutputStream()
                        val body = "431 Request Header Fields Too Large".toByteArray(Charsets.US_ASCII)
                        out.write("HTTP/1.1 431 Request Header Fields Too Large\r\nContent-Length: ${body.size}\r\nConnection: close\r\n\r\n".toByteArray(Charsets.US_ASCII))
                        out.write(body)
                        out.flush()
                        return
                    }
                }
            } catch (_: Exception) {
                return
            }

            val out = client.getOutputStream()
            when (path) {
                "/$expectedToken", "/$expectedToken/" -> {
                    val escapedTitle = escapeHtml(item.title.ifBlank { fileName })
                    val escapedName = escapeHtml(fileName)
                    val sizeMb = String.format("%.2f MB", item.fileSizeBytes / (1024.0 * 1024.0))
                    val html = """
                        <!DOCTYPE html><html lang="en"><head><meta charset="utf-8">
                        <meta name="viewport" content="width=device-width,initial-scale=1">
                        <title>Koi LAN Transfer — $escapedTitle</title>
                        <style>
                        body{margin:0;min-height:100vh;display:grid;place-items:center;background:#0D0C0B;color:#F6F1EA;font-family:system-ui,-apple-system,sans-serif;padding:24px}
                        .card{max-width:460px;width:100%;background:#191716;border:1px solid #2A2623;border-radius:24px;padding:28px}
                        .tag{font-family:ui-monospace,monospace;font-size:12px;color:#FF5E3A;letter-spacing:.1em}
                        h1{font-size:20px;margin:8px 0 6px}
                        p{color:#A59D96;font-size:14px;margin:0 0 20px;word-break:break-word}
                        a.btn{display:block;text-align:center;background:#FF5E3A;color:#0D0C0B;font-weight:700;padding:14px 18px;border-radius:14px;text-decoration:none}
                        </style></head><body><div class="card">
                        <div class="tag">KOI · LOCAL WI-FI TRANSFER</div>
                        <h1>$escapedTitle</h1>
                        <p>$escapedName · $sizeMb</p>
                        <a class="btn" href="/$expectedToken/download">↓ Download to PC</a>
                        </div></body></html>
                    """.trimIndent().toByteArray(Charsets.UTF_8)

                    val headers = "HTTP/1.1 200 OK\r\n" +
                        "Content-Type: text/html; charset=utf-8\r\n" +
                        "Content-Length: ${html.size}\r\n" +
                        "Connection: close\r\n\r\n"
                    out.write(headers.toByteArray(Charsets.US_ASCII))
                    if (!isHead) out.write(html)
                    out.flush()
                }
                "/$expectedToken/download" -> {
                    val uri = Uri.parse(item.mediaStoreUri)
                    val mime = resolveMimeType(fileName, item.mediaType)
                    val strippedName = fileName.replace("\r", "").replace("\n", "")
                    val asciiFallback = strippedName.replace(Regex("""[^\x20-\x7E]|["\\]"""), "_").ifBlank { "koi_media" }
                    val encodedName = URLEncoder.encode(strippedName, "UTF-8").replace("+", "%20")
                    val contentLength = runCatching {
                        context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { it.length }
                    }.getOrNull()?.takeIf { it > 0L }

                    val mediaInput = if (isHead) null else runCatching {
                        context.contentResolver.openInputStream(uri)
                    }.getOrNull()
                    if (!isHead && mediaInput == null) {
                        val body = "404 Not Found".toByteArray(Charsets.US_ASCII)
                        val headers = "HTTP/1.1 404 Not Found\r\nContent-Length: ${body.size}\r\nConnection: close\r\n\r\n"
                        out.write(headers.toByteArray(Charsets.US_ASCII))
                        out.write(body)
                        out.flush()
                        return
                    }

                    val headerBuilder = StringBuilder()
                        .append("HTTP/1.1 200 OK\r\n")
                        .append("Content-Type: ").append(mime).append("\r\n")
                        .append("Content-Disposition: attachment; filename=\"").append(asciiFallback).append("\"; filename*=UTF-8''").append(encodedName).append("\r\n")
                    if (contentLength != null) {
                        headerBuilder.append("Content-Length: ").append(contentLength).append("\r\n")
                    }
                    headerBuilder.append("Connection: close\r\n\r\n")
                    out.write(headerBuilder.toString().toByteArray(Charsets.US_ASCII))
                    if (isHead) {
                        out.flush()
                        return
                    }

                    val activeCount = activeTransfers.incrementAndGet()
                    if (activeCount > 0) _isTransferring.value = true
                    _transferProgress.value = 0.02f
                    var sentBytes = 0L
                    val totalBytes = contentLength ?: item.fileSizeBytes.takeIf { it > 0L } ?: 1L
                    try {
                        mediaInput?.use { input ->
                            val buffer = ByteArray(65_536)
                            while (running.get()) {
                                val read = input.read(buffer)
                                if (read <= 0) break
                                out.write(buffer, 0, read)
                                sentBytes += read
                                _transferProgress.value = (sentBytes.toFloat() / totalBytes.toFloat()).coerceIn(0.02f, 1f)
                            }
                        }
                        out.flush()
                        if (sentBytes > 0L) _transferProgress.value = 1f
                    } finally {
                        if (activeTransfers.decrementAndGet() <= 0) {
                            activeTransfers.set(0)
                            _isTransferring.value = false
                        }
                    }
                }
                else -> {
                    val body = "404 Not Found".toByteArray(Charsets.US_ASCII)
                    val headers = "HTTP/1.1 404 Not Found\r\nContent-Length: ${body.size}\r\nConnection: close\r\n\r\n"
                    out.write(headers.toByteArray(Charsets.US_ASCII))
                    if (!isHead) out.write(body)
                    out.flush()
                }
            }
        }
    }

    private fun escapeHtml(raw: String): String = raw
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")

    @Synchronized
    fun stop() {
        running.set(false)
        activeTransfers.set(0)
        _isTransferring.value = false
        _transferProgress.value = 0f
        runCatching { serverSocket?.close() }
        serverSocket = null
        runCatching { executor?.shutdownNow() }
        executor = null
    }
}
