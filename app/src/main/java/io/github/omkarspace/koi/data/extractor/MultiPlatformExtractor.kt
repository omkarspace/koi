package io.github.omkarspace.koi.data.extractor

import io.github.omkarspace.koi.domain.model.AppError
import io.github.omkarspace.koi.domain.model.CustomThrowable
import io.github.omkarspace.koi.domain.model.MediaCandidate
import io.github.omkarspace.koi.domain.model.MediaType
import io.github.omkarspace.koi.domain.model.ParsedUrl
import io.github.omkarspace.koi.domain.model.Platform
import io.github.omkarspace.koi.util.ExtractionLogger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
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
        val caption = root.strOrNull("text")
        val creator = root.strOrNull("user_screen_name")
        val mediaExtended = root.arrOrNull("media_extended")
            ?: return Result.failure(CustomThrowable(AppError.PostNotFound))

        val candidates = mediaExtended.mapIndexedNotNull { idx, elem ->
            val obj = elem as? JsonObject ?: return@mapIndexedNotNull null
            val url = obj.strOrNull("url") ?: return@mapIndexedNotNull null
            val typeStr = obj.strOrNull("type")?.lowercase() ?: "image"
            val thumb = obj.strOrNull("thumbnail_url")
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
        val request = Request.Builder().url(jsonUrl).header("User-Agent", "Koi/4.0 (Android)").build()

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
        val listing = (parsedRoot as? JsonArray)?.firstOrNull() as? JsonObject
        val postData = listing?.objOrNull("data")
            ?.arrOrNull("children")
            ?.firstOrNull()?.let { it as? JsonObject }
            ?.objOrNull("data")
            ?: return Result.failure(CustomThrowable(AppError.PostNotFound))

        val title = postData.strOrNull("title")
        val author = postData.strOrNull("author")

        val directCandidates = extractRedditCandidatesFromPostData(postData, parsedUrl, title, author)
        if (directCandidates.isNotEmpty()) {
            return Result.success(directCandidates)
        }

        // Crosspost fallback: media often resides inside crosspost_parent_list[0]
        val crosspostParent = postData.arrOrNull("crosspost_parent_list")?.firstOrNull() as? JsonObject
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
        val thumb = postData.strOrNull("thumbnail")?.takeIf { it.startsWith("http") }

        // 1. Reddit DASH video + companion audio
        val videoUrl = postData.objOrNull("secure_media")
            ?.objOrNull("reddit_video")
            ?.strOrNull("fallback_url")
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
        val isGallery = postData.boolOrNull("is_gallery") == true
        val mediaMetadata = postData.objOrNull("media_metadata")
        if (isGallery && mediaMetadata != null) {
            val orderedIds = postData.objOrNull("gallery_data")
                ?.arrOrNull("items")
                ?.mapNotNull { (it as? JsonObject)?.strOrNull("media_id") }
                ?.takeIf { it.isNotEmpty() }
                ?: mediaMetadata.keys.toList()

            val galleryCandidates = orderedIds.mapIndexedNotNull { idx, mediaId ->
                val meta = mediaMetadata.objOrNull(mediaId) ?: return@mapIndexedNotNull null
                val source = meta.objOrNull("s") ?: return@mapIndexedNotNull null
                val mp4Url = source.strOrNull("mp4")?.replace("&amp;", "&")
                val imageUrl = (source.strOrNull("u") ?: source.strOrNull("gif"))?.replace("&amp;", "&")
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
        val directUrl = postData.strOrNull("url_overridden_by_dest")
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

        val cover = data.strOrNull("cover")?.takeIf { it.startsWith("http") }
        val title = data.strOrNull("title")
        val author = data.objOrNull("author")?.strOrNull("unique_id")

        // 1. TikTok Photo Slideshow (data.images array)
        val images = data.arrOrNull("images")
            ?.mapNotNull { (it as? JsonPrimitive)?.contentOrNull?.takeIf { url -> url.startsWith("http") } }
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
        val hdPlay = data.strOrNull("hdplay")?.takeIf { it.startsWith("http") }
        val sdPlay = data.strOrNull("play")?.takeIf { it.startsWith("http") }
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
        val post = root.objOrNull("thread")?.objOrNull("post")
            ?: return Result.failure(CustomThrowable(AppError.PostNotFound))
        val author = post.objOrNull("author")?.strOrNull("handle")
        val caption = post.objOrNull("record")?.strOrNull("text")
        val embed = post.objOrNull("embed") ?: return Result.failure(CustomThrowable(AppError.PostNotFound))

        val candidates = mutableListOf<MediaCandidate>()

        fun collectImages(embedObj: JsonObject) {
            val images = embedObj.arrOrNull("images") ?: return
            images.forEach { el ->
                val imgObj = el as? JsonObject ?: return@forEach
                val fullsize = imgObj.strOrNull("fullsize")
                    ?: imgObj.strOrNull("thumb")
                    ?: return@forEach
                val thumb = imgObj.strOrNull("thumb") ?: fullsize
                val alt = imgObj.strOrNull("alt")?.takeIf { it.isNotBlank() }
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
        embed.objOrNull("media")?.let { mediaObj ->
            collectImages(mediaObj)
        }

        // Video playlist embed: do not emit HLS .m3u8 playlists as direct MP4 downloads;
        // let YtDlpEngine handle Bluesky videos so FFmpeg muxes segments cleanly.
        val videoPlaylist = embed.strOrNull("playlist")
            ?: embed.objOrNull("media")?.strOrNull("playlist")
        if (!videoPlaylist.isNullOrBlank() && candidates.isEmpty()) {
            return Result.failure(CustomThrowable(AppError.ParserOutdated))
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

    private fun JsonObject.objOrNull(key: String): JsonObject? = this[key] as? JsonObject
    private fun JsonObject.arrOrNull(key: String): JsonArray? = this[key] as? JsonArray
    private fun JsonObject.strOrNull(key: String): String? = (this[key] as? JsonPrimitive)?.contentOrNull
    private fun JsonObject.boolOrNull(key: String): Boolean? = (this[key] as? JsonPrimitive)?.booleanOrNull
}
