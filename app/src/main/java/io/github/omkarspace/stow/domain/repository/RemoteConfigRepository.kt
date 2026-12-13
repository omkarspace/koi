package io.github.omkarspace.stow.domain.repository

import io.github.omkarspace.stow.data.remote.dto.ParserConfigDto

interface RemoteConfigRepository {
    suspend fun getActiveConfig(forceRefresh: Boolean = false): ParserConfigDto
    suspend fun refreshConfig(force: Boolean = true): Result<Unit>
}

