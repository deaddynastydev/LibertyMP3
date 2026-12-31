package com.libertymp3.player.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ArchiveParserTest {

    @Test
    fun parsesDurationsInDifferentFormats() {
        assertEquals(256_780L, ArchiveParser.parseDurationMs("256.78"))
        assertEquals(269_000L, ArchiveParser.parseDurationMs("04:29"))
        assertEquals(3_753_000L, ArchiveParser.parseDurationMs("1:02:33"))
        assertNull(ArchiveParser.parseDurationMs(null))
        assertNull(ArchiveParser.parseDurationMs(""))
        assertNull(ArchiveParser.parseDurationMs("not-a-number"))
    }

    @Test
    fun buildsEncodedStreamUrlKeepingPathSegments() {
        val url = ArchiveParser.buildStreamUrl(
            "my_item",
            "folder/01 First Track & More#1.mp3",
        )
        assertEquals(
            "https://archive.org/download/my_item/folder/01%20First%20Track%20%26%20More%231.mp3",
            url,
        )
        assertEquals("https://archive.org/details/ird059", ArchiveParser.buildPageUrl("ird059"))
    }

    @Test
    fun parsesSearchResponse() {
        val body = """
            {"response":{"numFound":2,"docs":[
              {"identifier":"NS050","title":"Another Day","creator":["No-Source","Various"],"year":"2020","downloads":1138965},
              {"identifier":"DWK123","title":"Curses From Past Times","creator":"ProleteR","downloads":"996069"}
            ]}}
        """.trimIndent()
        val items = ArchiveParser.parseSearch(body)
        assertEquals(2, items.size)
        assertEquals("NS050", items[0].identifier)
        assertEquals("No-Source, Various", items[0].creator)
        assertEquals(1_138_965L, items[0].downloads)
        assertEquals(996_069L, items[1].downloads)
        assertEquals("ProleteR", items[1].creator)
    }

    @Test
    fun parsesTracksAndPrefersMp3OverOgg() {
        val metadata = """
            {
              "metadata": {
                "title": "Test Album",
                "creator": ["Alice", "Bob"],
                "licenseurl": "http://creativecommons.org/licenses/by/4.0/"
              },
              "files": [
                {"name":"folder/01 First Track.mp3","format":"VBR MP3","title":"First Track","artist":"Alice","length":"03:21"},
                {"name":"folder/01 First Track.ogg","format":"Ogg Vorbis","title":"First Track","length":"201.0"},
                {"name":"folder/02_Second_Track.mp3","format":"128Kbps MP3","length":"256.78"},
                {"name":"folder/02_Second_Track.flac","format":"Flac","length":"256.78"},
                {"name":"secret.mp3","format":"MP3","private":"true","title":"Hidden"},
                {"name":"cover.jpg","format":"JPEG","title":"cover"},
                {"name":"03 Third.mp3","format":"MP3","title":"Third","creator":"Carol"}
              ]
            }
        """.trimIndent()
        val item = ArchiveItem("test_item", "Test Album", "Fallback", null, null)

        val all = ArchiveParser.parseTracks(item, metadata, limit = 4)
        assertEquals(3, all.size)

        val first = all[0]
        assertEquals("test_item/folder/01 First Track.mp3", first.id)
        assertEquals("First Track", first.title)
        assertEquals("Alice", first.artist)
        assertEquals("Test Album", first.album)
        assertEquals("https://archive.org/download/test_item/folder/01%20First%20Track.mp3", first.streamUrl)
        assertEquals(201_000L, first.durationMs)
        assertEquals("http://creativecommons.org/licenses/by/4.0/", first.licenseUrl)
        assertEquals("https://archive.org/services/img/test_item", first.artworkUrl)

        val second = all[1]
        assertEquals("02 Second Track", second.title)
        assertEquals("Alice, Bob", second.artist)
        assertEquals(256_780L, second.durationMs)

        val third = all[2]
        assertEquals("Carol", third.artist)

        val limited = ArchiveParser.parseTracks(item, metadata, limit = 2)
        assertEquals(2, limited.size)
        assertTrue(limited.none { it.title == "Hidden" })
    }

    @Test
    fun handlesMalformedMetadataGracefully() {
        val item = ArchiveItem("broken", "Broken", null, null, null)
        assertTrue(ArchiveParser.parseTracks(item, "not json", 4).isEmpty())
        assertTrue(ArchiveParser.parseSearch("not json").isEmpty())
    }
}
