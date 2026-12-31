package com.libertymp3.player.data

import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.google.gson.JsonPrimitive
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

    data class ZaycevMusicset(
        val url: String,
        val title: String,
        val description: String,
        val artworkUrl: String,
    )

    data class ZaycevMusicsetPage(
        val items: List<ZaycevMusicset>,
        val pagesCount: Int,
    )

    data class ZaycevArtistIds(
        val ids: List<Long>,
        val pagesCount: Int,
    )

    data class HitmoSearchActionPage(
        val tracks: List<Track>,
        val page: Int,
        val lastPage: Int,
        val totalItems: Int,
    )

    data class ZaycevArtist(
        val id: Long,
        val name: String,
        val artworkUrl: String,
    )

    // ---------------------------------------------------------------------
    // Zaycev.net
    // ---------------------------------------------------------------------

    /**
     * Parses both response shapes used by Zaycev:
     *  - `trackIds` + `tracksInfo` (top, search, new, recommended)
     *  - `list` + `info` (genre tracks)
     */
    fun parseZaycevTrackList(json: String, limit: Int = 25): List<ZaycevTrackInfo> {
        val root = runCatching { JsonParser.parseString(json).asJsonObject }.getOrNull() ?: return emptyList()
        val tracksInfo = root.getAsJsonObject("tracksInfo") ?: root.getAsJsonObject("info") ?: return emptyList()
        val idsArray = root.getAsJsonArray("trackIds") ?: root.getAsJsonArray("list")
        val orderedIds = mutableListOf<Long>()
        idsArray?.forEach { el ->
            runCatching { el.asLong }.getOrNull()?.let { orderedIds += it }
        }
        if (orderedIds.isEmpty()) {
            // Some endpoints (e.g. musicset/tracks) return only a map: keep JSON order.
            tracksInfo.keySet().forEach { key -> key.toLongOrNull()?.let { orderedIds += it } }
        }
        val result = mutableListOf<ZaycevTrackInfo>()
        for (id in orderedIds.distinct()) {
            val info = tracksInfo.getAsJsonObject(id.toString()) ?: continue
            if (info.get("playbackEnabled")?.takeIf { !it.isJsonNull }?.asBoolean == false) continue
            if (info.get("rejected")?.takeIf { !it.isJsonNull }?.asBoolean == true) continue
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

    fun parseZaycevPagesCount(json: String): Int {
        val root = runCatching { JsonParser.parseString(json).asJsonObject }.getOrNull() ?: return 1
        return root.get("pagesCount")?.let { runCatching { it.asInt }.getOrNull() } ?: 1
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

    fun parseZaycevMusicsets(json: String, limit: Int = 20): ZaycevMusicsetPage {
        val root = runCatching { JsonParser.parseString(json).asJsonObject }.getOrNull()
            ?: return ZaycevMusicsetPage(emptyList(), 1)
        val info = root.getAsJsonObject("info") ?: return ZaycevMusicsetPage(emptyList(), 1)
        val onPage = root.getAsJsonObject("onPage")
        val pagesCount = onPage?.get("pagesCount")?.let { runCatching { it.asInt }.getOrNull() } ?: 1
        val orderedUrls = mutableListOf<String>()
        onPage?.getAsJsonArray("list")?.forEach { el ->
            runCatching { el.asString }.getOrNull()?.let { orderedUrls += it }
        }
        if (orderedUrls.isEmpty()) {
            info.keySet().forEach { orderedUrls += it }
        }
        val items = orderedUrls.distinct().mapNotNull { url ->
            val obj = info.getAsJsonObject(url) ?: return@mapNotNull null
            val title = obj.stringOrNull("title")?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val artwork = obj.stringOrNull("square200Webp")?.takeIf { it.isNotBlank() }
                ?: obj.stringOrNull("square200Webp".replace("Webp", "WebP")).orEmpty()
                .ifBlank { obj.stringOrNull("square200").orEmpty() }
            ZaycevMusicset(
                url = url,
                title = htmlUnescape(title).trim(),
                description = stripHtml(obj.stringOrNull("description").orEmpty()).take(120),
                artworkUrl = artwork,
            )
        }.take(limit)
        return ZaycevMusicsetPage(items, pagesCount)
    }

    fun parseZaycevArtistIds(json: String): ZaycevArtistIds {
        val root = runCatching { JsonParser.parseString(json).asJsonObject }.getOrNull()
            ?: return ZaycevArtistIds(emptyList(), 1)
        val pagesCount = root.get("pagesCount")?.let { runCatching { it.asInt }.getOrNull() } ?: 1
        val ids = mutableListOf<Long>()
        root.getAsJsonArray("trackIds")?.forEach { el ->
            runCatching { el.asLong }.getOrNull()?.let { ids += it }
        }
        return ZaycevArtistIds(ids, pagesCount)
    }

    fun parseZaycevArtistInfo(json: String, expectedId: Long): ZaycevArtist? {
        val root = runCatching { JsonParser.parseString(json).asJsonObject }.getOrNull() ?: return null
        val info = root.getAsJsonObject("info") ?: return null
        val obj = info.getAsJsonObject(expectedId.toString())
            ?: info.entrySet().firstOrNull()?.value?.takeIf { it.isJsonObject }?.asJsonObject
            ?: return null
        val name = obj.stringOrNull("name")?.takeIf { it.isNotBlank() } ?: return null
        val artwork = obj.stringOrNull("imageWebp")?.takeIf { it.isNotBlank() }
            ?: obj.stringOrNull("imageJpg").orEmpty()
        return ZaycevArtist(expectedId, name.trim(), artwork)
    }

    // ---------------------------------------------------------------------
    // Hitmo.net (music.hitmo.net)
    // ---------------------------------------------------------------------

    private val hitmoRegex = Regex(
        "\"id\":(\\d+),\"artist\":\"([^\"]*)\",\"title\":\"([^\"]*)\",\"version\":\"([^\"]*)\"," +
            "\"duration\":(\\d+),[^{}]*?\"play\":\"(https://p\\d+\\.hitmo\\.net/[^\"]+)\""
    )
    private val hitmoImageRegex = Regex("\"imageUrl\":\"(https://s\\d+\\.hitmo\\.net/[^\"]+)\"")

    private val hitmosRegex = Regex(
        "\"id\":(\\d+),\"title\":\"([^\"]*)\",\"artist\":\"([^\"]*)\",\"duration\":(\\d+)," +
            "\"play\":\"(https://pl\\d+\\.hitmos\\.fm/[^\"]+)\",\"download\":\"[^\"]*\",\"image\":(?:\"([^\"]*)\"|null)"
    )

    /**
     * Hitmo pages are Next.js RSC payloads with escaped JSON (`\"id\":...`).
     * Unescaping the quotes lets a compact regex extract every unique track object.
     */
    fun parseHitmoTracks(html: String, limit: Int = 100): List<Track> {
        val decoded = html.replace("\\\"", "\"")
        val seen = LinkedHashSet<String>()
        val result = mutableListOf<Track>()
        for (match in hitmoRegex.findAll(decoded)) {
            val id = match.groupValues[1]
            if (!seen.add(id)) continue
            val artist = decodeJsonString(match.groupValues[2]).ifBlank { "Hitmo.net" }
            val rawTitle = decodeJsonString(match.groupValues[3])
            val version = decodeJsonString(match.groupValues[4])
            val title = hitmoDisplayTitle(rawTitle, version)
            val duration = match.groupValues[5].toLongOrNull()?.times(1000L)
            val playUrl = match.groupValues[6]
            val tail = decoded.substring(match.range.last + 1, minOf(decoded.length, match.range.last + 1 + 2500))
            val image = hitmoImageRegex.find(tail)?.groupValues?.get(1).orEmpty()
            result += Track(
                id = "hitmo_$id",
                title = htmlUnescape(title).trim().ifBlank { "Track $id" },
                artist = htmlUnescape(artist).trim(),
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

    /**
     * Extracts the deployment-specific Next-Action id of `getSearchTrackList` from the
     * Next.js chunks of music.hitmo.net. IDs can change when the site is redeployed, so the
     * repository rediscovers them from the page's scripts when a cached id stops working.
     */
    fun findHitmoSearchActionId(js: String): String? =
        Regex("createServerReference\\)\\(\"([0-9a-f]{40,})\"[^)]{0,300}?\"getSearchTrackList\"")
            .find(js)?.groupValues?.getOrNull(1)

    /** JSON body for Hitmo's Next.js server action that returns a search track page. */
    fun buildHitmoSearchActionBody(query: String, page: Int, pageSize: Int): String =
        "[{\"params\":{\"query\":${JsonPrimitive(query).toString()},\"limit\":$pageSize,\"page\":$page}}," +
            "{\"next\":{\"tags\":[\"api\",\"search\"]}}]"

    /**
     * Parses the RSC response of Hitmo's `getSearchTrackList` action:
     * `1:{"category":1,"items":[...],"paginationInfo":{"page":2,"lastPage":12,"totalItems":300}}`.
     */
    fun parseHitmoSearchActionResponse(text: String, limit: Int = 100): HitmoSearchActionPage? {
        val line = text.lineSequence().firstOrNull { it.startsWith("1:") } ?: return null
        val root = runCatching { JsonParser.parseString(line.removePrefix("1:")) as? JsonObject }.getOrNull()
            ?: return null
        val items = root.getAsJsonArray("items") ?: return null
        val tracks = items.mapNotNull { el ->
            val obj = el.takeIf { it.isJsonObject }?.asJsonObject ?: return@mapNotNull null
            hitmoActionTrack(obj)
        }.take(limit.coerceAtLeast(0))
        val pagination = root.get("paginationInfo")?.takeIf { it.isJsonObject }?.asJsonObject
        val page = pagination?.get("page")?.let { runCatching { it.asInt }.getOrNull() } ?: 1
        val lastPage = pagination?.get("lastPage")?.let { runCatching { it.asInt }.getOrNull() } ?: page
        val totalItems = pagination?.get("totalItems")?.let { runCatching { it.asInt }.getOrNull() }
            ?: tracks.size
        return HitmoSearchActionPage(tracks = tracks, page = page, lastPage = lastPage, totalItems = totalItems)
    }

    private fun hitmoActionTrack(obj: JsonObject): Track? {
        val id = obj.stringOrNull("id")?.takeIf { it.isNotBlank() }
            ?: obj.stringOrNull("fileId")?.takeIf { it.isNotBlank() }
            ?: return null
        val artist = obj.stringOrNull("artist")?.takeIf { it.isNotBlank() } ?: "Hitmo.net"
        val rawTitle = obj.stringOrNull("title")?.takeIf { it.isNotBlank() } ?: "Track $id"
        val version = obj.stringOrNull("version").orEmpty()
        val title = hitmoDisplayTitle(rawTitle, version)
        val duration = obj.get("duration")?.takeIf { !it.isJsonNull }
            ?.let { runCatching { it.asLong }.getOrNull() }?.times(1000L)
        val playUrl = obj.stringOrNull("play")?.takeIf { it.startsWith("http", ignoreCase = true) }
            ?: return null
        val image = obj.get("imageInfo")?.takeIf { it.isJsonObject }?.asJsonObject
            ?.stringOrNull("imageUrl").orEmpty()
        return Track(
            id = "hitmo_$id",
            title = htmlUnescape(title).trim().ifBlank { "Track $id" },
            artist = htmlUnescape(artist).trim(),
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
    }

    /** Finds the current "Новинки музыки" collection link on the Hitmo home page. */
    fun findHitmoNewCollectionRef(html: String): String? {
        val decoded = html.replace("\\\"", "\"")
        return Regex("/collections/new/\\d+").find(decoded)?.value
    }

    /** Parses the HTML grid of genres / collections / albums / artists on Hitmo pages. */
    fun parseHitmoCards(html: String): List<ExternalCard> {
        val result = mutableListOf<ExternalCard>()
        val seen = LinkedHashSet<String>()
        val liRegex = Regex("<li>\\s*<div class=\"group flex flex-col\">(.*?)</li>", RegexOption.DOT_MATCHES_ALL)
        val hrefRegex = Regex("href=\"(/genres/\\d+|/collections/[A-Za-z0-9_-]+/\\d+|/album/\\d+|/artists/\\d+)\"")
        val imgRegex = Regex("<img[^>]+\\bsrc=\"(https?://[^\"]+)\"")
        val labelRegex = Regex("<span class=\"line-clamp-2[^\"]*\"[^>]*>([^<]*)</span>")
        val subtitleRegex = Regex("<span class=\"mt-1[^\"]*\"[^>]*>([^<]*)</span>")
        val titleAttrRegex = Regex("<a title=\"([^\"]*)\"[^>]*href=\"/")

        for (match in liRegex.findAll(html)) {
            val block = match.groupValues[1]
            val href = hrefRegex.find(block)?.groupValues?.get(1) ?: continue
            if (!seen.add(href)) continue
            val kind = when {
                href.startsWith("/genres/") -> ExternalCardKind.GENRE
                href.startsWith("/collections/") -> ExternalCardKind.COLLECTION
                href.startsWith("/album/") -> ExternalCardKind.ALBUM
                else -> ExternalCardKind.ARTIST
            }
            val rawTitle = labelRegex.find(block)?.groupValues?.get(1)
                ?: titleAttrRegex.find(block)?.groupValues?.get(1)
                ?: continue
            val title = htmlUnescape(rawTitle).trim()
            if (title.isBlank()) continue
            val subtitle = subtitleRegex.find(block)?.groupValues?.get(1)?.let { htmlUnescape(it).trim() }
            val image = imgRegex.find(block)?.groupValues?.get(1)
            result += ExternalCard(
                id = "hitmo:$href",
                title = title,
                subtitle = subtitle?.takeIf { it.isNotBlank() },
                imageUrl = image,
                targetRef = href,
                kind = kind,
            )
        }
        return result
    }

    // ---------------------------------------------------------------------
    // Hitmos.fm (i.hitmos.fm -> rus.hitmos.fm)
    // ---------------------------------------------------------------------

    fun parseHitmosTracks(html: String, limit: Int = 200): List<Track> {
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
                title = htmlUnescape(title),
                artist = htmlUnescape(artist),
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

    /** Parses the server-rendered card grid (`ul.list--md`) on Hitmos listing pages. */
    fun parseHitmosCards(html: String, limit: Int = 120): List<ExternalCard> {
        val ulRegex = Regex("<ul class=\"list list--md\">(.*?)</ul>", RegexOption.DOT_MATCHES_ALL)
        val block = ulRegex.find(html)?.groupValues?.get(1) ?: return emptyList()
        val anchorRegex = Regex("<a\\b[^>]*class=\"card\"[^>]*>.*?</a>", RegexOption.DOT_MATCHES_ALL)
        val hrefRegex = Regex("href=\"(/(?:album|collection|artist|genre)/\\d+)\"")
        val imgRegex = Regex("<img[^>]+\\bsrc=\"(https?://[^\"]+)\"")
        val subtitleRegex = Regex("<span class=\"card__subtitle\">([^<]*)</span>")
        val titleRegex = Regex("<span class=\"card__title\">([^<]*)</span>")
        val result = mutableListOf<ExternalCard>()
        val seen = LinkedHashSet<String>()
        for (match in anchorRegex.findAll(block)) {
            val anchor = match.value
            val href = hrefRegex.find(anchor)?.groupValues?.get(1) ?: continue
            if (!seen.add(href)) continue
            val title = htmlUnescape(titleRegex.find(anchor)?.groupValues?.get(1).orEmpty()).trim()
            if (title.isBlank()) continue
            val subtitle = subtitleRegex.find(anchor)?.groupValues?.get(1)?.let { htmlUnescape(it).trim() }
            val image = imgRegex.find(anchor)?.groupValues?.get(1)
            val kind = when {
                href.startsWith("/album/") -> ExternalCardKind.ALBUM
                href.startsWith("/collection/") -> ExternalCardKind.COLLECTION
                href.startsWith("/artist/") -> ExternalCardKind.ARTIST
                href.startsWith("/genre/") -> ExternalCardKind.GENRE
                else -> ExternalCardKind.CHART
            }
            result += ExternalCard(
                id = "hitmos:$href",
                title = title,
                subtitle = subtitle?.takeIf { it.isNotBlank() },
                imageUrl = image,
                targetRef = href,
                kind = kind,
            )
            if (result.size >= limit) break
        }
        return result
    }

    /** Max page number found in pagination links (`?page=N`, `&amp;page=N`, `/page/N`). */
    fun parseMaxPage(html: String): Int {
        var max = 1
        val normalized = html.replace("&amp;", "&").replace("&#38;", "&")
        Regex("[?&]page=(\\d+)").findAll(normalized).forEach { m ->
            m.groupValues[1].toIntOrNull()?.let { if (it > max) max = it }
        }
        Regex("/page/(\\d+)").findAll(normalized).forEach { m ->
            m.groupValues[1].toIntOrNull()?.let { if (it > max) max = it }
        }
        return max
    }

    // ---------------------------------------------------------------------
    // helpers
    // ---------------------------------------------------------------------

    private fun hitmoDisplayTitle(rawTitle: String, version: String): String {
        val suffix = version.trim()
        if (suffix.isEmpty()) return rawTitle
        if (rawTitle.contains("($suffix)", ignoreCase = true)) return rawTitle
        return "$rawTitle ($suffix)"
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

    fun htmlUnescape(text: String): String {
        if (!text.contains('&')) return text
        return text
            .replace("&amp;", "&")
            .replace("&quot;", "\"")
            .replace("&#x27;", "'")
            .replace("&#39;", "'")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&nbsp;", " ")
            .replace(Regex("&#(\\d+);")) { m -> m.groupValues[1].toIntOrNull()?.toChar()?.toString() ?: m.value }
    }

    fun stripHtml(html: String): String =
        htmlUnescape(html.replace(Regex("<[^>]+>"), " ").replace(Regex("\\s+"), " ").trim())

    @Suppress("unused")
    private fun lower(value: String): String = value.lowercase(Locale.ROOT)
}
