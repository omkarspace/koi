package io.github.omkarspace.koi.domain.repository

import io.github.omkarspace.koi.data.remote.dto.ParserConfigDto

interface RemoteConfigRepository {
    suspend fun getActiveConfig(forceRefresh: Boolean = false): ParserConfigDto
    suspend fun refreshConfig(force: Boolean = true): Result<Unit>
}

