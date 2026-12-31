package com.libertymp3.player.data

/**
 * Parsers for the public HTML of radio-vibe.com (station tables, genre and country catalogs).
 */
object RadioParsers {

    private val rowRegex = Regex("<tr\\b[^>]*>(.*?)</tr>", RegexOption.DOT_MATCHES_ALL)
    private val buttonRegex = Regex("<button[^>]*data-station-id=\"(\\d+)\"[^>]*>", RegexOption.DOT_MATCHES_ALL)
    private val stationLinkRegex = Regex("class=\"station-link\"[^>]*>\\s*([^<]+?)\\s*</a>")
    private val countryRegex = Regex("class=\"country-link\"[^>]*>\\s*([^<]+?)\\s*</a>")
    private val genreRegex = Regex("class=\"genre-link\"[^>]*>\\s*([^<]+?)\\s*</a>")
    private val bitrateRegex = Regex("class=\"badge badge-info\"[^>]*>\\s*([^<]+?)\\s*</span>")
    private val logoRegex = Regex("<img[^>]+class=\"station-logo\"[^>]*\\bsrc=\"([^\"]+)\"")

    fun parseStations(html: String, limit: Int = 200): List<Track> {
        val result = mutableListOf<Track>()
        val seen = LinkedHashSet<String>()
        for (rowMatch in rowRegex.findAll(html)) {
            val row = rowMatch.groupValues[1]
            val button = buttonRegex.find(row)?.value ?: continue
            val id = Regex("data-station-id=\"(\\d+)\"").find(button)?.groupValues?.get(1) ?: continue
            if (!seen.add(id)) continue
            fun attr(name: String): String? =
                Regex("$name=\"([^\"]*)\"").find(button)?.groupValues?.get(1)

            val streamUrl = attr("data-station-url")?.takeIf { it.isNotBlank() }
                ?: attr("data-station-url-fallback")?.takeIf { it.isNotBlank() }
                ?: continue
            val name = ExternalParsers.htmlUnescape(
                (attr("data-station-name")?.takeIf { it.isNotBlank() }
                    ?: stationLinkRegex.find(row)?.groupValues?.get(1)?.trim()
                    ?: "Radio $id").trim()
            )
            val country = countryRegex.find(row)?.groupValues?.get(1)?.let { ExternalParsers.htmlUnescape(it.trim()) }.orEmpty()
            val genres = genreRegex.findAll(row)
                .map { ExternalParsers.htmlUnescape(it.groupValues[1].trim()) }
                .filter { it.isNotBlank() }
                .toList()
            val bitrate = bitrateRegex.find(row)?.groupValues?.get(1)?.let { ExternalParsers.htmlUnescape(it.trim()) }.orEmpty()
            val logo = logoRegex.find(row)?.groupValues?.get(1)?.let { ExternalParsers.htmlUnescape(it) }
            val artwork = when {
                logo.isNullOrBlank() -> ""
                logo.startsWith("http", ignoreCase = true) -> logo
                else -> "https://radio-vibe.com${if (logo.startsWith("/")) "" else "/"}$logo"
            }
            val artist = buildString {
                if (country.isNotBlank()) append(country)
                if (genres.isNotEmpty()) {
                    if (isNotEmpty()) append(" · ")
                    append(genres.take(2).joinToString(", "))
                }
                if (bitrate.isNotBlank()) {
                    if (isNotEmpty()) append(" · ")
                    append(bitrate)
                }
            }.ifBlank { "Internet Radio" }

            result += Track(
                id = "radio_$id",
                title = name,
                artist = artist,
                album = "Radio-Vibe.com",
                identifier = "radio_$id",
                fileName = "",
                streamUrl = ExternalParsers.htmlUnescape(streamUrl),
                pageUrl = "https://radio-vibe.com/station/$id",
                artworkUrl = artwork,
                durationMs = null,
                licenseUrl = null,
                source = "Radio-Vibe.com",
                categoryId = null,
            )
            if (result.size >= limit) break
        }
        return result
    }

    private val genreCardRegex = Regex(
        "<a href=\"/genres/([^\"/]+)\" class=\"genre-grid-item\"[^>]*>(.*?)</a>",
        RegexOption.DOT_MATCHES_ALL,
    )
    private val genreNameRegex = Regex("class=\"genre-grid-name\"[^>]*>([^<]+)<")
    private val genreCountRegex = Regex("class=\"badge badge-info\"[^>]*>([^<]+)<")

    fun parseGenres(html: String, limit: Int = 400): List<ExternalCard> {
        val result = mutableListOf<ExternalCard>()
        val seen = LinkedHashSet<String>()
        for (match in genreCardRegex.findAll(html)) {
            val slug = match.groupValues[1]
            if (!seen.add(slug)) continue
            val body = match.groupValues[2]
            val name = genreNameRegex.find(body)?.groupValues?.get(1)
                ?.let { ExternalParsers.htmlUnescape(it.trim()) } ?: continue
            val count = genreCountRegex.find(body)?.groupValues?.get(1)?.trim()
            result += ExternalCard(
                id = "rv:genre:$slug",
                title = name,
                subtitle = count,
                imageUrl = null,
                targetRef = "genre:$slug",
                kind = ExternalCardKind.GENRE,
            )
            if (result.size >= limit) break
        }
        return result
    }

    private val countryCardRegex = Regex(
        "<a href=\"/countries/([^\"/]+)\" class=\"country-grid-item\"[^>]*>(.*?)</a>",
        RegexOption.DOT_MATCHES_ALL,
    )
    private val countryNameRegex = Regex("class=\"country-grid-name\"[^>]*>([^<]+)<")
    private val flagRegex = Regex("\\bsrc=\"([^\"]+)\"")

    fun parseCountries(html: String, limit: Int = 400): List<ExternalCard> {
        val result = mutableListOf<ExternalCard>()
        val seen = LinkedHashSet<String>()
        for (match in countryCardRegex.findAll(html)) {
            val slug = match.groupValues[1]
            if (!seen.add(slug)) continue
            val body = match.groupValues[2]
            val name = countryNameRegex.find(body)?.groupValues?.get(1)
                ?.let { ExternalParsers.htmlUnescape(it.trim()) } ?: continue
            val count = genreCountRegex.find(body)?.groupValues?.get(1)?.trim()
            val flag = flagRegex.find(body)?.groupValues?.get(1)?.let { path ->
                if (path.startsWith("http")) path else "https://radio-vibe.com${if (path.startsWith("/")) "" else "/"}$path"
            }
            result += ExternalCard(
                id = "rv:country:$slug",
                title = name,
                subtitle = count,
                imageUrl = flag,
                targetRef = "country:$slug",
                kind = ExternalCardKind.COUNTRY,
            )
            if (result.size >= limit) break
        }
        return result
    }
}
