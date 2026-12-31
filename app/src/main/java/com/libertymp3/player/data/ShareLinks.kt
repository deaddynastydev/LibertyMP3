package com.libertymp3.player.data

import com.google.gson.Gson
import java.net.URLDecoder
import java.net.URLEncoder
import java.util.Base64

/**
 * Track sharing links. The public HTTPS link opens a small landing page on GitHub Pages:
 * if LibertyMP3 is installed it launches LibertyMP3 via the libertymp3:// deep link,
 * otherwise the page redirects to the GitHub releases page.
 */
object ShareLinks {
    const val SCHEME = "libertymp3"
    const val HOST = "track"
    private val gson = Gson()

    fun encodeTrack(track: Track): String {
        val json = gson.toJson(track)
        return Base64.getUrlEncoder().withoutPadding().encodeToString(json.toByteArray(Charsets.UTF_8))
    }

    fun decodeTrack(token: String): Track? {
        if (token.isBlank()) return null
        return try {
            val decoded = Base64.getUrlDecoder().decode(token)
            val json = String(decoded, Charsets.UTF_8)
            val track = gson.fromJson(json, Track::class.java)
            track?.takeIf { it.id.isNotBlank() && it.streamUrl.isNotBlank() }
        } catch (_: Exception) {
            null
        }
    }

    fun buildShareUrl(track: Track, shareBaseUrl: String): String =
        "$shareBaseUrl?t=${encodeTrack(track)}"

    fun buildDeepLink(track: Track): String =
        "$SCHEME://$HOST?t=${encodeTrack(track)}"

    fun parseLink(link: String): Track? {
        val candidate = link.trim()
        // Accept libertymp3://track?t=..., https://.../share/?t=... and encoded variants.
        val token = extractQueryParameter(candidate, "t")
            ?: candidate.substringAfter("t=", "").substringBefore("&").substringBefore("#").takeIf { it.isNotBlank() }
            ?: return null
        val decoded = runCatching { URLDecoder.decode(token, "UTF-8") }.getOrDefault(token)
        return decodeTrack(decoded)
    }

    private fun extractQueryParameter(link: String, name: String): String? {
        val queryStart = link.indexOf('?')
        if (queryStart < 0) return null
        val query = link.substring(queryStart + 1).substringBefore('#')
        return query.split('&').firstNotNullOfOrNull { part ->
            val idx = part.indexOf('=')
            if (idx > 0 && part.substring(0, idx) == name) part.substring(idx + 1) else null
        }
    }

    @Suppress("unused")
    fun urlEncode(value: String): String = URLEncoder.encode(value, "UTF-8")
}
