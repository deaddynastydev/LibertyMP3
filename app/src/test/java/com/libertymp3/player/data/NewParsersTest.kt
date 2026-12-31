package com.libertymp3.player.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NewParsersTest {

    @Test
    fun parsesZaycevMusicsetsAndPagination() {
        val json = """
            {"info":{
               "VstrechaemNovyjGod":{"id":25039,"title":"Встречаем Новый год!","url":"VstrechaemNovyjGod","description":"<p>Собрали для вас сборник хитов.</p>","square200Webp":"https://cdnimg.zaycev.net/pack/1.webp"},
               "Other":{"id":2,"title":"Other &amp; More","url":"Other","description":"Desc","square200":"https://cdnimg.zaycev.net/pack/2.jpg"}
             },
             "onPage":{"page":1,"totalCount":42,"pagesCount":3,"list":["VstrechaemNovyjGod","Other"]}}
        """.trimIndent()
        val page = ExternalParsers.parseZaycevMusicsets(json, limit = 20)
        assertEquals(3, page.pagesCount)
        assertEquals(2, page.items.size)
        assertEquals("VstrechaemNovyjGod", page.items[0].url)
        assertEquals("Встречаем Новый год!", page.items[0].title)
        assertEquals("https://cdnimg.zaycev.net/pack/1.webp", page.items[0].artworkUrl)
        assertEquals("Собрали для вас сборник хитов.", page.items[0].description)
        assertEquals("Other & More", page.items[1].title)
        assertEquals("https://cdnimg.zaycev.net/pack/2.jpg", page.items[1].artworkUrl)
        assertTrue(ExternalParsers.parseZaycevMusicsets("nope").items.isEmpty())
    }

    @Test
    fun parsesZaycevArtistIdsAndInfo() {
        val listJson = """
            {"page":1,"pagesCount":67,"trackIds":[117410,101636858,100515828],
             "tracksInfo":{"117410":{},"101636858":{},"100515828":{}}}
        """.trimIndent()
        val ids = ExternalParsers.parseZaycevArtistIds(listJson)
        assertEquals(67, ids.pagesCount)
        assertEquals(listOf(117410L, 101636858L, 100515828L), ids.ids)

        val infoJson = """
            {"info":{"117410":{"name":"Дискотека Авария","imageJpg":"https://cdnimg.zaycev.net/j.jpg","imageWebp":"https://cdnimg.zaycev.net/w.webp","trackCount":52}},"about":{}}
        """.trimIndent()
        val artist = ExternalParsers.parseZaycevArtistInfo(infoJson, 117410)
        assertNotNull(artist)
        assertEquals("Дискотека Авария", artist!!.name)
        assertEquals("https://cdnimg.zaycev.net/w.webp", artist.artworkUrl)
        assertNull(ExternalParsers.parseZaycevArtistInfo("{}", 1))
    }

    @Test
    fun parsesHitmoCardsAndNewCollectionRef() {
        val html = """
            <ul class="grid">
              <li><div class="group flex flex-col"><div class="relative w-full"><a title="Жанр Лучшие рингтоны" href="/genres/4327767"><img draggable="false" src="https://s1.hitmo.net/genre.jpg"></a></div><a class="w-full" href="/genres/4327767"><span class="line-clamp-2" aria-hidden="true">Лучшие рингтоны</span><span class="mt-1 line-clamp-1" aria-hidden="true"></span></a></div></li>
              <li><div class="group flex flex-col"><div class="relative w-full"><a title="Сборник Топ-100" href="/collections/any/4333057"><img draggable="false" src="https://s1.hitmo.net/coll.jpg"></a></div><a class="w-full" href="/collections/any/4333057"><span class="line-clamp-2" aria-hidden="true">Топ-100 лучших песен</span><span class="mt-1 line-clamp-1" aria-hidden="true">2027</span></a></div></li>
              <li><div class="group flex flex-col"><div class="relative w-full"><a title="Альбом Stoney" href="/album/4448104"><img draggable="false" src="https://s1.hitmo.net/alb.jpg"></a></div><a class="w-full" href="/album/4448104"><span class="line-clamp-2" aria-hidden="true">Stoney (Deluxe)</span><span class="mt-1 line-clamp-1" aria-hidden="true">Post Malone</span></a></div></li>
              <li><div class="group flex flex-col"><div class="relative w-full"><a title="Артист Macan" href="/artists/4444525"><img draggable="false" src="https://s1.hitmo.net/art.jpg"></a></div><a class="w-full" href="/artists/4444525"><span class="line-clamp-2 text-center" aria-hidden="true">Macan</span><span class="mt-1 line-clamp-1" aria-hidden="true"></span></a></div></li>
              <li><div class="group flex flex-col"><div class="relative w-full"><a title="Dup" href="/genres/4327767"><img src="https://s1.hitmo.net/genre.jpg"></a></div></li>
            </ul>
        """.trimIndent()
        val cards = ExternalParsers.parseHitmoCards(html)
        assertEquals(4, cards.size)
        assertEquals(ExternalCardKind.GENRE, cards[0].kind)
        assertEquals("Лучшие рингтоны", cards[0].title)
        assertEquals("/genres/4327767", cards[0].targetRef)
        assertEquals("https://s1.hitmo.net/genre.jpg", cards[0].imageUrl)
        assertEquals(ExternalCardKind.COLLECTION, cards[1].kind)
        assertEquals("Топ-100 лучших песен", cards[1].title)
        assertEquals("2027", cards[1].subtitle)
        assertEquals("/collections/any/4333057", cards[1].targetRef)
        assertEquals(ExternalCardKind.ALBUM, cards[2].kind)
        assertEquals("Post Malone", cards[2].subtitle)
        assertEquals(ExternalCardKind.ARTIST, cards[3].kind)
        assertEquals("Macan", cards[3].title)

        val home = """...\"href\":\"/collections/new/4332347\"..."""
        assertEquals("/collections/new/4332347", ExternalParsers.findHitmoNewCollectionRef(home))
        assertNull(ExternalParsers.findHitmoNewCollectionRef("<html></html>"))
    }

    @Test
    fun parsesHitmosCardsAndMaxPage() {
        val html = """
            <ul class="list list--md">
              <li><a title="DFM Дискотека 90-х" class="card" href="/collection/7274899"><img draggable="false" src="https://static.hitmos.fm/collection/1.jpg"><span class="card__title">DFM Дискотека 90-х</span><span class="card__subtitle">слушать</span></a></li>
              <li><a title="Album" class="card" href="/album/7220825"><img src="https://static.hitmos.fm/album/2.jpg"><span class="card__title">Album &amp; More</span><span class="card__subtitle">Artist</span></a></li>
              <li><a class="card" href="/artist/7135806"><span class="card__title">Artist</span><span class="card__subtitle"></span></a></li>
              <li><a class="card" href="/genre/7137460"><span class="card__title">Genre</span></a></li>
            </ul>
            <nav><a href="/collections?page=2">2</a><a href="?page=173">173</a></nav>
        """.trimIndent()
        val cards = ExternalParsers.parseHitmosCards(html)
        assertEquals(4, cards.size)
        assertEquals(ExternalCardKind.COLLECTION, cards[0].kind)
        assertEquals("/collection/7274899", cards[0].targetRef)
        assertEquals("DFM Дискотека 90-х", cards[0].title)
        assertEquals("https://static.hitmos.fm/collection/1.jpg", cards[0].imageUrl)
        assertEquals(ExternalCardKind.ALBUM, cards[1].kind)
        assertEquals("Album & More", cards[1].title)
        assertEquals(ExternalCardKind.ARTIST, cards[2].kind)
        assertEquals(ExternalCardKind.GENRE, cards[3].kind)

        assertEquals(173, ExternalParsers.parseMaxPage(html))
        assertEquals(1411, ExternalParsers.parseMaxPage("""<a href="/page/1411">last</a><a href="/page/2">2</a>"""))
        assertEquals(16, ExternalParsers.parseMaxPage("""<a href="/?route=search&amp;search=jazz&amp;page=16">16</a>"""))
        assertEquals(1, ExternalParsers.parseMaxPage("<html>no pagination</html>"))
    }

    @Test
    fun parsesRadioVibeStationsGenresAndCountries() {
        val html = """
            <table>
              <tr>
                <td data-label="Logo"><a href="/station/3436" class="home-logo-station"><img class="station-logo" src="/assets/images/original/3436.webp?v=1" alt="Absolute Chillout"></a></td>
                <td data-label="Name"><a href="/station/3436" class="station-link">Absolute Chillout</a></td>
                <td data-label="Country"><img class="country-flag" src="/assets/images/flags/gb.webp"><a href="/countries/united-kingdom" class="country-link">United Kingdom</a></td>
                <td data-label="Genres"><div class="genre-list"><a href="/genres/chillout" class="genre-link">chillout</a><a href="/genres/electronic" class="genre-link">electronic</a></div></td>
                <td data-label="Bitrate"><span class="badge badge-info">128 kbps</span></td>
                <td><button class="play-button champion-play-button"
                        data-station-id="3436"
                        data-station-url="https://ais-sa5.cdnstream1.com/b05055_128mp3"
                        data-station-url-fallback="https://ais-sa5.cdnstream1.com/b05055_128mp3"
                        data-station-name="Absolute Chillout"></button></td>
              </tr>
              <tr>
                <td data-label="Logo"></td>
                <td data-label="Name"><a href="/station/999" class="station-link">Deep House Radio</a></td>
                <td data-label="Country"><a href="/countries/germany" class="country-link">Germany</a></td>
                <td data-label="Genres"><div class="genre-list"><a href="/genres/house" class="genre-link">house</a></div></td>
                <td><button class="play-button"
                        data-station-id="999"
                        data-station-url="https://stream.example.com/hls.m3u8"
                        data-station-url-fallback="https://backup.example.com/live"
                        data-station-name="Deep House Radio"></button></td>
              </tr>
              <tr><td>no play button here</td></tr>
            </table>
        """.trimIndent()
        val stations = RadioParsers.parseStations(html)
        assertEquals(2, stations.size)
        val first = stations[0]
        assertEquals("radio_3436", first.id)
        assertEquals("Absolute Chillout", first.title)
        assertEquals("https://ais-sa5.cdnstream1.com/b05055_128mp3", first.streamUrl)
        assertEquals("https://radio-vibe.com/station/3436", first.pageUrl)
        assertEquals("https://radio-vibe.com/assets/images/original/3436.webp?v=1", first.artworkUrl)
        assertTrue(first.artist.contains("United Kingdom"))
        assertTrue(first.artist.contains("chillout"))
        assertTrue(first.artist.contains("128 kbps"))
        assertEquals("radio_999", stations[1].id)
        assertEquals("https://stream.example.com/hls.m3u8", stations[1].streamUrl)
        assertTrue(stations[1].artist.contains("Germany"))
        assertTrue(stations[1].artist.contains("house"))

        val genresHtml = """
            <a href="/genres/hip-hop" class="genre-grid-item" data-name="hip-hop">
                <span class="genre-grid-name">Hip-Hop</span>
                <span class="badge badge-info" title="Станций">4184</span>
            </a>
            <a href="/genres/jazz" class="genre-grid-item" data-name="jazz">
                <span class="genre-grid-name">Jazz</span>
                <span class="badge badge-info" title="Станций">950</span>
            </a>
        """.trimIndent()
        val genres = RadioParsers.parseGenres(genresHtml)
        assertEquals(2, genres.size)
        assertEquals("Hip-Hop", genres[0].title)
        assertEquals("4184", genres[0].subtitle)
        assertEquals("genre:hip-hop", genres[0].targetRef)
        assertEquals(ExternalCardKind.GENRE, genres[0].kind)

        val countriesHtml = """
            <a href="/countries/united-states" class="country-grid-item">
                <img class="country-flag" src="/assets/images/flags/us.webp" alt="United States flag">
                <span class="country-grid-name">United States</span>
                <span class="badge badge-info">8300</span>
            </a>
        """.trimIndent()
        val countries = RadioParsers.parseCountries(countriesHtml)
        assertEquals(1, countries.size)
        assertEquals("United States", countries[0].title)
        assertEquals("8300", countries[0].subtitle)
        assertEquals("country:united-states", countries[0].targetRef)
        assertEquals("https://radio-vibe.com/assets/images/flags/us.webp", countries[0].imageUrl)
        assertEquals(ExternalCardKind.COUNTRY, countries[0].kind)

        val maxPage = ExternalParsers.parseMaxPage("""<a href="/page/2">2</a><a href="/page/1411">last</a>""")
        assertEquals(1411, maxPage)
    }

    @Test
    fun customSiteParserExtractsFeedAndHtmlAudio() {
        assertEquals("https://example.com", CustomSiteParser.normalizeSourceUrl("example.com"))
        assertEquals("http://example.com/a", CustomSiteParser.normalizeSourceUrl(" http://example.com/a "))
        assertNull(CustomSiteParser.normalizeSourceUrl("   "))
        assertNull(CustomSiteParser.normalizeSourceUrl("ftp://example.com"))
        assertEquals("example.com", CustomSiteParser.hostOf("https://www.example.com/page"))
        assertTrue(CustomSiteParser.isAudioUrl("https://cdn.example.com/song.mp3?x=1"))
        assertTrue(CustomSiteParser.isAudioUrl("https://cdn.example.com/song.M4A"))
        assertTrue(CustomSiteParser.isAudioUrl("https://h.getradio.me/spdeep/hls.m3u8"))
        assertFalse(CustomSiteParser.isAudioUrl("https://example.com/page"))

        val rss = """
            <?xml version="1.0"?>
            <rss><channel><title>Indie Podcast</title>
              <item>
                <title>Episode One</title>
                <itunes:author>Jane Doe</itunes:author>
                <itunes:duration>01:02:03</itunes:duration>
                <link>https://pod.example.com/ep1</link>
                <enclosure url="https://cdn.example.com/ep1.mp3" type="audio/mpeg" length="123"/>
              </item>
              <item>
                <title><![CDATA[Episode Two]]></title>
                <link>https://pod.example.com/ep2</link>
                <enclosure url="/audio/ep2.mp3" type="audio/mpeg"/>
              </item>
            </channel></rss>
        """.trimIndent()
        val feedTracks = CustomSiteParser.extractTracks(rss, "https://pod.example.com/feed.xml", "My Podcast")
        assertEquals(2, feedTracks.size)
        assertEquals("Episode One", feedTracks[0].title)
        assertEquals("Jane Doe", feedTracks[0].artist)
        assertEquals("https://cdn.example.com/ep1.mp3", feedTracks[0].streamUrl)
        assertEquals("https://pod.example.com/ep1", feedTracks[0].pageUrl)
        assertEquals("Indie Podcast", feedTracks[0].album)
        assertEquals(3_723_000L, feedTracks[0].durationMs)
        assertEquals("Episode Two", feedTracks[1].title)
        assertEquals("https://pod.example.com/audio/ep2.mp3", feedTracks[1].streamUrl)
        assertEquals("pod.example.com", feedTracks[1].artist)
        assertEquals("My Podcast", feedTracks[1].source)

        val html = """
            <html><head><title>Music Page</title></head><body>
              <a href="/tracks/one.mp3">First Song</a>
              <a href="https://cdn.other.com/two.ogg">Second Song</a>
              <audio src="/media/three.mp3"></audio>
              <div data-url="https://cdn.other.com/four.m4a"></div>
              <script>var x = "https:\/\/cdn.other.com\/five.mp3";</script>
              <a href="/about">About</a>
            </body></html>
        """.trimIndent()
        val htmlTracks = CustomSiteParser.extractTracks(html, "https://music.example.com/list/", "My Site")
        assertEquals(5, htmlTracks.size)
        assertEquals("First Song", htmlTracks[0].title)
        assertEquals("https://music.example.com/tracks/one.mp3", htmlTracks[0].streamUrl)
        assertEquals("Second Song", htmlTracks[1].title)
        assertEquals("https://cdn.other.com/two.ogg", htmlTracks[1].streamUrl)
        assertEquals("three", htmlTracks[2].title)
        assertEquals("https://music.example.com/media/three.mp3", htmlTracks[2].streamUrl)
        assertTrue(htmlTracks.any { it.streamUrl == "https://cdn.other.com/four.m4a" })
        assertTrue(htmlTracks.any { it.streamUrl == "https://cdn.other.com/five.mp3" })
        assertTrue(htmlTracks.all { it.source == "My Site" })

        val noAudio = CustomSiteParser.extractTracks("<html><body><h1>Hello</h1><a href='/x'>x</a></body></html>", "https://example.com", "S")
        assertTrue(noAudio.isEmpty())

        val direct = CustomSiteParser.singleAudioTrack("https://cdn.example.com/My-Song_2026.mp3", "Site")
        assertEquals("My Song 2026", direct.title)
        assertEquals("cdn.example.com", direct.artist)
        assertEquals("Site", direct.source)
    }
}
