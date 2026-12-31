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
) {
    ZAYCEV(
        key = "zaycev",
        displayName = "Zaycev.net",
        labelRes = R.string.source_zaycev,
        descriptionRes = R.string.source_zaycev_desc,
    ),
    HITMO(
        key = "hitmo",
        displayName = "Hitmo.net",
        labelRes = R.string.source_hitmo,
        descriptionRes = R.string.source_hitmo_desc,
    ),
    HITMOS(
        key = "hitmos",
        displayName = "Hitmos.fm",
        labelRes = R.string.source_hitmos,
        descriptionRes = R.string.source_hitmos_desc,
    );

    companion object {
        fun fromKey(key: String?): ExternalSource? = entries.firstOrNull { it.key == key }
        fun fromDisplayName(name: String?): ExternalSource? = entries.firstOrNull { it.displayName == name }
    }
}
