package com.example

import com.example.data.MediaLinkParser
import com.example.data.MediaPreviewFetchResult
import com.example.data.UrlValidationState
import com.example.data.YouTubeMetadataFetcher
import kotlinx.coroutines.test.runTest
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class MediaLinkParserTest {

    @Test
    fun `empty and blank inputs return Empty`() {
        assertEquals(UrlValidationState.Empty, MediaLinkParser.validate(null))
        assertEquals(UrlValidationState.Empty, MediaLinkParser.validate(""))
        assertEquals(UrlValidationState.Empty, MediaLinkParser.validate("   \n\t  "))
        assertNull(MediaLinkParser.extractUrl("   "))
    }

    @Test
    fun `malformed and unsupported scheme inputs return Invalid`() {
        val invalidInputs = listOf(
            "hello world",
            "youtube",
            "ftp://example.com/video.mp4",
            "javascript:alert(1)",
            "file:///sdcard/movie.mp4",
            "https://localhost/video.mp4",
            "https://notahost",
            "https://www.youtube.com/watch?v=short",
            "https://youtu.be/",
            "https://www.youtube.com/playlist"
        )
        for (input in invalidInputs) {
            val state = MediaLinkParser.validate(input)
            assertTrue("Expected Invalid for '$input' but got $state", state is UrlValidationState.Invalid)
        }
    }

    @Test
    fun `universal platforms are accepted and labeled`() {
        val cases = listOf(
            "https://www.youtube.com/watch?v=dQw4w9WgXcQ" to "YouTube",
            "https://music.youtube.com/watch?v=dQw4w9WgXcQ" to "YouTube Music",
            "https://www.youtube.com/shorts/dQw4w9WgXcQ" to "Shorts",
            "https://www.youtube.com/live/dQw4w9WgXcQ" to "YouTube Live",
            "https://www.youtube.com/playlist?list=PL123456" to "YouTube Playlist",
            "https://www.instagram.com/reel/C8xyz123/" to "Instagram",
            "https://www.tiktok.com/@creator/video/7341234567890" to "TikTok",
            "https://x.com/user/status/180000000000000" to "X",
            "https://vimeo.com/123456789" to "Vimeo",
            "https://soundcloud.com/artist/track-name" to "SoundCloud",
            "https://soundcloud.com/artist/sets/album-name" to "SoundCloud Set",
            "https://cdn.example.com/media/clip.mp4" to "Direct Media",
            "instagram.com/p/ABC123/" to "Instagram"
        )
        for ((input, expectedPlatform) in cases) {
            val state = MediaLinkParser.validate(input)
            assertTrue("Expected Valid for '$input' but got $state", state is UrlValidationState.Valid)
            val valid = state as UrlValidationState.Valid
            assertEquals(expectedPlatform, valid.platformLabel)
        }
    }

    @Test
    fun `extracts URL from shared text and strips trailing punctuation`() {
        assertEquals(
            "https://www.instagram.com/reel/C8xyz123/",
            MediaLinkParser.extractUrl("Check out this reel: https://www.instagram.com/reel/C8xyz123/.")
        )
        assertEquals(
            "https://x.com/user/status/12345",
            MediaLinkParser.extractUrl("Look (https://x.com/user/status/12345), amazing!")
        )
        assertEquals(
            "https://www.tiktok.com/@user/video/999",
            MediaLinkParser.extractUrl("https://www.tiktok.com/@user/video/999;")
        )
        assertEquals(
            "https://en.wikipedia.org/wiki/Sample_(video)",
            MediaLinkParser.extractUrl("See https://en.wikipedia.org/wiki/Sample_(video).")
        )
    }

    @Test
    fun `preserves list index and t query parameters on YouTube links`() {
        val input = "https://www.youtube.com/watch?v=dQw4w9WgXcQ&list=PLabc123&index=4&t=95s&pp=extra"
        val valid = MediaLinkParser.validate(input) as UrlValidationState.Valid
        assertTrue(valid.isPlaylist)
        assertEquals(
            "https://www.youtube.com/watch?v=dQw4w9WgXcQ&list=PLabc123&index=4&t=95s",
            valid.normalizedUrl
        )

        val shortInput = "https://youtu.be/dQw4w9WgXcQ?list=PLxyz&t=12"
        val shortValid = MediaLinkParser.validate(shortInput) as UrlValidationState.Valid
        assertTrue(shortValid.isPlaylist)
        assertEquals(
            "https://www.youtube.com/watch?v=dQw4w9WgXcQ&list=PLxyz&t=12",
            shortValid.normalizedUrl
        )

        val legacyParsed = YouTubeMetadataFetcher.parseYouTubeLink(input)
        assertNotNull(legacyParsed)
        assertEquals(valid.normalizedUrl, legacyParsed!!.canonicalUrl)
        assertTrue(legacyParsed.isPlaylist)
    }

    @Test
    fun `fetcher returns Success on 200 and preserves list url`() = runTest {
        val client = mockClient { req ->
            val body = """{"title":"Test Song","author_name":"Artist","thumbnail_url":"https://i.ytimg.com/vi/dQw4w9WgXcQ/hqdefault.jpg"}"""
            Response.Builder()
                .request(req)
                .protocol(Protocol.HTTP_1_1)
                .code(200)
                .message("OK")
                .body(body.toResponseBody("application/json".toMediaType()))
                .build()
        }
        val fetcher = YouTubeMetadataFetcher(client)
        val url = "https://www.youtube.com/watch?v=dQw4w9WgXcQ&list=PL999&index=2&t=30"
        val result = fetcher.fetchPreview(url)
        assertTrue(result is MediaPreviewFetchResult.Success)
        val preview = (result as MediaPreviewFetchResult.Success).preview
        assertEquals("Test Song", preview.title)
        assertEquals("Artist", preview.channel)
        assertEquals("https://www.youtube.com/watch?v=dQw4w9WgXcQ&list=PL999&index=2&t=30", preview.url)
        assertTrue(preview.isPlaylist)
        assertEquals("YouTube", preview.platform)
    }

    @Test
    fun `fetcher marks 401 and 403 and non-YouTube links as AuthOrExtractorNeeded`() = runTest {
        for (status in listOf(401, 403)) {
            val client = mockClient { req ->
                Response.Builder()
                    .request(req)
                    .protocol(Protocol.HTTP_1_1)
                    .code(status)
                    .message("Forbidden")
                    .body("".toResponseBody("text/plain".toMediaType()))
                    .build()
            }
            val fetcher = YouTubeMetadataFetcher(client)
            val result = fetcher.fetchPreview("https://www.youtube.com/watch?v=dQw4w9WgXcQ")
            assertTrue("Expected AuthOrExtractorNeeded for $status", result is MediaPreviewFetchResult.AuthOrExtractorNeeded)
            assertEquals(status, (result as MediaPreviewFetchResult.AuthOrExtractorNeeded).httpCode)
        }

        val nonYtFetcher = YouTubeMetadataFetcher(mockClient { _ ->
            throw AssertionError("Should not hit YouTube oEmbed for non-YouTube links")
        })
        val igResult = nonYtFetcher.fetchPreview("https://www.instagram.com/reel/C8xyz123/")
        assertTrue(igResult is MediaPreviewFetchResult.AuthOrExtractorNeeded)
        assertEquals("Instagram", (igResult as MediaPreviewFetchResult.AuthOrExtractorNeeded).platformLabel)
        assertFalse(igResult.httpCode != null)
    }

    @Test
    fun `fetcher maps 404 to Unavailable and IOException to NetworkError`() = runTest {
        val notFoundFetcher = YouTubeMetadataFetcher(mockClient { req ->
            Response.Builder()
                .request(req)
                .protocol(Protocol.HTTP_1_1)
                .code(404)
                .message("Not Found")
                .body("".toResponseBody("text/plain".toMediaType()))
                .build()
        })
        assertEquals(
            MediaPreviewFetchResult.Unavailable,
            notFoundFetcher.fetchPreview("https://www.youtube.com/watch?v=dQw4w9WgXcQ")
        )

        val offlineFetcher = YouTubeMetadataFetcher(mockClient { _ ->
            throw IOException("offline")
        })
        assertEquals(
            MediaPreviewFetchResult.NetworkError,
            offlineFetcher.fetchPreview("https://www.youtube.com/watch?v=dQw4w9WgXcQ")
        )
    }

    private fun mockClient(handler: (okhttp3.Request) -> Response): OkHttpClient {
        return OkHttpClient.Builder()
            .addInterceptor(Interceptor { chain -> handler(chain.request()) })
            .build()
    }
}
