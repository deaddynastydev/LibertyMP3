package com.libertymp3.player.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WaveSearchParsersTest {

    @Test
    fun findsHitmoSearchActionIdInNextJsChunk() {
        val chunk = "let d=(0,b.createServerReference)(\"6055c91eb247f0d44c4bf2f5b2de50b07d4ce7a0c2\"," +
            "b.callServer,void 0,b.findSourceMapURL,\"getSearchTrackList\");a.s([\"f\",0,d],84786)"
        assertEquals(
            "6055c91eb247f0d44c4bf2f5b2de50b07d4ce7a0c2",
            ExternalParsers.findHitmoSearchActionId(chunk),
        )
        val otherAction = "let e=(0,d.createServerReference)(\"602b1ef0901641007274f55ec7830b6ba7ad8f8369\"," +
            "d.callServer,void 0,d.findSourceMapURL,\"getRecommendationsTrackList\")"
        assertNull(ExternalParsers.findHitmoSearchActionId(otherAction))
        assertNull(ExternalParsers.findHitmoSearchActionId(""))
    }

    @Test
    fun buildsHitmoSearchActionBodyWithJsonEscaping() {
        val body = ExternalParsers.buildHitmoSearchActionBody("rock \"n\" roll", page = 3, pageSize = 25)
        assertEquals(
            "[{\"params\":{\"query\":\"rock \\\"n\\\" roll\",\"limit\":25,\"page\":3}}," +
                "{\"next\":{\"tags\":[\"api\",\"search\"]}}]",
            body,
        )
        assertTrue(body.contains("\"page\":3"))
        assertTrue(body.contains("\"limit\":25"))
    }

    @Test
    fun parsesHitmoSearchActionResponseWithPagination() {
        val response = """
            0:{"a":"${'$'}@1","q":"?type=tracks","i":false,"b":"abc"}
            1:{"category":1,"items":[{"id":5925589,"artist":"Linkin Park","title":"Fallout","version":"","duration":83,"play":"https://p1.hitmo.net/a.mp3","fileId":5925589,"imageInfo":{"imageUrl":"https://s1.hitmo.net/a.jpg"}},{"id":4335548,"artist":"Linkin Park","title":"Halo","version":"Acoustic","duration":200,"play":"https://p1.hitmo.net/b.mp3","imageInfo":null}],"seoVars":null,"paginationInfo":{"page":2,"lastPage":12,"itemsPerPage":25,"totalItems":300,"itemsPerCurrentPage":25}}
        """.trimIndent()
        val parsed = ExternalParsers.parseHitmoSearchActionResponse(response, limit = 25)!!
        assertEquals(2, parsed.tracks.size)
        assertEquals(2, parsed.page)
        assertEquals(12, parsed.lastPage)
        assertEquals(300, parsed.totalItems)
        assertEquals("hitmo_5925589", parsed.tracks[0].id)
        assertEquals("Linkin Park", parsed.tracks[0].artist)
        assertEquals("Fallout", parsed.tracks[0].title)
        assertEquals("Hitmo.net", parsed.tracks[0].album)
        assertEquals("https://p1.hitmo.net/a.mp3", parsed.tracks[0].streamUrl)
        assertEquals("https://s1.hitmo.net/a.jpg", parsed.tracks[0].artworkUrl)
        assertEquals(83_000L, parsed.tracks[0].durationMs)
        assertEquals("Halo (Acoustic)", parsed.tracks[1].title)
        assertEquals("", parsed.tracks[1].artworkUrl)
        assertFalse(parsed.tracks[1].streamUrl.isBlank())
    }

    @Test
    fun hitmoSearchResponseHandlesLimitAndMalformedInput() {
        val response = "0:{}\n1:{\"category\":1,\"items\":[" +
            "{\"id\":1,\"artist\":\"A\",\"title\":\"One\",\"duration\":10,\"play\":\"https://p1.hitmo.net/1.mp3\"}," +
            "{\"id\":2,\"artist\":\"B\",\"title\":\"Two\",\"duration\":20,\"play\":\"https://p1.hitmo.net/2.mp3\"}," +
            "{\"id\":3,\"artist\":\"C\",\"title\":\"No play\",\"duration\":30}" +
            "],\"paginationInfo\":{\"page\":1,\"lastPage\":1,\"totalItems\":2}}"
        val limited = ExternalParsers.parseHitmoSearchActionResponse(response, limit = 1)!!
        assertEquals(1, limited.tracks.size)
        assertEquals("hitmo_1", limited.tracks[0].id)
        assertEquals(1, limited.lastPage)

        assertNull(ExternalParsers.parseHitmoSearchActionResponse("", 25))
        assertNull(ExternalParsers.parseHitmoSearchActionResponse("0:{}\n1:E{\"digest\":\"x\"}", 25))
        assertNull(ExternalParsers.parseHitmoSearchActionResponse("1:{\"category\":1}", 25))
    }

    @Test
    fun hitmoTitleDoesNotDuplicateVersionAlreadyPresentInTitle() {
        val response = "1:{\"items\":[" +
            "{\"id\":1,\"artist\":\"Linkin Park\",\"title\":\"War (Instrumental)\",\"version\":\"Instrumental\",\"duration\":125,\"play\":\"https://p1.hitmo.net/1.mp3\"}," +
            "{\"id\":2,\"artist\":\"Linkin Park\",\"title\":\"Halo\",\"version\":\"Acoustic\",\"duration\":90,\"play\":\"https://p1.hitmo.net/2.mp3\"}" +
            "],\"paginationInfo\":{\"page\":1,\"lastPage\":1,\"totalItems\":2}}"
        val tracks = ExternalParsers.parseHitmoSearchActionResponse(response, limit = 10)!!
        assertEquals("War (Instrumental)", tracks.tracks[0].title)
        assertEquals("Halo (Acoustic)", tracks.tracks[1].title)
    }

    @Test
    fun hitmosTracksParseBothImageUrlAndNullImage() {
        val html = "\\\"list\\\":[" +
            "{\\\"id\\\":8006722,\\\"title\\\":\\\"First\\\",\\\"artist\\\":\\\"Artist A\\\",\\\"duration\\\":180," +
            "\\\"play\\\":\\\"https://pl2.hitmos.fm/a.mp3\\\",\\\"download\\\":\\\"https://dw2.hitmos.fm/a.mp3\\\",\\\"image\\\":null}," +
            "{\\\"id\\\":7658809,\\\"title\\\":\\\"Second\\\",\\\"artist\\\":\\\"Artist B\\\",\\\"duration\\\":200," +
            "\\\"play\\\":\\\"https://pl2.hitmos.fm/b.mp3\\\",\\\"download\\\":\\\"https://dw2.hitmos.fm/b.mp3\\\",\\\"image\\\":\\\"https://static.hitmos.fm/b.jpg\\\"}" +
            "]"
        val tracks = ExternalParsers.parseHitmosTracks(html, limit = 20)
        assertEquals(2, tracks.size)
        assertEquals("hitmos_8006722", tracks[0].id)
        assertEquals("", tracks[0].artworkUrl)
        assertEquals("https://pl2.hitmos.fm/a.mp3", tracks[0].streamUrl)
        assertEquals("https://static.hitmos.fm/b.jpg", tracks[1].artworkUrl)
        assertEquals("Hitmos.fm", tracks[1].album)
        assertEquals(180_000L, tracks[0].durationMs)
    }
}
