package com.libertymp3.player.data

/** High level type of a page discovered on a user-added music site. */
enum class SiteSectionKind {
    GENRE,
    ARTIST,
    ALBUM,
    COLLECTION,
    CHART,
    RATED,
    NEW,
    CATALOG,
    OTHER,
}

/** A track extracted from a custom site together with the metadata used to build panels. */
data class SiteTrack(
    val track: Track,
    val genres: List<String> = emptyList(),
    val artistName: String = track.artist,
    val albumName: String? = null,
    val dateMs: Long? = null,
    val score: Double = 0.0,
    val rank: Int = Int.MAX_VALUE,
    val trackUrl: String? = null,
) {
    val key: String get() = track.streamUrl
}

/** A card (genre, artist, album, collection) discovered on a custom site or synthesized locally. */
data class SiteCard(
    val title: String,
    val kind: ExternalCardKind,
    val url: String? = null,
    val filterRef: String? = null,
    val subtitle: String? = null,
    val imageUrl: String? = null,
    val count: Int? = null,
)

/** A navigation link found on a site page. */
data class SiteLink(
    val url: String,
    val title: String,
    val kind: SiteSectionKind,
    val hasImage: Boolean = false,
    val imageUrl: String? = null,
)

/** Site search form description: [urlTemplate] contains `{query}`. */
data class SiteSearch(
    val urlTemplate: String,
    val pageParam: String? = null,
)

/** Normalized result of parsing any custom-site document (HTML, RSS/Atom feed or JSON). */
data class ParsedPage(
    val title: String? = null,
    val cards: List<SiteCard> = emptyList(),
    val tracks: List<SiteTrack> = emptyList(),
    val links: List<SiteLink> = emptyList(),
    val nextUrl: String? = null,
    val search: SiteSearch? = null,
    val feedLinks: List<String> = emptyList(),
    val isFeed: Boolean = false,
    val albumTitle: String? = null,
    val artistName: String? = null,
    val imageUrl: String? = null,
    val dateMs: Long? = null,
    val genres: List<String> = emptyList(),
)

/** Signals that a custom site cannot expose its audio for in-app playback and should open in WebView. */
class CustomWebFallbackException(val finalUrl: String) : Exception("WebView fallback required")
