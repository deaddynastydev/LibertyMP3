package com.libertymp3.player.data

import java.net.URI
import java.util.Locale

/**
 * Best-effort extractor for user-added music sites: supports direct audio links,
 * RSS/Atom podcast feeds and HTML pages with <audio>, <source> or direct audio links.
 * When nothing can be extracted the app falls back to an embedded WebView of the site.
 */
object CustomSiteParser {

    private val audioExtRegex = Regex("\\.(mp3|m4a|ogg|opus|aac|flac|wav|m3u8)(?:$|[?#])", RegexOption.IGNORE_CASE)
    private val schemeRegex = Regex("^[a-zA-Z][a-zA-Z0-9+.-]*://")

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

    fun singleAudioTrack(url: String, sourceName: String): Track {
        val rawName = url.substringBefore('?').substringBefore('#').substringAfterLast('/')
        val title = rawName.substringBeforeLast('.').replace('_', ' ').replace('-', ' ').replace(Regex("\\s+"), " ").trim()
            .ifBlank { sourceName }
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

    fun extractTracks(content: String, baseUrl: String, sourceName: String): List<Track> {
        val fromFeed = parseFeed(content, baseUrl, sourceName)
        val tracks = if (fromFeed.isNotEmpty()) fromFeed else parseHtml(content, baseUrl, sourceName)
        return tracks.distinctBy { it.streamUrl }.take(80)
    }

    private fun parseFeed(content: String, baseUrl: String, sourceName: String): List<Track> {
        val lower = content.take(2000).lowercase(Locale.ROOT)
        if (!lower.contains("<rss") && !lower.contains("<feed") && !lower.contains("<rdf:rdf")) return emptyList()
        val itemRegex = Regex("<item\\b[\\s\\S]*?</item>", RegexOption.IGNORE_CASE)
        val entryRegex = Regex("<entry\\b[\\s\\S]*?</entry>", RegexOption.IGNORE_CASE)
        val blocks = itemRegex.findAll(content).map { it.value }.toList().ifEmpty {
            entryRegex.findAll(content).map { it.value }.toList()
        }
        if (blocks.isEmpty()) return emptyList()
        val feedTitle = Regex("<title[^>]*>([\\s\\S]*?)</title>", RegexOption.IGNORE_CASE).find(content)
            ?.groupValues?.get(1)?.let { cleanText(it) }?.takeIf { it.isNotBlank() } ?: sourceName
        val result = mutableListOf<Track>()
        for (block in blocks) {
            val audio = findFeedAudioUrl(block) ?: continue
            val resolvedAudio = resolveUrl(baseUrl, audio) ?: continue
            val title = Regex("<title[^>]*>([\\s\\S]*?)</title>", RegexOption.IGNORE_CASE).find(block)
                ?.groupValues?.get(1)?.let { cleanText(it) }?.takeIf { it.isNotBlank() }
                ?: fileNameTitle(resolvedAudio)
            val author = firstTagText(block, listOf("itunes:author", "dc:creator", "author", "artist"))
                ?.takeIf { it.isNotBlank() } ?: hostOf(baseUrl)
            val link = Regex("<link>\\s*([^<]+?)\\s*</link>", RegexOption.IGNORE_CASE).find(block)
                ?.groupValues?.get(1)?.let { ExternalParsers.htmlUnescape(it.trim()) }
                ?.takeIf { it.startsWith("http") }
                ?: Regex("<link\\b[^>]*rel=\"alternate\"[^>]*href=\"([^\"]+)\"", RegexOption.IGNORE_CASE).find(block)
                    ?.groupValues?.get(1)?.let { resolveUrl(baseUrl, it) }
                ?: baseUrl
            val duration = firstTagText(block, listOf("itunes:duration"))
            val image = Regex("<itunes:image\\b[^>]*href=\"([^\"]+)\"", RegexOption.IGNORE_CASE).find(block)?.groupValues?.get(1)
                ?: Regex("<media:thumbnail\\b[^>]*url=\"([^\"]+)\"", RegexOption.IGNORE_CASE).find(block)?.groupValues?.get(1)
                ?: Regex("<media:content\\b[^>]*url=\"([^\"]+)\"", RegexOption.IGNORE_CASE).find(block)?.groupValues?.get(1)
                    ?.takeIf { !isAudioUrl(it) }
            result += Track(
                id = "custom_${resolvedAudio.hashCode().toUInt().toString(16)}",
                title = title.trim(),
                artist = author.trim(),
                album = feedTitle,
                identifier = "custom_${hostOf(baseUrl)}",
                fileName = resolvedAudio.substringBefore('?').substringAfterLast('/'),
                streamUrl = resolvedAudio,
                pageUrl = link,
                artworkUrl = image?.let { resolveUrl(baseUrl, it) }.orEmpty(),
                durationMs = ArchiveParser.parseDurationMs(duration),
                licenseUrl = null,
                source = sourceName,
                categoryId = null,
            )
        }
        return result
    }

    private fun findFeedAudioUrl(block: String): String? {
        val enclosure = Regex("<enclosure\\b[^>]*>", RegexOption.IGNORE_CASE).find(block)?.value
        if (enclosure != null) {
            val url = Regex("\\burl=\"([^\"]+)\"").find(enclosure)?.groupValues?.get(1)
            val type = Regex("\\btype=\"([^\"]+)\"").find(enclosure)?.groupValues?.get(1).orEmpty()
            if (url != null && (isAudioUrl(url) || type.contains("audio", ignoreCase = true) || type.contains("mpeg", ignoreCase = true))) {
                return ExternalParsers.htmlUnescape(url)
            }
        }
        val linkEnclosure = Regex("<link\\b[^>]*rel=\"enclosure\"[^>]*href=\"([^\"]+)\"", RegexOption.IGNORE_CASE).find(block)
            ?: Regex("<link\\b[^>]*href=\"([^\"]+)\"[^>]*rel=\"enclosure\"", RegexOption.IGNORE_CASE).find(block)
        linkEnclosure?.groupValues?.get(1)?.let { if (isAudioUrl(it)) return ExternalParsers.htmlUnescape(it) }
        val mediaContent = Regex("<media:content\\b[^>]*url=\"([^\"]+)\"", RegexOption.IGNORE_CASE).find(block)?.groupValues?.get(1)
        if (mediaContent != null && isAudioUrl(mediaContent)) return ExternalParsers.htmlUnescape(mediaContent)
        return null
    }

    private fun firstTagText(block: String, tagNames: List<String>): String? {
        for (name in tagNames) {
            val t = Regex("<$name\\b[^>]*>([\\s\\S]*?)</$name>", RegexOption.IGNORE_CASE).find(block)
                ?.groupValues?.get(1)?.let { cleanText(it) }
            if (!t.isNullOrBlank()) return t
        }
        return null
    }

    private fun parseHtml(content: String, baseUrl: String, sourceName: String): List<Track> {
        val pageTitle = Regex("<title[^>]*>([\\s\\S]*?)</title>", RegexOption.IGNORE_CASE).find(content)
            ?.groupValues?.get(1)?.let { cleanText(it) }?.takeIf { it.isNotBlank() } ?: hostOf(baseUrl)
        val linkTitles = mutableMapOf<String, String>()

        Regex("<a\\b[^>]*href=\"([^\"]+)\"[^>]*>([\\s\\S]*?)</a>", RegexOption.IGNORE_CASE).findAll(content).forEach { m ->
            val href = m.groupValues[1]
            if (isAudioUrl(href)) {
                val resolved = resolveUrl(baseUrl, ExternalParsers.htmlUnescape(href)) ?: return@forEach
                val label = cleanText(m.groupValues[2])
                if (label.isNotBlank()) linkTitles.putIfAbsent(resolved, label)
            }
        }

        val candidates = LinkedHashSet<String>()
        // src/href/content attributes (double or single quoted) with audio URLs
        Regex("(?:src|href|data-src|data-url|data-audio|content)\\s*=\\s*(?:\"([^\"]+)\"|'([^']+)')", RegexOption.IGNORE_CASE)
            .findAll(content).forEach { m ->
                val value = m.groupValues[1].ifBlank { m.groupValues[2] }.trim()
                val raw = ExternalParsers.htmlUnescape(value)
                if (isAudioUrl(raw)) resolveUrl(baseUrl, raw)?.let { candidates += it }
            }
        // raw absolute / protocol-relative audio URLs (e.g. inside JS/JSON, with escaped slashes)
        val scriptish = content.replace("\\/", "/").replace("\\\\", "\\")
        Regex("(?:https?:)?//[^\"'<>\\s\\\\)]+?\\.(?:mp3|m4a|ogg|opus|aac|flac|wav)(?:\\?[^\"'<>\\s\\\\)]*)?", RegexOption.IGNORE_CASE)
            .findAll(scriptish).forEach { m ->
                resolveUrl(baseUrl, ExternalParsers.htmlUnescape(m.value))?.let { candidates += it }
            }

        return candidates.mapNotNull { audioUrl ->
            val title = linkTitles[audioUrl]?.takeIf { it.isNotBlank() } ?: fileNameTitle(audioUrl)
            Track(
                id = "custom_${audioUrl.hashCode().toUInt().toString(16)}",
                title = title,
                artist = hostOf(baseUrl),
                album = sourceName,
                identifier = "custom_${hostOf(baseUrl)}",
                fileName = audioUrl.substringBefore('?').substringAfterLast('/'),
                streamUrl = audioUrl,
                pageUrl = baseUrl,
                artworkUrl = "",
                durationMs = null,
                licenseUrl = null,
                source = sourceName,
                categoryId = null,
            )
        }.let { list ->
            if (list.isEmpty() && pageTitle.isNotBlank()) emptyList() else list
        }
    }

    private fun resolveUrl(baseUrl: String, raw: String): String? {
        val value = raw.trim()
        if (value.isEmpty() || value.startsWith("data:") || value.startsWith("javascript:") || value.startsWith("mailto:")) return null
        return try {
            val base = URI(baseUrl)
            val resolved = if (schemeRegex.containsMatchIn(value)) URI(value) else base.resolve(value)
            val scheme = resolved.scheme?.lowercase(Locale.ROOT)
            if ((scheme == "http" || scheme == "https") && !resolved.host.isNullOrBlank()) resolved.toString() else null
        } catch (_: Exception) {
            null
        }
    }

    private fun fileNameTitle(audioUrl: String): String {
        val rawName = audioUrl.substringBefore('?').substringBefore('#').substringAfterLast('/')
        return rawName.substringBeforeLast('.').replace('_', ' ').replace('-', ' ').replace(Regex("\\s+"), " ").trim()
            .ifBlank { "Audio track" }
    }

    private fun cleanText(raw: String): String {
        val noCdata = raw.replace("<![CDATA[", "").replace("]]>", "")
        return ExternalParsers.stripHtml(noCdata)
    }
}
