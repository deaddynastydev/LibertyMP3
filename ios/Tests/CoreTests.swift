import XCTest
@testable import LibertyMP3Core

final class CoreTests: XCTestCase {

    // MARK: - Helpers

    private func archiveTrack(_ id: String, _ title: String, _ artist: String, _ category: String) -> Track {
        Track(
            id: id,
            title: title,
            artist: artist,
            album: "\(title) Album",
            identifier: "item_\(id)",
            fileName: "\(id).mp3",
            streamUrl: "https://archive.org/download/item_\(id)/\(id).mp3",
            pageUrl: "https://archive.org/details/item_\(id)",
            artworkUrl: "",
            durationMs: 180_000,
            source: "Internet Archive",
            categoryId: category
        )
    }

    private func externalTrack(_ id: String, _ title: String, _ artist: String, _ source: String = "Hitmo.net") -> Track {
        Track(
            id: id,
            title: title,
            artist: artist,
            album: source,
            identifier: id,
            fileName: "\(id).mp3",
            streamUrl: "https://example.test/\(id).mp3",
            pageUrl: "https://example.test/track/\(id)",
            artworkUrl: "",
            durationMs: 200_000,
            source: source,
            categoryId: nil
        )
    }

    private func diversePool() -> [Track] {
        [
            archiveTrack("j1", "Blue Morning", "Miles Quartet", "jazz"),
            archiveTrack("j2", "Night Swing", "Duke Trio", "jazz"),
            archiveTrack("e1", "Neon Skyline", "Aydio", "electronic"),
            archiveTrack("e2", "Pulse Wave", "Klangwerk", "electronic"),
            archiveTrack("r1", "Highway Dust", "The Ramblers", "rock"),
            archiveTrack("r2", "Electric Youth", "Static Hearts", "rock"),
            archiveTrack("c1", "Moonlight Sonata", "Anna Weiss", "classical"),
            archiveTrack("c2", "Aria in Sea", "Chamber Five", "classical"),
            archiveTrack("a1", "Weightless", "Cloud Form", "ambient"),
            archiveTrack("a2", "Slow Fog", "North Drift", "ambient"),
            archiveTrack("b1", "Crossroad Blues", "Sam Rivers", "blues"),
            archiveTrack("f1", "River Song", "Elena Folk", "folk")
        ]
    }

    // MARK: - ArchiveParser

    func testArchiveSearchAndTracksParsing() {
        let searchJson = """
        {"response":{"docs":[
          {"identifier":"netlabel-demo","title":"Demo Album","creator":["Artist A","Artist B"],"year":"2024","downloads":120},
          {"identifier":"second","title":"Second","creator":"Solo","year":2020,"downloads":"42"}
        ]}}
        """
        let items = ArchiveParser.parseSearch(searchJson)
        XCTAssertEqual(items.count, 2)
        XCTAssertEqual(items[0].identifier, "netlabel-demo")
        XCTAssertEqual(items[0].creator, "Artist A, Artist B")
        XCTAssertEqual(items[0].downloads, 120)
        XCTAssertEqual(items[1].year, "2020")

        let metadataJson = """
        {"metadata":{"title":"Demo Album","creator":"Artist A","licenseurl":"https://creativecommons.org/licenses/by/4.0/"},
         "files":[
          {"name":"01_track.ogg","format":"Ogg Vorbis","length":"03:20"},
          {"name":"01_track.mp3","format":"VBR MP3","length":"3:20","title":"Opening Track"},
          {"name":"01_track.flac","format":"Flac"},
          {"name":"secret.mp3","format":"VBR MP3","private":"true"},
          {"name":"__ia_thumb.jpg","format":"JPEG"}
         ]}
        """
        let tracks = ArchiveParser.parseTracks(item: items[0], metadataJson: metadataJson, limit: 4)
        XCTAssertEqual(tracks.count, 1)
        XCTAssertEqual(tracks[0].id, "netlabel-demo/01_track.mp3")
        XCTAssertEqual(tracks[0].title, "Opening Track")
        XCTAssertEqual(tracks[0].artist, "Artist A")
        XCTAssertEqual(tracks[0].album, "Demo Album")
        XCTAssertEqual(tracks[0].durationMs, 200_000)
        XCTAssertEqual(tracks[0].streamUrl, "https://archive.org/download/netlabel-demo/01_track.mp3")
        XCTAssertEqual(tracks[0].licenseUrl, "https://creativecommons.org/licenses/by/4.0/")
        XCTAssertEqual(ArchiveParser.parseDurationMs("1:02:03"), 3_723_000)
        XCTAssertNil(ArchiveParser.parseDurationMs("oops"))
    }

    func testFeedCatalogHas24Categories() {
        XCTAssertEqual(FeedCatalog.categories.count, 24)
        XCTAssertEqual(FeedCatalog.defaultCategory.id, "featured")
        XCTAssertEqual(FeedCatalog.recommendationCategoryIds.count, 15)
        XCTAssertEqual(FeedCatalog.category(byId: "jazz")?.labelKey, "category_jazz")
    }

    // MARK: - RecommendationEngine

    func testColdStartReturnsDiverseMixAcrossGenres() {
        let profile = RecommendationEngine.buildProfile(favorites: [], downloads: [], history: [])
        let result = RecommendationEngine.recommend(pool: diversePool(), profile: profile, limit: 9)
        XCTAssertFalse(result.personalized)
        XCTAssertEqual(result.tracks.count, 9)
        XCTAssertTrue(result.topArtists.isEmpty)
        let categories = Set(result.tracks.prefix(6).compactMap { $0.categoryId })
        XCTAssertGreaterThanOrEqual(categories.count, 4)
        XCTAssertEqual(result.tracks.count, Set(result.tracks.map { $0.id }).count)
    }

    func testFavoriteArtistAndAlbumAreBoostedAndKnownTrackIsExcluded() {
        let liked = archiveTrack("fav1", "April Showers", "ProleteR", "jazz")
        let sameArtist = Track(
            id: "p2", title: "Downtown Irony", artist: "ProleteR", album: "Curses From Past Times",
            identifier: "item_p2", fileName: "p2.mp3", streamUrl: "https://archive.org/p2.mp3",
            pageUrl: "https://archive.org/details/p2", artworkUrl: "", durationMs: 180_000,
            categoryId: "jazz"
        )
        let pool = [
            liked, sameArtist,
            archiveTrack("j1", "Blue Morning", "Miles Quartet", "jazz"),
            archiveTrack("e1", "Neon Skyline", "Aydio", "electronic"),
            archiveTrack("r1", "Highway Dust", "The Ramblers", "rock"),
            archiveTrack("c1", "Moonlight Sonata", "Anna Weiss", "classical")
        ]
        let profile = RecommendationEngine.buildProfile(favorites: [liked], downloads: [], history: [])
        let result = RecommendationEngine.recommend(pool: pool, profile: profile, limit: 10)
        XCTAssertTrue(result.personalized)
        XCTAssertFalse(result.tracks.contains { $0.id == "fav1" })
        XCTAssertEqual(result.tracks.first?.id, "p2")
        XCTAssertTrue(result.topArtists.contains("ProleteR"))
        XCTAssertTrue(result.topGenres.contains("jazz"))
    }

    func testDownloadsOutweighFavorites() {
        let favorite = archiveTrack("rock_fav", "Highway Dust", "The Ramblers", "rock")
        let download = archiveTrack("elec_dl", "Neon Skyline", "Aydio", "electronic")
        let rockCandidate = archiveTrack("rock_new", "Dusty Road", "Other Rockers", "rock")
        let electronicCandidate = archiveTrack("elec_new", "Pulse Wave", "Klangwerk", "electronic")
        let unrelated = archiveTrack("classic_new", "Moonlight Sonata", "Anna Weiss", "classical")
        let profile = RecommendationEngine.buildProfile(favorites: [favorite], downloads: [download], history: [])
        let result = RecommendationEngine.recommend(pool: [rockCandidate, electronicCandidate, unrelated], profile: profile, limit: 5)
        guard let electronicIndex = result.tracks.firstIndex(where: { $0.id == "elec_new" }),
              let rockIndex = result.tracks.firstIndex(where: { $0.id == "rock_new" }) else {
            return XCTFail("both candidates should be present")
        }
        XCTAssertLessThan(electronicIndex, rockIndex)
        XCTAssertEqual(result.topGenres.first, "electronic")
    }

    func testDiversityPenaltyPreventsSingleArtistFlood() {
        let liked = archiveTrack("fav", "First", "Prolific", "jazz")
        var pool = [liked]
        pool += (1...8).map { archiveTrack("flood\($0)", "Song \($0)", "Prolific", "jazz") }
        pool += [
            archiveTrack("o1", "Neon", "Aydio", "electronic"),
            archiveTrack("o2", "Fog", "North Drift", "ambient"),
            archiveTrack("o3", "Dust", "The Ramblers", "rock"),
            archiveTrack("o4", "River", "Elena Folk", "folk"),
            archiveTrack("o5", "Blues", "Sam Rivers", "blues"),
            archiveTrack("o6", "Aria", "Chamber Five", "classical")
        ]
        let profile = RecommendationEngine.buildProfile(favorites: [liked], downloads: [], history: [])
        let result = RecommendationEngine.recommend(pool: pool, profile: profile, limit: 8)
        XCTAssertEqual(result.tracks.count, 8)
        XCTAssertLessThanOrEqual(result.tracks.filter { $0.artist == "Prolific" }.count, 3)
        XCTAssertTrue(result.tracks.contains { $0.artist != "Prolific" })
        XCTAssertEqual(result.topArtists.first, "Prolific")
    }

    func testListeningHistoryIsUsedAsImplicitSignal() {
        let played = archiveTrack("h1", "River Song", "Elena Folk", "folk")
        let nextFolk = archiveTrack("h2", "Mountain Wind", "Elena Folk", "folk")
        let pool = [
            nextFolk,
            archiveTrack("r1", "Highway Dust", "The Ramblers", "rock"),
            archiveTrack("e1", "Neon Skyline", "Aydio", "electronic")
        ]
        let profile = RecommendationEngine.buildProfile(favorites: [], downloads: [], history: [played])
        let result = RecommendationEngine.recommend(pool: pool, profile: profile, limit: 3)
        XCTAssertTrue(result.personalized)
        XCTAssertEqual(result.tracks.first?.id, "h2")
        XCTAssertEqual(result.topArtists.first, "Elena Folk")
        XCTAssertEqual(result.topGenres.first, "folk")
    }

    func testKnownTracksAreExcludedAndLimitRespected() {
        let favorite = archiveTrack("fav", "First", "Prolific", "jazz")
        let downloaded = archiveTrack("dl", "Second", "Aydio", "electronic")
        let pool = [favorite, downloaded] + diversePool()
        let profile = RecommendationEngine.buildProfile(favorites: [favorite], downloads: [downloaded], history: [])
        let result = RecommendationEngine.recommend(pool: pool, profile: profile, limit: 5)
        XCTAssertEqual(result.tracks.count, 5)
        XCTAssertFalse(result.tracks.contains { $0.id == "fav" || $0.id == "dl" })
        XCTAssertTrue(result.tracks.allSatisfy { track in pool.contains { $0.id == track.id } })
    }

    // MARK: - Sound Wave third-party recommendations

    private func externalPool() -> [Track] {
        [
            externalTrack("h1", "Fallout", "Linkin Park", "Hitmo.net"),
            externalTrack("h2", "Halo", "Linkin Park", "Hitmo.net"),
            externalTrack("h3", "Numb", "Linkin Park", "Hitmo.net"),
            externalTrack("h4", "In the End", "Linkin Park", "Hitmo.net"),
            externalTrack("z1", "Снег", "Рок Группа", "Zaycev.net"),
            externalTrack("z2", "Ветер", "Другая Группа", "Zaycev.net"),
            externalTrack("m1", "Night Drive", "Synth Rider", "Hitmos.fm"),
            externalTrack("m2", "Slow Motion", "Dream Wave", "Hitmos.fm")
        ]
    }

    func testColdStartWaveMixesThirdPartyTracksFromEverySource() {
        let profile = RecommendationEngine.buildProfile(favorites: [], downloads: [], history: [])
        let result = RecommendationEngine.recommend(
            pool: diversePool() + externalPool(),
            profile: profile,
            limit: 12,
            externalRatio: 0.35
        )
        XCTAssertFalse(result.personalized)
        XCTAssertEqual(result.tracks.count, 12)
        XCTAssertEqual(result.tracks.count, Set(result.tracks.map { $0.id }).count)
        let external = result.tracks.filter(RecommendationEngine.isThirdPartyTrack)
        XCTAssertGreaterThanOrEqual(external.count, 4)
        XCTAssertTrue(result.tracks.contains { !RecommendationEngine.isThirdPartyTrack($0) })
        XCTAssertGreaterThanOrEqual(Set(external.map { $0.source }).count, 2)
    }

    func testExternalSourcePlaceholderAlbumDoesNotBlockOtherTracks() {
        let sameSource = (1...6).map { externalTrack("h\($0)", "Song \($0)", "Artist \($0)", "Hitmo.net") }
        let profile = RecommendationEngine.buildProfile(favorites: [], downloads: [], history: [])
        let result = RecommendationEngine.recommend(
            pool: diversePool() + sameSource,
            profile: profile,
            limit: 9,
            externalRatio: 0.35
        )
        XCTAssertGreaterThanOrEqual(result.tracks.filter(RecommendationEngine.isThirdPartyTrack).count, 3)
        XCTAssertEqual(result.tracks.count, Set(result.tracks.map { $0.id }).count)
    }

    func testPersonalizedWaveKeepsPersonalPicksAndAddsThirdPartyShare() {
        let liked = archiveTrack("fav", "April Showers", "ProleteR", "jazz")
        let sameArtist = Track(
            id: "p2", title: "Downtown Irony", artist: "ProleteR", album: "Curses From Past Times",
            identifier: "item_p2", fileName: "p2.mp3", streamUrl: "https://archive.org/p2.mp3",
            pageUrl: "https://archive.org/details/p2", artworkUrl: "", durationMs: 180_000,
            categoryId: "jazz"
        )
        let pool = [liked, sameArtist] + diversePool() + externalPool()
        let profile = RecommendationEngine.buildProfile(favorites: [liked], downloads: [], history: [])
        let result = RecommendationEngine.recommend(pool: pool, profile: profile, limit: 10, externalRatio: 0.35)
        XCTAssertTrue(result.personalized)
        XCTAssertEqual(result.tracks.count, 10)
        XCTAssertEqual(result.tracks.count, Set(result.tracks.map { $0.id }).count)
        XCTAssertEqual(result.tracks.first?.id, "p2")
        XCTAssertFalse(result.tracks.contains { $0.id == "fav" })
        XCTAssertGreaterThanOrEqual(result.tracks.filter(RecommendationEngine.isThirdPartyTrack).count, 3)
        XCTAssertEqual(result.topArtists.first, "ProleteR")
    }

    func testThirdPartyAlbumPlaceholderDoesNotPolluteAlbumAffinity() {
        let likedExternal = externalTrack("hfav", "Some Track", "Some Artist", "Zaycev.net")
        let unrelated = externalTrack("h2", "Other Track", "Other Artist", "Zaycev.net")
        let profile = RecommendationEngine.buildProfile(favorites: [likedExternal], downloads: [], history: [])
        XCTAssertTrue(profile.albums.isEmpty)
        let result = RecommendationEngine.recommend(
            pool: [likedExternal, unrelated] + diversePool(),
            profile: profile,
            limit: 5,
            externalRatio: 0.35
        )
        XCTAssertFalse(result.tracks.contains { $0.id == "hfav" })
    }

    // MARK: - Third-party parsers

    func testHitmoSearchActionResponseAndTitleDedupe() {
        let response = """
        0:{"a":"$@1","q":"?type=tracks","i":false,"b":"abc"}
        1:{"category":1,"items":[
          {"id":5925589,"artist":"Linkin Park","title":"Fallout","version":"","duration":83,"play":"https://p1.hitmo.net/a.mp3","fileId":5925589,"imageInfo":{"imageUrl":"https://s1.hitmo.net/a.jpg"}},
          {"id":4335548,"artist":"Linkin Park","title":"War (Instrumental)","version":"Instrumental","duration":125,"play":"https://p1.hitmo.net/b.mp3","imageInfo":null},
          {"id":4335549,"artist":"Linkin Park","title":"Halo","version":"Acoustic","duration":90,"play":"https://p1.hitmo.net/c.mp3"}
        ],"paginationInfo":{"page":2,"lastPage":12,"itemsPerPage":25,"totalItems":300,"itemsPerCurrentPage":25}}
        """
        let page = ThirdPartyParsers.parseHitmoSearchActionResponse(text: response, limit: 25)
        XCTAssertNotNil(page)
        XCTAssertEqual(page?.tracks.count, 3)
        XCTAssertEqual(page?.page, 2)
        XCTAssertEqual(page?.lastPage, 12)
        XCTAssertEqual(page?.totalItems, 300)
        XCTAssertEqual(page?.tracks[0].id, "hitmo_5925589")
        XCTAssertEqual(page?.tracks[0].title, "Fallout")
        XCTAssertEqual(page?.tracks[0].source, "Hitmo.net")
        XCTAssertEqual(page?.tracks[1].title, "War (Instrumental)")
        XCTAssertEqual(page?.tracks[2].title, "Halo (Acoustic)")

        let limited = ThirdPartyParsers.parseHitmoSearchActionResponse(text: response, limit: 1)
        XCTAssertEqual(limited?.tracks.count, 1)
        XCTAssertNil(ThirdPartyParsers.parseHitmoSearchActionResponse(text: "0:{}\n1:E{\"digest\":\"x\"}"))
        XCTAssertNil(ThirdPartyParsers.parseHitmoSearchActionResponse(text: ""))
    }

    func testHitmoSearchActionBodyEscapesQuery() {
        let body = ThirdPartyParsers.buildHitmoSearchActionBody(query: "rock \"n\" roll", page: 3, pageSize: 25)
        XCTAssertTrue(body.contains("\"page\":3"))
        XCTAssertTrue(body.contains("\"limit\":25"))
        XCTAssertTrue(body.contains("\\\"n\\\""))
        let data = body.data(using: .utf8)!
        XCTAssertNotNil(try? JSONSerialization.jsonObject(with: data))
    }

    func testHitmoHtmlParsing() {
        let html = #"""
        4:["$","div",null,{"children":[["$",$L2b,null,{"list":[{\"id\":6747833,\"artist\":\"ProleteR\",\"title\":\"Faidherbe square\",\"version\":\"\",\"duration\":207,\"play\":\"https://p1.hitmo.net/a.mp3\",\"imageInfo\":{\"imageUrl\":\"https://s1.hitmo.net/a.jpg\"}},{\"id\":13975500,\"artist\":\"Ленинград\",\"title\":\"90/60/90\",\"version\":\"Remix\",\"duration\":135,\"play\":\"https://p1.hitmo.net/b.mp3\"}]}]]}]
        """#
        let tracks = ThirdPartyParsers.parseHitmoTracks(html: html, limit: 10)
        XCTAssertEqual(tracks.count, 2)
        XCTAssertEqual(tracks[0].id, "hitmo_6747833")
        XCTAssertEqual(tracks[0].artworkUrl, "https://s1.hitmo.net/a.jpg")
        XCTAssertEqual(tracks[0].durationMs, 207_000)
        XCTAssertEqual(tracks[1].title, "90/60/90 (Remix)")
    }

    func testHitmosTracksParseImageAndNullImage() {
        let html = #"""
        \"list\":[{\"id\":8006722,\"title\":\"First\",\"artist\":\"Artist A\",\"duration\":180,\"play\":\"https://pl2.hitmos.fm/a.mp3\",\"download\":\"https://dw2.hitmos.fm/a.mp3\",\"image\":null},{\"id\":7658809,\"title\":\"Second\",\"artist\":\"Artist B\",\"duration\":200,\"play\":\"https://pl2.hitmos.fm/b.mp3\",\"download\":\"https://dw2.hitmos.fm/b.mp3\",\"image\":\"https://static.hitmos.fm/b.jpg\"}]
        """#
        let tracks = ThirdPartyParsers.parseHitmosTracks(html: html, limit: 20)
        XCTAssertEqual(tracks.count, 2)
        XCTAssertEqual(tracks[0].id, "hitmos_8006722")
        XCTAssertEqual(tracks[0].artworkUrl, "")
        XCTAssertEqual(tracks[0].streamUrl, "https://pl2.hitmos.fm/a.mp3")
        XCTAssertEqual(tracks[1].artworkUrl, "https://static.hitmos.fm/b.jpg")
        XCTAssertEqual(tracks[1].album, "Hitmos.fm")
        XCTAssertEqual(tracks[0].durationMs, 180_000)
    }

    func testZaycevParsing() {
        let json = """
        {"page":1,"pagesCount":120,"trackIds":[25138154,25138155],
         "tracksInfo":{"25138154":{"track":"Song A","artistName":"Artist A","duration":"03:20","imageWebp":"https://cdnimg.zaycev.net/a.webp","playbackEnabled":true},
                        "25138155":{"track":"Hidden","artistName":"Artist B","duration":"2:00","playbackEnabled":false}}}
        """
        let infos = ThirdPartyParsers.parseZaycevTrackList(json: json, limit: 25)
        XCTAssertEqual(infos.count, 1)
        XCTAssertEqual(infos[0].id, 25138154)
        XCTAssertEqual(infos[0].title, "Song A")
        XCTAssertEqual(infos[0].durationMs, 200_000)
        XCTAssertEqual(infos[0].artworkUrl, "https://cdnimg.zaycev.net/a.webp")
        XCTAssertEqual(ThirdPartyParsers.parseZaycevPagesCount(json: json), 120)
        let hashes = ThirdPartyParsers.parseZaycevPlayHashes(json: "{\"tracks\":[{\"id\":25138154,\"streaming\":\"hash123\"}]}")
        XCTAssertEqual(hashes[25138154], "hash123")
        XCTAssertEqual(ThirdPartyParsers.parseZaycevPlayUrl(json: "{\"url\":\"https://dl.zaycev.net/x.mp3\"}"), "https://dl.zaycev.net/x.mp3")
        let track = ThirdPartyParsers.buildZaycevTrack(info: infos[0], streamUrl: "https://dl.zaycev.net/x.mp3", playToken: "hash123")
        XCTAssertEqual(track.id, "zaycev_25138154")
        XCTAssertEqual(track.source, "Zaycev.net")
        XCTAssertEqual(track.album, "Zaycev.net")
    }

    func testRadioParsers() {
        let html = """
        <table><tr>
          <td><button data-station-id="42" data-station-url="https://stream.example/42" data-station-name="Chill FM"></button>
          <a class="station-link">Chill FM</a>
          <a class="country-link">Germany</a><a class="genre-link">ambient</a><a class="genre-link">chillout</a>
          <span class="badge badge-info">128 kbps</span><img class="station-logo" src="/logos/42.png"></td>
        </tr></table>
        """
        let stations = ThirdPartyParsers.parseRadioStations(html: html, limit: 10)
        XCTAssertEqual(stations.count, 1)
        XCTAssertEqual(stations[0].id, "radio_42")
        XCTAssertEqual(stations[0].title, "Chill FM")
        XCTAssertEqual(stations[0].streamUrl, "https://stream.example/42")
        XCTAssertEqual(stations[0].artworkUrl, "https://radio-vibe.com/logos/42.png")
        XCTAssertTrue(stations[0].artist.contains("Germany"))
        XCTAssertTrue(stations[0].artist.contains("ambient, chillout"))
        XCTAssertTrue(stations[0].artist.contains("128 kbps"))

        let genreHtml = #"<a href="/genres/ambient" class="genre-grid-item"><span class="genre-grid-name">Ambient</span><span class="badge badge-info">120</span></a>"#
        let genres = ThirdPartyParsers.parseRadioGenres(html: genreHtml)
        XCTAssertEqual(genres.count, 1)
        XCTAssertEqual(genres[0].title, "Ambient")
        XCTAssertEqual(genres[0].targetRef, "genre:ambient")

        let countryHtml = #"<a href="/countries/germany" class="country-grid-item"><img src="/flags/de.svg"><span class="country-grid-name">Germany</span><span class="badge badge-info">50</span></a>"#
        let countries = ThirdPartyParsers.parseRadioCountries(html: countryHtml)
        XCTAssertEqual(countries.count, 1)
        XCTAssertEqual(countries[0].title, "Germany")
        XCTAssertEqual(countries[0].imageUrl, "https://radio-vibe.com/flags/de.svg")
    }
}
