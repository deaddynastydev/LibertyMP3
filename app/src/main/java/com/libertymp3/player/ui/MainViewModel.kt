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
import com.libertymp3.player.data.CustomSource
import com.libertymp3.player.data.CustomSiteRepository
import com.libertymp3.player.data.CustomSourceStore
import com.libertymp3.player.data.CustomWebFallbackException
import com.libertymp3.player.data.DownloadedTrack
import com.libertymp3.player.data.ExternalCard
import com.libertymp3.player.data.ExternalMusicRepository
import com.libertymp3.player.data.ExternalPage
import com.libertymp3.player.data.ExternalPanel
import com.libertymp3.player.data.ExternalSource
import com.libertymp3.player.data.FavoritesStore
import com.libertymp3.player.data.RadioPanel
import com.libertymp3.player.data.RadioRepository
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
import com.libertymp3.player.data.UpdateCheckResult
import com.libertymp3.player.data.UpdateDownloadResult
import com.libertymp3.player.data.UpdateError
import com.libertymp3.player.data.UpdateReleaseInfo
import com.libertymp3.player.data.UpdateRepository
import com.libertymp3.player.playback.PlaybackService
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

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
    val sources: List<String> = emptyList(),
    val externalCount: Int = 0,
)

data class ExternalUiState(
    val source: ExternalSource? = null,
    val customSource: CustomSource? = null,
    val panel: ExternalPanel? = null,
    val tracks: List<Track> = emptyList(),
    val cards: List<ExternalCard> = emptyList(),
    val isLoading: Boolean = false,
    val isLoadingMore: Boolean = false,
    val error: String? = null,
    val query: String = "",
    val activeQuery: String? = null,
    val detailRef: String? = null,
    val detailTitle: String? = null,
    val hasMore: Boolean = false,
    val nextPage: Int = 2,
    val customUseWeb: Boolean = false,
    val customFinalUrl: String? = null,
)

data class ExternalWarningState(
    val visible: Boolean = false,
    val pendingSource: ExternalSource? = null,
    val pendingCustom: CustomSource? = null,
)

data class RadioUiState(
    val panel: RadioPanel = RadioPanel.POPULAR,
    val query: String = "",
    val activeQuery: String? = null,
    val detailRef: String? = null,
    val detailTitle: String? = null,
    val tracks: List<Track> = emptyList(),
    val cards: List<ExternalCard> = emptyList(),
    val isLoading: Boolean = false,
    val isLoadingMore: Boolean = false,
    val error: String? = null,
    val hasMore: Boolean = false,
    val nextPage: Int = 2,
    val hasLoaded: Boolean = false,
)

enum class UpdatePhase {
    IDLE,
    CHECKING,
    UP_TO_DATE,
    AVAILABLE,
    DOWNLOADING,
    READY,
    NEEDS_PERMISSION,
    ERROR,
}

data class UpdateUiState(
    val dialogVisible: Boolean = false,
    val phase: UpdatePhase = UpdatePhase.IDLE,
    val available: UpdateReleaseInfo? = null,
    val progressPercent: Int? = null,
    val downloadedBytes: Long = 0L,
    val totalBytes: Long = 0L,
    val apkPath: String? = null,
    val error: UpdateError? = null,
    val manual: Boolean = false,
    val fromDownload: Boolean = false,
)

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val container = (application as HarmoniaApp).container
    private val repository: ArchiveRepository = container.archiveRepository
    private val settingsStore: SettingsStore = container.settingsStore
    private val favoritesStore: FavoritesStore = container.favoritesStore
    private val downloadStore: DownloadStore = container.downloadStore
    private val historyStore: ListeningHistoryStore = container.historyStore
    private val externalRepository: ExternalMusicRepository = container.externalMusicRepository
    private val customSiteRepository: CustomSiteRepository = container.customSiteRepository
    private val radioRepository: RadioRepository = container.radioRepository
    private val customSourceStore: CustomSourceStore = container.customSourceStore
    private val updateRepository: UpdateRepository = container.updateRepository

    val theme: StateFlow<ThemeMode> = settingsStore.theme
    val favorites: StateFlow<List<Track>> = favoritesStore.favorites
    val downloads: StateFlow<List<DownloadedTrack>> = downloadStore.downloads
    val downloadStates: StateFlow<Map<String, DownloadState>> = downloadStore.active
    val externalDisclaimerAccepted: StateFlow<Boolean> = settingsStore.externalDisclaimerAccepted
    val customSources: StateFlow<List<CustomSource>> = customSourceStore.sources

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

    private val _radio = MutableStateFlow(RadioUiState())
    val radio: StateFlow<RadioUiState> = _radio.asStateFlow()

    private val _update = MutableStateFlow(UpdateUiState())
    val update: StateFlow<UpdateUiState> = _update.asStateFlow()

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
    private var customJob: Job? = null
    private var radioJob: Job? = null
    private var radioSearchJob: Job? = null
    private var updateJob: Job? = null
    private var recommendationPool: List<Track>? = null
    private var thirdPartyWavePool: List<Track>? = null
    private var thirdPartyWavePoolKey: String = ""
    private var lastRecordedTrackId: String? = null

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
        checkForUpdates(manual = false)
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
            // Keep the raw text (including spaces) so the input is never rewritten under the
            // cursor; only the search results are reset.
            _search.update {
                it.copy(tracks = emptyList(), isLoading = false, hasSearched = false, error = null)
            }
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
        // Live radio streams and other tracks without a file name cannot be saved offline.
        if (track.fileName.isBlank()) return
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
                val customKey = customSourceStore.sources.value
                    .joinToString("|") { "${it.id}:${it.url}" }
                // Archive and third-party catalogues load concurrently; a slow/failing external
                // source never blocks the wave, it just contributes no tracks this round.
                val (pool, thirdParty) = coroutineScope {
                    val archiveDeferred = async { repository.loadRecommendationPool(force) }
                    val thirdPartyDeferred = async { loadThirdPartyWavePool(force, customKey) }
                    archiveDeferred.await() to thirdPartyDeferred.await()
                }
                recommendationPool = pool
                thirdPartyWavePool = thirdParty
                thirdPartyWavePoolKey = customKey
                if (pool.isEmpty() && thirdParty.isEmpty()) {
                    _forYou.update {
                        it.copy(isLoading = false, isRefreshing = false, hasLoaded = true, error = "empty")
                    }
                } else {
                    recomputeRecommendations()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("LibertyMP3", "Sound Wave pool load failed", e)
                _forYou.update {
                    it.copy(isLoading = false, isRefreshing = false, error = e.message ?: "error")
                }
            }
        }
    }

    /**
     * Collects a fresh third-party catalogue slice for the Sound Wave: one popular panel from
     * each built-in source (Zaycev.net, Hitmo.net, Hitmos.fm) plus up to three user-added sites.
     * Every source is requested in parallel with its own timeout and error isolation.
     */
    private suspend fun loadThirdPartyWavePool(force: Boolean, customKey: String): List<Track> {
        if (!force) {
            thirdPartyWavePool
                ?.takeIf { it.isNotEmpty() && thirdPartyWavePoolKey == customKey }
                ?.let { return it }
        }
        val customSources = customSourceStore.sources.value.take(3)
        return coroutineScope {
            val builtIn = listOf(
                async {
                    loadWaveSource("Zaycev.net") {
                        externalRepository.loadPanel(
                            ExternalSource.ZAYCEV,
                            ExternalPanel.TOP_CHARTS,
                            page = 1,
                            pageSize = WAVE_ZAYCEV_PAGE_SIZE,
                        ).tracks
                    }
                },
                async {
                    loadWaveSource("Hitmo.net") {
                        externalRepository.loadPanel(
                            ExternalSource.HITMO,
                            ExternalPanel.TOP_CHARTS,
                            page = 1,
                            pageSize = WAVE_SOURCE_PAGE_SIZE,
                        ).tracks
                    }
                },
                async {
                    loadWaveSource("Hitmos.fm") {
                        externalRepository.loadPanel(
                            ExternalSource.HITMOS,
                            ExternalPanel.NEW_RELEASES,
                            page = 1,
                            pageSize = WAVE_SOURCE_PAGE_SIZE,
                        ).tracks
                    }
                },
            )
            val customJobs = customSources.map { custom ->
                async {
                    withTimeoutOrNull(WAVE_CUSTOM_TIMEOUT_MS) {
                        try {
                            customSiteRepository.loadPanel(
                                custom,
                                ExternalPanel.TOP_CHARTS,
                                page = 1,
                                pageSize = WAVE_CUSTOM_PAGE_SIZE,
                            ).tracks
                        } catch (e: CancellationException) {
                            throw e
                        } catch (_: CustomWebFallbackException) {
                            emptyList()
                        } catch (e: Exception) {
                            Log.w("LibertyMP3", "Sound Wave custom site ${custom.name} failed: ${e.message}")
                            emptyList()
                        }
                    }.orEmpty()
                }
            }
            (builtIn + customJobs).awaitAll()
                .flatten()
                .filter { it.streamUrl.isNotBlank() }
                .distinctBy { it.id }
        }
    }

    private suspend fun loadWaveSource(label: String, block: suspend () -> List<Track>): List<Track> =
        withTimeoutOrNull(WAVE_SOURCE_TIMEOUT_MS) {
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("LibertyMP3", "Sound Wave source $label failed: ${e.javaClass.simpleName}: ${e.message}")
                emptyList()
            }
        }.orEmpty()

    private fun recomputeRecommendations() {
        val pool = recommendationPool ?: return
        val thirdParty = thirdPartyWavePool.orEmpty()
        val combinedPool = (pool + thirdParty + home.value.tracks).distinctBy { it.id }
        val profile = RecommendationEngine.buildProfile(
            favorites = favorites.value,
            downloads = downloads.value.map { it.track },
            history = historyStore.history.value,
        )
        val result = RecommendationEngine.recommend(
            pool = combinedPool,
            profile = profile,
            limit = WAVE_TRACKS_LIMIT,
            externalRatio = WAVE_EXTERNAL_RATIO,
        )
        val sourceNames = combinedPool
            .mapNotNull { it.source.trim().takeIf { name -> name.isNotEmpty() } }
            .distinct()
        _forYou.update { state ->
            state.copy(
                tracks = result.tracks,
                personalized = result.personalized,
                topArtists = result.topArtists,
                topGenres = result.topGenres,
                favoriteCount = favorites.value.size,
                downloadCount = downloads.value.size,
                sources = sourceNames,
                externalCount = result.tracks.count(RecommendationEngine::isThirdPartyTrack),
                isLoading = false,
                isRefreshing = false,
                error = null,
                hasLoaded = true,
            )
        }
    }

    // ---------------------------------------------------------------------
    // External sources (Zaycev.net, Hitmo.net, Hitmos.fm) + custom sites
    // ---------------------------------------------------------------------

    fun requestExternalSource(source: ExternalSource) {
        if (settingsStore.externalDisclaimerAccepted.value) {
            openExternalSource(source)
        } else {
            _warning.value = ExternalWarningState(visible = true, pendingSource = source)
        }
    }

    fun requestCustomSource(source: CustomSource) {
        if (settingsStore.externalDisclaimerAccepted.value) {
            openCustomSource(source)
        } else {
            _warning.value = ExternalWarningState(visible = true, pendingCustom = source)
        }
    }

    fun addCustomSource(name: String, url: String): Boolean = customSourceStore.add(name, url)

    fun removeCustomSource(id: String) {
        customSourceStore.remove(id)
        val current = _external.value.customSource
        if (current?.id == id) {
            customSiteRepository.invalidate(current)
            closeExternalSource()
        }
    }

    fun acceptExternalDisclaimer() {
        settingsStore.setExternalDisclaimerAccepted(true)
        val pending = _warning.value
        _warning.value = ExternalWarningState()
        val custom = pending.pendingCustom
        if (custom != null) {
            openCustomSource(custom)
        } else if (pending.pendingSource != null) {
            openExternalSource(pending.pendingSource)
        }
    }

    fun dismissExternalDisclaimer() {
        _warning.value = ExternalWarningState()
    }

    fun showExternalDisclaimer() {
        _warning.value = ExternalWarningState(visible = true)
    }

    fun closeExternalSource() {
        externalJob?.cancel()
        externalSearchJob?.cancel()
        customJob?.cancel()
        _external.value = ExternalUiState()
    }

    private fun openExternalSource(source: ExternalSource) {
        externalJob?.cancel()
        externalSearchJob?.cancel()
        customJob?.cancel()
        _external.value = ExternalUiState(
            source = source,
            panel = source.defaultPanel,
            isLoading = true,
        )
        loadExternalPage(page = 1, append = false)
    }

    fun selectExternalPanel(panel: ExternalPanel) {
        val state = _external.value
        val source = state.source
        val custom = state.customSource
        if (source == null && custom == null) return
        externalSearchJob?.cancel()
        _external.value = if (custom != null) {
            ExternalUiState(customSource = custom, panel = panel, isLoading = true)
        } else {
            ExternalUiState(source = source, panel = panel, isLoading = true)
        }
        loadExternalPage(page = 1, append = false)
    }

    fun openExternalCard(card: ExternalCard) {
        val state = _external.value
        val source = state.source
        val custom = state.customSource
        if (source == null && custom == null) return
        externalSearchJob?.cancel()
        _external.value = if (custom != null) {
            ExternalUiState(
                customSource = custom,
                panel = state.panel,
                detailRef = card.targetRef,
                detailTitle = card.title,
                isLoading = true,
            )
        } else {
            ExternalUiState(
                source = source,
                panel = state.panel,
                detailRef = card.targetRef,
                detailTitle = card.title,
                isLoading = true,
            )
        }
        loadExternalPage(page = 1, append = false)
    }

    fun externalBackToPanel() {
        val state = _external.value
        val source = state.source
        val custom = state.customSource
        if (source == null && custom == null) return
        externalSearchJob?.cancel()
        _external.value = if (custom != null) {
            ExternalUiState(
                customSource = custom,
                panel = state.panel ?: ExternalPanel.TOP_CHARTS,
                isLoading = true,
            )
        } else {
            ExternalUiState(
                source = source,
                panel = state.panel ?: source!!.defaultPanel,
                isLoading = true,
            )
        }
        loadExternalPage(page = 1, append = false)
    }

    fun onExternalQueryChange(query: String) {
        val state = _external.value
        if (state.source == null && state.customSource == null) return
        _external.update { it.copy(query = query) }
        externalSearchJob?.cancel()
        val trimmed = query.trim()
        if (trimmed.isEmpty()) {
            // Only an actually empty field returns to the panel. Whitespace-only input is kept
            // verbatim so typing spaces (or replacing the whole query) never moves the caret.
            if (query.isEmpty()) externalBackToPanel()
            return
        }
        if (trimmed.length < 2) return
        externalSearchJob = viewModelScope.launch {
            delay(650)
            startExternalSearch(trimmed)
        }
    }

    fun submitExternalSearch() {
        val state = _external.value
        if (state.source == null && state.customSource == null) return
        externalSearchJob?.cancel()
        val query = state.query.trim()
        if (query.isEmpty()) {
            externalBackToPanel()
            return
        }
        startExternalSearch(query)
    }

    private fun startExternalSearch(query: String) {
        externalJob?.cancel()
        // Preserve the raw text in `query` (it may end with a space the user has just typed);
        // only `activeQuery`, which is sent to the site, uses the trimmed value.
        _external.update { state ->
            state.copy(
                activeQuery = query,
                detailRef = null,
                detailTitle = null,
                tracks = emptyList(),
                cards = emptyList(),
                isLoading = true,
                isLoadingMore = false,
                error = null,
                hasMore = false,
                nextPage = 2,
                customUseWeb = false,
                customFinalUrl = null,
            )
        }
        loadExternalPage(page = 1, append = false)
    }

    fun refreshExternal() {
        val state = _external.value
        when {
            state.customSource != null -> {
                val custom = state.customSource
                customSiteRepository.invalidate(custom)
                if (state.customUseWeb) {
                    openCustomSource(custom, force = true)
                } else {
                    externalJob?.cancel()
                    _external.update { it.copy(isLoading = true, isLoadingMore = false, error = null) }
                    loadExternalPage(page = 1, append = false)
                }
            }

            state.source != null -> loadExternalPage(page = 1, append = false)
        }
    }

    fun loadMoreExternal() {
        val state = _external.value
        if ((state.source == null && state.customSource == null) || state.customUseWeb) return
        if (state.isLoading || state.isLoadingMore || !state.hasMore) return
        _external.update { it.copy(isLoadingMore = true) }
        loadExternalPage(page = state.nextPage, append = true)
    }

    private fun loadExternalPage(page: Int, append: Boolean) {
        val snapshot = _external.value
        val source = snapshot.source
        val custom = snapshot.customSource
        if (source == null && custom == null) return
        val defaultPanel = source?.defaultPanel ?: ExternalPanel.TOP_CHARTS
        val request = when {
            snapshot.activeQuery != null -> ExternalRequest.Search(snapshot.activeQuery)
            snapshot.detailRef != null -> ExternalRequest.Detail(snapshot.detailRef)
            else -> ExternalRequest.Panel(snapshot.panel ?: defaultPanel)
        }
        externalJob?.cancel()
        if (!append) {
            _external.update { it.copy(isLoading = true, isLoadingMore = false, error = null) }
        }
        externalJob = viewModelScope.launch {
            try {
                val result: ExternalPage = if (custom != null) {
                    when (request) {
                        is ExternalRequest.Search -> customSiteRepository.search(custom, request.query, page)
                        is ExternalRequest.Detail -> customSiteRepository.loadDetail(custom, request.ref, page)
                        is ExternalRequest.Panel -> customSiteRepository.loadPanel(custom, request.panel, page)
                    }
                } else {
                    val src = source!!
                    when (request) {
                        is ExternalRequest.Search -> externalRepository.search(src, request.query, page)
                        is ExternalRequest.Detail -> externalRepository.loadDetail(src, request.ref, page)
                        is ExternalRequest.Panel -> externalRepository.loadPanel(src, request.panel, page)
                    }
                }
                TrackRegistry.register(result.tracks)
                _external.update { state ->
                    val same = if (custom != null) state.customSource?.id == custom.id else state.source == source
                    if (!same) return@update state
                    val tracks = if (append) {
                        (state.tracks + result.tracks).distinctBy { it.id }
                    } else {
                        result.tracks.distinctBy { it.id }
                    }
                    val cards = if (append) {
                        (state.cards + result.cards).distinctBy { it.id }
                    } else {
                        result.cards.distinctBy { it.id }
                    }
                    state.copy(
                        tracks = tracks,
                        cards = cards,
                        isLoading = false,
                        isLoadingMore = false,
                        error = null,
                        hasMore = result.hasMore,
                        nextPage = result.nextPage,
                        customUseWeb = false,
                    )
                }
            } catch (e: CustomWebFallbackException) {
                _external.update { state ->
                    if (custom != null && state.customSource?.id == custom.id) {
                        state.copy(
                            customUseWeb = true,
                            customFinalUrl = e.finalUrl,
                            tracks = emptyList(),
                            cards = emptyList(),
                            isLoading = false,
                            isLoadingMore = false,
                            error = null,
                            hasMore = false,
                        )
                    } else state
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("LibertyMP3", "External source ${custom?.name ?: source?.key} failed: ${e.javaClass.name}: ${e.message}", e)
                _external.update { state ->
                    val same = if (custom != null) state.customSource?.id == custom.id else state.source == source
                    if (!same) {
                        state
                    } else {
                        state.copy(
                            isLoading = false,
                            isLoadingMore = false,
                            error = e.message ?: "error",
                        )
                    }
                }
            }
        }
    }

    private fun openCustomSource(source: CustomSource, force: Boolean = false) {
        val current = _external.value
        if (!force && current.customSource?.id == source.id && !current.isLoading &&
            (current.tracks.isNotEmpty() || current.cards.isNotEmpty() || current.customUseWeb)
        ) {
            return
        }
        externalJob?.cancel()
        externalSearchJob?.cancel()
        customJob?.cancel()
        _external.value = ExternalUiState(
            customSource = source,
            panel = ExternalPanel.TOP_CHARTS,
            isLoading = true,
        )
        loadExternalPage(page = 1, append = false)
    }

    private sealed interface ExternalRequest {
        data class Panel(val panel: ExternalPanel) : ExternalRequest
        data class Detail(val ref: String) : ExternalRequest
        data class Search(val query: String) : ExternalRequest
    }

    // ---------------------------------------------------------------------
    // Radio (radio-vibe.com)
    // ---------------------------------------------------------------------

    fun openRadio() {
        val state = _radio.value
        if (!state.hasLoaded && !state.isLoading) {
            loadRadioPage(page = 1, append = false)
        }
    }

    fun selectRadioPanel(panel: RadioPanel) {
        radioSearchJob?.cancel()
        _radio.value = RadioUiState(panel = panel, isLoading = true, hasLoaded = true)
        loadRadioPage(page = 1, append = false)
    }

    fun openRadioCard(card: ExternalCard) {
        radioSearchJob?.cancel()
        _radio.update {
            it.copy(
                detailRef = card.targetRef,
                detailTitle = card.title,
                activeQuery = null,
                query = "",
                tracks = emptyList(),
                cards = emptyList(),
                isLoading = true,
                error = null,
                hasMore = false,
            )
        }
        loadRadioPage(page = 1, append = false)
    }

    fun radioBackToPanel() {
        val state = _radio.value
        radioSearchJob?.cancel()
        _radio.value = RadioUiState(panel = state.panel, isLoading = true, hasLoaded = true)
        loadRadioPage(page = 1, append = false)
    }

    fun onRadioQueryChange(query: String) {
        _radio.update { it.copy(query = query) }
        radioSearchJob?.cancel()
        val trimmed = query.trim()
        if (trimmed.isEmpty()) {
            // Preserve raw whitespace while typing; only an empty field resets an active search.
            if (query.isEmpty() && _radio.value.activeQuery != null) radioBackToPanel()
            return
        }
        if (trimmed.length < 2) return
        radioSearchJob = viewModelScope.launch {
            delay(650)
            startRadioSearch(trimmed)
        }
    }

    fun submitRadioSearch() {
        radioSearchJob?.cancel()
        val query = _radio.value.query.trim()
        if (query.isEmpty()) {
            radioBackToPanel()
            return
        }
        startRadioSearch(query)
    }

    private fun startRadioSearch(query: String) {
        radioJob?.cancel()
        // Keep `query` exactly as typed (including trailing spaces); `activeQuery` is the
        // trimmed term sent to radio-vibe.com.
        _radio.update {
            it.copy(
                activeQuery = query,
                detailRef = null,
                detailTitle = null,
                tracks = emptyList(),
                cards = emptyList(),
                isLoading = true,
                error = null,
                hasMore = false,
                hasLoaded = true,
            )
        }
        loadRadioPage(page = 1, append = false)
    }

    fun refreshRadio() {
        _radio.update { it.copy(isLoading = true, error = null) }
        loadRadioPage(page = 1, append = false)
    }

    fun loadMoreRadio() {
        val state = _radio.value
        if (state.isLoading || state.isLoadingMore || !state.hasMore) return
        _radio.update { it.copy(isLoadingMore = true) }
        loadRadioPage(page = state.nextPage, append = true)
    }

    /** Returns true when the Radio tab had an inner screen (detail/search) and consumed Back. */
    fun radioBackIfNeeded(): Boolean {
        val state = _radio.value
        return if (state.detailRef != null || state.activeQuery != null || state.query.isNotBlank()) {
            radioBackToPanel()
            true
        } else {
            false
        }
    }

    private fun loadRadioPage(page: Int, append: Boolean) {
        val snapshot = _radio.value
        radioJob?.cancel()
        if (!append) {
            _radio.update { it.copy(isLoading = true, isLoadingMore = false, error = null) }
        }
        radioJob = viewModelScope.launch {
            try {
                val result = when {
                    snapshot.activeQuery != null -> radioRepository.search(snapshot.activeQuery, page)
                    snapshot.detailRef != null -> radioRepository.loadDetail(snapshot.detailRef, page)
                    else -> radioRepository.loadPanel(snapshot.panel, page)
                }
                TrackRegistry.register(result.tracks)
                _radio.update { state ->
                    val tracks = if (append) {
                        (state.tracks + result.tracks).distinctBy { it.id }
                    } else {
                        result.tracks.distinctBy { it.id }
                    }
                    val cards = if (append) {
                        (state.cards + result.cards).distinctBy { it.id }
                    } else {
                        result.cards.distinctBy { it.id }
                    }
                    state.copy(
                        tracks = tracks,
                        cards = cards,
                        isLoading = false,
                        isLoadingMore = false,
                        error = null,
                        hasMore = result.hasMore,
                        nextPage = result.nextPage,
                        hasLoaded = true,
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("LibertyMP3", "Radio load failed: ${e.javaClass.name}: ${e.message}", e)
                _radio.update {
                    it.copy(
                        isLoading = false,
                        isLoadingMore = false,
                        error = e.message ?: "error",
                        hasLoaded = true,
                    )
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
    // App updates (GitHub releases)
    // ---------------------------------------------------------------------

    fun checkForUpdates(manual: Boolean = true) {
        val current = _update.value
        if (updateJob?.isActive == true) {
            if (current.phase == UpdatePhase.CHECKING) {
                if (manual) _update.update { it.copy(dialogVisible = true, manual = true) }
            } else if (manual) {
                _update.update { it.copy(dialogVisible = true) }
            }
            return
        }
        if (!manual &&
            current.phase != UpdatePhase.IDLE &&
            current.phase != UpdatePhase.AVAILABLE &&
            current.phase != UpdatePhase.ERROR
        ) {
            return
        }
        if (manual && (current.phase == UpdatePhase.DOWNLOADING ||
                current.phase == UpdatePhase.READY ||
                current.phase == UpdatePhase.NEEDS_PERMISSION)
        ) {
            _update.update { it.copy(dialogVisible = true) }
            return
        }

        updateJob?.cancel()
        _update.update {
            if (manual) {
                it.copy(
                    dialogVisible = true,
                    phase = UpdatePhase.CHECKING,
                    error = null,
                    fromDownload = false,
                    manual = true,
                )
            } else {
                it.copy(
                    phase = UpdatePhase.CHECKING,
                    error = null,
                    fromDownload = false,
                    manual = false,
                )
            }
        }
        updateJob = viewModelScope.launch {
            val result = try {
                withContext(Dispatchers.IO) { updateRepository.checkLatest() }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                UpdateCheckResult.Failure(UpdateError.UNKNOWN)
            }
            val treatAsManual = manual || _update.value.manual
            when (result) {
                is UpdateCheckResult.Available -> {
                    val dismissed = settingsStore.dismissedUpdateVersion.value
                    val showDialog = treatAsManual || dismissed != result.info.versionName
                    _update.update {
                        it.copy(
                            dialogVisible = showDialog,
                            phase = UpdatePhase.AVAILABLE,
                            available = result.info,
                            error = null,
                            progressPercent = null,
                            downloadedBytes = 0L,
                            totalBytes = result.info.apkSize,
                            apkPath = null,
                            manual = treatAsManual,
                            fromDownload = false,
                        )
                    }
                }

                is UpdateCheckResult.UpToDate -> {
                    _update.update {
                        if (treatAsManual) {
                            it.copy(
                                dialogVisible = true,
                                phase = UpdatePhase.UP_TO_DATE,
                                available = null,
                                error = null,
                                progressPercent = null,
                                apkPath = null,
                                manual = true,
                                fromDownload = false,
                            )
                        } else {
                            it.copy(
                                phase = UpdatePhase.IDLE,
                                available = null,
                                error = null,
                                progressPercent = null,
                                apkPath = null,
                                manual = false,
                                fromDownload = false,
                            )
                        }
                    }
                }

                is UpdateCheckResult.Failure -> {
                    _update.update {
                        if (treatAsManual) {
                            it.copy(
                                dialogVisible = true,
                                phase = UpdatePhase.ERROR,
                                error = result.error,
                                progressPercent = null,
                                manual = true,
                                fromDownload = false,
                            )
                        } else {
                            it.copy(
                                phase = if (it.available != null) UpdatePhase.AVAILABLE else UpdatePhase.IDLE,
                                error = null,
                                manual = false,
                                fromDownload = false,
                            )
                        }
                    }
                }
            }
        }
    }

    fun downloadUpdate() {
        val info = _update.value.available ?: return
        if (info.apkUrl == null) {
            _update.update {
                it.copy(
                    dialogVisible = true,
                    phase = UpdatePhase.ERROR,
                    error = UpdateError.NO_APK,
                    fromDownload = true,
                    manual = true,
                )
            }
            return
        }
        if (updateJob?.isActive == true) return
        updateJob?.cancel()
        _update.update {
            it.copy(
                dialogVisible = true,
                phase = UpdatePhase.DOWNLOADING,
                error = null,
                progressPercent = 0,
                downloadedBytes = 0L,
                totalBytes = info.apkSize,
                apkPath = null,
                manual = true,
                fromDownload = false,
            )
        }
        updateJob = viewModelScope.launch {
            val result = try {
                withContext(Dispatchers.IO) {
                    updateRepository.downloadApk(info) { downloaded, total ->
                        val percent = if (total > 0) {
                            ((downloaded * 100) / total).toInt().coerceIn(0, 100)
                        } else {
                            null
                        }
                        _update.update { state ->
                            if (state.phase == UpdatePhase.DOWNLOADING) {
                                state.copy(
                                    progressPercent = percent,
                                    downloadedBytes = downloaded,
                                    totalBytes = if (total > 0) total else state.totalBytes,
                                )
                            } else {
                                state
                            }
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                UpdateDownloadResult.Failure(UpdateError.UNKNOWN)
            }
            when (result) {
                is UpdateDownloadResult.Success -> {
                    val file = result.file
                    _update.update {
                        if (it.phase == UpdatePhase.DOWNLOADING) {
                            it.copy(
                                dialogVisible = true,
                                phase = UpdatePhase.READY,
                                progressPercent = 100,
                                downloadedBytes = file.length(),
                                totalBytes = maxOf(it.totalBytes, file.length()),
                                apkPath = file.absolutePath,
                                error = null,
                                fromDownload = false,
                            )
                        } else {
                            it
                        }
                    }
                }

                is UpdateDownloadResult.Failure -> {
                    _update.update {
                        if (it.phase == UpdatePhase.DOWNLOADING) {
                            it.copy(
                                dialogVisible = true,
                                phase = UpdatePhase.ERROR,
                                error = result.error,
                                progressPercent = null,
                                fromDownload = true,
                            )
                        } else {
                            it
                        }
                    }
                }
            }
        }
    }

    fun cancelUpdateDownload() {
        updateJob?.cancel()
        updateJob = null
        _update.update { state ->
            if (state.phase != UpdatePhase.DOWNLOADING) {
                state
            } else {
                state.copy(
                    dialogVisible = true,
                    phase = UpdatePhase.AVAILABLE,
                    progressPercent = null,
                    downloadedBytes = 0L,
                    totalBytes = state.available?.apkSize ?: 0L,
                    apkPath = null,
                    error = null,
                    fromDownload = false,
                )
            }
        }
    }

    fun retryUpdate() {
        val state = _update.value
        when {
            state.error == UpdateError.INSTALL -> _update.update {
                it.copy(phase = UpdatePhase.READY, error = null, fromDownload = false)
            }

            state.fromDownload && state.available?.apkUrl != null -> downloadUpdate()

            else -> checkForUpdates(manual = true)
        }
    }

    fun dismissUpdateDialog() {
        val state = _update.value
        if (state.phase == UpdatePhase.CHECKING || state.phase == UpdatePhase.DOWNLOADING) {
            updateJob?.cancel()
            updateJob = null
        }
        val keepAvailable = state.available != null
        if (keepAvailable) {
            state.available?.versionName?.let { settingsStore.setDismissedUpdateVersion(it) }
        }
        _update.update {
            it.copy(
                dialogVisible = false,
                phase = if (keepAvailable) UpdatePhase.AVAILABLE else UpdatePhase.IDLE,
                progressPercent = null,
                downloadedBytes = 0L,
                totalBytes = if (keepAvailable) it.available?.apkSize ?: 0L else 0L,
                apkPath = null,
                error = null,
                manual = false,
                fromDownload = false,
            )
        }
    }

    fun onInstallPermissionRequired() {
        _update.update {
            if (it.phase == UpdatePhase.READY) {
                it.copy(phase = UpdatePhase.NEEDS_PERMISSION, error = null)
            } else {
                it
            }
        }
    }

    fun onInstallPermissionGranted() {
        _update.update {
            if (it.phase == UpdatePhase.NEEDS_PERMISSION) {
                it.copy(phase = UpdatePhase.READY, error = null)
            } else {
                it
            }
        }
    }

    fun onInstallerLaunchFailed() {
        _update.update {
            it.copy(
                dialogVisible = true,
                phase = UpdatePhase.ERROR,
                error = UpdateError.INSTALL,
                progressPercent = null,
                manual = true,
                fromDownload = true,
            )
        }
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

    fun pauseForStreaming() {
        val c = controller ?: return
        if (c.isPlaying) {
            c.pause()
            syncFromController()
        }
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

    private companion object {
        const val WAVE_TRACKS_LIMIT = 30
        const val WAVE_EXTERNAL_RATIO = 0.35
        const val WAVE_SOURCE_PAGE_SIZE = 15
        const val WAVE_ZAYCEV_PAGE_SIZE = 10
        const val WAVE_CUSTOM_PAGE_SIZE = 10
        const val WAVE_SOURCE_TIMEOUT_MS = 12_000L
        const val WAVE_CUSTOM_TIMEOUT_MS = 7_000L
    }
}
