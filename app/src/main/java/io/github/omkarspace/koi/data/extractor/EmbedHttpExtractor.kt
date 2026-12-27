package io.github.omkarspace.koi.data.extractor

import io.github.omkarspace.koi.data.remote.dto.StrategyDto
import io.github.omkarspace.koi.domain.model.AppError
import io.github.omkarspace.koi.domain.model.CustomThrowable
import io.github.omkarspace.koi.domain.model.MediaCandidate
import io.github.omkarspace.koi.domain.model.MediaType
import io.github.omkarspace.koi.domain.model.ParsedUrl
import io.github.omkarspace.koi.domain.model.Platform
import io.github.omkarspace.koi.domain.model.UrlKind
import io.github.omkarspace.koi.util.ExtractionLogger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.CookieJar
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit
import java.util.regex.Pattern

class EmbedHttpExtractor(
    private val baseOkHttpClient: OkHttpClient,
    private val instagramCookiesProvider: (suspend () -> Pair<String, String?>?)? = null
) : MediaExtractorStrategy {

    override val id: String = "HTTP_EMBED"

    private val igAppId = "936619743392459"

    private val videoUrlFallbackPattern = Pattern.compile(
        """\\?"(?:video_url|playback_url)\\?"\s*:\s*\\?"(https?:[^"\\]*(?:\\[^"\\][^"\\]*)*)\\?""""
    )
    private val videoVersionsUrlPattern = Pattern.compile(
        """\\?"video_versions\\?"\s*:\s*\[\s*\{[^}]*?\\?"url\\?"\s*:\s*\\?"(https?:[^"\\]*(?:\\[^"\\][^"\\]*)*)\\?""""
    )
    private val mp4DirectPattern = Pattern.compile(
        """(https?:(?:\\/|/){2}[^"'\s\\<>]+?\.mp4[^"'\s\\<>]*)"""
    )
    private val displayUrlFallbackPattern = Pattern.compile(
        """\\?"display_url\\?"\s*:\s*\\?"(https?:[^"\\]*(?:\\[^"\\][^"\\]*)*)\\?""""
    )
    private val imageVersionsUrlPattern = Pattern.compile(
        """\\?"image_versions2\\?"\s*:\s*\{\s*\\?"candidates\\?"\s*:\s*\[\s*\{[^}]*?\\?"url\\?"\s*:\s*\\?"(https?:[^"\\]*(?:\\[^"\\][^"\\]*)*)\\?""""
    )
    private val ogVideoPattern = Pattern.compile(
        """<meta[^>]+property=["']og:video(?::secure_url)?["'][^>]+content=["'](https?://[^"']+)["']""",
        Pattern.CASE_INSENSITIVE
    )
    private val ogImagePattern = Pattern.compile(
        """<meta[^>]+property=["']og:image["'][^>]+content=["'](https?://[^"']+)["']""",
        Pattern.CASE_INSENSITIVE
    )
    private val ogDescPattern = Pattern.compile(
        """<meta[^>]+property=["']og:description["'][^>]+content=["']([^"']+)["']""",
        Pattern.CASE_INSENSITIVE
    )
    private val usernameJsonPattern = Pattern.compile(
        """\\?"username\\?"\s*:\s*\\?"([A-Za-z0-9._]{1,30})\\?""""
    )
    private val embeddedImgPattern = Pattern.compile(
        """<img[^>]+class=["'][^"']*EmbeddedMediaImage[^"']*["'][^>]+src=["'](https?://[^"']+)["']""",
        Pattern.CASE_INSENSITIVE
    )
    private val videoTagPattern = Pattern.compile(
        """<video[^>]+src=["'](https?://[^"']+)["']""",
        Pattern.CASE_INSENSITIVE
    )

    override suspend fun extract(
        parsedUrl: ParsedUrl,
        strategyConfig: StrategyDto,
        userAgent: String
    ): Result<List<MediaCandidate>> = withContext(Dispatchers.IO) {
        try {
            val client = baseOkHttpClient.newBuilder()
                .connectTimeout(strategyConfig.timeoutMs, TimeUnit.MILLISECONDS)
                .readTimeout(strategyConfig.timeoutMs, TimeUnit.MILLISECONDS)
                .followRedirects(true)
                .cookieJar(CookieJar.NO_COOKIES)
                .addNetworkInterceptor { chain ->
                    val req = chain.request()
                    val host = req.url.host
                    val isIg = host.equals("instagram.com", ignoreCase = true) ||
                        host.endsWith(".instagram.com", ignoreCase = true)
                    if (!isIg) {
                        chain.proceed(
                            req.newBuilder()
                                .removeHeader("Cookie")
                                .removeHeader("X-CSRFToken")
                                .build()
                        )
                    } else {
                        chain.proceed(req)
                    }
                }
                .build()

            val cookiePair = runCatching { instagramCookiesProvider?.invoke() }.getOrNull()

            // 1. Instagram Highlights (/stories/highlights/<id>/ or decoded /s/<base64>)
            if (parsedUrl.kind == UrlKind.HIGHLIGHT) {
                return@withContext extractHighlight(client, parsedUrl, userAgent, cookiePair)
            }

            // 1b. Instagram Stories (/stories/<username>/[<storyId>]) — requires local cookies
            if (parsedUrl.kind == UrlKind.STORY) {
                return@withContext extractStory(client, parsedUrl, userAgent, cookiePair)
            }

            val baseTemplate = if (parsedUrl.kind == UrlKind.REEL && strategyConfig.endpointTemplate.contains("/p/{shortcode}/")) {
                strategyConfig.endpointTemplate.replace("/p/{shortcode}/", "/reel/{shortcode}/")
            } else {
                strategyConfig.endpointTemplate
            }
            val targetUrl = baseTemplate.replace("{shortcode}", parsedUrl.shortcode)

            val isInstagramHost = targetUrl.toHttpUrlOrNull()?.host?.let { h ->
                h.equals("instagram.com", ignoreCase = true) || h.endsWith(".instagram.com", ignoreCase = true)
            } == true

            // 2. For Carousels & Posts when user has local Instagram cookies, query the authenticated
            // JSON API first so multi-slide photo+video carousels return 100% of slides in full HD.
            if (parsedUrl.kind == UrlKind.POST &&
                cookiePair != null &&
                isInstagramHost
            ) {
                val apiCandidates = fetchAuthenticatedPostCarousel(client, parsedUrl, userAgent, cookiePair)
                if (apiCandidates.isNotEmpty()) {
                    ExtractionLogger.log("HTTP_EMBED", "Authenticated IG carousel API extracted ${apiCandidates.size} slide(s)")
                    return@withContext Result.success(apiCandidates)
                }
            }

            ExtractionLogger.log("HTTP_EMBED", "GET $targetUrl")
            val requestBuilder = Request.Builder()
                .url(targetUrl)
                .header("User-Agent", userAgent)
                .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
                .header("Accept-Language", "en-US,en;q=0.9")
                .header("Sec-Fetch-Dest", "document")
                .header("Sec-Fetch-Mode", "navigate")
            if (cookiePair != null && isInstagramHost) {
                requestBuilder.header("Cookie", cookiePair.first)
            }

            client.newCall(requestBuilder.build()).execute().use { response ->
                ExtractionLogger.log("HTTP_EMBED", "HTTP ${response.code}")
                if (response.code == 404) return@withContext Result.failure(CustomThrowable(AppError.PostNotFound))
                if (response.code == 429) return@withContext Result.failure(CustomThrowable(AppError.NetworkRateLimited))
                if (!response.isSuccessful) return@withContext Result.failure(CustomThrowable(AppError.ParserOutdated))

                val body = response.body?.string() ?: ""
                if (body.contains("This Account is Private", ignoreCase = true) ||
                    body.contains("\"is_private\":true", ignoreCase = true)
                ) {
                    ExtractionLogger.log("HTTP_EMBED", "Private account detected")
                    return@withContext Result.failure(CustomThrowable(AppError.PrivateAccountNotSupported))
                }

                val candidates = parseCandidatesFromHtml(
                    body = body,
                    shortcode = parsedUrl.shortcode,
                    urlKind = parsedUrl.kind,
                    sourceUrl = parsedUrl.canonicalUrl,
                    strategyConfig = strategyConfig
                )

                if (candidates.isNotEmpty()) {
                    ExtractionLogger.log("HTTP_EMBED", "Extracted ${candidates.size} item(s)")
                    Result.success(candidates)
                } else {
                    ExtractionLogger.log("HTTP_EMBED", "No matching media in HTML; falling back")
                    Result.failure(CustomThrowable(AppError.ParserOutdated))
                }
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: UnknownHostException) {
            ExtractionLogger.log("HTTP_EMBED", "Offline: ${e.message}")
            Result.failure(CustomThrowable(AppError.NoInternet))
        } catch (e: IOException) {
            ExtractionLogger.log("HTTP_EMBED", "IO error: ${e.message}")
            Result.failure(CustomThrowable(AppError.NoInternet))
        } catch (e: Exception) {
            ExtractionLogger.log("HTTP_EMBED", "Error: ${e.message}")
            Result.failure(e)
        }
    }

    private fun extractHighlight(
        client: OkHttpClient,
        parsedUrl: ParsedUrl,
        userAgent: String,
        cookiePair: Pair<String, String?>?
    ): Result<List<MediaCandidate>> {
        if (cookiePair == null) {
            ExtractionLogger.log("IG_HIGHLIGHT", "Highlights require Instagram login cookies")
            return Result.failure(CustomThrowable(AppError.CookiesRequired))
        }
        val apiUrl = "https://www.instagram.com/api/v1/feed/reels_media/?reel_ids=highlight:${parsedUrl.shortcode}"
        ExtractionLogger.log("IG_HIGHLIGHT", "GET $apiUrl")
        val reqBuilder = Request.Builder()
            .url(apiUrl)
            .header("User-Agent", userAgent)
            .header("Accept", "*/*")
            .header("X-IG-App-ID", igAppId)
            .header("X-Requested-With", "XMLHttpRequest")
            .header("Referer", parsedUrl.canonicalUrl)
            .header("Cookie", cookiePair.first)
        cookiePair.second?.let { csrf -> reqBuilder.header("X-CSRFToken", csrf) }

        client.newCall(reqBuilder.build()).execute().use { response ->
            ExtractionLogger.log("IG_HIGHLIGHT", "HTTP ${response.code}")
            if (response.code == 401 || response.code == 403) {
                return Result.failure(CustomThrowable(AppError.CookiesRequired))
            }
            if (response.code == 404) return Result.failure(CustomThrowable(AppError.PostNotFound))
            if (response.code == 429) return Result.failure(CustomThrowable(AppError.NetworkRateLimited))
            if (!response.isSuccessful) return Result.failure(CustomThrowable(AppError.CookiesRequired))

            val body = response.body?.string().orEmpty()
            if (body.contains("\"require_login\":true", ignoreCase = true) || !body.trimStart().startsWith("{")) {
                return Result.failure(CustomThrowable(AppError.CookiesRequired))
            }
            val items = InstagramMediaParser.parseHighlightsJson(body, parsedUrl.shortcode, parsedUrl.canonicalUrl)
            return if (items.isNotEmpty()) {
                ExtractionLogger.log("IG_HIGHLIGHT", "Extracted ${items.size} highlight slide(s)")
                Result.success(items)
            } else {
                Result.failure(CustomThrowable(AppError.PostNotFound))
            }
        }
    }

    private fun extractStory(
        client: OkHttpClient,
        parsedUrl: ParsedUrl,
        userAgent: String,
        cookiePair: Pair<String, String?>?
    ): Result<List<MediaCandidate>> {
        if (cookiePair == null) {
            ExtractionLogger.log("IG_STORY", "Stories require Instagram login cookies")
            return Result.failure(CustomThrowable(AppError.CookiesRequired))
        }
        val username = Regex("""/stories/([A-Za-z0-9._]{1,30})""", RegexOption.IGNORE_CASE)
            .find(parsedUrl.canonicalUrl)
            ?.groupValues?.getOrNull(1)
            ?.takeIf { it.isNotBlank() && !it.equals("highlights", ignoreCase = true) }
            ?: return Result.failure(CustomThrowable(AppError.InvalidUrl))

        val profileUrl = "https://www.instagram.com/api/v1/users/web_profile_info/?username=$username"
        ExtractionLogger.log("IG_STORY", "GET $profileUrl")
        val profileReq = Request.Builder()
            .url(profileUrl)
            .header("User-Agent", userAgent)
            .header("Accept", "*/*")
            .header("X-IG-App-ID", igAppId)
            .header("X-Requested-With", "XMLHttpRequest")
            .header("Referer", parsedUrl.canonicalUrl)
            .header("Cookie", cookiePair.first)
            .apply { cookiePair.second?.let { header("X-CSRFToken", it) } }
            .build()

        val userId = client.newCall(profileReq).execute().use { resp ->
            ExtractionLogger.log("IG_STORY", "Profile HTTP ${resp.code}")
            if (resp.code == 401 || resp.code == 403) return Result.failure(CustomThrowable(AppError.CookiesRequired))
            if (resp.code == 404) return Result.failure(CustomThrowable(AppError.PostNotFound))
            if (resp.code == 429) return Result.failure(CustomThrowable(AppError.NetworkRateLimited))
            if (!resp.isSuccessful) return Result.failure(CustomThrowable(AppError.ParserOutdated))
            val body = resp.body?.string().orEmpty()
            if (body.contains("\"require_login\":true", ignoreCase = true) || !body.trimStart().startsWith("{")) {
                return Result.failure(CustomThrowable(AppError.CookiesRequired))
            }
            if (body.contains("\"is_private\":true", ignoreCase = true)) {
                return Result.failure(CustomThrowable(AppError.PrivateAccountNotSupported))
            }
            Regex(""""id"\s*:\s*"(\d{4,25})"""").find(body)?.groupValues?.getOrNull(1)
        } ?: return Result.failure(CustomThrowable(AppError.PostNotFound))

        val apiUrl = "https://www.instagram.com/api/v1/feed/reels_media/?reel_ids=$userId"
        ExtractionLogger.log("IG_STORY", "GET $apiUrl")
        val storyReq = Request.Builder()
            .url(apiUrl)
            .header("User-Agent", userAgent)
            .header("Accept", "*/*")
            .header("X-IG-App-ID", igAppId)
            .header("X-Requested-With", "XMLHttpRequest")
            .header("Referer", parsedUrl.canonicalUrl)
            .header("Cookie", cookiePair.first)
            .apply { cookiePair.second?.let { header("X-CSRFToken", it) } }
            .build()

        client.newCall(storyReq).execute().use { response ->
            ExtractionLogger.log("IG_STORY", "Stories HTTP ${response.code}")
            if (response.code == 401 || response.code == 403) return Result.failure(CustomThrowable(AppError.CookiesRequired))
            if (response.code == 404) return Result.failure(CustomThrowable(AppError.PostNotFound))
            if (response.code == 429) return Result.failure(CustomThrowable(AppError.NetworkRateLimited))
            if (!response.isSuccessful) return Result.failure(CustomThrowable(AppError.CookiesRequired))

            val body = response.body?.string().orEmpty()
            if (body.contains("\"require_login\":true", ignoreCase = true) || !body.trimStart().startsWith("{")) {
                return Result.failure(CustomThrowable(AppError.CookiesRequired))
            }
            val items = InstagramMediaParser.parseHighlightsJson(body, parsedUrl.shortcode, parsedUrl.canonicalUrl)
            return if (items.isNotEmpty()) {
                ExtractionLogger.log("IG_STORY", "Extracted ${items.size} story slide(s)")
                Result.success(items)
            } else {
                Result.failure(CustomThrowable(AppError.PostNotFound))
            }
        }
    }

    private fun fetchAuthenticatedPostCarousel(
        client: OkHttpClient,
        parsedUrl: ParsedUrl,
        userAgent: String,
        cookiePair: Pair<String, String?>
    ): List<MediaCandidate> {
        val apiUrl = "https://www.instagram.com/p/${parsedUrl.shortcode}/?__a=1&__d=dis"
        val reqBuilder = Request.Builder()
            .url(apiUrl)
            .header("User-Agent", userAgent)
            .header("Accept", "application/json, text/plain, */*")
            .header("X-IG-App-ID", igAppId)
            .header("X-Requested-With", "XMLHttpRequest")
            .header("Referer", parsedUrl.canonicalUrl)
            .header("Cookie", cookiePair.first)
        cookiePair.second?.let { csrf -> reqBuilder.header("X-CSRFToken", csrf) }

        return runCatching {
            client.newCall(reqBuilder.build()).execute().use { response ->
                if (!response.isSuccessful) return emptyList()
                val body = response.body?.string().orEmpty()
                if (!body.trimStart().startsWith("{")) return emptyList()
                InstagramMediaParser.parseCarouselOrPostJson(body, parsedUrl.shortcode, parsedUrl.canonicalUrl)
            }
        }.getOrDefault(emptyList())
    }

    internal fun parseCandidatesFromHtml(
        body: String,
        shortcode: String,
        urlKind: UrlKind,
        sourceUrl: String = "https://www.instagram.com/p/$shortcode/",
        strategyConfig: StrategyDto
    ): List<MediaCandidate> {
        val caption = extractFirstGroup(ogDescPattern, body)?.let { decodeHtmlEntities(it) }
        val creatorHandle = extractFirstGroup(usernameJsonPattern, body)

        // 1. Structured JSON carousel parser (handles edge_sidecar_to_children & carousel_media cleanly in exact slide order!)
        if (urlKind != UrlKind.REEL) {
            val structuredCarousel = InstagramMediaParser.extractCarouselFromHtml(body, shortcode, sourceUrl)
            if (structuredCarousel.size > 1) {
                return structuredCarousel.map { slide ->
                    slide.copy(
                        caption = slide.caption ?: caption,
                        creatorHandle = slide.creatorHandle ?: creatorHandle
                    )
                }
            }
        }

        val seenUrls = LinkedHashSet<String>()
        val seenAssetKeys = LinkedHashSet<String>()
        val candidates = mutableListOf<MediaCandidate>()

        val imageUrls = LinkedHashSet<String>()
        strategyConfig.imageRegex?.takeIf { it.isNotBlank() }?.let { regexStr ->
            runCatching { extractMatches(Pattern.compile(regexStr), body, imageUrls) }
        }
        extractMatches(displayUrlFallbackPattern, body, imageUrls)
        extractMatches(imageVersionsUrlPattern, body, imageUrls)
        extractMatches(embeddedImgPattern, body, imageUrls)
        extractMatches(ogImagePattern, body, imageUrls)
        val imageList = imageUrls
            .filterNot { InstagramMediaParser.isJunkInstagramUrl(it) }
            .filter { seenAssetKeys.add(InstagramMediaParser.assetDedupeKey(it)) }

        val videoUrls = LinkedHashSet<String>()
        strategyConfig.videoRegex?.takeIf { it.isNotBlank() }?.let { regexStr ->
            runCatching { extractMatches(Pattern.compile(regexStr), body, videoUrls) }
        }
        extractMatches(videoUrlFallbackPattern, body, videoUrls)
        extractMatches(videoVersionsUrlPattern, body, videoUrls)
        extractMatches(videoTagPattern, body, videoUrls)
        extractMatches(ogVideoPattern, body, videoUrls)
        if (videoUrls.isEmpty()) {
            extractMatches(mp4DirectPattern, body, videoUrls)
        }

        val seenVideoKeys = LinkedHashSet<String>()
        val validVideos = videoUrls
            .filterNot { InstagramMediaParser.isJunkInstagramUrl(it) }
            .filter { seenVideoKeys.add(InstagramMediaParser.assetDedupeKey(it)) }

        val isKnownVideoPost = urlKind == UrlKind.REEL ||
            body.contains("\"is_video\":true", ignoreCase = true) ||
            body.contains("EmbedIsVideo", ignoreCase = true)

        if (isKnownVideoPost && validVideos.isEmpty()) {
            return emptyList()
        }

        var slideIndex = 0
        validVideos.forEachIndexed { idx, videoUrl ->
            if (seenUrls.add(videoUrl)) {
                val thumb = imageList.getOrNull(idx) ?: imageList.firstOrNull()
                candidates.add(
                    MediaCandidate(
                        shortcode = shortcode,
                        slideIndex = slideIndex++,
                        mediaType = MediaType.VIDEO,
                        downloadUrl = videoUrl,
                        thumbnailUrl = thumb,
                        caption = caption,
                        creatorHandle = creatorHandle,
                        platform = Platform.INSTAGRAM,
                        sourceUrl = sourceUrl
                    )
                )
            }
        }

        if (urlKind != UrlKind.REEL) {
            val imagesToAdd = if (validVideos.isEmpty()) {
                imageList
            } else if (imageList.size > validVideos.size) {
                imageList.drop(validVideos.size)
            } else {
                emptyList()
            }

            imagesToAdd.forEach { imageUrl ->
                if (seenUrls.add(imageUrl)) {
                    candidates.add(
                        MediaCandidate(
                            shortcode = shortcode,
                            slideIndex = slideIndex++,
                            mediaType = MediaType.IMAGE,
                            downloadUrl = imageUrl,
                            thumbnailUrl = imageUrl,
                            caption = caption,
                            creatorHandle = creatorHandle,
                            platform = Platform.INSTAGRAM,
                            sourceUrl = sourceUrl
                        )
                    )
                }
            }
        }

        return candidates
    }

    private fun extractFirstGroup(pattern: Pattern, body: String): String? {
        val m = pattern.matcher(body)
        return if (m.find()) m.group(1)?.trim()?.takeIf { it.isNotBlank() } else null
    }

    private fun extractMatches(pattern: Pattern, body: String, destination: MutableSet<String>) {
        val matcher = pattern.matcher(body)
        while (matcher.find()) {
            val rawUrl = matcher.group(1) ?: continue
            val cleanUrl = unescapeUrl(rawUrl)
            if (cleanUrl.startsWith("http://") || cleanUrl.startsWith("https://")) {
                destination.add(cleanUrl)
            }
        }
    }

    internal fun unescapeUrl(url: String): String {
        return url
            .replace("\\\\/", "/")
            .replace("\\/", "/")
            .replace("\\\\u0026", "&")
            .replace("\\u0026", "&")
            .replace("&amp;", "&")
            .replace("\\&", "&")
            .trim()
    }

    private fun decodeHtmlEntities(text: String): String {
        return text
            .replace("&amp;", "&")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
    }
}
