package com.libertymp3.player.data

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import java.util.concurrent.ConcurrentHashMap

class ArchiveRepository(
    private val api: ArchiveApi,
    private val tracksPerItem: Int = 4,
) {
    private val metadataCache = ConcurrentHashMap<String, List<Track>>()
    private val poolMutex = Mutex()

    @Volatile
    private var recommendationPool: List<Track>? = null

    suspend fun loadFeed(
        category: FeedCategory,
        page: Int,
        pageSize: Int = 10,
    ): List<Track> = loadCategory(category, page, pageSize)

    suspend fun search(
        query: String,
        page: Int = 1,
        pageSize: Int = 10,
    ): List<Track> {
        val sanitized = query.trim().replace("\"", " ").replace(Regex("\\s+"), " ")
        if (sanitized.isBlank()) return emptyList()
        val archiveQuery = "mediatype:audio AND ($sanitized) AND " +
            "collection:(netlabels OR 78rpm OR audio_music OR opensource_audio) AND " +
            "NOT identifier:ird059 AND NOT identifier:333OfCourseThePersonalityIsGone"
        return load(archiveQuery, "downloads desc", page, pageSize, categoryId = null)
    }

    /**
     * Builds (and caches) a diverse candidate pool used by the personal recommendation engine.
     * Every category contributes a handful of top items, so the pool spans many genres.
     */
    suspend fun loadRecommendationPool(force: Boolean = false): List<Track> {
        if (!force) {
            recommendationPool?.let { if (it.isNotEmpty()) return it }
        }
        return poolMutex.withLock {
            if (!force) {
                recommendationPool?.let { if (it.isNotEmpty()) return@withLock it }
            }
            val categories = FeedCatalog.recommendationCategoryIds.mapNotNull { FeedCatalog.categoryById(it) }
            val tracks = coroutineScope {
                categories.map { category ->
                    async(Dispatchers.IO) {
                        try {
                            loadCategory(category, page = 1, pageSize = 3)
                        } catch (e: CancellationException) {
                            throw e
                        } catch (_: Exception) {
                            emptyList()
                        }
                    }
                }.awaitAll().flatten()
            }.distinctBy { it.id }
            if (tracks.isNotEmpty()) {
                recommendationPool = tracks
            }
            tracks
        }
    }

    private suspend fun loadCategory(
        category: FeedCategory,
        page: Int,
        pageSize: Int,
    ): List<Track> = load(category.query, category.sort, page, pageSize, categoryId = category.id)

    private suspend fun load(
        query: String,
        sort: String,
        page: Int,
        pageSize: Int,
        categoryId: String?,
    ): List<Track> = coroutineScope {
        val items = api.searchItems(query, sort, pageSize, page)
        if (items.isEmpty()) return@coroutineScope emptyList()
        val semaphore = Semaphore(8)
        items.map { item ->
            async(Dispatchers.IO) {
                semaphore.withPermit { tracksFor(item) }
            }
        }.awaitAll()
            .flatten()
            .map { track -> if (categoryId != null) track.copy(categoryId = categoryId) else track }
            .distinctBy { it.id }
            .onEach { track -> TrackRegistry.register(track) }
    }

    private suspend fun tracksFor(item: ArchiveItem): List<Track> {
        metadataCache[item.identifier]?.let { return it }
        val json = api.fetchMetadata(item.identifier)
        val tracks = ArchiveParser.parseTracks(item, json, tracksPerItem)
        if (tracks.isNotEmpty()) {
            metadataCache[item.identifier] = tracks
        }
        return tracks
    }
}
