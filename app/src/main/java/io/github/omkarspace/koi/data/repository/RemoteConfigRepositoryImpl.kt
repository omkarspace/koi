package io.github.omkarspace.koi.data.repository

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import io.github.omkarspace.koi.core.config.AppConfig
import io.github.omkarspace.koi.data.remote.api.ApiResult
import io.github.omkarspace.koi.data.remote.api.RemoteConfigApi
import io.github.omkarspace.koi.data.remote.dto.ParserConfigDto
import io.github.omkarspace.koi.domain.repository.RemoteConfigRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.io.InputStreamReader

class RemoteConfigRepositoryImpl(
    private val context: Context,
    private val dataStore: DataStore<Preferences>,
    private val remoteConfigApi: RemoteConfigApi,
    private val json: Json
) : RemoteConfigRepository {

    companion object {
        val KEY_CONFIG_JSON = stringPreferencesKey("config_json")
        val KEY_CONFIG_ETAG = stringPreferencesKey("config_etag")
        val KEY_CONFIG_LAST_SYNC = longPreferencesKey("config_last_sync_ms")
    }

    override suspend fun getActiveConfig(forceRefresh: Boolean): ParserConfigDto = withContext(Dispatchers.IO) {
        val prefs = dataStore.data.first()
        val cachedJson = prefs[KEY_CONFIG_JSON]
        val cachedEtag = prefs[KEY_CONFIG_ETAG] ?: ""
        val lastSyncMs = prefs[KEY_CONFIG_LAST_SYNC] ?: 0L
        val now = System.currentTimeMillis()

        val cachedConfig = parseConfigOrNull(cachedJson)
        val ttlMs = (cachedConfig?.configTtlHours ?: AppConfig.DEFAULT_CONFIG_TTL_HOURS) * 3600_000L

        if (!forceRefresh && cachedConfig != null && (now - lastSyncMs < ttlMs)) {
            return@withContext cachedConfig
        }

        when (val result = remoteConfigApi.fetchConfigRaw(cachedEtag.ifBlank { null })) {
            is ApiResult.NotModified -> {
                if (cachedConfig != null) {
                    dataStore.edit { it[KEY_CONFIG_LAST_SYNC] = now }
                    return@withContext cachedConfig
                }
            }
            is ApiResult.Success -> {
                val parsed = parseConfigOrNull(result.data)
                if (parsed != null && parsed.schemaVersion <= AppConfig.SUPPORTED_CONFIG_SCHEMA_VERSION) {
                    dataStore.edit { mutablePrefs ->
                        mutablePrefs[KEY_CONFIG_JSON] = result.data
                        mutablePrefs[KEY_CONFIG_ETAG] = result.etag ?: ""
                        mutablePrefs[KEY_CONFIG_LAST_SYNC] = now
                    }
                    return@withContext parsed
                }
            }
            else -> Unit
        }

        cachedConfig ?: loadBundledDefaultConfig()
    }

    override suspend fun refreshConfig(force: Boolean): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val prefs = dataStore.data.first()
            val cachedJson = prefs[KEY_CONFIG_JSON]
            val cachedEtag = prefs[KEY_CONFIG_ETAG] ?: ""
            val cachedConfig = parseConfigOrNull(cachedJson)
            val now = System.currentTimeMillis()
            if (!force && cachedConfig != null) {
                val lastSyncMs = prefs[KEY_CONFIG_LAST_SYNC] ?: 0L
                val ttlMs = cachedConfig.configTtlHours * 3600_000L
                if (now - lastSyncMs < ttlMs) return@withContext Result.success(Unit)
            }
            when (val result = remoteConfigApi.fetchConfigRaw(cachedEtag.ifBlank { null })) {
                is ApiResult.NotModified -> {
                    dataStore.edit { it[KEY_CONFIG_LAST_SYNC] = now }
                    Result.success(Unit)
                }
                is ApiResult.Success -> {
                    val parsed = parseConfigOrNull(result.data)
                    if (parsed != null && parsed.schemaVersion <= AppConfig.SUPPORTED_CONFIG_SCHEMA_VERSION) {
                        dataStore.edit { mutablePrefs ->
                            mutablePrefs[KEY_CONFIG_JSON] = result.data
                            mutablePrefs[KEY_CONFIG_ETAG] = result.etag ?: ""
                            mutablePrefs[KEY_CONFIG_LAST_SYNC] = now
                        }
                        Result.success(Unit)
                    } else {
                        Result.failure(IllegalStateException("Invalid or unsupported remote parser schema"))
                    }
                }
                is ApiResult.HttpError -> Result.failure(IllegalStateException("HTTP ${result.code}: ${result.message}"))
                is ApiResult.NetworkError -> Result.failure(result.cause)
                is ApiResult.ParseError -> Result.failure(result.cause)
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun parseConfigOrNull(rawJson: String?): ParserConfigDto? {
        if (rawJson.isNullOrBlank()) return null
        return try {
            json.decodeFromString<ParserConfigDto>(rawJson)
        } catch (_: Exception) {
            null
        }
    }

    private fun loadBundledDefaultConfig(): ParserConfigDto {
        return context.assets.open("default_config.json").use { stream ->
            InputStreamReader(stream).use { reader ->
                json.decodeFromString<ParserConfigDto>(reader.readText())
            }
        }
    }
}
