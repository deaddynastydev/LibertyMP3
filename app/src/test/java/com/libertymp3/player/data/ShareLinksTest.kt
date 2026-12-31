package com.libertymp3.player.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ShareLinksTest {

    private val track = Track(
        id = "NS050/01-NS050-Multi-Panel_Christmas-With-Mr-Rice.mp3",
        title = "Christmas with Mr. Rice",
        artist = "Multi-Panel",
        album = "Another Day, Another Way",
        identifier = "NS050",
        fileName = "01-NS050-Multi-Panel_Christmas-With-Mr-Rice.mp3",
        streamUrl = "https://archive.org/download/NS050/01-NS050-Multi-Panel_Christmas-With-Mr-Rice.mp3",
        pageUrl = "https://archive.org/details/NS050",
        artworkUrl = "https://archive.org/services/img/NS050",
        durationMs = 240_000L,
        licenseUrl = "http://creativecommons.org/licenses/by-nc-sa/4.0/",
        categoryId = "featured",
    )

    @Test
    fun encodeDecodeRoundTripKeepsAllFields() {
        val token = ShareLinks.encodeTrack(track)
        assertTrue(token.isNotBlank())
        assertTrue(!token.contains("+") && !token.contains("/") && !token.contains("="))
        assertEquals(track, ShareLinks.decodeTrack(token))
    }

    @Test
    fun shareUrlAndDeepLinkCanBeParsedBackToTrack() {
        val shareUrl = ShareLinks.buildShareUrl(track, "https://deaddynastydev.github.io/LibertyMP3/share/")
        assertTrue(shareUrl.startsWith("https://deaddynastydev.github.io/LibertyMP3/share/?t="))
        assertEquals(track, ShareLinks.parseLink(shareUrl))

        val deepLink = ShareLinks.buildDeepLink(track)
        assertTrue(deepLink.startsWith("libertymp3://track?t="))
        assertEquals(track, ShareLinks.parseLink(deepLink))

        // URL-encoded token (as some browsers/messengers may pass it) is still accepted.
        val encoded = java.net.URLEncoder.encode(ShareLinks.encodeTrack(track), "UTF-8")
        assertNotNull(ShareLinks.parseLink("libertymp3://track?t=$encoded"))
    }

    @Test
    fun malformedLinksReturnNull() {
        assertNull(ShareLinks.parseLink(""))
        assertNull(ShareLinks.parseLink("libertymp3://track?t=%%%invalid"))
        assertNull(ShareLinks.parseLink("libertymp3://track?t=" + ShareLinks.encodeTrack(track).dropLast(4)))
        assertNull(ShareLinks.decodeTrack("not-base64!!"))
    }
}
