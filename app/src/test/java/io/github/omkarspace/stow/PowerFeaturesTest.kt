package io.github.omkarspace.stow

import io.github.omkarspace.stow.core.error.AppErrorMapper
import io.github.omkarspace.stow.data.engine.DownloadQueueManager
import io.github.omkarspace.stow.data.engine.YtDlpEngine
import io.github.omkarspace.stow.data.local.DownloadedMediaEntity
import io.github.omkarspace.stow.domain.model.AppError
import io.github.omkarspace.stow.domain.model.DownloadPreset
import io.github.omkarspace.stow.util.LibraryBackupManager
import io.github.omkarspace.stow.util.NetscapeCookieFormatter
import io.github.omkarspace.stow.util.SettingsBackupPayload
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class PowerFeaturesTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun `netscape cookie formatter converts headers and merges multiple sites safely`() {
        val ytCookies = NetscapeCookieFormatter.formatToNetscape(
            listOf("https://www.youtube.com" to "SID=abc123; HSID=xyz789; SID=dup"),
            expiryEpochSec = 1900000000L
        )
        assertTrue(ytCookies.startsWith("# Netscape HTTP Cookie File"))
        assertTrue(ytCookies.contains(".youtube.com\tTRUE\t/\tTRUE\t1900000000\tSID\tabc123"))
        assertTrue(ytCookies.contains(".youtube.com\tTRUE\t/\tTRUE\t1900000000\tHSID\txyz789"))
        assertEquals(1, ytCookies.lines().count { it.contains("\tSID\t") })

        val igCookies = NetscapeCookieFormatter.formatToNetscape(
            listOf("https://www.instagram.com" to "sessionid=ig_secret; csrftoken=csrf1"),
            expiryEpochSec = 1900000000L
        )
        val merged = NetscapeCookieFormatter.mergeNetscapeFiles(ytCookies, igCookies)
        assertTrue(merged.contains(".youtube.com\tTRUE\t/\tTRUE\t1900000000\tSID\tabc123"))
        assertTrue(merged.contains(".instagram.com\tTRUE\t/\tTRUE\t1900000000\tsessionid\tig_secret"))
    }

    @Test
    fun `yt-dlp parser exposes native mkv formats, live flag, and resolves 1-tap presets`() {
        val sampleJson = """
            {
              "id": "live4k01",
              "title": "4K HDR Concert",
              "uploader": "LiveMusic",
              "extractor_key": "Youtube",
              "duration": 0,
              "is_live": true,
              "formats": [
                {"format_id": "313", "height": 2160, "vcodec": "vp9", "filesize": 400000000},
                {"format_id": "137", "height": 1080, "vcodec": "avc1", "filesize": 120000000},
                {"format_id": "136", "height": 720, "vcodec": "avc1", "filesize": 60000000}
              ]
            }
        """.trimIndent()

        val info = YtDlpEngine.parseMediaInfoJson(sampleJson, "https://www.youtube.com/watch?v=live4k01")
        assertTrue(info.isLive)
        assertEquals("LIVE", info.formattedDuration())
        assertEquals(3, info.videoFormats.size)
        assertEquals(3, info.mkvVideoFormats.size)
        assertEquals("mkv", info.mkvVideoFormats.first().container)
        assertTrue(info.mkvVideoFormats.first().label.contains("MKV"))

        // Presets serialization roundtrip
        val encoded = DownloadPreset.encodeList(DownloadPreset.DEFAULTS)
        val decoded = DownloadPreset.decodeList(encoded)
        assertEquals(DownloadPreset.DEFAULTS.size, decoded.size)

        // Preset resolution
        val podcastOpt = YtDlpEngine.resolveFormatForPreset(info, DownloadPreset.DEFAULTS[0])
        assertTrue(podcastOpt.isAudio)
        assertEquals("mp3", podcastOpt.audioExt)
        assertEquals(true, podcastOpt.sponsorBlockOverride)

        val mkvOpt = YtDlpEngine.resolveFormatForPreset(info, DownloadPreset.DEFAULTS[3])
        assertFalse(mkvOpt.isAudio)
        assertEquals("mkv", mkvOpt.container)
        assertEquals("v_mkv_2160", mkvOpt.id)

        val saverOpt = YtDlpEngine.resolveFormatForPreset(info, DownloadPreset.DEFAULTS[2])
        assertEquals("v_720", saverOpt.id)
    }

    @Test
    fun `custom filename templates and per-platform subfolders format cleanly`() {
        assertEquals(
            "Stow_My VideoTitle.mp4",
            YtDlpEngine.buildOutputFileName(
                template = "{title}",
                namingPattern = "DEFAULT",
                title = "My: Video/Title?",
                creator = "Creator",
                platform = "Youtube",
                id = "abc",
                ext = "mp4",
                dateStr = "20261205"
            )
        )
        assertEquals(
            "20261205_My Video Title.mp4",
            YtDlpEngine.buildOutputFileName(
                template = "{date}_{title}",
                namingPattern = "DEFAULT",
                title = "My Video Title",
                creator = "Creator",
                platform = "Youtube",
                id = "abc",
                ext = "mp4",
                dateStr = "20261205"
            )
        )
        assertEquals(
            "Youtube_MKBHD_Review.mkv",
            YtDlpEngine.buildOutputFileName(
                template = "{platform}_{creator}_{title}",
                namingPattern = "DEFAULT",
                title = "Review",
                creator = "MKBHD",
                platform = "Youtube",
                id = "abc",
                ext = "mkv",
                dateStr = "20261205"
            )
        )

        assertEquals("Stow", YtDlpEngine.resolveAlbumPath("Stow", "Youtube", sortByPlatformSubfolder = false))
        assertEquals("Stow/YouTube", YtDlpEngine.resolveAlbumPath("Stow", "Youtube", sortByPlatformSubfolder = true))
        assertEquals("Stow/Instagram", YtDlpEngine.resolveAlbumPath("Stow", "Instagram", sortByPlatformSubfolder = true))
        assertEquals("Stow/TikTok", YtDlpEngine.resolveAlbumPath("Stow", "TikTok", sortByPlatformSubfolder = true))
        assertEquals("Stow/X", YtDlpEngine.resolveAlbumPath("Stow", "Twitter", sortByPlatformSubfolder = true))
        assertEquals("Stow/Reddit", YtDlpEngine.resolveAlbumPath("Stow", "Reddit", sortByPlatformSubfolder = true))
    }

    @Test
    fun `subtitle-only and thumbnail-only pickers locate expected files`() {
        val subFormat = YtDlpEngine.subtitleOnlyFormat("es")
        assertTrue(subFormat.isSubtitleOnly)
        val thumbFormat = YtDlpEngine.thumbnailOnlyFormat()
        assertTrue(thumbFormat.isThumbnailOnly)

        val dir = tempFolder.newFolder("aux_dl")
        dir.resolve("media.es.srt").writeText("1\n00:00:00,000 --> 00:00:02,000\nHola")
        dir.resolve("media.jpg").writeBytes(ByteArray(512))

        val pickedSub = YtDlpEngine.pickSubtitleFile(dir)
        assertNotNull(pickedSub)
        assertEquals("media.es.srt", pickedSub?.name)

        val pickedImg = YtDlpEngine.pickImageFile(dir)
        assertNotNull(pickedImg)
        assertEquals("media.jpg", pickedImg?.name)
    }

    @Test
    fun `full settings and library backup v2 roundtrips and supports legacy v1`() {
        val settings = SettingsBackupPayload(
            themeMode = "DARK",
            amoledDark = true,
            videoContainerPreference = "MKV",
            sponsorBlockEnabled = true,
            sponsorBlockCategories = "sponsor,intro,outro",
            filenameTemplate = "{date}_{title}",
            sortByPlatformSubfolder = true,
            chargingOnlyDownloads = true
        )
        val item = DownloadedMediaEntity(
            id = 1L,
            shortcode = "xyz123",
            slideIndex = 0,
            mediaType = "VIDEO",
            mediaStoreUri = "content://media/external/video/media/42",
            fileName = "Stow_Demo.mp4",
            fileSizeBytes = 1024L,
            sourceUrl = "https://www.youtube.com/watch?v=xyz123",
            createdAtMs = 1700000000000L,
            title = "Demo",
            platform = "YOUTUBE"
        )

        val fullJson = LibraryBackupManager.exportFullBackupJson(settings, listOf(item))
        val parsed = LibraryBackupManager.parseFullBackupJson(fullJson).getOrThrow()
        assertEquals(2, parsed.version)
        assertEquals("MKV", parsed.settings?.videoContainerPreference)
        assertEquals("sponsor,intro,outro", parsed.settings?.sponsorBlockCategories)
        assertTrue(parsed.settings?.chargingOnlyDownloads == true)
        assertEquals(1, parsed.library.size)
        assertEquals("xyz123", parsed.library.first().shortcode)

        // Legacy v1 list JSON still parses cleanly
        val legacyJson = LibraryBackupManager.exportToJson(listOf(item))
        val parsedLegacy = LibraryBackupManager.parseFullBackupJson(legacyJson).getOrThrow()
        assertEquals(1, parsedLegacy.version)
        assertEquals(1, parsedLegacy.library.size)
    }

    @Test
    fun `queue transient backoff schedule and charging error messaging`() {
        assertEquals(5L, DownloadQueueManager.computeBackoffSeconds(1))
        assertEquals(15L, DownloadQueueManager.computeBackoffSeconds(2))
        assertEquals(30L, DownloadQueueManager.computeBackoffSeconds(3))

        assertTrue(AppErrorMapper.toUserMessage(AppError.ChargingOnlyBlocked).contains("Charging", ignoreCase = true))
        assertTrue(AppErrorMapper.toQueueShortMessage(AppError.ChargingOnlyBlocked, null).contains("charger", ignoreCase = true))
    }

    @Test
    fun `yt-dlp stale version detection and youtube retryable error classification`() {
        assertTrue(YtDlpEngine.isVersionStale("2025.11.12", currentYear = 2026))
        assertTrue(YtDlpEngine.isVersionStale("bundled", currentYear = 2026))
        assertFalse(YtDlpEngine.isVersionStale("2026.04.10", currentYear = 2026))

        assertTrue(YtDlpEngine.isRetryableYouTubeError("ERROR: [youtube] n challenge solving failed"))
        assertTrue(YtDlpEngine.isRetryableYouTubeError("WARNING: Your yt-dlp version (2025.11.12) is older than 90 days"))
        assertTrue(YtDlpEngine.isRetryableYouTubeError("ERROR: Requested format is not available"))
        assertTrue(YtDlpEngine.isRetryableYouTubeError("ERROR: Only images are available for download"))
        assertEquals(AppError.YouTubeBotCheck, AppErrorMapper.fromMessage("ERROR: [youtube] n challenge solving failed"))
        assertEquals(AppError.NoInternet, AppErrorMapper.fromMessage("ERROR: Read timed out"))
    }

    @Test
    fun `cache key normalization strips tracking params while preserving media identity`() {
        assertEquals(
            "https://www.youtube.com/watch?v=dQw4w9WgXcQ",
            YtDlpEngine.normalizeCacheKey("https://www.youtube.com/watch?v=dQw4w9WgXcQ&si=abc123&feature=shared")
        )
        assertEquals(
            "https://www.instagram.com/reel/C12345",
            YtDlpEngine.normalizeCacheKey("https://www.instagram.com/reel/C12345/?igsh=xyz&utm_source=ig_web")
        )
        assertEquals(
            "https://www.youtube.com/playlist?list=PL999",
            YtDlpEngine.normalizeCacheKey("https://www.youtube.com/playlist?list=PL999&si=track99")
        )
    }

    @Test
    fun `parseExtraArgs blocks dangerous shell and file flags while supporting negative values`() {
        val parsed = YtDlpEngine.parseExtraArgs(
            """--exec "sh -c id" --exec=rm --cookies /tmp/c.txt -o /tmp/x --no-check-certificates --playlist-items -1 --geo-bypass"""
        )
        assertEquals(
            listOf("--playlist-items" to "-1", "--geo-bypass" to null),
            parsed
        )
    }

    @Test
    fun `backup preserves multi-slide carousel indices, duration, and file sizes`() {
        val slides = listOf(
            DownloadedMediaEntity(
                id = 1L,
                shortcode = "CAR123",
                slideIndex = 0,
                mediaType = "IMAGE",
                mediaStoreUri = "",
                fileName = "Stow_CAR123_0.jpg",
                fileSizeBytes = 2048L,
                sourceUrl = "https://www.instagram.com/p/CAR123/",
                createdAtMs = 1700000000000L,
                title = "Slide 1",
                durationSec = 0,
                platform = "INSTAGRAM"
            ),
            DownloadedMediaEntity(
                id = 2L,
                shortcode = "CAR123",
                slideIndex = 1,
                mediaType = "VIDEO",
                mediaStoreUri = "",
                fileName = "Stow_CAR123_1.mp4",
                fileSizeBytes = 9000L,
                sourceUrl = "https://www.instagram.com/p/CAR123/",
                createdAtMs = 1700000000001L,
                title = "Slide 2",
                durationSec = 42,
                platform = "INSTAGRAM"
            )
        )
        val json = LibraryBackupManager.exportFullBackupJson(SettingsBackupPayload(), slides)
        val parsed = LibraryBackupManager.parseFullBackupJson(json).getOrThrow()
        assertEquals(2, parsed.library.size)
        assertEquals(0, parsed.library[0].slideIndex)
        assertEquals(1, parsed.library[1].slideIndex)
        assertEquals(42, parsed.library[1].durationSec)
        assertEquals(9000L, parsed.library[1].fileSizeBytes)
    }

    @Test
    fun `app update semver handles prerelease tags and media writer detects gif and referer`() {
        assertTrue(io.github.omkarspace.stow.util.AppUpdateChecker.isNewerVersion("v3.2.1-beta", "3.2.0"))
        assertTrue(io.github.omkarspace.stow.util.AppUpdateChecker.isNewerVersion("v3.2.1", "3.2.1-beta"))
        assertFalse(io.github.omkarspace.stow.util.AppUpdateChecker.isNewerVersion("v3.2.1-beta", "3.2.1"))

        assertEquals("gif" to "image/gif", io.github.omkarspace.stow.data.local.MediaStoreWriter.detectImageExtension("https://i.redd.it/abc.gif"))
        assertEquals("webp" to "image/webp", io.github.omkarspace.stow.data.local.MediaStoreWriter.detectImageExtension("https://cdn.example.com/x", "image/webp"))
        assertEquals("https://www.instagram.com/", io.github.omkarspace.stow.data.local.MediaStoreWriter.refererForUrl("https://scontent.cdninstagram.com/v/t51"))
        assertEquals(null, io.github.omkarspace.stow.data.local.MediaStoreWriter.refererForUrl("https://i.redd.it/abc.jpg"))
    }

    @Test
    fun `proxy url sanitizer allows valid http and socks proxies and blocks injection`() {
        assertEquals("socks5://127.0.0.1:9050", YtDlpEngine.sanitizeProxyUrl("  socks5://127.0.0.1:9050  "))
        assertEquals("socks5h://user:pass@127.0.0.1:9050", YtDlpEngine.sanitizeProxyUrl("socks5h://user:pass@127.0.0.1:9050"))
        assertEquals("http://proxy.local:8080", YtDlpEngine.sanitizeProxyUrl("http://proxy.local:8080"))
        assertEquals("https://proxy.example.com:8443", YtDlpEngine.sanitizeProxyUrl("https://proxy.example.com:8443"))

        assertEquals("", YtDlpEngine.sanitizeProxyUrl(""))
        assertEquals("", YtDlpEngine.sanitizeProxyUrl("ftp://bad.host:21"))
        assertEquals("", YtDlpEngine.sanitizeProxyUrl("http://bad.host:8080 --exec rm"))
        assertEquals("", YtDlpEngine.sanitizeProxyUrl("socks5://127.0.0.1:9050;id"))
        assertEquals("", YtDlpEngine.sanitizeProxyUrl("http://127.0.0.1:8080\n--exec"))
    }

    @Test
    fun `smart vault auto-tagger formats creator handles and platform fallbacks cleanly`() {
        assertEquals("@mkbhd", YtDlpEngine.buildSmartAutoTag("Youtube", "@mkbhd"))
        assertEquals("@natgeo", YtDlpEngine.buildSmartAutoTag("Instagram", "natgeo"))
        assertEquals("Instagram", YtDlpEngine.buildSmartAutoTag("INSTAGRAM", "Unknown"))
        assertEquals("Reddit", YtDlpEngine.buildSmartAutoTag("REDDIT", ""))
        assertEquals("", YtDlpEngine.buildSmartAutoTag("WEB", "NA"))
    }

    @Test
    fun `multi-platform extractor never contacts third-party apis when fallback is disabled`() {
        val requestedHosts = mutableListOf<String>()
        val client = okhttp3.OkHttpClient.Builder()
            .addInterceptor { chain ->
                val req = chain.request()
                requestedHosts.add(req.url.host)
                okhttp3.Response.Builder()
                    .request(req)
                    .protocol(okhttp3.Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .body(
                        okhttp3.ResponseBody.create(
                            null,
                            """<meta property="og:image" content="https://cdn.example.com/photo.jpg">"""
                        )
                    )
                    .build()
            }
            .build()
        val json = kotlinx.serialization.json.Json { ignoreUnknownKeys = true; isLenient = true }
        val extractor = io.github.omkarspace.stow.data.extractor.MultiPlatformExtractor(client, json)

        val xParsed = io.github.omkarspace.stow.domain.model.ParsedUrl(
            rawUrl = "https://x.com/user/status/1234567890",
            canonicalUrl = "https://x.com/user/status/1234567890",
            shortcode = "1234567890",
            kind = io.github.omkarspace.stow.domain.model.UrlKind.POST,
            platform = io.github.omkarspace.stow.domain.model.Platform.X_TWITTER
        )
        val ttParsed = io.github.omkarspace.stow.domain.model.ParsedUrl(
            rawUrl = "https://www.tiktok.com/@user/video/7123456789",
            canonicalUrl = "https://www.tiktok.com/@user/video/7123456789",
            shortcode = "7123456789",
            kind = io.github.omkarspace.stow.domain.model.UrlKind.REEL,
            platform = io.github.omkarspace.stow.domain.model.Platform.TIKTOK
        )

        kotlinx.coroutines.runBlocking {
            extractor.extract(xParsed, allowThirdPartyFallback = false)
            extractor.extract(ttParsed, allowThirdPartyFallback = false)
        }

        assertFalse("vxtwitter should never be queried when opt-in is OFF", requestedHosts.any { it.contains("vxtwitter") })
        assertFalse("tikwm should never be queried when opt-in is OFF", requestedHosts.any { it.contains("tikwm") })
        assertTrue(requestedHosts.contains("x.com"))
        assertTrue(requestedHosts.contains("www.tiktok.com"))
    }
}
