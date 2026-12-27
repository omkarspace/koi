package io.github.omkarspace.koi.data.extractor

import io.github.omkarspace.koi.domain.model.MediaCandidate
import io.github.omkarspace.koi.domain.model.MediaType
import io.github.omkarspace.koi.domain.model.Platform
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull

/**
 * Pure, unit-testable parser for Instagram Carousels (mixed photos + videos), Posts,
 * and Highlights across Instagram's v1 API, GraphQL sidecars, and `/embed/captioned/` HTML.
 */
object InstagramMediaParser {

    private val lenientJson = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    /**
     * Parses Instagram's v1 / GraphQL post & carousel JSON payloads:
     * - `items[0].carousel_media[]` (modern `/p/{code}/?__a=1&__d=dis` API)
     * - `graphql.shortcode_media.edge_sidecar_to_children.edges[].node`
     * - `data.xdt_shortcode_media.edge_sidecar_to_children.edges[].node`
     * - Direct `shortcode_media` or single-item payloads
     */
    fun parseCarouselOrPostJson(
        rawJson: String,
        shortcode: String,
        sourceUrl: String
    ): List<MediaCandidate> {
        val root = runCatching { lenientJson.parseToJsonElement(rawJson) as? JsonObject }.getOrNull()
            ?: return emptyList()

        // 1. Modern v1 API format: { "items": [ { "carousel_media": [...], ... } ] }
        val firstItem = root.arrOrNull("items")?.firstOrNull() as? JsonObject
        if (firstItem != null) {
            val fromV1 = parseV1MediaItem(firstItem, shortcode, sourceUrl)
            if (fromV1.isNotEmpty()) return fromV1
        }

        // 2. GraphQL format: { "graphql": { "shortcode_media": ... } } or { "data": { "xdt_shortcode_media": ... } }
        val shortcodeMedia = root.objOrNull("graphql")?.objOrNull("shortcode_media")
            ?: root.objOrNull("data")?.objOrNull("xdt_shortcode_media")
            ?: root.objOrNull("data")?.objOrNull("shortcode_media")
            ?: root.objOrNull("shortcode_media")
            ?: root.takeIf { it.containsKey("edge_sidecar_to_children") || it.containsKey("display_url") || it.containsKey("video_url") }

        if (shortcodeMedia != null) {
            val fromGraphql = parseGraphqlShortcodeMedia(shortcodeMedia, shortcode, sourceUrl)
            if (fromGraphql.isNotEmpty()) return fromGraphql
        }

        // 3. Direct carousel_media array at top level
        val directCarousel = root.arrOrNull("carousel_media")
        if (directCarousel != null) {
            return parseV1MediaItem(root, shortcode, sourceUrl)
        }

        return emptyList()
    }

    /**
     * Parses Instagram Highlights API JSON from `/api/v1/feed/reels_media/?reel_ids=highlight:<id>`:
     * supports both `{ "reels": { "highlight:<id>": { "items": [...] } } }` and `{ "reels_media": [ { "items": [...] } ] }`.
     */
    fun parseHighlightsJson(
        rawJson: String,
        highlightId: String,
        sourceUrl: String
    ): List<MediaCandidate> {
        val root = runCatching { lenientJson.parseToJsonElement(rawJson) as? JsonObject }.getOrNull()
            ?: return emptyList()

        val reelObj: JsonObject? = root.objOrNull("reels")?.let { reelsMap ->
            reelsMap.objOrNull("highlight:$highlightId")
                ?: reelsMap.values.firstOrNull() as? JsonObject
        } ?: root.arrOrNull("reels_media")?.firstOrNull() as? JsonObject

        val items = reelObj?.arrOrNull("items") ?: return emptyList()
        val reelTitle = reelObj.strOrNull("title")?.trim()?.takeIf { it.isNotBlank() }
        val reelOwner = reelObj.objOrNull("user")?.strOrNull("username")?.trim()

        val candidates = mutableListOf<MediaCandidate>()
        items.forEachIndexed { _, el ->
            val itemObj = el as? JsonObject ?: return@forEachIndexed
            val creator = itemObj.objOrNull("user")?.strOrNull("username")?.trim()
                ?: reelOwner
            val caption = itemObj.objOrNull("caption")?.strOrNull("text")?.trim()
                ?: reelTitle
            val candidate = extractSingleV1Slide(
                slideObj = itemObj,
                shortcode = highlightId,
                slideIndex = candidates.size,
                caption = caption,
                creatorHandle = creator,
                sourceUrl = sourceUrl
            )
            if (candidate != null) {
                candidates.add(candidate)
            }
        }
        return candidates
    }

    /**
     * Scans Instagram `/embed/captioned/` or post HTML for embedded JSON structures
     * (`edge_sidecar_to_children`, `carousel_media`, `shortcode_media`, `gql_data`)
     * — including JS-escaped string literals like `\"edge_sidecar_to_children\"` —
     * and extracts every carousel slide in exact order without thumbnail/avatar duplicates.
     */
    fun extractCarouselFromHtml(
        html: String,
        shortcode: String,
        sourceUrl: String
    ): List<MediaCandidate> {
        if (html.isBlank()) return emptyList()

        // Preserve escaped quotes inside captions (\\\" -> \") while unescaping structural JS quotes (\" -> ")
        val innerQuoteToken = "\uE001"
        val singleUnescaped by lazy {
            html
                .replace("\\\\\\\"", innerQuoteToken)
                .replace("\\\"", "\"")
                .replace(innerQuoteToken, "\\\"")
                .replace("\\\\/", "/")
                .replace("\\/", "/")
                .replace("\\\\u0026", "&")
                .replace("\\u0026", "&")
        }

        // Also keep double-escaped normalization fallback for doubly-encoded script blobs
        val doubleUnescaped by lazy {
            html
                .replace("\\\\\"", "\"")
                .replace("\\\"", "\"")
                .replace("\\\\/", "/")
                .replace("\\/", "/")
                .replace("\\\\u0026", "&")
                .replace("\\u0026", "&")
        }

        val anchors = listOf(
            "\"shortcode_media\":",
            "\"xdt_shortcode_media\":",
            "\"edge_sidecar_to_children\":",
            "\"carousel_media\":"
        )

        val candidateSources = sequenceOf(
            { html },
            { singleUnescaped },
            { doubleUnescaped }
        )
        for (sourceProvider in candidateSources) {
            val source = sourceProvider()
            for (anchor in anchors) {
                var searchFrom = 0
                while (true) {
                    val idx = source.indexOf(anchor, startIndex = searchFrom)
                    if (idx < 0) break
                    searchFrom = idx + anchor.length

                    val valueStart = source.indexOfAny(charArrayOf('{', '['), startIndex = idx + anchor.length)
                    if (valueStart < 0 || valueStart - (idx + anchor.length) > 12) continue

                    val balanced = extractBalancedJsonFragment(source, valueStart) ?: continue
                    val wrapped = when {
                        anchor.contains("carousel_media") -> """{"carousel_media":$balanced}"""
                        anchor.contains("edge_sidecar_to_children") -> """{"edge_sidecar_to_children":$balanced}"""
                        else -> balanced
                    }
                    val parsed = parseCarouselOrPostJson(wrapped, shortcode, sourceUrl)
                    if (parsed.size > 1) {
                        return parsed
                    }
                }
            }
        }

        // Single-item JSON fallback (if embed contains a single shortcode_media JSON)
        for (sourceProvider in candidateSources) {
            val source = sourceProvider()
            for (anchor in listOf("\"shortcode_media\":", "\"xdt_shortcode_media\":")) {
                val idx = source.indexOf(anchor)
                if (idx < 0) continue
                val valueStart = source.indexOf('{', startIndex = idx + anchor.length)
                if (valueStart < 0 || valueStart - (idx + anchor.length) > 12) continue
                val balanced = extractBalancedJsonFragment(source, valueStart) ?: continue
                val parsed = parseCarouselOrPostJson(balanced, shortcode, sourceUrl)
                if (parsed.isNotEmpty()) return parsed
            }
        }

        return emptyList()
    }

    /**
     * Filters out Instagram UI sprites, profile avatars (`s150x150`), and static assets.
     */
    fun isJunkInstagramUrl(url: String): Boolean {
        val lower = url.lowercase()
        return lower.contains("static.cdninstagram.com/rsrc.php") ||
            lower.contains("/s150x150/") ||
            lower.contains("/s320x320/") ||
            lower.contains("t51.2885-19") // Instagram profile picture CDN bucket
    }

    /**
     * Deduplicates image URLs that point to the same CDN file at different query params/resolutions.
     */
    fun assetDedupeKey(url: String): String {
        val path = url.substringBefore("?").substringAfterLast("/")
        return path.ifBlank { url }
    }

    private fun parseV1MediaItem(
        itemObj: JsonObject,
        shortcode: String,
        sourceUrl: String
    ): List<MediaCandidate> {
        val creator = itemObj.objOrNull("user")?.strOrNull("username")?.trim()
        val caption = itemObj.objOrNull("caption")?.strOrNull("text")?.trim()

        val carouselArray = itemObj.arrOrNull("carousel_media")
        if (carouselArray != null && carouselArray.isNotEmpty()) {
            val slides = mutableListOf<MediaCandidate>()
            carouselArray.forEach { el ->
                val slideObj = el as? JsonObject ?: return@forEach
                val candidate = extractSingleV1Slide(
                    slideObj = slideObj,
                    shortcode = shortcode,
                    slideIndex = slides.size,
                    caption = caption,
                    creatorHandle = creator,
                    sourceUrl = sourceUrl
                )
                if (candidate != null) slides.add(candidate)
            }
            if (slides.isNotEmpty()) return slides
        }

        val single = extractSingleV1Slide(
            slideObj = itemObj,
            shortcode = shortcode,
            slideIndex = 0,
            caption = caption,
            creatorHandle = creator,
            sourceUrl = sourceUrl
        )
        return listOfNotNull(single)
    }

    private fun extractSingleV1Slide(
        slideObj: JsonObject,
        shortcode: String,
        slideIndex: Int,
        caption: String?,
        creatorHandle: String?,
        sourceUrl: String
    ): MediaCandidate? {
        val bestVideo = pickHighestResFromArray(slideObj.arrOrNull("video_versions"))
        val bestImage = pickHighestResFromArray(
            slideObj.objOrNull("image_versions2")?.arrOrNull("candidates")
        ) ?: slideObj.strOrNull("display_url")
            ?.let { cleanUrl(it) }
            ?.takeIf { it.startsWith("http") }
            ?.let { Triple(it, null, null) }

        return when {
            bestVideo != null -> MediaCandidate(
                shortcode = shortcode,
                slideIndex = slideIndex,
                mediaType = MediaType.VIDEO,
                downloadUrl = bestVideo.first,
                thumbnailUrl = bestImage?.first,
                width = bestVideo.second,
                height = bestVideo.third,
                caption = caption,
                creatorHandle = creatorHandle,
                platform = Platform.INSTAGRAM,
                sourceUrl = sourceUrl
            )
            bestImage != null && !isJunkInstagramUrl(bestImage.first) -> MediaCandidate(
                shortcode = shortcode,
                slideIndex = slideIndex,
                mediaType = MediaType.IMAGE,
                downloadUrl = bestImage.first,
                thumbnailUrl = bestImage.first,
                width = bestImage.second,
                height = bestImage.third,
                caption = caption,
                creatorHandle = creatorHandle,
                platform = Platform.INSTAGRAM,
                sourceUrl = sourceUrl
            )
            else -> null
        }
    }

    private fun parseGraphqlShortcodeMedia(
        mediaObj: JsonObject,
        shortcode: String,
        sourceUrl: String
    ): List<MediaCandidate> {
        val creator = mediaObj.objOrNull("owner")?.strOrNull("username")?.trim()
        val caption = (mediaObj.objOrNull("edge_media_to_caption")
            ?.arrOrNull("edges")?.firstOrNull() as? JsonObject)
            ?.objOrNull("node")?.strOrNull("text")?.trim()

        val sidecarEdges = mediaObj.objOrNull("edge_sidecar_to_children")?.arrOrNull("edges")
        if (sidecarEdges != null && sidecarEdges.isNotEmpty()) {
            val slides = mutableListOf<MediaCandidate>()
            sidecarEdges.forEach { el ->
                val node = (el as? JsonObject)?.objOrNull("node") ?: return@forEach
                val candidate = extractSingleGraphqlNode(
                    node = node,
                    shortcode = shortcode,
                    slideIndex = slides.size,
                    caption = caption,
                    creatorHandle = creator,
                    sourceUrl = sourceUrl
                )
                if (candidate != null) slides.add(candidate)
            }
            if (slides.isNotEmpty()) return slides
        }

        val single = extractSingleGraphqlNode(
            node = mediaObj,
            shortcode = shortcode,
            slideIndex = 0,
            caption = caption,
            creatorHandle = creator,
            sourceUrl = sourceUrl
        )
        return listOfNotNull(single)
    }

    private fun extractSingleGraphqlNode(
        node: JsonObject,
        shortcode: String,
        slideIndex: Int,
        caption: String?,
        creatorHandle: String?,
        sourceUrl: String
    ): MediaCandidate? {
        val videoUrl = node.strOrNull("video_url")?.let { cleanUrl(it) }
            ?.takeIf { it.startsWith("http") && !isJunkInstagramUrl(it) }
            ?: pickHighestResFromArray(node.arrOrNull("video_versions"))?.first

        val bestDisplayRes = node.arrOrNull("display_resources")
            ?.mapNotNull { it as? JsonObject }
            ?.maxByOrNull { it.intOrNull("config_width") ?: 0 }
            ?.strOrNull("src")?.let { cleanUrl(it) }

        val imageUrl = (bestDisplayRes
            ?: node.strOrNull("display_url")?.let { cleanUrl(it) }
            ?: pickHighestResFromArray(node.objOrNull("image_versions2")?.arrOrNull("candidates"))?.first)
            ?.takeIf { it.startsWith("http") && !isJunkInstagramUrl(it) }

        val isVideo = node.boolOrNull("is_video") == true || videoUrl != null
        val dims = node.objOrNull("dimensions")
        val w = dims?.intOrNull("width")
        val h = dims?.intOrNull("height")

        return when {
            isVideo && videoUrl != null -> MediaCandidate(
                shortcode = shortcode,
                slideIndex = slideIndex,
                mediaType = MediaType.VIDEO,
                downloadUrl = videoUrl,
                thumbnailUrl = imageUrl,
                width = w,
                height = h,
                caption = caption,
                creatorHandle = creatorHandle,
                platform = Platform.INSTAGRAM,
                sourceUrl = sourceUrl
            )
            imageUrl != null -> MediaCandidate(
                shortcode = shortcode,
                slideIndex = slideIndex,
                mediaType = MediaType.IMAGE,
                downloadUrl = imageUrl,
                thumbnailUrl = imageUrl,
                width = w,
                height = h,
                caption = caption,
                creatorHandle = creatorHandle,
                platform = Platform.INSTAGRAM,
                sourceUrl = sourceUrl
            )
            else -> null
        }
    }

    private fun pickHighestResFromArray(array: JsonArray?): Triple<String, Int?, Int?>? {
        if (array == null || array.isEmpty()) return null
        val parsed = array.mapNotNull { el ->
            val obj = el as? JsonObject ?: return@mapNotNull null
            val url = obj.strOrNull("url")?.let { cleanUrl(it) }
                ?.takeIf { it.startsWith("http") && !isJunkInstagramUrl(it) }
                ?: return@mapNotNull null
            val w = obj.intOrNull("width")
            val h = obj.intOrNull("height")
            Triple(url, w, h)
        }
        return parsed.maxByOrNull { (it.second ?: 0) * (it.third ?: 1) } ?: parsed.firstOrNull()
    }

    private fun cleanUrl(url: String): String {
        return url
            .replace("\\\\/", "/")
            .replace("\\/", "/")
            .replace("\\\\u0026", "&")
            .replace("\\u0026", "&")
            .replace("&amp;", "&")
            .trim()
    }

    private fun JsonObject.objOrNull(key: String): JsonObject? = this[key] as? JsonObject
    private fun JsonObject.arrOrNull(key: String): JsonArray? = this[key] as? JsonArray
    private fun JsonObject.strOrNull(key: String): String? = (this[key] as? JsonPrimitive)?.contentOrNull
    private fun JsonObject.intOrNull(key: String): Int? = (this[key] as? JsonPrimitive)?.intOrNull
    private fun JsonObject.boolOrNull(key: String): Boolean? = (this[key] as? JsonPrimitive)?.booleanOrNull

    private fun extractBalancedJsonFragment(text: String, startIndex: Int): String? {
        if (startIndex !in text.indices) return null
        val openChar = text[startIndex]
        val closeChar = when (openChar) {
            '{' -> '}'
            '[' -> ']'
            else -> return null
        }
        var depth = 0
        var inString = false
        var escaped = false
        val maxEnd = minOf(text.length, startIndex + 300_000)
        for (i in startIndex until maxEnd) {
            val c = text[i]
            if (inString) {
                if (escaped) {
                    escaped = false
                } else if (c == '\\') {
                    escaped = true
                } else if (c == '"') {
                    inString = false
                }
            } else {
                when (c) {
                    '"' -> inString = true
                    openChar -> depth++
                    closeChar -> {
                        depth--
                        if (depth == 0) {
                            return text.substring(startIndex, i + 1)
                        }
                    }
                }
            }
        }
        return null
    }
}
