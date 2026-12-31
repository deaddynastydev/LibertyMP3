package com.libertymp3.player.data

import com.google.gson.JsonParser
import java.util.Locale

/**
 * Pure Kotlin parsers for the public pages / API responses of the third-party sources:
 * Zaycev.net, Hitmo.net and Hitmos.fm. Kept free of Android dependencies for JVM unit tests.
 */
object ExternalParsers {

    data class ZaycevTrackInfo(
        val id: Long,
        val title: String,
        val artist: String,
        val durationMs: Long?,
        val artworkUrl: String,
    )

    data class HitmoTrackInfo(
        val id: String,
        val title: String,
        val artist: String,
        val durationMs: Long?,
        val streamUrl: String,
        val artworkUrl: String,
    )

    // ---------------------------------------------------------------------
    // Zaycev.net
    // ---------------------------------------------------------------------

    /**
     * Parses the `tracksInfo` / `trackIds` shape returned by
     * `pages/index/top`, `pages/search/tracks` and `track/tracks/info`.
     */
    fun parseZaycevTrackList(json: String, limit: Int = 25): List<ZaycevTrackInfo> {
        val root = runCatching { JsonParser.parseString(json).asJsonObject }.getOrNull() ?: return emptyList()
        val tracksInfo = root.getAsJsonObject("tracksInfo") ?: return emptyList()
        val orderedIds = mutableListOf<Long>()
        root.getAsJsonArray("trackIds")?.forEach { el ->
            runCatching { el.asLong }.getOrNull()?.let { orderedIds += it }
        }
        val result = mutableListOf<ZaycevTrackInfo>()
        for (id in orderedIds.distinct()) {
            val info = tracksInfo.getAsJsonObject(id.toString()) ?: continue
            if (info.get("playbackEnabled")?.takeIf { !it.isJsonNull }?.asBoolean == false) continue
            val title = info.stringOrNull("track")?.takeIf { it.isNotBlank() } ?: continue
            val artist = info.stringOrNull("artistName")?.takeIf { it.isNotBlank() } ?: "Zaycev.net"
            val artwork = info.stringOrNull("imageWebp")?.takeIf { it.isNotBlank() }
                ?: info.stringOrNull("imageJpg").orEmpty()
            val duration = ArchiveParser.parseDurationMs(info.stringOrNull("duration"))
            result += ZaycevTrackInfo(
                id = id,
                title = title.trim(),
                artist = artist.trim(),
                durationMs = duration,
                artworkUrl = artwork,
            )
            if (result.size >= limit) break
        }
        return result
    }

    /** Extracts `{id -> streamingHash}` from POST `track/filezmeta` response. */
    fun parseZaycevPlayHashes(json: String): Map<Long, String> {
        val root = runCatching { JsonParser.parseString(json).asJsonObject }.getOrNull() ?: return emptyMap()
        val tracks = root.getAsJsonArray("tracks") ?: return emptyMap()
        val result = mutableMapOf<Long, String>()
        tracks.forEach { el ->
            val obj = el.takeIf { it.isJsonObject }?.asJsonObject ?: return@forEach
            val id = runCatching { obj.get("id").asLong }.getOrNull() ?: return@forEach
            val streaming = obj.stringOrNull("streaming")?.takeIf { it.isNotBlank() } ?: return@forEach
            result[id] = streaming
        }
        return result
    }

    /** Extracts the temporary signed stream URL from GET `track/play/{hash}` response. */
    fun parseZaycevPlayUrl(json: String): String? {
        val root = runCatching { JsonParser.parseString(json).asJsonObject }.getOrNull() ?: return null
        return root.stringOrNull("url")?.takeIf { it.startsWith("http", ignoreCase = true) }
    }

    fun buildZaycevTrack(info: ZaycevTrackInfo, streamUrl: String, playToken: String): Track = Track(
        id = "zaycev_${info.id}",
        title = info.title,
        artist = info.artist,
        album = ExternalSource.ZAYCEV.displayName,
        identifier = "zaycev_${info.id}",
        fileName = "${info.id}.mp3",
        streamUrl = streamUrl,
        pageUrl = "https://zaycev.net/",
        artworkUrl = info.artworkUrl,
        durationMs = info.durationMs,
        licenseUrl = null,
        source = ExternalSource.ZAYCEV.displayName,
        categoryId = null,
        playToken = playToken,
    )

    // ---------------------------------------------------------------------
    // Hitmo.net (music.hitmo.net) and Hitmos.fm (i.hitmos.fm -> rus.hitmos.fm)
    // ---------------------------------------------------------------------

    private val hitmoRegex = Regex(
        "\"id\":(\\d+),\"artist\":\"([^\"]*)\",\"title\":\"([^\"]*)\",\"version\":\"([^\"]*)\"," +
            "\"duration\":(\\d+),[^{}]*?\"play\":\"(https://p\\d+\\.hitmo\\.net/[^\"]+)\""
    )
    private val hitmoImageRegex = Regex("\"imageUrl\":\"(https://s\\d+\\.hitmo\\.net/[^\"]+)\"")

    private val hitmosRegex = Regex(
        "\"id\":(\\d+),\"title\":\"([^\"]*)\",\"artist\":\"([^\"]*)\",\"duration\":(\\d+)," +
            "\"play\":\"(https://pl\\d+\\.hitmos\\.fm/[^\"]+)\",\"download\":\"[^\"]*\",\"image\":\"([^\"]*)\""
    )

    /**
     * Hitmo pages are Next.js RSC payloads with escaped JSON (`\"id\":...`).
     * Unescaping the quotes lets a compact regex extract every unique track object.
     */
    fun parseHitmoTracks(html: String, limit: Int = 30): List<Track> {
        val decoded = html.replace("\\\"", "\"")
        val seen = LinkedHashSet<String>()
        val result = mutableListOf<Track>()
        for (match in hitmoRegex.findAll(decoded)) {
            val id = match.groupValues[1]
            if (!seen.add(id)) continue
            val artist = decodeJsonString(match.groupValues[2]).ifBlank { "Hitmo.net" }
            val rawTitle = decodeJsonString(match.groupValues[3])
            val version = decodeJsonString(match.groupValues[4])
            val title = if (version.isNotBlank()) "$rawTitle ($version)" else rawTitle
            val duration = match.groupValues[5].toLongOrNull()?.times(1000L)
            val playUrl = match.groupValues[6]
            val tail = decoded.substring(match.range.last + 1, minOf(decoded.length, match.range.last + 1 + 2500))
            val image = hitmoImageRegex.find(tail)?.groupValues?.get(1).orEmpty()
            result += Track(
                id = "hitmo_$id",
                title = title.trim().ifBlank { "Track $id" },
                artist = artist.trim(),
                album = ExternalSource.HITMO.displayName,
                identifier = "hitmo_$id",
                fileName = "$id.mp3",
                streamUrl = playUrl,
                pageUrl = "https://music.hitmo.net/track/$id",
                artworkUrl = image,
                durationMs = duration,
                licenseUrl = null,
                source = ExternalSource.HITMO.displayName,
                categoryId = null,
            )
            if (result.size >= limit) break
        }
        return result
    }

    fun parseHitmosTracks(html: String, limit: Int = 30): List<Track> {
        val decoded = html.replace("\\\"", "\"")
        val seen = LinkedHashSet<String>()
        val result = mutableListOf<Track>()
        for (match in hitmosRegex.findAll(decoded)) {
            val id = match.groupValues[1]
            if (!seen.add(id)) continue
            val title = decodeJsonString(match.groupValues[2]).trim().ifBlank { "Track $id" }
            val artist = decodeJsonString(match.groupValues[3]).trim().ifBlank { "Hitmos.fm" }
            val duration = match.groupValues[4].toLongOrNull()?.times(1000L)
            val playUrl = match.groupValues[5]
            val image = decodeJsonString(match.groupValues[6])
            result += Track(
                id = "hitmos_$id",
                title = title,
                artist = artist,
                album = ExternalSource.HITMOS.displayName,
                identifier = "hitmos_$id",
                fileName = "$id.mp3",
                streamUrl = playUrl,
                pageUrl = "https://i.hitmos.fm/",
                artworkUrl = image,
                durationMs = duration,
                licenseUrl = null,
                source = ExternalSource.HITMOS.displayName,
                categoryId = null,
            )
            if (result.size >= limit) break
        }
        return result
    }

    private fun decodeJsonString(raw: String): String {
        if (raw.isEmpty()) return ""
        if (!raw.contains('\\')) return raw
        return runCatching {
            JsonParser.parseString("\"$raw\"").asString
        }.getOrDefault(raw)
    }

    private fun com.google.gson.JsonObject.stringOrNull(key: String): String? {
        val el = get(key) ?: return null
        if (el.isJsonNull) return null
        return runCatching { el.asString }.getOrNull()
    }

    @Suppress("unused")
    private fun lower(value: String): String = value.lowercase(Locale.ROOT)
}
