package com.libertymp3.player.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExternalParsersTest {

    @Test
    fun parsesZaycevTrackListInOrderAndSkipsDisabledTracks() {
        val json = """
            {"page":1,"pagesCount":1,"trackIds":[25138154,999,25120597],
             "tracksInfo":{
               "25138154":{"size":2.47,"track":"Baila sin prometer","bitrate":320,"duration":"01:04","artistName":"Celora Noche","playbackEnabled":true,"downloadEnabled":true,"imageWebp":"https://cdnimg.zaycev.net/a.webp","imageJpg":"https://cdnimg.zaycev.net/a.jpg"},
               "999":{"track":"Disabled","artistName":"Nobody","playbackEnabled":false},
               "25120597":{"size":10.26,"track":"Sin prometer regresar","bitrate":320,"duration":"04:28","artistName":"Marina Cielalba","playbackEnabled":true,"imageJpg":"https://cdnimg.zaycev.net/b.jpg"}
             }}
        """.trimIndent()
        val tracks = ExternalParsers.parseZaycevTrackList(json, limit = 10)
        assertEquals(2, tracks.size)
        assertEquals(25138154L, tracks[0].id)
        assertEquals("Baila sin prometer", tracks[0].title)
        assertEquals("Celora Noche", tracks[0].artist)
        assertEquals(64_000L, tracks[0].durationMs)
        assertEquals("https://cdnimg.zaycev.net/a.webp", tracks[0].artworkUrl)
        assertEquals("Sin prometer regresar", tracks[1].title)
        assertEquals("https://cdnimg.zaycev.net/b.jpg", tracks[1].artworkUrl)
        assertEquals(1, ExternalParsers.parseZaycevTrackList(json, limit = 1).size)
    }

    @Test
    fun parsesZaycevHashesPlayUrlAndBuildsTrack() {
        val hashes = ExternalParsers.parseZaycevPlayHashes(
            """{"tracks":[{"id":25138154,"streaming":"de3fd8698c77470a","download":"d439"},{"id":25120597,"streaming":"d236da6e8f77470a","download":"d736"}]}"""
        )
        assertEquals("de3fd8698c77470a", hashes[25138154L])
        assertEquals(2, hashes.size)

        val playUrl = ExternalParsers.parseZaycevPlayUrl(
            """{"url":"https://dl.zaycev.net/track_auth/25138154/token","duration":64}"""
        )
        assertEquals("https://dl.zaycev.net/track_auth/25138154/token", playUrl)
        assertEquals(null, ExternalParsers.parseZaycevPlayUrl("""{"error":"nope"}"""))

        val info = ExternalParsers.ZaycevTrackInfo(
            id = 25138154,
            title = "Baila sin prometer",
            artist = "Celora Noche",
            durationMs = 64_000L,
            artworkUrl = "https://cdnimg.zaycev.net/a.webp",
        )
        val track = ExternalParsers.buildZaycevTrack(info, "https://dl.zaycev.net/x.mp3", "hash123")
        assertEquals("zaycev_25138154", track.id)
        assertEquals("Zaycev.net", track.source)
        assertEquals("Zaycev.net", track.album)
        assertEquals("hash123", track.playToken)
        assertEquals(64_000L, track.durationMs)
    }

    @Test
    fun parsesHitmoTracksFromEscapedRscPayload() {
        val html = """4:["$","div",null,{"children":[["$",${'$'}L2b",null,{"list":[{\"id\":6747833,\"artist\":\"ProleteR\",\"title\":\"Faidherbe square\",\"version\":\"\",\"duration\":207,\"bitrate\":128,\"size\":3318594,\"play\":\"https://p1.hitmo.net/L3QvNDE1MjA3MS90cmFjay5tcDM=.mp3\",\"download\":\"https://d1.hitmo.net/abc.mp3\",\"artistSlug\":\"proleter\",\"availableArtistSlugs\":[],\"iCode\":\"not_exist\",\"related\":[],\"similar\":[],\"radio\":[],\"artists\":[],\"text\":\"\",\"seoVars\":null,\"foreign\":true,\"artistCollection\":{\"title\":\"ProleteR\",\"slug\":\"proleter\",\"entityId\":4431480,\"imageInfo\":{\"color\":\"#787878\",\"imageUrl\":\"https://s1.hitmo.net/artist/000/000/443/1480_large.jpg\"}},\"fileId\":14325621},{\"id\":6747833,\"artist\":\"ProleteR\",\"title\":\"Faidherbe square\",\"version\":\"\",\"duration\":207,\"play\":\"https://p1.hitmo.net/dup.mp3\",\"download\":\"https://d1.hitmo.net/dup.mp3\"},{\"id\":13975500,\"artist\":\"Ленинград\",\"title\":\"90/60/90\",\"version\":\"Remix\",\"duration\":135,\"bitrate\":null,\"size\":null,\"play\":\"https://p1.hitmo.net/L3QvMTE3Mjk4NTkvdHJhY2subXAz.mp3\",\"download\":\"https://d1.hitmo.net/def.mp3\"}]}]]}]"""
        val tracks = ExternalParsers.parseHitmoTracks(html, limit = 10)
        assertEquals(2, tracks.size)
        val first = tracks[0]
        assertEquals("hitmo_6747833", first.id)
        assertEquals("ProleteR", first.artist)
        assertEquals("Faidherbe square", first.title)
        assertEquals(207_000L, first.durationMs)
        assertEquals("https://p1.hitmo.net/L3QvNDE1MjA3MS90cmFjay5tcDM=.mp3", first.streamUrl)
        assertEquals("https://s1.hitmo.net/artist/000/000/443/1480_large.jpg", first.artworkUrl)
        assertEquals("Hitmo.net", first.source)
        assertEquals("https://music.hitmo.net/track/6747833", first.pageUrl)

        val second = tracks[1]
        assertEquals("hitmo_13975500", second.id)
        assertEquals("Ленинград", second.artist)
        assertEquals("90/60/90 (Remix)", second.title)
        assertEquals(135_000L, second.durationMs)

        assertEquals(1, ExternalParsers.parseHitmoTracks(html, limit = 1).size)
    }

    @Test
    fun parsesHitmosTracksFromEscapedRscPayload() {
        val html = """...\"list\":[{\"id\":17593761,\"title\":\"Ecstasy - Proleter Remix\",\"artist\":\"Wax Tailor, Proleter\",\"duration\":174,\"play\":\"https://pl1.hitmos.fm/L21wMy8xMDU1MTQ1My90cmFjay5tcDM=.mp3\",\"download\":\"https://dw1.hitmos.fm/abc.mp3\",\"image\":\"https://static.hitmos.fm/collection/000/067/753/327366_large.jpg\",\"artistId\":null,\"artists\":[]},{\"id\":10568625,\"title\":\"Inna\",\"artist\":\"ProleteR\",\"duration\":164,\"play\":\"https://pl2.hitmos.fm/L21wMy8zNTI2MzE3L3RyYWNrLm1wMw==.mp3\",\"download\":\"https://dw2.hitmos.fm/def.mp3\",\"image\":\"https://static.hitmos.fm/artist/000/052/625/52625_large.jpg\",\"artistId\":null,\"artists\":[]}]..."""
        val tracks = ExternalParsers.parseHitmosTracks(html, limit = 10)
        assertEquals(2, tracks.size)
        val first = tracks[0]
        assertEquals("hitmos_17593761", first.id)
        assertEquals("Ecstasy - Proleter Remix", first.title)
        assertEquals("Wax Tailor, Proleter", first.artist)
        assertEquals(174_000L, first.durationMs)
        assertEquals("https://pl1.hitmos.fm/L21wMy8xMDU1MTQ1My90cmFjay5tcDM=.mp3", first.streamUrl)
        assertEquals("https://static.hitmos.fm/collection/000/067/753/327366_large.jpg", first.artworkUrl)
        assertEquals("Hitmos.fm", first.source)
        assertEquals("Inna", tracks[1].title)
        assertEquals("https://pl2.hitmos.fm/L21wMy8zNTI2MzE3L3RyYWNrLm1wMw==.mp3", tracks[1].streamUrl)
        assertTrue(ExternalParsers.parseHitmosTracks("no tracks here", 5).isEmpty())
    }

    @Test
    fun malformedInputsReturnEmptyResults() {
        assertTrue(ExternalParsers.parseZaycevTrackList("not json").isEmpty())
        assertTrue(ExternalParsers.parseZaycevPlayHashes("{}").isEmpty())
        assertEquals(null, ExternalParsers.parseZaycevPlayUrl(""))
        assertTrue(ExternalParsers.parseHitmoTracks("", 5).isEmpty())
        assertNotNull(ExternalSource.fromDisplayName("Hitmo.net"))
        assertEquals(ExternalSource.HITMOS, ExternalSource.fromKey("hitmos"))
    }
}
