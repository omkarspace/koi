package io.github.omkarspace.stow.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStore
import androidx.room.Room
import io.github.omkarspace.stow.core.config.AppConfig
import io.github.omkarspace.stow.data.engine.DownloadQueueManager
import io.github.omkarspace.stow.data.engine.YtDlpEngine
import io.github.omkarspace.stow.data.extractor.EmbedHttpExtractor
import io.github.omkarspace.stow.data.extractor.EphemeralWebViewExtractor
import io.github.omkarspace.stow.data.extractor.MediaExtractorChain
import io.github.omkarspace.stow.data.extractor.MultiPlatformExtractor
import io.github.omkarspace.stow.data.local.StowDatabase
import io.github.omkarspace.stow.data.local.DownloadedMediaDao
import io.github.omkarspace.stow.data.local.MIGRATION_3_4
import io.github.omkarspace.stow.data.local.MIGRATION_4_5
import io.github.omkarspace.stow.data.local.MIGRATION_5_6
import io.github.omkarspace.stow.data.local.MediaStoreWriter
import io.github.omkarspace.stow.data.local.QueueTaskDao
import io.github.omkarspace.stow.data.player.AudioPlayerController
import io.github.omkarspace.stow.data.remote.api.GitHubReleaseApi
import io.github.omkarspace.stow.data.remote.api.HttpApiClient
import io.github.omkarspace.stow.data.remote.api.RemoteConfigApi
import io.github.omkarspace.stow.data.repository.LibraryRepositoryImpl
import io.github.omkarspace.stow.data.repository.MediaRepositoryImpl
import io.github.omkarspace.stow.data.repository.RemoteConfigRepositoryImpl
import io.github.omkarspace.stow.data.repository.UserPrefsRepositoryImpl
import io.github.omkarspace.stow.domain.repository.LibraryRepository
import io.github.omkarspace.stow.domain.repository.MediaRepository
import io.github.omkarspace.stow.domain.repository.RemoteConfigRepository
import io.github.omkarspace.stow.domain.repository.UserPrefsRepository
import io.github.omkarspace.stow.domain.usecase.DownloadMediaUseCase
import io.github.omkarspace.stow.domain.usecase.EnqueuePlaylistUseCase
import io.github.omkarspace.stow.domain.usecase.ExtractMediaUseCase
import io.github.omkarspace.stow.domain.usecase.RefreshConfigUseCase
import io.github.omkarspace.stow.domain.usecase.ValidateUrlUseCase
import io.github.omkarspace.stow.util.AppUpdateChecker
import io.github.omkarspace.stow.util.ExtractionLogger
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "stow_prefs")

/**
 * Manual dependency injection container for Stow.
 * Keeps startup lightweight via lazy singletons with clear layer separation:
 * Core/Network -> API -> Persistence/Engine -> Repositories -> Use Cases.
 */
class AppContainer(private val context: Context) {

    val applicationScope: CoroutineScope by lazy {
        val handler = CoroutineExceptionHandler { _, throwable ->
            ExtractionLogger.log("APP", "Background error: ${throwable.javaClass.simpleName}: ${throwable.message}")
        }
        CoroutineScope(SupervisorJob() + Dispatchers.IO + handler)
    }

    val appVersionName: String by lazy {
        try {
            val info = context.packageManager.getPackageInfo(context.packageName, 0)
            info.versionName ?: "1.0.0"
        } catch (_: Exception) {
            "1.0.0"
        }
    }

    val json: Json by lazy {
        Json {
            ignoreUnknownKeys = true
            isLenient = true
            coerceInputValues = true
            encodeDefaults = true
        }
    }

    val okHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(AppConfig.HTTP_CONNECT_TIMEOUT_SEC, TimeUnit.SECONDS)
            .readTimeout(AppConfig.HTTP_READ_TIMEOUT_SEC, TimeUnit.SECONDS)
            .build()
    }

    // Scalable API Layer
    val httpApiClient: HttpApiClient by lazy {
        HttpApiClient(okHttpClient, json)
    }

    val gitHubReleaseApi: GitHubReleaseApi by lazy {
        GitHubReleaseApi(httpApiClient)
    }

    val remoteConfigApi: RemoteConfigApi by lazy {
        RemoteConfigApi(httpApiClient)
    }

    val appUpdateChecker: AppUpdateChecker by lazy {
        AppUpdateChecker(gitHubReleaseApi)
    }

    // Local Persistence
    val database: StowDatabase by lazy {
        Room.databaseBuilder(
            context.applicationContext,
            StowDatabase::class.java,
            "stow.db"
        )
            .addMigrations(MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6)
            .fallbackToDestructiveMigrationFrom(1, 2)
            .build()
    }

    val downloadedMediaDao: DownloadedMediaDao by lazy {
        database.downloadedMediaDao()
    }

    val queueTaskDao: QueueTaskDao by lazy {
        database.queueTaskDao()
    }

    val dataStore: DataStore<Preferences> by lazy {
        context.dataStore
    }

    // Repositories
    val userPrefsRepository: UserPrefsRepository by lazy {
        UserPrefsRepositoryImpl(dataStore)
    }

    val remoteConfigRepository: RemoteConfigRepository by lazy {
        RemoteConfigRepositoryImpl(context, dataStore, remoteConfigApi, json)
    }

    val libraryRepository: LibraryRepository by lazy {
        LibraryRepositoryImpl(context, downloadedMediaDao)
    }

    // Extractors & Media Engine
    val embedHttpExtractor: EmbedHttpExtractor by lazy {
        EmbedHttpExtractor(
            baseOkHttpClient = okHttpClient,
            instagramCookiesProvider = {
                val prefs = userPrefsRepository.getDownloadPrefsSnapshot()
                if (prefs.cookiesEnabled && ytDlpEngine.hasCookies()) {
                    io.github.omkarspace.stow.util.NetscapeCookieFormatter.extractCookieHeaderForDomain(
                        ytDlpEngine.readCookiesText(),
                        "instagram.com"
                    )
                } else {
                    null
                }
            }
        )
    }

    val ephemeralWebViewExtractor: EphemeralWebViewExtractor by lazy {
        EphemeralWebViewExtractor(context)
    }

    val multiPlatformExtractor: MultiPlatformExtractor by lazy {
        MultiPlatformExtractor(okHttpClient, json)
    }

    val mediaExtractorChain: MediaExtractorChain by lazy {
        MediaExtractorChain(
            remoteConfigRepository = remoteConfigRepository,
            strategies = mapOf(
                embedHttpExtractor.id to embedHttpExtractor,
                ephemeralWebViewExtractor.id to ephemeralWebViewExtractor
            ),
            multiPlatformExtractor = multiPlatformExtractor
        )
    }

    val mediaStoreWriter: MediaStoreWriter by lazy {
        MediaStoreWriter(context, okHttpClient)
    }

    val audioPlayerController: AudioPlayerController by lazy {
        AudioPlayerController(
            context = context.applicationContext,
            downloadedMediaDao = downloadedMediaDao,
            persistenceScope = applicationScope
        )
    }

    val mediaProcessor: io.github.omkarspace.stow.data.engine.StowMediaProcessor by lazy {
        io.github.omkarspace.stow.data.engine.StowMediaProcessor(context.applicationContext)
    }

    val lanShareServer: io.github.omkarspace.stow.util.LanShareServer by lazy {
        io.github.omkarspace.stow.util.LanShareServer(context.applicationContext)
    }

    val ytDlpEngine: YtDlpEngine by lazy {
        YtDlpEngine(
            context = context.applicationContext,
            mediaStoreWriter = mediaStoreWriter,
            downloadedMediaDao = downloadedMediaDao,
            userPrefsRepository = userPrefsRepository
        )
    }

    val downloadQueueManager: DownloadQueueManager by lazy {
        DownloadQueueManager(
            context = context.applicationContext,
            ytDlpEngine = ytDlpEngine,
            queueTaskDao = queueTaskDao,
            userPrefsRepository = userPrefsRepository,
            json = json,
            applicationScope = applicationScope,
            mediaStoreWriter = mediaStoreWriter,
            downloadedMediaDao = downloadedMediaDao
        )
    }

    val mediaRepository: MediaRepository by lazy {
        MediaRepositoryImpl(
            context = context,
            extractorChain = mediaExtractorChain,
            mediaStoreWriter = mediaStoreWriter,
            downloadedMediaDao = downloadedMediaDao,
            userPrefsRepository = userPrefsRepository,
            okHttpClient = okHttpClient,
            validateUrlUseCase = validateUrlUseCase,
            applicationScope = applicationScope
        )
    }

    // Domain Use Cases
    val validateUrlUseCase: ValidateUrlUseCase by lazy {
        ValidateUrlUseCase()
    }

    val extractMediaUseCase: ExtractMediaUseCase by lazy {
        ExtractMediaUseCase(mediaRepository)
    }

    val downloadMediaUseCase: DownloadMediaUseCase by lazy {
        DownloadMediaUseCase(mediaRepository)
    }

    val enqueuePlaylistUseCase: EnqueuePlaylistUseCase by lazy {
        EnqueuePlaylistUseCase(downloadQueueManager)
    }

    val refreshConfigUseCase: RefreshConfigUseCase by lazy {
        RefreshConfigUseCase(remoteConfigRepository)
    }
}
