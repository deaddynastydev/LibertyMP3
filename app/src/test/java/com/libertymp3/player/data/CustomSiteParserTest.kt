package com.libertymp3.player.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CustomSiteParserTest {

    @Test
    fun parsesHtmlContainerTracksPaginationAndSearch() {
        val html = """
            <html><head><title>Free Music Site</title>
            <link rel="alternate" type="application/rss+xml" title="Podcast RSS feed" href="/feed/podcast/">
            </head><body>
            <nav>
              <a href="/genres">Genres</a>
              <a href="/top">Top charts</a>
              <a href="/new">New releases</a>
              <a href="/artists">All artists</a>
              <a href="/rating">Rating</a>
              <a href="/collections">Collections</a>
              <a href="/music">All music</a>
            </nav>
            <div class="musicCont">
              <div id="music_1" class="mName">
                <div class="audioCont">
                  <a href="artist-one-track-one.html"><div class="thumbnail"><img src="/thumbs/one.jpg" alt="Track One"></div></a>
                  <div class="tArtistName"><a href="artist-one-track-one.html"><div class="mTitle" title="Track One">Track One</div></a>
                  <div class="mAuthor" title="Artist One"><a href="artist.artist-one.html">Artist One</a></div></div>
                  <div class="audioWrapper">
                    <div class="addLinksShort"><a href="corporate.html">corporate</a><br/><a href="mood.motivational.html">motivational</a></div>
                    <button class="playButton" data-audio="player2_1"></button>
                    <audio class="waveform-audio" id="player2_1" src="/music/artist-one/mp3/artist-one-track-one.mp3" type="audio/mp3"></audio>
                    <div class="durationCont">03:19</div>
                  </div>
                </div>
              </div>
              <div id="music_2" class="mName">
                <div class="audioCont">
                  <a href="artist-two-track-two.html"><div class="thumbnail"><img src="/thumbs/two.jpg" alt="Track Two"></div></a>
                  <div class="tArtistName"><a href="artist-two-track-two.html"><div class="mTitle" title="Track Two">Track Two</div></a>
                  <div class="mAuthor" title="Artist Two"><a href="artist.artist-two.html">Artist Two</a></div></div>
                  <div class="audioWrapper">
                    <div class="addLinksShort"><a href="cinematic.html">cinematic</a></div>
                    <audio class="waveform-audio" src="/music/artist-two/mp3/artist-two-track-two.mp3" type="audio/mp3"></audio>
                    <div class="durationCont">02:05</div>
                  </div>
                </div>
              </div>
            </div>
            <ul class="pagination"><li><a href="./page-2.html">2</a></li><li><a href="./page-3.html">3</a></li></ul>
            <form action="search.php" method="get"><input name="keyword" type="text"><input type="submit" value="Search"></form>
            </body></html>
        """.trimIndent()
        val page = CustomSiteParser.parseHtmlDocument(html, "https://music.example.com/", "Example Site")
        assertEquals(2, page.tracks.size)
        val first = page.tracks[0]
        assertEquals("Track One", first.track.title)
        assertEquals("Artist One", first.artistName)
        assertEquals("https://music.example.com/music/artist-one/mp3/artist-one-track-one.mp3", first.track.streamUrl)
        assertEquals(199_000L, first.track.durationMs)
        assertEquals("https://music.example.com/thumbs/one.jpg", first.track.artworkUrl)
        assertEquals("https://music.example.com/artist-one-track-one.html", first.track.pageUrl)
        assertEquals(listOf("corporate", "motivational"), first.genres.take(2))
        assertEquals("Example Site", first.track.source)
        val second = page.tracks[1]
        assertEquals("Track Two", second.track.title)
        assertEquals("Artist Two", second.artistName)
        assertEquals(125_000L, second.track.durationMs)
        assertEquals(listOf("cinematic"), second.genres)

        assertEquals("https://music.example.com/page-2.html", page.nextUrl)
        assertEquals("https://music.example.com/search.php?keyword={query}", page.search?.urlTemplate)
        assertEquals(listOf("https://music.example.com/feed/podcast/"), page.feedLinks)
        assertTrue(page.links.any { it.kind == SiteSectionKind.GENRE && it.url.endsWith("/genres") })
        assertTrue(page.links.any { it.kind == SiteSectionKind.CHART && it.url.endsWith("/top") })
        assertTrue(page.links.any { it.kind == SiteSectionKind.NEW && it.url.endsWith("/new") })
        assertTrue(page.links.any { it.kind == SiteSectionKind.ARTIST && it.url.endsWith("/artists") })
        assertTrue(page.links.any { it.kind == SiteSectionKind.RATED && it.url.endsWith("/rating") })
    }

    @Test
    fun parsesFeedWithItunesMetadataAndNextLink() {
        val xml = """
            <?xml version="1.0" encoding="UTF-8"?>
            <rss version="2.0" xmlns:itunes="http://www.itunes.com/dtds/podcast-1.0.dtd" xmlns:atom="http://www.w3.org/2005/Atom">
            <channel>
              <title>Ambient Mixes</title>
              <itunes:author>Jane Curator</itunes:author>
              <itunes:image href="https://cdn.example.com/cover.jpg"/>
              <itunes:category text="Music"/>
              <atom:link href="https://pod.example.com/feed/podcast/page/2" rel="next" type="application/rss+xml"/>
              <item>
                <title>Winter Mix</title>
                <link>https://pod.example.com/episodes/winter-mix/</link>
                <pubDate>Sun, 20 Dec 2026 11:19:53 +0000</pubDate>
                <dc:creator><![CDATA[Jane Curator]]></dc:creator>
                <itunes:duration>1:59:57</itunes:duration>
                <itunes:image href="https://cdn.example.com/ep1.jpg"/>
                <enclosure url="https://pod.example.com/download/winter-mix.mp3" length="1000" type="audio/mpeg"/>
              </item>
              <item>
                <title>Summer Mix</title>
                <link>https://pod.example.com/episodes/summer-mix/</link>
                <pubDate>Sun, 21 Jun 2026 10:00:00 +0000</pubDate>
                <itunes:duration>3600</itunes:duration>
                <enclosure url="https://pod.example.com/download/summer-mix.mp3" length="1000" type="audio/mpeg"/>
              </item>
            </channel></rss>
        """.trimIndent()
        val page = CustomSiteParser.parseFeedDocument(xml, "https://pod.example.com/feed/podcast/", "Pod Site")
        assertTrue(page.isFeed)
        assertEquals("Ambient Mixes", page.albumTitle)
        assertEquals("Jane Curator", page.artistName)
        assertEquals("https://cdn.example.com/cover.jpg", page.imageUrl)
        assertEquals(listOf("Music"), page.genres)
        assertEquals("https://pod.example.com/feed/podcast/page/2", page.nextUrl)
        assertEquals(2, page.tracks.size)
        val first = page.tracks[0]
        assertEquals("Winter Mix", first.track.title)
        assertEquals("Jane Curator", first.artistName)
        assertEquals("Ambient Mixes", first.albumName)
        assertEquals("https://pod.example.com/download/winter-mix.mp3", first.track.streamUrl)
        assertEquals(7_197_000L, first.track.durationMs)
        assertEquals("https://cdn.example.com/ep1.jpg", first.track.artworkUrl)
        assertEquals(listOf("Music"), first.genres)
        assertNotNull(first.dateMs)
        assertEquals("https://pod.example.com/episodes/winter-mix/", first.track.pageUrl)
        val second = page.tracks[1]
        assertEquals("Summer Mix", second.track.title)
        assertEquals(3_600_000L, second.track.durationMs)
        // Second item has no creator: channel author is used.
        assertEquals("Jane Curator", second.artistName)
        assertEquals("https://cdn.example.com/cover.jpg", second.track.artworkUrl)
    }

    @Test
    fun parsesBandcampStyleJsonLdAndDataTralbum() {
        val tralbumJson = """
            {"for the curious":"x","current":{"title":"Minecraft - Volume Alpha","release_date":"04 Mar 2011 00:00:00 GMT","artist":null,"type":"album"},
             "artist":"C418","trackinfo":[
               {"id":1660675500,"track_id":1660675500,"file":{"mp3-128":"https://t4.bcbits.com/stream/e606/mp3-128/1660675500?p=0&ts=1&t=2"},"artist":null,"title":"Key","duration":65.0,"track_num":1,"title_link":"/track/key","play_count":12},
               {"id":3581762746,"track_id":3581762746,"file":{"mp3-128":"https://t4.bcbits.com/stream/c573/mp3-128/3581762746?p=0&ts=1&t=3"},"artist":null,"title":"Door","duration":111.0,"track_num":2,"title_link":"/track/door","play_count":7}
             ]}
        """.trimIndent().replace("\"", "&quot;")
        val ld = """
            {"@context":"https://schema.org","@type":"MusicAlbum","name":"Minecraft - Volume Alpha","byArtist":{"@type":"MusicGroup","name":"C418"},
             "image":"https://f4.bcbits.com/img/a3390257927_10.jpg","keywords":["Electronic","ambient","soundtrack"],"datePublished":"04 Mar 2011 00:00:00 GMT","numTracks":2,
             "@id":"https://c418.bandcamp.com/album/minecraft-volume-alpha",
             "track":{"@type":"ItemList","numberOfItems":2,"itemListElement":[
               {"@type":"ListItem","position":1,"item":{"@type":"MusicRecording","@id":"https://c418.bandcamp.com/track/key","name":"Key","duration":"P00H01M05S"}},
               {"@type":"ListItem","position":2,"item":{"@type":"MusicRecording","@id":"https://c418.bandcamp.com/track/door","name":"Door","duration":"P00H01M51S"}}
             ]}}
        """.trimIndent()
        val html = """
            <html><head><title>Minecraft - Volume Alpha | C418</title>
            <meta property="og:image" content="https://f4.bcbits.com/img/a3390257927_10.jpg">
            <script type="application/ld+json">$ld</script>
            </head><body>
            <div id="album" data-tralbum="$tralbumJson" data-embed="{&quot;artist&quot;:&quot;C418&quot;,&quot;album_title&quot;:&quot;Minecraft - Volume Alpha&quot;}"></div>
            </body></html>
        """.trimIndent()
        val page = CustomSiteParser.parseHtmlDocument(html, "https://c418.bandcamp.com/album/minecraft-volume-alpha", "Bandcamp")
        assertEquals(2, page.tracks.size)
        val key = page.tracks[0]
        assertEquals("Key", key.track.title)
        assertEquals("C418", key.artistName)
        assertEquals("Minecraft - Volume Alpha", key.albumName)
        assertEquals("https://t4.bcbits.com/stream/e606/mp3-128/1660675500?p=0&ts=1&t=2", key.track.streamUrl)
        assertEquals(65_000L, key.track.durationMs)
        assertEquals("https://c418.bandcamp.com/track/key", key.track.pageUrl)
        assertTrue(key.genres.contains("Electronic"))
        assertTrue(key.genres.contains("ambient"))
        assertEquals("https://f4.bcbits.com/img/a3390257927_10.jpg", key.track.artworkUrl)
        assertNotNull(key.dateMs)
        val door = page.tracks[1]
        assertEquals("Door", door.track.title)
        assertEquals("C418", door.artistName)
        assertEquals(111_000L, door.track.durationMs)
        assertTrue(12.0 == key.score)

        assertTrue(page.cards.any { it.kind == ExternalCardKind.ALBUM && it.title == "Minecraft - Volume Alpha" && it.count == 2 })
        assertEquals("Minecraft - Volume Alpha", page.albumTitle)
        assertEquals("C418", page.artistName)
    }

    @Test
    fun parsesRscEscapedJsonPayload() {
        val html = """4:["$","div",null,{"children":[["$",${'$'}L2b,null,{"list":[{\"id\":6747833,\"artist\":\"ProleteR\",\"title\":\"Faidherbe square\",\"version\":\"\",\"duration\":207,\"bitrate\":128,\"play\":\"https://p1.hitmo.net/L3QvNDE1MjA3MS90cmFjay5tcDM=.mp3\",\"download\":\"https://d1.hitmo.net/abc.mp3\",\"playCount\":55,\"imageUrl\":\"https://s1.hitmo.net/artist/4431480_large.jpg\"}]}]]}]"""
        val page = CustomSiteParser.parseHtmlDocument(html, "https://music.example.net/", "RSC Site")
        assertEquals(1, page.tracks.size)
        val t = page.tracks[0]
        assertEquals("Faidherbe square", t.track.title)
        assertEquals("ProleteR", t.artistName)
        assertEquals(207_000L, t.track.durationMs)
        assertEquals("https://p1.hitmo.net/L3QvNDE1MjA3MS90cmFjay5tcDM=.mp3", t.track.streamUrl)
        assertEquals("https://s1.hitmo.net/artist/4431480_large.jpg", t.track.artworkUrl)
        assertEquals(55.0, t.score, 0.001)
    }

    @Test
    fun parsesJsonApiPayloadAndClassifiesUrls() {
        val json = """
            [{"id":1,"title":"Song A","artist":"Artist A","audio":"https://cdn.example.com/a.mp3","genre":"rock","duration":180,"date":"2026-01-02T10:00:00Z"},
             {"id":2,"title":"Song B","artist":{"name":"Artist B"},"file":{"url":"https://cdn.example.com/b.m4a"},"tags":["jazz","chill"],"duration":"02:30"}]
        """.trimIndent()
        val root = com.google.gson.JsonParser.parseString(json)
        val page = CustomSiteParser.parseJsonDocument(root, "https://api.example.com/list", "API Site")
        assertEquals(2, page.tracks.size)
        assertEquals("Song A", page.tracks[0].track.title)
        assertEquals("Artist A", page.tracks[0].artistName)
        assertEquals("rock", page.tracks[0].genres.first())
        assertEquals(180_000L, page.tracks[0].track.durationMs)
        assertNotNull(page.tracks[0].dateMs)
        assertEquals("Song B", page.tracks[1].track.title)
        assertEquals("Artist B", page.tracks[1].artistName)
        assertEquals("https://cdn.example.com/b.m4a", page.tracks[1].track.streamUrl)
        assertEquals(150_000L, page.tracks[1].track.durationMs)
        assertEquals(listOf("jazz", "chill"), page.tracks[1].genres)

        assertEquals(SiteSectionKind.GENRE, CustomSiteParser.classifyUrl("https://site.example/genres/4327767", ""))
        assertEquals(SiteSectionKind.GENRE, CustomSiteParser.classifyUrl("https://site.example/categories-moods", "Categories & Moods"))
        assertEquals(SiteSectionKind.COLLECTION, CustomSiteParser.classifyUrl("https://site.example/collections/new/4332347", ""))
        assertEquals(SiteSectionKind.ARTIST, CustomSiteParser.classifyUrl("https://site.example/artists/4444525", ""))
        assertEquals(SiteSectionKind.ALBUM, CustomSiteParser.classifyUrl("https://site.example/album/4448104", ""))
        assertEquals(SiteSectionKind.CHART, CustomSiteParser.classifyUrl("https://site.example/top", ""))
        assertEquals(SiteSectionKind.RATED, CustomSiteParser.classifyUrl("https://site.example/top-rated", ""))
        assertEquals(SiteSectionKind.NEW, CustomSiteParser.classifyUrl("https://site.example/new", ""))
        assertEquals(SiteSectionKind.CATALOG, CustomSiteParser.classifyUrl("https://site.example/music", "music"))
        assertEquals(SiteSectionKind.OTHER, CustomSiteParser.classifyUrl("https://site.example/privacy-policy", "Privacy"))
        assertEquals(SiteSectionKind.OTHER, CustomSiteParser.classifyUrl("https://site.example/song.mp3", "Play"))
    }

    @Test
    fun detectsDifferentPaginationStylesAndDurations() {
        val html1 = """<html><body><a href="/list?page=2">2</a><a href="/list?page=3">3</a></body></html>"""
        val p1 = CustomSiteParser.parseHtmlDocument(html1, "https://site.example/list", "S")
        assertEquals("https://site.example/list?page=2", p1.nextUrl)

        val html2 = """<html><body><a href="/songs/page/2/">2</a><a href="/songs/page/5/">5</a></body></html>"""
        val p2 = CustomSiteParser.parseHtmlDocument(html2, "https://site.example/songs/", "S")
        assertEquals("https://site.example/songs/page/2/", p2.nextUrl)

        val html3 = """<html><body><a href="?paged=2">Older posts</a></body></html>"""
        val p3 = CustomSiteParser.parseHtmlDocument(html3, "https://site.example/", "S")
        assertEquals("https://site.example/?paged=2", p3.nextUrl)

        val html4 = """<html><head><link rel="next" href="/feed?page=2"></head><body></body></html>"""
        val p4 = CustomSiteParser.parseHtmlDocument(html4, "https://site.example/feed", "S")
        assertEquals("https://site.example/feed?page=2", p4.nextUrl)

        val html5 = """<html><body><a href="/list?page=3">3</a></body></html>"""
        val p5 = CustomSiteParser.parseHtmlDocument(html5, "https://site.example/list?page=2", "S")
        assertEquals("https://site.example/list?page=3", p5.nextUrl)

        assertEquals(3_723_000L, CustomSiteParser.parseFlexibleDurationMs("1:02:03"))
        assertEquals(65_000L, CustomSiteParser.parseFlexibleDurationMs("P00H01M05S"))
        assertEquals(65_000L, CustomSiteParser.parseFlexibleDurationMs("PT1M5S"))
        assertEquals(207_000L, CustomSiteParser.parseFlexibleDurationMs("207"))
        assertEquals(125_000L, CustomSiteParser.parseFlexibleDurationMs("125000"))
        assertNull(CustomSiteParser.parseFlexibleDurationMs(""))
        assertNotNull(CustomSiteParser.parseDateMs("Sun, 20 Dec 2026 11:19:53 +0000"))
        assertNotNull(CustomSiteParser.parseDateMs("2026-12-20T11:19:53"))
        assertNotNull(CustomSiteParser.parseDateMs("04 Mar 2011 00:00:00 GMT"))
        assertNull(CustomSiteParser.parseDateMs("not a date"))
        assertFalse(CustomSiteParser.isLikelyAudioUrl("https://cdn.example.com/cover.jpg"))
        assertTrue(CustomSiteParser.isLikelyAudioUrl("https://t4.bcbits.com/stream/abc/mp3-128/1?p=0"))
    }
}
