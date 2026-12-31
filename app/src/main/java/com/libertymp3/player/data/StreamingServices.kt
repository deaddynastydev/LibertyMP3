package com.libertymp3.player.data

import androidx.annotation.StringRes
import com.libertymp3.player.R
import java.net.URLEncoder

/** Which browser identity the embedded player should present to a streaming service. */
enum class StreamingUserAgent {
    MOBILE,
    DESKTOP,
}

/**
 * Third-party streaming services that are opened as their official web players inside an
 * embedded WebView. LibertyMP3 does not host their content and does not bypass DRM, logins
 * or paid restrictions: playback availability is defined by each service's own terms.
 *
 * Some services serve a reduced mobile page to WebViews (VK Music has no music search,
 * broken mixes and playlists that do not open; Yandex Music shows a promo landing). For those
 * services the official desktop web player is requested instead, which exposes working
 * search, playlists and catalog navigation.
 */
enum class StreamingService(
    val key: String,
    @StringRes val nameRes: Int,
    @StringRes val descriptionRes: Int,
    val url: String,
    val monogram: String,
    val accentArgb: Long,
    val userAgent: StreamingUserAgent = StreamingUserAgent.MOBILE,
    private val searchUrlTemplate: String? = null,
    val searchRequiresVkLogin: Boolean = false,
    val desktopDocumentHeaders: Boolean = false,
) {
    YANDEX_MUSIC(
        key = "yandex_music",
        nameRes = R.string.streaming_service_yandex,
        descriptionRes = R.string.streaming_service_yandex_desc,
        url = "https://music.yandex.ru/",
        monogram = "Я",
        accentArgb = 0xFFFFCC00,
        userAgent = StreamingUserAgent.DESKTOP,
        searchUrlTemplate = "https://music.yandex.ru/search?text=%s",
        desktopDocumentHeaders = true,
    ),
    ZVUK(
        key = "zvuk",
        nameRes = R.string.streaming_service_zvuk,
        descriptionRes = R.string.streaming_service_zvuk_desc,
        url = "https://zvuk.com/",
        monogram = "З",
        accentArgb = 0xFF7B2CFF,
        searchUrlTemplate = "https://zvuk.com/search?q=%s",
    ),
    APPLE_MUSIC(
        key = "apple_music",
        nameRes = R.string.streaming_service_apple,
        descriptionRes = R.string.streaming_service_apple_desc,
        url = "https://music.apple.com/",
        monogram = "AM",
        accentArgb = 0xFFFA2D48,
        searchUrlTemplate = "https://music.apple.com/search?term=%s",
    ),
    VK_MUSIC(
        key = "vk_music",
        nameRes = R.string.streaming_service_vk,
        descriptionRes = R.string.streaming_service_vk_desc,
        url = "https://vk.com/audio",
        monogram = "VK",
        accentArgb = 0xFF0077FF,
        userAgent = StreamingUserAgent.DESKTOP,
        searchUrlTemplate = "https://vk.com/audio?q=%s",
        searchRequiresVkLogin = true,
    ),
    YOUTUBE_MUSIC(
        key = "youtube_music",
        nameRes = R.string.streaming_service_youtube,
        descriptionRes = R.string.streaming_service_youtube_desc,
        url = "https://music.youtube.com/",
        monogram = "YT",
        accentArgb = 0xFFFF0033,
        searchUrlTemplate = "https://music.youtube.com/search?q=%s",
    ),
    SPOTIFY(
        key = "spotify",
        nameRes = R.string.streaming_service_spotify,
        descriptionRes = R.string.streaming_service_spotify_desc,
        url = "https://open.spotify.com/",
        monogram = "S",
        accentArgb = 0xFF1DB954,
        searchUrlTemplate = "https://open.spotify.com/search/%s",
    ),
    DEEZER(
        key = "deezer",
        nameRes = R.string.streaming_service_deezer,
        descriptionRes = R.string.streaming_service_deezer_desc,
        url = "https://www.deezer.com/",
        monogram = "D",
        accentArgb = 0xFFA238FF,
        searchUrlTemplate = "https://www.deezer.com/search/%s",
    ),
    SOUNDCLOUD(
        key = "soundcloud",
        nameRes = R.string.streaming_service_soundcloud,
        descriptionRes = R.string.streaming_service_soundcloud_desc,
        url = "https://m.soundcloud.com/",
        monogram = "SC",
        accentArgb = 0xFFFF5500,
        searchUrlTemplate = "https://m.soundcloud.com/search?q=%s",
    );

    /** Builds the service's official search URL for [query], or null when search is unsupported. */
    fun searchUrl(query: String): String? {
        val template = searchUrlTemplate ?: return null
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return null
        val encoded = URLEncoder.encode(trimmed, Charsets.UTF_8.name()).replace("+", "%20")
        return template.replace(SEARCH_PLACEHOLDER, encoded)
    }

    /** User-Agent for the embedded browser: the service-specific one when a desktop page is required. */
    fun userAgentString(defaultWebViewUserAgent: String?): String? = when (userAgent) {
        StreamingUserAgent.DESKTOP -> DESKTOP_USER_AGENT
        StreamingUserAgent.MOBILE -> defaultWebViewUserAgent?.replace("; wv", "")
            ?: defaultWebViewUserAgent
    }

    companion object {
        private const val SEARCH_PLACEHOLDER = "%s"

        const val DESKTOP_USER_AGENT =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 " +
                "(KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"

        fun byKey(key: String?): StreamingService? = entries.firstOrNull { it.key == key }
    }
}
