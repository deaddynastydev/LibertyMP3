package com.libertymp3.player.data

import androidx.annotation.StringRes
import com.libertymp3.player.R

/**
 * A single streamable track resolved from the Internet Archive.
 */
data class Track(
    val id: String,
    val title: String,
    val artist: String,
    val album: String,
    val identifier: String,
    val fileName: String,
    val streamUrl: String,
    val pageUrl: String,
    val artworkUrl: String,
    val durationMs: Long? = null,
    val licenseUrl: String? = null,
    val source: String = "Internet Archive",
    val categoryId: String? = null,
    /** Opaque playback token for sources whose stream URL must be resolved on demand. */
    val playToken: String? = null,
)

data class FeedCategory(
    val id: String,
    @StringRes val labelRes: Int,
    val query: String,
    val sort: String = "downloads desc",
)

data class ArchiveItem(
    val identifier: String,
    val title: String,
    val creator: String?,
    val year: String?,
    val downloads: Long?,
)

/**
 * Curated Internet Archive searches. Everything here is free to stream:
 * Creative Commons netlabels, the Live Music Archive and public-domain 78 rpm records.
 */
object FeedCatalog {
    private const val AUDIO_COLLECTIONS =
        "collection:(netlabels OR 78rpm OR audio_music OR opensource_audio)"
    private const val EXCLUDE_NOISE =
        "NOT identifier:ird059 AND NOT identifier:333OfCourseThePersonalityIsGone"

    private fun genre(subjectQuery: String): String =
        "mediatype:audio AND ($subjectQuery) AND $AUDIO_COLLECTIONS AND $EXCLUDE_NOISE"

    val categories: List<FeedCategory> = listOf(
        FeedCategory(
            id = "featured",
            labelRes = R.string.category_featured,
            query = "collection:netlabels AND mediatype:audio AND NOT identifier:ird059",
        ),
        FeedCategory(
            id = "live",
            labelRes = R.string.category_live,
            query = "collection:etree AND mediatype:etree",
        ),
        FeedCategory(
            id = "vintage",
            labelRes = R.string.category_vintage,
            query = "collection:78rpm AND mediatype:audio AND $EXCLUDE_NOISE",
        ),
        FeedCategory(id = "jazz", labelRes = R.string.category_jazz, query = genre("subject:\"jazz\"")),
        FeedCategory(id = "electronic", labelRes = R.string.category_electronic, query = genre("subject:\"electronic\"")),
        FeedCategory(id = "classical", labelRes = R.string.category_classical, query = genre("subject:\"classical\"")),
        FeedCategory(
            id = "ambient",
            labelRes = R.string.category_ambient,
            query = genre("subject:\"ambient\" OR subject:\"chillout\" OR subject:\"downtempo\""),
        ),
        FeedCategory(id = "rock", labelRes = R.string.category_rock, query = genre("subject:\"rock\"")),
        FeedCategory(id = "blues", labelRes = R.string.category_blues, query = genre("subject:\"blues\"")),
        FeedCategory(id = "folk", labelRes = R.string.category_folk, query = genre("subject:\"folk\"")),
        FeedCategory(
            id = "hiphop",
            labelRes = R.string.category_hiphop,
            query = genre("subject:\"hip-hop\" OR subject:\"hip hop\" OR subject:\"rap\""),
        ),
        FeedCategory(id = "pop", labelRes = R.string.category_pop, query = genre("subject:\"pop\"")),
        FeedCategory(id = "soul", labelRes = R.string.category_soul, query = genre("subject:\"soul\" OR subject:\"neo soul\"")),
        FeedCategory(
            id = "funk",
            labelRes = R.string.category_funk,
            query = genre("subject:\"funk\" OR subject:\"disco\" OR subject:\"boogie\""),
        ),
        FeedCategory(
            id = "reggae",
            labelRes = R.string.category_reggae,
            query = genre("subject:\"reggae\" OR subject:\"dub\" OR subject:\"ska\""),
        ),
        FeedCategory(
            id = "metal",
            labelRes = R.string.category_metal,
            query = genre("subject:\"metal\" OR subject:\"heavy metal\" OR subject:\"hardcore\""),
        ),
        FeedCategory(id = "punk", labelRes = R.string.category_punk, query = genre("subject:\"punk\"")),
        FeedCategory(
            id = "indie",
            labelRes = R.string.category_indie,
            query = genre("subject:\"indie\" OR subject:\"alternative\" OR subject:\"shoegaze\""),
        ),
        FeedCategory(
            id = "country",
            labelRes = R.string.category_country,
            query = genre("subject:\"country\" OR subject:\"bluegrass\" OR subject:\"americana\""),
        ),
        FeedCategory(
            id = "latin",
            labelRes = R.string.category_latin,
            query = genre("subject:\"latin\" OR subject:\"salsa\" OR subject:\"bossa nova\" OR subject:\"cumbia\""),
        ),
        FeedCategory(
            id = "lofi",
            labelRes = R.string.category_lofi,
            query = genre("subject:\"lo-fi\" OR subject:\"lofi\" OR subject:\"chillout\" OR subject:\"downtempo\""),
        ),
        FeedCategory(
            id = "soundtrack",
            labelRes = R.string.category_soundtrack,
            query = genre("subject:\"soundtrack\" OR subject:\"score\" OR subject:\"film music\""),
        ),
        FeedCategory(
            id = "gospel",
            labelRes = R.string.category_gospel,
            query = genre("subject:\"gospel\" OR subject:\"spiritual\" OR subject:\"worship\""),
        ),
        FeedCategory(
            id = "instrumental",
            labelRes = R.string.category_instrumental,
            query = genre("subject:\"instrumental\" OR subject:\"piano\" OR subject:\"guitar\""),
        ),
    )

    val defaultCategory: FeedCategory get() = categories.first()

    /** Categories sampled for the personalised recommendation pool. */
    val recommendationCategoryIds: List<String> = listOf(
        "featured", "jazz", "electronic", "rock", "blues", "classical", "ambient",
        "folk", "hiphop", "soul", "funk", "reggae", "latin", "lofi", "soundtrack",
    )

    fun categoryById(id: String?): FeedCategory? = categories.firstOrNull { it.id == id }
}
