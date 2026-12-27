package io.github.omkarspace.koi.data.engine

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.webkit.MimeTypeMap
import androidx.core.content.FileProvider
import io.github.omkarspace.koi.util.ExtractionLogger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

enum class ShareReadyPreset(
    val label: String,
    val badge: String,
    val targetMb: Double,
    val outputExt: String,
    val mimeType: String
) {
    DISCORD_10MB("Fit for Discord (<10 MB)", "DISCORD", 9.2, "mp4", "video/mp4"),
    WHATSAPP_16MB("Fit for WhatsApp (<16 MB)", "WHATSAPP", 14.8, "mp4", "video/mp4"),
    CLIP_TO_GIF("Convert to Crisp GIF", "GIF", 8.0, "gif", "image/gif"),
    CLEAN_SHARE("Clean Share (Strip Metadata)", "CLEAN", 0.0, "mp4", "video/mp4")
}

data class ProcessedMediaOutput(
    val file: File,
    val fileName: String,
    val sizeBytes: Long,
    val mimeType: String
)

/**
 * 100% on-device FFmpeg media toolkit built on Stow's bundled libffmpeg.so binary.
 * Powers 1-tap Fit for Discord (<10 MB), Fit for WhatsApp (<16 MB), high-quality GIF conversion,
 * and lossless metadata stripping ("Clean Share") with zero cloud uploads.
 */
class StowMediaProcessor(
    private val context: Context
) {
    companion object {
        /**
         * Computes target H.264 video bitrate (kbps) to reliably fit inside a size ceiling (MB)
         * after reserving audio bitrate and container overhead (~6%).
         */
        fun computeTargetVideoBitrateKbps(
            durationSec: Int,
            targetMb: Double,
            audioKbps: Int = 96
        ): Int {
            val safeDuration = durationSec.coerceAtLeast(1)
            val usableBits = targetMb * 1024.0 * 1024.0 * 8.0 * 0.94
            val totalKbps = (usableBits / safeDuration / 1000.0).toInt()
            return (totalKbps - audioKbps).coerceIn(180, 6_000)
        }
    }

    private fun resolveFfmpegBinary(): Pair<File, String?>? {
        val nativeDir = File(context.applicationInfo.nativeLibraryDir)
        val unpackedBin = File(context.noBackupFilesDir, "youtubedl-android/packages/ffmpeg/usr/bin/ffmpeg")
        val unpackedLib = File(context.noBackupFilesDir, "youtubedl-android/packages/ffmpeg/usr/lib")
        if (unpackedBin.exists() && unpackedBin.canExecute()) {
            val ldPath = listOfNotNull(
                unpackedLib.takeIf { it.exists() }?.absolutePath,
                nativeDir.takeIf { it.exists() }?.absolutePath
            ).joinToString(":")
            return unpackedBin to ldPath.ifBlank { null }
        }
        val soBin = File(nativeDir, "libffmpeg.so")
        if (soBin.exists()) {
            return soBin to nativeDir.absolutePath
        }
        return null
    }

    suspend fun processLocalMedia(
        sourceUri: String,
        baseTitle: String,
        preset: ShareReadyPreset,
        durationSecHint: Int = 0
    ): Result<ProcessedMediaOutput> = withContext(Dispatchers.IO) {
        val ffmpegResolved = resolveFfmpegBinary()
            ?: return@withContext Result.failure(IllegalStateException("FFmpeg binary is still initializing — try again in a few seconds."))

        val workDir = File(context.cacheDir, "exports/processed").apply { mkdirs() }
        // Clean up previous processed artifacts older than 30 minutes
        workDir.listFiles()?.forEach { old ->
            if (System.currentTimeMillis() - old.lastModified() > 30 * 60 * 1000L) old.delete()
        }

        val inputFile = File(workDir, "in_${UUID.randomUUID()}.tmp")
        var proc: Process? = null
        try {
            val uri = Uri.parse(sourceUri)
            context.contentResolver.openInputStream(uri)?.use { input ->
                inputFile.outputStream().use { out -> input.copyTo(out) }
            } ?: return@withContext Result.failure(IllegalStateException("Could not open media file"))

            val detectedDuration = durationSecHint.takeIf { it > 0 } ?: probeDurationSec(inputFile)
            val safeName = baseTitle.replace(Regex("""[^A-Za-z0-9_\- ]"""), "").trim().take(36).ifBlank { "Koi_Clip" }
            val resolvedExt = if (preset == ShareReadyPreset.CLEAN_SHARE) {
                resolveSourceExtension(uri) ?: preset.outputExt
            } else {
                preset.outputExt
            }
            val resolvedMime = if (preset == ShareReadyPreset.CLEAN_SHARE) {
                MimeTypeMap.getSingleton().getMimeTypeFromExtension(resolvedExt) ?: preset.mimeType
            } else {
                preset.mimeType
            }
            val outName = "${safeName}_${preset.badge.lowercase()}_${UUID.randomUUID().toString().take(8)}.$resolvedExt"
            val outFile = File(workDir, outName)
            if (outFile.exists()) outFile.delete()

            val args = buildFfmpegArgs(
                ffmpegPath = ffmpegResolved.first.absolutePath,
                inputPath = inputFile.absolutePath,
                outputPath = outFile.absolutePath,
                preset = preset,
                durationSec = detectedDuration,
                outputExt = resolvedExt
            )

            ExtractionLogger.log("FFMPEG", "Running ${preset.badge} on ${inputFile.length() / 1024}KB (${detectedDuration}s)")
            val pb = ProcessBuilder(args).redirectErrorStream(true)
            ffmpegResolved.second?.let { pb.environment()["LD_LIBRARY_PATH"] = it }
            proc = pb.start()
            val tailBuf = ArrayDeque<String>(64)
            proc.inputStream.bufferedReader().use { reader ->
                while (true) {
                    currentCoroutineContext().ensureActive()
                    val line = reader.readLine() ?: break
                    if (tailBuf.size >= 40) tailBuf.removeFirst()
                    tailBuf.addLast(line)
                }
            }
            currentCoroutineContext().ensureActive()
            val exitCode = proc.waitFor()
            val logTail = tailBuf.joinToString("\n").takeLast(400)

            if (exitCode != 0 || !outFile.exists() || outFile.length() == 0L) {
                ExtractionLogger.log("FFMPEG", "Failed (exit=$exitCode): $logTail")
                return@withContext Result.failure(IllegalStateException("FFmpeg processing failed (exit $exitCode)"))
            }

            ExtractionLogger.log("FFMPEG", "Success: $outName (${outFile.length() / 1024}KB)")
            Result.success(
                ProcessedMediaOutput(
                    file = outFile,
                    fileName = outName,
                    sizeBytes = outFile.length(),
                    mimeType = resolvedMime
                )
            )
        } catch (ce: CancellationException) {
            proc?.let { if (it.isAlive) it.destroyForcibly() }
            throw ce
        } catch (e: Exception) {
            ExtractionLogger.log("FFMPEG", "Error: ${e.message}")
            Result.failure(e)
        } finally {
            proc?.let { if (it.isAlive) it.destroyForcibly() }
            inputFile.delete()
        }
    }

    private fun resolveSourceExtension(uri: Uri): String? {
        val fromMime = context.contentResolver.getType(uri)
            ?.let { MimeTypeMap.getSingleton().getExtensionFromMimeType(it) }
            ?.lowercase()
            ?.takeIf { it.isNotBlank() }
        if (fromMime != null) return fromMime
        val fromPath = uri.lastPathSegment?.substringAfterLast('.', "")?.lowercase()
            ?.takeIf { it.isNotBlank() && it.length <= 5 && it.all { ch -> ch.isLetterOrDigit() } }
        return fromPath
    }

    private fun buildFfmpegArgs(
        ffmpegPath: String,
        inputPath: String,
        outputPath: String,
        preset: ShareReadyPreset,
        durationSec: Int,
        outputExt: String = preset.outputExt
    ): List<String> {
        return when (preset) {
            ShareReadyPreset.CLEAN_SHARE -> buildList {
                add(ffmpegPath)
                add("-y")
                add("-i")
                add(inputPath)
                add("-map_metadata")
                add("-1")
                add("-c")
                add("copy")
                if (outputExt.lowercase() in setOf("mp4", "m4a", "mov")) {
                    add("-movflags")
                    add("+faststart")
                }
                add(outputPath)
            }
            ShareReadyPreset.DISCORD_10MB -> {
                val vBitrate = computeTargetVideoBitrateKbps(durationSec, targetMb = 9.2, audioKbps = 96)
                val scale = if (vBitrate < 700) "scale='min(854,iw)':-2" else "scale='min(1280,iw)':-2"
                listOf(
                    ffmpegPath, "-y", "-i", inputPath,
                    "-map_metadata", "-1",
                    "-vf", scale,
                    "-c:v", "libx264", "-preset", "veryfast",
                    "-b:v", "${vBitrate}k", "-maxrate", "${(vBitrate * 1.15).toInt()}k", "-bufsize", "${(vBitrate * 2)}k",
                    "-pix_fmt", "yuv420p",
                    "-c:a", "aac", "-b:a", "96k",
                    "-movflags", "+faststart",
                    outputPath
                )
            }
            ShareReadyPreset.WHATSAPP_16MB -> {
                val vBitrate = computeTargetVideoBitrateKbps(durationSec, targetMb = 14.8, audioKbps = 128)
                listOf(
                    ffmpegPath, "-y", "-i", inputPath,
                    "-map_metadata", "-1",
                    "-vf", "scale='min(1280,iw)':-2",
                    "-c:v", "libx264", "-profile:v", "main", "-preset", "veryfast",
                    "-b:v", "${vBitrate}k", "-maxrate", "${(vBitrate * 1.15).toInt()}k", "-bufsize", "${(vBitrate * 2)}k",
                    "-pix_fmt", "yuv420p",
                    "-c:a", "aac", "-b:a", "128k",
                    "-movflags", "+faststart",
                    outputPath
                )
            }
            ShareReadyPreset.CLIP_TO_GIF -> listOf(
                ffmpegPath, "-y", "-t", "15", "-i", inputPath,
                "-vf", "fps=12,scale=480:-1:flags=lanczos,split[s0][s1];[s0]palettegen=max_colors=128[p];[s1][p]paletteuse=dither=bayer",
                "-loop", "0",
                outputPath
            )
        }
    }

    private fun probeDurationSec(file: File): Int {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(file.absolutePath)
            val ms = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            (ms / 1000L).toInt().coerceAtLeast(1)
        } catch (_: Exception) {
            30
        } finally {
            runCatching { retriever.release() }
        }
    }

    fun shareProcessedOutput(output: ProcessedMediaOutput) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", output.file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = output.mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            clipData = ClipData.newRawUri(output.fileName, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(intent, "Share ${output.fileName}").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(chooser)
    }
}
