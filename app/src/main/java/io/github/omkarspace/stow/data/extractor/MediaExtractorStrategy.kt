package io.github.omkarspace.stow.data.extractor

import io.github.omkarspace.stow.data.remote.dto.StrategyDto
import io.github.omkarspace.stow.domain.model.MediaCandidate
import io.github.omkarspace.stow.domain.model.ParsedUrl

interface MediaExtractorStrategy {
    val id: String
    suspend fun extract(
        parsedUrl: ParsedUrl,
        strategyConfig: StrategyDto,
        userAgent: String
    ): Result<List<MediaCandidate>>
}

