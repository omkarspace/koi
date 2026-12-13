package io.github.omkarspace.stow.domain.usecase

import io.github.omkarspace.stow.domain.model.MediaCandidate
import io.github.omkarspace.stow.domain.model.ParsedUrl
import io.github.omkarspace.stow.domain.repository.MediaRepository

class ExtractMediaUseCase(
    private val mediaRepository: MediaRepository
) {
    suspend operator fun invoke(parsedUrl: ParsedUrl): Result<List<MediaCandidate>> {
        return mediaRepository.extractMedia(parsedUrl)
    }
}

