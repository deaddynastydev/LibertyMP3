import Foundation

/// Parsing and URL helpers for the public Internet Archive APIs. Pure Foundation, unit-testable.
public enum ArchiveParser {
    public static let archiveBase = "https://archive.org"

    private struct FileCandidate {
        let index: Int
        let json: [String: Any]
        let name: String
        let baseKey: String
        let rank: Int
    }

    public static func parseSearch(_ body: String) -> [ArchiveItem] {
        guard let data = body.data(using: .utf8),
              let root = try? JSONSerialization.jsonObject(with: data) as? [String: Any],
              let response = root["response"] as? [String: Any],
              let docs = response["docs"] as? [[String: Any]]
        else { return [] }
        return docs.compactMap { obj in
            guard let identifier = flexibleString(obj["identifier"]) else { return nil }
            return ArchiveItem(
                identifier: identifier,
                title: flexibleString(obj["title"]) ?? identifier,
                creator: flexibleString(obj["creator"]),
                year: flexibleString(obj["year"]),
                downloads: flexibleString(obj["downloads"]).flatMap { Int64($0) }
            )
        }
    }

    public static func parseTracks(item: ArchiveItem, metadataJson: String, limit: Int = 4) -> [Track] {
        guard let data = metadataJson.data(using: .utf8),
              let root = try? JSONSerialization.jsonObject(with: data) as? [String: Any],
              let files = root["files"] as? [[String: Any]]
        else { return [] }
        let metadata = root["metadata"] as? [String: Any]

        let itemTitle = nonBlank(flexibleString(metadata?["title"])) ?? item.title
        let itemCreator = nonBlank(flexibleString(metadata?["creator"])) ?? item.creator
        let metadataLicense = flexibleString(metadata?["licenseurl"]).flatMap { value -> String? in
            value.lowercased().hasPrefix("http") ? value : nil
        }

        var candidates: [FileCandidate] = []
        for (index, file) in files.enumerated() {
            if let priv = flexibleString(file["private"]), priv.lowercased() == "true" { continue }
            guard let name = nonBlank(flexibleString(file["name"])) else { continue }
            if name.hasPrefix("__") || name.lowercased().hasSuffix(".zip") { continue }
            let format = flexibleString(file["format"]) ?? ""
            guard let rank = audioRank(format) else { continue }
            let last = name.components(separatedBy: "/").last ?? name
            let baseKey = (last.components(separatedBy: ".").dropLast().joined(separator: ".")).lowercased()
            if baseKey.isEmpty { continue }
            candidates.append(FileCandidate(index: index, json: file, name: name, baseKey: baseKey, rank: rank))
        }

        // Choose the best (lowest rank) format for each logical track, keeping the album order.
        var bestPerTrack: [String: FileCandidate] = [:]
        var order: [String] = []
        for candidate in candidates.sorted(by: { ($0.index, $0.rank) < ($1.index, $1.rank) }) {
            if let existing = bestPerTrack[candidate.baseKey] {
                if candidate.rank < existing.rank {
                    bestPerTrack[candidate.baseKey] = candidate
                }
            } else {
                bestPerTrack[candidate.baseKey] = candidate
                order.append(candidate.baseKey)
            }
        }

        let ordered = order.compactMap { bestPerTrack[$0] }.sorted { $0.index < $1.index }.prefix(limit)
        return ordered.map { candidate in
            let file = candidate.json
            let last = candidate.name.components(separatedBy: "/").last ?? candidate.name
            let displayName = last.components(separatedBy: ".").dropLast().joined(separator: ".")
            let fileTitle = nonBlank(flexibleString(file["title"]))
            let title = fileTitle ?? cleanFileName(displayName)
            let artist = nonBlank(flexibleString(file["artist"]))
                ?? nonBlank(flexibleString(file["creator"]))
                ?? itemCreator
                ?? "Internet Archive"
            let fileLicense = flexibleString(file["licenseurl"]).flatMap { value -> String? in
                value.lowercased().hasPrefix("http") ? value : nil
            }
            return Track(
                id: "\(item.identifier)/\(candidate.name)",
                title: (fileTitle == nil && title.isEmpty ? itemTitle : title).trimmingCharacters(in: .whitespacesAndNewlines),
                artist: artist.trimmingCharacters(in: .whitespacesAndNewlines),
                album: itemTitle.trimmingCharacters(in: .whitespacesAndNewlines),
                identifier: item.identifier,
                fileName: candidate.name,
                streamUrl: buildStreamUrl(identifier: item.identifier, fileName: candidate.name),
                pageUrl: buildPageUrl(identifier: item.identifier),
                artworkUrl: buildArtworkUrl(identifier: item.identifier),
                durationMs: parseDurationMs(flexibleString(file["length"])),
                licenseUrl: fileLicense ?? metadataLicense,
                source: "Internet Archive",
                categoryId: nil
            )
        }
    }

    public static func parseDurationMs(_ raw: String?) -> Double? {
        guard let text = raw?.trimmingCharacters(in: .whitespacesAndNewlines), !text.isEmpty else { return nil }
        if text.contains(":") {
            let parts = text.components(separatedBy: ":").map { $0.trimmingCharacters(in: .whitespaces) }
            var seconds = 0.0
            for part in parts {
                guard let value = Double(part), !value.isNaN, value >= 0 else { return nil }
                seconds = seconds * 60.0 + value
            }
            return (seconds * 1000.0).rounded()
        }
        guard let seconds = Double(text), !seconds.isNaN, seconds >= 0 else { return nil }
        return (seconds * 1000.0).rounded()
    }

    public static func buildStreamUrl(identifier: String, fileName: String) -> String {
        let encodedPath = fileName.components(separatedBy: "/")
            .map { encodeSegment($0) }
            .joined(separator: "/")
        return "\(archiveBase)/download/\(encodeSegment(identifier))/\(encodedPath)"
    }

    public static func buildPageUrl(identifier: String) -> String {
        "\(archiveBase)/details/\(encodeSegment(identifier))"
    }

    public static func buildArtworkUrl(identifier: String) -> String {
        "\(archiveBase)/services/img/\(encodeSegment(identifier))"
    }

    private static let segmentAllowed = CharacterSet(charactersIn:
        "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-._~"
    )

    public static func encodeSegment(_ value: String) -> String {
        value.addingPercentEncoding(withAllowedCharacters: segmentAllowed) ?? value
    }

    private static func audioRank(_ format: String) -> Int? {
        let f = format.lowercased()
        if f.contains("mp3") && !f.contains("zip") { return 0 }
        if f.contains("ogg") || f.contains("opus") { return 1 }
        if f.contains("flac") { return 2 }
        return nil
    }

    private static func cleanFileName(_ name: String) -> String {
        name.replacingOccurrences(of: "_", with: " ")
            .components(separatedBy: .whitespacesAndNewlines)
            .filter { !$0.isEmpty }
            .joined(separator: " ")
    }

    private static func nonBlank(_ value: String?) -> String? {
        guard let value = value?.trimmingCharacters(in: .whitespacesAndNewlines), !value.isEmpty else { return nil }
        return value
    }

    /// Strings, numbers, arrays (first three joined) and `{name,title}` objects are accepted.
    private static func flexibleString(_ value: Any?) -> String? {
        guard let value = value, !(value is NSNull) else { return nil }
        if let string = value as? String { return string }
        if let number = value as? NSNumber { return number.stringValue }
        if let array = value as? [Any] {
            let parts = array.compactMap { element -> String? in
                if let string = element as? String, !string.isEmpty { return string }
                if let number = element as? NSNumber { return number.stringValue }
                return nil
            }.prefix(3)
            let joined = parts.joined(separator: ", ")
            return joined.isEmpty ? nil : joined
        }
        if let dict = value as? [String: Any] {
            return flexibleString(dict["name"]) ?? flexibleString(dict["title"])
        }
        return nil
    }
}
