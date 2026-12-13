package io.github.omkarspace.koi.domain.usecase

import io.github.omkarspace.koi.domain.repository.RemoteConfigRepository

class RefreshConfigUseCase(
    private val remoteConfigRepository: RemoteConfigRepository
) {
    suspend operator fun invoke(force: Boolean = true): Result<Unit> {
        return remoteConfigRepository.refreshConfig(force)
    }
}

