package io.github.omkarspace.stow.domain.usecase

import io.github.omkarspace.stow.domain.model.DownloadProgress
import io.github.omkarspace.stow.domain.model.MediaCandidate
import io.github.omkarspace.stow.domain.repository.MediaRepository
import kotlinx.coroutines.flow.Flow

class DownloadMediaUseCase(
    private val mediaRepository: MediaRepository
) {
    operator fun invoke(candidates: List<MediaCandidate>): Flow<Map<Int, DownloadProgress>> {
        return mediaRepository.downloadCandidates(candidates)
    }
}

