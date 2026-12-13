package io.github.omkarspace.stow.domain.repository

import io.github.omkarspace.stow.domain.model.DownloadProgress
import io.github.omkarspace.stow.domain.model.MediaCandidate
import io.github.omkarspace.stow.domain.model.ParsedUrl
import kotlinx.coroutines.flow.Flow

interface MediaRepository {
    suspend fun extractMedia(parsedUrl: ParsedUrl): Result<List<MediaCandidate>>
    fun downloadCandidates(candidates: List<MediaCandidate>): Flow<Map<Int, DownloadProgress>>
    suspend fun isMediaAlreadyDownloaded(shortcode: String, slideIndex: Int = 0): Boolean
}
