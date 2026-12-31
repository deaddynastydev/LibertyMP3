package com.libertymp3.player.data

import androidx.annotation.StringRes
import com.libertymp3.player.R

/**
 * Third-party streaming services that are opened as their official web players inside an
 * embedded WebView. LibertyMP3 does not host their content and does not bypass DRM, logins
 * or paid restrictions: playback availability is defined by each service's own terms.
 */
enum class StreamingService(
    val key: String,
    @StringRes val nameRes: Int,
    @StringRes val descriptionRes: Int,
    val url: String,
    val monogram: String,
    val accentArgb: Long,
) {
    YANDEX_MUSIC(
        key = "yandex_music",
        nameRes = R.string.streaming_service_yandex,
        descriptionRes = R.string.streaming_service_yandex_desc,
        url = "https://music.yandex.ru/",
        monogram = "Я",
        accentArgb = 0xFFFFCC00,
    ),
    ZVUK(
        key = "zvuk",
        nameRes = R.string.streaming_service_zvuk,
        descriptionRes = R.string.streaming_service_zvuk_desc,
        url = "https://zvuk.com/",
        monogram = "З",
        accentArgb = 0xFF7B2CFF,
    ),
    APPLE_MUSIC(
        key = "apple_music",
        nameRes = R.string.streaming_service_apple,
        descriptionRes = R.string.streaming_service_apple_desc,
        url = "https://music.apple.com/",
        monogram = "AM",
        accentArgb = 0xFFFA2D48,
    ),
    VK_MUSIC(
        key = "vk_music",
        nameRes = R.string.streaming_service_vk,
        descriptionRes = R.string.streaming_service_vk_desc,
        url = "https://vk.com/audio",
        monogram = "VK",
        accentArgb = 0xFF0077FF,
    ),
    YOUTUBE_MUSIC(
        key = "youtube_music",
        nameRes = R.string.streaming_service_youtube,
        descriptionRes = R.string.streaming_service_youtube_desc,
        url = "https://music.youtube.com/",
        monogram = "YT",
        accentArgb = 0xFFFF0033,
    ),
    SPOTIFY(
        key = "spotify",
        nameRes = R.string.streaming_service_spotify,
        descriptionRes = R.string.streaming_service_spotify_desc,
        url = "https://open.spotify.com/",
        monogram = "S",
        accentArgb = 0xFF1DB954,
    ),
    DEEZER(
        key = "deezer",
        nameRes = R.string.streaming_service_deezer,
        descriptionRes = R.string.streaming_service_deezer_desc,
        url = "https://www.deezer.com/",
        monogram = "D",
        accentArgb = 0xFFA238FF,
    ),
    SOUNDCLOUD(
        key = "soundcloud",
        nameRes = R.string.streaming_service_soundcloud,
        descriptionRes = R.string.streaming_service_soundcloud_desc,
        url = "https://m.soundcloud.com/",
        monogram = "SC",
        accentArgb = 0xFFFF5500,
    );

    companion object {
        fun byKey(key: String?): StreamingService? = entries.firstOrNull { it.key == key }
    }
}
