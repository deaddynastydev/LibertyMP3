import Foundation
import Combine
import SwiftUI

struct DownloadedTrack: Codable, Identifiable, Equatable {
    let track: Track
    let fileName: String
    var id: String { track.id }
}

enum RadioPanel: String, CaseIterable, Identifiable {
    case popular
    case genres
    case rating
    case countries

    var id: String { rawValue }
    var labelKey: String {
        switch self {
        case .popular: return "panel_radio_popular"
        case .genres: return "panel_radio_genres"
        case .rating: return "panel_radio_rating"
        case .countries: return "panel_radio_countries"
        }
    }
}

enum ExternalPanelTab: String, CaseIterable, Identifiable {
    case top
    case new
    var id: String { rawValue }
    var labelKey: String {
        switch self {
        case .top: return "panel_top_charts"
        case .new: return "panel_new"
        }
    }
}

enum UpdateCheckState {
    case idle
    case checking
    case upToDate
    case available(version: String, url: URL?)
    case error(String)
}

@MainActor
final class AppModel: ObservableObject {
    // Services & player
    private let archiveRepository = ArchiveRepository()
    let externalService = ExternalService()
    private let radioService = RadioService()
    let player = PlayerController()

    // Home
    @Published var homeTracks: [Track] = []
    @Published var homeCategory: FeedCategory = FeedCatalog.defaultCategory
    @Published var homeLoading = false
    @Published var homeLoadingMore = false
    @Published var homeEndReached = false
    @Published var homeError: String?
    private var homePage = 1
    private var homeTask: Task<Void, Never>?

    // Search
    @Published var searchTracks: [Track] = []
    @Published var searchLoading = false
    @Published var searchLoadingMore = false
    @Published var searchHasSearched = false
    @Published var searchError: String?
    @Published var searchHasMore = false
    private var searchQuery = ""
    private var searchActiveQuery = ""
    private var searchPage = 1
    private var searchTask: Task<Void, Never>?

    // Sound Wave
    @Published var waveTracks: [Track] = []
    @Published var wavePersonalized = false
    @Published var waveTopArtists: [String] = []
    @Published var waveTopGenres: [String] = []
    @Published var waveSources: [String] = []
    @Published var waveExternalCount = 0
    @Published var waveLoading = false
    @Published var waveRefreshing = false
    @Published var waveError: String?
    @Published var waveHasLoaded = false
    private var archivePool: [Track]?
    private var thirdPartyPool: [Track] = []
    private var waveTask: Task<Void, Never>?

    // Library
    @Published var favorites: [Track] = []
    @Published var downloads: [DownloadedTrack] = []
    @Published var downloadProgress: [String: Double] = [:]
    private var downloadTasks: [String: Task<Void, Never>] = [:]
    private var historyTracks: [Track] = []
    private var lastHistoryTrackId: String?
    private var cancellables = Set<AnyCancellable>()

    // Radio
    @Published var radioPanel: RadioPanel = .popular
    @Published var radioTracks: [Track] = []
    @Published var radioCards: [RadioCard] = []
    @Published var radioLoading = false
    @Published var radioLoadingMore = false
    @Published var radioHasMore = false
    @Published var radioHasLoaded = false
    @Published var radioError: String?
    @Published var radioActiveQuery: String?
    @Published var radioDetailRef: String?
    @Published var radioDetailTitle: String?
    private var radioQuery = ""
    private var radioPage = 1
    private var radioTask: Task<Void, Never>?
    private var radioSearchTask: Task<Void, Never>?

    // Built-in third-party sites
    @Published var externalSource: ExternalSourceKind?
    @Published var externalPanel: ExternalPanelTab = .top
    @Published var externalTracks: [Track] = []
    @Published var externalActiveQuery: String?
    @Published var externalLoading = false
    @Published var externalLoadingMore = false
    @Published var externalHasMore = false
    @Published var externalError: String?
    private var externalQuery = ""
    private var externalPage = 1
    private var externalTask: Task<Void, Never>?
    private var externalSearchTask: Task<Void, Never>?

    // Updates
    @Published var updateState: UpdateCheckState = .idle

    var currentVersion: String {
        (Bundle.main.infoDictionary?["CFBundleShortVersionString"] as? String) ?? "0.6.0"
    }

    var downloadsDirectory: URL {
        let base = FileManager.default.urls(for: .documentDirectory, in: .userDomainMask)[0]
        return base.appendingPathComponent("downloads", isDirectory: true)
    }

    init() {
        try? FileManager.default.createDirectory(at: downloadsDirectory, withIntermediateDirectories: true)
        loadStoredLibrary()
        player.localFileLookup = { [weak self] id in self?.localFileURL(for: id) }
        player.$currentTrack
            .receive(on: RunLoop.main)
            .sink { [weak self] track in
                guard let self = self else { return }
                Task { @MainActor in self.recordHistory(track) }
            }
            .store(in: &cancellables)
        // Views that observe AppModel (track rows, mini player slot, etc.) need to refresh when
        // the active track or play state changes, but not on every playback position tick.
        Publishers.CombineLatest(player.$currentTrack, player.$isPlaying)
            .sink { [weak self] _, _ in
                self?.objectWillChange.send()
            }
            .store(in: &cancellables)
    }

    // MARK: - Startup / Home

    func start() async {
        if homeTracks.isEmpty && !homeLoading && homeError == nil {
            await loadHome(reset: true)
        }
    }

    func loadHome(reset: Bool) async {
        if homeLoading || homeLoadingMore { return }
        let targetPage = reset ? 1 : homePage + 1
        if reset {
            homeLoading = true
            homeError = nil
        } else {
            homeLoadingMore = true
        }
        defer {
            homeLoading = false
            homeLoadingMore = false
        }
        do {
            let tracks = try await archiveRepository.loadFeed(category: homeCategory, page: targetPage, pageSize: 10)
            if reset {
                homeTracks = tracks
                homePage = 1
                homeEndReached = tracks.isEmpty
            } else {
                homeTracks = SearchHelpers.uniqueById(homeTracks + tracks)
                homePage = targetPage
                homeEndReached = tracks.isEmpty
            }
        } catch is CancellationError {
            return
        } catch {
            if reset {
                homeError = error.localizedDescription
                homeEndReached = true
            }
        }
    }

    func selectCategory(_ category: FeedCategory) {
        if category.id == homeCategory.id && !homeTracks.isEmpty { return }
        homeTracks = []
        homeCategory = category
        homeEndReached = false
        homeError = nil
        homePage = 1
        homeTask?.cancel()
        homeTask = Task { await loadHome(reset: true) }
    }

    func loadMoreHome() {
        guard !homeLoading, !homeLoadingMore, !homeEndReached else { return }
        homeTask?.cancel()
        homeTask = Task { await loadHome(reset: false) }
    }

    func retryHome() {
        homeError = nil
        homeEndReached = false
        homeTask?.cancel()
        homeTask = Task { await loadHome(reset: true) }
    }

    // MARK: - Search (Internet Archive)

    /// Called on every keystroke with the raw field text. The raw text is never rewritten or
    /// trimmed here; only the debounced request uses the trimmed term, so spaces/caret stay intact.
    func searchQueryChanged(_ raw: String) {
        searchQuery = raw
        searchTask?.cancel()
        let trimmed = raw.trimmingCharacters(in: .whitespacesAndNewlines)
        if trimmed.isEmpty {
            searchTracks = []
            searchHasSearched = false
            searchError = nil
            searchLoading = false
            searchLoadingMore = false
            searchHasMore = false
            return
        }
        if trimmed.count < 2 {
            searchLoading = false
            return
        }
        searchTask = Task { [weak self] in
            try? await Task.sleep(nanoseconds: 650_000_000)
            guard !Task.isCancelled, let self = self else { return }
            await self.performSearch(trimmed)
        }
    }

    func submitSearch(_ raw: String) {
        searchQuery = raw
        searchTask?.cancel()
        let trimmed = raw.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !trimmed.isEmpty else { return }
        searchTask = Task { [weak self] in
            guard let self = self else { return }
            await self.performSearch(trimmed)
        }
    }

    func searchSuggestion(_ suggestion: String) {
        searchQuery = suggestion
        searchTask?.cancel()
        searchTask = Task { [weak self] in
            guard let self = self else { return }
            await self.performSearch(suggestion)
        }
    }

    private func performSearch(_ query: String) async {
        searchActiveQuery = query
        searchLoading = true
        searchHasSearched = true
        searchError = nil
        searchPage = 1
        searchHasMore = false
        do {
            let tracks = try await archiveRepository.search(query, page: 1, pageSize: 10)
            if Task.isCancelled { return }
            searchTracks = tracks
            searchHasMore = !tracks.isEmpty
            searchLoading = false
        } catch is CancellationError {
            return
        } catch {
            searchLoading = false
            searchTracks = []
            searchError = error.localizedDescription
        }
    }

    func loadMoreSearch() {
        let query = searchActiveQuery
        guard !query.isEmpty, !searchLoading, !searchLoadingMore, searchHasMore else { return }
        searchLoadingMore = true
        Task { [weak self] in
            guard let self = self else { return }
            let nextPage = self.searchPage + 1
            do {
                let tracks = try await self.archiveRepository.search(query, page: nextPage, pageSize: 10)
                self.searchTracks = SearchHelpers.uniqueById(self.searchTracks + tracks)
                self.searchPage = nextPage
                self.searchHasMore = !tracks.isEmpty
            } catch {
                self.searchHasMore = false
            }
            self.searchLoadingMore = false
        }
    }

    // MARK: - Sound Wave

    func openWaveIfNeeded() {
        if !waveHasLoaded && !waveLoading {
            waveTask?.cancel()
            waveTask = Task { await loadWave(force: false) }
        } else if waveHasLoaded && archivePool != nil {
            recomputeWave()
        }
    }

    func refreshWave() {
        guard !waveLoading, !waveRefreshing else { return }
        waveTask?.cancel()
        waveTask = Task { await loadWave(force: true) }
    }

    private func loadWave(force: Bool) async {
        if waveHasLoaded {
            waveRefreshing = true
        } else {
            waveLoading = true
        }
        waveError = nil
        async let archiveResult: [Track] = archiveRepository.loadRecommendationPool(force: force)
        let third = await loadThirdPartyWavePool(force: force)
        let archive = await archiveResult
        if archive.isEmpty && third.isEmpty {
            waveError = "empty"
            waveLoading = false
            waveRefreshing = false
            waveHasLoaded = true
            return
        }
        archivePool = archive
        thirdPartyPool = third
        waveHasLoaded = true
        recomputeWave()
        waveLoading = false
        waveRefreshing = false
    }

    /// One popular/new slice per built-in third-party source. Used by Sound Wave and only
    /// refreshed when the user taps "Refresh wave".
    private func loadThirdPartyWavePool(force: Bool) async -> [Track] {
        if !force, !thirdPartyPool.isEmpty { return thirdPartyPool }
        var collected: [Track] = []
        if let zaycev = try? await externalService.top(source: .zaycev, page: 1, pageSize: 10) {
            collected.append(contentsOf: zaycev.tracks)
        }
        if let hitmo = try? await externalService.top(source: .hitmo, page: 1, pageSize: 15) {
            collected.append(contentsOf: hitmo.tracks)
        }
        if let hitmos = try? await externalService.newReleases(source: .hitmos, page: 1, pageSize: 15) {
            collected.append(contentsOf: hitmos.tracks)
        }
        return SearchHelpers.uniqueById(collected.filter { !$0.streamUrl.isEmpty })
    }

    private func recomputeWave() {
        guard let archive = archivePool else { return }
        let combined = SearchHelpers.uniqueById(archive + thirdPartyPool + homeTracks)
        let profile = RecommendationEngine.buildProfile(
            favorites: favorites,
            downloads: downloads.map { $0.track },
            history: historyTracks
        )
        let result = RecommendationEngine.recommend(pool: combined, profile: profile, limit: 30, externalRatio: 0.35)
        var sources: [String] = []
        for track in combined {
            let name = track.source.trimmingCharacters(in: .whitespacesAndNewlines)
            if !name.isEmpty && !sources.contains(name) { sources.append(name) }
        }
        waveTracks = result.tracks
        wavePersonalized = result.personalized
        waveTopArtists = result.topArtists
        waveTopGenres = result.topGenres
        waveSources = sources
        waveExternalCount = result.tracks.filter(RecommendationEngine.isThirdPartyTrack).count
    }

    private func recordHistory(_ track: Track?) {
        guard let track = track, !track.id.isEmpty, track.id != lastHistoryTrackId else { return }
        lastHistoryTrackId = track.id
        historyTracks.insert(track, at: 0)
        if historyTracks.count > 20 { historyTracks.removeLast(historyTracks.count - 20) }
        if waveHasLoaded && archivePool != nil {
            recomputeWave()
        }
    }

    // MARK: - Favorites & downloads

    func isFavorite(_ track: Track) -> Bool {
        favorites.contains { $0.id == track.id }
    }

    func isDownloaded(_ track: Track) -> Bool {
        downloads.contains { $0.id == track.id }
    }

    func toggleFavorite(_ track: Track) {
        if let index = favorites.firstIndex(where: { $0.id == track.id }) {
            favorites.remove(at: index)
        } else {
            favorites.insert(track, at: 0)
        }
        saveFavorites()
        if waveHasLoaded && archivePool != nil { recomputeWave() }
    }

    func toggleDownload(_ track: Track) {
        if isDownloaded(track) {
            deleteDownload(trackId: track.id)
            return
        }
        if downloadProgress[track.id] != nil { return }
        guard !track.fileName.isEmpty, let url = URL(string: track.streamUrl) else { return }
        downloadProgress[track.id] = 0.05
        let task = Task { [weak self] in
            guard let self = self else { return }
            do {
                let (data, response) = try await HTTPClient.session.data(from: url)
                guard let http = response as? HTTPURLResponse, (200..<300).contains(http.statusCode), !data.isEmpty else {
                    throw ServiceError.http((response as? HTTPURLResponse)?.statusCode ?? 0)
                }
                let ext = self.fileExtension(for: track)
                let fileName = self.safeFileName(track.id) + "." + ext
                let target = self.downloadsDirectory.appendingPathComponent(fileName)
                try data.write(to: target, options: .atomic)
                let item = DownloadedTrack(track: track.withCategory(track.categoryId), fileName: fileName)
                if let existing = self.downloads.firstIndex(where: { $0.id == track.id }) {
                    self.downloads[existing] = item
                } else {
                    self.downloads.insert(item, at: 0)
                }
                self.saveDownloads()
                if self.waveHasLoaded && self.archivePool != nil { self.recomputeWave() }
            } catch {
                // Failed downloads simply leave the track downloadable again.
            }
            self.downloadProgress.removeValue(forKey: track.id)
        }
        downloadTasks[track.id] = task
    }

    func deleteDownload(trackId: String) {
        downloadTasks[trackId]?.cancel()
        downloadTasks.removeValue(forKey: trackId)
        if let item = downloads.first(where: { $0.id == trackId }) {
            try? FileManager.default.removeItem(at: downloadsDirectory.appendingPathComponent(item.fileName))
        }
        downloads.removeAll { $0.id == trackId }
        downloadProgress.removeValue(forKey: trackId)
        saveDownloads()
        if waveHasLoaded && archivePool != nil { recomputeWave() }
    }

    func localFileURL(for trackId: String) -> URL? {
        guard let item = downloads.first(where: { $0.id == trackId }) else { return nil }
        let url = downloadsDirectory.appendingPathComponent(item.fileName)
        return FileManager.default.fileExists(atPath: url.path) ? url : nil
    }

    private func fileExtension(for track: Track) -> String {
        let name = track.fileName
        if let dot = name.lastIndex(of: ".") {
            let ext = String(name[name.index(after: dot)...]).lowercased()
            if !ext.isEmpty && ext.count <= 5 && ext.allSatisfy({ $0.isLetter || $0.isNumber }) {
                return ext == "mpegurl" || ext == "m3u8" ? "mp3" : ext
            }
        }
        return "mp3"
    }

    private func safeFileName(_ value: String) -> String {
        let allowed = CharacterSet(charactersIn: "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789-_")
        let mapped = value.unicodeScalars.map { allowed.contains($0) ? Character($0) : "_" }
        let result = String(mapped)
        return result.isEmpty ? UUID().uuidString : String(result.prefix(120))
    }

    private func loadStoredLibrary() {
        if let data = UserDefaults.standard.data(forKey: "libertymp3_ios_favorites_v1"),
           let decoded = try? JSONDecoder().decode([Track].self, from: data) {
            favorites = decoded
        }
        let libraryURL = downloadsDirectory.appendingPathComponent("library.json")
        if let data = try? Data(contentsOf: libraryURL),
           let decoded = try? JSONDecoder().decode([DownloadedTrack].self, from: data) {
            downloads = decoded.filter { FileManager.default.fileExists(atPath: downloadsDirectory.appendingPathComponent($0.fileName).path) }
        }
    }

    private func saveFavorites() {
        if let data = try? JSONEncoder().encode(favorites) {
            UserDefaults.standard.set(data, forKey: "libertymp3_ios_favorites_v1")
        }
    }

    private func saveDownloads() {
        if let data = try? JSONEncoder().encode(downloads) {
            try? data.write(to: downloadsDirectory.appendingPathComponent("library.json"), options: .atomic)
        }
    }

    // MARK: - Radio

    func openRadioIfNeeded() {
        if !radioHasLoaded && !radioLoading {
            radioHasLoaded = true
            radioTask?.cancel()
            radioTask = Task { await loadRadio(reset: true) }
        }
    }

    func selectRadioPanel(_ panel: RadioPanel) {
        radioSearchTask?.cancel()
        radioPanel = panel
        radioActiveQuery = nil
        radioDetailRef = nil
        radioDetailTitle = nil
        radioQuery = ""
        radioTracks = []
        radioCards = []
        radioError = nil
        radioPage = 1
        radioHasMore = false
        radioTask?.cancel()
        radioTask = Task { await loadRadio(reset: true) }
    }

    func openRadioCard(_ card: RadioCard) {
        radioSearchTask?.cancel()
        radioDetailRef = card.targetRef
        radioDetailTitle = card.title
        radioActiveQuery = nil
        radioQuery = ""
        radioTracks = []
        radioCards = []
        radioError = nil
        radioPage = 1
        radioHasMore = false
        radioTask?.cancel()
        radioTask = Task { await loadRadio(reset: true) }
    }

    func radioBackToPanel() {
        radioSearchTask?.cancel()
        radioDetailRef = nil
        radioDetailTitle = nil
        radioActiveQuery = nil
        radioQuery = ""
        radioTracks = []
        radioCards = []
        radioError = nil
        radioPage = 1
        radioHasMore = false
        radioTask?.cancel()
        radioTask = Task { await loadRadio(reset: true) }
    }

    /// Raw radio query is kept verbatim; only the debounced request uses the trimmed text.
    func radioQueryChanged(_ raw: String) {
        radioQuery = raw
        radioSearchTask?.cancel()
        let trimmed = raw.trimmingCharacters(in: .whitespacesAndNewlines)
        if trimmed.isEmpty {
            if raw.isEmpty && radioActiveQuery != nil {
                radioBackToPanel()
            }
            return
        }
        if trimmed.count < 2 { return }
        radioSearchTask = Task { [weak self] in
            try? await Task.sleep(nanoseconds: 650_000_000)
            guard !Task.isCancelled, let self = self else { return }
            await self.startRadioSearch(trimmed)
        }
    }

    func submitRadioSearch(_ raw: String) {
        radioQuery = raw
        radioSearchTask?.cancel()
        let trimmed = raw.trimmingCharacters(in: .whitespacesAndNewlines)
        if trimmed.isEmpty {
            radioBackToPanel()
            return
        }
        radioSearchTask = Task { [weak self] in
            guard let self = self else { return }
            await self.startRadioSearch(trimmed)
        }
    }

    private func startRadioSearch(_ trimmed: String) async {
        radioActiveQuery = trimmed
        radioDetailRef = nil
        radioDetailTitle = nil
        radioTracks = []
        radioCards = []
        radioError = nil
        radioPage = 1
        radioHasMore = false
        await loadRadio(reset: true)
    }

    func refreshRadio() {
        radioTask?.cancel()
        radioTask = Task { await loadRadio(reset: true) }
    }

    func loadMoreRadio() {
        guard !radioLoading, !radioLoadingMore, radioHasMore else { return }
        radioTask?.cancel()
        radioTask = Task { await loadRadio(reset: false) }
    }

    /// Returns true when the Radio tab consumed Back to leave search/detail.
    func radioBackIfNeeded() -> Bool {
        if radioDetailRef != nil || radioActiveQuery != nil || !radioQuery.isEmpty {
            radioBackToPanel()
            return true
        }
        return false
    }

    private func loadRadio(reset: Bool) async {
        if reset {
            radioLoading = true
            radioError = nil
        } else {
            radioLoadingMore = true
        }
        let targetPage = reset ? 1 : radioPage + 1
        defer {
            radioLoading = false
            radioLoadingMore = false
        }
        do {
            let result: RadioPageResult
            if let active = radioActiveQuery {
                result = try await radioService.search(query: active, page: targetPage)
            } else if let detail = radioDetailRef {
                result = try await radioService.detail(targetRef: detail, page: targetPage)
            } else {
                switch radioPanel {
                case .popular: result = try await radioService.popular(page: targetPage)
                case .rating: result = try await radioService.rating()
                case .genres: result = try await radioService.genres()
                case .countries: result = try await radioService.countries()
                }
            }
            if reset {
                radioTracks = result.tracks
                radioCards = result.cards
                radioPage = 1
            } else {
                radioTracks = SearchHelpers.uniqueById(radioTracks + result.tracks)
                radioCards = result.cards
                radioPage = targetPage
            }
            radioHasMore = result.hasMore
        } catch is CancellationError {
            return
        } catch {
            if reset {
                radioError = error.localizedDescription
                radioHasMore = false
            }
        }
    }

    // MARK: - Built-in third-party sites

    func openExternal(_ source: ExternalSourceKind) {
        externalSource = source
        externalPanel = .top
        externalQuery = ""
        externalActiveQuery = nil
        externalTracks = []
        externalError = nil
        externalPage = 1
        externalHasMore = false
        externalTask?.cancel()
        externalTask = Task { await loadExternal(reset: true) }
    }

    func closeExternal() {
        externalTask?.cancel()
        externalSearchTask?.cancel()
        externalSource = nil
        externalTracks = []
        externalQuery = ""
        externalActiveQuery = nil
    }

    func selectExternalPanel(_ panel: ExternalPanelTab) {
        guard let source = externalSource else { return }
        externalSearchTask?.cancel()
        externalPanel = panel
        externalQuery = ""
        externalActiveQuery = nil
        externalTracks = []
        externalError = nil
        externalPage = 1
        externalHasMore = false
        externalTask?.cancel()
        externalTask = Task { await loadExternal(reset: true) }
    }

    func externalQueryChanged(_ raw: String) {
        guard externalSource != nil else { return }
        externalQuery = raw
        externalSearchTask?.cancel()
        let trimmed = raw.trimmingCharacters(in: .whitespacesAndNewlines)
        if trimmed.isEmpty {
            if raw.isEmpty && externalActiveQuery != nil {
                externalBackToPanel()
            }
            return
        }
        if trimmed.count < 2 { return }
        externalSearchTask = Task { [weak self] in
            try? await Task.sleep(nanoseconds: 650_000_000)
            guard !Task.isCancelled, let self = self else { return }
            await self.startExternalSearch(trimmed)
        }
    }

    func submitExternalSearch(_ raw: String) {
        guard externalSource != nil else { return }
        externalQuery = raw
        externalSearchTask?.cancel()
        let trimmed = raw.trimmingCharacters(in: .whitespacesAndNewlines)
        if trimmed.isEmpty {
            externalBackToPanel()
            return
        }
        externalSearchTask = Task { [weak self] in
            guard let self = self else { return }
            await self.startExternalSearch(trimmed)
        }
    }

    private func startExternalSearch(_ trimmed: String) async {
        // externalQuery keeps the raw typed text; activeQuery uses the trimmed term.
        externalActiveQuery = trimmed
        externalTracks = []
        externalError = nil
        externalPage = 1
        externalHasMore = false
        await loadExternal(reset: true)
    }

    func externalBackToPanel() {
        externalSearchTask?.cancel()
        externalActiveQuery = nil
        externalQuery = ""
        externalTracks = []
        externalCardsReset()
        externalError = nil
        externalPage = 1
        externalHasMore = false
        externalTask?.cancel()
        externalTask = Task { await loadExternal(reset: true) }
    }

    private func externalCardsReset() {
        // Built-in screens are track lists; nothing else to clear.
    }

    func refreshExternal() {
        guard let source = externalSource else { return }
        if source == .hitmo && externalActiveQuery == nil {
            // The top cache in ExternalService is still valid; just reload page 1 slices.
        }
        externalTask?.cancel()
        externalTask = Task { await loadExternal(reset: true) }
    }

    func loadMoreExternal() {
        guard externalSource != nil, !externalLoading, !externalLoadingMore, externalHasMore else { return }
        externalTask?.cancel()
        externalTask = Task { await loadExternal(reset: false) }
    }

    private func loadExternal(reset: Bool) async {
        guard let source = externalSource else { return }
        if reset {
            externalLoading = true
            externalError = nil
        } else {
            externalLoadingMore = true
        }
        let targetPage = reset ? 1 : externalPage + 1
        defer {
            externalLoading = false
            externalLoadingMore = false
        }
        do {
            let result: ExternalPageResult
            if let active = externalActiveQuery {
                result = try await externalService.search(source: source, query: active, page: targetPage, pageSize: 25)
            } else if externalPanel == .new {
                result = try await externalService.newReleases(source: source, page: targetPage, pageSize: 25)
            } else {
                result = try await externalService.top(source: source, page: targetPage, pageSize: 25)
            }
            if reset {
                externalTracks = result.tracks
                externalPage = 1
            } else {
                externalTracks = SearchHelpers.uniqueById(externalTracks + result.tracks)
                externalPage = targetPage
            }
            externalHasMore = result.hasMore
        } catch is CancellationError {
            return
        } catch {
            if reset {
                externalError = error.localizedDescription
                externalHasMore = false
            }
        }
    }

    // MARK: - Updates (manual check; AltStore/SideStore also updates via source JSON)

    func checkForUpdates() {
        updateState = .checking
        Task { [weak self] in
            guard let self = self else { return }
            guard let url = URL(string: "https://api.github.com/repos/deaddynastydev/LibertyMP3/releases/latest") else {
                self.updateState = .error("Invalid update URL")
                return
            }
            var request = URLRequest(url: url)
            request.setValue("application/vnd.github+json", forHTTPHeaderField: "Accept")
            request.setValue("LibertyMP3/\(self.currentVersion) (iOS)", forHTTPHeaderField: "User-Agent")
            do {
                let (data, _) = try await HTTPClient.data(for: request)
                guard let root = try JSONSerialization.jsonObject(with: data) as? [String: Any],
                      let tag = root["tag_name"] as? String else {
                    self.updateState = .error("Unexpected GitHub response")
                    return
                }
                let releaseURL = (root["html_url"] as? String).flatMap { URL(string: $0) }
                if AppModel.isVersion(tag, newerThan: self.currentVersion) {
                    let version = tag.trimmingCharacters(in: CharacterSet(charactersIn: "vV"))
                    self.updateState = .available(version: version, url: releaseURL)
                } else {
                    self.updateState = .upToDate
                }
            } catch {
                self.updateState = .error(error.localizedDescription)
            }
        }
    }

    static func isVersion(_ latest: String, newerThan current: String) -> Bool {
        func parts(_ raw: String) -> [Int] {
            let cleaned = raw.trimmingCharacters(in: .whitespacesAndNewlines)
                .trimmingCharacters(in: CharacterSet(charactersIn: "vV"))
            var core = ""
            for ch in cleaned {
                if ch.isNumber || ch == "." { core.append(ch) } else { break }
            }
            var nums = core.split(separator: ".").compactMap { Int($0) }
            while nums.count < 3 { nums.append(0) }
            return Array(nums.prefix(3))
        }
        let a = parts(latest)
        let b = parts(current)
        for i in 0..<3 where a[i] != b[i] {
            return a[i] > b[i]
        }
        return false
    }
}
