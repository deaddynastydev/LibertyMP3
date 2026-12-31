package com.libertymp3.player.data

import com.google.gson.JsonArray
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element
import java.net.URI
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Generic extractor for user-added music sites.
 *
 * It understands:
 *  - RSS / Atom feeds (including podcast feeds with iTunes tags and audio enclosures),
 *  - HTML pages: JSON-LD (MusicRecording / MusicAlbum / MusicPlaylist), embedded JSON payloads
 *    (Next.js/RSC, data-* JSON attributes, inline scripts), <audio> elements, direct audio links and
 *    track containers with title/artist/genre/duration/artwork metadata,
 *  - card grids and navigation links used to build genre / artist / album / collection panels,
 *  - pagination ("next" links, numeric pagination, ?page=N / /page/N / ?paged=N) and search forms.
 *
 * Page structure is classified into [SiteSectionKind] values and exposed as [ParsedPage] so the
 * repository can crawl a site once and then serve the same panel set as for built-in sources.
 */
object CustomSiteParser {

    private val audioExtRegex = Regex("\\.(mp3|m4a|ogg|opus|aac|flac|wav|m3u8)(?:$|[?#/])", RegexOption.IGNORE_CASE)
    private val imageExtRegex = Regex("\\.(jpe?g|png|webp|gif|svg|avif|bmp|ico)(?:$|[?#])", RegexOption.IGNORE_CASE)
    private val schemeRegex = Regex("^[a-zA-Z][a-zA-Z0-9+.-]*://")
    private val mediaAssetRegex = Regex("\\.(jpe?g|png|webp|gif|svg|ico|css|js|pdf|zip|rar|7z|docx?|xlsx?|apk|exe)(?:$|[?#])", RegexOption.IGNORE_CASE)
    private val urlInTextRegex = Regex("https?://[^\"'\\s<>\\\\]+")

    private val genericTitleRegex = Regex(
        "^(play|pause|download|listen|preview|buy|share|more|next|prev|previous|mp3|wav|flac|ogg|audio|stream|track|song|music|" +
            "скачать|слушать|плей|плеер|baixar|ouvir|tocar|下载|播放|试听|↓|▶|►|›|»|→|\\+|-|•)$",
        RegexOption.IGNORE_CASE,
    )
    private val genericTitlePrefixes = listOf(
        "download ", "mp3 (", "wav (", "flac (", "ogg (", "скачать ", "baixar ", "免费下载", "播放 ",
    )
    private val genericCardTitleRegex = Regex("^(next|previous|prev|back|more|all|view all|show all|see all|play|download|home|menu|close|search|вперёд|назад|ещё|показать все|所有|更多|下一页|上一页)$", RegexOption.IGNORE_CASE)

    private val audioKeyHints = setOf(
        "play", "audio", "audiourl", "audio_url", "audiosrc", "audio_src", "stream", "streamurl", "stream_url",
        "streaming", "mp3", "mp3url", "mp3_url", "mp3-128", "mp3_128", "mp3-320", "mp3_320", "preview_url",
        "previewurl", "contenturl", "content_url", "enclosure", "downloadurl", "download_url", "file", "files",
        "playurl", "play_url", "sound", "soundurl", "sound_url", "mediaurl", "media_url", "trackurl", "track_url",
    )

    private val titleKeys = listOf(
        "title", "name", "track", "trackTitle", "track_title", "tracktitle", "song", "songTitle", "song_title",
        "trackName", "track_name", "label", "caption", "heading",
    )
    private val artistKeys = listOf(
        "artist", "artistName", "artist_name", "artistname", "author", "authorName", "author_name", "performer",
        "band", "bandName", "band_name", "singer", "creator", "dc:creator", "byArtist", "albumArtist", "album_artist",
    )
    private val albumKeys = listOf(
        "album", "albumTitle", "album_title", "albumtitle", "albumName", "album_name", "collectionTitle",
        "collection_title", "releaseTitle", "release_title", "playlistTitle", "playlist_title", "parentTitle",
    )
    private val genreKeys = listOf("genre", "genres", "category", "categories", "tags", "keywords", "style", "mood", "styles")
    private val dateKeys = listOf(
        "datePublished", "date_published", "date", "releaseDate", "release_date", "releasedate", "publishedAt",
        "published_at", "publish_date", "pubDate", "pub_date", "createdAt", "created_at", "timestamp", "uploadDate",
        "upload_date",
    )
    private val imageKeys = listOf(
        "image", "imageUrl", "image_url", "imageurl", "artwork", "artworkUrl", "artwork_url", "artworkurl", "cover",
        "coverUrl", "cover_url", "coverurl", "thumbnail", "thumbnailUrl", "thumbnail_url", "thumbnailurl", "thumb",
        "poster", "picture", "featured_image", "featuredImage", "img",
    )
    private val durationKeys = listOf("duration", "durationMs", "duration_ms", "durationms", "durationSec", "duration_sec", "length", "seconds")
    private val scoreKeys = listOf(
        "playCount", "play_count", "playcount", "plays", "listeners", "likes", "likesCount", "likes_count", "downloads",
        "downloadCount", "download_count", "rating", "score", "popularity", "rank", "position", "hotness", "weight",
    )
    private val pageUrlKeys = listOf(
        "pageUrl", "page_url", "permalink", "link", "href", "url", "@id", "mainEntityOfPage", "title_link", "trackUrl",
        "track_url", "webUrl", "web_url",
    )

    private val titleClassTokens = listOf("title", "songname", "song-name", "song_name", "trackname", "track-name", "track_name")
    private val artistClassTokens = listOf("artist", "author", "performer", "singer", "band", "creator")
    private val albumClassTokens = listOf("album", "release")
    private val durationClassTokens = listOf("duration", "time", "length")
    private val genreClassTokens = listOf("genre", "tag", "categor", "mood", "addlinks")

    private val boilerplateUrlRegex = Regex(
        "(login|logout|signin|sign-in|signup|sign-up|register|cart|checkout|account|profile|privacy|policy|terms|cookie|" +
            "contact|/about|about-us|faq|dmca|donate|advertis|wp-admin|wp-login|wp-json|xmlrpc|/share|share=|facebook|twitter|instagram|" +
            "youtube|spotify|apple\\.com|vk\\.com|t\\.me|pinterest|tiktok|reddit|telegram|whatsapp)",
        RegexOption.IGNORE_CASE,
    )

    // ---------------------------------------------------------------------
    // Basic URL helpers & direct audio
    // ---------------------------------------------------------------------

    fun normalizeSourceUrl(raw: String): String? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null
        val withScheme = if (schemeRegex.containsMatchIn(trimmed)) trimmed else "https://$trimmed"
        return try {
            val uri = URI(withScheme)
            val scheme = uri.scheme?.lowercase(Locale.ROOT)
            if ((scheme == "http" || scheme == "https") && !uri.host.isNullOrBlank()) withScheme else null
        } catch (_: Exception) {
            null
        }
    }

    fun hostOf(url: String): String =
        runCatching { URI(url).host?.removePrefix("www.") ?: url }.getOrDefault(url)

    fun isAudioUrl(url: String): Boolean {
        val clean = url.trim().substringBefore('#')
        return audioExtRegex.containsMatchIn(clean)
    }

    /** Broader audio URL heuristic used for JSON payloads (e.g. bcbits streams, podtrac redirects, HLS). */
    fun isLikelyAudioUrl(raw: String): Boolean {
        val url = raw.trim()
        if (url.isEmpty()) return false
        val lower = url.lowercase(Locale.ROOT)
        if (!lower.startsWith("http://") && !lower.startsWith("https://") && !lower.startsWith("//")) return false
        if (imageExtRegex.containsMatchIn(lower.substringBefore('?'))) return false
        if (audioExtRegex.containsMatchIn(lower)) return true
        if (lower.contains(".m3u8")) return true
        if (lower.contains("mpegurl") || lower.contains("mime=audio") || lower.contains("type=audio") || lower.contains("audio/mpeg")) return true
        if (lower.contains("format=mp3") || lower.contains("encoding=mp3")) return true
        if (lower.contains("podtrac.com/redirect.mp3")) return true
        val path = lower.substringBefore('?')
        if ((path.contains("/stream/") || path.contains("/streams/") || lower.contains("stream_redirect")) &&
            (lower.contains("mp3") || lower.contains("audio") || lower.contains("hls"))
        ) return true
        return false
    }

    fun singleAudioTrack(url: String, sourceName: String): Track {
        val rawName = url.substringBefore('?').substringBefore('#').substringAfterLast('/')
        val title = rawName.substringBeforeLast('.').replace('_', ' ').replace('-', ' ')
            .replace(Regex("\\s+"), " ").trim().ifBlank { sourceName }
        return Track(
            id = "custom_${url.hashCode().toUInt().toString(16)}",
            title = title,
            artist = hostOf(url),
            album = sourceName,
            identifier = "custom_${hostOf(url)}",
            fileName = rawName,
            streamUrl = url,
            pageUrl = url,
            artworkUrl = "",
            durationMs = null,
            licenseUrl = null,
            source = sourceName,
            categoryId = null,
        )
    }

    /** Backwards-compatible entry point: returns tracks from a feed or HTML document. */
    fun extractTracks(content: String, baseUrl: String, sourceName: String): List<Track> {
        val parsed = parseDocument(content, baseUrl, "", sourceName)
        return parsed.tracks.map { it.track }.distinctBy { it.streamUrl }.take(80)
    }

    fun resolveUrl(baseUrl: String, raw: String): String? {
        val value = raw.trim()
        if (value.isEmpty() || value.startsWith("data:") || value.startsWith("javascript:") || value.startsWith("mailto:") || value.startsWith("#")) return null
        return try {
            val base = URI(baseUrl)
            val resolved = if (schemeRegex.containsMatchIn(value)) URI(value) else base.resolve(value)
            val scheme = resolved.scheme?.lowercase(Locale.ROOT)
            if ((scheme == "http" || scheme == "https") && !resolved.host.isNullOrBlank()) resolved.toString() else null
        } catch (_: Exception) {
            null
        }
    }

    // ---------------------------------------------------------------------
    // Document entry points
    // ---------------------------------------------------------------------

    fun parseDocument(body: String, finalUrl: String, contentType: String, sourceName: String): ParsedPage {
        val ct = contentType.lowercase(Locale.ROOT)
        val trimmed = body.trimStart()
        return when {
            ct.contains("rss") || ct.contains("atom") || ct.contains("xml") && (trimmed.startsWith("<?xml") || trimmed.startsWith("<rss") || trimmed.startsWith("<feed") || trimmed.startsWith("<rdf"))
                || looksLikeFeed(trimmed) -> parseFeedDocument(body, finalUrl, sourceName)

            ct.contains("json") || trimmed.startsWith("{") || trimmed.startsWith("[") -> {
                // Some sites serve RSS/XML with a JSON content type by mistake; prefer JSON only if it parses.
                val json = runCatching { JsonParser.parseString(body) }.getOrNull()
                if (json != null) parseJsonDocument(json, finalUrl, sourceName) else parseFeedDocument(body, finalUrl, sourceName)
            }

            else -> parseHtmlDocument(body, finalUrl, sourceName)
        }
    }

    private fun looksLikeFeed(body: String): Boolean {
        val head = body.take(2500).lowercase(Locale.ROOT)
        return head.contains("<rss") || head.contains("<feed") || head.contains("<rdf:rdf")
    }

    // ---------------------------------------------------------------------
    // RSS / Atom feeds
    // ---------------------------------------------------------------------

    fun parseFeedDocument(xml: String, baseUrl: String, sourceName: String): ParsedPage {
        val itemRegex = Regex("<item\\b[\\s\\S]*?</item>", RegexOption.IGNORE_CASE)
        val entryRegex = Regex("<entry\\b[\\s\\S]*?</entry>", RegexOption.IGNORE_CASE)
        val blocks = itemRegex.findAll(xml).map { it.value }.toList().ifEmpty {
            entryRegex.findAll(xml).map { it.value }.toList()
        }
        val channelEnd = blocks.firstOrNull()?.let { xml.indexOf(it).coerceAtLeast(0) } ?: xml.length
        val channel = xml.substring(0, channelEnd)
        val channelTitle = firstTagText(channel, listOf("title"))?.takeIf { it.isNotBlank() } ?: sourceName
        val channelAuthor = firstTagText(channel, listOf("itunes:author", "author", "dc:creator", "managingEditor"))
        val channelGenres = xmlCategories(channel)
        val channelImage = feedImageUrl(channel, baseUrl)

        if (blocks.isEmpty()) {
            return ParsedPage(title = channelTitle, isFeed = true, albumTitle = channelTitle, artistName = channelAuthor, imageUrl = channelImage, genres = channelGenres)
        }

        val tracks = ArrayList<SiteTrack>()
        val itemArtistFallback = channelAuthor?.takeIf { it.isNotBlank() } ?: hostOf(baseUrl)
        blocks.forEachIndexed { index, block ->
            val title = firstTagText(block, listOf("title"))?.takeIf { it.isNotBlank() }
                ?: "Track ${index + 1}"
            val itemArtist = firstTagText(block, listOf("itunes:author", "dc:creator", "author", "artist"))
                ?.takeIf { it.isNotBlank() } ?: itemArtistFallback
            val link = feedItemLink(block, baseUrl)
            val durationMs = parseFlexibleDurationMs(firstTagText(block, listOf("itunes:duration", "duration")))
            val image = feedImageUrl(block, baseUrl) ?: channelImage
            val itemGenres = xmlCategories(block).ifEmpty { channelGenres }
            val dateMs = parseDateMs(firstTagText(block, listOf("pubDate", "published", "updated", "dc:date")))
            val explicitAlbum = firstTagText(block, listOf("itunes:album", "album", "media:album"))?.takeIf { it.isNotBlank() }
            val album = explicitAlbum ?: channelTitle
            val score = feedPopularity(block)

            val audios = findFeedAudioUrls(block)
            if (audios.isNotEmpty()) {
                for (audio in audios) {
                    val resolved = resolveUrl(baseUrl, audio) ?: continue
                    val raw = RawTrack(
                        audioUrl = resolved,
                        title = title,
                        artist = itemArtist,
                        album = album,
                        genres = itemGenres,
                        dateMs = dateMs,
                        imageUrl = image.orEmpty(),
                        durationMs = durationMs,
                        pageUrl = link,
                        score = score,
                        rank = index + 1,
                    )
                    tracks += finalizeRawTrack(raw, sourceName, baseUrl)
                }
            } else {
                // No enclosure: look for audio inside description / content:encoded HTML.
                val contentHtml = firstTagTextRaw(block, listOf("content:encoded", "description", "summary", "content"))
                if (!contentHtml.isNullOrBlank() && contentHtml.contains("<")) {
                    val nested = parseHtmlDocument(contentHtml, link ?: baseUrl, sourceName)
                    nested.tracks.forEach { nt ->
                        val mergedRaw = RawTrack(
                            audioUrl = nt.track.streamUrl,
                            title = title,
                            artist = itemArtist,
                            album = album,
                            genres = itemGenres + nt.genres,
                            dateMs = dateMs ?: nt.dateMs,
                            imageUrl = image ?: nt.track.artworkUrl,
                            durationMs = durationMs ?: nt.track.durationMs,
                            pageUrl = link ?: nt.track.pageUrl,
                            score = score,
                            rank = index + 1,
                        )
                        tracks += finalizeRawTrack(mergedRaw, sourceName, baseUrl)
                    }
                }
            }
        }

        val nextUrl = findFeedNextUrl(xml, baseUrl)
        val deduped = tracks.distinctBy { it.track.streamUrl }
        return ParsedPage(
            title = channelTitle,
            tracks = deduped,
            nextUrl = nextUrl,
            isFeed = true,
            albumTitle = channelTitle,
            artistName = channelAuthor,
            imageUrl = channelImage,
            genres = channelGenres,
            dateMs = blocks.firstOrNull()?.let { parseDateMs(firstTagText(it, listOf("pubDate", "published", "updated"))) },
        )
    }

    private fun feedItemLink(block: String, baseUrl: String): String? {
        val direct = Regex("<link>\\s*([^<]+?)\\s*</link>", RegexOption.IGNORE_CASE).find(block)?.groupValues?.get(1)
            ?.let { ExternalParsers.htmlUnescape(it.trim()) }
            ?.takeIf { it.startsWith("http") }
        if (direct != null) return direct
        val atom = Regex("<link\\b[^>]*>", RegexOption.IGNORE_CASE).findAll(block)
            .map { it.value }
            .firstOrNull { it.contains("rel=\"alternate\"") || it.contains("rel='alternate'") || !it.contains("rel=") }
            ?.let { tag -> Regex("\\bhref=[\"']([^\"']+)[\"']").find(tag)?.groupValues?.get(1) }
        return atom?.let { resolveUrl(baseUrl, ExternalParsers.htmlUnescape(it)) }
    }

    private fun feedImageUrl(block: String, baseUrl: String): String? {
        Regex("<itunes:image\\b[^>]*\\bhref=[\"']([^\"']+)[\"']", RegexOption.IGNORE_CASE).find(block)?.groupValues?.get(1)
            ?.let { resolveUrl(baseUrl, ExternalParsers.htmlUnescape(it)) }?.let { return it }
        Regex("<media:thumbnail\\b[^>]*\\burl=[\"']([^\"']+)[\"']", RegexOption.IGNORE_CASE).find(block)?.groupValues?.get(1)
            ?.let { resolveUrl(baseUrl, ExternalParsers.htmlUnescape(it)) }?.let { return it }
        val imageTag = Regex("<image\\b[\\s\\S]*?</image>", RegexOption.IGNORE_CASE).find(block)?.value
        if (imageTag != null) {
            Regex("<url>\\s*([^<]+?)\\s*</url>", RegexOption.IGNORE_CASE).find(imageTag)?.groupValues?.get(1)
                ?.let { resolveUrl(baseUrl, ExternalParsers.htmlUnescape(it.trim())) }?.let { return it }
        }
        val mediaContents = Regex("<media:content\\b[^>]*>", RegexOption.IGNORE_CASE).findAll(block).map { it.value }
        for (tag in mediaContents) {
            val url = Regex("\\burl=[\"']([^\"']+)[\"']").find(tag)?.groupValues?.get(1) ?: continue
            val type = Regex("\\btype=[\"']([^\"']+)[\"']").find(tag)?.groupValues?.get(1).orEmpty()
            if (type.startsWith("image/", true) || (!isLikelyAudioUrl(url) && imageExtRegex.containsMatchIn(url.lowercase()))) {
                resolveUrl(baseUrl, ExternalParsers.htmlUnescape(url))?.let { return it }
            }
        }
        return null
    }

    private fun findFeedAudioUrls(block: String): List<String> {
        val result = LinkedHashSet<String>()
        Regex("<enclosure\\b[^>]*>", RegexOption.IGNORE_CASE).findAll(block).forEach { m ->
            val tag = m.value
            val url = Regex("\\burl=[\"']([^\"']+)[\"']").find(tag)?.groupValues?.get(1) ?: return@forEach
            val type = Regex("\\btype=[\"']([^\"']+)[\"']").find(tag)?.groupValues?.get(1).orEmpty()
            if (isLikelyAudioUrl(url) || type.contains("audio", true) || type.contains("mpeg", true) || type.contains("ogg", true)) {
                ExternalParsers.htmlUnescape(url).let { result += it }
            }
        }
        Regex("<link\\b[^>]*>", RegexOption.IGNORE_CASE).findAll(block).forEach { m ->
            val tag = m.value
            if (!tag.contains("rel=\"enclosure\"") && !tag.contains("rel='enclosure'")) return@forEach
            val url = Regex("\\bhref=[\"']([^\"']+)[\"']").find(tag)?.groupValues?.get(1) ?: return@forEach
            if (isLikelyAudioUrl(url) || url.contains(".mp3", true)) result += ExternalParsers.htmlUnescape(url)
        }
        Regex("<media:content\\b[^>]*>", RegexOption.IGNORE_CASE).findAll(block).forEach { m ->
            val tag = m.value
            val url = Regex("\\burl=[\"']([^\"']+)[\"']").find(tag)?.groupValues?.get(1) ?: return@forEach
            val type = Regex("\\btype=[\"']([^\"']+)[\"']").find(tag)?.groupValues?.get(1).orEmpty()
            if (isLikelyAudioUrl(url) || type.startsWith("audio/", true)) result += ExternalParsers.htmlUnescape(url)
        }
        return result.toList()
    }

    private fun findFeedNextUrl(xml: String, baseUrl: String): String? {
        val tags = Regex("<(?:atom:)?link\\b[^>]*>", RegexOption.IGNORE_CASE).findAll(xml).map { it.value }
        for (tag in tags) {
            if (!tag.contains("rel=\"next\"") && !tag.contains("rel='next'")) continue
            val href = Regex("\\bhref=[\"']([^\"']+)[\"']").find(tag)?.groupValues?.get(1) ?: continue
            resolveUrl(baseUrl, ExternalParsers.htmlUnescape(href))?.let { if (it != baseUrl) return it }
        }
        return null
    }

    private fun xmlCategories(block: String): List<String> {
        val out = LinkedHashSet<String>()
        Regex("<itunes:category\\b[^>]*\\btext=[\"']([^\"']+)[\"']", RegexOption.IGNORE_CASE).findAll(block).forEach { m ->
            ExternalParsers.htmlUnescape(m.groupValues[1].trim()).takeIf { it.isNotBlank() }?.let { out += it }
        }
        Regex("<category\\b[^>]*>\\s*(?:<!\\[CDATA\\[)?([\\s\\S]*?)(?:\\]\\]>)?\\s*</category>", RegexOption.IGNORE_CASE).findAll(block).forEach { m ->
            val txt = cleanText(m.groupValues[1])
            if (txt.isNotBlank()) txt.split(',').forEach { part -> part.trim().takeIf { it.isNotBlank() }?.let { out += it } }
        }
        Regex("<category\\b[^>]*\\bterm=[\"']([^\"']+)[\"']", RegexOption.IGNORE_CASE).findAll(block).forEach { m ->
            ExternalParsers.htmlUnescape(m.groupValues[1].trim()).takeIf { it.isNotBlank() }?.let { out += it }
        }
        return out.take(8)
    }

    private fun feedPopularity(block: String): Double {
        val patterns = listOf(
            "itunes:episode" to 1.0,
            "podcast:popularity" to 1.0,
            "media:statistics" to 1.0,
        )
        for ((tag, _) in patterns) {
            val v = firstTagText(block, listOf(tag))?.toDoubleOrNull()
            if (v != null) return v
        }
        return 0.0
    }

    // ---------------------------------------------------------------------
    // HTML pages
    // ---------------------------------------------------------------------

    fun parseHtmlDocument(html: String, baseUrl: String, sourceName: String): ParsedPage {
        val doc = try {
            Jsoup.parse(html, baseUrl)
        } catch (_: Exception) {
            return ParsedPage()
        }
        val pageTitle = cleanText(doc.title()).takeIf { it.isNotBlank() }
        val ld = collectJsonLd(doc, baseUrl, sourceName)

        // 1. HTML audio elements / audio links / audio data attributes.
        val rawByUrl = LinkedHashMap<String, RawTrack>()
        var order = 0
        fun addRaw(raw: RawTrack) {
            val key = raw.audioUrl.substringBefore('#')
            if (key.isBlank()) return
            val existing = rawByUrl[key]
            if (existing == null) rawByUrl[key] = raw else mergeRawInto(existing, raw)
        }
        for ((url, element) in findHtmlAudioElements(doc)) {
            val raw = extractRawFromElement(element, url, baseUrl, sourceName, order++)
            addRaw(raw)
        }
        // 2. Embedded JSON payloads (RSC/Next.js data, data-* JSON attributes, inline JSON).
        for (raw in scanEmbeddedJsonTracks(html, baseUrl)) {
            val key = raw.audioUrl.substringBefore('#')
            val existing = rawByUrl[key]
            if (existing == null) {
                raw.rank = if (raw.rank == Int.MAX_VALUE) order++ else raw.rank
                rawByUrl[key] = raw
            } else {
                mergeRawInto(existing, raw)
            }
        }
        // 3. JSON-LD raw tracks (with explicit audio URLs).
        for (raw in ld.rawTracks) addRaw(raw)
        // 4. Apply JSON-LD metadata (album/artist/genres/date/artwork/duration) to extracted tracks.
        applyJsonLdMeta(rawByUrl, ld)

        // Page-level defaults from OpenGraph / JSON-LD / page title.
        val ogImage = doc.selectFirst("meta[property=og:image]")?.attr("content")
            ?.let { resolveUrl(baseUrl, it) }
        val ogAudio = doc.selectFirst("meta[property=og:audio], meta[property=og:audio:url]")?.attr("content")
            ?.let { ExternalParsers.htmlUnescape(it.trim()) }
        if (!ogAudio.isNullOrBlank() && isLikelyAudioUrl(ogAudio)) {
            val resolved = resolveUrl(baseUrl, ogAudio)
            if (resolved != null && !rawByUrl.containsKey(resolved)) {
                addRaw(RawTrack(audioUrl = resolved, title = pageTitle ?: "", imageUrl = ogImage.orEmpty(), rank = order++))
            }
        }
        val pageImage = ld.pageImage ?: ogImage
        val pageArtist = ld.pageArtist
        val pageAlbum = ld.pageAlbum

        val allTracks = rawByUrl.values.mapIndexed { index, raw ->
            val withDefaults = raw.copy(
                artist = raw.artist.ifBlank { pageArtist.orEmpty() },
                album = raw.album?.takeIf { it.isNotBlank() } ?: pageAlbum,
                genres = (raw.genres + ld.pageGenres).distinctBy { it.lowercase(Locale.ROOT) },
                imageUrl = raw.imageUrl.ifBlank { pageImage.orEmpty() },
                dateMs = raw.dateMs ?: ld.pageDate,
                rank = if (raw.rank == Int.MAX_VALUE) index + 1 else raw.rank,
            )
            finalizeRawTrack(withDefaults, sourceName, baseUrl)
        }
        // Radio/stream widgets (live .m3u8) on pages that also expose regular tracks are noise.
        val regularTracks = allTracks.filter { !it.track.streamUrl.contains(".m3u8", ignoreCase = true) }
        val tracks = if (regularTracks.size >= 2) regularTracks else allTracks

        val links = extractLinks(doc, baseUrl)
        val cards = extractCards(doc, baseUrl) + ld.cards
        val nextUrl = findNextPageUrl(doc, baseUrl)
        var search = findSearchForm(doc, baseUrl)
        if (search == null && html.contains("wp-content", ignoreCase = true)) {
            val origin = originOf(baseUrl)
            if (origin != null) search = SiteSearch("$origin/?s={query}")
        }
        val feedLinks = extractFeedLinks(doc, baseUrl)

        return ParsedPage(
            title = pageTitle,
            cards = cards.distinctBy { (it.url ?: it.filterRef ?: it.title).lowercase(Locale.ROOT) },
            tracks = tracks.distinctBy { it.track.streamUrl },
            links = links,
            nextUrl = nextUrl,
            search = search,
            feedLinks = feedLinks,
            albumTitle = pageAlbum,
            artistName = pageArtist,
            imageUrl = pageImage,
            dateMs = ld.pageDate,
            genres = ld.pageGenres,
        )
    }

    // ---------------------------------------------------------------------
    // HTML audio extraction (Jsoup)
    // ---------------------------------------------------------------------

    private fun findHtmlAudioElements(doc: Document): List<Pair<String, Element>> {
        val orderMap = java.util.IdentityHashMap<Element, Int>()
        doc.allElements.forEachIndexed { index, element -> orderMap[element] = index }
        data class Found(val domIndex: Int, val seq: Int, val pair: Pair<String, Element>)
        val found = ArrayList<Found>()
        var seq = 0
        fun add(url: String, el: Element) {
            val resolved = resolveUrl(doc.location(), ExternalParsers.htmlUnescape(url.trim())) ?: return
            if (!isLikelyAudioUrl(resolved)) return
            val domIndex = orderMap[el] ?: Int.MAX_VALUE
            found += Found(domIndex, seq++, resolved to el)
        }
        for (audio in doc.select("audio[src], audio source[src]")) {
            val url = audio.attr("src").ifBlank { audio.absUrl("src") }
            add(url, if (audio.tagName() == "source") audio.parent() ?: audio else audio)
        }
        // Elements with audio URL in data-* attributes (skip "recommended/related" widgets).
        for (el in doc.select("[data-audio-url], [data-audiourl], [data-mp3-url], [data-mp3url], [data-audio-src], [data-audiosrc], [data-play-url], [data-playurl], [data-src], [data-url], [data-audio], [data-mp3]")) {
            if (isRecommendationContext(el)) continue
            val attrs = listOf("data-audio-url", "data-audiourl", "data-mp3-url", "data-mp3url", "data-audio-src", "data-audiosrc", "data-play-url", "data-playurl", "data-src", "data-url", "data-audio", "data-mp3")
            for (attr in attrs) {
                val value = el.attr(attr).trim()
                if (value.isEmpty()) continue
                val candidate = if (value.startsWith("{")) extractAudioFromJsonString(value) else value
                if (candidate != null && isLikelyAudioUrl(candidate)) {
                    add(candidate, el)
                    break
                }
            }
        }
        // Direct audio links.
        for (a in doc.select("a[href]")) {
            val href = a.attr("href").trim()
            if (href.isEmpty()) continue
            val unescaped = ExternalParsers.htmlUnescape(href)
            if (!isLikelyAudioUrl(unescaped) && !unescaped.contains(".mp3", ignoreCase = true)) continue
            val resolved = resolveUrl(doc.location(), unescaped) ?: continue
            if (!isLikelyAudioUrl(resolved)) continue
            val domIndex = orderMap[a] ?: Int.MAX_VALUE
            found += Found(domIndex, seq++, resolved to a)
        }
        return found.sortedWith(compareBy({ it.domIndex }, { it.seq })).map { it.pair }
    }

    private fun isRecommendationContext(el: Element): Boolean {
        var p: Element? = el
        var depth = 0
        while (p != null && depth < 6) {
            val tag = p.tagName().lowercase(Locale.ROOT)
            if (tag == "footer") return true
            val tokens = p.classNames().map { it.lowercase(Locale.ROOT) } + p.id().lowercase(Locale.ROOT)
            if (tokens.any { t -> Regex("(recommend|related|similar|you-may|youmay|more-from|morefrom|also-like|alsolike)").containsMatchIn(t) }) return true
            p = p.parent()
            depth++
        }
        return false
    }

    private fun extractAudioFromJsonString(raw: String): String? {
        val decoded = ExternalParsers.htmlUnescape(raw)
        return runCatching {
            val el = JsonParser.parseString(decoded)
            findAudioUrlDirect(el)
        }.getOrNull()
    }

    private fun extractRawFromElement(start: Element, audioUrl: String, baseUrl: String, sourceName: String, order: Int): RawTrack {
        val container = findTrackContainer(start)
        val title = extractTitle(container, audioUrl)
        val artist = extractArtist(container, title)
        val genres = extractGenres(container, title, artist)
        val image = extractImage(container)
        val duration = extractDuration(container)
        val pageUrl = extractPageUrl(container, baseUrl)
        val album = findByClassTokens(container, albumClassTokens)?.text()?.let { cleanText(it) }?.takeIf { it.length in 1..80 }
            ?: start.attr("data-albumtitle").takeIf { it.isNotBlank() }
            ?: container.attr("data-albumtitle").takeIf { it.isNotBlank() }
        return RawTrack(
            audioUrl = audioUrl,
            title = title,
            artist = artist,
            album = album,
            genres = genres,
            imageUrl = image.orEmpty(),
            durationMs = duration,
            pageUrl = pageUrl,
            rank = order + 1,
        )
    }

    private fun findTrackContainer(start: Element): Element {
        var current = start
        var best: Element? = null
        var bestScore = 0
        var depth = 0
        while (depth < 7) {
            val parent = current.parent() ?: break
            val tag = parent.tagName().lowercase(Locale.ROOT)
            if (tag == "body" || tag == "html" || tag == "#root" || tag == "main") break
            val textLen = parent.text().length
            if (textLen > 900) break
            val score = containerScore(parent)
            if (score > bestScore) {
                bestScore = score
                best = parent
            }
            // Only stop early once the container has both structure and a recognizable title.
            if (score >= 4 && quickTitle(parent) != null) break
            if (score >= 8) break
            current = parent
            depth++
        }
        if (best != null) return best
        val p = start.parent()
        return if (p == null || p.tagName().equals("body", true) || p.tagName().equals("html", true)) start else p
    }

    private fun containerScore(el: Element): Int {
        var score = 0
        if (quickTitle(el) != null) score += 2
        if (quickArtist(el) != null) score += 1
        if (quickDuration(el) != null) score += 1
        if (quickImage(el) != null) score += 1
        if (quickDetailAnchor(el) != null) score += 1
        if (quickGenreNodes(el)) score += 1
        val tag = el.tagName().lowercase(Locale.ROOT)
        if (tag == "li" || tag == "tr" || tag == "article") score += 1
        val textLen = el.text().length
        if (textLen in 3..500) score += 1
        return score
    }

    private fun quickTitle(el: Element): String? {
        val found = findByClassTokens(el, titleClassTokens)
        if (found != null) {
            val t = cleanText(found.text()).ifBlank { cleanText(found.attr("title")) }
            if (isMeaningfulTitle(t)) return t
        }
        val heading = el.selectFirst("h1, h2, h3, h4, h5")
        if (heading != null) {
            val t = cleanText(heading.text())
            if (isMeaningfulTitle(t)) return t
        }
        val tag = el.tagName().lowercase(Locale.ROOT)
        if (tag == "tr" || tag == "li" || tag == "article") {
            rowTitleLike(el)?.let { return it }
        }
        return null
    }

    /** Best-effort title for table rows / list items whose title is plain text in a cell. */
    private fun rowTitleLike(el: Element): String? {
        for (cell in el.select("td, th, strong, b, span, p")) {
            if (cell.selectFirst("audio") != null) continue
            val text = cleanText(cell.ownText()).trim()
            if (text.length !in 2..100) continue
            if (Regex("^\\d{1,2}:\\d{2}(:\\d{2})?$").matches(text)) continue
            if (genericTitleRegex.matches(text) || genericCardTitleRegex.matches(text)) continue
            if (text.length <= 25 && text.lowercase(Locale.ROOT).contains("kbps")) continue
            if (cell.selectFirst("a[href]")?.attr("href")?.let { isLikelyAudioUrl(it) } == true) continue
            return text
        }
        return null
    }

    private fun quickArtist(el: Element): String? {
        val found = findByClassTokens(el, artistClassTokens) ?: return null
        val t = cleanText(found.text()).ifBlank { cleanText(found.attr("title")) }
        return t.takeIf { it.length in 1..80 }
    }

    private fun quickDuration(el: Element): Long? {
        val found = findByClassTokens(el, durationClassTokens)
        if (found != null) {
            parseFlexibleDurationMs(found.text())?.let { if (it > 0) return it }
        }
        val m = Regex("\\b(\\d{1,2}):([0-5]\\d)\\b").find(el.text()) ?: return null
        val mins = m.groupValues[1].toLongOrNull() ?: return null
        val secs = m.groupValues[2].toLongOrNull() ?: return null
        return (mins * 60 + secs) * 1000L
    }

    private fun quickImage(el: Element): String? = extractImage(el)

    private fun quickDetailAnchor(el: Element): Element? {
        for (a in el.select("a[href]")) {
            val abs = a.absUrl("href").ifBlank { a.attr("href") }
            if (abs.isBlank() || isLikelyAudioUrl(abs)) continue
            if (linkContextHint(a).isNotEmpty()) continue
            if (classifyUrl(abs, a.text(), linkContextHint(a)) != SiteSectionKind.OTHER) continue
            if (a.text().isBlank() && a.selectFirst("img") == null) continue
            return a
        }
        return null
    }

    private fun quickGenreNodes(el: Element): Boolean {
        for (child in el.allElements) {
            val toks = child.classNames().map { it.lowercase(Locale.ROOT) } + child.id().lowercase(Locale.ROOT)
            if (toks.any { t -> genreClassTokens.any { t.contains(it) } }) return true
        }
        return false
    }

    private fun extractTitle(container: Element, audioUrl: String): String {
        // 1. Title-like class / id tokens.
        val byClass = findByClassTokens(container, titleClassTokens, rejectTokens = listOf("subtitle", "artist", "author", "album", "playlist"))
        if (byClass != null) {
            val t = cleanText(byClass.text()).ifBlank { cleanText(byClass.attr("title")) }
            if (isMeaningfulTitle(t)) return t
        }
        // 2. The container itself is an audio link.
        if (container.tagName().equals("a", true)) {
            val t = cleanText(container.text()).ifBlank { cleanText(container.attr("title")) }
            if (isMeaningfulTitle(t)) return t
        }
        // 3. Headings.
        for (h in container.select("h1, h2, h3, h4, h5")) {
            val t = cleanText(h.text())
            if (isMeaningfulTitle(t)) return t
        }
        // 4. Links to a track detail page (with text or title attribute or image alt).
        for (a in container.select("a[href]")) {
            val abs = a.absUrl("href").ifBlank { a.attr("href") }
            if (abs.isBlank() || isLikelyAudioUrl(abs)) continue
            val hint = linkContextHint(a)
            if (hint.isNotEmpty()) continue
            if (classifyUrl(abs, a.text(), hint) != SiteSectionKind.OTHER) continue
            val t = cleanText(a.text()).ifBlank { cleanText(a.attr("title")) }.ifBlank {
                cleanText(a.selectFirst("img[alt]")?.attr("alt").orEmpty())
            }
            if (isMeaningfulTitle(t)) return t
        }
        // 5. Container title attribute / image alt.
        val containerTitle = cleanText(container.attr("title"))
        if (isMeaningfulTitle(containerTitle)) return containerTitle
        for (img in container.select("img[alt]")) {
            val alt = cleanText(img.attr("alt"))
            if (alt.contains("waveform", true) || alt.contains("icon", true)) continue
            if (isMeaningfulTitle(alt)) return alt
        }
        // 6. Table rows / list items with plain-text titles.
        val tag = container.tagName().lowercase(Locale.ROOT)
        if (tag == "tr" || tag == "li" || tag == "article") {
            rowTitleLike(container)?.let { return it }
        }
        // 7. File name fallback.
        val fallback = fileNameTitle(audioUrl)
        return if (isMeaningfulTitle(fallback)) fallback else fallback.ifBlank { "Audio track" }
    }

    private fun extractArtist(container: Element, title: String): String {
        // Collect class-based candidates, skipping wrappers that contain the track title as well.
        for (el in container.allElements) {
            val tag = el.tagName().lowercase(Locale.ROOT)
            if (tag == "script" || tag == "style" || tag == "audio" || tag == "source" || tag == "body" || tag == "html") continue
            val names = el.classNames().map { it.lowercase(Locale.ROOT) } + el.id().lowercase(Locale.ROOT).split('-', '_')
            if (names.none { n -> artistClassTokens.any { n.contains(it) } }) continue
            var t = cleanText(el.text()).trim()
            if (t.isBlank()) t = cleanText(el.attr("title")).trim()
            if (t.length !in 1..80 || genericTitleRegex.matches(t)) continue
            if (t.equals(title, true)) continue
            if (title.isNotBlank() && t.length > title.length && t.contains(title, true)) {
                // e.g. a wrapper like "Motivate Me Mixaund": drop the title part if possible.
                val rest = t.replace(title, "", ignoreCase = true).trim(' ', '-', '–', '—', '·', '|', '/', ',')
                if (rest.length in 1..80 && !rest.equals(t, true)) return rest
                continue
            }
            return t
        }
        for (a in container.select("a[href]")) {
            val href = a.attr("href").lowercase(Locale.ROOT)
            if (href.contains("/artist") || href.contains("/author") || href.contains("/performer") || href.contains("/band/") || href.contains("исполнител")) {
                val t = cleanText(a.text()).ifBlank { cleanText(a.attr("title")) }.trim()
                if (t.length in 1..80 && !t.equals(title, true)) return t
            }
        }
        val dataArtist = container.attr("data-artist").ifBlank { container.attr("data-author") }
        if (dataArtist.isNotBlank() && dataArtist.length <= 80) return cleanText(dataArtist)
        return ""
    }

    private fun extractGenres(container: Element, title: String, artist: String): List<String> {
        val out = LinkedHashSet<String>()
        fun add(raw: String) {
            val g = cleanText(raw).trim(' ', ',', ';', '·', '|', '/', '#')
            if (g.length !in 2..32) return
            if (g.equals(title, true) || g.equals(artist, true)) return
            if (genericTitleRegex.matches(g)) return
            if (g.startsWith("http", true)) return
            if (g.contains("kbps", true) || g.contains("download", true) || g.contains("скачать", true)) return
            val existing = out.firstOrNull { it.equals(g, true) }
            if (existing == null) out += g
        }
        for (el in container.allElements) {
            val toks = el.classNames().map { it.lowercase(Locale.ROOT) } + el.id().lowercase(Locale.ROOT)
            if (!toks.any { t -> genreClassTokens.any { t.contains(it) } }) continue
            val anchors = el.select("a[href]")
            if (anchors.isNotEmpty()) {
                anchors.forEach { a -> add(a.text()) }
            } else {
                el.text().split(',', '·', '|', '/').forEach { add(it) }
            }
            if (out.size >= 6) break
        }
        if (out.size < 4) {
            for (a in container.select("a[href]")) {
                val href = a.attr("href").lowercase(Locale.ROOT)
                if (href.contains("/genre") || href.contains("/tag") || href.contains("/category") || href.contains("genre=") || href.contains("mood")) {
                    add(a.text())
                }
                if (out.size >= 6) break
            }
        }
        return out.take(6)
    }

    private fun extractImage(container: Element): String? {
        for (img in container.select("img")) {
            val parentTokens = generateSequence(img.parent()) { it.parent() }.take(3)
                .flatMap { p -> p.classNames().map { it.lowercase(Locale.ROOT) } + p.id().lowercase(Locale.ROOT) }
                .toList()
            if (parentTokens.any { it.contains("waveform") || it.contains("wave-") || it == "wave" }) continue
            val alt = img.attr("alt").lowercase(Locale.ROOT)
            if (alt.contains("waveform") || alt.contains("icon") || alt.contains("logo")) continue
            val cls = img.classNames().joinToString(" ").lowercase(Locale.ROOT)
            if (cls.contains("icon") || cls.contains("logo") || cls.contains("spinner") || cls.contains("avatar")) continue
            val w = img.attr("width").toIntOrNull() ?: 0
            val h = img.attr("height").toIntOrNull() ?: 0
            if (w in 1..40 && h in 1..40) continue
            val src = img.attr("src").ifBlank { img.attr("data-src") }.ifBlank { img.attr("data-lazy-src") }.trim()
            if (src.isEmpty() || src.startsWith("data:") || src.contains(".svg", true) || src.contains("logo", true) || src.contains("icon", true)) continue
            val resolved = img.absUrl("src").ifBlank { resolveUrl(container.baseUri(), src) } ?: continue
            return resolved
        }
        return null
    }

    private fun extractDuration(container: Element): Long? {
        val found = findByClassTokens(container, durationClassTokens)
        if (found != null) {
            parseFlexibleDurationMs(found.text())?.let { if (it > 0) return it }
        }
        val m = Regex("\\b(\\d{1,2}):([0-5]\\d)\\b").find(container.text()) ?: return null
        val mins = m.groupValues[1].toLongOrNull() ?: return null
        val secs = m.groupValues[2].toLongOrNull() ?: return null
        return (mins * 60 + secs) * 1000L
    }

    private fun extractPageUrl(container: Element, baseUrl: String): String? {
        if (container.tagName().equals("a", true)) return null
        for (a in container.select("a[href]")) {
            val abs = a.absUrl("href").ifBlank { resolveUrl(baseUrl, a.attr("href")) ?: continue }
            if (isLikelyAudioUrl(abs)) continue
            if (hostKey(abs) != hostKey(baseUrl)) continue
            if (classifyUrl(abs, a.text()) != SiteSectionKind.OTHER) continue
            return abs.substringBefore('#')
        }
        return null
    }

    private fun findByClassTokens(container: Element, tokens: List<String>, rejectTokens: List<String> = emptyList()): Element? {
        for (el in container.allElements) {
            val tag = el.tagName().lowercase(Locale.ROOT)
            if (tag == "script" || tag == "style" || tag == "audio" || tag == "source" || tag == "body" || tag == "html") continue
            val names = el.classNames().map { it.lowercase(Locale.ROOT) } + el.id().lowercase(Locale.ROOT).split('-', '_')
            if (names.none { n -> tokens.any { n.contains(it) } && rejectTokens.none { n.contains(it) } }) continue
            val text = cleanText(el.text())
            val titleAttr = cleanText(el.attr("title"))
            val altAttr = cleanText(el.attr("alt"))
            if (text.length > 180 && titleAttr.isBlank()) continue
            if (text.isNotBlank() || titleAttr.isNotBlank() || altAttr.isNotBlank()) return el
        }
        return null
    }

    private fun isMeaningfulTitle(raw: String): Boolean {
        val t = raw.trim()
        if (t.length < 2 || t.length > 160) return false
        if (genericTitleRegex.matches(t)) return false
        val lower = t.lowercase(Locale.ROOT)
        if (genericTitlePrefixes.any { lower.startsWith(it) && t.length <= 30 }) return false
        if (t.length <= 25 && lower.contains("kbps")) return false
        if (Regex("^[\\d\\s.,:/\\-+]+$").matches(t)) return false
        if (lower.startsWith("http://") || lower.startsWith("https://")) return false
        return true
    }

    private fun extractRawTrackFromJsonObject(obj: JsonObject, baseUrl: String): RawTrack? {
        val audio = findAudioUrlDirect(obj) ?: return null
        val resolvedAudio = resolveJsonUrl(baseUrl, audio) ?: return null
        if (!isLikelyAudioUrl(audio) && !isLikelyAudioUrl(resolvedAudio)) return null
        val title = jsonString(obj, titleKeys, allowRendered = true)
        if (title.isNullOrBlank()) return null
        val artist = jsonString(obj, artistKeys, allowRendered = false).orEmpty()
        val album = jsonString(obj, albumKeys, allowRendered = true)
        val genres = jsonStringList(obj, genreKeys)
        val dateMs = jsonDateMs(obj, dateKeys)
        val image = jsonImage(obj)?.let { resolveJsonUrl(baseUrl, it) }.orEmpty()
        val duration = jsonDurationMs(obj)
        val pageUrl = jsonPageUrl(obj, baseUrl)
        val score = jsonScore(obj, scoreKeys)
        return RawTrack(
            audioUrl = resolvedAudio,
            title = ExternalParsers.htmlUnescape(cleanText(title)),
            artist = ExternalParsers.htmlUnescape(cleanText(artist)),
            album = album?.let { ExternalParsers.htmlUnescape(cleanText(it)) }?.takeIf { it.isNotBlank() },
            genres = genres,
            dateMs = dateMs,
            imageUrl = image,
            durationMs = duration,
            pageUrl = pageUrl,
            score = score,
        )
    }

    // ---------------------------------------------------------------------
    // Embedded JSON (scripts, RSC payloads, data-* JSON attributes)
    // ---------------------------------------------------------------------

    private fun scanEmbeddedJsonTracks(html: String, baseUrl: String): List<RawTrack> {
        val lower = html.lowercase(Locale.ROOT)
        if (!lower.contains("mp3") && !lower.contains("m3u8") && !lower.contains("stream") && !lower.contains("audio") && !lower.contains("podcast")) {
            return emptyList()
        }
        val variants = listOf(
            html,
            html.replace("\\/", "/"),
            html.replace("\\\"", "\""),
            html.replace("\\/", "/").replace("\\\"", "\""),
            ExternalParsers.htmlUnescape(html),
            ExternalParsers.htmlUnescape(html).replace("\\/", "/"),
        ).distinct()

        val out = LinkedHashMap<String, RawTrack>()
        val maxSpan = 8000
        for (text in variants) {
            val triedInVariant = HashSet<String>()
            for (m in urlInTextRegex.findAll(text)) {
                var url = ExternalParsers.htmlUnescape(m.value).trim().trimEnd(',', ')', ']', '}', '.', ';')
                if (url.startsWith("//")) url = "https:" + url
                if (!isLikelyAudioUrl(url)) continue
                val norm = url.substringBefore('#')
                if (!triedInVariant.add(norm)) continue
                // Find the closing quote after the URL so backward scanning starts outside the string.
                var after = m.range.last + 1
                while (after < text.length && text[after] != '"' && text[after] != '\'' && after - m.range.last < 4) after++
                val objects = findEnclosingJsonObjects(text, (after + 1).coerceAtMost(text.length), maxLevels = 4, maxSpan = maxSpan)
                var candidate: RawTrack? = null
                val defaults = RawContext()
                for (obj in objects) {
                    if (candidate == null) {
                        val t = extractRawTrackFromJsonObject(obj, baseUrl)
                        if (t != null && isMeaningfulTitle(t.title)) {
                            candidate = t
                            continue
                        }
                    }
                    mergeContext(defaults, extractJsonContextDefaults(obj))
                }
                if (candidate == null) {
                    // Bare audio URL (e.g. inside an inline script) without surrounding JSON object.
                    // URLs that are clearly values of a JSON field (including escaped RSC payloads) are skipped
                    // here; structured variants handle them.
                    if (audioExtRegex.containsMatchIn(norm) && !looksLikeJsonFieldValue(text, m.range.first)) {
                        val resolved = resolveUrl(baseUrl, norm) ?: continue
                        if (out.containsKey(resolved)) continue
                        candidate = RawTrack(audioUrl = resolved, title = "", imageUrl = "")
                    } else {
                        continue
                    }
                } else {
                    // Ensure the context artist/album/date is applied when missing.
                    candidate = applyContext(candidate, defaults)
                }
                val key = candidate.audioUrl
                val existing = out[key]
                if (existing == null) {
                    if (candidate.rank == Int.MAX_VALUE) candidate.rank = out.size + 1
                    out[key] = candidate
                } else {
                    mergeRawInto(existing, candidate)
                }
                if (out.size >= 400) return out.values.toList()
            }
        }
        return out.values.toList()
    }

    private data class RawContext(
        var artist: String = "",
        var album: String? = null,
        var dateMs: Long? = null,
        var imageUrl: String = "",
        var genres: List<String> = emptyList(),
    )

    private fun applyContext(raw: RawTrack, ctx: RawContext): RawTrack {
        val copy = raw.copy(
            artist = raw.artist.ifBlank { ctx.artist },
            album = raw.album?.takeIf { it.isNotBlank() } ?: ctx.album,
            dateMs = raw.dateMs ?: ctx.dateMs,
            imageUrl = raw.imageUrl.ifBlank { ctx.imageUrl },
            genres = (raw.genres + ctx.genres).distinctBy { it.lowercase(Locale.ROOT) },
        )
        return copy
    }

    private fun mergeContext(target: RawContext, source: RawContext) {
        if (target.artist.isBlank() && source.artist.isNotBlank()) target.artist = source.artist
        if (target.album.isNullOrBlank() && !source.album.isNullOrBlank()) target.album = source.album
        if (target.dateMs == null && source.dateMs != null) target.dateMs = source.dateMs
        if (target.imageUrl.isBlank() && source.imageUrl.isNotBlank()) target.imageUrl = source.imageUrl
        if (target.genres.isEmpty() && source.genres.isNotEmpty()) target.genres = source.genres
    }

    /** Extracts container-level defaults (artist / album / date / genres / cover) from an outer JSON object. */
    private fun extractJsonContextDefaults(obj: JsonObject): RawContext {
        val ctx = RawContext()
        // Direct artist string/object (skip if it is a track-like primitive? only string/object with name).
        for (key in listOf("artist", "band_name", "bandName", "author", "album_artist")) {
            val el = obj.get(key) ?: continue
            val s = jsonElementToName(el)
            if (!s.isNullOrBlank() && s.length <= 80) {
                ctx.artist = ExternalParsers.htmlUnescape(cleanText(s))
                break
            }
        }
        // Album title: explicit album keys, or nested "current"/"album"/"release" title for containers.
        for (key in listOf("album_title", "albumTitle", "album_name", "collection_title", "playlist_title", "title")) {
            if (key == "title" && !looksLikeContainerJson(obj)) continue
            val el = obj.get(key) ?: continue
            if (el.isJsonPrimitive) {
                val s = cleanText(el.asString)
                if (s.length in 1..120) {
                    ctx.album = ExternalParsers.htmlUnescape(s)
                    break
                }
            }
        }
        if (ctx.album.isNullOrBlank()) {
            for (subKey in listOf("current", "album", "release", "playlist", "collection")) {
                val sub = obj.get(subKey)?.takeIf { it.isJsonObject }?.asJsonObject ?: continue
                val t = jsonString(sub, listOf("title", "name", "album_title"), allowRendered = true)
                if (!t.isNullOrBlank()) {
                    ctx.album = ExternalParsers.htmlUnescape(cleanText(t))
                    if (ctx.artist.isBlank()) {
                        jsonString(sub, listOf("artist", "band_name", "author", "artistName"), allowRendered = false)
                            ?.takeIf { it.isNotBlank() }?.let { ctx.artist = ExternalParsers.htmlUnescape(cleanText(it)) }
                    }
                    break
                }
            }
        }
        for (key in listOf("album_release_date", "release_date", "publish_date", "datePublished", "date", "last_modified")) {
            val s = obj.get(key)?.takeIf { it.isJsonPrimitive }?.let { runCatching { it.asString }.getOrNull() } ?: continue
            parseDateMs(s)?.let { ctx.dateMs = it; break }
        }
        if (ctx.dateMs == null) {
            for (subKey in listOf("current", "album", "release")) {
                val sub = obj.get(subKey)?.takeIf { it.isJsonObject }?.asJsonObject ?: continue
                val parsed = jsonDateMs(sub, dateKeys)
                if (parsed != null) { ctx.dateMs = parsed; break }
            }
        }
        if (looksLikeContainerJson(obj)) {
            val genres = jsonStringList(obj, genreKeys)
            if (genres.isNotEmpty()) ctx.genres = genres
            val image = jsonImage(obj)?.let { resolveJsonUrlSafe(it) }
            if (!image.isNullOrBlank()) ctx.imageUrl = image
        }
        return ctx
    }

    private fun looksLikeContainerJson(obj: JsonObject): Boolean {
        if (obj.has("trackinfo") || obj.has("tracks") || obj.has("items") || obj.has("songs") || obj.has("entries")) return true
        if (obj.has("current") && obj.get("current")?.isJsonObject == true) return true
        return false
    }

    private fun resolveJsonUrlSafe(raw: String): String? = if (raw.startsWith("http://") || raw.startsWith("https://")) raw else null

    /** True when the URL at [urlStart] is directly preceded by a JSON `"key": "` pattern. */
    private fun looksLikeJsonFieldValue(text: String, urlStart: Int): Boolean {
        val from = (urlStart - 48).coerceAtLeast(0)
        val prefix = text.substring(from, urlStart)
        return Regex("[:]\\s*(?:&quot;|\\\\?[\"'])?\\s*$").containsMatchIn(prefix) ||
            Regex("[:]\\\\[\"']\\s*$").containsMatchIn(prefix)
    }

    private fun findEnclosingJsonObjects(text: String, fromIndex: Int, maxLevels: Int, maxSpan: Int): List<JsonObject> {
        val result = ArrayList<JsonObject>(maxLevels)
        var pos = fromIndex.coerceIn(0, text.length)
        var level = 0
        while (level < maxLevels && pos > 0) {
            val start = findEnclosingObjectStart(text, pos, maxSpan) ?: break
            val end = findMatchingBrace(text, start, maxSpan = 60000) ?: break
            val sub = text.substring(start, end + 1)
            val parsed = runCatching { JsonParser.parseString(sub) }.getOrNull()
            if (parsed != null && parsed.isJsonObject) result += parsed.asJsonObject
            pos = start - 1
            level++
        }
        return result
    }

    /**
     * Scans backwards from [fromIndex] (which must be outside a JSON string) and returns the index of
     * the `{` that opens the enclosing object, skipping braces inside strings and nested closed objects.
     */
    private fun findEnclosingObjectStart(text: String, fromIndex: Int, maxScan: Int): Int? {
        var i = fromIndex.coerceAtMost(text.length) - 1
        val lowerBound = (fromIndex - maxScan).coerceAtLeast(0)
        var inString = false
        var depth = 0
        while (i >= lowerBound) {
            val c = text[i]
            if (c == '"') {
                val escaped = isEscaped(text, i)
                if (!escaped) inString = !inString
            } else if (!inString) {
                when (c) {
                    '}' -> depth++
                    '{' -> {
                        if (depth == 0) return i
                        depth--
                    }
                }
            }
            i--
        }
        return null
    }

    private fun isEscaped(text: String, index: Int): Boolean {
        var backslashes = 0
        var i = index - 1
        while (i >= 0 && text[i] == '\\') {
            backslashes++
            i--
        }
        return backslashes % 2 == 1
    }

    private fun findMatchingBrace(text: String, start: Int, maxSpan: Int): Int? {
        var depth = 0
        var inString = false
        val limit = (start + maxSpan).coerceAtMost(text.length)
        var i = start
        while (i < limit) {
            val c = text[i]
            if (c == '"') {
                if (!isEscaped(text, i)) inString = !inString
            } else if (!inString) {
                when (c) {
                    '{' -> depth++
                    '}' -> {
                        depth--
                        if (depth == 0) return i
                    }
                }
            }
            i++
        }
        return null
    }

    // ---------------------------------------------------------------------
    // JSON-LD
    // ---------------------------------------------------------------------

    private data class LdResult(
        val rawTracks: List<RawTrack> = emptyList(),
        val metaTracks: List<RawTrack> = emptyList(),
        val cards: List<SiteCard> = emptyList(),
        val pageAlbum: String? = null,
        val pageArtist: String? = null,
        val pageImage: String? = null,
        val pageDate: Long? = null,
        val pageGenres: List<String> = emptyList(),
    )

    private data class LdAlbum(
        val title: String,
        val artist: String?,
        val imageUrl: String?,
        val genres: List<String>,
        val dateMs: Long?,
        val url: String?,
        val numTracks: Int?,
        val trackTitles: List<String>,
        val trackMetas: List<RawTrack>,
    )

    private fun collectJsonLd(doc: Document, baseUrl: String, sourceName: String): LdResult {
        val scripts = doc.select("script[type=application/ld+json]")
        if (scripts.isEmpty()) return LdResult()
        val rawTracks = ArrayList<RawTrack>()
        val metaTracks = ArrayList<RawTrack>()
        val cards = ArrayList<SiteCard>()
        val albums = ArrayList<LdAlbum>()
        var pageName: String? = null
        var pageImage: String? = null
        var pageDate: Long? = null
        val pageGenres = ArrayList<String>()

        fun addGenres(target: MutableList<String>, list: List<String>) {
            list.forEach { g ->
                if (g.isNotBlank() && target.none { it.equals(g, true) }) target += g
            }
        }

        fun walk(el: JsonElement, depth: Int) {
            if (depth > 12) return
            when {
                el.isJsonArray -> el.asJsonArray.forEach { walk(it, depth + 1) }
                el.isJsonObject -> {
                    val obj = el.asJsonObject
                    val types = when (val t = obj.get("@type")) {
                        null -> emptyList()
                        is JsonArray -> t.mapNotNull { runCatching { it.asString }.getOrNull() }
                        else -> listOfNotNull(runCatching { t.asString }.getOrNull())
                    }
                    val typeSet = types.map { it.lowercase(Locale.ROOT) }.toSet()
                    when {
                        typeSet.any { it == "musicrecording" || it == "audioobject" || it == "podcastepisode" || it == "musiccomposition" } -> {
                            val raw = extractRawTrackFromJsonObject(obj, baseUrl)
                            if (raw != null) {
                                rawTracks += raw
                                metaTracks += raw
                            } else {
                                extractLdMetaTrack(obj, baseUrl)?.let { metaTracks += it }
                            }
                        }

                        typeSet.any { it == "musicalbum" || it == "musicplaylist" || it == "podcastseries" } -> {
                            val isPlaylist = typeSet.any { it == "musicplaylist" }
                            val album = parseLdAlbum(obj, baseUrl)
                            if (album != null) {
                                albums += album
                                metaTracks += album.trackMetas
                                val card = SiteCard(
                                    title = album.title,
                                    kind = if (isPlaylist) ExternalCardKind.COLLECTION else ExternalCardKind.ALBUM,
                                    url = album.url ?: baseUrl,
                                    subtitle = album.artist,
                                    imageUrl = album.imageUrl,
                                    count = album.numTracks ?: album.trackMetas.size.takeIf { it > 0 },
                                )
                                cards += card
                            }
                        }

                        typeSet.any { it == "musicgroup" || it == "person" || it == "organization" } && obj.has("name") -> {
                            // Artist metadata is synthesized from tracks; keep page image fallback.
                            if (pageImage == null) pageImage = jsonImage(obj)?.let { resolveJsonUrl(baseUrl, it) }
                        }

                        typeSet.any { it == "itemlist" } -> {
                            val items = obj.get("itemListElement")?.takeIf { it.isJsonArray }?.asJsonArray
                            items?.forEach { itemEl ->
                                val node = itemEl.takeIf { it.isJsonObject }?.asJsonObject?.get("item")?.takeIf { it.isJsonObject }?.asJsonObject
                                    ?: itemEl.takeIf { it.isJsonObject }?.asJsonObject
                                if (node != null) walk(node, depth + 1)
                            }
                        }

                        typeSet.any { it == "collectionpage" || it == "webpage" || it == "website" || it == "searchresultspage" || it == "profilepage" } -> {
                            if (pageName == null) pageName = jsonString(obj, listOf("name", "headline"), allowRendered = true)?.takeIf { it.isNotBlank() }
                            if (pageImage == null) pageImage = jsonImage(obj)?.let { resolveJsonUrl(baseUrl, it) }
                            if (pageDate == null) pageDate = jsonDateMs(obj, listOf("datePublished", "dateModified", "dateCreated"))
                            addGenres(pageGenres, jsonStringList(obj, genreKeys))
                        }
                    }
                    // Traverse nested structures (e.g. @graph, track list, mainEntity).
                    val skipKeys = setOf("@context", "track", "itemListElement")
                    for ((key, value) in obj.entrySet()) {
                        if (key in skipKeys) continue
                        if (value.isJsonObject || value.isJsonArray) walk(value, depth + 1)
                    }
                    if (typeSet.none { it == "itemlist" }) {
                        obj.get("itemListElement")?.let { walk(it, depth + 1) }
                    }
                }
            }
        }

        for (script in scripts) {
            val text = script.data().trim()
            if (text.isEmpty()) continue
            val element = runCatching { JsonParser.parseString(text) }.getOrNull() ?: continue
            walk(element, 0)
        }
        if (rawTracks.isEmpty() && metaTracks.isEmpty() && albums.isEmpty()) return LdResult()

        // Page-level info: single album/playlist node gives defaults for the whole page.
        val singleAlbum = albums.singleOrNull()
        val allGenreSets = albums.flatMap { it.genres }
        return LdResult(
            rawTracks = rawTracks,
            metaTracks = metaTracks,
            cards = cards,
            pageAlbum = singleAlbum?.title ?: pageName?.takeIf { albums.isNotEmpty() },
            pageArtist = singleAlbum?.artist ?: albums.mapNotNull { it.artist }.distinct().singleOrNull(),
            pageImage = singleAlbum?.imageUrl ?: pageImage,
            pageDate = singleAlbum?.dateMs,
            pageGenres = allGenreSets.distinctBy { it.lowercase(Locale.ROOT) }.take(8),
        )
    }

    private fun parseLdAlbum(obj: JsonObject, baseUrl: String): LdAlbum? {
        val title = jsonString(obj, listOf("name", "headline"), allowRendered = true)?.takeIf { it.isNotBlank() } ?: return null
        val artist = jsonArtistName(obj.get("byArtist")) ?: jsonArtistName(obj.get("author"))
        val image = jsonImage(obj)?.let { resolveJsonUrl(baseUrl, it) }
        val genres = (jsonStringList(obj, listOf("keywords", "genre", "genres"))).take(8)
        val dateMs = jsonDateMs(obj, listOf("datePublished", "dateCreated", "releaseDate", "dateModified"))
        val url = runCatching { obj.get("@id")?.asString }.getOrNull()?.let { resolveJsonUrl(baseUrl, it) }
            ?: runCatching { obj.get("mainEntityOfPage")?.asString }.getOrNull()?.let { resolveJsonUrl(baseUrl, it) }
            ?: runCatching { obj.get("url")?.asString }.getOrNull()?.let { resolveJsonUrl(baseUrl, it) }
        val numTracks = runCatching { obj.get("numTracks")?.asInt }.getOrNull()
        val trackTitles = ArrayList<String>()
        val metas = ArrayList<RawTrack>()

        val trackEl = obj.get("track")
        val nodes = ArrayList<JsonObject>()
        when {
            trackEl == null -> {}
            trackEl.isJsonArray -> trackEl.asJsonArray.forEach { el ->
                if (el.isJsonObject) {
                    val o = el.asJsonObject
                    val item = o.get("item")?.takeIf { it.isJsonObject }?.asJsonObject
                    nodes += item ?: o
                }
            }
            trackEl.isJsonObject -> {
                val t = trackEl.asJsonObject
                val list = t.get("itemListElement")?.takeIf { it.isJsonArray }?.asJsonArray
                if (list != null) {
                    list.forEach { el ->
                        val o = el.takeIf { it.isJsonObject }?.asJsonObject
                        val item = o?.get("item")?.takeIf { it.isJsonObject }?.asJsonObject
                        if (item != null) nodes += item else if (o != null) nodes += o
                    }
                } else {
                    nodes += t
                }
            }
        }
        for (node in nodes) {
            val name = jsonString(node, listOf("name", "title"), allowRendered = true)?.let { cleanText(it) }?.takeIf { it.isNotBlank() } ?: continue
            trackTitles += name
            val rawAudio = extractRawTrackFromJsonObject(node, baseUrl)
            val duration = jsonDurationMs(node)
            val metaUrl = runCatching { node.get("@id")?.asString }.getOrNull()?.let { resolveJsonUrl(baseUrl, it) }
                ?: runCatching { node.get("url")?.asString }.getOrNull()?.let { resolveJsonUrl(baseUrl, it) }
            val meta = rawAudio ?: RawTrack(
                audioUrl = "",
                title = name,
                artist = artist.orEmpty(),
                album = title,
                genres = genres,
                dateMs = dateMs,
                imageUrl = image.orEmpty(),
                durationMs = duration,
                pageUrl = metaUrl,
                trackUrl = metaUrl,
            )
            if (meta.artist.isBlank() && artist != null) meta.artist = artist
            if (meta.album.isNullOrBlank()) meta.album = title
            if (meta.genres.isEmpty()) meta.genres = genres
            if (meta.dateMs == null) meta.dateMs = dateMs
            if (meta.imageUrl.isBlank() && image != null) meta.imageUrl = image
            if (meta.durationMs == null && duration != null) meta.durationMs = duration
            metas += meta
        }
        return LdAlbum(
            title = ExternalParsers.htmlUnescape(cleanText(title)),
            artist = artist,
            imageUrl = image,
            genres = genres,
            dateMs = dateMs,
            url = url,
            numTracks = numTracks,
            trackTitles = trackTitles,
            trackMetas = metas,
        )
    }

    private fun extractLdMetaTrack(obj: JsonObject, baseUrl: String): RawTrack? {
        val name = jsonString(obj, listOf("name", "title"), allowRendered = true)?.let { cleanText(it) }?.takeIf { it.isNotBlank() } ?: return null
        val artist = jsonArtistName(obj.get("byArtist")) ?: jsonArtistName(obj.get("author"))
        val url = runCatching { obj.get("@id")?.asString }.getOrNull()?.let { resolveJsonUrl(baseUrl, it) }
            ?: runCatching { obj.get("url")?.asString }.getOrNull()?.let { resolveJsonUrl(baseUrl, it) }
        return RawTrack(
            audioUrl = "",
            title = name,
            artist = artist.orEmpty(),
            genres = jsonStringList(obj, genreKeys),
            dateMs = jsonDateMs(obj, dateKeys),
            durationMs = jsonDurationMs(obj),
            pageUrl = url,
            trackUrl = url,
        )
    }

    private fun applyJsonLdMeta(rawByUrl: MutableMap<String, RawTrack>, ld: LdResult) {
        if (ld.metaTracks.isEmpty() && ld.pageAlbum == null && ld.pageGenres.isEmpty()) return
        val raws = rawByUrl.values.toList()
        if (raws.isEmpty()) return

        // Match metadata tracks to extracted tracks by normalized title, page URL or stream filename.
        fun normTitle(s: String): String = s.lowercase(Locale.ROOT).replace(Regex("[^\\p{L}\\p{N}]+"), "")
        fun urlKey(s: String?): String? {
            if (s.isNullOrBlank()) return null
            return runCatching { URI(s).path?.trimEnd('/')?.lowercase(Locale.ROOT) }.getOrNull()?.takeIf { it.isNotBlank() }
        }
        val byTitle = raws.groupBy { normTitle(it.title) }
        val byPath = raws.mapNotNull { raw -> urlKey(raw.pageUrl ?: raw.trackUrl)?.let { it to raw } }.groupBy({ it.first }, { it.second })
        val matched = HashSet<RawTrack>()
        val unmatchedMeta = ArrayList<RawTrack>()
        for (meta in ld.metaTracks) {
            val candidates = byTitle[normTitle(meta.title)].orEmpty() + byPath[urlKey(meta.trackUrl ?: meta.pageUrl)].orEmpty()
            val target = candidates.firstOrNull { it !in matched } ?: candidates.firstOrNull()
            if (target == null) {
                unmatchedMeta += meta
                continue
            }
            matched += target
            if (meta.artist.isNotBlank() && (target.artist.isBlank() || target.artist == hostOf(target.audioUrl))) target.artist = meta.artist
            meta.album?.takeIf { it.isNotBlank() }?.let { if (target.album.isNullOrBlank()) target.album = it }
            meta.dateMs?.let { if (target.dateMs == null) target.dateMs = it }
            meta.durationMs?.let { if (target.durationMs == null) target.durationMs = it }
            if (meta.genres.isNotEmpty()) target.genres = (target.genres + meta.genres).distinctBy { it.lowercase(Locale.ROOT) }
            if (meta.imageUrl.isNotBlank() && target.imageUrl.isBlank()) target.imageUrl = meta.imageUrl
            meta.pageUrl?.takeIf { it.isNotBlank() }?.let { if (target.pageUrl.isNullOrBlank()) target.pageUrl = it }
        }

        // If the page describes one album/playlist, its metadata is a good default for unmatched tracks.
        if (ld.pageAlbum != null) {
            for (raw in raws) {
                if (raw.artist.isBlank() || raw.artist == hostOf(raw.audioUrl)) {
                    ld.pageArtist?.takeIf { it.isNotBlank() }?.let { raw.artist = it }
                }
                if (raw.album.isNullOrBlank()) raw.album = ld.pageAlbum
                if (raw.dateMs == null) raw.dateMs = ld.pageDate
                if (raw.imageUrl.isBlank() && ld.pageImage != null) raw.imageUrl = ld.pageImage
                if (raw.genres.isEmpty() && ld.pageGenres.isNotEmpty()) raw.genres = ld.pageGenres
            }
        }
        // Unmatched metadata tracks (e.g. album list where audio extraction found fewer tracks): only apply
        // album/artist defaults, individual unmatched entries are ignored because they have no stream.
        for (meta in unmatchedMeta) {
            if (meta.album == null || ld.pageAlbum == null) continue
            val target = raws.firstOrNull { normTitle(it.title).contains(normTitle(meta.title)) && it !in matched }
            if (target != null) {
                matched += target
                val metaAlbum = meta.album
                if (!metaAlbum.isNullOrBlank()) target.album = metaAlbum
                if (meta.artist.isNotBlank() && (target.artist.isBlank() || target.artist == hostOf(target.audioUrl))) target.artist = meta.artist
                if (meta.durationMs != null && target.durationMs == null) target.durationMs = meta.durationMs
                if (meta.genres.isNotEmpty()) target.genres = (target.genres + meta.genres).distinctBy { it.lowercase(Locale.ROOT) }
            }
        }
    }

    // ---------------------------------------------------------------------
    // JSON alias helpers
    // ---------------------------------------------------------------------

    private fun findAudioUrlDirect(el: JsonElement?): String? {
        if (el == null) return null
        when {
            el.isJsonPrimitive -> {
                val s = runCatching { el.asString }.getOrNull()?.trim() ?: return null
                return if (isLikelyAudioUrl(s)) s else null
            }
            el.isJsonObject -> {
                val obj = el.asJsonObject
                // 1. Direct string values that look like audio URLs.
                for ((key, value) in obj.entrySet()) {
                    if (value.isJsonPrimitive && value.asJsonPrimitive.isString) {
                        val s = value.asString.trim()
                        if (isLikelyAudioUrl(s)) return s
                    }
                }
                // 2. Nested objects with audio hints (file: { "mp3-128": "..." }, audio: { url: "..." }).
                for ((key, value) in obj.entrySet()) {
                    if (!value.isJsonObject) continue
                    val nested = value.asJsonObject
                    val keyHint = audioKeyHints.any { key.lowercase(Locale.ROOT).contains(it) }
                    for ((nk, nv) in nested.entrySet()) {
                        if (!nv.isJsonPrimitive || !nv.asJsonPrimitive.isString) continue
                        val s = nv.asString.trim()
                        if (isLikelyAudioUrl(s)) return s
                        val nkLower = nk.lowercase(Locale.ROOT)
                        val nestedHint = audioKeyHints.any { nkLower.contains(it) || it.contains(nkLower) }
                        if ((keyHint || nestedHint) && (s.startsWith("http://") || s.startsWith("https://") || s.startsWith("//")) && !imageExtRegex.containsMatchIn(s.substringBefore('?'))) {
                            return s
                        }
                    }
                    // one more nesting level (e.g. audio: { sources: [{ url: ... }] } skipped)
                    for ((_, nv) in nested.entrySet()) {
                        if (nv.isJsonObject) {
                            findAudioUrlDirect(nv)?.let { return it }
                        }
                    }
                }
                // 3. Arrays of strings / objects.
                for ((_, value) in obj.entrySet()) {
                    if (!value.isJsonArray) continue
                    value.asJsonArray.forEach { item ->
                        if (item.isJsonPrimitive && item.asJsonPrimitive.isString && isLikelyAudioUrl(item.asString)) return item.asString
                        if (item.isJsonObject) findAudioUrlDirect(item)?.let { return it }
                    }
                }
                return null
            }
            el.isJsonArray -> {
                el.asJsonArray.forEach { item -> findAudioUrlDirect(item)?.let { return it } }
            }
        }
        return null
    }

    private fun jsonPrimitiveString(el: JsonElement?): String? {
        if (el == null || el.isJsonNull) return null
        return when {
            el.isJsonPrimitive -> runCatching { el.asString }.getOrNull()
            el.isJsonObject -> {
                val obj = el.asJsonObject
                for (key in listOf("rendered", "name", "title", "value", "text", "label")) {
                    obj.get(key)?.let { v ->
                        if (v.isJsonPrimitive) runCatching { v.asString }.getOrNull()?.let { return it }
                    }
                }
                null
            }
            else -> null
        }
    }

    private fun jsonString(obj: JsonObject, keys: List<String>, allowRendered: Boolean): String? {
        for (key in keys) {
            val el = obj.get(key) ?: continue
            if (el.isJsonNull) continue
            val s = when {
                el.isJsonPrimitive -> runCatching { el.asString }.getOrNull()
                el.isJsonObject -> jsonPrimitiveString(el)
                else -> null
            }
            if (!s.isNullOrBlank()) return s
        }
        return null
    }

    private fun jsonElementToName(el: JsonElement?): String? {
        if (el == null || el.isJsonNull) return null
        return when {
            el.isJsonPrimitive -> runCatching { el.asString }.getOrNull()
            el.isJsonObject -> {
                val obj = el.asJsonObject
                jsonPrimitiveString(obj.get("name")) ?: jsonPrimitiveString(obj.get("title"))
            }
            el.isJsonArray -> {
                val arr = el.asJsonArray
                val names = arr.mapNotNull { jsonElementToName(it) }.filter { it.isNotBlank() }
                names.take(3).joinToString(", ").takeIf { it.isNotBlank() }
            }
            else -> null
        }
    }

    private fun jsonArtistName(el: JsonElement?): String? {
        val name = jsonElementToName(el) ?: return null
        val cleaned = ExternalParsers.htmlUnescape(cleanText(name))
        return cleaned.takeIf { it.isNotBlank() && it.length <= 120 }
    }

    private fun jsonStringList(obj: JsonObject, keys: List<String>): List<String> {
        val out = LinkedHashSet<String>()
        fun add(raw: String) {
            raw.split(',', ';', '|').forEach { part ->
                val v = ExternalParsers.htmlUnescape(cleanText(part)).trim()
                if (v.length in 1..40) out += v
            }
        }
        for (key in keys) {
            val el = obj.get(key) ?: continue
            if (el.isJsonNull) continue
            when {
                el.isJsonPrimitive -> runCatching { el.asString }.getOrNull()?.let { add(it) }
                el.isJsonArray -> el.asJsonArray.forEach { item ->
                    when {
                        item.isJsonPrimitive -> runCatching { item.asString }.getOrNull()?.let { add(it) }
                        item.isJsonObject -> {
                            val o = item.asJsonObject
                            (jsonPrimitiveString(o.get("name")) ?: jsonPrimitiveString(o.get("title")) ?: jsonPrimitiveString(o.get("rendered")))?.let { add(it) }
                        }
                    }
                }
                el.isJsonObject -> {
                    val o = el.asJsonObject
                    (jsonPrimitiveString(o.get("name")) ?: jsonPrimitiveString(o.get("title")))?.let { add(it) }
                }
            }
        }
        return out.take(8)
    }

    private fun jsonImage(obj: JsonObject): String? {
        for (key in imageKeys) {
            val el = obj.get(key) ?: continue
            if (el.isJsonNull) continue
            val value = extractImageFromJson(el) ?: continue
            if (value.startsWith("http") || value.startsWith("//") || value.startsWith("/") || !value.contains(" ")) return value
        }
        return null
    }

    private fun extractImageFromJson(el: JsonElement): String? {
        return when {
            el.isJsonPrimitive && el.asJsonPrimitive.isString -> el.asString.trim().takeIf { it.isNotBlank() }
            el.isJsonObject -> {
                val obj = el.asJsonObject
                for (key in listOf("url", "src", "contentUrl", "@id", "large", "medium", "small", "source")) {
                    val v = obj.get(key)?.takeIf { it.isJsonPrimitive }?.let { runCatching { it.asString }.getOrNull() }
                    if (!v.isNullOrBlank()) return v
                }
                null
            }
            el.isJsonArray -> el.asJsonArray.firstNotNullOfOrNull { extractImageFromJson(it) }
            else -> null
        }
    }

    private fun jsonDateMs(obj: JsonObject, keys: List<String>): Long? {
        for (key in keys) {
            val el = obj.get(key) ?: continue
            if (el.isJsonNull) continue
            val raw = when {
                el.isJsonPrimitive -> runCatching { el.asString }.getOrNull()
                el.isJsonObject -> jsonPrimitiveString(el.asJsonObject.get("raw")) ?: jsonPrimitiveString(el.asJsonObject.get("rendered"))
                else -> null
            }
            parseDateMs(raw)?.let { return it }
        }
        return null
    }

    private fun jsonDurationMs(obj: JsonObject): Long? {
        for (key in durationKeys) {
            val el = obj.get(key) ?: continue
            if (el.isJsonNull) continue
            val raw = when {
                el.isJsonPrimitive -> runCatching { el.asString }.getOrNull()
                else -> null
            }
            parseFlexibleDurationMs(raw)?.let { if (it > 0) return it }
        }
        // Nested duration objects (e.g. { "duration": { "seconds": 123 } }).
        val nested = obj.get("duration")?.takeIf { it.isJsonObject }?.asJsonObject
        if (nested != null) {
            for (key in listOf("seconds", "ms", "milliseconds", "value")) {
                val v = nested.get(key)?.takeIf { it.isJsonPrimitive }?.let { runCatching { it.asString }.getOrNull() } ?: continue
                val num = v.toDoubleOrNull() ?: continue
                val ms = if (key == "ms" || key == "milliseconds" || num > 10000) num.toLong() else (num * 1000).toLong()
                if (ms > 0) return ms
            }
        }
        return null
    }

    private fun jsonScore(obj: JsonObject, keys: List<String>): Double {
        for (key in keys) {
            val el = obj.get(key) ?: continue
            if (el.isJsonNull) continue
            val value: Double? = when {
                el.isJsonPrimitive -> runCatching { el.asString.toDoubleOrNull() }.getOrNull()
                el.isJsonObject -> {
                    val o = el.asJsonObject
                    listOf("value", "ratingValue", "average", "score", "count").firstNotNullOfOrNull { k ->
                        o.get(k)?.takeIf { it.isJsonPrimitive }?.let { runCatching { it.asString.toDoubleOrNull() }.getOrNull() }
                    }
                }
                else -> null
            }
            if (value != null) return value
        }
        return 0.0
    }

    private fun jsonPageUrl(obj: JsonObject, baseUrl: String): String? {
        for (key in pageUrlKeys) {
            val el = obj.get(key) ?: continue
            val raw = when {
                el.isJsonPrimitive -> runCatching { el.asString }.getOrNull()
                el.isJsonObject -> jsonPrimitiveString(el.asJsonObject.get("@id")) ?: jsonPrimitiveString(el.asJsonObject.get("url"))
                else -> null
            }?.trim() ?: continue
            if (raw.isBlank() || raw.startsWith("#")) continue
            if (isLikelyAudioUrl(raw) || imageExtRegex.containsMatchIn(raw.lowercase(Locale.ROOT))) continue
            if (!raw.startsWith("http") && !raw.startsWith("/") && !raw.startsWith(".")) continue
            resolveJsonUrl(baseUrl, raw)?.let { return it }
        }
        return null
    }

    private fun resolveJsonUrl(baseUrl: String, raw: String): String? {
        var value = ExternalParsers.htmlUnescape(raw.trim())
        if (value.startsWith("//")) value = "https:$value"
        if (value.isEmpty()) return null
        return resolveUrl(baseUrl, value)
    }

    // ---------------------------------------------------------------------
    // Tracks finalization / merging
    // ---------------------------------------------------------------------

    private data class RawTrack(
        val audioUrl: String,
        var title: String = "",
        var artist: String = "",
        var album: String? = null,
        var genres: List<String> = emptyList(),
        var dateMs: Long? = null,
        var imageUrl: String = "",
        var durationMs: Long? = null,
        var pageUrl: String? = null,
        var score: Double = 0.0,
        var rank: Int = Int.MAX_VALUE,
        var trackUrl: String? = null,
    )

    private fun mergeRawInto(existing: RawTrack, incoming: RawTrack) {
        if (existing.title.isBlank() || !isMeaningfulTitle(existing.title)) {
            if (isMeaningfulTitle(incoming.title)) existing.title = incoming.title
        }
        val existingArtistWeak = existing.artist.isBlank() || existing.artist.equals(hostOf(existing.audioUrl), true)
        if (incoming.artist.isNotBlank() && existingArtistWeak && !incoming.artist.equals(hostOf(incoming.audioUrl), true)) {
            existing.artist = incoming.artist
        }
        if (existing.album.isNullOrBlank() && !incoming.album.isNullOrBlank()) existing.album = incoming.album
        if (existing.dateMs == null && incoming.dateMs != null) existing.dateMs = incoming.dateMs
        if (existing.imageUrl.isBlank() && incoming.imageUrl.isNotBlank()) existing.imageUrl = incoming.imageUrl
        if (existing.durationMs == null && incoming.durationMs != null) existing.durationMs = incoming.durationMs
        if (existing.pageUrl.isNullOrBlank() && !incoming.pageUrl.isNullOrBlank()) existing.pageUrl = incoming.pageUrl
        if (existing.trackUrl.isNullOrBlank() && !incoming.trackUrl.isNullOrBlank()) existing.trackUrl = incoming.trackUrl
        if (incoming.score > existing.score) existing.score = incoming.score
        if (incoming.rank < existing.rank) existing.rank = incoming.rank
        if (incoming.genres.isNotEmpty()) {
            existing.genres = (existing.genres + incoming.genres).distinctBy { it.lowercase(Locale.ROOT) }.take(8)
        }
    }

    private fun finalizeRawTrack(raw: RawTrack, sourceName: String, baseUrl: String): SiteTrack {
        val audioUrl = raw.audioUrl.substringBefore('#')
        val resolvedAudio = resolveUrl(baseUrl, audioUrl) ?: audioUrl
        val rawTitle = ExternalParsers.htmlUnescape(cleanText(raw.title))
        val title = if (isMeaningfulTitle(rawTitle)) rawTitle.trim().take(160) else fileNameTitle(resolvedAudio)
        val artist = ExternalParsers.htmlUnescape(cleanText(raw.artist)).trim().takeIf { it.length in 1..100 && !genericTitleRegex.matches(it) }
            ?: hostOf(resolvedAudio).ifBlank { hostOf(baseUrl) }
        val album = raw.album?.let { ExternalParsers.htmlUnescape(cleanText(it)).trim() }?.takeIf { it.length in 1..120 }
        val genres = raw.genres.map { ExternalParsers.htmlUnescape(cleanText(it)).trim() }
            .filter { it.length in 1..36 }
            .distinctBy { it.lowercase(Locale.ROOT) }
            .take(8)
        val artwork = raw.imageUrl.takeIf { it.isNotBlank() }?.let { resolveJsonUrl(baseUrl, it) }.orEmpty()
        val fileName = resolvedAudio.substringBefore('?').substringAfterLast('/').ifBlank { "${resolvedAudio.hashCode()}.mp3" }
        val track = Track(
            id = "custom_${resolvedAudio.hashCode().toUInt().toString(16)}",
            title = title,
            artist = artist,
            album = album ?: sourceName,
            identifier = "custom_${hostOf(baseUrl)}",
            fileName = fileName,
            streamUrl = resolvedAudio,
            pageUrl = raw.pageUrl?.takeIf { it.startsWith("http") } ?: raw.trackUrl?.takeIf { it.startsWith("http") } ?: baseUrl,
            artworkUrl = artwork,
            durationMs = raw.durationMs,
            licenseUrl = null,
            source = sourceName,
            categoryId = null,
        )
        return SiteTrack(
            track = track,
            genres = genres,
            artistName = artist,
            albumName = album,
            dateMs = raw.dateMs,
            score = raw.score,
            rank = raw.rank,
            trackUrl = raw.trackUrl ?: raw.pageUrl,
        )
    }

    // ---------------------------------------------------------------------
    // Links, cards, pagination, search forms, feeds discovery
    // ---------------------------------------------------------------------

    fun hostKey(url: String): String = hostOf(url).lowercase(Locale.ROOT)

    private fun originOf(url: String): String? = runCatching {
        val uri = URI(url)
        val scheme = uri.scheme ?: return null
        val host = uri.host ?: return null
        val port = if (uri.port > 0) ":${uri.port}" else ""
        "$scheme://$host$port"
    }.getOrNull()

    fun classifyUrl(url: String, text: String = "", contextHint: String = ""): SiteSectionKind {
        val uri = runCatching { URI(url) }.getOrNull() ?: return SiteSectionKind.OTHER
        val path = (uri.path ?: "").lowercase(Locale.ROOT)
        val query = (uri.query ?: "").lowercase(Locale.ROOT)
        val full = path + if (query.isNotEmpty()) "?$query" else ""
        val label = ExternalParsers.htmlUnescape(text).lowercase(Locale.ROOT).trim()
        val ctx = contextHint.lowercase(Locale.ROOT)

        if (path.isBlank() || path == "/") return SiteSectionKind.OTHER
        if (mediaAssetRegex.containsMatchIn(path)) return SiteSectionKind.OTHER
        if (isLikelyAudioUrl(url)) return SiteSectionKind.OTHER
        if (boilerplateUrlRegex.containsMatchIn(url)) return SiteSectionKind.OTHER
        if (path.contains("/search") || path.contains("/find")) return SiteSectionKind.OTHER

        fun labelHas(regex: String) = Regex(regex, RegexOption.IGNORE_CASE).containsMatchIn(label)

        // RATED
        if (full.contains("top-rated") || full.contains("toprated") || full.contains("rating") || full.contains("/rated") ||
            full.contains("/best") || full.contains("/рейтинг") || full.contains("/лучшее") ||
            labelHas("(^|\\s)(rating|rated|top[ -]rated|рейтинг\\w*|лучшие|лучшее)(\\s|$)")
        ) return SiteSectionKind.RATED

        // GENRE
        if (full.contains("/genre") || full.contains("/tags") || full.contains("/tag/") || full.contains("/category") ||
            full.contains("/categories") || full.contains("/mood") || full.contains("/style") || full.contains("free-music-tags") ||
            full.contains("/жанр") || full.contains("жанры") ||
            labelHas("(^|\\s)(genres?|categor(y|ies)|moods?|жанры?|стили|gêneros?|generos?|曲风|风格)(\\s|$)") ||
            (ctx.contains("genre") || ctx.contains("tag") || ctx.contains("categor") || ctx.contains("mood") || ctx.contains("жанр") || ctx.contains("стил"))
        ) return SiteSectionKind.GENRE

        // ARTIST
        if (Regex("/(artist|artists|author|authors|performer|performers|band|bands)(/|$|\\?)").containsMatchIn(full) ||
            query.contains("artist=") || query.contains("author=") || full.contains("/исполнител") || full.contains("/артист") ||
            labelHas("(^|\\s)(artists?|исполнител\\w*|артист\\w*|artistas?|歌手|艺人)(\\s|$)") ||
            ctx.contains("artist") || ctx.contains("исполнител")
        ) return SiteSectionKind.ARTIST

        // ALBUM
        if (Regex("/(album|albums|release|releases)(/|$|\\?)").containsMatchIn(full) || full.contains("/альбом") ||
            labelHas("(^|\\s)(albums?|альбомы?|álbuns?|albuns?|专辑)(\\s|$)")
        ) return SiteSectionKind.ALBUM

        // COLLECTION
        if (Regex("/(collection|collections|playlist|playlists|mix|mixes|sets?)(/|$|\\?)").containsMatchIn(full) ||
            full.contains("/подборк") || full.contains("/плейлист") || full.contains("/сборник") || full.contains("collection") ||
            labelHas("(^|\\s)(collections?|playlists?|mixes|подборки|плейлисты|coleções|歌单)(\\s|$)")
        ) return SiteSectionKind.COLLECTION

        // NEW
        if (Regex("(^|/)(new|new-releases|newreleases|latest|recent|novinki|новинки|новое)(/|$|\\?|#)").containsMatchIn(full) ||
            full.startsWith("/new") || full.contains("новинк") || full.contains("new-releases") || full.contains("new_releases") ||
            labelHas("(^|\\s)(new releases?|new music|latest|новинки|новое|новинки музыки|lançamentos|新歌)(\\s|$)")
        ) return SiteSectionKind.NEW

        // CHART
        if (Regex("(^|/)(top|charts?|popular|trending|hits?|hot|bestsellers?|чарт\\w*|топ|популярн\\w*|хит\\w*)(/|$|\\?|#|[-_])").containsMatchIn(full) ||
            labelHas("(^|\\s)(top(\\s*100)?|charts?|popular|trending|hits?|чарты?|топ(\\s*\\d+)?|популярное|популярные|mais populares)(\\s|$)")
        ) return SiteSectionKind.CHART

        // CATALOG / ALL (plural listing paths; singular /track/<id>, /song/<id> are detail pages)
        if (Regex("/(songs|tracks|music|all|audio|catalog|catalogue)(/|$|\\?)").containsMatchIn(full) ||
            full.contains("free-music/all") || full.contains("/песни") || full.contains("/треки") || full.contains("/каталог") ||
            labelHas("^(all music|all tracks|all songs|songs|tracks|music|все треки|песни|музыка|todas as faixas|músicas|canções|全部歌曲|音乐|歌曲)$")
        ) return SiteSectionKind.CATALOG

        return SiteSectionKind.OTHER
    }

    private fun linkContextHint(anchor: Element): String {
        var p = anchor.parent()
        var level = 0
        while (p != null && level < 4) {
            val tag = p.tagName().lowercase(Locale.ROOT)
            if (tag == "body" || tag == "html") break
            val tokens = (p.classNames().map { it.lowercase(Locale.ROOT) } +
                listOf(p.id().lowercase(Locale.ROOT), p.attr("aria-label").lowercase(Locale.ROOT), p.attr("data-section").lowercase(Locale.ROOT), p.attr("data-tags").lowercase(Locale.ROOT)))
                .filter { it.isNotBlank() }
            if (tokens.any { isGenreContextToken(it) }) return "genre"
            p = p.parent()
            level++
        }
        return ""
    }

    /** Distinguishes real genre/tag navigation containers from WordPress post classes like "category-mixes tag-ambient". */
    private fun isGenreContextToken(token: String): Boolean {
        val t = token.lowercase(Locale.ROOT)
        if (t.length < 3) return false
        if (t.contains("genre")) return true
        if (t.contains("addlinks")) return true
        if (t.contains("tagcloud") || t.contains("tag-cloud")) return true
        if (t == "tags" || t == "tag-list" || t == "tags-list" || t.startsWith("tags-") || t.startsWith("tag_list")) return true
        if (t == "categories" || t == "category-list" || t == "categories-list" || t.contains("categories")) return true
        if (t == "mood" || t == "moods" || t.startsWith("moods") || t.startsWith("mood-") || t.startsWith("mood_") || t.startsWith("mood.")) return true
        if (t == "styles" || t.startsWith("styles-") || t.startsWith("style-list")) return true
        if (t.contains("жанр") || t.contains("стил")) return true
        return false
    }

    private fun extractLinks(doc: Document, baseUrl: String): List<SiteLink> {
        val baseHost = hostKey(baseUrl)
        val baseNoFrag = baseUrl.substringBefore('#').trimEnd('/')
        val seen = HashSet<String>()
        val result = ArrayList<SiteLink>()
        for (a in doc.select("a[href]")) {
            val rawHref = a.attr("href").trim()
            if (rawHref.isEmpty() || rawHref.startsWith("#") || rawHref.startsWith("javascript:", true) || rawHref.startsWith("mailto:", true) || rawHref.startsWith("tel:", true)) continue
            val abs = a.absUrl("href").ifBlank { resolveUrl(baseUrl, ExternalParsers.htmlUnescape(rawHref)) ?: continue }
            val url = abs.substringBefore('#')
            if (hostKey(url) != baseHost) continue
            if (url.trimEnd('/') == baseNoFrag) continue
            if (isLikelyAudioUrl(url)) continue
            if (!seen.add(url)) continue
            val text = cleanText(a.text()).ifBlank { cleanText(a.attr("title")) }.ifBlank {
                cleanText(a.selectFirst("img[alt]")?.attr("alt").orEmpty())
            }.replace(Regex("\\s+"), " ").trim().take(120)
            if (text.isBlank()) continue
            val kind = classifyUrl(url, text, linkContextHint(a))
            if (kind == SiteSectionKind.OTHER) continue
            val img = a.selectFirst("img")?.let { imageUrlFromImg(it, url) }
            result += SiteLink(url = url, title = text, kind = kind, hasImage = img != null, imageUrl = img)
            if (result.size >= 400) break
        }
        return result
    }

    private fun imageUrlFromImg(img: Element, baseUrl: String): String? {
        val src = img.attr("src").ifBlank { img.attr("data-src") }.ifBlank { img.attr("data-lazy-src") }.trim()
        if (src.isEmpty() || src.startsWith("data:")) {
            // srcset support
            val srcset = img.attr("srcset").ifBlank { img.attr("data-srcset") }
            val first = srcset.substringBefore(',').trim().substringBefore(' ')
            if (first.isNotBlank() && !first.startsWith("data:")) {
                return img.absUrl("srcset").let { _ -> resolveUrl(baseUrl, first) }
            }
            return null
        }
        if (src.contains(".svg", true)) return null
        val lower = src.lowercase(Locale.ROOT)
        if (lower.contains("logo") && !lower.contains("album") && !lower.contains("cover")) return null
        return resolveUrl(baseUrl, src) ?: img.absUrl("src").takeIf { it.isNotBlank() }
    }

    private fun isNavContext(a: Element): Boolean {
        var p: Element? = a
        var depth = 0
        while (p != null && depth < 5) {
            val tag = p.tagName().lowercase(Locale.ROOT)
            if (tag == "nav" || tag == "header" || tag == "footer") return true
            val tokens = p.classNames().map { it.lowercase(Locale.ROOT) } + p.id().lowercase(Locale.ROOT)
            if (tokens.any { it.contains("menu") || it.contains("navbar") || it.contains("footer") || it.contains("breadcrumb") || it.contains("sidebar") || it.contains("pagination") || it.contains("cookie") }) return true
            p = p.parent()
            depth++
        }
        return false
    }

    private fun extractCards(doc: Document, baseUrl: String): List<SiteCard> {
        val baseHost = hostKey(baseUrl)
        val baseNoFrag = baseUrl.substringBefore('#').trimEnd('/')
        val seen = HashSet<String>()
        val byKind = LinkedHashMap<ExternalCardKind, MutableList<SiteCard>>()
        for (a in doc.select("a[href]")) {
            if (isNavContext(a)) continue
            val rawHref = a.attr("href").trim()
            if (rawHref.isEmpty() || rawHref.startsWith("#") || rawHref.startsWith("javascript:", true) || rawHref.startsWith("mailto:", true)) continue
            val abs = a.absUrl("href").ifBlank { resolveUrl(baseUrl, ExternalParsers.htmlUnescape(rawHref)) ?: continue }
            val url = abs.substringBefore('#')
            if (hostKey(url) != baseHost) continue
            if (url.trimEnd('/') == baseNoFrag) continue
            if (isLikelyAudioUrl(url)) continue
            // Listing indexes ("/genres", "/albums", ...) are navigation sections, not cards themselves.
            if (isListingIndexPath(url)) continue
            if (!seen.add(url)) continue

            val anchorText = cleanText(a.text()).replace(Regex("\\s+"), " ").trim()
            val kind = classifyUrl(url, anchorText, linkContextHint(a))
            val cardKind = when (kind) {
                SiteSectionKind.GENRE -> ExternalCardKind.GENRE
                SiteSectionKind.ARTIST -> ExternalCardKind.ARTIST
                SiteSectionKind.ALBUM -> ExternalCardKind.ALBUM
                SiteSectionKind.COLLECTION -> ExternalCardKind.COLLECTION
                else -> null
            } ?: continue

            val container = closestCardContainer(a)
            val img = (a.selectFirst("img")?.let { imageUrlFromImg(it, url) }
                ?: container?.selectFirst("img")?.let { imageUrlFromImg(it, url) })
            val list = byKind.getOrPut(cardKind) { ArrayList() }
            // Skip links with neither image nor card-like container (these are navigation links).
            if (img == null && !looksLikeCardContainer(container)) continue

            val title = cardTitle(a, container, img, anchorText) ?: continue
            if (!isMeaningfulCardTitle(title)) continue
            val subtitle = cardSubtitle(a, container, title)
            list += SiteCard(
                title = title,
                kind = cardKind,
                url = url,
                subtitle = subtitle,
                imageUrl = img,
            )
            if (list.size >= 100) {
                // stop adding more cards of this kind
            }
        }
        return byKind.values.flatten().take(300)
    }

    private val listingIndexTokens = setOf(
        "genres", "genre", "tags", "tag", "categories", "category", "mixes", "mix", "artists", "artist",
        "authors", "albums", "album", "releases", "release", "collections", "collection", "playlists",
        "playlist", "all-artists", "free-music-playlists", "categories-moods", "all-genres", "all-albums",
        "all-collections", "free-music-tags", "songs", "tracks", "music", "all",
    )

    private fun isListingIndexPath(url: String): Boolean {
        val path = runCatching { URI(url).path ?: "" }.getOrDefault("").trim('/').lowercase(Locale.ROOT)
        if (path.isEmpty()) return false
        var last = path.substringAfterLast('/')
        listOf(".html", ".htm", ".php", ".asp", ".aspx", ".jsp").forEach { ext -> if (last.endsWith(ext)) last = last.removeSuffix(ext) }
        return last in listingIndexTokens
    }

    private fun closestCardContainer(a: Element): Element? {
        var p: Element? = a
        var depth = 0
        while (p != null && depth < 4) {
            val tag = p.tagName().lowercase(Locale.ROOT)
            if (tag == "li" || tag == "article" || tag == "figure") return p
            val tokens = p.classNames().map { it.lowercase(Locale.ROOT) } + p.id().lowercase(Locale.ROOT)
            if (tokens.any { t -> Regex("(card|grid|item|tile|collection|album|artist|genre|playlist|release|thumb|cover|post)").containsMatchIn(t) }) return p
            if (tag == "body" || tag == "html" || tag == "main" || tag == "section") break
            p = p.parent()
            depth++
        }
        return a.parent()?.takeIf { it.tagName() != "body" && it.tagName() != "html" }
    }

    private fun looksLikeCardContainer(container: Element?): Boolean {
        if (container == null) return false
        val tag = container.tagName().lowercase(Locale.ROOT)
        if (tag == "li" || tag == "article" || tag == "figure") return true
        val tokens = container.classNames().map { it.lowercase(Locale.ROOT) } + container.id().lowercase(Locale.ROOT)
        return tokens.any { t -> Regex("(card|grid|item|tile|collection|album|artist|genre|playlist|release)").containsMatchIn(t) }
    }

    private fun cardTitle(a: Element, container: Element?, img: String?, anchorText: String): String? {
        fun cleanCandidate(raw: String): String {
            var t = cleanText(raw).replace(Regex("\\s+"), " ").trim()
            // Strip generated prefixes such as "Жанр ...", "Сборник ...", "Альбом ...", "Артист ...".
            val prefixRegex = Regex("^(жанр|сборник|альбом|артист|песня|трек|genre|album|artist|collection|playlist)\\s+", RegexOption.IGNORE_CASE)
            if (t.length > 12) t = prefixRegex.replace(t, "")
            return t.trim()
        }
        if (anchorText.length in 2..120 && !genericCardTitleRegex.matches(anchorText) && !anchorText.contains("\n")) {
            val cleaned = cleanCandidate(anchorText)
            if (isMeaningfulCardTitle(cleaned)) return cleaned
        }
        if (container != null) {
            val titleEl = container.selectFirst(
                "span[class*=line-clamp], [class*=card__title], [class*=card-title], [class*=title], [class*=name], h2, h3, h4, h5, strong"
            )
            if (titleEl != null) {
                val t = cleanCandidate(titleEl.text()).ifBlank { cleanCandidate(titleEl.attr("title")) }
                if (isMeaningfulCardTitle(t)) return t
            }
            // Any non-image anchor inside the same container often carries the title.
            for (other in container.select("a[href]")) {
                if (other === a) continue
                if (other.selectFirst("img") != null && cleanText(other.text()).isBlank()) continue
                val t = cleanCandidate(other.text()).ifBlank { cleanCandidate(other.attr("title")) }
                if (isMeaningfulCardTitle(t) && t.length <= 120) return t
            }
            for (span in container.select("span, p, div")) {
                if (span.selectFirst("img") != null) continue
                val t = cleanCandidate(span.ownText())
                if (isMeaningfulCardTitle(t) && t.length in 2..100) return t
            }
            val containerTitle = cleanCandidate(container.attr("title"))
            if (isMeaningfulCardTitle(containerTitle)) return containerTitle
        }
        val attrTitle = cleanCandidate(a.attr("title"))
        if (isMeaningfulCardTitle(attrTitle)) return attrTitle
        val alt = cleanCandidate(a.selectFirst("img")?.attr("alt").orEmpty())
        if (isMeaningfulCardTitle(alt)) return alt
        return null
    }

    private fun isMeaningfulCardTitle(raw: String): Boolean {
        val t = raw.trim()
        if (t.length !in 2..140) return false
        if (t.none { it.isLetterOrDigit() }) return false
        if (genericCardTitleRegex.matches(t) || genericTitleRegex.matches(t)) return false
        if (Regex("^[\\d\\s.,:/\\-+]+$").matches(t)) return false
        if (t.lowercase(Locale.ROOT).startsWith("http")) return false
        if (t.length <= 25 && t.lowercase(Locale.ROOT).contains("kbps")) return false
        return true
    }

    private fun cardSubtitle(a: Element, container: Element?, title: String): String? {
        val candidates = listOfNotNull(container, a)
        for (root in candidates) {
            val els = root.select("[class*=subtitle], [class*=card__sub], [class*=sub], [class*=desc], [class*=artist], [class*=author], [class*=count], [class*=meta], [class*=mt-1], [class*=line-clamp-1], small")
            for (el in els) {
                if (el === a) continue
                val t = cleanText(el.text()).replace(Regex("\\s+"), " ").trim()
                if (t.length in 1..100 && !t.equals(title, true) && isMeaningfulSubtitle(t)) return t
            }
            if (root === container) {
                // Direct span children (e.g. Hitmo cards: title span + subtitle span).
                val spans = root.select("span")
                for (span in spans) {
                    val t = cleanText(span.text()).replace(Regex("\\s+"), " ").trim()
                    if (t.length in 1..100 && !t.equals(title, true) && !t.contains(title, true) && isMeaningfulSubtitle(t)) return t
                }
                // aria-hidden duplicates etc. handled by text comparison.
            }
        }
        return null
    }

    private fun isMeaningfulSubtitle(raw: String): Boolean {
        val t = raw.trim()
        if (t.isEmpty() || t.length > 100) return false
        if (t.none { it.isLetterOrDigit() }) return false
        if (genericTitleRegex.matches(t) || genericCardTitleRegex.matches(t)) return false
        if (t.lowercase(Locale.ROOT).startsWith("http")) return false
        if (Regex("^[\\d\\s.,:/\\-+]+$").matches(t)) return false
        return true
    }

    private fun findNextPageUrl(doc: Document, baseUrl: String): String? {
        val baseNoFrag = baseUrl.substringBefore('#')
        // 1. rel=next links.
        for (el in doc.select("a[rel=next], link[rel=next]")) {
            val abs = el.absUrl("href").ifBlank { resolveUrl(baseUrl, el.attr("href")) ?: continue }
            if (abs.substringBefore('#') != baseNoFrag) return abs.substringBefore('#')
        }
        // 2. "Next" / "Older posts" anchors.
        val nextLabelRegex = Regex(
            "^(next|next page|next »|next ›|older( posts| entries| articles)?|»|›|→|вперёд|следующая( страница)?|далее|próxima( página)?|próximo|avançar|下一页|下页|后一页)$",
            RegexOption.IGNORE_CASE,
        )
        for (a in doc.select("a[href]")) {
            val label = (a.text() + " " + a.attr("aria-label") + " " + a.attr("title") + " " + a.attr("rel")).trim().replace(Regex("\\s+"), " ")
            val lower = label.lowercase(Locale.ROOT)
            val isNext = nextLabelRegex.matches(label) || nextLabelRegex.matches(label.trim()) ||
                lower.contains("next page") || lower.contains("older posts") || lower.contains("следующая страница") ||
                lower.contains("próxima página") || lower.contains("下一页") || a.attr("rel").equals("next", true)
            if (!isNext) continue
            val abs = a.absUrl("href").ifBlank { resolveUrl(baseUrl, a.attr("href")) ?: continue }
            if (abs.substringBefore('#') != baseNoFrag) return abs.substringBefore('#')
        }
        // 3. Numeric pagination links (page=2, /page/2, page-2.html, paged=2 ...).
        val pageParamRegex = Regex("[?&](page|paged|pg|p|start|offset)=(\\d+)", RegexOption.IGNORE_CASE)
        val pagePathRegex = Regex("/(page|paged)/(\\d+)(/|$)", RegexOption.IGNORE_CASE)
        val pageFileRegex = Regex("(?:^|[/_-])page[-_/]?(\\d+)(?:\\.html?|/|$|[?#])", RegexOption.IGNORE_CASE)
        data class PageRef(val number: Int, val url: String, val param: String?, val style: String)
        val refs = ArrayList<PageRef>()
        val currentNum = currentPageNumber(baseUrl)
        for (el in doc.select("a[href], link[href]")) {
            val abs = el.absUrl("href").ifBlank { resolveUrl(baseUrl, el.attr("href")) ?: continue }.substringBefore('#')
            if (hostKey(abs) != hostKey(baseUrl)) continue
            val m = pageParamRegex.find(abs)
            val pm = pagePathRegex.find(abs)
            val fm = pageFileRegex.find(abs)
            when {
                m != null -> {
                    val n = m.groupValues[2].toIntOrNull() ?: continue
                    refs += PageRef(n, abs, m.groupValues[1].lowercase(Locale.ROOT), "param")
                }
                pm != null -> {
                    val n = pm.groupValues[2].toIntOrNull() ?: continue
                    refs += PageRef(n, abs, null, "path")
                }
                fm != null && !abs.contains("page=", true) -> {
                    val n = fm.groupValues[1].toIntOrNull() ?: continue
                    refs += PageRef(n, abs, null, "file")
                }
            }
        }
        if (refs.isEmpty()) return null
        val maxNumber = refs.maxOf { it.number }
        val current = currentNum ?: 1
        if (maxNumber <= current) return null
        val nextRef = refs.firstOrNull { it.number == current + 1 }
        if (nextRef != null) return nextRef.url
        // Build the next URL from the detected pagination style.
        val sample = refs.first()
        return when (sample.style) {
            "param" -> {
                val param = sample.param ?: "page"
                if (pageParamRegex.containsMatchIn(baseUrl)) {
                    pageParamRegex.replace(baseUrl) { mr -> "${mr.groupValues[0].takeWhile { it != '=' }}=${current + 1}" }
                } else {
                    val sep = if (baseUrl.contains('?')) "&" else "?"
                    "$baseUrl$sep$param=${current + 1}"
                }
            }
            "path" -> {
                val cleanBase = baseUrl.substringBefore('?').trimEnd('/')
                val m = pagePathRegex.find(sample.url)
                if (m != null) "$cleanBase/${m.groupValues[1].lowercase(Locale.ROOT)}/${current + 1}/" else null
            }
            "file" -> {
                Regex("(^|[/_-])page[-_/]?\\d+(\\.html?|/|$)", RegexOption.IGNORE_CASE).replace(baseUrl) { mr ->
                    val prefix = mr.groupValues[1]
                    val ext = mr.groupValues[2]
                    "${prefix}page-${current + 1}$ext"
                }.takeIf { it != baseUrl }
            }
            else -> null
        }
    }

    private fun currentPageNumber(url: String): Int? {
        Regex("[?&](page|paged|pg|p|start|offset)=(\\d+)", RegexOption.IGNORE_CASE).find(url)?.let { m ->
            return m.groupValues[2].toIntOrNull()
        }
        Regex("/(page|paged)/(\\d+)(/|$)", RegexOption.IGNORE_CASE).find(url)?.let { m ->
            return m.groupValues[2].toIntOrNull()
        }
        Regex("(?:^|[/_-])page[-_/]?(\\d+)\\.html?", RegexOption.IGNORE_CASE).find(url)?.let { m ->
            return m.groupValues[1].toIntOrNull()
        }
        return null
    }

    private fun findSearchForm(doc: Document, baseUrl: String): SiteSearch? {
        val commonNames = listOf("q", "query", "search", "s", "keyword", "keywords", "k", "term", "search_query")
        val forms = doc.select("form")
        for (form in forms) {
            val inputs = form.select("input[name]")
            val chosen = inputs.firstOrNull { it.attr("name").lowercase(Locale.ROOT) in commonNames }
                ?: inputs.firstOrNull {
                    val type = it.attr("type").lowercase(Locale.ROOT)
                    (type.isEmpty() || type == "text" || type == "search") && it.attr("name").isNotBlank() &&
                        !it.attr("name").lowercase(Locale.ROOT).contains("email")
                } ?: continue
            val name = chosen.attr("name")
            var action = form.absUrl("action").ifBlank { form.attr("action").ifBlank { baseUrl } }
            if (action.startsWith("javascript:", true) || action.startsWith("mailto:", true)) continue
            if (hostKey(action) != hostKey(baseUrl)) continue
            val cleanAction = action.substringBefore('#')
            val sep = if (cleanAction.contains('?')) "&" else "?"
            val template = if (cleanAction.contains("{$name}=", true) || cleanAction.contains("%s")) cleanAction else "$cleanAction$sep$name={query}"
            return SiteSearch(urlTemplate = template)
        }
        return null
    }

    private fun extractFeedLinks(doc: Document, baseUrl: String): List<String> {
        val baseHost = hostKey(baseUrl)
        val priority = ArrayList<Pair<Int, String>>()
        val seen = HashSet<String>()
        fun add(url: String, hint: String) {
            val u = url.substringBefore('#')
            if (hostKey(u) != baseHost || !seen.add(u)) return
            val lower = (u + " " + hint).lowercase(Locale.ROOT)
            if (lower.contains("comment")) return
            val score = when {
                lower.contains("podcast") || lower.contains("audio") || lower.contains("mixes") || lower.contains("episodes") -> 0
                lower.contains("rss") || lower.contains("feed") || lower.contains("atom") -> 1
                else -> 2
            }
            priority += score to u
        }
        for (link in doc.select("link[rel=alternate]")) {
            val type = link.attr("type").lowercase(Locale.ROOT)
            if (type.contains("rss") || type.contains("atom") || type.contains("xml")) {
                val href = link.absUrl("href").ifBlank { resolveUrl(baseUrl, link.attr("href")) ?: continue }
                add(href, link.attr("title"))
            }
        }
        for (a in doc.select("a[href]")) {
            val raw = a.attr("href").lowercase(Locale.ROOT)
            if (Regex("(/feed/?$|/feed/|/rss/?$|/rss\\.xml|/feed\\.xml|/atom\\.xml|\\.rss$|\\.xml$)").containsMatchIn(raw)) {
                val abs = a.absUrl("href").ifBlank { resolveUrl(baseUrl, a.attr("href")) ?: continue }
                add(abs, a.text())
            }
        }
        return priority.sortedBy { it.first }.map { it.second }.take(3)
    }

    // ---------------------------------------------------------------------
    // Generic JSON documents (API responses)
    // ---------------------------------------------------------------------

    fun parseJsonDocument(root: JsonElement, baseUrl: String, sourceName: String): ParsedPage {
        val rawTracks = LinkedHashMap<String, RawTrack>()
        var order = 0
        var pageTitle: String? = null
        val cards = ArrayList<SiteCard>()

        fun addRaw(raw: RawTrack) {
            val key = raw.audioUrl
            val existing = rawTracks[key]
            if (existing == null) {
                if (raw.rank == Int.MAX_VALUE) raw.rank = order + 1
                rawTracks[key] = raw
                order++
            } else mergeRawInto(existing, raw)
        }

        fun walk(el: JsonElement, depth: Int) {
            if (depth > 14) return
            when {
                el.isJsonArray -> el.asJsonArray.forEach { walk(it, depth + 1) }
                el.isJsonObject -> {
                    val obj = el.asJsonObject
                    val raw = extractRawTrackFromJsonObject(obj, baseUrl)
                    if (raw != null && isMeaningfulTitle(raw.title)) {
                        addRaw(raw)
                        // Still traverse nested arrays (e.g. album with tracks).
                    }
                    for ((_, value) in obj.entrySet()) {
                        if (value.isJsonObject || value.isJsonArray) walk(value, depth + 1)
                    }
                }
            }
        }
        walk(root, 0)

        if (root.isJsonObject) {
            pageTitle = jsonString(root.asJsonObject, listOf("title", "name"), allowRendered = true)?.takeIf { it.isNotBlank() }
        }

        val tracks = rawTracks.values.map { finalizeRawTrack(it, sourceName, baseUrl) }
        return ParsedPage(
            title = pageTitle,
            cards = cards,
            tracks = tracks.distinctBy { it.track.streamUrl },
        )
    }

    // ---------------------------------------------------------------------
    // Flexible value parsers
    // ---------------------------------------------------------------------

    fun parseFlexibleDurationMs(raw: String?): Long? {
        val text = raw?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        // ISO 8601 duration, e.g. PT1H2M3S or P00H01M05S (Bandcamp JSON-LD).
        val iso = Regex("^P(?:T)?(?:(\\d+)D)?(?:T)?(?:(\\d+)H)?(?:(\\d+)M)?(?:(\\d+(?:\\.\\d+)?)S)?$", RegexOption.IGNORE_CASE).find(text)
        if (iso != null && (iso.groupValues[1].isNotEmpty() || iso.groupValues[2].isNotEmpty() || iso.groupValues[3].isNotEmpty() || iso.groupValues[4].isNotEmpty())) {
            val days = iso.groupValues[1].toDoubleOrNull() ?: 0.0
            val hours = iso.groupValues[2].toDoubleOrNull() ?: 0.0
            val mins = iso.groupValues[3].toDoubleOrNull() ?: 0.0
            val secs = iso.groupValues[4].toDoubleOrNull() ?: 0.0
            val total = ((days * 24 + hours) * 60 + mins) * 60 + secs
            if (total > 0) return (total * 1000).toLong()
        }
        val numeric = text.toDoubleOrNull()
        if (numeric != null) {
            if (numeric <= 0) return null
            return if (numeric > 10000) numeric.toLong() else (numeric * 1000).toLong()
        }
        return ArchiveParser.parseDurationMs(text)
    }

    fun parseDateMs(raw: String?): Long? {
        val text = raw?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val numeric = text.toLongOrNull()
        if (numeric != null) {
            return if (numeric > 100_000_000_000L) numeric else if (numeric > 1_000_000_000L) numeric * 1000 else null
        }
        // ISO with offset / instant.
        runCatching { return OffsetDateTime.parse(text).toInstant().toEpochMilli() }
        runCatching { return Instant.parse(text).toEpochMilli() }
        runCatching { return LocalDateTime.parse(text).toInstant(ZoneOffset.UTC).toEpochMilli() }
        runCatching { return LocalDate.parse(text).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli() }
        // RFC 1123 (RSS pubDate) and similar.
        runCatching { return DateTimeFormatter.RFC_1123_DATE_TIME.parse(text, Instant::from).toEpochMilli() }
        val patterns = listOf(
            "dd MMM yyyy HH:mm:ss zzz",
            "dd MMM yyyy HH:mm:ss Z",
            "yyyy-MM-dd'T'HH:mm:ssXXX",
            "yyyy-MM-dd'T'HH:mm:ss.SSSXXX",
            "yyyy-MM-dd HH:mm:ss",
            "yyyy/MM/dd HH:mm:ss",
            "EEE, dd MMM yyyy HH:mm:ss Z",
        )
        for (p in patterns) {
            runCatching {
                val fmt = DateTimeFormatter.ofPattern(p, Locale.US)
                return try {
                    OffsetDateTime.parse(text, fmt).toInstant().toEpochMilli()
                } catch (_: Exception) {
                    val temporal = fmt.parse(text)
                    LocalDateTime.from(temporal).toInstant(ZoneOffset.UTC).toEpochMilli()
                }
            }
        }
        return null
    }

    // ---------------------------------------------------------------------
    // Common helpers
    // ---------------------------------------------------------------------

    private fun firstTagText(block: String, tagNames: List<String>): String? {
        for (name in tagNames) {
            val m = Regex("<$name\\b[^>]*>([\\s\\S]*?)</$name>", RegexOption.IGNORE_CASE).find(block) ?: continue
            val t = cleanText(m.groupValues[1])
            if (t.isNotBlank()) return t
        }
        return null
    }

    private fun firstTagTextRaw(block: String, tagNames: List<String>): String? {
        for (name in tagNames) {
            val m = Regex("<$name\\b[^>]*>([\\s\\S]*?)</$name>", RegexOption.IGNORE_CASE).find(block) ?: continue
            val raw = m.groupValues[1].replace("<![CDATA[", "").replace("]]>", "")
            if (raw.isNotBlank()) return raw
        }
        return null
    }

    private fun fileNameTitle(audioUrl: String): String {
        val rawName = audioUrl.substringBefore('?').substringBefore('#').substringAfterLast('/')
        return rawName.substringBeforeLast('.').replace('_', ' ').replace('-', ' ')
            .replace(Regex("\\s+"), " ").trim().ifBlank { "Audio track" }
    }

    private fun cleanText(raw: String): String {
        val noCdata = raw.replace("<![CDATA[", "").replace("]]>", "")
        return ExternalParsers.stripHtml(noCdata)
    }
}
