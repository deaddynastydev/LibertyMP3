package com.libertymp3.player.ui

import android.app.Application
import android.content.ComponentName
import android.net.Uri
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.libertymp3.player.HarmoniaApp
import com.libertymp3.player.data.AppLanguage
import com.libertymp3.player.data.ArchiveRepository
import com.libertymp3.player.data.DownloadState
import com.libertymp3.player.data.DownloadStore
import com.libertymp3.player.data.DownloadedTrack
import com.libertymp3.player.data.ExternalMusicRepository
import com.libertymp3.player.data.ExternalSource
import com.libertymp3.player.data.FavoritesStore
import com.libertymp3.player.data.FeedCatalog
import com.libertymp3.player.data.FeedCategory
import com.libertymp3.player.data.LanguageManager
import com.libertymp3.player.data.ListeningHistoryStore
import com.libertymp3.player.data.RecommendationEngine
import com.libertymp3.player.data.SettingsStore
import com.libertymp3.player.data.ShareLinks
import com.libertymp3.player.data.ThemeMode
import com.libertymp3.player.data.Track
import com.libertymp3.player.data.TrackRegistry
import com.libertymp3.player.playback.PlaybackService
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class HomeUiState(
    val categoryId: String = FeedCatalog.defaultCategory.id,
    val tracks: List<Track> = emptyList(),
    val isLoading: Boolean = true,
    val isLoadingMore: Boolean = false,
    val error: String? = null,
    val page: Int = 1,
    val endReached: Boolean = false,
)

data class SearchUiState(
    val query: String = "",
    val tracks: List<Track> = emptyList(),
    val isLoading: Boolean = false,
    val hasSearched: Boolean = false,
    val error: String? = null,
)

data class PlayerUiState(
    val currentTrack: Track? = null,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val shuffle: Boolean = false,
    val repeatMode: Int = Player.REPEAT_MODE_OFF,
    val queue: List<Track> = emptyList(),
    val currentIndex: Int = -1,
    val errorMessage: String? = null,
)

data class ForYouUiState(
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val tracks: List<Track> = emptyList(),
    val personalized: Boolean = false,
    val topArtists: List<String> = emptyList(),
    val topGenres: List<String> = emptyList(),
    val favoriteCount: Int = 0,
    val downloadCount: Int = 0,
    val error: String? = null,
    val hasLoaded: Boolean = false,
)

data class ExternalUiState(
    val source: ExternalSource? = null,
    val tracks: List<Track> = emptyList(),
    val isLoading: Boolean = false,
    val error: String? = null,
    val query: String = "",
    val activeQuery: String? = null,
)

data class ExternalWarningState(
    val visible: Boolean = false,
    val pendingSource: ExternalSource? = null,
)

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val container = (application as HarmoniaApp).container
    private val repository: ArchiveRepository = container.archiveRepository
    private val settingsStore: SettingsStore = container.settingsStore
    private val favoritesStore: FavoritesStore = container.favoritesStore
    private val downloadStore: DownloadStore = container.downloadStore
    private val historyStore: ListeningHistoryStore = container.historyStore
    private val externalRepository: ExternalMusicRepository = container.externalMusicRepository

    val theme: StateFlow<ThemeMode> = settingsStore.theme
    val favorites: StateFlow<List<Track>> = favoritesStore.favorites
    val downloads: StateFlow<List<DownloadedTrack>> = downloadStore.downloads
    val downloadStates: StateFlow<Map<String, DownloadState>> = downloadStore.active
    val externalDisclaimerAccepted: StateFlow<Boolean> = settingsStore.externalDisclaimerAccepted

    private val _language = MutableStateFlow(LanguageManager.current())
    val language: StateFlow<AppLanguage> = _language.asStateFlow()

    private val _home = MutableStateFlow(HomeUiState())
    val home: StateFlow<HomeUiState> = _home.asStateFlow()

    private val _search = MutableStateFlow(SearchUiState())
    val search: StateFlow<SearchUiState> = _search.asStateFlow()

    private val _player = MutableStateFlow(PlayerUiState())
    val player: StateFlow<PlayerUiState> = _player.asStateFlow()

    private val _forYou = MutableStateFlow(ForYouUiState())
    val forYou: StateFlow<ForYouUiState> = _forYou.asStateFlow()

    private val _sharedTrack = MutableStateFlow<Track?>(null)
    val sharedTrack: StateFlow<Track?> = _sharedTrack.asStateFlow()

    private val _external = MutableStateFlow(ExternalUiState())
    val external: StateFlow<ExternalUiState> = _external.asStateFlow()

    private val _warning = MutableStateFlow(ExternalWarningState())
    val warning: StateFlow<ExternalWarningState> = _warning.asStateFlow()

    private val app = application
    private var controller: MediaController? = null
    private val controllerFuture = MediaController.Builder(
        app,
        SessionToken(app, ComponentName(app, PlaybackService::class.java)),
    ).buildAsync()

    private var pendingPlay: Pair<List<Track>, Int>? = null
    private var consecutiveErrors = 0
    private var feedJob: Job? = null
    private var searchJob: Job? = null
    private var forYouJob: Job? = null
    private var externalJob: Job? = null
    private var externalSearchJob: Job? = null
    private var recommendationPool: List<Track>? = null
    private var lastRecordedTrackId: String? = null
    private val externalTopCache = mutableMapOf<ExternalSource, List<Track>>()

    private val playerListener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) {
            syncFromController()
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            if (reason != Player.MEDIA_ITEM_TRANSITION_REASON_PLAYLIST_CHANGED) {
                consecutiveErrors = 0
            }
            if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_PLAYLIST_CHANGED ||
                reason == Player.MEDIA_ITEM_TRANSITION_REASON_SEEK ||
                reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO
            ) {
                _player.update { it.copy(errorMessage = null) }
            }
            syncFromController()
        }

        override fun onPlayerError(error: PlaybackException) {
            val c = controller ?: return
            consecutiveErrors += 1
            if (consecutiveErrors <= 2 && c.hasNextMediaItem()) {
                c.seekToNextMediaItem()
                c.prepare()
                c.play()
            } else {
                _player.update {
                    it.copy(errorMessage = error.errorCodeName, isBuffering = false)
                }
            }
            syncFromController()
        }
    }

    init {
        controllerFuture.addListener({
            try {
                val c = controllerFuture.get()
                controller = c
                c.addListener(playerListener)
                pendingPlay?.let { (tracks, index) ->
                    pendingPlay = null
                    startPlayback(c, tracks, index)
                }
                syncFromController()
            } catch (_: Exception) {
                // Service unavailable; UI keeps working in browse-only mode.
            }
        }, ContextCompat.getMainExecutor(app))

        viewModelScope.launch {
            while (isActive) {
                delay(400)
                val c = controller
                if (c != null && c.isPlaying) {
                    val duration = c.duration.takeIf { it != C.TIME_UNSET && it > 0 }
                    _player.update {
                        it.copy(
                            positionMs = c.currentPosition.coerceAtLeast(0L),
                            durationMs = duration ?: it.durationMs,
                        )
                    }
                }
            }
        }

        viewModelScope.launch {
            combine(favorites, downloads, historyStore.history) { favs, dls, hist ->
                Triple(favs, dls, hist)
            }.collect {
                if (_forYou.value.hasLoaded && recommendationPool != null) {
                    recomputeRecommendations()
                }
            }
        }

        loadFeedPage(FeedCatalog.defaultCategory, page = 1, append = false)
    }

    // ---------------------------------------------------------------------
    // Feed
    // ---------------------------------------------------------------------

    fun selectCategory(category: FeedCategory) {
        if (_home.value.categoryId == category.id && _home.value.tracks.isNotEmpty()) return
        _home.value = HomeUiState(categoryId = category.id, isLoading = true)
        loadFeedPage(category, page = 1, append = false)
    }

    fun retryHome() {
        val category = FeedCatalog.categoryById(_home.value.categoryId) ?: FeedCatalog.defaultCategory
        _home.update { it.copy(isLoading = true, error = null) }
        loadFeedPage(category, page = 1, append = false)
    }

    fun loadMoreHome() {
        val state = _home.value
        if (state.isLoading || state.isLoadingMore || state.endReached) return
        val category = FeedCatalog.categoryById(state.categoryId) ?: return
        _home.update { it.copy(isLoadingMore = true, error = null) }
        loadFeedPage(category, page = state.page + 1, append = true)
    }

    private fun loadFeedPage(category: FeedCategory, page: Int, append: Boolean) {
        feedJob?.cancel()
        feedJob = viewModelScope.launch {
            try {
                val result = repository.loadFeed(category, page)
                _home.update { state ->
                    if (state.categoryId != category.id) {
                        state
                    } else {
                        val merged = if (append) {
                            (state.tracks + result).distinctBy { it.id }
                        } else {
                            result.distinctBy { it.id }
                        }
                        state.copy(
                            tracks = merged,
                            isLoading = false,
                            isLoadingMore = false,
                            error = null,
                            page = page,
                            endReached = result.isEmpty(),
                        )
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("LibertyMP3", "Feed load failed for ${category.id}: ${e.javaClass.name}: ${e.message}", e)
                _home.update { state ->
                    if (state.categoryId != category.id) {
                        state
                    } else {
                        state.copy(
                            isLoading = false,
                            isLoadingMore = false,
                            error = e.message ?: "Unknown error",
                        )
                    }
                }
            }
        }
    }

    // ---------------------------------------------------------------------
    // Search
    // ---------------------------------------------------------------------

    fun onQueryChange(query: String) {
        _search.update { it.copy(query = query) }
        searchJob?.cancel()
        val trimmed = query.trim()
        if (trimmed.isEmpty()) {
            _search.value = SearchUiState()
            return
        }
        if (trimmed.length < 2) {
            _search.update { it.copy(tracks = emptyList(), hasSearched = false, isLoading = false, error = null) }
            return
        }
        searchJob = viewModelScope.launch {
            delay(650)
            performSearch(trimmed)
        }
    }

    fun submitSearch() {
        searchJob?.cancel()
        val query = _search.value.query.trim()
        if (query.isEmpty()) return
        searchJob = viewModelScope.launch { performSearch(query) }
    }

    fun searchSuggestion(suggestion: String) {
        searchJob?.cancel()
        _search.update { it.copy(query = suggestion) }
        searchJob = viewModelScope.launch { performSearch(suggestion) }
    }

    private suspend fun performSearch(query: String) {
        _search.update { it.copy(isLoading = true, hasSearched = true, error = null) }
        try {
            val result = repository.search(query, page = 1).distinctBy { it.id }
            _search.update { state ->
                if (state.query.trim() == query) {
                    state.copy(tracks = result, isLoading = false, hasSearched = true, error = null)
                } else {
                    state
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("LibertyMP3", "Search failed for query=$query", e)
            _search.update { state ->
                if (state.query.trim() == query) {
                    state.copy(isLoading = false, error = e.message ?: "Unknown error", tracks = emptyList())
                } else {
                    state
                }
            }
        }
    }

    // ---------------------------------------------------------------------
    // Favorites / downloads / settings
    // ---------------------------------------------------------------------

    fun toggleFavorite(track: Track) {
        favoritesStore.toggle(track)
    }

    fun toggleDownload(track: Track) {
        val state = downloadStates.value[track.id]
        when {
            state is DownloadState.Downloading -> downloadStore.cancel(track.id)
            downloadStore.localFile(track.id) != null -> Unit
            else -> downloadStore.download(track)
        }
    }

    fun deleteDownload(trackId: String) {
        downloadStore.delete(trackId)
    }

    fun setTheme(mode: ThemeMode) {
        settingsStore.setTheme(mode)
    }

    fun setLanguage(language: AppLanguage) {
        _language.value = language
        LanguageManager.set(language)
    }

    // ---------------------------------------------------------------------
    // Personal recommendations ("For you")
    // ---------------------------------------------------------------------

    fun openForYou() {
        val state = _forYou.value
        if (!state.hasLoaded && !state.isLoading) {
            loadForYou(force = false)
        } else if (state.hasLoaded && recommendationPool != null) {
            recomputeRecommendations()
        }
    }

    fun refreshForYou() {
        val state = _forYou.value
        if (state.isLoading || state.isRefreshing) return
        loadForYou(force = true)
    }

    private fun loadForYou(force: Boolean) {
        forYouJob?.cancel()
        val wasLoaded = _forYou.value.hasLoaded
        _forYou.update { it.copy(isLoading = !wasLoaded, isRefreshing = wasLoaded, error = null) }
        forYouJob = viewModelScope.launch {
            try {
                val pool = repository.loadRecommendationPool(force)
                recommendationPool = pool
                if (pool.isEmpty()) {
                    _forYou.update {
                        it.copy(isLoading = false, isRefreshing = false, hasLoaded = true, error = "empty")
                    }
                } else {
                    recomputeRecommendations()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("LibertyMP3", "For You pool load failed", e)
                _forYou.update {
                    it.copy(isLoading = false, isRefreshing = false, error = e.message ?: "error")
                }
            }
        }
    }

    private fun recomputeRecommendations() {
        val pool = recommendationPool ?: return
        val combinedPool = (pool + home.value.tracks).distinctBy { it.id }
        val profile = RecommendationEngine.buildProfile(
            favorites = favorites.value,
            downloads = downloads.value.map { it.track },
            history = historyStore.history.value,
        )
        val result = RecommendationEngine.recommend(combinedPool, profile, limit = 30)
        _forYou.update { state ->
            state.copy(
                tracks = result.tracks,
                personalized = result.personalized,
                topArtists = result.topArtists,
                topGenres = result.topGenres,
                favoriteCount = favorites.value.size,
                downloadCount = downloads.value.size,
                isLoading = false,
                isRefreshing = false,
                error = null,
                hasLoaded = true,
            )
        }
    }

    // ---------------------------------------------------------------------
    // External sources (Zaycev.net, Hitmo.net, Hitmos.fm)
    // ---------------------------------------------------------------------

    fun requestExternalSource(source: ExternalSource) {
        if (settingsStore.externalDisclaimerAccepted.value) {
            openExternalSource(source)
        } else {
            _warning.value = ExternalWarningState(visible = true, pendingSource = source)
        }
    }

    fun acceptExternalDisclaimer() {
        settingsStore.setExternalDisclaimerAccepted(true)
        val pending = _warning.value.pendingSource
        _warning.value = ExternalWarningState()
        if (pending != null) {
            openExternalSource(pending)
        }
    }

    fun dismissExternalDisclaimer() {
        _warning.value = ExternalWarningState()
    }

    fun showExternalDisclaimer() {
        _warning.value = ExternalWarningState(visible = true, pendingSource = null)
    }

    fun closeExternalSource() {
        externalJob?.cancel()
        externalSearchJob?.cancel()
        _external.value = ExternalUiState()
    }

    private fun openExternalSource(source: ExternalSource) {
        externalJob?.cancel()
        externalSearchJob?.cancel()
        _external.value = ExternalUiState(source = source, isLoading = true)
        loadExternal(source, query = null)
    }

    fun onExternalQueryChange(query: String) {
        val source = _external.value.source ?: return
        _external.update { it.copy(query = query) }
        externalSearchJob?.cancel()
        val trimmed = query.trim()
        if (trimmed.isEmpty()) {
            loadExternal(source, query = null)
            return
        }
        if (trimmed.length < 2) return
        externalSearchJob = viewModelScope.launch {
            delay(650)
            loadExternal(source, query = trimmed)
        }
    }

    fun submitExternalSearch() {
        val source = _external.value.source ?: return
        externalSearchJob?.cancel()
        val query = _external.value.query.trim()
        loadExternal(source, query = query.takeIf { it.isNotEmpty() })
    }

    fun refreshExternal() {
        val state = _external.value
        val source = state.source ?: return
        val query = state.activeQuery ?: state.query.trim().takeIf { it.isNotEmpty() }
        if (query == null) {
            externalTopCache.remove(source)
        }
        loadExternal(source, query)
    }

    private fun loadExternal(source: ExternalSource, query: String?) {
        externalJob?.cancel()
        _external.update { state ->
            if (state.source != source) state
            else state.copy(isLoading = true, error = null)
        }
        externalJob = viewModelScope.launch {
            try {
                val tracks = if (query.isNullOrBlank()) {
                    externalTopCache[source] ?: externalRepository.loadTop(source).also {
                        externalTopCache[source] = it
                    }
                } else {
                    externalRepository.search(source, query)
                }
                TrackRegistry.register(tracks)
                _external.update { state ->
                    if (state.source != source) {
                        state
                    } else {
                        state.copy(
                            tracks = tracks,
                            isLoading = false,
                            error = null,
                            activeQuery = query?.takeIf { it.isNotBlank() },
                            query = query.orEmpty(),
                        )
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("LibertyMP3", "External source ${source.key} failed: ${e.javaClass.name}: ${e.message}", e)
                _external.update { state ->
                    if (state.source != source) {
                        state
                    } else {
                        state.copy(
                            isLoading = false,
                            error = e.message ?: "error",
                        )
                    }
                }
            }
        }
    }

    // ---------------------------------------------------------------------
    // Deep links / sharing
    // ---------------------------------------------------------------------

    fun openSharedLink(link: String) {
        val track = ShareLinks.parseLink(link) ?: return
        TrackRegistry.register(track)
        _sharedTrack.value = track
        viewModelScope.launch {
            val playable = if (track.source == ExternalSource.ZAYCEV.displayName && !track.playToken.isNullOrBlank()) {
                try {
                    externalRepository.refreshZaycevTrack(track)
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    null
                } ?: track
            } else {
                track
            }
            if (playable !== track) {
                TrackRegistry.register(playable)
            }
            playTracks(listOf(playable), 0)
        }
    }

    fun consumeSharedTrack() {
        _sharedTrack.value = null
    }

    // ---------------------------------------------------------------------
    // Playback
    // ---------------------------------------------------------------------

    fun playTracks(tracks: List<Track>, startIndex: Int) {
        if (tracks.isEmpty()) return
        val index = startIndex.coerceIn(0, tracks.lastIndex)
        val c = controller
        if (c == null) {
            pendingPlay = tracks to index
            return
        }
        startPlayback(c, tracks, index)
    }

    fun playAtQueueIndex(index: Int) {
        val c = controller ?: return
        if (index !in 0 until c.mediaItemCount) return
        consecutiveErrors = 0
        _player.update { it.copy(errorMessage = null) }
        c.seekTo(index, 0L)
        c.prepare()
        c.play()
        syncFromController()
    }

    private fun startPlayback(c: MediaController, tracks: List<Track>, startIndex: Int) {
        TrackRegistry.register(tracks)
        consecutiveErrors = 0
        _player.update { it.copy(errorMessage = null) }
        c.setMediaItems(tracks.map { it.toMediaItem() }, startIndex, 0L)
        c.prepare()
        c.play()
        syncFromController()
    }

    fun togglePlayPause() {
        val c = controller ?: return
        if (c.mediaItemCount == 0) return
        if (c.isPlaying) {
            c.pause()
        } else {
            if (c.playbackState == Player.STATE_ENDED) {
                c.seekTo(0, 0L)
                c.prepare()
            } else if (c.playbackState == Player.STATE_IDLE) {
                c.prepare()
            }
            c.play()
        }
        syncFromController()
    }

    fun next() {
        val c = controller ?: return
        if (c.hasNextMediaItem()) {
            c.seekToNextMediaItem()
        }
    }

    fun previous() {
        val c = controller ?: return
        if (c.currentPosition > 3_000L) {
            c.seekTo(0L)
        } else if (c.hasPreviousMediaItem()) {
            c.seekToPreviousMediaItem()
        } else {
            c.seekTo(0L)
        }
    }

    fun seekTo(positionMs: Long) {
        val c = controller ?: return
        val target = positionMs.coerceAtLeast(0L)
        c.seekTo(target)
        _player.update { it.copy(positionMs = target) }
    }

    fun toggleShuffle() {
        val c = controller ?: return
        c.shuffleModeEnabled = !c.shuffleModeEnabled
        syncFromController()
    }

    fun cycleRepeatMode() {
        val c = controller ?: return
        val next = when (c.repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
        c.repeatMode = next
        syncFromController()
    }

    private fun syncFromController() {
        val c = controller ?: return
        val count = c.mediaItemCount
        val queue = if (count > 0) {
            (0 until count).mapNotNull { index -> mediaItemToTrack(c.getMediaItemAt(index)) }
        } else {
            emptyList()
        }
        val current = c.currentMediaItem?.let { mediaItemToTrack(it) }
        if (current != null && current.id.isNotBlank() && current.id != lastRecordedTrackId) {
            lastRecordedTrackId = current.id
            historyStore.record(current)
        }
        val duration = c.duration.takeIf { it != C.TIME_UNSET && it > 0 } ?: current?.durationMs ?: 0L
        _player.update { previous ->
            previous.copy(
                currentTrack = current,
                isPlaying = c.isPlaying,
                isBuffering = c.playbackState == Player.STATE_BUFFERING,
                positionMs = c.currentPosition.coerceAtLeast(0L),
                durationMs = duration,
                shuffle = c.shuffleModeEnabled,
                repeatMode = c.repeatMode,
                queue = queue,
                currentIndex = if (count > 0) c.currentMediaItemIndex else -1,
            )
        }
    }

    private fun Track.toMediaItem(): MediaItem {
        val localUri = downloadStore.localFile(id)?.let { Uri.fromFile(it).toString() }
        return MediaItem.Builder()
            .setMediaId(id)
            .setUri(localUri ?: streamUrl)
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(title)
                    .setArtist(artist)
                    .setAlbumTitle(album)
                    .setArtworkUri(artworkUrl.takeIf { it.isNotBlank() }?.let { Uri.parse(it) })
                    .build()
            )
            .build()
    }

    @Suppress("DEPRECATION")
    private fun mediaItemToTrack(item: MediaItem): Track {
        TrackRegistry.get(item.mediaId)?.let { return it }
        val metadata = item.mediaMetadata
        return Track(
            id = item.mediaId,
            title = metadata.title?.toString().orEmpty().ifBlank { "Unknown track" },
            artist = metadata.artist?.toString().orEmpty().ifBlank { "Internet Archive" },
            album = metadata.albumTitle?.toString().orEmpty().ifBlank { "Internet Archive" },
            identifier = "",
            fileName = "",
            streamUrl = item.localConfiguration?.uri?.toString().orEmpty(),
            pageUrl = "https://archive.org",
            artworkUrl = metadata.artworkUri?.toString().orEmpty(),
            durationMs = null,
            licenseUrl = null,
        )
    }

    override fun onCleared() {
        controller?.removeListener(playerListener)
        controller = null
        MediaController.releaseFuture(controllerFuture)
        super.onCleared()
    }
}
