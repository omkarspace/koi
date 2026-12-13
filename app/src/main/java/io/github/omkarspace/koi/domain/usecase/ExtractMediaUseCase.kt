package io.github.omkarspace.koi.domain.usecase

import io.github.omkarspace.koi.domain.model.MediaCandidate
import io.github.omkarspace.koi.domain.model.ParsedUrl
import io.github.omkarspace.koi.domain.repository.MediaRepository

class ExtractMediaUseCase(
    private val mediaRepository: MediaRepository
) {
    suspend operator fun invoke(parsedUrl: ParsedUrl): Result<List<MediaCandidate>> {
        return mediaRepository.extractMedia(parsedUrl)
    }
}

