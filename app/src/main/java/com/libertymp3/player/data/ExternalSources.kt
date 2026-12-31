package com.libertymp3.player.data

import androidx.annotation.StringRes
import com.libertymp3.player.R

/**
 * Third-party sites whose public pages are used as additional music sources.
 * The user is responsible for how the content of these sites is used.
 */
enum class ExternalSource(
    val key: String,
    val displayName: String,
    @StringRes val labelRes: Int,
    @StringRes val descriptionRes: Int,
    val defaultPanel: ExternalPanel,
) {
    ZAYCEV(
        key = "zaycev",
        displayName = "Zaycev.net",
        labelRes = R.string.source_zaycev,
        descriptionRes = R.string.source_zaycev_desc,
        defaultPanel = ExternalPanel.TOP_CHARTS,
    ),
    HITMO(
        key = "hitmo",
        displayName = "Hitmo.net",
        labelRes = R.string.source_hitmo,
        descriptionRes = R.string.source_hitmo_desc,
        defaultPanel = ExternalPanel.TOP_CHARTS,
    ),
    HITMOS(
        key = "hitmos",
        displayName = "Hitmos.fm",
        labelRes = R.string.source_hitmos,
        descriptionRes = R.string.source_hitmos_desc,
        defaultPanel = ExternalPanel.RATED,
    );

    companion object {
        fun fromKey(key: String?): ExternalSource? = entries.firstOrNull { it.key == key }
        fun fromDisplayName(name: String?): ExternalSource? = entries.firstOrNull { it.displayName == name }
    }
}

/** Selectable panels/sections shown on the external source screen. */
enum class ExternalPanel(val key: String, @StringRes val labelRes: Int) {
    GENRES("genres", R.string.panel_genres),
    TOP_CHARTS("top_charts", R.string.panel_top_charts),
    RATED("rated", R.string.panel_rated),
    COLLECTIONS("collections", R.string.panel_collections),
    ALBUMS("albums", R.string.panel_albums),
    ARTISTS("artists", R.string.panel_artists),
    NEW_RELEASES("new", R.string.panel_new),
}

enum class ExternalCardKind {
    GENRE, COLLECTION, ALBUM, ARTIST, CHART, COUNTRY,
}

data class ExternalCard(
    val id: String,
    val title: String,
    val subtitle: String? = null,
    val imageUrl: String? = null,
    val targetRef: String,
    val kind: ExternalCardKind,
    /** Optional number of tracks behind the card (shown as a localized "N tracks" hint). */
    val count: Int? = null,
)

data class ExternalPage(
    val tracks: List<Track> = emptyList(),
    val cards: List<ExternalCard> = emptyList(),
    val hasMore: Boolean = false,
    val nextPage: Int = 2,
)

/** A user-added music site (shown to the right of the built-in sources). */
data class CustomSource(
    val id: String,
    val name: String,
    val url: String,
)
