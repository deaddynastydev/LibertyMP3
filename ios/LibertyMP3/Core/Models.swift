import Foundation

/// A playable track resolved from the Internet Archive or a third-party catalogue.
public struct Track: Identifiable, Codable, Equatable, Hashable {
    public let id: String
    public let title: String
    public let artist: String
    public let album: String
    public let identifier: String
    public let fileName: String
    public let streamUrl: String
    public let pageUrl: String
    public let artworkUrl: String
    public let durationMs: Double?
    public let licenseUrl: String?
    public let source: String
    public let categoryId: String?

    public init(
        id: String,
        title: String,
        artist: String,
        album: String,
        identifier: String,
        fileName: String,
        streamUrl: String,
        pageUrl: String,
        artworkUrl: String,
        durationMs: Double? = nil,
        licenseUrl: String? = nil,
        source: String = "Internet Archive",
        categoryId: String? = nil
    ) {
        self.id = id
        self.title = title
        self.artist = artist
        self.album = album
        self.identifier = identifier
        self.fileName = fileName
        self.streamUrl = streamUrl
        self.pageUrl = pageUrl
        self.artworkUrl = artworkUrl
        self.durationMs = durationMs
        self.licenseUrl = licenseUrl
        self.source = source
        self.categoryId = categoryId
    }

    public func withCategory(_ categoryId: String?) -> Track {
        Track(
            id: id, title: title, artist: artist, album: album, identifier: identifier,
            fileName: fileName, streamUrl: streamUrl, pageUrl: pageUrl, artworkUrl: artworkUrl,
            durationMs: durationMs, licenseUrl: licenseUrl, source: source, categoryId: categoryId
        )
    }

    public var isThirdParty: Bool {
        let hasCategory = !(categoryId ?? "").trimmingCharacters(in: .whitespacesAndNewlines).isEmpty
        let isArchive = source.caseInsensitiveCompare("Internet Archive") == .orderedSame
        return !hasCategory && !source.isEmpty && !isArchive
    }

    public var durationText: String? {
        guard let ms = durationMs, ms > 0 else { return nil }
        let totalSeconds = Int((ms / 1000.0).rounded())
        let hours = totalSeconds / 3600
        let minutes = (totalSeconds % 3600) / 60
        let seconds = totalSeconds % 60
        if hours > 0 {
            return String(format: "%d:%02d:%02d", hours, minutes, seconds)
        }
        return String(format: "%d:%02d", minutes, seconds)
    }
}

public struct FeedCategory: Identifiable, Codable, Equatable, Hashable {
    public let id: String
    public let labelKey: String
    public let query: String
    public let sort: String

    public init(id: String, labelKey: String, query: String, sort: String = "downloads desc") {
        self.id = id
        self.labelKey = labelKey
        self.query = query
        self.sort = sort
    }
}

public struct ArchiveItem: Codable, Equatable {
    public let identifier: String
    public let title: String
    public let creator: String?
    public let year: String?
    public let downloads: Int64?

    public init(identifier: String, title: String, creator: String?, year: String?, downloads: Int64?) {
        self.identifier = identifier
        self.title = title
        self.creator = creator
        self.year = year
        self.downloads = downloads
    }
}

/// Curated Internet Archive searches. Mirrors the Android FeedCatalog.
public enum FeedCatalog {
    private static let audioCollections =
        "collection:(netlabels OR 78rpm OR audio_music OR opensource_audio)"
    private static let excludeNoise =
        "NOT identifier:ird059 AND NOT identifier:333OfCourseThePersonalityIsGone"

    private static func genre(_ subject: String) -> String {
        "mediatype:audio AND (\(subject)) AND \(audioCollections) AND \(excludeNoise)"
    }

    public static let categories: [FeedCategory] = [
        FeedCategory(
            id: "featured",
            labelKey: "category_featured",
            query: "collection:netlabels AND mediatype:audio AND NOT identifier:ird059"
        ),
        FeedCategory(
            id: "live",
            labelKey: "category_live",
            query: "collection:etree AND mediatype:etree"
        ),
        FeedCategory(
            id: "vintage",
            labelKey: "category_vintage",
            query: "collection:78rpm AND mediatype:audio AND \(excludeNoise)"
        ),
        FeedCategory(id: "jazz", labelKey: "category_jazz", query: genre("subject:\"jazz\"")),
        FeedCategory(id: "electronic", labelKey: "category_electronic", query: genre("subject:\"electronic\"")),
        FeedCategory(id: "classical", labelKey: "category_classical", query: genre("subject:\"classical\"")),
        FeedCategory(
            id: "ambient",
            labelKey: "category_ambient",
            query: genre("subject:\"ambient\" OR subject:\"chillout\" OR subject:\"downtempo\"")
        ),
        FeedCategory(id: "rock", labelKey: "category_rock", query: genre("subject:\"rock\"")),
        FeedCategory(id: "blues", labelKey: "category_blues", query: genre("subject:\"blues\"")),
        FeedCategory(id: "folk", labelKey: "category_folk", query: genre("subject:\"folk\"")),
        FeedCategory(
            id: "hiphop",
            labelKey: "category_hiphop",
            query: genre("subject:\"hip-hop\" OR subject:\"hip hop\" OR subject:\"rap\"")
        ),
        FeedCategory(id: "pop", labelKey: "category_pop", query: genre("subject:\"pop\"")),
        FeedCategory(
            id: "soul",
            labelKey: "category_soul",
            query: genre("subject:\"soul\" OR subject:\"neo soul\"")
        ),
        FeedCategory(
            id: "funk",
            labelKey: "category_funk",
            query: genre("subject:\"funk\" OR subject:\"disco\" OR subject:\"boogie\"")
        ),
        FeedCategory(
            id: "reggae",
            labelKey: "category_reggae",
            query: genre("subject:\"reggae\" OR subject:\"dub\" OR subject:\"ska\"")
        ),
        FeedCategory(
            id: "metal",
            labelKey: "category_metal",
            query: genre("subject:\"metal\" OR subject:\"heavy metal\" OR subject:\"hardcore\"")
        ),
        FeedCategory(id: "punk", labelKey: "category_punk", query: genre("subject:\"punk\"")),
        FeedCategory(
            id: "indie",
            labelKey: "category_indie",
            query: genre("subject:\"indie\" OR subject:\"alternative\" OR subject:\"shoegaze\"")
        ),
        FeedCategory(
            id: "country",
            labelKey: "category_country",
            query: genre("subject:\"country\" OR subject:\"bluegrass\" OR subject:\"americana\"")
        ),
        FeedCategory(
            id: "latin",
            labelKey: "category_latin",
            query: genre("subject:\"latin\" OR subject:\"salsa\" OR subject:\"bossa nova\" OR subject:\"cumbia\"")
        ),
        FeedCategory(
            id: "lofi",
            labelKey: "category_lofi",
            query: genre("subject:\"lo-fi\" OR subject:\"lofi\" OR subject:\"chillout\" OR subject:\"downtempo\"")
        ),
        FeedCategory(
            id: "soundtrack",
            labelKey: "category_soundtrack",
            query: genre("subject:\"soundtrack\" OR subject:\"score\" OR subject:\"film music\"")
        ),
        FeedCategory(
            id: "gospel",
            labelKey: "category_gospel",
            query: genre("subject:\"gospel\" OR subject:\"spiritual\" OR subject:\"worship\"")
        ),
        FeedCategory(
            id: "instrumental",
            labelKey: "category_instrumental",
            query: genre("subject:\"instrumental\" OR subject:\"piano\" OR subject:\"guitar\"")
        )
    ]

    public static var defaultCategory: FeedCategory { categories[0] }

    public static let recommendationCategoryIds: [String] = [
        "featured", "jazz", "electronic", "rock", "blues", "classical", "ambient",
        "folk", "hiphop", "soul", "funk", "reggae", "latin", "lofi", "soundtrack"
    ]

    public static func category(byId id: String?) -> FeedCategory? {
        guard let id = id else { return nil }
        return categories.first { $0.id == id }
    }
}

/// A radio catalog entry (genre or country) from radio-vibe.com.
public struct RadioCard: Identifiable, Codable, Equatable, Hashable {
    public let id: String
    public let title: String
    public let subtitle: String?
    public let imageUrl: String?
    public let targetRef: String
    public let kind: String

    public init(id: String, title: String, subtitle: String?, imageUrl: String?, targetRef: String, kind: String) {
        self.id = id
        self.title = title
        self.subtitle = subtitle
        self.imageUrl = imageUrl
        self.targetRef = targetRef
        self.kind = kind
    }
}
