import Foundation

public struct TasteProfile {
    public let tokens: [String: Double]
    public let artists: [String: Double]
    public let artistNames: [String: String]
    public let genres: [String: Double]
    public let albums: [String: Double]
    public let knownTrackIds: Set<String>
    public let hasSignals: Bool

    public init(
        tokens: [String: Double],
        artists: [String: Double],
        artistNames: [String: String],
        genres: [String: Double],
        albums: [String: Double],
        knownTrackIds: Set<String>,
        hasSignals: Bool
    ) {
        self.tokens = tokens
        self.artists = artists
        self.artistNames = artistNames
        self.genres = genres
        self.albums = albums
        self.knownTrackIds = knownTrackIds
        self.hasSignals = hasSignals
    }
}

public struct RecommendationResult {
    public let tracks: [Track]
    public let topArtists: [String]
    public let topGenres: [String]
    public let personalized: Bool

    public init(tracks: [Track], topArtists: [String], topGenres: [String], personalized: Bool) {
        self.tracks = tracks
        self.topArtists = topArtists
        self.topGenres = topGenres
        self.personalized = personalized
    }
}

/// Sound Wave recommender: builds a taste profile from favorites/downloads/history, scores
/// candidates from the Internet Archive and third-party catalogues, adds diversity and keeps
/// a configurable third-party share (`externalRatio`).
public enum RecommendationEngine {
    private static let favoriteWeight = 1.0
    private static let downloadWeight = 1.35
    private static let historyWeight = 0.45

    private static let stopWords: Set<String> = [
        "the", "and", "of", "to", "in", "for", "with", "on", "at", "by", "from", "or", "an",
        "el", "la", "los", "las", "de", "do", "da", "dos", "das", "e", "o", "os", "as", "um",
        "uma", "em", "no", "na", "y", "en", "con", "del", "al", "que", "mix", "vol", "part",
        "live", "album", "lp", "ep", "full", "songs", "song", "music", "mp3", "kbps", "records",
        "recordings", "presents", "various", "artists", "artista", "musica", "disc", "cd", "demo",
        "single", "official", "radio", "edit", "version", "remastered", "remaster", "feat", "ft",
        "und", "der", "die", "das", "le", "les", "des", "du", "un", "une"
    ]

    public static func tokensOf(_ text: String) -> [String] {
        let lowered = text.lowercased()
        let parts = lowered.components(separatedBy: CharacterSet.alphanumerics.inverted)
        return parts.filter { $0.count >= 3 && !stopWords.contains($0) }
    }

    public static func artistKey(_ artist: String) -> String {
        artist.lowercased()
            .components(separatedBy: .whitespacesAndNewlines)
            .filter { !$0.isEmpty }
            .joined(separator: " ")
    }

    public static func normalize(_ text: String) -> String {
        tokensOf(text).joined(separator: " ")
    }

    public static func isThirdPartyTrack(_ track: Track) -> Bool {
        let hasCategory = !(track.categoryId ?? "").trimmingCharacters(in: .whitespacesAndNewlines).isEmpty
        let isArchive = track.source.caseInsensitiveCompare("Internet Archive") == .orderedSame
        return !hasCategory && !track.source.isEmpty && !isArchive
    }

    /// Third-party tracks use the source name as an album placeholder, which must not create
    /// album affinity or block other tracks from the same service.
    private static func albumKey(_ track: Track) -> String {
        isThirdPartyTrack(track) ? "" : normalize(track.album)
    }

    private static func extractTokens(_ track: Track) -> [String] {
        let baseName = ((track.fileName as NSString).lastPathComponent as NSString).deletingPathExtension
        let joined = [track.title, track.artist, track.album, track.identifier, baseName].joined(separator: " ")
        var seen = Set<String>()
        var result: [String] = []
        for token in tokensOf(joined) where seen.insert(token).inserted {
            result.append(token)
        }
        return result
    }

    public static func buildProfile(
        favorites: [Track],
        downloads: [Track],
        history: [Track]
    ) -> TasteProfile {
        var tokens: [String: Double] = [:]
        var artists: [String: Double] = [:]
        var artistNames: [String: String] = [:]
        var genres: [String: Double] = [:]
        var albums: [String: Double] = [:]
        var known = Set<String>()
        var signals = 0

        func add(_ track: Track, _ weight: Double) {
            if !track.id.isEmpty { known.insert(track.id) }
            signals += 1
            let artist = artistKey(track.artist)
            if !artist.isEmpty && track.artist.lowercased() != "internet archive" {
                artists[artist] = (artists[artist] ?? 0.0) + weight
                if artistNames[artist] == nil {
                    artistNames[artist] = track.artist.trimmingCharacters(in: .whitespacesAndNewlines)
                }
            }
            let album = albumKey(track)
            if !album.isEmpty {
                albums[album] = (albums[album] ?? 0.0) + weight * 0.7
            }
            if let category = track.categoryId, !category.isEmpty {
                genres[category] = (genres[category] ?? 0.0) + weight
            }
            for token in extractTokens(track) {
                tokens[token] = (tokens[token] ?? 0.0) + weight
            }
        }

        favorites.forEach { add($0, favoriteWeight) }
        downloads.forEach { add($0, downloadWeight) }
        history.prefix(20).forEach { add($0, historyWeight) }

        return TasteProfile(
            tokens: tokens,
            artists: artists,
            artistNames: artistNames,
            genres: genres,
            albums: albums,
            knownTrackIds: known,
            hasSignals: signals > 0
        )
    }

    public static func recommend(
        pool: [Track],
        profile: TasteProfile,
        limit: Int = 30,
        externalRatio: Double = 0.0
    ) -> RecommendationResult {
        var seenIds = Set<String>()
        let uniquePool = pool.filter { track in
            !track.id.isEmpty && seenIds.insert(track.id).inserted
        }
        let candidates = uniquePool.filter {
            !profile.knownTrackIds.contains($0.id) && !$0.streamUrl.isEmpty
        }
        if candidates.isEmpty {
            return RecommendationResult(
                tracks: [],
                topArtists: topArtists(profile),
                topGenres: topGenres(profile),
                personalized: profile.hasSignals
            )
        }
        if !profile.hasSignals {
            return RecommendationResult(
                tracks: coldStartMix(candidates, limit: limit, externalRatio: externalRatio),
                topArtists: [],
                topGenres: [],
                personalized: false
            )
        }

        let byId = Dictionary(uniqueKeysWithValues: candidates.map { ($0.id, $0) })
        var scores: [String: Double] = [:]
        for candidate in candidates {
            scores[candidate.id] = score(candidate, profile: profile)
        }
        var picked: [Track] = []
        var pickedIds = Set<String>()
        let personalTarget = max(1, Int(Double(limit) * 0.75))
        let maxPerArtist = limit >= 12 ? 3 : 2
        let maxPerAlbum = 2
        var artistPickCounts: [String: Int] = [:]
        var albumPickCounts: [String: Int] = [:]

        func penalize(_ pickedTrack: Track) {
            let album = albumKey(pickedTrack)
            let artist = artistKey(pickedTrack.artist)
            for id in scores.keys {
                if pickedIds.contains(id) { continue }
                guard let candidate = byId[id] else { continue }
                var value = scores[id] ?? 0.0
                if !album.isEmpty && albumKey(candidate) == album { value -= 1.9 }
                if !artist.isEmpty && artistKey(candidate.artist) == artist { value -= 1.7 }
                scores[id] = value
            }
        }

        while picked.count < personalTarget {
            let sortedEntries = scores.filter { !pickedIds.contains($0.key) }
                .sorted { $0.value > $1.value }
            var bestEntry: (key: String, value: Double)?
            for entry in sortedEntries {
                guard let candidate = byId[entry.key] else { continue }
                let artistCount = artistPickCounts[artistKey(candidate.artist)] ?? 0
                let albumCount = albumPickCounts[albumKey(candidate)] ?? 0
                if entry.value > 0.2 && artistCount < maxPerArtist && albumCount < maxPerAlbum {
                    bestEntry = entry
                    break
                }
            }
            guard let best = bestEntry, let track = byId[best.key] else { break }
            picked.append(track)
            pickedIds.insert(track.id)
            let artist = artistKey(track.artist)
            let album = albumKey(track)
            artistPickCounts[artist] = (artistPickCounts[artist] ?? 0) + 1
            if !album.isEmpty {
                albumPickCounts[album] = (albumPickCounts[album] ?? 0) + 1
            }
            penalize(track)
        }

        // Exploration: round-robin across genres the user has fewer signals for.
        var usedArtists = Set(picked.map { artistKey($0.artist) })
        var usedAlbums = Set(picked.map { albumKey($0) })
        let remaining = candidates.filter { !pickedIds.contains($0.id) }
        var genreOrder: [String] = []
        for category in remaining.compactMap({ $0.categoryId }) where !genreOrder.contains(category) {
            genreOrder.append(category)
        }
        genreOrder.sort { (profile.genres[$0] ?? 0.0) < (profile.genres[$1] ?? 0.0) }
        var buckets: [String: [Track]] = [:]
        for category in genreOrder {
            buckets[category] = remaining.filter { $0.categoryId == category }
        }

        var explore: [Track] = []
        var progressed = true
        while progressed && picked.count + explore.count < limit {
            progressed = false
            for category in genreOrder {
                guard var bucket = buckets[category], !bucket.isEmpty else { continue }
                if let index = bucket.firstIndex(where: { candidate in
                    !usedArtists.contains(artistKey(candidate.artist)) && !usedAlbums.contains(albumKey(candidate))
                }) {
                    let track = bucket.remove(at: index)
                    buckets[category] = bucket
                    explore.append(track)
                    usedArtists.insert(artistKey(track.artist))
                    usedAlbums.insert(albumKey(track))
                    progressed = true
                    if picked.count + explore.count >= limit { break }
                }
            }
        }
        if picked.count + explore.count < limit {
            let exploreIds = Set(explore.map { $0.id })
            for track in remaining where !pickedIds.contains(track.id) && !exploreIds.contains(track.id) {
                if picked.count + explore.count >= limit { break }
                explore.append(track)
            }
        }

        // Weave: mostly personal picks with an exploration track every 4th position.
        var finalTracks: [Track] = []
        var pi = 0
        var ei = 0
        while finalTracks.count < limit && (pi < picked.count || ei < explore.count) {
            let exploreLimit = max(1, Int(Double(limit) * 0.25))
            let useExplore = ei < explore.count &&
                (pi >= picked.count || (finalTracks.count % 4 == 3 && ei < exploreLimit))
            if useExplore {
                finalTracks.append(explore[ei])
                ei += 1
            } else if pi < picked.count {
                finalTracks.append(picked[pi])
                pi += 1
            } else {
                finalTracks.append(explore[ei])
                ei += 1
            }
        }

        if externalRatio > 0.0 {
            ensureThirdPartyShare(&finalTracks, candidates: candidates, scores: scores, limit: limit, externalRatio: externalRatio)
        }

        return RecommendationResult(
            tracks: finalTracks,
            topArtists: topArtists(profile),
            topGenres: topGenres(profile),
            personalized: true
        )
    }

    private static func ensureThirdPartyShare(
        _ finalTracks: inout [Track],
        candidates: [Track],
        scores: [String: Double],
        limit: Int,
        externalRatio: Double
    ) {
        if finalTracks.isEmpty { return }
        let externalCandidates = candidates.filter(isThirdPartyTrack)
        if externalCandidates.isEmpty { return }
        let target = min(max(Int(Double(limit) * externalRatio), 1), finalTracks.count)
        let current = finalTracks.filter(isThirdPartyTrack).count
        if current >= target { return }

        var presentIds = Set(finalTracks.map { $0.id })
        var artistCounts: [String: Int] = [:]
        for track in finalTracks where isThirdPartyTrack(track) {
            artistCounts[artistKey(track.artist), default: 0] += 1
        }
        let needed = target - current
        var extras: [Track] = []
        let ranked = externalCandidates
            .filter { !presentIds.contains($0.id) }
            .sorted { (scores[$0.id] ?? 0.0) > (scores[$1.id] ?? 0.0) }
        for track in ranked {
            if extras.count >= needed { break }
            let artist = artistKey(track.artist)
            let count = artistCounts[artist] ?? 0
            if count < 2 {
                extras.append(track)
                presentIds.insert(track.id)
                artistCounts[artist] = count + 1
            }
        }
        if extras.count < needed {
            let extraIds = Set(extras.map { $0.id })
            for track in ranked {
                if extras.count >= needed { break }
                if !extraIds.contains(track.id) && !presentIds.contains(track.id) {
                    extras.append(track)
                }
            }
        }

        var index = finalTracks.count - 1
        for extra in extras {
            while index >= 0 && isThirdPartyTrack(finalTracks[index]) { index -= 1 }
            if index < 0 { break }
            finalTracks[index] = extra
            index -= 1
        }
    }

    private static func score(_ track: Track, profile: TasteProfile) -> Double {
        var total = 0.0
        if let affinity = profile.artists[artistKey(track.artist)] {
            total += 3.2 * min(affinity, 2.5)
        }
        if let category = track.categoryId, let affinity = profile.genres[category] {
            total += 2.4 * min(affinity, 3.0)
        }
        let album = albumKey(track)
        if !album.isEmpty, let affinity = profile.albums[album] {
            total += 1.6 * min(affinity, 2.0)
        }
        var keyword = 0.0
        for token in extractTokens(track) {
            keyword += profile.tokens[token] ?? 0.0
        }
        total += min(keyword, 6.0) * 0.9
        return total
    }

    private static func coldStartMix(_ candidates: [Track], limit: Int, externalRatio: Double) -> [Track] {
        if externalRatio <= 0.0 || !candidates.contains(where: isThirdPartyTrack) {
            var buckets: [[Track]] = []
            var keys: [String] = []
            for track in candidates {
                let key = track.categoryId ?? "other"
                if let index = keys.firstIndex(of: key) {
                    buckets[index].append(track)
                } else {
                    keys.append(key)
                    buckets.append([track])
                }
            }
            return drainColdStart(archiveBuckets: buckets, externalBuckets: [], limit: limit, externalRatio: 0.0)
        }

        var archiveKeys: [String] = []
        var archiveBuckets: [[Track]] = []
        var externalKeys: [String] = []
        var externalBuckets: [[Track]] = []
        for track in candidates {
            if isThirdPartyTrack(track) {
                let key = "ext:\(track.source)"
                if let index = externalKeys.firstIndex(of: key) {
                    externalBuckets[index].append(track)
                } else {
                    externalKeys.append(key)
                    externalBuckets.append([track])
                }
            } else {
                let key = "cat:\(track.categoryId ?? "other")"
                if let index = archiveKeys.firstIndex(of: key) {
                    archiveBuckets[index].append(track)
                } else {
                    archiveKeys.append(key)
                    archiveBuckets.append([track])
                }
            }
        }
        return drainColdStart(
            archiveBuckets: archiveBuckets,
            externalBuckets: externalBuckets,
            limit: limit,
            externalRatio: externalRatio
        )
    }

    private static func drainColdStart(
        archiveBuckets: [[Track]],
        externalBuckets: [[Track]],
        limit: Int,
        externalRatio: Double
    ) -> [Track] {
        var archiveBuckets = archiveBuckets
        var externalBuckets = externalBuckets
        var result: [Track] = []
        var usedAlbums = Set<String>()
        var usedExternalKeys = Set<String>()
        var archiveCursor = 0
        var externalCursor = 0
        let useExternalShare = !externalBuckets.isEmpty && externalRatio > 0.0

        func takeNext(archive: Bool) -> Track? {
            if archive {
                if archiveBuckets.isEmpty { return nil }
                var checked = 0
                while checked < archiveBuckets.count {
                    let bucketIndex = archiveCursor % archiveBuckets.count
                    archiveCursor += 1
                    checked += 1
                    if archiveBuckets[bucketIndex].isEmpty { continue }
                    let track = archiveBuckets[bucketIndex].removeFirst()
                    let album = albumKey(track)
                    if !album.isEmpty && !usedAlbums.insert(album).inserted { continue }
                    return track
                }
                return nil
            } else {
                if externalBuckets.isEmpty { return nil }
                var checked = 0
                while checked < externalBuckets.count {
                    let bucketIndex = externalCursor % externalBuckets.count
                    externalCursor += 1
                    checked += 1
                    if externalBuckets[bucketIndex].isEmpty { continue }
                    let track = externalBuckets[bucketIndex].removeFirst()
                    let key = "\(artistKey(track.artist))|\(normalize(track.title))"
                    if !usedExternalKeys.insert(key).inserted { continue }
                    return track
                }
                return nil
            }
        }

        while result.count < limit {
            let archiveEmpty = archiveBuckets.allSatisfy { $0.isEmpty }
            let wantExternal = useExternalShare && (result.count % 3 == 2 || archiveEmpty)
            var picked = wantExternal ? takeNext(archive: false) : takeNext(archive: true)
            if picked == nil {
                picked = wantExternal ? takeNext(archive: true) : takeNext(archive: false)
            }
            guard let track = picked else { break }
            result.append(track)
        }
        return result
    }

    private static func topArtists(_ profile: TasteProfile) -> [String] {
        profile.artists.sorted { $0.value > $1.value }
            .compactMap { profile.artistNames[$0.key] }
            .prefix(5)
            .map { $0 }
    }

    private static func topGenres(_ profile: TasteProfile) -> [String] {
        profile.genres.sorted { $0.value > $1.value }
            .prefix(6)
            .map { $0.key }
    }
}
