package com.libertymp3.player.data

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap

data class CustomSiteLoad(
    val tracks: List<Track>,
    val useWeb: Boolean,
    val finalUrl: String,
)

/**
 * Loads charts, panels, search results and paged track lists from the third-party sources:
 *  - Zaycev.net: public JSON API (`/api/external/...`), play URL resolved via filezmeta -> play.
 *  - Hitmo.net: public pages of music.hitmo.net, direct MP3 stream URLs.
 *  - Hitmos.fm: public pages of rus.hitmos.fm (i.hitmos.fm redirect target), direct MP3 URLs.
 * Also performs the best-effort load for user-added custom sites.
 */
class ExternalMusicRepository(
    private val client: OkHttpClient,
) {
    private val browserHeaders = mapOf(
        "User-Agent" to "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 " +
            "(KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36",
        "Accept-Language" to "ru-RU,ru;q=0.9,en;q=0.8",
    )

    private val zaycevHeaders = browserHeaders + mapOf(
        "Accept" to "application/json",
        "Referer" to "https://zaycev.net/",
    )

    private val hitmoTrackCache = ConcurrentHashMap<String, List<Track>>()
    private val hitmoCardsCache = ConcurrentHashMap<String, List<ExternalCard>>()
    private val hitmoScriptCache = ConcurrentHashMap<String, String>()
    private val zaycevMusicsetCache = ConcurrentHashMap<String, List<ExternalParsers.ZaycevTrackInfo>>()

    @Volatile
    private var hitmoNewCollectionRef: String? = null

    @Volatile
    private var hitmoSearchActionId: String? = null

    @Volatile
    private var hitmoDiscoveryBlockedUntil: Long = 0L

    private val zaycevGenres: List<Pair<String, String>> = listOf(
        "pop" to "Pop", "rap" to "Rap", "rock" to "Rock", "electronic" to "Electronic",
        "shanson" to "Chanson", "metal" to "Metal", "classical" to "Classical", "world" to "World",
        "dance" to "Dance", "jazz" to "Jazz", "folk" to "Folk", "rnb" to "R&B", "indie" to "Indie",
        "instrumental" to "Instrumental", "reggae" to "Reggae", "blues" to "Blues",
        "soundtrack" to "Soundtrack", "other" to "Other", "easy" to "Easy listening",
        "children" to "Children", "rbt" to "RBT",
    )

    // ---------------------------------------------------------------------
    // Public API
    // ---------------------------------------------------------------------

    suspend fun loadPanel(
        source: ExternalSource,
        panel: ExternalPanel,
        page: Int,
        pageSize: Int = 25,
    ): ExternalPage = when (source) {
        ExternalSource.ZAYCEV -> loadZaycevPanel(panel, page, pageSize)
        ExternalSource.HITMO -> loadHitmoPanel(panel, page, pageSize)
        ExternalSource.HITMOS -> loadHitmosPanel(panel, page, pageSize)
    }

    suspend fun loadDetail(
        source: ExternalSource,
        detailRef: String,
        page: Int,
        pageSize: Int = 25,
    ): ExternalPage = when (source) {
        ExternalSource.ZAYCEV -> loadZaycevDetail(detailRef, page, pageSize)
        ExternalSource.HITMO -> hitmoTracksPaged("https://music.hitmo.net$detailRef", page, pageSize)
        ExternalSource.HITMOS -> {
            val separator = if (detailRef.contains('?')) '&' else '?'
            hitmosTracksPaged("https://rus.hitmos.fm$detailRef${separator}page=$page", page)
        }
    }

    suspend fun search(
        source: ExternalSource,
        query: String,
        page: Int,
        pageSize: Int = 25,
    ): ExternalPage {
        val q = query.trim()
        if (q.isEmpty()) return loadPanel(source, source.defaultPanel, page, pageSize)
        return when (source) {
            ExternalSource.ZAYCEV -> {
                val url = zaycevUrl("pages/search/tracks") { builder ->
                    builder.addQueryParameter("q", q)
                        .addQueryParameter("page", page.toString())
                        .addQueryParameter("limit", pageSize.toString())
                }
                loadZaycevPage(url, page, pageSize)
            }

            ExternalSource.HITMO -> hitmoSearch(q, page, pageSize)

            ExternalSource.HITMOS -> {
                val url = "https://rus.hitmos.fm/search".toHttpUrl().newBuilder()
                    .addQueryParameter("q", q)
                    .addQueryParameter("page", page.toString())
                    .build()
                    .toString()
                hitmosTracksPaged(url, page)
            }
        }
    }

    /** Refreshes the temporary signed Zaycev stream URL (used when opening shared tracks). */
    suspend fun refreshZaycevTrack(track: Track): Track? {
        val token = track.playToken?.takeIf { it.isNotBlank() } ?: return null
        val url = try {
            resolveZaycevPlayUrl(token)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        } ?: return null
        return track.copy(streamUrl = url)
    }

    /** Loads a user-added custom site: direct audio, RSS/Atom feed, HTML audio links or WebView fallback. */
    suspend fun loadCustomSource(custom: CustomSource): CustomSiteLoad {
        val url = CustomSiteParser.normalizeSourceUrl(custom.url) ?: throw IOException("Invalid URL")
        if (CustomSiteParser.isAudioUrl(url)) {
            return CustomSiteLoad(
                tracks = listOf(CustomSiteParser.singleAudioTrack(url, custom.name)),
                useWeb = false,
                finalUrl = url,
            )
        }

        var finalUrl = url
        var contentType = ""
        try {
            val headBuilder = Request.Builder().url(url)
            browserHeaders.forEach { (k, v) -> headBuilder.header(k, v) }
            client.newCall(headBuilder.head().build()).execute().use { response ->
                if (response.isSuccessful) {
                    finalUrl = response.request.url.toString()
                    contentType = response.header("Content-Type").orEmpty()
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // HEAD may be unsupported: fall through to GET.
        }
        if (contentType.startsWith("audio/", ignoreCase = true) ||
            contentType.contains("mpegurl", ignoreCase = true)
        ) {
            return CustomSiteLoad(
                tracks = listOf(CustomSiteParser.singleAudioTrack(finalUrl, custom.name)),
                useWeb = false,
                finalUrl = finalUrl,
            )
        }

        val body = fetchText(
            url,
            browserHeaders + mapOf(
                "Accept" to "text/html,application/xhtml+xml,application/rss+xml,application/atom+xml,application/xml;q=0.9,*/*;q=0.8"
            ),
        )
        val tracks = if (body.isBlank()) emptyList() else CustomSiteParser.extractTracks(body, finalUrl, custom.name)
        return if (tracks.isNotEmpty()) {
            CustomSiteLoad(tracks = tracks, useWeb = false, finalUrl = finalUrl)
        } else {
            CustomSiteLoad(tracks = emptyList(), useWeb = true, finalUrl = finalUrl)
        }
    }

    // ---------------------------------------------------------------------
    // Zaycev.net
    // ---------------------------------------------------------------------

    private fun zaycevUrl(path: String, block: (okhttp3.HttpUrl.Builder) -> Unit): String {
        val builder = "https://zaycev.net/api/external/$path".toHttpUrl().newBuilder()
        block(builder)
        return builder.build().toString()
    }

    private suspend fun loadZaycevPanel(panel: ExternalPanel, page: Int, pageSize: Int): ExternalPage = when (panel) {
        ExternalPanel.GENRES -> ExternalPage(
            cards = zaycevGenres.map { (slug, title) ->
                ExternalCard(
                    id = "zaycev:genre:$slug",
                    title = title,
                    subtitle = null,
                    imageUrl = null,
                    targetRef = "genre:$slug",
                    kind = ExternalCardKind.GENRE,
                )
            },
            hasMore = false,
        )

        ExternalPanel.TOP_CHARTS -> loadZaycevPage(
            zaycevUrl("pages/index/top") { it.addQueryParameter("page", page.toString()).addQueryParameter("limit", pageSize.toString()) },
            page,
            pageSize,
        )

        ExternalPanel.RATED -> {
            val weekly = runCatching {
                loadZaycevPage(
                    zaycevUrl("pages/index/top") {
                        it.addQueryParameter("page", page.toString())
                            .addQueryParameter("limit", pageSize.toString())
                            .addQueryParameter("period", "week")
                    },
                    page,
                    pageSize,
                )
            }.getOrNull()
            if (weekly != null && weekly.tracks.isNotEmpty()) weekly else loadZaycevPage(
                zaycevUrl("pages/index/top") { it.addQueryParameter("page", page.toString()).addQueryParameter("limit", pageSize.toString()) },
                page,
                pageSize,
            )
        }

        ExternalPanel.NEW_RELEASES -> loadZaycevPage(
            zaycevUrl("pages/new") {
                it.addQueryParameter("page", page.toString())
                    .addQueryParameter("limit", pageSize.toString())
                    .addQueryParameter("limitRecommended", "0")
            },
            page,
            pageSize,
        )

        ExternalPanel.COLLECTIONS, ExternalPanel.ALBUMS -> {
            val json = fetchText(
                zaycevUrl("pages/musicset/list") {
                    it.addQueryParameter("page", page.toString()).addQueryParameter("limit", "20")
                },
                zaycevHeaders,
            )
            val parsed = ExternalParsers.parseZaycevMusicsets(json, 20)
            ExternalPage(
                cards = parsed.items.map { set ->
                    ExternalCard(
                        id = "zaycev:musicset:${set.url}",
                        title = set.title,
                        subtitle = set.description.takeIf { it.isNotBlank() },
                        imageUrl = set.artworkUrl.takeIf { it.isNotBlank() },
                        targetRef = "musicset:${set.url}",
                        kind = ExternalCardKind.COLLECTION,
                    )
                },
                hasMore = page < parsed.pagesCount && parsed.items.isNotEmpty(),
                nextPage = page + 1,
            )
        }

        ExternalPanel.ARTISTS -> {
            val json = fetchText(
                zaycevUrl("pages/index/top") {
                    it.addQueryParameter("page", page.toString())
                        .addQueryParameter("limit", "15")
                        .addQueryParameter("period", "week")
                        .addQueryParameter("entity", "artist")
                },
                zaycevHeaders,
            )
            val ids = ExternalParsers.parseZaycevArtistIds(json)
            val semaphore = Semaphore(6)
            val cards = coroutineScope {
                ids.ids.map { id ->
                    async(Dispatchers.IO) {
                        semaphore.withPermit {
                            try {
                                val infoJson = fetchText("https://zaycev.net/api/external/pages/artist/$id", zaycevHeaders)
                                ExternalParsers.parseZaycevArtistInfo(infoJson, id)
                            } catch (e: CancellationException) {
                                throw e
                            } catch (_: Exception) {
                                null
                            }
                        }
                    }
                }.awaitAll().filterNotNull()
            }.map { artist ->
                ExternalCard(
                    id = "zaycev:artist:${artist.id}",
                    title = artist.name,
                    subtitle = null,
                    imageUrl = artist.artworkUrl.takeIf { it.isNotBlank() },
                    targetRef = "search:${artist.name}",
                    kind = ExternalCardKind.ARTIST,
                )
            }
            ExternalPage(
                cards = cards,
                hasMore = page < ids.pagesCount && cards.isNotEmpty(),
                nextPage = page + 1,
            )
        }
    }

    private suspend fun loadZaycevDetail(detailRef: String, page: Int, pageSize: Int): ExternalPage = when {
        detailRef.startsWith("genre:") -> {
            val slug = detailRef.removePrefix("genre:")
            loadZaycevPage(
                zaycevUrl("pages/genres/$slug/tracks") {
                    it.addQueryParameter("page", page.toString())
                        .addQueryParameter("limit", pageSize.toString())
                        .addQueryParameter("sort", "")
                },
                page,
                pageSize,
            )
        }

        detailRef.startsWith("musicset:") -> {
            val url = detailRef.removePrefix("musicset:")
            val all = zaycevMusicsetCache[url] ?: run {
                val json = fetchText(
                    zaycevUrl("pages/musicset/tracks") { it.addQueryParameter("url", url) },
                    zaycevHeaders,
                )
                ExternalParsers.parseZaycevTrackList(json, limit = 200).also {
                    if (it.isNotEmpty()) zaycevMusicsetCache[url] = it
                }
            }
            if (all.isEmpty()) return ExternalPage()
            val offset = ((page - 1).coerceAtLeast(0)) * pageSize
            if (offset >= all.size) return ExternalPage(hasMore = false)
            val slice = all.drop(offset).take(pageSize)
            val tracks = resolveZaycev(slice)
            ExternalPage(
                tracks = tracks,
                cards = emptyList(),
                hasMore = offset + pageSize < all.size,
                nextPage = page + 1,
            )
        }

        detailRef.startsWith("search:") -> {
            val query = detailRef.removePrefix("search:")
            search(ExternalSource.ZAYCEV, query, page, pageSize)
        }

        else -> ExternalPage()
    }

    private suspend fun loadZaycevPage(url: String, page: Int, limit: Int): ExternalPage {
        val json = fetchText(url, zaycevHeaders)
        val infos = ExternalParsers.parseZaycevTrackList(json, limit)
        val pagesCount = ExternalParsers.parseZaycevPagesCount(json)
        if (infos.isEmpty()) return ExternalPage(hasMore = false)
        val tracks = resolveZaycev(infos)
        return ExternalPage(
            tracks = tracks,
            hasMore = page < pagesCount && tracks.isNotEmpty(),
            nextPage = page + 1,
        )
    }

    private suspend fun resolveZaycev(infos: List<ExternalParsers.ZaycevTrackInfo>): List<Track> {
        if (infos.isEmpty()) return emptyList()
        val body = "{\"trackIds\":[${infos.joinToString(",") { it.id.toString() }}],\"subscription\":null}"
        val hashesJson = postJson(
            "https://zaycev.net/api/external/track/filezmeta",
            body,
            zaycevHeaders + mapOf("Content-Type" to "application/json"),
        )
        val hashes = ExternalParsers.parseZaycevPlayHashes(hashesJson)
        if (hashes.isEmpty()) throw IOException("Zaycev.net did not return playback hashes")
        val semaphore = Semaphore(8)
        return coroutineScope {
            infos.map { info ->
                async(Dispatchers.IO) {
                    val hash = hashes[info.id] ?: return@async null
                    val url = try {
                        semaphore.withPermit { resolveZaycevPlayUrl(hash) }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        null
                    } ?: return@async null
                    ExternalParsers.buildZaycevTrack(info, url, hash)
                }
            }.awaitAll().filterNotNull()
        }
    }

    private suspend fun resolveZaycevPlayUrl(hash: String): String? {
        val json = fetchText("https://zaycev.net/api/external/track/play/$hash", zaycevHeaders)
        return ExternalParsers.parseZaycevPlayUrl(json)
    }

    // ---------------------------------------------------------------------
    // Hitmo.net
    // ---------------------------------------------------------------------

    private suspend fun loadHitmoPanel(panel: ExternalPanel, page: Int, pageSize: Int): ExternalPage = when (panel) {
        ExternalPanel.TOP_CHARTS, ExternalPanel.RATED ->
            hitmoTracksPaged("https://music.hitmo.net/top", page, pageSize)

        ExternalPanel.NEW_RELEASES -> {
            val ref = hitmoNewCollectionRef ?: run {
                val html = fetchText("https://music.hitmo.net/", browserHeaders + mapOf("Accept" to "text/html"))
                ExternalParsers.findHitmoNewCollectionRef(html)?.also { hitmoNewCollectionRef = it }
            }
            if (ref != null) {
                hitmoTracksPaged("https://music.hitmo.net$ref", page, pageSize)
            } else {
                hitmoTracksPaged("https://music.hitmo.net/top", page, pageSize)
            }
        }

        ExternalPanel.GENRES -> hitmoCardsPage("https://music.hitmo.net/genres", ExternalCardKind.GENRE)
        ExternalPanel.COLLECTIONS -> hitmoCardsPage("https://music.hitmo.net/collections", ExternalCardKind.COLLECTION)
        ExternalPanel.ALBUMS -> hitmoCardsPage("https://music.hitmo.net/albums", ExternalCardKind.ALBUM)
        ExternalPanel.ARTISTS -> hitmoCardsPage("https://music.hitmo.net/artists", ExternalCardKind.ARTIST)
    }

    private suspend fun hitmoCardsPage(url: String, kind: ExternalCardKind): ExternalPage {
        val all = hitmoCardsCache[url] ?: run {
            val html = fetchText(url, browserHeaders + mapOf("Accept" to "text/html"))
            ExternalParsers.parseHitmoCards(html).also { hitmoCardsCache[url] = it }
        }
        return ExternalPage(cards = all.filter { it.kind == kind }, hasMore = false)
    }

    /**
     * Hitmo search is rendered by a Next.js client component whose "Показать больше" button
     * calls the `getSearchTrackList` server action. Plain HTML only contains the first 60
     * mixed results, so the action is called directly for every page until lastPage.
     */
    private suspend fun hitmoSearch(query: String, page: Int, pageSize: Int): ExternalPage {
        val normalized = query.trim()
        if (normalized.isEmpty()) return hitmoTracksPaged("https://music.hitmo.net/top", page, pageSize)
        val url = "https://music.hitmo.net/search/${encodeSegment(normalized)}?type=tracks"
        val actionId = hitmoSearchActionId ?: HITMO_SEARCH_ACTION_FALLBACK
        var result = tryHitmoSearchAction(url, normalized, page, pageSize, actionId)
        if (result != null) {
            hitmoSearchActionId = actionId
            return result
        }
        // The cached action id can expire after a site redeploy: rediscover it from the
        // page's Next.js chunks (throttled to one attempt per 10 minutes when it fails).
        if (System.currentTimeMillis() >= hitmoDiscoveryBlockedUntil) {
            val discovered = discoverHitmoSearchAction(url)
            if (discovered != null && discovered != actionId) {
                result = tryHitmoSearchAction(url, normalized, page, pageSize, discovered)
                if (result != null) {
                    hitmoSearchActionId = discovered
                    return result
                }
            } else if (discovered == null) {
                hitmoDiscoveryBlockedUntil = System.currentTimeMillis() + 10 * 60 * 1000L
            }
        }
        // Last-resort fallback: parse the plain search page (100 tracks, sliced client-side).
        return hitmoTracksPaged(url, page, pageSize)
    }

    private suspend fun tryHitmoSearchAction(
        url: String,
        query: String,
        page: Int,
        pageSize: Int,
        actionId: String,
    ): ExternalPage? = withContext(Dispatchers.IO) {
        val body = ExternalParsers.buildHitmoSearchActionBody(query, page, pageSize)
        val requestBuilder = Request.Builder()
            .url(url)
            .header("Accept", "text/x-component")
            .header("Content-Type", "text/plain;charset=UTF-8")
            .header("Next-Action", actionId)
            .header("Origin", "https://music.hitmo.net")
            .header("Referer", url)
            .post(body.toRequestBody("text/plain;charset=UTF-8".toMediaType()))
        browserHeaders["User-Agent"]?.let { requestBuilder.header("User-Agent", it) }
        try {
            client.newCall(requestBuilder.build()).execute().use { response ->
                if (!response.isSuccessful) return@use null
                val text = response.body?.string() ?: return@use null
                val parsed = ExternalParsers.parseHitmoSearchActionResponse(text, pageSize)
                    ?: return@use null
                // If the backend ignored/rewrote the requested page, treat the action as
                // unavailable instead of repeating tracks or skipping pages.
                if (parsed.page != page) return@use null
                ExternalPage(
                    tracks = parsed.tracks,
                    hasMore = parsed.tracks.isNotEmpty() && parsed.page < parsed.lastPage,
                    nextPage = page + 1,
                )
            }
        } catch (e: IOException) {
            null
        }
    }

    private suspend fun discoverHitmoSearchAction(pageUrl: String): String? {
        val html = try {
            fetchText(pageUrl, browserHeaders + mapOf("Accept" to "text/html"))
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            return null
        }
        val sources = Regex("<script[^>]+src=\"([^\"]+)\"").findAll(html)
            .map { it.groupValues[1] }
            .toList()
        for (src in sources) {
            val absolute = when {
                src.startsWith("https://") || src.startsWith("http://") -> src
                src.startsWith("//") -> "https:$src"
                else -> "https://music.hitmo.net$src"
            }
            if (!absolute.startsWith("https://music.hitmo.net/")) continue
            val js = hitmoScriptCache[absolute] ?: try {
                fetchText(absolute, browserHeaders).also { hitmoScriptCache[absolute] = it }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            }
            if (js != null) {
                ExternalParsers.findHitmoSearchActionId(js)?.let { return it }
            }
        }
        return null
    }

    private suspend fun hitmoTracksPaged(url: String, page: Int, pageSize: Int): ExternalPage {
        val full = hitmoTrackCache[url] ?: run {
            val html = fetchText(url, browserHeaders + mapOf("Accept" to "text/html"))
            ExternalParsers.parseHitmoTracks(html, limit = 100).also {
                if (it.isNotEmpty()) hitmoTrackCache[url] = it
            }
        }
        if (full.isEmpty()) return ExternalPage()
        val offset = ((page - 1).coerceAtLeast(0)) * pageSize
        if (offset >= full.size) return ExternalPage(hasMore = false)
        val slice = full.drop(offset).take(pageSize)
        return ExternalPage(
            tracks = slice,
            hasMore = offset + pageSize < full.size,
            nextPage = page + 1,
        )
    }

    // ---------------------------------------------------------------------
    // Hitmos.fm
    // ---------------------------------------------------------------------

    private suspend fun loadHitmosPanel(panel: ExternalPanel, page: Int, pageSize: Int): ExternalPage = when (panel) {
        ExternalPanel.RATED -> hitmosTracksPaged("https://rus.hitmos.fm/songs/top-rated?page=$page", page)
        ExternalPanel.NEW_RELEASES -> hitmosTracksPaged("https://rus.hitmos.fm/songs/new?page=$page", page)
        ExternalPanel.GENRES -> {
            val html = fetchText("https://rus.hitmos.fm/genres", browserHeaders + mapOf("Accept" to "text/html"))
            ExternalPage(cards = ExternalParsers.parseHitmosCards(html, 120).filter { it.kind == ExternalCardKind.GENRE }, hasMore = false)
        }
        ExternalPanel.TOP_CHARTS -> hitmosCardsPaged("https://rus.hitmos.fm/top_charts?page=$page", page, pageSize)
        ExternalPanel.COLLECTIONS -> hitmosCardsPaged("https://rus.hitmos.fm/collections?page=$page", page, pageSize)
        ExternalPanel.ALBUMS -> hitmosCardsPaged("https://rus.hitmos.fm/albums?page=$page", page, pageSize)
        ExternalPanel.ARTISTS -> hitmosCardsPaged("https://rus.hitmos.fm/artists?page=$page", page, pageSize)
    }

    private suspend fun hitmosCardsPaged(url: String, page: Int, pageSize: Int): ExternalPage {
        val html = fetchText(url, browserHeaders + mapOf("Accept" to "text/html"))
        val maxPage = ExternalParsers.parseMaxPage(html)
        val cards = ExternalParsers.parseHitmosCards(html, 100)
        return ExternalPage(
            cards = cards.take(pageSize.coerceAtLeast(60)),
            hasMore = cards.isNotEmpty() && page < maxPage,
            nextPage = page + 1,
        )
    }

    private suspend fun hitmosTracksPaged(url: String, page: Int): ExternalPage {
        val html = fetchText(url, browserHeaders + mapOf("Accept" to "text/html"))
        val maxPage = ExternalParsers.parseMaxPage(html)
        val tracks = ExternalParsers.parseHitmosTracks(html, 200)
        return ExternalPage(
            tracks = tracks,
            hasMore = tracks.isNotEmpty() && page < maxPage,
            nextPage = page + 1,
        )
    }

    // ---------------------------------------------------------------------
    // HTTP helpers
    // ---------------------------------------------------------------------

    private suspend fun fetchText(url: String, headers: Map<String, String>): String =
        withContext(Dispatchers.IO) {
            val builder = Request.Builder().url(url)
            headers.forEach { (key, value) -> builder.header(key, value) }
            client.newCall(builder.build()).execute().use { response ->
                if (!response.isSuccessful) throw IOException("HTTP ${response.code} for $url")
                response.body?.string() ?: ""
            }
        }

    private suspend fun postJson(url: String, body: String, headers: Map<String, String>): String =
        withContext(Dispatchers.IO) {
            val builder = Request.Builder().url(url)
            headers.forEach { (key, value) ->
                if (!key.equals("Content-Type", ignoreCase = true)) builder.header(key, value)
            }
            val requestBody = body.toRequestBody("application/json; charset=utf-8".toMediaType())
            client.newCall(builder.post(requestBody).build()).execute().use { response ->
                if (!response.isSuccessful) throw IOException("HTTP ${response.code} for $url")
                response.body?.string() ?: ""
            }
        }

    private fun encodeSegment(value: String): String =
        URLEncoder.encode(value, "UTF-8").replace("+", "%20")

    private companion object {
        /** Current getSearchTrackList Next-Action id; rediscovered automatically if it changes. */
        const val HITMO_SEARCH_ACTION_FALLBACK = "6055c91eb247f0d44c4bf2f5b2de50b07d4ce7a0c2"
    }
}
