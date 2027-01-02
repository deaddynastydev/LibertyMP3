import Foundation

public struct ZaycevTrackInfo: Equatable {
    public let id: Int64
    public let title: String
    public let artist: String
    public let durationMs: Double?
    public let artworkUrl: String

    public init(id: Int64, title: String, artist: String, durationMs: Double?, artworkUrl: String) {
        self.id = id
        self.title = title
        self.artist = artist
        self.durationMs = durationMs
        self.artworkUrl = artworkUrl
    }
}

public struct HitmoSearchActionPage {
    public let tracks: [Track]
    public let page: Int
    public let lastPage: Int
    public let totalItems: Int

    public init(tracks: [Track], page: Int, lastPage: Int, totalItems: Int) {
        self.tracks = tracks
        self.page = page
        self.lastPage = lastPage
        self.totalItems = totalItems
    }
}

/// Pure parsers for the built-in third-party sources (Zaycev.net, Hitmo.net, Hitmos.fm)
/// and radio-vibe.com. Foundation only, mirrored from the Android ExternalParsers.
public enum ThirdPartyParsers {
    public static let hitmoSearchActionFallback = "6055c91eb247f0d44c4bf2f5b2de50b07d4ce7a0c2"
    public static let hitmoSourceName = "Hitmo.net"
    public static let hitmosSourceName = "Hitmos.fm"
    public static let zaycevSourceName = "Zaycev.net"

    // MARK: - Common helpers

    public static func htmlUnescape(_ text: String) -> String {
        guard text.contains("&") else { return text }
        var result = text
        let replacements = [
            ("&amp;", "&"), ("&quot;", "\""), ("&#x27;", "'"), ("&#39;", "'"),
            ("&lt;", "<"), ("&gt;", ">"), ("&nbsp;", " ")
        ]
        for (key, value) in replacements {
            result = result.replacingOccurrences(of: key, with: value)
        }
        if let regex = try? NSRegularExpression(pattern: "&#(\\d+);") {
            let matches = regex.matches(in: result, range: NSRange(result.startIndex..., in: result))
            for match in matches.reversed() {
                guard let full = Range(match.range, in: result),
                      let codeRange = Range(match.range(at: 1), in: result),
                      let code = UInt32(result[codeRange]),
                      let scalar = UnicodeScalar(code)
                else { continue }
                result.replaceSubrange(full, with: String(Character(scalar)))
            }
        }
        return result
    }

    public static func parseMaxPage(_ html: String) -> Int {
        var maxPage = 1
        let normalized = html
            .replacingOccurrences(of: "&amp;", with: "&")
            .replacingOccurrences(of: "&#38;", with: "&")
        for pattern in ["[?&]page=(\\d+)", "/page/(\\d+)"] {
            for groups in regexMatches(pattern, normalized) {
                if let value = Int(groups[1]) { maxPage = max(maxPage, value) }
            }
        }
        return maxPage
    }

    static func regexMatches(
        _ pattern: String,
        _ text: String,
        options: NSRegularExpression.Options = [.dotMatchesLineSeparators]
    ) -> [[String]] {
        guard let regex = try? NSRegularExpression(pattern: pattern, options: options) else { return [] }
        let nsText = text as NSString
        let fullRange = NSRange(location: 0, length: nsText.length)
        return regex.matches(in: text, options: [], range: fullRange).map { match in
            var groups: [String] = []
            groups.reserveCapacity(match.numberOfRanges)
            for index in 0..<match.numberOfRanges {
                let range = match.range(at: index)
                if range.location == NSNotFound {
                    groups.append("")
                } else {
                    groups.append(nsText.substring(with: range))
                }
            }
            return groups
        }
    }

    static func firstRegexMatch(
        _ pattern: String,
        _ text: String,
        options: NSRegularExpression.Options = [.dotMatchesLineSeparators]
    ) -> [String]? {
        guard let regex = try? NSRegularExpression(pattern: pattern, options: options) else { return nil }
        let nsText = text as NSString
        guard let match = regex.firstMatch(in: text, options: [], range: NSRange(location: 0, length: nsText.length)) else {
            return nil
        }
        var groups: [String] = []
        for index in 0..<match.numberOfRanges {
            let range = match.range(at: index)
            groups.append(range.location == NSNotFound ? "" : nsText.substring(with: range))
        }
        return groups
    }

    static func jsonObject(_ text: String) -> Any? {
        guard let data = text.data(using: .utf8) else { return nil }
        return try? JSONSerialization.jsonObject(with: data, options: [.fragmentsAllowed])
    }

    static func stringValue(_ value: Any?) -> String? {
        guard let value = value, !(value is NSNull) else { return nil }
        if let string = value as? String { return string }
        if let number = value as? NSNumber { return number.stringValue }
        return nil
    }

    static func int64Value(_ value: Any?) -> Int64? {
        if let number = value as? NSNumber { return number.int64Value }
        if let string = value as? String { return Int64(string) }
        return nil
    }

    static func intValue(_ value: Any?) -> Int? {
        if let number = value as? NSNumber { return number.intValue }
        if let string = value as? String { return Int(string) }
        return nil
    }

    static func decodeJSONString(_ raw: String) -> String {
        if raw.isEmpty || !raw.contains("\\") { return raw }
        if let data = ("\"\(raw)\"").data(using: .utf8),
           let decoded = try? JSONSerialization.jsonObject(with: data, options: [.fragmentsAllowed]) as? String {
            return decoded
        }
        return raw
    }

    static func hitmoDisplayTitle(_ rawTitle: String, _ version: String) -> String {
        let suffix = version.trimmingCharacters(in: .whitespacesAndNewlines)
        if suffix.isEmpty { return rawTitle }
        if rawTitle.range(of: "(\(suffix))", options: .caseInsensitive) != nil { return rawTitle }
        return "\(rawTitle) (\(suffix))"
    }

    // MARK: - Zaycev.net

    public static func parseZaycevTrackList(json: String, limit: Int = 25) -> [ZaycevTrackInfo] {
        guard let root = jsonObject(json) as? [String: Any],
              let tracksInfo = (root["tracksInfo"] as? [String: Any]) ?? (root["info"] as? [String: Any])
        else { return [] }
        var orderedIds: [Int64] = []
        if let ids = (root["trackIds"] as? [Any]) ?? (root["list"] as? [Any]) {
            for value in ids {
                if let id = int64Value(value) { orderedIds.append(id) }
            }
        }
        if orderedIds.isEmpty {
            orderedIds = tracksInfo.keys.compactMap { Int64($0) }
        }
        var seen = Set<Int64>()
        var result: [ZaycevTrackInfo] = []
        for id in orderedIds where seen.insert(id).inserted {
            guard let info = tracksInfo[String(id)] as? [String: Any] else { continue }
            if let enabled = info["playbackEnabled"] as? Bool, enabled == false { continue }
            if let rejected = info["rejected"] as? Bool, rejected == true { continue }
            guard let rawTitle = stringValue(info["track"])?.trimmingCharacters(in: .whitespacesAndNewlines),
                  !rawTitle.isEmpty else { continue }
            let rawArtist = stringValue(info["artistName"])?.trimmingCharacters(in: .whitespacesAndNewlines) ?? ""
            let artist = rawArtist.isEmpty ? zaycevSourceName : rawArtist
            let webp = stringValue(info["imageWebp"]) ?? ""
            let jpg = stringValue(info["imageJpg"]) ?? ""
            let artwork = !webp.isEmpty ? webp : jpg
            let duration = ArchiveParser.parseDurationMs(stringValue(info["duration"]))
            result.append(ZaycevTrackInfo(id: id, title: rawTitle, artist: artist, durationMs: duration, artworkUrl: artwork))
            if result.count >= limit { break }
        }
        return result
    }

    public static func parseZaycevPagesCount(json: String) -> Int {
        guard let root = jsonObject(json) as? [String: Any] else { return 1 }
        return intValue(root["pagesCount"]) ?? 1
    }

    public static func parseZaycevPlayHashes(json: String) -> [Int64: String] {
        guard let root = jsonObject(json) as? [String: Any], let tracks = root["tracks"] as? [[String: Any]] else {
            return [:]
        }
        var result: [Int64: String] = [:]
        for obj in tracks {
            guard let id = int64Value(obj["id"]),
                  let streaming = stringValue(obj["streaming"]), !streaming.isEmpty else { continue }
            result[id] = streaming
        }
        return result
    }

    public static func parseZaycevPlayUrl(json: String) -> String? {
        guard let root = jsonObject(json) as? [String: Any],
              let url = stringValue(root["url"]), url.lowercased().hasPrefix("http") else { return nil }
        return url
    }

    public static func buildZaycevTrack(
        info: ZaycevTrackInfo,
        streamUrl: String,
        playToken: String?
    ) -> Track {
        Track(
            id: "zaycev_\(info.id)",
            title: info.title,
            artist: info.artist,
            album: zaycevSourceName,
            identifier: "zaycev_\(info.id)",
            fileName: "\(info.id).mp3",
            streamUrl: streamUrl,
            pageUrl: "https://zaycev.net/",
            artworkUrl: info.artworkUrl,
            durationMs: info.durationMs,
            licenseUrl: nil,
            source: zaycevSourceName,
            categoryId: nil
        )
    }

    // MARK: - Hitmo.net

    public static func parseHitmoTracks(html: String, limit: Int = 100) -> [Track] {
        let decoded = html.replacingOccurrences(of: "\\\"", with: "\"")
        let pattern = #"\"id\":(\d+),\"artist\":\"([^\"]*)\",\"title\":\"([^\"]*)\",\"version\":\"([^\"]*)\",\"duration\":(\d+),[^{}]*?\"play\":\"(https://p[0-9]+\.hitmo\.net/[^\"]+)\""#
        guard let regex = try? NSRegularExpression(pattern: pattern, options: [.dotMatchesLineSeparators]) else {
            return []
        }
        let nsDecoded = decoded as NSString
        var seen = Set<String>()
        var result: [Track] = []
        let matches = regex.matches(in: decoded, options: [], range: NSRange(location: 0, length: nsDecoded.length))
        for match in matches {
            let id = nsDecoded.substring(with: match.range(at: 1))
            if !seen.insert(id).inserted { continue }
            let artist = decodeJSONString(nsDecoded.substring(with: match.range(at: 2)))
            let rawTitle = decodeJSONString(nsDecoded.substring(with: match.range(at: 3)))
            let version = decodeJSONString(nsDecoded.substring(with: match.range(at: 4)))
            let duration = Double(nsDecoded.substring(with: match.range(at: 5))) ?? 0
            let playUrl = nsDecoded.substring(with: match.range(at: 6))
            let tailStart = match.range.location + match.range.length
            let tailLength = min(2500, max(0, nsDecoded.length - tailStart))
            let tail = nsDecoded.substring(with: NSRange(location: tailStart, length: tailLength))
            let image = firstRegexMatch(#"\"imageUrl\":\"(https://s[0-9]+\.hitmo\.net/[^\"]+)\""#, tail)?.dropFirst().first ?? ""
            let title = hitmoDisplayTitle(rawTitle, version)
            result.append(Track(
                id: "hitmo_\(id)",
                title: htmlUnescape(title).trimmingCharacters(in: .whitespacesAndNewlines).isEmpty
                    ? "Track \(id)" : htmlUnescape(title).trimmingCharacters(in: .whitespacesAndNewlines),
                artist: htmlUnescape(artist.isEmpty ? hitmoSourceName : artist).trimmingCharacters(in: .whitespacesAndNewlines),
                album: hitmoSourceName,
                identifier: "hitmo_\(id)",
                fileName: "\(id).mp3",
                streamUrl: playUrl,
                pageUrl: "https://music.hitmo.net/track/\(id)",
                artworkUrl: image,
                durationMs: duration > 0 ? duration * 1000.0 : nil,
                licenseUrl: nil,
                source: hitmoSourceName,
                categoryId: nil
            ))
            if result.count >= limit { break }
        }
        return result
    }

    public static func buildHitmoSearchActionBody(query: String, page: Int, pageSize: Int) -> String {
        let escaped = jsonEncodedString(query)
        return "[{\"params\":{\"query\":\(escaped),\"limit\":\(pageSize),\"page\":\(page)}},{\"next\":{\"tags\":[\"api\",\"search\"]}}]"
    }

    private static func jsonEncodedString(_ value: String) -> String {
        if let data = try? JSONSerialization.data(withJSONObject: [value], options: []),
           let array = String(data: data, encoding: .utf8), array.count >= 2 {
            return String(array.dropFirst().dropLast())
        }
        return "\"\(value.replacingOccurrences(of: "\"", with: "\\\""))\""
    }

    public static func parseHitmoSearchActionResponse(text: String, limit: Int = 100) -> HitmoSearchActionPage? {
        let lines = text.components(separatedBy: .newlines)
        guard let start = lines.firstIndex(where: { $0.hasPrefix("1:") }) else { return nil }
        let head = String(lines[start].dropFirst(2))
        // Real RSC payloads keep the record on one line; tolerate pretty-printed payloads by
        // falling back to the remaining text when the single line is not complete JSON.
        var root = jsonObject(head) as? [String: Any]
        if root == nil {
            let joined = ([head] + Array(lines[(start + 1)...])).joined(separator: "\n")
            root = jsonObject(joined) as? [String: Any]
        }
        guard let root = root, let items = root["items"] as? [[String: Any]] else { return nil }
        var tracks: [Track] = []
        for obj in items {
            guard let track = hitmoActionTrack(obj) else { continue }
            tracks.append(track)
            if tracks.count >= limit { break }
        }
        let pagination = root["paginationInfo"] as? [String: Any]
        let page = intValue(pagination?["page"]) ?? 1
        let lastPage = intValue(pagination?["lastPage"]) ?? page
        let totalItems = intValue(pagination?["totalItems"]) ?? tracks.count
        return HitmoSearchActionPage(tracks: tracks, page: page, lastPage: lastPage, totalItems: totalItems)
    }

    private static func hitmoActionTrack(_ obj: [String: Any]) -> Track? {
        let id = stringValue(obj["id"]).flatMap { $0.isEmpty ? nil : $0 }
            ?? stringValue(obj["fileId"]).flatMap { $0.isEmpty ? nil : $0 }
        guard let id = id else { return nil }
        let rawArtist = stringValue(obj["artist"]) ?? ""
        let artist = rawArtist.isEmpty ? hitmoSourceName : rawArtist
        let rawTitle = stringValue(obj["title"]).flatMap { $0.isEmpty ? nil : $0 } ?? "Track \(id)"
        let version = stringValue(obj["version"]) ?? ""
        let title = hitmoDisplayTitle(rawTitle, version)
        let durationNumber = obj["duration"] as? NSNumber
        let durationMs = durationNumber.map { $0.doubleValue * 1000.0 }
        guard let playUrl = stringValue(obj["play"]), playUrl.lowercased().hasPrefix("http") else { return nil }
        let image = stringValue((obj["imageInfo"] as? [String: Any])?["imageUrl"]) ?? ""
        return Track(
            id: "hitmo_\(id)",
            title: htmlUnescape(title).trimmingCharacters(in: .whitespacesAndNewlines),
            artist: htmlUnescape(artist).trimmingCharacters(in: .whitespacesAndNewlines),
            album: hitmoSourceName,
            identifier: "hitmo_\(id)",
            fileName: "\(id).mp3",
            streamUrl: playUrl,
            pageUrl: "https://music.hitmo.net/track/\(id)",
            artworkUrl: image,
            durationMs: durationMs,
            licenseUrl: nil,
            source: hitmoSourceName,
            categoryId: nil
        )
    }

    // MARK: - Hitmos.fm

    public static func parseHitmosTracks(html: String, limit: Int = 200) -> [Track] {
        let decoded = html.replacingOccurrences(of: "\\\"", with: "\"")
        let pattern = #"\"id\":(\d+),\"title\":\"([^\"]*)\",\"artist\":\"([^\"]*)\",\"duration\":(\d+),\"play\":\"(https://pl[0-9]+\.hitmos\.fm/[^\"]+)\",\"download\":\"[^\"]*\",\"image\":(?:\"([^\"]*)\"|null)"#
        let groups = regexMatches(pattern, decoded)
        var seen = Set<String>()
        var result: [Track] = []
        for g in groups {
            let id = g[1]
            if !seen.insert(id).inserted { continue }
            let rawTitle = decodeJSONString(g[2]).trimmingCharacters(in: .whitespacesAndNewlines)
            let rawArtist = decodeJSONString(g[3]).trimmingCharacters(in: .whitespacesAndNewlines)
            let duration = Double(g[4]) ?? 0
            let playUrl = g[5]
            let image = decodeJSONString(g[6])
            result.append(Track(
                id: "hitmos_\(id)",
                title: htmlUnescape(rawTitle.isEmpty ? "Track \(id)" : rawTitle),
                artist: htmlUnescape(rawArtist.isEmpty ? hitmosSourceName : rawArtist),
                album: hitmosSourceName,
                identifier: "hitmos_\(id)",
                fileName: "\(id).mp3",
                streamUrl: playUrl,
                pageUrl: "https://i.hitmos.fm/",
                artworkUrl: image,
                durationMs: duration > 0 ? duration * 1000.0 : nil,
                licenseUrl: nil,
                source: hitmosSourceName,
                categoryId: nil
            ))
            if result.count >= limit { break }
        }
        return result
    }

    // MARK: - radio-vibe.com

    public static func parseRadioStations(html: String, limit: Int = 200) -> [Track] {
        var result: [Track] = []
        var seen = Set<String>()
        let rows = regexMatches(#"<tr\b[^>]*>(.*?)</tr>"#, html)
        for g in rows {
            let row = g[1]
            guard let buttonGroups = firstRegexMatch(#"<button[^>]*data-station-id="(\d+)"[^>]*>"#, row) else { continue }
            let button = buttonGroups[0]
            let id = buttonGroups[1]
            if !seen.insert(id).inserted { continue }
            func attr(_ name: String) -> String? {
                firstRegexMatch("\(name)=\"([^\"]*)\"", button)?.dropFirst().first
            }
            guard let streamRaw = attr("data-station-url").flatMap({ $0.isEmpty ? nil : $0 })
                    ?? attr("data-station-url-fallback").flatMap({ $0.isEmpty ? nil : $0 })
            else { continue }
            let rawName = attr("data-station-name").flatMap { $0.isEmpty ? nil : $0 }
                ?? firstRegexMatch(#"class="station-link"[^>]*>\s*([^<]+?)\s*</a>"#, row)?.dropFirst().first?.trimmingCharacters(in: .whitespacesAndNewlines)
                ?? "Radio \(id)"
            let name = htmlUnescape(rawName.trimmingCharacters(in: .whitespacesAndNewlines))
            let country = firstRegexMatch(#"class="country-link"[^>]*>\s*([^<]+?)\s*</a>"#, row)?.dropFirst().first?.trimmingCharacters(in: .whitespacesAndNewlines) ?? ""
            let genres = regexMatches(#"class="genre-link"[^>]*>\s*([^<]+?)\s*</a>"#, row)
                .map { htmlUnescape($0[1].trimmingCharacters(in: .whitespacesAndNewlines)) }
                .filter { !$0.isEmpty }
            let bitrate = firstRegexMatch(#"class="badge badge-info"[^>]*>\s*([^<]+?)\s*</span>"#, row)?.dropFirst().first?.trimmingCharacters(in: .whitespacesAndNewlines) ?? ""
            let logo = firstRegexMatch(#"<img[^>]+class="station-logo"[^>]*\bsrc="([^"]+)""#, row)?.dropFirst().first.map { htmlUnescape($0) }
            let artwork: String
            if let logo = logo, !logo.isEmpty {
                if logo.lowercased().hasPrefix("http") {
                    artwork = logo
                } else {
                    artwork = "https://radio-vibe.com\(logo.hasPrefix("/") ? "" : "/")\(logo)"
                }
            } else {
                artwork = ""
            }
            var artistParts: [String] = []
            if !country.isEmpty { artistParts.append(htmlUnescape(country)) }
            if !genres.isEmpty { artistParts.append(genres.prefix(2).joined(separator: ", ")) }
            if !bitrate.isEmpty { artistParts.append(htmlUnescape(bitrate)) }
            let artist = artistParts.isEmpty ? "Internet Radio" : artistParts.joined(separator: " · ")
            result.append(Track(
                id: "radio_\(id)",
                title: name,
                artist: artist,
                album: "Radio-Vibe.com",
                identifier: "radio_\(id)",
                fileName: "",
                streamUrl: htmlUnescape(streamRaw),
                pageUrl: "https://radio-vibe.com/station/\(id)",
                artworkUrl: artwork,
                durationMs: nil,
                licenseUrl: nil,
                source: "Radio-Vibe.com",
                categoryId: nil
            ))
            if result.count >= limit { break }
        }
        return result
    }

    public static func parseRadioGenres(html: String, limit: Int = 400) -> [RadioCard] {
        var result: [RadioCard] = []
        var seen = Set<String>()
        let pattern = #"<a href="/genres/([^"/]+)" class="genre-grid-item"[^>]*>(.*?)</a>"#
        for g in regexMatches(pattern, html) {
            let slug = g[1]
            if !seen.insert(slug).inserted { continue }
            let body = g[2]
            guard let nameRaw = firstRegexMatch(#"class="genre-grid-name"[^>]*>([^<]+)<"#, body)?.dropFirst().first else { continue }
            let name = htmlUnescape(nameRaw.trimmingCharacters(in: .whitespacesAndNewlines))
            let count = firstRegexMatch(#"class="badge badge-info"[^>]*>([^<]+)<"#, body)?.dropFirst().first?.trimmingCharacters(in: .whitespacesAndNewlines)
            result.append(RadioCard(
                id: "rv:genre:\(slug)",
                title: name,
                subtitle: count,
                imageUrl: nil,
                targetRef: "genre:\(slug)",
                kind: "genre"
            ))
            if result.count >= limit { break }
        }
        return result
    }

    public static func parseRadioCountries(html: String, limit: Int = 400) -> [RadioCard] {
        var result: [RadioCard] = []
        var seen = Set<String>()
        let pattern = #"<a href="/countries/([^"/]+)" class="country-grid-item"[^>]*>(.*?)</a>"#
        for g in regexMatches(pattern, html) {
            let slug = g[1]
            if !seen.insert(slug).inserted { continue }
            let body = g[2]
            guard let nameRaw = firstRegexMatch(#"class="country-grid-name"[^>]*>([^<]+)<"#, body)?.dropFirst().first else { continue }
            let name = htmlUnescape(nameRaw.trimmingCharacters(in: .whitespacesAndNewlines))
            let count = firstRegexMatch(#"class="badge badge-info"[^>]*>([^<]+)<"#, body)?.dropFirst().first?.trimmingCharacters(in: .whitespacesAndNewlines)
            let flag: String?
            if let path = firstRegexMatch(#"\bsrc="([^"]+)""#, body)?.dropFirst().first {
                flag = path.hasPrefix("http") ? path : "https://radio-vibe.com\(path.hasPrefix("/") ? "" : "/")\(path)"
            } else {
                flag = nil
            }
            result.append(RadioCard(
                id: "rv:country:\(slug)",
                title: name,
                subtitle: count,
                imageUrl: flag,
                targetRef: "country:\(slug)",
                kind: "country"
            ))
            if result.count >= limit { break }
        }
        return result
    }
}
