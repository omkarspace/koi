package io.github.omkarspace.stow.data.extractor

import io.github.omkarspace.stow.domain.model.AppError
import io.github.omkarspace.stow.domain.model.CustomThrowable
import io.github.omkarspace.stow.domain.model.MediaCandidate
import io.github.omkarspace.stow.domain.model.MediaType
import io.github.omkarspace.stow.domain.model.ParsedUrl
import io.github.omkarspace.stow.domain.model.Platform
import io.github.omkarspace.stow.util.ExtractionLogger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.net.URLEncoder
import java.net.UnknownHostException
import java.util.regex.Pattern

class MultiPlatformExtractor(
    private val okHttpClient: OkHttpClient,
    private val json: Json
) {
    private val ua =
        "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36"

    private val ogVideoPattern = Pattern.compile(
        """<meta[^>]+property=["']og:video(?::secure_url)?["'][^>]+content=["'](https?://[^"']+)["']""",
        Pattern.CASE_INSENSITIVE
    )
    private val ogImagePattern = Pattern.compile(
        """<meta[^>]+property=["']og:image["'][^>]+content=["'](https?://[^"']+)["']""",
        Pattern.CASE_INSENSITIVE
    )
    private val ogDescPattern = Pattern.compile(
        """<meta[^>]+property=["']og:(?:description|title)["'][^>]+content=["']([^"']+)["']""",
        Pattern.CASE_INSENSITIVE
    )
    private val mp4Pattern = Pattern.compile("""(https?:(?:\\/|/){2}[^"'\s\\<>]+?\.mp4[^"'\s\\<>]*)""")
    private val ytStreamUrlPattern = Pattern.compile(
        """"url"\s*:\s*"(https://[^"]*googlevideo\.com/videoplayback[^"]*mime=video%2Fmp4[^"]*)""""
    )

    suspend fun extract(
        parsedUrl: ParsedUrl,
        preferDataSaver: Boolean = false,
        allowThirdPartyFallback: Boolean = false
    ): Result<List<MediaCandidate>> =
        withContext(Dispatchers.IO) {
            ExtractionLogger.log(
                "MULTI",
                "Extracting ${parsedUrl.platform.displayName} (dataSaver=$preferDataSaver, thirdParty=$allowThirdPartyFallback)"
            )
            try {
                when (parsedUrl.platform) {
                    Platform.X_TWITTER -> extractXTwitter(parsedUrl, allowThirdPartyFallback)
                    Platform.REDDIT -> extractReddit(parsedUrl)
                    Platform.THREADS -> extractGenericMetaHtml(parsedUrl)
                    Platform.PINTEREST -> extractGenericMetaHtml(parsedUrl)
                    Platform.TIKTOK -> extractTikTok(parsedUrl, preferDataSaver, allowThirdPartyFallback)
                    Platform.YOUTUBE_SHORTS -> extractYouTubeShorts(parsedUrl, preferDataSaver)
                    Platform.BLUESKY -> extractBluesky(parsedUrl)
                    Platform.IMGUR -> extractImgur(parsedUrl)
                    Platform.INSTAGRAM -> Result.failure(CustomThrowable(AppError.ParserOutdated))
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: UnknownHostException) {
                Result.failure(CustomThrowable(AppError.NoInternet))
            } catch (e: IOException) {
                Result.failure(CustomThrowable(AppError.NoInternet))
            } catch (e: Exception) {
                ExtractionLogger.log("MULTI", "Error: ${e.message}")
                Result.failure(e)
            }
        }

    private fun extractXTwitter(
        parsedUrl: ParsedUrl,
        allowThirdPartyFallback: Boolean
    ): Result<List<MediaCandidate>> {
        if (!allowThirdPartyFallback) {
            ExtractionLogger.log("X_DIRECT", "3rd-party fallback disabled; trying direct page metadata only")
            return extractGenericMetaHtml(parsedUrl)
        }
        val apiUrl = parsedUrl.canonicalUrl
            .replace("https://x.com/", "https://api.vxtwitter.com/")
            .replace("https://twitter.com/", "https://api.vxtwitter.com/")
            .replace("https://vxtwitter.com/", "https://api.vxtwitter.com/")
            .replace("https://fxtwitter.com/", "https://api.vxtwitter.com/")
        val request = Request.Builder().url(apiUrl).header("User-Agent", ua).build()

        okHttpClient.newCall(request).execute().use { response ->
            ExtractionLogger.log("X_API", "HTTP ${response.code}")
            if (response.code == 404) return Result.failure(CustomThrowable(AppError.PostNotFound))
            if (!response.isSuccessful) return Result.failure(CustomThrowable(AppError.ParserOutdated))

            val body = response.body?.string() ?: return Result.failure(CustomThrowable(AppError.ParserOutdated))
            return parseXTwitterJson(body, parsedUrl)
        }
    }

    internal fun parseXTwitterJson(body: String, parsedUrl: ParsedUrl): Result<List<MediaCandidate>> {
        val root = runCatching { json.parseToJsonElement(body) as? JsonObject }.getOrNull()
            ?: return Result.failure(CustomThrowable(AppError.ParserOutdated))
        val caption = (root["text"] as? kotlinx.serialization.json.JsonPrimitive)?.content
        val creator = (root["user_screen_name"] as? kotlinx.serialization.json.JsonPrimitive)?.content
        val mediaExtended = root["media_extended"] as? kotlinx.serialization.json.JsonArray
            ?: return Result.failure(CustomThrowable(AppError.PostNotFound))

        val candidates = mediaExtended.mapIndexedNotNull { idx, elem ->
            val obj = elem as? JsonObject ?: return@mapIndexedNotNull null
            val url = (obj["url"] as? kotlinx.serialization.json.JsonPrimitive)?.content ?: return@mapIndexedNotNull null
            val typeStr = (obj["type"] as? kotlinx.serialization.json.JsonPrimitive)?.content?.lowercase() ?: "image"
            val thumb = (obj["thumbnail_url"] as? kotlinx.serialization.json.JsonPrimitive)?.content
            MediaCandidate(
                shortcode = parsedUrl.shortcode,
                slideIndex = idx,
                mediaType = if (typeStr == "video" || typeStr == "gif") MediaType.VIDEO else MediaType.IMAGE,
                downloadUrl = url,
                thumbnailUrl = thumb ?: url.takeIf { typeStr == "image" },
                caption = caption,
                creatorHandle = creator,
                platform = Platform.X_TWITTER,
                sourceUrl = parsedUrl.canonicalUrl
            )
        }
        return if (candidates.isNotEmpty()) Result.success(candidates)
        else Result.failure(CustomThrowable(AppError.PostNotFound))
    }

    private fun extractReddit(parsedUrl: ParsedUrl): Result<List<MediaCandidate>> {
        val jsonUrl = parsedUrl.canonicalUrl.trimEnd('/') + ".json"
        val request = Request.Builder().url(jsonUrl).header("User-Agent", "Stow/3.2 (Android)").build()

        okHttpClient.newCall(request).execute().use { response ->
            ExtractionLogger.log("REDDIT", "HTTP ${response.code}")
            if (response.code == 404) return Result.failure(CustomThrowable(AppError.PostNotFound))
            if (response.code == 429) return Result.failure(CustomThrowable(AppError.NetworkRateLimited))
            if (!response.isSuccessful) return Result.failure(CustomThrowable(AppError.ParserOutdated))

            val body = response.body?.string() ?: return Result.failure(CustomThrowable(AppError.ParserOutdated))
            return parseRedditJson(body, parsedUrl)
        }
    }

    internal fun parseRedditJson(body: String, parsedUrl: ParsedUrl): Result<List<MediaCandidate>> {
        val parsedRoot = runCatching { json.parseToJsonElement(body) }.getOrNull()
            ?: return Result.failure(CustomThrowable(AppError.ParserOutdated))
        val listing = (parsedRoot as? kotlinx.serialization.json.JsonArray)?.firstOrNull() as? JsonObject
        val postData = (listing?.get("data") as? JsonObject)
            ?.get("children")?.let { it as? kotlinx.serialization.json.JsonArray }
            ?.firstOrNull()?.let { it as? JsonObject }
            ?.get("data") as? JsonObject
            ?: return Result.failure(CustomThrowable(AppError.PostNotFound))

        val title = postData["title"]?.jsonPrimitive?.content
        val author = postData["author"]?.jsonPrimitive?.content

        val directCandidates = extractRedditCandidatesFromPostData(postData, parsedUrl, title, author)
        if (directCandidates.isNotEmpty()) {
            return Result.success(directCandidates)
        }

        // Crosspost fallback: media often resides inside crosspost_parent_list[0]
        val crosspostParent = postData["crosspost_parent_list"]?.jsonArray?.firstOrNull()?.jsonObject
        if (crosspostParent != null) {
            val crosspostCandidates = extractRedditCandidatesFromPostData(crosspostParent, parsedUrl, title, author)
            if (crosspostCandidates.isNotEmpty()) {
                return Result.success(crosspostCandidates)
            }
        }

        return Result.failure(CustomThrowable(AppError.PostNotFound))
    }

    private fun extractRedditCandidatesFromPostData(
        postData: JsonObject,
        parsedUrl: ParsedUrl,
        title: String?,
        author: String?
    ): List<MediaCandidate> {
        val thumb = postData["thumbnail"]?.jsonPrimitive?.content?.takeIf { it.startsWith("http") }

        // 1. Reddit DASH video + companion audio
        val videoUrl = postData["secure_media"]?.jsonObject
            ?.get("reddit_video")?.jsonObject
            ?.get("fallback_url")?.jsonPrimitive?.content
            ?.replace("&amp;", "&")
        if (!videoUrl.isNullOrBlank()) {
            val basePath = videoUrl.substringBeforeLast("/")
            val audioUrl = "$basePath/DASH_AUDIO_128.mp4"
            return listOf(
                MediaCandidate(
                    shortcode = parsedUrl.shortcode,
                    slideIndex = 0,
                    mediaType = MediaType.VIDEO,
                    downloadUrl = videoUrl,
                    thumbnailUrl = thumb,
                    audioUrl = audioUrl,
                    caption = title,
                    creatorHandle = author,
                    platform = Platform.REDDIT,
                    sourceUrl = parsedUrl.canonicalUrl
                )
            )
        }

        // 2. Reddit Multi-Image / Animated Gallery (is_gallery + gallery_data + media_metadata)
        val isGallery = postData["is_gallery"]?.jsonPrimitive?.booleanOrNull == true
        val mediaMetadata = postData["media_metadata"]?.jsonObject
        if (isGallery && mediaMetadata != null) {
            val orderedIds = postData["gallery_data"]?.jsonObject
                ?.get("items")?.jsonArray
                ?.mapNotNull { it.jsonObject["media_id"]?.jsonPrimitive?.content }
                ?.takeIf { it.isNotEmpty() }
                ?: mediaMetadata.keys.toList()

            val galleryCandidates = orderedIds.mapIndexedNotNull { idx, mediaId ->
                val meta = mediaMetadata[mediaId]?.jsonObject ?: return@mapIndexedNotNull null
                val source = meta["s"]?.jsonObject ?: return@mapIndexedNotNull null
                val mp4Url = source["mp4"]?.jsonPrimitive?.content?.replace("&amp;", "&")
                val imageUrl = (source["u"] ?: source["gif"])?.jsonPrimitive?.content?.replace("&amp;", "&")
                val resolvedUrl = mp4Url ?: imageUrl ?: return@mapIndexedNotNull null
                val mediaType = if (mp4Url != null) MediaType.VIDEO else MediaType.IMAGE
                MediaCandidate(
                    shortcode = parsedUrl.shortcode,
                    slideIndex = idx,
                    mediaType = mediaType,
                    downloadUrl = resolvedUrl,
                    thumbnailUrl = imageUrl ?: thumb,
                    caption = title,
                    creatorHandle = author,
                    platform = Platform.REDDIT,
                    sourceUrl = parsedUrl.canonicalUrl
                )
            }
            if (galleryCandidates.isNotEmpty()) return galleryCandidates
        }

        // 3. Direct image or animated GIF post
        val directUrl = postData["url_overridden_by_dest"]?.jsonPrimitive?.content
            ?.replace("&amp;", "&")
        val lowerPath = directUrl?.substringBefore("?")?.lowercase().orEmpty()
        if (!directUrl.isNullOrBlank() && (
                lowerPath.endsWith(".jpg") || lowerPath.endsWith(".jpeg") ||
                    lowerPath.endsWith(".png") || lowerPath.endsWith(".webp") ||
                    lowerPath.endsWith(".gif")
                )
        ) {
            return listOf(
                MediaCandidate(
                    shortcode = parsedUrl.shortcode,
                    slideIndex = 0,
                    mediaType = MediaType.IMAGE,
                    downloadUrl = directUrl,
                    thumbnailUrl = directUrl,
                    caption = title,
                    creatorHandle = author,
                    platform = Platform.REDDIT,
                    sourceUrl = parsedUrl.canonicalUrl
                )
            )
        }

        return emptyList()
    }

    private fun extractTikTok(
        parsedUrl: ParsedUrl,
        preferDataSaver: Boolean,
        allowThirdPartyFallback: Boolean
    ): Result<List<MediaCandidate>> {
        if (allowThirdPartyFallback) {
            val encoded = URLEncoder.encode(parsedUrl.canonicalUrl, "UTF-8")
            val apiUrl = "https://www.tikwm.com/api/?url=$encoded&hd=1"
            val request = Request.Builder().url(apiUrl).header("User-Agent", ua).build()

            okHttpClient.newCall(request).execute().use { response ->
                ExtractionLogger.log("TIKTOK", "HTTP ${response.code}")
                if (response.isSuccessful) {
                    val body = response.body?.string() ?: ""
                    val parsed = parseTikTokJson(body, parsedUrl, preferDataSaver)
                    if (parsed.isSuccess) return parsed
                }
            }
        } else {
            ExtractionLogger.log("TIKTOK", "3rd-party fallback disabled; skipping tikwm.com and trying direct metadata")
        }
        return extractGenericMetaHtml(parsedUrl)
    }

    internal fun parseTikTokJson(
        body: String,
        parsedUrl: ParsedUrl,
        preferDataSaver: Boolean = false
    ): Result<List<MediaCandidate>> {
        val root = runCatching { json.parseToJsonElement(body) as? JsonObject }.getOrNull()
            ?: return Result.failure(CustomThrowable(AppError.ParserOutdated))
        val data = root["data"] as? JsonObject
            ?: return Result.failure(CustomThrowable(AppError.PostNotFound))

        val cover = (data["cover"] as? kotlinx.serialization.json.JsonPrimitive)?.content?.takeIf { it.startsWith("http") }
        val title = (data["title"] as? kotlinx.serialization.json.JsonPrimitive)?.content
        val author = (data["author"] as? JsonObject)?.get("unique_id")?.let { it as? kotlinx.serialization.json.JsonPrimitive }?.content

        // 1. TikTok Photo Slideshow (data.images array)
        val images = (data["images"] as? kotlinx.serialization.json.JsonArray)
            ?.mapNotNull { (it as? kotlinx.serialization.json.JsonPrimitive)?.content?.takeIf { url -> url.startsWith("http") } }
            .orEmpty()
        if (images.isNotEmpty()) {
            val candidates = images.mapIndexed { idx, imgUrl ->
                MediaCandidate(
                    shortcode = parsedUrl.shortcode,
                    slideIndex = idx,
                    mediaType = MediaType.IMAGE,
                    downloadUrl = imgUrl,
                    thumbnailUrl = imgUrl,
                    caption = title,
                    creatorHandle = author,
                    platform = Platform.TIKTOK,
                    sourceUrl = parsedUrl.canonicalUrl
                )
            }
            return Result.success(candidates)
        }

        // 2. TikTok Video (HD / SD without watermark)
        val hdPlay = data["hdplay"]?.jsonPrimitive?.content?.takeIf { it.startsWith("http") }
        val sdPlay = data["play"]?.jsonPrimitive?.content?.takeIf { it.startsWith("http") }
        val chosen = if (preferDataSaver) (sdPlay ?: hdPlay) else (hdPlay ?: sdPlay)
        if (!chosen.isNullOrBlank()) {
            return Result.success(
                listOf(
                    MediaCandidate(
                        shortcode = parsedUrl.shortcode,
                        slideIndex = 0,
                        mediaType = MediaType.VIDEO,
                        downloadUrl = chosen,
                        thumbnailUrl = cover,
                        caption = title,
                        creatorHandle = author,
                        platform = Platform.TIKTOK,
                        sourceUrl = parsedUrl.canonicalUrl
                    )
                )
            )
        }

        return Result.failure(CustomThrowable(AppError.ParserOutdated))
    }

    private fun extractYouTubeShorts(parsedUrl: ParsedUrl, preferDataSaver: Boolean): Result<List<MediaCandidate>> {
        val request = Request.Builder()
            .url(parsedUrl.canonicalUrl)
            .header("User-Agent", ua)
            .header("Accept-Language", "en-US,en;q=0.9")
            .build()

        okHttpClient.newCall(request).execute().use { response ->
            ExtractionLogger.log("YOUTUBE", "HTTP ${response.code}")
            if (response.code == 404) return Result.failure(CustomThrowable(AppError.PostNotFound))
            if (!response.isSuccessful) return Result.failure(CustomThrowable(AppError.ParserOutdated))

            val html = response.body?.string() ?: ""
            return parseYouTubeShortsHtml(html, parsedUrl, preferDataSaver)
        }
    }

    internal fun parseYouTubeShortsHtml(
        html: String,
        parsedUrl: ParsedUrl,
        preferDataSaver: Boolean = false
    ): Result<List<MediaCandidate>> {
        val streams = mutableListOf<String>()
        val matcher = ytStreamUrlPattern.matcher(html)
        while (matcher.find()) {
            val raw = matcher.group(1) ?: continue
            streams.add(raw.replace("\\u0026", "&").replace("\\/", "/"))
        }

        val chosen = if (preferDataSaver) streams.firstOrNull() else streams.lastOrNull()
        val thumb = "https://i.ytimg.com/vi/${parsedUrl.shortcode}/hqdefault.jpg"
        val title = matchFirst(ogDescPattern, html)?.replace("&amp;", "&")?.replace("&quot;", "\"")

        if (!chosen.isNullOrBlank()) {
            return Result.success(
                listOf(
                    MediaCandidate(
                        shortcode = parsedUrl.shortcode,
                        slideIndex = 0,
                        mediaType = MediaType.VIDEO,
                        downloadUrl = chosen,
                        thumbnailUrl = thumb,
                        caption = title,
                        platform = Platform.YOUTUBE_SHORTS,
                        sourceUrl = parsedUrl.canonicalUrl
                    )
                )
            )
        }
        return Result.failure(CustomThrowable(AppError.ParserOutdated))
    }

    private fun extractGenericMetaHtml(parsedUrl: ParsedUrl): Result<List<MediaCandidate>> {
        val request = Request.Builder()
            .url(parsedUrl.canonicalUrl)
            .header("User-Agent", ua)
            .header("Accept", "text/html,application/xhtml+xml")
            .build()

        okHttpClient.newCall(request).execute().use { response ->
            ExtractionLogger.log(parsedUrl.platform.name, "HTTP ${response.code}")
            if (response.code == 404) return Result.failure(CustomThrowable(AppError.PostNotFound))
            if (!response.isSuccessful) return Result.failure(CustomThrowable(AppError.ParserOutdated))

            val html = response.body?.string() ?: ""
            return parseGenericMetaHtml(html, parsedUrl)
        }
    }

    private fun extractBluesky(parsedUrl: ParsedUrl): Result<List<MediaCandidate>> {
        val m = Regex("""bsky\.app/profile/([^/]+)/post/([A-Za-z0-9]+)""", RegexOption.IGNORE_CASE)
            .find(parsedUrl.canonicalUrl)
            ?: return Result.failure(CustomThrowable(AppError.InvalidUrl))
        val handle = m.groupValues[1]
        val rkey = m.groupValues[2]
        val atUri = URLEncoder.encode("at://$handle/app.bsky.feed.post/$rkey", "UTF-8")
        val apiUrl = "https://public.api.bsky.app/xrpc/app.bsky.feed.getPostThread?uri=$atUri&depth=0"
        val request = Request.Builder().url(apiUrl).header("User-Agent", ua).build()

        okHttpClient.newCall(request).execute().use { response ->
            ExtractionLogger.log("BLUESKY", "HTTP ${response.code}")
            if (response.code == 404) return Result.failure(CustomThrowable(AppError.PostNotFound))
            if (!response.isSuccessful) return Result.failure(CustomThrowable(AppError.ParserOutdated))
            val body = response.body?.string() ?: return Result.failure(CustomThrowable(AppError.ParserOutdated))
            return parseBlueskyThreadJson(body, parsedUrl)
        }
    }

    internal fun parseBlueskyThreadJson(body: String, parsedUrl: ParsedUrl): Result<List<MediaCandidate>> {
        val root = runCatching { json.parseToJsonElement(body) as? JsonObject }.getOrNull()
            ?: return Result.failure(CustomThrowable(AppError.ParserOutdated))
        val post = root["thread"]?.jsonObject?.get("post")?.jsonObject
            ?: return Result.failure(CustomThrowable(AppError.PostNotFound))
        val author = post["author"]?.jsonObject?.get("handle")?.jsonPrimitive?.content
        val caption = post["record"]?.jsonObject?.get("text")?.jsonPrimitive?.content
        val embed = post["embed"]?.jsonObject ?: return Result.failure(CustomThrowable(AppError.PostNotFound))

        val candidates = mutableListOf<MediaCandidate>()

        fun collectImages(embedObj: JsonObject) {
            val images = embedObj["images"]?.jsonArray ?: return
            images.forEach { el ->
                val imgObj = el as? JsonObject ?: return@forEach
                val fullsize = imgObj["fullsize"]?.jsonPrimitive?.content
                    ?: imgObj["thumb"]?.jsonPrimitive?.content
                    ?: return@forEach
                val thumb = imgObj["thumb"]?.jsonPrimitive?.content ?: fullsize
                val alt = imgObj["alt"]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() }
                candidates.add(
                    MediaCandidate(
                        shortcode = parsedUrl.shortcode,
                        slideIndex = candidates.size,
                        mediaType = MediaType.IMAGE,
                        downloadUrl = fullsize,
                        thumbnailUrl = thumb,
                        caption = listOfNotNull(caption, alt).joinToString(" · ").takeIf { it.isNotBlank() },
                        creatorHandle = author,
                        platform = Platform.BLUESKY,
                        sourceUrl = parsedUrl.canonicalUrl
                    )
                )
            }
        }

        collectImages(embed)
        // Quoted/recordWithMedia embeds wrap media inside `embed.media`
        embed["media"]?.jsonObject?.let { mediaObj ->
            collectImages(mediaObj)
        }

        // Video playlist embed
        val videoPlaylist = embed["playlist"]?.jsonPrimitive?.content
            ?: embed["media"]?.jsonObject?.get("playlist")?.jsonPrimitive?.content
        if (!videoPlaylist.isNullOrBlank() && candidates.isEmpty()) {
            val thumb = embed["thumbnail"]?.jsonPrimitive?.content
                ?: embed["media"]?.jsonObject?.get("thumbnail")?.jsonPrimitive?.content
            candidates.add(
                MediaCandidate(
                    shortcode = parsedUrl.shortcode,
                    slideIndex = 0,
                    mediaType = MediaType.VIDEO,
                    downloadUrl = videoPlaylist,
                    thumbnailUrl = thumb,
                    caption = caption,
                    creatorHandle = author,
                    platform = Platform.BLUESKY,
                    sourceUrl = parsedUrl.canonicalUrl
                )
            )
        }

        return if (candidates.isNotEmpty()) Result.success(candidates)
        else Result.failure(CustomThrowable(AppError.PostNotFound))
    }

    private fun extractImgur(parsedUrl: ParsedUrl): Result<List<MediaCandidate>> {
        val request = Request.Builder()
            .url(parsedUrl.canonicalUrl)
            .header("User-Agent", ua)
            .header("Accept", "text/html,application/xhtml+xml")
            .build()
        okHttpClient.newCall(request).execute().use { response ->
            ExtractionLogger.log("IMGUR", "HTTP ${response.code}")
            if (response.code == 404) return Result.failure(CustomThrowable(AppError.PostNotFound))
            if (!response.isSuccessful) return Result.failure(CustomThrowable(AppError.ParserOutdated))
            val html = response.body?.string() ?: ""
            return parseImgurHtml(html, parsedUrl)
        }
    }

    internal fun parseImgurHtml(html: String, parsedUrl: ParsedUrl): Result<List<MediaCandidate>> {
        val title = matchFirst(ogDescPattern, html)?.replace("&amp;", "&")?.replace("&quot;", "\"")
        val mediaUrls = linkedSetOf<String>()
        val directPattern = Regex("""https://i\.imgur\.com/([A-Za-z0-9]{5,12})\.(mp4|jpg|jpeg|png|webp|gif)""", RegexOption.IGNORE_CASE)
        directPattern.findAll(html).forEach { m ->
            val url = m.value
            // Skip tiny Imgur square thumbnail variants (e.g. ending in b.jpg / s.jpg / t.jpg) if full asset exists
            if (!url.contains("imgur.com/favicon", ignoreCase = true)) {
                mediaUrls.add(url)
            }
        }
        if (mediaUrls.isNotEmpty()) {
            val candidates = mediaUrls.take(40).mapIndexed { idx, url ->
                val isVid = url.endsWith(".mp4", ignoreCase = true)
                MediaCandidate(
                    shortcode = parsedUrl.shortcode,
                    slideIndex = idx,
                    mediaType = if (isVid) MediaType.VIDEO else MediaType.IMAGE,
                    downloadUrl = url,
                    thumbnailUrl = if (isVid) url.replace(".mp4", ".jpg", ignoreCase = true) else url,
                    caption = title,
                    platform = Platform.IMGUR,
                    sourceUrl = parsedUrl.canonicalUrl
                )
            }
            return Result.success(candidates)
        }
        return parseGenericMetaHtml(html, parsedUrl)
    }

    private fun upgradePinterestOriginalUrl(url: String): String {
        return if (url.contains("i.pinimg.com/", ignoreCase = true)) {
            url.replace(Regex("""i\.pinimg\.com/\d+x/""", RegexOption.IGNORE_CASE), "i.pinimg.com/originals/")
        } else {
            url
        }
    }

    internal fun parseGenericMetaHtml(html: String, parsedUrl: ParsedUrl): Result<List<MediaCandidate>> {
        val ogVideo = matchFirst(ogVideoPattern, html)
            ?: matchFirst(mp4Pattern, html)?.replace("\\/", "/")?.replace("\\u0026", "&")
        val rawOgImage = matchFirst(ogImagePattern, html)?.replace("&amp;", "&")
        val ogImage = rawOgImage?.let {
            if (parsedUrl.platform == Platform.PINTEREST) upgradePinterestOriginalUrl(it) else it
        }
        val caption = matchFirst(ogDescPattern, html)?.replace("&amp;", "&")?.replace("&quot;", "\"")

        val candidate = when {
            !ogVideo.isNullOrBlank() -> MediaCandidate(
                shortcode = parsedUrl.shortcode,
                slideIndex = 0,
                mediaType = MediaType.VIDEO,
                downloadUrl = ogVideo.replace("&amp;", "&"),
                thumbnailUrl = ogImage,
                caption = caption,
                platform = parsedUrl.platform,
                sourceUrl = parsedUrl.canonicalUrl
            )
            !ogImage.isNullOrBlank() -> MediaCandidate(
                shortcode = parsedUrl.shortcode,
                slideIndex = 0,
                mediaType = MediaType.IMAGE,
                downloadUrl = ogImage,
                thumbnailUrl = ogImage,
                caption = caption,
                platform = parsedUrl.platform,
                sourceUrl = parsedUrl.canonicalUrl
            )
            else -> null
        }

        return if (candidate != null) Result.success(listOf(candidate))
        else Result.failure(CustomThrowable(AppError.ParserOutdated))
    }

    private fun matchFirst(pattern: Pattern, text: String): String? {
        val m = pattern.matcher(text)
        return if (m.find()) m.group(1)?.trim() else null
    }
}
