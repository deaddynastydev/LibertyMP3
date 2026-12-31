package com.libertymp3.player.data

import androidx.annotation.StringRes
import com.libertymp3.player.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException

enum class RadioPanel(val key: String, @StringRes val labelRes: Int) {
    POPULAR("popular", R.string.panel_radio_popular),
    GENRES("genres", R.string.panel_radio_genres),
    RATING("rating", R.string.panel_radio_rating),
    COUNTRIES("countries", R.string.panel_radio_countries),
}

/**
 * Loads radio stations from the public pages of radio-vibe.com:
 * popular ranking (paginated), genres, countries, top rating and smart search.
 */
class RadioRepository(
    private val client: OkHttpClient,
) {
    private val base = "https://radio-vibe.com"

    private val headers = mapOf(
        "User-Agent" to "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 " +
            "(KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36",
        "Accept" to "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8",
        "Accept-Language" to "ru-RU,ru;q=0.9,en;q=0.8",
    )

    suspend fun loadPanel(panel: RadioPanel, page: Int): ExternalPage = when (panel) {
        RadioPanel.POPULAR -> loadStationsPage(
            if (page <= 1) "$base/" else "$base/page/$page",
            page,
        )

        RadioPanel.GENRES -> ExternalPage(
            cards = RadioParsers.parseGenres(fetchText("$base/genres")),
            hasMore = false,
        )

        RadioPanel.COUNTRIES -> ExternalPage(
            cards = RadioParsers.parseCountries(fetchText("$base/countries")),
            hasMore = false,
        )

        RadioPanel.RATING -> {
            val html = fetchText("$base/rating")
            ExternalPage(
                tracks = RadioParsers.parseStations(html, limit = 100),
                hasMore = false,
            )
        }
    }

    suspend fun loadDetail(detailRef: String, page: Int): ExternalPage {
        val parts = detailRef.split(":", limit = 2)
        if (parts.size != 2) throw IOException("Bad radio reference: $detailRef")
        val (kind, slug) = parts
        val url = when (kind) {
            "genre" -> "$base/genres/$slug/page/$page"
            "country" -> "$base/countries/$slug/page/$page"
            else -> throw IOException("Unknown radio section: $kind")
        }
        return loadStationsPage(url, page)
    }

    suspend fun search(query: String, page: Int): ExternalPage {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return loadPanel(RadioPanel.POPULAR, page)
        val url = "$base/".toHttpUrl().newBuilder()
            .addQueryParameter("route", "search")
            .addQueryParameter("search", trimmed)
            .addQueryParameter("page", page.toString())
            .build()
            .toString()
        return loadStationsPage(url, page)
    }

    private suspend fun loadStationsPage(url: String, page: Int): ExternalPage {
        val html = fetchText(url)
        val maxPage = ExternalParsers.parseMaxPage(html)
        val tracks = RadioParsers.parseStations(html)
        return ExternalPage(
            tracks = tracks,
            hasMore = tracks.isNotEmpty() && page < maxPage,
            nextPage = page + 1,
        )
    }

    private suspend fun fetchText(url: String): String = withContext(Dispatchers.IO) {
        val builder = Request.Builder().url(url)
        headers.forEach { (key, value) -> builder.header(key, value) }
        client.newCall(builder.build()).execute().use { response ->
            if (!response.isSuccessful) throw IOException("HTTP ${response.code} for $url")
            response.body?.string() ?: ""
        }
    }
}
