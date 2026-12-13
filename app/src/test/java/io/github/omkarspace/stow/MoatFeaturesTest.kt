package io.github.omkarspace.stow

import io.github.omkarspace.stow.data.engine.StowMediaProcessor
import io.github.omkarspace.stow.data.extractor.MultiPlatformExtractor
import io.github.omkarspace.stow.domain.model.MediaType
import io.github.omkarspace.stow.domain.model.ParsedUrl
import io.github.omkarspace.stow.domain.model.Platform
import io.github.omkarspace.stow.domain.model.UrlKind
import io.github.omkarspace.stow.domain.usecase.ValidateUrlUseCase
import io.github.omkarspace.stow.util.LanShareServer
import io.github.omkarspace.stow.util.TranscriptParser
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MoatFeaturesTest {

    private val validator = ValidateUrlUseCase()
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    private val multiExtractor = MultiPlatformExtractor(OkHttpClient(), json)

    @Test
    fun `transcript parser indexes vtt and srt cues, deduplicates rolling lines, and jumps to exact timestamps`() {
        val sampleVtt = """
            WEBVTT
            Kind: captions
            Language: en

            00:00:02.000 --> 00:00:05.000
            Welcome back to the kitchen

            00:00:04.000 --> 00:00:07.500
            Welcome back to the kitchen today

            00:00:42.100 --> 00:00:46.000
            Now add the <b>garlic pasta</b> sauce slowly
        """.trimIndent()

        val parsed = TranscriptParser.parseSubtitleContent(sampleVtt)
        assertEquals(2, parsed.cueCount)
        assertTrue(parsed.plainText.contains("garlic pasta"))
        assertTrue(!parsed.plainText.contains("<b>"))

        val hit = TranscriptParser.findMatch(parsed.cuesJson, "garlic pasta")
        assertNotNull(hit)
        assertEquals(42, hit!!.startSec)
        assertEquals("0:42", hit.formattedTime)
        assertTrue(hit.snippet.contains("garlic pasta"))

        assertNull(TranscriptParser.findMatch(parsed.cuesJson, "nonexistent phrase"))
    }

    @Test
    fun `bluesky atproto parser extracts multi-photo carousel with fullsize urls and alt text`() {
        val url = "https://bsky.app/profile/design.bsky.social/post/3lbxyz12345"
        val parsedUrl = validator(url).getOrThrow()
        assertEquals(Platform.BLUESKY, parsedUrl.platform)
        assertEquals("3lbxyz12345", parsedUrl.shortcode)

        val threadJson = """
            {
              "thread": {
                "post": {
                  "author": { "handle": "design.bsky.social" },
                  "record": { "text": "Hardware sketches from today" },
                  "embed": {
                    "images": [
                      {
                        "thumb": "https://cdn.bsky.app/img/feed_thumbnail/1.jpg",
                        "fullsize": "https://cdn.bsky.app/img/feed_fullsize/1.jpg",
                        "alt": "Top chassis view"
                      },
                      {
                        "thumb": "https://cdn.bsky.app/img/feed_thumbnail/2.jpg",
                        "fullsize": "https://cdn.bsky.app/img/feed_fullsize/2.jpg",
                        "alt": "Side button detail"
                      }
                    ]
                  }
                }
              }
            }
        """.trimIndent()

        val candidates = multiExtractor.parseBlueskyThreadJson(threadJson, parsedUrl).getOrThrow()
        assertEquals(2, candidates.size)
        assertEquals("https://cdn.bsky.app/img/feed_fullsize/1.jpg", candidates[0].downloadUrl)
        assertEquals("design.bsky.social", candidates[0].creatorHandle)
        assertTrue(candidates[0].caption!!.contains("Top chassis view"))
        assertEquals(MediaType.IMAGE, candidates[1].mediaType)
    }

    @Test
    fun `imgur album parser extracts ordered images and videos and pinterest upgrades to originals`() {
        val imgurUrl = validator("https://imgur.com/a/MyAlbum99").getOrThrow()
        assertEquals(Platform.IMGUR, imgurUrl.platform)
        assertEquals("MyAlbum99", imgurUrl.shortcode)

        val imgurHtml = """
            <meta property="og:title" content="Desk Setup Gallery">
            <img src="https://i.imgur.com/AbCdE12.jpg">
            <source src="https://i.imgur.com/ZyXwV98.mp4">
        """.trimIndent()
        val imgurItems = multiExtractor.parseImgurHtml(imgurHtml, imgurUrl).getOrThrow()
        assertEquals(2, imgurItems.size)
        assertEquals(MediaType.IMAGE, imgurItems[0].mediaType)
        assertEquals(MediaType.VIDEO, imgurItems[1].mediaType)

        val pinUrl = ParsedUrl(
            rawUrl = "https://www.pinterest.com/pin/123456/",
            canonicalUrl = "https://www.pinterest.com/pin/123456/",
            shortcode = "123456",
            kind = UrlKind.POST,
            platform = Platform.PINTEREST
        )
        val pinHtml = """<meta property="og:image" content="https://i.pinimg.com/736x/aa/bb/cc/poster.jpg">"""
        val pinItems = multiExtractor.parseGenericMetaHtml(pinHtml, pinUrl).getOrThrow()
        assertEquals("https://i.pinimg.com/originals/aa/bb/cc/poster.jpg", pinItems.first().downloadUrl)
    }

    @Test
    fun `ffmpeg share-ready bitrate calculator fits discord and whatsapp ceilings safely`() {
        val shortDiscord = StowMediaProcessor.computeTargetVideoBitrateKbps(durationSec = 15, targetMb = 9.2, audioKbps = 96)
        val longDiscord = StowMediaProcessor.computeTargetVideoBitrateKbps(durationSec = 180, targetMb = 9.2, audioKbps = 96)
        val whatsapp60s = StowMediaProcessor.computeTargetVideoBitrateKbps(durationSec = 60, targetMb = 14.8, audioKbps = 128)

        assertTrue("Short clip bitrate should stay well within cap", shortDiscord in 4_000..6_000)
        assertTrue("Long clip bitrate should drop to fit 9.2MB", longDiscord in 250..500)
        assertTrue("WhatsApp 60s bitrate should be ~1800kbps", whatsapp60s in 1_500..2_100)
    }

    @Test
    fun `lan share server generates unique 128-bit hex session tokens`() {
        val t1 = LanShareServer.generateSessionToken()
        val t2 = LanShareServer.generateSessionToken()
        assertEquals(32, t1.length)
        assertTrue(t1.all { it in '0'..'9' || it in 'a'..'f' })
        assertNotEquals(t1, t2)
    }
}
