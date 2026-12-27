package io.github.omkarspace.koi.data.repository

import android.content.Context
import android.net.Uri
import io.github.omkarspace.koi.data.engine.YtDlpEngine
import io.github.omkarspace.koi.data.extractor.MediaExtractorChain
import io.github.omkarspace.koi.data.local.DownloadedMediaDao
import io.github.omkarspace.koi.data.local.DownloadedMediaEntity
import io.github.omkarspace.koi.data.local.MediaStoreWriter
import io.github.omkarspace.koi.data.local.SaveOptions
import io.github.omkarspace.koi.domain.model.AppError
import io.github.omkarspace.koi.domain.model.CustomThrowable
import io.github.omkarspace.koi.domain.model.DownloadProgress
import io.github.omkarspace.koi.domain.model.MediaCandidate
import io.github.omkarspace.koi.domain.model.MediaType
import io.github.omkarspace.koi.domain.model.ParsedUrl
import io.github.omkarspace.koi.domain.model.UrlKind
import io.github.omkarspace.koi.domain.repository.MediaRepository
import io.github.omkarspace.koi.domain.repository.UserPrefsRepository
import io.github.omkarspace.koi.domain.usecase.ValidateUrlUseCase
import io.github.omkarspace.koi.util.NotificationHelper
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request

class MediaRepositoryImpl(
    private val context: Context,
    private val extractorChain: MediaExtractorChain,
    private val mediaStoreWriter: MediaStoreWriter,
    private val downloadedMediaDao: DownloadedMediaDao,
    private val userPrefsRepository: UserPrefsRepository,
    private val okHttpClient: OkHttpClient,
    private val validateUrlUseCase: ValidateUrlUseCase,
    private val applicationScope: CoroutineScope
) : MediaRepository {

    override suspend fun extractMedia(parsedUrl: ParsedUrl): Result<List<MediaCandidate>> {
        val needsRedirect = parsedUrl.kind != UrlKind.HIGHLIGHT &&
            parsedUrl.kind != UrlKind.STORY && (
            parsedUrl.rawUrl.contains("/share/", ignoreCase = true) ||
                parsedUrl.rawUrl.contains("/s/", ignoreCase = true) ||
                parsedUrl.rawUrl.contains("pin.it/", ignoreCase = true) ||
                parsedUrl.rawUrl.contains("vm.tiktok.com/", ignoreCase = true) ||
                parsedUrl.rawUrl.contains("vt.tiktok.com/", ignoreCase = true) ||
                parsedUrl.rawUrl.contains("tiktok.com/t/", ignoreCase = true)
            )
        val resolvedUrl = if (needsRedirect) {
            resolveRedirect(parsedUrl)
        } else {
            parsedUrl
        }
        val preferDataSaver = userPrefsRepository.qualityPreference.first() == "DATA_SAVER"
        val allowThirdPartyFallback = userPrefsRepository.thirdPartyFallbackEnabled.first()
        return extractorChain.extract(
            parsedUrl = resolvedUrl,
            preferDataSaver = preferDataSaver,
            allowThirdPartyFallback = allowThirdPartyFallback
        )
    }

    private suspend fun resolveRedirect(parsedUrl: ParsedUrl): ParsedUrl = withContext(Dispatchers.IO) {
        try {
            val request = Request.Builder()
                .url(parsedUrl.rawUrl)
                .header("User-Agent", "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36")
                .build()
            okHttpClient.newCall(request).execute().use { response ->
                val finalUrl = response.request.url.toString()
                if (finalUrl != parsedUrl.rawUrl) {
                    validateUrlUseCase(finalUrl).getOrNull() ?: parsedUrl
                } else {
                    parsedUrl
                }
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Exception) {
            parsedUrl
        }
    }

    override suspend fun isMediaAlreadyDownloaded(shortcode: String, slideIndex: Int): Boolean = withContext(Dispatchers.IO) {
        val existing = downloadedMediaDao.findExisting(shortcode, slideIndex) ?: return@withContext false
        try {
            context.contentResolver.openAssetFileDescriptor(Uri.parse(existing.mediaStoreUri), "r")?.use { true } ?: false
        } catch (_: Exception) {
            false
        }
    }

    override fun downloadCandidates(candidates: List<MediaCandidate>): Flow<Map<Int, DownloadProgress>> {
        val initialMap = candidates.associate { it.slideIndex to (DownloadProgress.Queued as DownloadProgress) }
        val progressState = MutableStateFlow(initialMap)

        applicationScope.launch(Dispatchers.IO) {
            val prefs = userPrefsRepository.getDownloadPrefsSnapshot()
            val currentMap = initialMap.toMutableMap()

            for (candidate in candidates) {
                val key = candidate.slideIndex
                if (prefs.chargingOnly && !mediaStoreWriter.isCharging()) {
                    currentMap[key] = DownloadProgress.Failed(AppError.ChargingOnlyBlocked)
                    progressState.value = currentMap.toMap()
                    continue
                }
                val resolvedAlbum = YtDlpEngine.resolveAlbumPath(
                    baseAlbum = prefs.albumName,
                    platform = candidate.platform.displayName,
                    sortByPlatformSubfolder = prefs.sortByPlatformSubfolder
                )
                val saveOptions = SaveOptions(
                    wifiOnly = prefs.wifiOnly,
                    fileNamingPattern = prefs.namingPattern,
                    filenameTemplate = prefs.filenameTemplate,
                    albumName = resolvedAlbum,
                    customOutputTreeUri = prefs.customOutputTreeUri
                )
                currentMap[key] = DownloadProgress.Running(bytesRead = 0, totalBytes = 0, percent = 0)
                progressState.value = currentMap.toMap()

                val result = mediaStoreWriter.downloadToGallery(candidate, saveOptions) { bytesRead, totalBytes, percent ->
                    currentMap[key] = DownloadProgress.Running(bytesRead, totalBytes, percent)
                    progressState.value = currentMap.toMap()
                    NotificationHelper.notifyProgress(context, candidate.shortcode, percent)
                }

                if (result.isSuccess) {
                    val meta = result.getOrThrow()
                    if (!prefs.incognitoMode) {
                        downloadedMediaDao.upsertPreservingMeta(
                            DownloadedMediaEntity(
                                shortcode = candidate.shortcode,
                                slideIndex = candidate.slideIndex,
                                mediaType = candidate.mediaType.name,
                                mediaStoreUri = meta.mediaStoreUri,
                                fileName = meta.fileName,
                                fileSizeBytes = meta.fileSize,
                                sourceUrl = candidate.sourceUrl ?: "https://www.instagram.com/p/${candidate.shortcode}/",
                                createdAtMs = System.currentTimeMillis(),
                                caption = candidate.caption.orEmpty(),
                                creatorHandle = candidate.creatorHandle.orEmpty(),
                                platform = candidate.platform.name,
                                tag = YtDlpEngine.buildSmartAutoTag(
                                    platform = candidate.platform.displayName,
                                    creatorHandle = candidate.creatorHandle.orEmpty()
                                )
                            )
                        )
                    }
                    val mime = when (candidate.mediaType) {
                        MediaType.VIDEO -> "video/*"
                        MediaType.AUDIO -> "audio/*"
                        MediaType.IMAGE -> "image/*"
                    }
                    NotificationHelper.cancelProgress(context)
                    NotificationHelper.notifyCompleted(context, meta.fileName, meta.mediaStoreUri, mime)
                    currentMap[key] = DownloadProgress.Completed(meta.mediaStoreUri, meta.fileName)
                } else {
                    NotificationHelper.cancelProgress(context)
                    val appError = (result.exceptionOrNull() as? CustomThrowable)?.appError
                        ?: AppError.StorageError(result.exceptionOrNull()?.message ?: "Unknown download error")
                    currentMap[key] = DownloadProgress.Failed(appError)
                }
                progressState.value = currentMap.toMap()
            }
        }

        return progressState.asStateFlow()
    }
}
