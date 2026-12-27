package io.github.omkarspace.koi

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.decode.VideoFrameDecoder
import coil.disk.DiskCache
import coil.memory.MemoryCache
import io.github.omkarspace.koi.di.AppContainer
import io.github.omkarspace.koi.util.ExtractionLogger
import io.github.omkarspace.koi.util.MediaStoreVideoThumbnailFetcher
import com.yausername.aria2c.Aria2c
import com.yausername.ffmpeg.FFmpeg
import com.yausername.youtubedl_android.YoutubeDL
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean

class KoiApplication : Application(), ImageLoaderFactory {

    lateinit var container: AppContainer
        private set

    companion object {
        // Separated readiness gates: info fetching only needs YoutubeDL (no waiting on FFmpeg unpack!)
        val ytDlpReady = CompletableDeferred<Boolean>()
        val ffmpegReady = CompletableDeferred<Boolean>()
        val isAria2cReady = AtomicBoolean(false)
    }

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)

        // Initialize sequentially in dependency order to prevent shared directory race/contention:
        // 1. YoutubeDL first -> immediately unblocks info fetching
        // 2. FFmpeg second -> unblocks merging/audio conversion
        // 3. Aria2c last -> optional accelerator
        container.applicationScope.launch(Dispatchers.IO) {
            val ytOk = try {
                YoutubeDL.getInstance().init(this@KoiApplication)
                ExtractionLogger.log("YT-DLP", "YoutubeDL initialized")
                true
            } catch (t: Throwable) {
                ExtractionLogger.log("YT-DLP", "YoutubeDL init error: ${t.javaClass.simpleName}: ${t.message}")
                false
            }
            ytDlpReady.complete(ytOk)

            val ffOk = try {
                FFmpeg.getInstance().init(this@KoiApplication)
                ExtractionLogger.log("YT-DLP", "FFmpeg initialized")
                true
            } catch (t: Throwable) {
                ExtractionLogger.log("YT-DLP", "FFmpeg init error: ${t.javaClass.simpleName}: ${t.message}")
                false
            }
            ffmpegReady.complete(ffOk)

            try {
                Aria2c.getInstance().init(this@KoiApplication)
                isAria2cReady.set(true)
                ExtractionLogger.log("YT-DLP", "Aria2c initialized")
            } catch (t: Throwable) {
                ExtractionLogger.log("YT-DLP", "Aria2c init error: ${t.javaClass.simpleName}: ${t.message}")
            }

            // Silently keep bundled yt-dlp fresh after a short grace window so immediate launches
            // (e.g. Share Sheet) don't race binary updates against active executions.
            if (ytOk) {
                delay(4_000L)
                try {
                    container.ytDlpEngine.autoUpdateIfStale()
                } catch (_: Throwable) {}
            }
        }
    }

    override fun newImageLoader(): ImageLoader {
        return ImageLoader.Builder(this)
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizePercent(0.25)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("image_cache"))
                    .maxSizeBytes(128L * 1024L * 1024L)
                    .build()
            }
            .allowHardware(true)
            .components {
                add(MediaStoreVideoThumbnailFetcher.Factory(this@KoiApplication))
                add(VideoFrameDecoder.Factory())
            }
            .crossfade(true)
            .build()
    }
}
