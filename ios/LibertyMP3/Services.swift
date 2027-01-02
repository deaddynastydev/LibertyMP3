import Foundation

enum ServiceError: LocalizedError {
    case badURL
    case http(Int)

    var errorDescription: String? {
        switch self {
        case .badURL: return "Invalid URL"
        case .http(let code): return "HTTP \(code)"
        }
    }
}

enum HTTPClient {
    static let desktopUA =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"

    static let session: URLSession = {
        let config = URLSessionConfiguration.default
        config.timeoutIntervalForRequest = 25
        config.timeoutIntervalForResource = 60
        config.httpAdditionalHeaders = ["User-Agent": desktopUA]
        config.requestCachePolicy = .reloadIgnoringLocalCacheData
        return URLSession(configuration: config)
    }()

    static func data(for request: URLRequest) async throws -> (Data, HTTPURLResponse) {
        let (data, response) = try await session.data(for: request)
        guard let http = response as? HTTPURLResponse else { throw ServiceError.http(0) }
        guard (200..<300).contains(http.statusCode) else { throw ServiceError.http(http.statusCode) }
        return (data, http)
    }

    static func get(_ url: URL, headers: [String: String] = [:]) async throws -> Data {
        var request = URLRequest(url: url)
        request.httpMethod = "GET"
        for (key, value) in headers { request.setValue(value, forHTTPHeaderField: key) }
        return try await data(for: request).0
    }

    static func string(_ url: URL, headers: [String: String] = [:]) async throws -> String {
        let data = try await get(url, headers: headers)
        return String(decoding: data, as: UTF8.self)
    }
}

enum SearchHelpers {
    static func uniqueById(_ tracks: [Track]) -> [Track] {
        var seen = Set<String>()
        return tracks.filter { seen.insert($0.id).inserted }
    }
}

// MARK: - Internet Archive

struct ArchiveService {
    func searchItems(query: String, sort: String, rows: Int, page: Int) async throws -> [ArchiveItem] {
        var components = URLComponents(string: "https://archive.org/advancedsearch.php")!
        var items: [URLQueryItem] = [URLQueryItem(name: "q", value: query)]
        for field in ["identifier", "title", "creator", "year", "downloads"] {
            items.append(URLQueryItem(name: "fl[]", value: field))
        }
        items.append(URLQueryItem(name: "sort[]", value: sort))
        items.append(URLQueryItem(name: "rows", value: String(rows)))
        items.append(URLQueryItem(name: "page", value: String(page)))
        items.append(URLQueryItem(name: "output", value: "json"))
        components.queryItems = items
        guard let url = components.url else { throw ServiceError.badURL }
        let data = try await HTTPClient.get(url, headers: ["Accept": "application/json"])
        return ArchiveParser.parseSearch(String(decoding: data, as: UTF8.self))
    }

    func fetchMetadata(identifier: String) async throws -> String {
        let url = URL(string: "https://archive.org/metadata/\(ArchiveParser.encodeSegment(identifier))")!
        let data = try await HTTPClient.get(url, headers: ["Accept": "application/json"])
        return String(decoding: data, as: UTF8.self)
    }
}

final class ArchiveRepository {
    private let api: ArchiveService
    private let tracksPerItem: Int
    private let lock = NSLock()
    private var metadataCache: [String: [Track]] = [:]
    private var poolCache: [Track]?

    init(api: ArchiveService = ArchiveService(), tracksPerItem: Int = 4) {
        self.api = api
        self.tracksPerItem = tracksPerItem
    }

    func loadFeed(category: FeedCategory, page: Int, pageSize: Int = 10) async throws -> [Track] {
        try await load(query: category.query, sort: category.sort, page: page, pageSize: pageSize, categoryId: category.id)
    }

    func search(_ query: String, page: Int = 1, pageSize: Int = 10) async throws -> [Track] {
        var sanitized = query.trimmingCharacters(in: .whitespacesAndNewlines)
            .replacingOccurrences(of: "\"", with: " ")
        sanitized = sanitized.components(separatedBy: .whitespacesAndNewlines).filter { !$0.isEmpty }.joined(separator: " ")
        if sanitized.isEmpty { return [] }
        let archiveQuery = "mediatype:audio AND (\(sanitized)) AND " +
            "collection:(netlabels OR 78rpm OR audio_music OR opensource_audio) AND " +
            "NOT identifier:ird059 AND NOT identifier:333OfCourseThePersonalityIsGone"
        return try await load(query: archiveQuery, sort: "downloads desc", page: page, pageSize: pageSize, categoryId: nil)
    }

    /// Diverse pool for Sound Wave: 15 categories × 3 items × up to 4 tracks.
    func loadRecommendationPool(force: Bool = false) async -> [Track] {
        lock.lock()
        if !force, let cached = poolCache, !cached.isEmpty {
            lock.unlock()
            return cached
        }
        lock.unlock()

        let categories = FeedCatalog.recommendationCategoryIds.compactMap { FeedCatalog.category(byId: $0) }
        let loaded: [Track] = await withTaskGroup(of: [Track].self) { group in
            for category in categories {
                group.addTask {
                    do {
                        return try await self.loadFeed(category: category, page: 1, pageSize: 3)
                    } catch {
                        return []
                    }
                }
            }
            var all: [Track] = []
            for await part in group { all.append(contentsOf: part) }
            return SearchHelpers.uniqueById(all)
        }
        if !loaded.isEmpty {
            lock.lock()
            poolCache = loaded
            lock.unlock()
        }
        return loaded
    }

    private func load(query: String, sort: String, page: Int, pageSize: Int, categoryId: String?) async throws -> [Track] {
        let items = try await api.searchItems(query: query, sort: sort, rows: pageSize, page: page)
        if items.isEmpty { return [] }
        let selfRef = self
        let grouped: [[Track]] = await withTaskGroup(of: [Track].self) { group in
            for item in items {
                group.addTask {
                    (try? await selfRef.tracksFor(item)) ?? []
                }
            }
            var all: [[Track]] = []
            for await part in group { all.append(part) }
            return all
        }
        let flattened = grouped.flatMap { $0 }
        let withCategory = flattened.map { track in
            categoryId == nil ? track : track.withCategory(categoryId)
        }
        return SearchHelpers.uniqueById(withCategory)
    }

    private func tracksFor(_ item: ArchiveItem) async throws -> [Track] {
        lock.lock()
        if let cached = metadataCache[item.identifier] {
            lock.unlock()
            return cached
        }
        lock.unlock()
        let json = try await api.fetchMetadata(identifier: item.identifier)
        let tracks = ArchiveParser.parseTracks(item: item, metadataJson: json, limit: tracksPerItem)
        if !tracks.isEmpty {
            lock.lock()
            metadataCache[item.identifier] = tracks
            lock.unlock()
        }
        return tracks
    }
}

// MARK: - Built-in third-party sources

enum ExternalSourceKind: String, CaseIterable, Identifiable {
    case zaycev
    case hitmo
    case hitmos

    var id: String { rawValue }
    var displayName: String {
        switch self {
        case .zaycev: return "Zaycev.net"
        case .hitmo: return "Hitmo.net"
        case .hitmos: return "Hitmos.fm"
        }
    }
    var subtitleKey: String {
        switch self {
        case .zaycev: return "source_zaycev_desc"
        case .hitmo: return "source_hitmo_desc"
        case .hitmos: return "source_hitmos_desc"
        }
    }
}

struct ExternalPageResult {
    let tracks: [Track]
    let hasMore: Bool
}

@MainActor
final class ExternalService {
    private var hitmoTopCache: [Track]?

    func top(source: ExternalSourceKind, page: Int, pageSize: Int = 25) async throws -> ExternalPageResult {
        switch source {
        case .zaycev:
            return try await zaycevPage(
                path: "pages/index/top",
                query: [URLQueryItem(name: "page", value: String(page)), URLQueryItem(name: "limit", value: String(pageSize))],
                page: page,
                pageSize: pageSize
            )
        case .hitmo:
            return try await hitmoTop(page: page, pageSize: pageSize)
        case .hitmos:
            return try await hitmosNew(page: page)
        }
    }

    func newReleases(source: ExternalSourceKind, page: Int, pageSize: Int = 25) async throws -> ExternalPageResult {
        switch source {
        case .zaycev:
            return try await zaycevPage(
                path: "pages/new",
                query: [
                    URLQueryItem(name: "page", value: String(page)),
                    URLQueryItem(name: "limit", value: String(pageSize)),
                    URLQueryItem(name: "limitRecommended", value: "0")
                ],
                page: page,
                pageSize: pageSize
            )
        case .hitmo:
            return try await hitmoTop(page: page, pageSize: pageSize)
        case .hitmos:
            return try await hitmosNew(page: page)
        }
    }

    func search(source: ExternalSourceKind, query: String, page: Int, pageSize: Int = 25) async throws -> ExternalPageResult {
        let trimmed = query.trimmingCharacters(in: .whitespacesAndNewlines)
        if trimmed.isEmpty { return try await top(source: source, page: page, pageSize: pageSize) }
        switch source {
        case .zaycev:
            return try await zaycevPage(
                path: "pages/search/tracks",
                query: [
                    URLQueryItem(name: "q", value: trimmed),
                    URLQueryItem(name: "page", value: String(page)),
                    URLQueryItem(name: "limit", value: String(pageSize))
                ],
                page: page,
                pageSize: pageSize
            )
        case .hitmo:
            return try await hitmoSearch(query: trimmed, page: page, pageSize: pageSize)
        case .hitmos:
            var components = URLComponents(string: "https://rus.hitmos.fm/search")!
            components.queryItems = [URLQueryItem(name: "q", value: trimmed), URLQueryItem(name: "page", value: "1")]
            let html = try await HTTPClient.string(components.url!, headers: ["Accept": "text/html"])
            let tracks = ThirdPartyParsers.parseHitmosTracks(html: html, limit: 100)
            // Hitmos search backend caps every query at 50 results (totalItems: 50, lastPage: 1).
            return ExternalPageResult(tracks: tracks, hasMore: false)
        }
    }

    // MARK: Zaycev.net

    private func zaycevHeaders() -> [String: String] {
        ["Accept": "application/json", "Referer": "https://zaycev.net/"]
    }

    private func zaycevPage(path: String, query: [URLQueryItem], page: Int, pageSize: Int) async throws -> ExternalPageResult {
        var components = URLComponents(string: "https://zaycev.net/api/external/\(path)")!
        components.queryItems = query
        guard let url = components.url else { throw ServiceError.badURL }
        let json = try await HTTPClient.string(url, headers: zaycevHeaders())
        let infos = ThirdPartyParsers.parseZaycevTrackList(json: json, limit: pageSize)
        let pagesCount = ThirdPartyParsers.parseZaycevPagesCount(json: json)
        if infos.isEmpty { return ExternalPageResult(tracks: [], hasMore: false) }
        let tracks = await resolveZaycev(infos)
        return ExternalPageResult(tracks: tracks, hasMore: page < pagesCount && !tracks.isEmpty)
    }

    private func resolveZaycev(_ infos: [ZaycevTrackInfo]) async -> [Track] {
        let ids = infos.map { String($0.id) }.joined(separator: ",")
        let body = "{\"trackIds\":[\(ids)],\"subscription\":null}"
        guard let url = URL(string: "https://zaycev.net/api/external/track/filezmeta") else { return [] }
        var request = URLRequest(url: url)
        request.httpMethod = "POST"
        request.setValue("application/json", forHTTPHeaderField: "Content-Type")
        request.setValue("application/json", forHTTPHeaderField: "Accept")
        request.setValue("https://zaycev.net/", forHTTPHeaderField: "Referer")
        request.httpBody = body.data(using: .utf8)
        guard let (data, _) = try? await HTTPClient.data(for: request) else { return [] }
        let hashes = ThirdPartyParsers.parseZaycevPlayHashes(json: String(decoding: data, as: UTF8.self))
        if hashes.isEmpty { return [] }
        return await withTaskGroup(of: (Int, Track?).self) { group in
            for (index, info) in infos.enumerated() {
                guard let hash = hashes[info.id],
                      let playURL = URL(string: "https://zaycev.net/api/external/track/play/\(hash)") else { continue }
                group.addTask {
                    do {
                        let json = try await HTTPClient.string(playURL, headers: ["Accept": "application/json", "Referer": "https://zaycev.net/"])
                        guard let stream = ThirdPartyParsers.parseZaycevPlayUrl(json: json) else { return (index, nil) }
                        return (index, ThirdPartyParsers.buildZaycevTrack(info: info, streamUrl: stream, playToken: hash))
                    } catch {
                        return (index, nil)
                    }
                }
            }
            var found: [(Int, Track)] = []
            for await (index, track) in group {
                if let track = track { found.append((index, track)) }
            }
            return found.sorted { $0.0 < $1.0 }.map { $0.1 }
        }
    }

    // MARK: Hitmo.net

    private func hitmoTop(page: Int, pageSize: Int) async throws -> ExternalPageResult {
        let all: [Track]
        if let cached = hitmoTopCache {
            all = cached
        } else {
            let html = try await HTTPClient.string(URL(string: "https://music.hitmo.net/top")!, headers: ["Accept": "text/html"])
            let parsed = ThirdPartyParsers.parseHitmoTracks(html: html, limit: 100)
            hitmoTopCache = parsed
            all = parsed
        }
        if all.isEmpty { return ExternalPageResult(tracks: [], hasMore: false) }
        let offset = max(0, page - 1) * pageSize
        if offset >= all.count { return ExternalPageResult(tracks: [], hasMore: false) }
        let slice = Array(all.dropFirst(offset).prefix(pageSize))
        return ExternalPageResult(tracks: slice, hasMore: offset + pageSize < all.count)
    }

    private func hitmoSearch(query: String, page: Int, pageSize: Int) async throws -> ExternalPageResult {
        let encoded = ArchiveParser.encodeSegment(query)
        guard let url = URL(string: "https://music.hitmo.net/search/\(encoded)?type=tracks") else { throw ServiceError.badURL }
        var request = URLRequest(url: url)
        request.httpMethod = "POST"
        request.setValue("text/x-component", forHTTPHeaderField: "Accept")
        request.setValue("text/plain;charset=UTF-8", forHTTPHeaderField: "Content-Type")
        request.setValue(ThirdPartyParsers.hitmoSearchActionFallback, forHTTPHeaderField: "Next-Action")
        request.setValue("https://music.hitmo.net", forHTTPHeaderField: "Origin")
        request.setValue(url.absoluteString, forHTTPHeaderField: "Referer")
        request.httpBody = ThirdPartyParsers.buildHitmoSearchActionBody(query: query, page: page, pageSize: pageSize).data(using: .utf8)
        if let (data, _) = try? await HTTPClient.data(for: request) {
            let text = String(decoding: data, as: UTF8.self)
            if let parsed = ThirdPartyParsers.parseHitmoSearchActionResponse(text: text, limit: pageSize), parsed.page == page {
                return ExternalPageResult(tracks: parsed.tracks, hasMore: !parsed.tracks.isEmpty && parsed.page < parsed.lastPage)
            }
        }
        // Fallback: plain HTML list of the search track tab (up to 100 tracks, first page only).
        let html = try await HTTPClient.string(url, headers: ["Accept": "text/html"])
        let tracks = ThirdPartyParsers.parseHitmoTracks(html: html, limit: 100)
        let offset = max(0, page - 1) * pageSize
        if offset >= tracks.count { return ExternalPageResult(tracks: [], hasMore: false) }
        let slice = Array(tracks.dropFirst(offset).prefix(pageSize))
        return ExternalPageResult(tracks: slice, hasMore: false)
    }

    // MARK: Hitmos.fm

    private func hitmosNew(page: Int) async throws -> ExternalPageResult {
        let url = URL(string: "https://rus.hitmos.fm/songs/new?page=\(page)")!
        let html = try await HTTPClient.string(url, headers: ["Accept": "text/html"])
        let maxPage = ThirdPartyParsers.parseMaxPage(html)
        let tracks = ThirdPartyParsers.parseHitmosTracks(html: html, limit: 100)
        return ExternalPageResult(tracks: tracks, hasMore: !tracks.isEmpty && page < maxPage)
    }
}

// MARK: - Radio (radio-vibe.com)

struct RadioPageResult {
    let tracks: [Track]
    let cards: [RadioCard]
    let hasMore: Bool
}

@MainActor
final class RadioService {
    private let base = "https://radio-vibe.com"
    private let htmlHeaders = ["Accept": "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8"]

    func popular(page: Int) async throws -> RadioPageResult {
        let url = page <= 1 ? "\(base)/" : "\(base)/page/\(page)"
        return try await loadStations(url)
    }

    func rating() async throws -> RadioPageResult {
        let html = try await HTTPClient.string(URL(string: "\(base)/rating")!, headers: htmlHeaders)
        return RadioPageResult(tracks: ThirdPartyParsers.parseRadioStations(html: html, limit: 100), cards: [], hasMore: false)
    }

    func genres() async throws -> RadioPageResult {
        let html = try await HTTPClient.string(URL(string: "\(base)/genres")!, headers: htmlHeaders)
        return RadioPageResult(tracks: [], cards: ThirdPartyParsers.parseRadioGenres(html: html), hasMore: false)
    }

    func countries() async throws -> RadioPageResult {
        let html = try await HTTPClient.string(URL(string: "\(base)/countries")!, headers: htmlHeaders)
        return RadioPageResult(tracks: [], cards: ThirdPartyParsers.parseRadioCountries(html: html), hasMore: false)
    }

    func detail(targetRef: String, page: Int) async throws -> RadioPageResult {
        let parts = targetRef.split(separator: ":", maxSplits: 1).map(String.init)
        guard parts.count == 2 else { throw ServiceError.badURL }
        let path = parts[0] == "genre" ? "genres" : "countries"
        return try await loadStations("\(base)/\(path)/\(parts[1])/page/\(page)")
    }

    func search(query: String, page: Int) async throws -> RadioPageResult {
        let trimmed = query.trimmingCharacters(in: .whitespacesAndNewlines)
        if trimmed.isEmpty { return try await popular(page: page) }
        var components = URLComponents(string: "\(base)/")!
        components.queryItems = [
            URLQueryItem(name: "route", value: "search"),
            URLQueryItem(name: "search", value: trimmed),
            URLQueryItem(name: "page", value: String(page))
        ]
        guard let url = components.url else { throw ServiceError.badURL }
        return try await loadStations(url.absoluteString)
    }

    private func loadStations(_ urlString: String) async throws -> RadioPageResult {
        guard let url = URL(string: urlString) else { throw ServiceError.badURL }
        let html = try await HTTPClient.string(url, headers: htmlHeaders)
        let maxPage = ThirdPartyParsers.parseMaxPage(html)
        let tracks = ThirdPartyParsers.parseRadioStations(html: html)
        return RadioPageResult(tracks: tracks, cards: [], hasMore: !tracks.isEmpty && pageFrom(urlString) < maxPage)
    }

    private func pageFrom(_ urlString: String) -> Int {
        if let range = urlString.range(of: "/page/") {
            return Int(urlString[range.upperBound...].prefix { $0.isNumber }) ?? 1
        }
        if let range = urlString.range(of: "page=") {
            return Int(urlString[range.upperBound...].prefix { $0.isNumber }) ?? 1
        }
        return 1
    }
}
