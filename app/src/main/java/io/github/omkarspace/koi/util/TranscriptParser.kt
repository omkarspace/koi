package io.github.omkarspace.koi.util

import io.github.omkarspace.koi.core.util.FormatUtils
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class TranscriptCue(
    val startSec: Int,
    val text: String
)

data class TranscriptMatch(
    val startSec: Int,
    val formattedTime: String,
    val snippet: String
)

data class ParsedTranscript(
    val plainText: String,
    val cuesJson: String,
    val cueCount: Int
)

/**
 * Pure Kotlin parser & timestamped search indexer for `.srt` and `.vtt` subtitle files.
 * Powers Stow's Offline Video Brain so users can search spoken words inside saved videos
 * and jump directly to the matching timestamp with zero cloud calls.
 */
object TranscriptParser {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    private val timestampLineRegex = Regex(
        """^(?:(\d{1,2}):)?(\d{2}):(\d{2})[.,](\d{3})\s*-->\s*(?:(\d{1,2}):)?(\d{2}):(\d{2})[.,](\d{3}).*$"""
    )
    private val htmlTagRegex = Regex("""<[^>]+>""")
    private val whitespaceRegex = Regex("""\s+""")

    fun parseSubtitleContent(rawContent: String, maxPlainChars: Int = 16_000, maxCues: Int = 250): ParsedTranscript {
        if (rawContent.isBlank()) return ParsedTranscript("", "", 0)
        val lines = rawContent.replace("\r\n", "\n").replace("\r", "\n").lines()
        val cues = mutableListOf<TranscriptCue>()
        var currentStartSec: Int? = null
        val buf = StringBuilder()

        fun flushCue() {
            val sec = currentStartSec ?: return
            val cleaned = buf.toString()
                .replace(htmlTagRegex, " ")
                .replace("&amp;", "&")
                .replace("&quot;", "\"")
                .replace("&#39;", "'")
                .replace("&lt;", "<")
                .replace("&gt;", ">")
                .replace(whitespaceRegex, " ")
                .trim()
            buf.clear()
            currentStartSec = null
            if (cleaned.isNotBlank()) {
                val prev = cues.lastOrNull()
                // Deduplicate rolling YouTube auto-caption duplicates
                if (prev != null && prev.text.equals(cleaned, ignoreCase = true)) return
                if (prev != null && cleaned.startsWith(prev.text, ignoreCase = true) && sec - prev.startSec <= 3) {
                    cues[cues.lastIndex] = prev.copy(text = cleaned)
                } else if (cues.size < maxCues) {
                    cues.add(TranscriptCue(startSec = sec, text = cleaned.take(220)))
                }
            }
        }

        for (line in lines) {
            val trimmed = line.trim()
            if (trimmed.isEmpty()) {
                flushCue()
                continue
            }
            if (currentStartSec == null && (
                    trimmed.equals("WEBVTT", ignoreCase = true) ||
                        trimmed.startsWith("Kind:", ignoreCase = true) ||
                        trimmed.startsWith("Language:", ignoreCase = true) ||
                        trimmed.equals("NOTE", ignoreCase = true) ||
                        trimmed.startsWith("NOTE ", ignoreCase = true) ||
                        trimmed.all { it.isDigit() }
                    )
            ) {
                continue
            }
            val match = timestampLineRegex.matchEntire(trimmed)
            if (match != null) {
                flushCue()
                val hours = match.groupValues[1].toIntOrNull() ?: 0
                val mins = match.groupValues[2].toIntOrNull() ?: 0
                val secs = match.groupValues[3].toIntOrNull() ?: 0
                currentStartSec = hours * 3600 + mins * 60 + secs
                continue
            }
            if (currentStartSec != null) {
                if (buf.isNotEmpty()) buf.append(' ')
                buf.append(trimmed)
            }
        }
        flushCue()

        if (cues.isEmpty()) return ParsedTranscript("", "", 0)
        val plain = cues.joinToString(" ") { it.text }.take(maxPlainChars)
        val cuesJson = runCatching { json.encodeToString(cues) }.getOrDefault("")
        return ParsedTranscript(plainText = plain, cuesJson = cuesJson, cueCount = cues.size)
    }

    fun decodeCues(cuesJson: String): List<TranscriptCue> {
        if (cuesJson.isBlank()) return emptyList()
        return runCatching { json.decodeFromString<List<TranscriptCue>>(cuesJson) }.getOrDefault(emptyList())
    }

    fun findMatch(cuesJson: String, query: String): TranscriptMatch? {
        val q = query.trim().lowercase()
        if (q.length < 2 || cuesJson.isBlank()) return null
        val cues = decodeCues(cuesJson)
        if (cues.isEmpty()) return null
        val hit = cues.firstOrNull { it.text.lowercase().contains(q) } ?: return null
        return TranscriptMatch(
            startSec = hit.startSec,
            formattedTime = FormatUtils.formatDurationSec(hit.startSec),
            snippet = hit.text.take(96)
        )
    }
}
