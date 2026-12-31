package com.libertymp3.player.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StreamingServicesTest {

    @Test
    fun yandexAndVkUseTheirFullDesktopWebPlayer() {
        assertEquals(StreamingUserAgent.DESKTOP, StreamingService.YANDEX_MUSIC.userAgent)
        assertEquals("https://music.yandex.ru/", StreamingService.YANDEX_MUSIC.url)
        assertTrue(StreamingService.YANDEX_MUSIC.desktopDocumentHeaders)

        assertEquals(StreamingUserAgent.DESKTOP, StreamingService.VK_MUSIC.userAgent)
        assertEquals("https://vk.com/audio", StreamingService.VK_MUSIC.url)
        assertFalse(StreamingService.VK_MUSIC.desktopDocumentHeaders)
        assertTrue(StreamingService.VK_MUSIC.searchRequiresVkLogin)
    }

    @Test
    fun mobileServicesKeepMobileUserAgentWithoutWebViewMarker() {
        val webViewUa = "Mozilla/5.0 (Linux; Android 16; Pixel 9; wv) AppleWebKit/537.36 " +
            "(KHTML, like Gecko) Version/4.0 Chrome/133.0.0.0 Mobile Safari/537.36"
        val appleUa = StreamingService.APPLE_MUSIC.userAgentString(webViewUa)
        assertNotNull(appleUa)
        assertFalse(appleUa!!.contains("; wv"))
        assertTrue(appleUa.contains("Mobile Safari"))

        assertEquals(StreamingService.DESKTOP_USER_AGENT, StreamingService.VK_MUSIC.userAgentString(webViewUa))
        assertEquals(StreamingService.DESKTOP_USER_AGENT, StreamingService.YANDEX_MUSIC.userAgentString(webViewUa))
        assertTrue(StreamingService.DESKTOP_USER_AGENT.contains("Windows NT"))
        assertFalse(StreamingService.DESKTOP_USER_AGENT.contains("Mobile"))
    }

    @Test
    fun searchUrlsUseOfficialEndpointsAndEncodeQueries() {
        assertEquals(
            "https://music.yandex.ru/search?text=linkin%20park",
            StreamingService.YANDEX_MUSIC.searchUrl("linkin park"),
        )
        assertEquals(
            "https://music.yandex.ru/search?text=%D0%BA%D0%B8%D0%BD%D0%BE",
            StreamingService.YANDEX_MUSIC.searchUrl("  кино  "),
        )
        assertEquals(
            "https://music.apple.com/search?term=rock%20%26%20roll",
            StreamingService.APPLE_MUSIC.searchUrl("rock & roll"),
        )
        assertEquals(
            "https://vk.com/audio?q=linkin%20park",
            StreamingService.VK_MUSIC.searchUrl("linkin park"),
        )

        val expectedPrefixes = mapOf(
            StreamingService.ZVUK to "https://zvuk.com/search?q=test%20query",
            StreamingService.YOUTUBE_MUSIC to "https://music.youtube.com/search?q=test%20query",
            StreamingService.SPOTIFY to "https://open.spotify.com/search/test%20query",
            StreamingService.DEEZER to "https://www.deezer.com/search/test%20query",
            StreamingService.SOUNDCLOUD to "https://m.soundcloud.com/search?q=test%20query",
        )
        expectedPrefixes.forEach { (service, expected) ->
            assertEquals(expected, service.searchUrl("test query"))
        }
    }

    @Test
    fun everyServiceBuildsAValidSearchUrlAndRejectsBlankQueries() {
        StreamingService.entries.forEach { service ->
            val url = service.searchUrl("linkin park")
            assertNotNull("Missing search URL for ${service.key}", url)
            assertTrue("Search URL must be https for ${service.key}", url!!.startsWith("https://"))
            assertTrue("Query must be encoded for ${service.key}", url.contains("linkin%20park"))
            assertFalse("Placeholder must be replaced for ${service.key}", url.contains("%s"))
            assertNull("Blank query must not build a URL for ${service.key}", service.searchUrl("   "))
            assertNull(service.searchUrl(""))
        }
        assertEquals(1, StreamingService.entries.count { it.searchRequiresVkLogin })
        assertEquals(
            StreamingService.VK_MUSIC,
            StreamingService.entries.first { it.searchRequiresVkLogin },
        )
        assertEquals(null, StreamingService.byKey("unknown"))
        StreamingService.entries.forEach { assertEquals(it, StreamingService.byKey(it.key)) }
    }
}
