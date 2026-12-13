package io.github.omkarspace.koi.data.extractor

import io.github.omkarspace.koi.data.remote.dto.StrategyDto
import io.github.omkarspace.koi.domain.model.MediaCandidate
import io.github.omkarspace.koi.domain.model.ParsedUrl

interface MediaExtractorStrategy {
    val id: String
    suspend fun extract(
        parsedUrl: ParsedUrl,
        strategyConfig: StrategyDto,
        userAgent: String
    ): Result<List<MediaCandidate>>
}

