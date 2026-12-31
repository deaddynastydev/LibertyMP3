package com.libertymp3.player.data

import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import okhttp3.Call
import okhttp3.Callback
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.IOException
import java.net.URI
import java.net.URLEncoder
import java.util.EnumMap
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Adaptive backend for user-added music sites.
 *
 * The first time a custom site is opened, [buildRuntime] crawls its home page, feeds and the
 * navigation links it can understand (genres, artists, albums, collections, charts, new releases,
 * catalog) and indexes the discovered tracks with all metadata it could find. Panels are then
 * served the same way as for the built-in sources: cards or track lists with pagination, detail
 * pages, search and infinite scrolling. If no audio can be discovered at all the repository reports
 * a WebView fallback via [CustomWebFallbackException].
 */
class CustomSiteRepository(
    private val client: OkHttpClient,
) {
    private val runtimeCache = ConcurrentHashMap<String, SiteRuntime>()
    private val buildLocks = ConcurrentHashMap<String, Mutex>()

    private val browserHeaders = mapOf(
        "User-Agent" to "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 " +
            "(KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36",
        "Accept" to "text/html,application/xhtml+xml,application/xml;q=0.9,application/json;q=0.8,*/*;q=0.7",
        "Accept-Language" to "ru-RU,ru;q=0.9,en;q=0.8",
    )

    // ---------------------------------------------------------------------
    // Public API
    // ---------------------------------------------------------------------

    fun invalidate(source: CustomSource) {
        val norm = CustomSiteParser.normalizeSourceUrl(source.url) ?: return
        runtimeCache.remove(norm)
    }

    suspend fun loadPanel(
        source: CustomSource,
        panel: ExternalPanel,
        page: Int,
        pageSize: Int = 25,
    ): ExternalPage {
        val rt = ensureRuntime(source)
        if (rt.useWeb) throw CustomWebFallbackException(rt.finalUrl)
        return when (panel) {
            ExternalPanel.GENRES, ExternalPanel.ARTISTS, ExternalPanel.ALBUMS, ExternalPanel.COLLECTIONS ->
                ExternalPage(cards = cardsFor(rt, panel), hasMore = false)

            ExternalPanel.TOP_CHARTS -> {
                val key = rt.topKey
                if (key != null) loadPagerSlice(rt, key, page, pageSize) else derivedPage(rt, TOP_ORDER, page, pageSize)
            }

            ExternalPanel.RATED -> {
                val key = rt.ratedKey ?: rt.topKey
                if (key != null) loadPagerSlice(rt, key, page, pageSize) else derivedPage(rt, TOP_ORDER, page, pageSize)
            }

            ExternalPanel.NEW_RELEASES -> {
                val key = rt.newKey
                when {
                    key != null -> loadPagerSlice(rt, key, page, pageSize)
                    synchronized(rt) { rt.tracks.values.any { it.dateMs != null } } ->
                        derivedPage(rt, NEW_ORDER, page, pageSize)
                    rt.topKey != null -> loadPagerSlice(rt, rt.topKey!!, page, pageSize)
                    else -> derivedPage(rt, TOP_ORDER, page, pageSize)
                }
            }
        }
    }

    suspend fun loadDetail(
        source: CustomSource,
        detailRef: String,
        page: Int,
        pageSize: Int = 25,
    ): ExternalPage {
        val rt = ensureRuntime(source)
        if (rt.useWeb) throw CustomWebFallbackException(rt.finalUrl)
        return when {
            detailRef == "filter:all" -> {
                val tracks = synchronized(rt) { rt.tracks.values.toList() }
                derivedFromList(tracks, page, pageSize)
            }

            detailRef.startsWith("filter:genre:") -> {
                val key = norm(detailRef.removePrefix("filter:genre:"))
                val tracks = synchronized(rt) {
                    rt.tracks.values.filter { t -> t.genres.any { norm(it) == key } }
                }
                derivedFromList(tracks, page, pageSize)
            }

            detailRef.startsWith("filter:artist:") -> {
                val key = norm(detailRef.removePrefix("filter:artist:"))
                val tracks = synchronized(rt) {
                    rt.tracks.values.filter { norm(it.artistName) == key || norm(it.track.artist) == key }
                }
                derivedFromList(tracks, page, pageSize)
            }

            detailRef.startsWith("filter:album:") -> {
                val key = norm(detailRef.removePrefix("filter:album:"))
                val tracks = synchronized(rt) {
                    rt.tracks.values.filter { norm(it.albumName ?: "") == key }
                }
                derivedFromList(tracks, page, pageSize)
            }

            detailRef.startsWith("url:") -> loadUrlDetail(rt, detailRef.removePrefix("url:"), page, pageSize)
            else -> ExternalPage()
        }
    }

    suspend fun search(
        source: CustomSource,
        query: String,
        page: Int,
        pageSize: Int = 25,
    ): ExternalPage {
        val rt = ensureRuntime(source)
        if (rt.useWeb) throw CustomWebFallbackException(rt.finalUrl)
        val q = query.trim()
        if (q.isEmpty()) return loadPanel(source, ExternalPanel.TOP_CHARTS, page, pageSize)

        val spec = rt.search
        if (spec != null) {
            val key = "search:" + q.lowercase(Locale.ROOT)
            val existing = rt.pagers[key]
            if (existing != null) {
                return loadPagerSlice(rt, key, page, pageSize)
            }
            if (page <= 1) {
                val pager = createSearchPager(rt, spec, q, key)
                if (pager != null && (pager.tracks.isNotEmpty() || pager.nextUrl != null)) {
                    return loadPagerSlice(rt, key, page, pageSize)
                }
            }
        }
        return localSearch(rt, q, page, pageSize)
    }

    // ---------------------------------------------------------------------
    // Runtime / cache
    // ---------------------------------------------------------------------

    private suspend fun ensureRuntime(source: CustomSource, force: Boolean = false): SiteRuntime {
        val startUrl = CustomSiteParser.normalizeSourceUrl(source.url) ?: throw IOException("Invalid URL")
        if (!force) runtimeCache[startUrl]?.let { return it }
        val lock = buildLocks.computeIfAbsent(startUrl) { Mutex() }
        return lock.withLock {
            if (!force) runtimeCache[startUrl]?.let { return@withLock it }
            val rt = buildRuntime(source, startUrl)
            runtimeCache[startUrl] = rt
            rt
        }
    }

    private class SectionPager(val key: String) {
        val tracks = ArrayList<SiteTrack>()
        var nextUrl: String? = null
        var fetchedPages: Int = 1
        val visited = HashSet<String>()
    }

    private inner class SiteRuntime(
        val sourceName: String,
        val sourceUrl: String,
        val finalUrl: String,
    ) {
        @Volatile var useWeb: Boolean = false
        @Volatile var siteTitle: String? = null
        val tracks = LinkedHashMap<String, SiteTrack>()
        val explicitCards = EnumMap<ExternalCardKind, LinkedHashMap<String, SiteCard>>(ExternalCardKind::class.java)
        val discoveredLinks = HashMap<SiteSectionKind, LinkedHashMap<String, SiteLink>>()
        val pagers = ConcurrentHashMap<String, SectionPager>()
        val pagerOrder = ArrayList<String>()
        val sectionKinds = ConcurrentHashMap<String, SiteSectionKind>()
        val sectionTitles = ConcurrentHashMap<String, String>()
        @Volatile var topKey: String? = null
        @Volatile var ratedKey: String? = null
        @Volatile var newKey: String? = null
        @Volatile var startPagerKey: String? = null
        @Volatile var search: SiteSearch? = null
        @Volatile var feedTitle: String? = null

        fun addTrack(siteTrack: SiteTrack): SiteTrack {
            val key = siteTrack.track.streamUrl
            val existing = tracks[key]
            if (existing != null) {
                val merged = mergeSiteTracks(existing, siteTrack)
                tracks[key] = merged
                return merged
            }
            val ranked = if (siteTrack.rank == Int.MAX_VALUE) siteTrack.copy(rank = tracks.size + 1) else siteTrack
            tracks[key] = ranked
            return ranked
        }

        fun addCard(card: SiteCard) {
            val map = explicitCards.getOrPut(card.kind) { LinkedHashMap() }
            if (map.size >= 120) return
            val key = (card.url ?: card.filterRef ?: card.title).lowercase(Locale.ROOT)
            if (!map.containsKey(key)) map[key] = card
        }

        fun addLinks(links: List<SiteLink>) {
            for (link in links) {
                val map = discoveredLinks.getOrPut(link.kind) { LinkedHashMap() }
                if (map.size >= 150) continue
                if (!map.containsKey(link.url)) map[link.url] = link
            }
        }

        fun registerPager(key: String, parsed: ParsedPage, kind: SiteSectionKind) {
            if (pagers.containsKey(key)) return
            val pager = SectionPager(key)
            pager.visited += key
            pager.fetchedPages = 1
            parsed.tracks.forEach { st ->
                val canonical = addTrack(st)
                if (pager.tracks.none { it.track.streamUrl == canonical.track.streamUrl }) pager.tracks += canonical
            }
            var next = parsed.nextUrl
            if (next == key) next = null
            pager.nextUrl = next
            pagers[key] = pager
            if (!pagerOrder.contains(key)) pagerOrder += key
            sectionKinds[key] = kind
            parsed.title?.takeIf { it.isNotBlank() }?.let { sectionTitles[key] = it }
        }
    }

    private fun norm(value: String): String = value.trim().lowercase(Locale.ROOT)

    private fun mergeSiteTracks(existing: SiteTrack, incoming: SiteTrack): SiteTrack {
        val title = if (existing.track.title.isNotBlank() && existing.track.title != "Audio track") existing.track.title else incoming.track.title
        val existingWeakArtist = isWeakArtist(existing.artistName, existing.track)
        val artist = if (existingWeakArtist && !isWeakArtist(incoming.artistName, incoming.track)) incoming.artistName else existing.artistName
        val album = existing.albumName?.takeIf { it.isNotBlank() } ?: incoming.albumName
        val genres = (existing.genres + incoming.genres).distinctBy { norm(it) }.take(8)
        val date = existing.dateMs ?: incoming.dateMs
        val artwork = existing.track.artworkUrl.ifBlank { incoming.track.artworkUrl }
        val duration = existing.track.durationMs ?: incoming.track.durationMs
        val pageUrl = existing.track.pageUrl.takeIf { it.isNotBlank() } ?: incoming.track.pageUrl
        val trackUrl = existing.trackUrl ?: incoming.trackUrl
        val score = maxOf(existing.score, incoming.score)
        val rank = minOf(existing.rank, incoming.rank)
        val mergedTrack = existing.track.copy(
            title = title,
            artist = artist,
            album = album ?: existing.track.album,
            artworkUrl = artwork,
            durationMs = duration,
            pageUrl = pageUrl,
        )
        return existing.copy(
            track = mergedTrack,
            genres = genres,
            artistName = artist,
            albumName = album,
            dateMs = date,
            score = score,
            rank = rank,
            trackUrl = trackUrl,
        )
    }

    private fun isWeakArtist(name: String, track: Track): Boolean {
        if (name.isBlank()) return true
        val n = norm(name)
        if (n == norm(CustomSiteParser.hostOf(track.streamUrl)) || n == norm(CustomSiteParser.hostOf(track.pageUrl))) return true
        return n == "audio track"
    }

    // ---------------------------------------------------------------------
    // Crawling & indexing
    // ---------------------------------------------------------------------

    private data class FetchedDoc(val finalUrl: String, val contentType: String, val body: String)

    private suspend fun fetch(url: String): FetchedDoc = suspendCancellableCoroutine { cont ->
        val builder = Request.Builder().url(url)
        browserHeaders.forEach { (k, v) -> builder.header(k, v) }
        val call: Call = client.newCall(builder.build())
        cont.invokeOnCancellation { runCatching { call.cancel() } }
        call.enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                if (cont.isActive) cont.resumeWithException(e)
            }

            override fun onResponse(call: Call, response: Response) {
                try {
                    response.use { resp ->
                        if (!resp.isSuccessful) {
                            if (cont.isActive) cont.resumeWithException(IOException("HTTP ${resp.code} for $url"))
                            return
                        }
                        val body = resp.body?.string() ?: ""
                        val ct = resp.header("Content-Type").orEmpty()
                        val finalUrl = resp.request.url.toString()
                        if (cont.isActive) cont.resume(FetchedDoc(finalUrl, ct, body))
                    }
                } catch (e: Exception) {
                    if (cont.isActive) cont.resumeWithException(IOException("Failed to read $url: ${e.message}", e))
                }
            }
        })
    }

    private suspend fun fetchParsed(rt: SiteRuntime, url: String): Pair<FetchedDoc, ParsedPage> {
        val doc = fetch(url)
        val parsed = CustomSiteParser.parseDocument(doc.body, doc.finalUrl, doc.contentType, rt.sourceName)
        return doc to parsed
    }

    private suspend fun buildRuntime(source: CustomSource, startUrl: String): SiteRuntime = coroutineScope {
        val name = source.name // captured for nested helpers

        // Direct audio / stream URL.
        if (CustomSiteParser.isAudioUrl(startUrl)) {
            return@coroutineScope singleTrackRuntime(name, startUrl, startUrl)
        }

        val startDoc = fetch(startUrl)
        val startCt = startDoc.contentType.lowercase(Locale.ROOT)
        val startFinal = startDoc.finalUrl
        if (startCt.startsWith("audio/") || startCt.contains("mpegurl") || startDoc.body.trimStart().startsWith("#EXTM3U")) {
            return@coroutineScope singleTrackRuntime(name, startUrl, startFinal)
        }

        val runtime = SiteRuntime(name, startUrl, startFinal)
        val visited = HashSet<String>()
        visited += startUrl
        visited += startFinal

        fun shouldRegisterPager(parsed: ParsedPage): Boolean =
            parsed.tracks.isNotEmpty() && (parsed.tracks.size >= 2 || parsed.cards.isEmpty())

        fun absorb(parsed: ParsedPage, key: String, kind: SiteSectionKind) {
            parsed.cards.forEach { runtime.addCard(it) }
            runtime.addLinks(parsed.links)
            if (parsed.isFeed) runtime.feedTitle = parsed.albumTitle ?: parsed.title
            if (shouldRegisterPager(parsed)) {
                runtime.registerPager(key, parsed, kind)
            } else {
                // A single stream (e.g. a radio widget) next to cards is not a track list.
                parsed.tracks.forEach { runtime.addTrack(it) }
            }
            runtime.search = runtime.search ?: parsed.search
        }

        val startParsed = runCatching { CustomSiteParser.parseDocument(startDoc.body, startFinal, startDoc.contentType, name) }
            .getOrElse { ParsedPage() }
        runtime.siteTitle = startParsed.title
        val startKind = if (startParsed.isFeed) SiteSectionKind.CATALOG else {
            when (CustomSiteParser.classifyUrl(startFinal, startParsed.title ?: "", "")) {
                SiteSectionKind.CHART, SiteSectionKind.RATED, SiteSectionKind.NEW, SiteSectionKind.CATALOG -> CustomSiteParser.classifyUrl(startFinal, startParsed.title ?: "", "")
                else -> SiteSectionKind.OTHER
            }
        }
        absorb(startParsed, startFinal, startKind)
        if (runtime.pagers.containsKey(startFinal)) runtime.startPagerKey = startFinal

        // Fetch the site home page when the entry point is a deep page to discover navigation/sections.
        val feedUrls = LinkedHashSet<String>()
        feedUrls += startParsed.feedLinks
        val origin = originOf(startFinal)
        val startPath = runCatching { URI(startFinal).path ?: "/" }.getOrDefault("/")
        val homeUrl = origin?.trimEnd('/') + "/"
        if (!startParsed.isFeed && origin != null && startPath.trim('/').isNotEmpty() && homeUrl !in visited) {
            val homeDoc = runCatching { fetch(homeUrl) }.getOrNull()
            if (homeDoc != null) {
                visited += homeUrl
                visited += homeDoc.finalUrl
                val ct = homeDoc.contentType.lowercase(Locale.ROOT)
                if (!ct.startsWith("audio/") && !ct.contains("mpegurl")) {
                    val hp = runCatching { CustomSiteParser.parseDocument(homeDoc.body, homeDoc.finalUrl, homeDoc.contentType, name) }.getOrNull()
                    if (hp != null) {
                        hp.cards.forEach { runtime.addCard(it) }
                        runtime.addLinks(hp.links)
                        feedUrls += hp.feedLinks
                        runtime.search = runtime.search ?: hp.search
                        if (runtime.tracks.isEmpty() && shouldRegisterPager(hp)) {
                            val hk = CustomSiteParser.classifyUrl(homeDoc.finalUrl, hp.title ?: "", "")
                            val kind = if (hk == SiteSectionKind.OTHER) SiteSectionKind.CATALOG else hk
                            runtime.registerPager(homeDoc.finalUrl, hp, kind)
                            if (runtime.startPagerKey == null) runtime.startPagerKey = homeDoc.finalUrl
                        }
                    }
                }
            }
        }

        // RSS/Atom/podcast feeds discovered on the pages.
        val feedsToFetch = feedUrls.filter { it !in visited && CustomSiteParser.hostKey(it) == CustomSiteParser.hostKey(startFinal) }.take(3)
        if (feedsToFetch.isNotEmpty()) {
            val feedResults = feedsToFetch.map { url ->
                async {
                    if (!visited.add(url)) return@async null
                    url to runCatching { fetch(url) }.getOrNull()
                }
            }.awaitAll()
            for (res in feedResults) {
                val pair = res ?: continue
                val url = pair.first
                val doc = pair.second ?: continue
                visited += doc.finalUrl
                val parsed = runCatching { CustomSiteParser.parseDocument(doc.body, doc.finalUrl, doc.contentType, name) }.getOrNull() ?: continue
                if (parsed.tracks.isNotEmpty()) {
                    absorb(parsed, url, SiteSectionKind.OTHER)
                    if (parsed.isFeed && parsed.albumTitle != null) runtime.feedTitle = parsed.albumTitle
                } else if (parsed.isFeed) {
                    runtime.feedTitle = runtime.feedTitle ?: parsed.albumTitle ?: parsed.title
                }
            }
        }

        // Section discovery from navigation links (start + home pages).
        val linksByKind = HashMap<SiteSectionKind, MutableList<SiteLink>>()
        for ((kind, map) in runtime.discoveredLinks) {
            if (kind == SiteSectionKind.OTHER) continue
            linksByKind.getOrPut(kind) { ArrayList() }.addAll(map.values)
        }
        data class SectionRequest(val url: String, val kind: SiteSectionKind)
        val requests = ArrayList<SectionRequest>()
        val requestUrls = HashSet<String>()
        val visitedKeys = visited.map { it.trimEnd('/') }.toSet()
        fun addRequest(link: SiteLink?, kind: SiteSectionKind) {
            if (link == null) return
            val clean = link.url.substringBefore('#')
            val key = clean.trimEnd('/')
            // Skip pages already fetched (ignoring trailing-slash differences, e.g. "/" vs "").
            if (key in visitedKeys || !requestUrls.add(key)) return
            if (CustomSiteParser.hostKey(clean) != CustomSiteParser.hostKey(startFinal)) return
            requests += SectionRequest(clean, kind)
        }
        addRequest(pickIndexLink(linksByKind[SiteSectionKind.GENRE].orEmpty(), GENRE_INDEX_TOKENS), SiteSectionKind.GENRE)
        addRequest(pickIndexLink(linksByKind[SiteSectionKind.ARTIST].orEmpty(), ARTIST_INDEX_TOKENS), SiteSectionKind.ARTIST)
        addRequest(pickIndexLink(linksByKind[SiteSectionKind.ALBUM].orEmpty(), ALBUM_INDEX_TOKENS), SiteSectionKind.ALBUM)
        addRequest(pickIndexLink(linksByKind[SiteSectionKind.COLLECTION].orEmpty(), COLLECTION_INDEX_TOKENS), SiteSectionKind.COLLECTION)
        addRequest(pickContentLink(linksByKind[SiteSectionKind.CHART].orEmpty()), SiteSectionKind.CHART)
        addRequest(pickContentLink(linksByKind[SiteSectionKind.RATED].orEmpty()), SiteSectionKind.RATED)
        addRequest(pickContentLink(linksByKind[SiteSectionKind.NEW].orEmpty()), SiteSectionKind.NEW)
        addRequest(pickContentLink(linksByKind[SiteSectionKind.CATALOG].orEmpty()), SiteSectionKind.CATALOG)

        val sectionRequests = requests.take(10)
        if (sectionRequests.isNotEmpty()) {
            val sem = Semaphore(4)
            val results = sectionRequests.map { req ->
                async {
                    req to sem.withPermit {
                        if (CustomSiteParser.isAudioUrl(req.url)) return@withPermit null
                        runCatching { fetchParsed(runtime, req.url) }.getOrNull()
                    }
                }
            }.awaitAll()
            for ((req, res) in results) {
                if (res == null) continue
                val (doc, parsed) = res
                visited += req.url
                visited += doc.finalUrl
                parsed.cards.forEach { runtime.addCard(it) }
                runtime.addLinks(parsed.links)
                runtime.search = runtime.search ?: parsed.search
                if (shouldRegisterPager(parsed)) {
                    runtime.registerPager(req.url, parsed, req.kind)
                } else {
                    parsed.tracks.forEach { runtime.addTrack(it) }
                    val cardKind = when (req.kind) {
                        SiteSectionKind.GENRE -> ExternalCardKind.GENRE
                        SiteSectionKind.ARTIST -> ExternalCardKind.ARTIST
                        SiteSectionKind.ALBUM -> ExternalCardKind.ALBUM
                        SiteSectionKind.COLLECTION -> ExternalCardKind.COLLECTION
                        else -> null
                    }
                    if (cardKind != null) {
                        // Listing pages where cards are plain links without images.
                        val existing = runtime.explicitCards[cardKind]?.keys.orEmpty().toSet()
                        parsed.links.filter { it.kind == req.kind }.take(80).forEach { l ->
                            if (l.url.lowercase(Locale.ROOT) !in existing) {
                                runtime.addCard(SiteCard(title = l.title, kind = cardKind, url = l.url, imageUrl = l.imageUrl))
                            }
                        }
                    }
                }
            }
        }

        // Prefetch one more page of up to 3 paginated track lists (top / new / catalog / start).
        val prefetch = runtime.pagerOrder.mapNotNull { runtime.pagers[it] }
            .filter { it.nextUrl != null && it.tracks.isNotEmpty() }
            .take(3)
        if (prefetch.isNotEmpty()) {
            val sem = Semaphore(3)
            prefetch.map { pager ->
                async {
                    sem.withPermit {
                        runCatching { fetchNextPagerPage(runtime, pager) }
                    }
                }
            }.awaitAll()
        }

        // No tracks yet: try a few child pages from cards / discovered section links (e.g. album grid).
        if (runtime.tracks.isEmpty()) {
            val childUrls = LinkedHashSet<String>()
            synchronized(runtime) {
                runtime.explicitCards.values.flatMap { it.values }.mapNotNull { it.url }.forEach { u ->
                    if (u !in visited && childUrls.size < 8) childUrls += u
                }
                runtime.discoveredLinks.values.flatMap { it.values }.map { it.url }.forEach { u ->
                    if (u !in visited && childUrls.size < 8) childUrls += u
                }
            }
            val picks = childUrls.take(3)
            if (picks.isNotEmpty()) {
                val results = picks.map { url ->
                    async {
                        url to (
                            if (CustomSiteParser.isAudioUrl(url)) null
                            else runCatching { fetchParsed(runtime, url) }.getOrNull()
                            )
                    }
                }.awaitAll()
                for ((url, res) in results) {
                    if (res == null) continue
                    val (doc, parsed) = res
                    visited += url
                    visited += doc.finalUrl
                    parsed.cards.forEach { runtime.addCard(it) }
                    runtime.addLinks(parsed.links)
                    if (shouldRegisterPager(parsed)) {
                        val kind = CustomSiteParser.classifyUrl(url, parsed.title ?: "", "")
                        runtime.registerPager(url, parsed, kind)
                    } else {
                        parsed.tracks.forEach { runtime.addTrack(it) }
                    }
                }
            }
        }

        runtime.useWeb = runtime.tracks.isEmpty()

        if (!runtime.useWeb) {
            val orderedPagers = runtime.pagerOrder.mapNotNull { runtime.pagers[it] }.filter { it.tracks.isNotEmpty() }
            fun firstOfKind(kind: SiteSectionKind): String? =
                orderedPagers.firstOrNull { runtime.sectionKinds[it.key] == kind }?.key
            val chartKey = firstOfKind(SiteSectionKind.CHART)
            val catalogKey = firstOfKind(SiteSectionKind.CATALOG)
            val startPager = runtime.startPagerKey?.let { runtime.pagers[it] }
            val startIsSubstantial = startPager != null && startPager.tracks.size >= 5
            val feedOrOtherKey = orderedPagers.firstOrNull {
                if (!startIsSubstantial && it.key == runtime.startPagerKey) return@firstOrNull false
                val k = runtime.sectionKinds[it.key]
                k == SiteSectionKind.OTHER || k == SiteSectionKind.NEW || k == SiteSectionKind.RATED
            }?.key
            val bestOtherKey = orderedPagers.filter { it.key != runtime.startPagerKey && it.key != chartKey && it.key != catalogKey }
                .maxByOrNull { it.tracks.size }?.key
            runtime.topKey = chartKey
                ?: (if (startIsSubstantial) runtime.startPagerKey else null)
                ?: catalogKey
                ?: feedOrOtherKey
                ?: bestOtherKey
                ?: runtime.startPagerKey
            runtime.ratedKey = firstOfKind(SiteSectionKind.RATED) ?: runtime.topKey
            runtime.newKey = firstOfKind(SiteSectionKind.NEW)
        }
        runtime
    }

    private fun singleTrackRuntime(name: String, startUrl: String, streamUrl: String): SiteRuntime {
        val rt = SiteRuntime(name, startUrl, streamUrl)
        val track = CustomSiteParser.singleAudioTrack(streamUrl, name)
        rt.siteTitle = name
        rt.addTrack(SiteTrack(track = track, artistName = track.artist, albumName = name, rank = 1))
        return rt
    }

    private fun originOf(url: String): String? = runCatching {
        val uri = URI(url)
        val scheme = uri.scheme ?: return null
        val host = uri.host ?: return null
        val port = if (uri.port > 0) ":${uri.port}" else ""
        "$scheme://$host$port"
    }.getOrNull()

    private fun pathLastSegment(url: String): String {
        val path = runCatching { URI(url).path ?: "" }.getOrDefault("").trim('/').lowercase(Locale.ROOT)
        if (path.isEmpty()) return ""
        var seg = path.substringAfterLast('/')
        seg = seg.substringBefore('?')
        listOf(".html", ".htm", ".php", ".asp", ".aspx", ".jsp").forEach { ext -> if (seg.endsWith(ext)) seg = seg.removeSuffix(ext) }
        return seg
    }

    private val GENRE_INDEX_TOKENS = setOf(
        "genres", "genre", "tags", "tag", "categories", "category", "all-genres", "free-music-tags",
        "categories-moods", "moods", "styles", "genres-music", "music-genres",
    )
    private val ARTIST_INDEX_TOKENS = setOf("artists", "artist", "authors", "author", "performers", "all-artists", "popular-artists")
    private val ALBUM_INDEX_TOKENS = setOf("albums", "album", "releases", "all-albums", "new-releases")
    private val COLLECTION_INDEX_TOKENS = setOf("collections", "collection", "playlists", "playlist", "mixes", "all-collections", "free-music-playlists")

    private fun pickIndexLink(links: List<SiteLink>, tokens: Set<String>): SiteLink? {
        if (links.isEmpty()) return null
        val indexed = links.filter { pathLastSegment(it.url) in tokens }
        if (indexed.isNotEmpty()) {
            // Prefer the shortest URL (the root listing rather than a paginated variant).
            return indexed.minByOrNull { it.url.length }
        }
        return null
    }

    private fun pickContentLink(links: List<SiteLink>): SiteLink? {
        if (links.isEmpty()) return null
        val preferred = links.filter { link ->
            val last = pathLastSegment(link.url)
            last.isNotEmpty() && !last.all { it.isDigit() } && last.length <= 24
        }
        return (preferred.ifEmpty { links }).minByOrNull { it.url.length }
    }

    // ---------------------------------------------------------------------
    // Pager mechanics
    // ---------------------------------------------------------------------

    private suspend fun fetchNextPagerPage(rt: SiteRuntime, pager: SectionPager): Boolean {
        val next = pager.nextUrl ?: return false
        if (pager.fetchedPages >= MAX_PAGES_PER_PAGER) {
            pager.nextUrl = null
            return false
        }
        if (!synchronized(pager) { pager.visited.add(next) }) {
            pager.nextUrl = null
            return false
        }
        val doc = runCatching { fetch(next) }.getOrNull() ?: run {
            pager.nextUrl = null
            return false
        }
        val ct = doc.contentType.lowercase(Locale.ROOT)
        if (ct.startsWith("audio/") || ct.contains("mpegurl")) {
            pager.nextUrl = null
            return false
        }
        val parsed = runCatching { CustomSiteParser.parseDocument(doc.body, doc.finalUrl, doc.contentType, rt.sourceName) }.getOrNull()
        if (parsed == null) {
            pager.nextUrl = null
            return false
        }
        var progressed = false
        synchronized(rt) {
            pager.visited += doc.finalUrl
            if (pager.visited.size > 80) {
                // safety bound for visited set
                val keep = pager.visited.toList().takeLast(20).toHashSet()
                pager.visited.clear(); pager.visited += keep
            }
            for (st in parsed.tracks) {
                val canonical = rt.addTrack(st)
                if (pager.tracks.none { it.track.streamUrl == canonical.track.streamUrl }) {
                    pager.tracks += canonical
                    progressed = true
                }
            }
            var nextNext = parsed.nextUrl
            if (nextNext != null && (nextNext == next || nextNext == doc.finalUrl || nextNext in pager.visited)) nextNext = null
            pager.nextUrl = nextNext
            pager.fetchedPages++
            if (parsed.cards.isNotEmpty()) parsed.cards.forEach { rt.addCard(it) }
            progressed = progressed || nextNext != null
        }
        return progressed
    }

    private suspend fun loadPagerSlice(rt: SiteRuntime, key: String, page: Int, pageSize: Int): ExternalPage {
        val pager = rt.pagers[key] ?: return ExternalPage()
        val offset = (page - 1).coerceAtLeast(0) * pageSize
        var guard = 0
        while (guard < 3) {
            val have = synchronized(rt) { pager.tracks.size }
            if (have >= offset + pageSize) break
            if (pager.nextUrl == null) break
            if (!fetchNextPagerPage(rt, pager)) {
                // Continue only if the fetch itself advanced (e.g. empty intermediate page with next link).
                if (pager.nextUrl == null) break
            }
            guard++
        }
        val (snapshot, nextExists) = synchronized(rt) { pager.tracks.toList() to (pager.nextUrl != null) }
        if (offset >= snapshot.size) return ExternalPage(hasMore = false)
        val slice = snapshot.drop(offset).take(pageSize)
        val hasMore = offset + slice.size < snapshot.size || nextExists
        return ExternalPage(
            tracks = slice.map { it.track },
            hasMore = hasMore,
            nextPage = page + 1,
        )
    }

    private suspend fun loadUrlDetail(rt: SiteRuntime, rawUrl: String, page: Int, pageSize: Int): ExternalPage {
        val url = rawUrl.substringBefore('#')
        if (rt.pagers.containsKey(url)) return loadPagerSlice(rt, url, page, pageSize)
        if (page > 1) return ExternalPage()
        if (CustomSiteParser.isAudioUrl(url)) {
            val track = CustomSiteParser.singleAudioTrack(url, rt.sourceName)
            synchronized(rt) {
                rt.addTrack(SiteTrack(track = track, artistName = track.artist, albumName = rt.sourceName, rank = rt.tracks.size + 1))
            }
            return ExternalPage(tracks = listOf(track), hasMore = false)
        }
        val doc = fetch(url)
        val ct = doc.contentType.lowercase(Locale.ROOT)
        if (ct.startsWith("audio/") || ct.contains("mpegurl") || doc.body.trimStart().startsWith("#EXTM3U")) {
            val track = CustomSiteParser.singleAudioTrack(doc.finalUrl, rt.sourceName)
            synchronized(rt) {
                rt.addTrack(SiteTrack(track = track, artistName = track.artist, albumName = rt.sourceName, rank = rt.tracks.size + 1))
            }
            return ExternalPage(tracks = listOf(track), hasMore = false)
        }
        val parsed = CustomSiteParser.parseDocument(doc.body, doc.finalUrl, doc.contentType, rt.sourceName)
        if (parsed.tracks.isEmpty()) {
            if (parsed.cards.isNotEmpty()) {
                synchronized(rt) {
                    parsed.cards.forEach { rt.addCard(it) }
                    rt.addLinks(parsed.links)
                    rt.search = rt.search ?: parsed.search
                }
                return ExternalPage(cards = parsed.cards.mapNotNull { toExternalCard(it) }, hasMore = false)
            }
            return ExternalPage()
        }
        synchronized(rt) {
            parsed.cards.forEach { rt.addCard(it) }
            rt.addLinks(parsed.links)
            rt.search = rt.search ?: parsed.search
            if (!rt.pagers.containsKey(url)) {
                val pager = SectionPager(url)
                pager.visited += url
                pager.visited += doc.finalUrl
                pager.fetchedPages = 1
                var next = parsed.nextUrl
                if (next == url || next == doc.finalUrl || next == null) next = null
                pager.nextUrl = next
                parsed.tracks.forEach { st ->
                    val canonical = rt.addTrack(st)
                    if (pager.tracks.none { it.track.streamUrl == canonical.track.streamUrl }) pager.tracks += canonical
                }
                rt.pagers[url] = pager
                val kind = CustomSiteParser.classifyUrl(url, parsed.title ?: "", "")
                rt.sectionKinds[url] = if (kind == SiteSectionKind.OTHER) SiteSectionKind.CATALOG else kind
            }
        }
        return loadPagerSlice(rt, url, 1, pageSize)
    }

    private suspend fun createSearchPager(rt: SiteRuntime, spec: SiteSearch, query: String, key: String): SectionPager? {
        val encoded = URLEncoder.encode(query, "UTF-8")
        val url = spec.urlTemplate.replace("{query}", encoded)
        val doc = runCatching { fetch(url) }.getOrNull() ?: return null
        val ct = doc.contentType.lowercase(Locale.ROOT)
        if (ct.startsWith("audio/") || ct.contains("mpegurl")) return null
        val parsed = runCatching { CustomSiteParser.parseDocument(doc.body, doc.finalUrl, doc.contentType, rt.sourceName) }.getOrNull() ?: return null
        if (parsed.tracks.isEmpty()) return null
        val pager = SectionPager(key)
        pager.visited += key
        pager.visited += url
        pager.visited += doc.finalUrl
        pager.fetchedPages = 1
        var next = parsed.nextUrl
        if (next == url || next == doc.finalUrl) next = null
        pager.nextUrl = next
        synchronized(rt) {
            parsed.tracks.forEach { st ->
                val canonical = rt.addTrack(st)
                if (pager.tracks.none { it.track.streamUrl == canonical.track.streamUrl }) pager.tracks += canonical
            }
            if (pager.tracks.isNotEmpty() || pager.nextUrl != null) rt.pagers[key] = pager
        }
        return if (pager.tracks.isNotEmpty() || pager.nextUrl != null) pager else null
    }

    // ---------------------------------------------------------------------
    // Panel building
    // ---------------------------------------------------------------------

    private val TOP_ORDER = compareByDescending<SiteTrack> { it.score }
        .thenBy { it.rank }
        .thenBy { it.track.title.lowercase(Locale.ROOT) }
    private val NEW_ORDER = compareByDescending<SiteTrack> { it.dateMs ?: Long.MIN_VALUE }
        .thenBy { it.rank }
    private val RANK_ORDER = compareBy<SiteTrack> { it.rank }.thenBy { it.track.title.lowercase(Locale.ROOT) }

    private fun derivedPage(rt: SiteRuntime, order: Comparator<SiteTrack>, page: Int, pageSize: Int): ExternalPage {
        val list = synchronized(rt) { rt.tracks.values.sortedWith(order) }
        return derivedFromList(list, page, pageSize)
    }

    private fun derivedFromList(list: List<SiteTrack>, page: Int, pageSize: Int): ExternalPage {
        val offset = ((page - 1).coerceAtLeast(0)) * pageSize
        if (offset >= list.size) return ExternalPage(hasMore = false)
        val slice = list.drop(offset).take(pageSize)
        return ExternalPage(
            tracks = slice.map { it.track },
            hasMore = offset + slice.size < list.size,
            nextPage = page + 1,
        )
    }

    private fun localSearch(rt: SiteRuntime, query: String, page: Int, pageSize: Int): ExternalPage {
        val tokens = query.lowercase(Locale.ROOT).split(Regex("\\s+")).filter { it.isNotBlank() }
        if (tokens.isEmpty()) return ExternalPage()
        val all = synchronized(rt) { rt.tracks.values.sortedWith(RANK_ORDER) }
        fun haystack(t: SiteTrack): String = buildString {
            append(t.track.title).append(' ')
            append(t.artistName).append(' ')
            append(t.albumName.orEmpty()).append(' ')
            append(t.genres.joinToString(" "))
        }.lowercase(Locale.ROOT)
        fun matchesAll(t: SiteTrack): Boolean {
            val h = haystack(t)
            return tokens.all { h.contains(it) }
        }
        var filtered = all.filter(::matchesAll)
        if (filtered.isEmpty()) {
            filtered = all.filter { t -> val h = haystack(t); tokens.any { h.contains(it) } }
        }
        // Ranking: title matches first.
        val titleHits = filtered.filter { t -> val title = t.track.title.lowercase(Locale.ROOT); tokens.any { title.contains(it) } }
        val ordered = (titleHits + filtered.filterNot { it in titleHits }).distinctBy { it.track.streamUrl }
        return derivedFromList(ordered, page, pageSize)
    }

    private fun cardsFor(rt: SiteRuntime, panel: ExternalPanel): List<ExternalCard> {
        val cardKind = when (panel) {
            ExternalPanel.GENRES -> ExternalCardKind.GENRE
            ExternalPanel.ARTISTS -> ExternalCardKind.ARTIST
            ExternalPanel.ALBUMS -> ExternalCardKind.ALBUM
            ExternalPanel.COLLECTIONS -> ExternalCardKind.COLLECTION
            else -> return emptyList()
        }
        val linkKind = when (panel) {
            ExternalPanel.GENRES -> SiteSectionKind.GENRE
            ExternalPanel.ARTISTS -> SiteSectionKind.ARTIST
            ExternalPanel.ALBUMS -> SiteSectionKind.ALBUM
            ExternalPanel.COLLECTIONS -> SiteSectionKind.COLLECTION
            else -> SiteSectionKind.OTHER
        }
        val tracks: List<SiteTrack>
        val explicit: List<SiteCard>
        val links: List<SiteLink>
        val sourceName: String
        synchronized(rt) {
            tracks = rt.tracks.values.toList()
            explicit = rt.explicitCards[cardKind]?.values?.toList().orEmpty()
            links = rt.discoveredLinks[linkKind]?.values?.toList().orEmpty()
            sourceName = rt.sourceName
        }

        val merged: List<SiteCard> = when (panel) {
            ExternalPanel.GENRES -> {
                if (explicit.isNotEmpty()) explicit
                else {
                    val grouped = groupByGenre(tracks)
                    combineCards(grouped, linksToCards(links, cardKind))
                        .ifEmpty { fallbackAll(tracks, cardKind) }
                }
            }

            ExternalPanel.ARTISTS -> {
                if (explicit.isNotEmpty()) explicit
                else groupByArtist(tracks)
                    .ifEmpty { linksToCards(links, cardKind) }
                    .ifEmpty { fallbackAll(tracks, cardKind) }
            }

            ExternalPanel.ALBUMS -> {
                if (explicit.isNotEmpty()) explicit
                else groupByAlbum(tracks, cardKind, sourceName)
                    .ifEmpty { fallbackAll(tracks, cardKind) }
            }

            ExternalPanel.COLLECTIONS -> {
                if (explicit.isNotEmpty()) explicit
                else groupByAlbum(tracks, cardKind, sourceName)
                    .ifEmpty { linksToCards(links, cardKind) }
                    .ifEmpty { fallbackAll(tracks, cardKind) }
            }

            else -> emptyList()
        }
        return merged.mapNotNull { toExternalCard(it) }
    }

    private fun combineCards(primary: List<SiteCard>, secondary: List<SiteCard>): List<SiteCard> {
        val out = LinkedHashMap<String, SiteCard>()
        primary.forEach { out.putIfAbsent(norm(it.title), it) }
        secondary.forEach { out.putIfAbsent(norm(it.title), it) }
        return out.values.take(80)
    }

    private fun linksToCards(links: List<SiteLink>, kind: ExternalCardKind): List<SiteCard> {
        if (links.isEmpty()) return emptyList()
        return links.asSequence()
            .filter { it.title.length in 2..100 && !it.title.equals("all", true) }
            .map { SiteCard(title = it.title, kind = kind, url = it.url, imageUrl = it.imageUrl) }
            .distinctBy { norm(it.title) }
            .take(80)
            .toList()
    }

    private fun groupByGenre(tracks: List<SiteTrack>): List<SiteCard> {
        val map = LinkedHashMap<String, MutableList<SiteTrack>>()
        val display = HashMap<String, String>()
        for (t in tracks) {
            for (g in t.genres) {
                val key = norm(g)
                if (key.isEmpty()) continue
                map.getOrPut(key) { ArrayList() } += t
                display.putIfAbsent(key, g.trim())
            }
        }
        return map.entries
            .sortedWith(compareByDescending<Map.Entry<String, MutableList<SiteTrack>>> { it.value.size }.thenBy { it.key })
            .take(60)
            .map { (key, list) ->
                SiteCard(
                    title = display[key] ?: key,
                    kind = ExternalCardKind.GENRE,
                    filterRef = "filter:genre:$key",
                    count = list.size,
                    imageUrl = list.firstNotNullOfOrNull { it.track.artworkUrl.takeIf { a -> a.isNotBlank() } },
                )
            }
    }

    private fun groupByArtist(tracks: List<SiteTrack>): List<SiteCard> {
        val map = LinkedHashMap<String, MutableList<SiteTrack>>()
        val display = HashMap<String, String>()
        for (t in tracks) {
            val key = norm(t.artistName)
            if (key.isEmpty()) continue
            map.getOrPut(key) { ArrayList() } += t
            display.putIfAbsent(key, t.artistName.trim())
        }
        return map.entries
            .sortedWith(compareByDescending<Map.Entry<String, MutableList<SiteTrack>>> { it.value.size }.thenBy { it.key })
            .take(60)
            .map { (key, list) ->
                SiteCard(
                    title = display[key] ?: key,
                    kind = ExternalCardKind.ARTIST,
                    filterRef = "filter:artist:$key",
                    count = list.size,
                    imageUrl = list.firstNotNullOfOrNull { it.track.artworkUrl.takeIf { a -> a.isNotBlank() } },
                )
            }
    }

    private fun groupByAlbum(tracks: List<SiteTrack>, kind: ExternalCardKind, sourceName: String): List<SiteCard> {
        val map = LinkedHashMap<String, MutableList<SiteTrack>>()
        val display = HashMap<String, String>()
        for (t in tracks) {
            val album = t.albumName?.trim().orEmpty()
            if (album.isEmpty()) continue
            val key = norm(album)
            map.getOrPut(key) { ArrayList() } += t
            display.putIfAbsent(key, album)
        }
        return map.entries
            .sortedWith(compareByDescending<Map.Entry<String, MutableList<SiteTrack>>> { it.value.size }.thenBy { it.key })
            .take(60)
            .map { (key, list) ->
                val subtitle = list.groupingBy { it.artistName }.eachCount().maxByOrNull { it.value }?.key
                SiteCard(
                    title = display[key] ?: key,
                    kind = kind,
                    filterRef = "filter:album:$key",
                    subtitle = subtitle,
                    count = list.size,
                    imageUrl = list.firstNotNullOfOrNull { it.track.artworkUrl.takeIf { a -> a.isNotBlank() } },
                )
            }
    }

    private fun fallbackAll(tracks: List<SiteTrack>, kind: ExternalCardKind): List<SiteCard> {
        if (tracks.isEmpty()) return emptyList()
        return listOf(
            SiteCard(
                title = "All tracks",
                kind = kind,
                filterRef = "filter:all",
                count = tracks.size,
                imageUrl = tracks.firstNotNullOfOrNull { it.track.artworkUrl.takeIf { a -> a.isNotBlank() } },
            ),
        )
    }

    private fun toExternalCard(card: SiteCard): ExternalCard? {
        val ref = card.filterRef ?: card.url?.let { "url:$it" } ?: return null
        return ExternalCard(
            id = "cs_${ref.hashCode().toUInt().toString(16)}",
            title = card.title,
            subtitle = card.subtitle,
            imageUrl = card.imageUrl,
            targetRef = ref,
            kind = card.kind,
            count = card.count,
        )
    }

    private companion object {
        const val MAX_PAGES_PER_PAGER = 80
    }
}
