package com.libertymp3.player.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.libertymp3.player.BuildConfig
import com.libertymp3.player.R
import com.libertymp3.player.ui.components.MiniPlayer
import com.libertymp3.player.ui.components.ThemedBackground
import com.libertymp3.player.ui.components.UpdateDialogHost
import com.libertymp3.player.ui.screens.CustomSourceScreen
import com.libertymp3.player.ui.screens.ExternalDisclaimerScreen
import com.libertymp3.player.ui.screens.ExternalSourceScreen
import com.libertymp3.player.ui.screens.ForYouScreen
import com.libertymp3.player.ui.screens.HomeScreen
import com.libertymp3.player.ui.screens.LibraryScreen
import com.libertymp3.player.ui.screens.NowPlayingScreen
import com.libertymp3.player.ui.screens.RadioScreen
import com.libertymp3.player.ui.screens.SearchScreen
import com.libertymp3.player.ui.screens.SettingsScreen
import com.libertymp3.player.ui.screens.StreamingFlow
import com.libertymp3.player.ui.theme.HarmoniaTheme
import com.libertymp3.player.ui.theme.LocalHarmoniaStyle

@Composable
fun HarmoniaRoot(
    deepLink: String? = null,
    onDeepLinkConsumed: () -> Unit = {},
    viewModel: MainViewModel = viewModel(),
) {
    val themeMode by viewModel.theme.collectAsStateWithLifecycle()
    val language by viewModel.language.collectAsStateWithLifecycle()
    val home by viewModel.home.collectAsStateWithLifecycle()
    val search by viewModel.search.collectAsStateWithLifecycle()
    val player by viewModel.player.collectAsStateWithLifecycle()
    val favorites by viewModel.favorites.collectAsStateWithLifecycle()
    val downloads by viewModel.downloads.collectAsStateWithLifecycle()
    val downloadStates by viewModel.downloadStates.collectAsStateWithLifecycle()
    val forYou by viewModel.forYou.collectAsStateWithLifecycle()
    val sharedTrack by viewModel.sharedTrack.collectAsStateWithLifecycle()
    val externalState by viewModel.external.collectAsStateWithLifecycle()
    val warningState by viewModel.warning.collectAsStateWithLifecycle()
    val customSources by viewModel.customSources.collectAsStateWithLifecycle()
    val radioState by viewModel.radio.collectAsStateWithLifecycle()
    val updateState by viewModel.update.collectAsStateWithLifecycle()

    val externalVisible = externalState.source != null || externalState.customSource != null
    val favoriteIds = remember(favorites) { favorites.map { it.id }.toSet() }
    val downloadedIds = remember(downloads) { downloads.map { it.track.id }.toSet() }

    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var showNowPlaying by rememberSaveable { mutableStateOf(false) }
    var streamingFlowVisible by rememberSaveable { mutableStateOf(false) }

    val context = LocalContext.current
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    LaunchedEffect(selectedTab) {
        when (selectedTab) {
            1 -> viewModel.openForYou()
            4 -> viewModel.openRadio()
        }
    }

    LaunchedEffect(deepLink) {
        if (!deepLink.isNullOrBlank()) {
            viewModel.openSharedLink(deepLink)
            onDeepLinkConsumed()
        }
    }

    LaunchedEffect(sharedTrack) {
        if (sharedTrack != null) {
            showNowPlaying = true
            viewModel.consumeSharedTrack()
        }
    }

    LaunchedEffect(player.currentTrack) {
        if (player.currentTrack == null) showNowPlaying = false
    }

    // Back handlers: later-registered handlers take precedence.
    BackHandler(
        enabled = !showNowPlaying && !externalVisible && !streamingFlowVisible &&
            selectedTab != 0 && warningState.visible.not()
    ) {
        val consumedByRadio = selectedTab == 4 && viewModel.radioBackIfNeeded()
        if (!consumedByRadio) selectedTab = 0
    }
    BackHandler(
        enabled = !showNowPlaying && externalVisible && !streamingFlowVisible &&
            !warningState.visible
    ) {
        viewModel.closeExternalSource()
    }
    BackHandler(
        enabled = showNowPlaying && !streamingFlowVisible && !warningState.visible
    ) { showNowPlaying = false }
    BackHandler(enabled = warningState.visible && !streamingFlowVisible) {
        viewModel.dismissExternalDisclaimer()
    }

    HarmoniaTheme(mode = themeMode) {
        ThemedBackground {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .imePadding()
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .windowInsetsPadding(
                            WindowInsets.safeDrawing.only(
                                WindowInsetsSides.Top + WindowInsetsSides.Horizontal
                            )
                        )
                ) {
                    when (selectedTab) {
                        0 -> HomeScreen(
                            home = home,
                            favoriteIds = favoriteIds,
                            downloadedIds = downloadedIds,
                            downloadStates = downloadStates,
                            player = player,
                            onSelectCategory = viewModel::selectCategory,
                            onPlay = viewModel::playTracks,
                            onToggleFavorite = viewModel::toggleFavorite,
                            onDownloadClick = viewModel::toggleDownload,
                            customSources = customSources,
                            onOpenExternalSource = viewModel::requestExternalSource,
                            onOpenCustomSource = viewModel::requestCustomSource,
                            onAddCustomSource = viewModel::addCustomSource,
                            onDeleteCustomSource = viewModel::removeCustomSource,
                            onOpenRadio = { selectedTab = 4 },
                            onOpenStreaming = { streamingFlowVisible = true },
                            onRetry = viewModel::retryHome,
                            onLoadMore = viewModel::loadMoreHome,
                        )

                        1 -> ForYouScreen(
                            state = forYou,
                            favoriteIds = favoriteIds,
                            downloadedIds = downloadedIds,
                            downloadStates = downloadStates,
                            player = player,
                            onPlay = viewModel::playTracks,
                            onToggleFavorite = viewModel::toggleFavorite,
                            onDownloadClick = viewModel::toggleDownload,
                            onRefresh = viewModel::refreshForYou,
                        )

                        2 -> SearchScreen(
                            search = search,
                            favoriteIds = favoriteIds,
                            downloadedIds = downloadedIds,
                            downloadStates = downloadStates,
                            player = player,
                            onQueryChange = viewModel::onQueryChange,
                            onSubmit = viewModel::submitSearch,
                            onSuggestion = viewModel::searchSuggestion,
                            onPlay = viewModel::playTracks,
                            onToggleFavorite = viewModel::toggleFavorite,
                            onDownloadClick = viewModel::toggleDownload,
                        )

                        3 -> LibraryScreen(
                            favorites = favorites,
                            downloads = downloads,
                            downloadStates = downloadStates,
                            player = player,
                            onPlay = viewModel::playTracks,
                            onToggleFavorite = viewModel::toggleFavorite,
                            onDownloadClick = viewModel::toggleDownload,
                            onDeleteDownload = viewModel::deleteDownload,
                        )

                        4 -> RadioScreen(
                            state = radioState,
                            favoriteIds = favoriteIds,
                            player = player,
                            onSelectPanel = viewModel::selectRadioPanel,
                            onOpenCard = viewModel::openRadioCard,
                            onBackToPanel = viewModel::radioBackToPanel,
                            onQueryChange = viewModel::onRadioQueryChange,
                            onSubmitSearch = viewModel::submitRadioSearch,
                            onRefresh = viewModel::refreshRadio,
                            onLoadMore = viewModel::loadMoreRadio,
                            onPlay = viewModel::playTracks,
                            onToggleFavorite = viewModel::toggleFavorite,
                        )

                        else -> SettingsScreen(
                            currentTheme = themeMode,
                            currentLanguage = language,
                            onThemeSelected = viewModel::setTheme,
                            onLanguageSelected = viewModel::setLanguage,
                            onShowDisclaimer = viewModel::showExternalDisclaimer,
                            updateState = updateState,
                            onCheckUpdates = { viewModel.checkForUpdates(manual = true) },
                        )
                    }
                }

                if (player.currentTrack != null) {
                    MiniPlayer(
                        state = player,
                        onTogglePlay = viewModel::togglePlayPause,
                        onNext = viewModel::next,
                        onExpand = { showNowPlaying = true },
                        modifier = Modifier.windowInsetsPadding(
                            WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)
                        ),
                    )
                }

                HarmoniaNavigationBar(
                    selectedTab = selectedTab,
                    onSelect = { selectedTab = it },
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            AnimatedVisibility(
                visible = externalVisible,
                enter = slideInVertically(initialOffsetY = { fullHeight -> fullHeight }) + fadeIn(),
                exit = slideOutVertically(targetOffsetY = { fullHeight -> fullHeight }) + fadeOut(),
                modifier = Modifier.fillMaxSize(),
            ) {
                ThemedBackground {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .windowInsetsPadding(WindowInsets.safeDrawing)
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                        ) {
                            if (externalState.customSource != null && externalState.customUseWeb) {
                                // The site did not expose any audio: show it in the embedded WebView.
                                CustomSourceScreen(
                                    state = externalState,
                                    favoriteIds = favoriteIds,
                                    downloadedIds = downloadedIds,
                                    downloadStates = downloadStates,
                                    player = player,
                                    onBack = viewModel::closeExternalSource,
                                    onRefresh = viewModel::refreshExternal,
                                    onDelete = {
                                        externalState.customSource?.let { viewModel.removeCustomSource(it.id) }
                                    },
                                    onPlay = viewModel::playTracks,
                                    onToggleFavorite = viewModel::toggleFavorite,
                                    onDownloadClick = viewModel::toggleDownload,
                                    onShowDisclaimer = viewModel::showExternalDisclaimer,
                                )
                            } else {
                                // Built-in sources and adaptive custom sites share the same panel screen.
                                ExternalSourceScreen(
                                    state = externalState,
                                    favoriteIds = favoriteIds,
                                    downloadedIds = downloadedIds,
                                    downloadStates = downloadStates,
                                    player = player,
                                    onBack = viewModel::closeExternalSource,
                                    onSelectPanel = viewModel::selectExternalPanel,
                                    onOpenCard = viewModel::openExternalCard,
                                    onBackToPanel = viewModel::externalBackToPanel,
                                    onQueryChange = viewModel::onExternalQueryChange,
                                    onSubmitSearch = viewModel::submitExternalSearch,
                                    onRefresh = viewModel::refreshExternal,
                                    onLoadMore = viewModel::loadMoreExternal,
                                    onPlay = viewModel::playTracks,
                                    onToggleFavorite = viewModel::toggleFavorite,
                                    onDownloadClick = viewModel::toggleDownload,
                                    onShowDisclaimer = viewModel::showExternalDisclaimer,
                                    onDeleteCustom = if (externalState.customSource != null) {
                                        {
                                            externalState.customSource?.let { viewModel.removeCustomSource(it.id) }
                                        }
                                    } else null,
                                )
                            }
                        }
                        if (player.currentTrack != null) {
                            MiniPlayer(
                                state = player,
                                onTogglePlay = viewModel::togglePlayPause,
                                onNext = viewModel::next,
                                onExpand = { showNowPlaying = true },
                            )
                        }
                    }
                }
            }

            AnimatedVisibility(
                visible = showNowPlaying && player.currentTrack != null,
                enter = slideInVertically(initialOffsetY = { fullHeight -> fullHeight }) + fadeIn(),
                exit = slideOutVertically(targetOffsetY = { fullHeight -> fullHeight }) + fadeOut(),
                modifier = Modifier.fillMaxSize(),
            ) {
                ThemedBackground {
                    val current = player.currentTrack
                    NowPlayingScreen(
                        state = player,
                        isFavorite = current?.id?.let { favoriteIds.contains(it) } ?: false,
                        downloadState = current?.id?.let { downloadStates[it] },
                        isDownloaded = current?.id?.let { downloadedIds.contains(it) } ?: false,
                        onClose = { showNowPlaying = false },
                        onToggleFavorite = { current?.let(viewModel::toggleFavorite) },
                        onDownloadClick = { current?.let(viewModel::toggleDownload) },
                        onTogglePlay = viewModel::togglePlayPause,
                        onNext = viewModel::next,
                        onPrevious = viewModel::previous,
                        onSeek = viewModel::seekTo,
                        onToggleShuffle = viewModel::toggleShuffle,
                        onCycleRepeat = viewModel::cycleRepeatMode,
                        onQueueItemClick = viewModel::playAtQueueIndex,
                    )
                }
            }

            AnimatedVisibility(
                visible = warningState.visible,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.fillMaxSize(),
            ) {
                ThemedBackground {
                    ExternalDisclaimerScreen(
                        sourceName = warningState.pendingSource?.displayName
                            ?: warningState.pendingCustom?.name,
                        isCustomSource = warningState.pendingCustom != null,
                        onAccept = viewModel::acceptExternalDisclaimer,
                        onDismiss = viewModel::dismissExternalDisclaimer,
                    )
                }
            }

            AnimatedVisibility(
                visible = streamingFlowVisible,
                enter = slideInVertically(initialOffsetY = { fullHeight -> fullHeight }) + fadeIn(),
                exit = slideOutVertically(targetOffsetY = { fullHeight -> fullHeight }) + fadeOut(),
                modifier = Modifier.fillMaxSize(),
            ) {
                ThemedBackground {
                    StreamingFlow(
                        onExit = { streamingFlowVisible = false },
                        onBeforeOpenService = viewModel::pauseForStreaming,
                    )
                }
            }

            UpdateDialogHost(
                state = updateState,
                currentVersion = BuildConfig.VERSION_NAME,
                onDismiss = viewModel::dismissUpdateDialog,
                onDownload = viewModel::downloadUpdate,
                onCancelDownload = viewModel::cancelUpdateDownload,
                onRetry = viewModel::retryUpdate,
                onPermissionRequired = viewModel::onInstallPermissionRequired,
                onPermissionGranted = viewModel::onInstallPermissionGranted,
                onInstallerLaunchFailed = viewModel::onInstallerLaunchFailed,
            )
        }
    }
}

private data class NavItem(
    val labelRes: Int,
    val icon: ImageVector,
)

@Composable
private fun HarmoniaNavigationBar(
    selectedTab: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val style = LocalHarmoniaStyle.current
    val items = listOf(
        NavItem(R.string.nav_home, Icons.Rounded.Home),
        NavItem(R.string.nav_for_you, Icons.Rounded.AutoAwesome),
        NavItem(R.string.nav_search, Icons.Rounded.Search),
        NavItem(R.string.nav_library, Icons.Rounded.LibraryMusic),
        NavItem(R.string.nav_radio, Icons.Rounded.Radio),
        NavItem(R.string.nav_settings, Icons.Rounded.Settings),
    )
    // Compact custom bar so all 6 tabs (including long localized labels) fit on phones.
    Row(
        modifier = modifier
            .background(colors.surfaceContainer.copy(alpha = if (style.isDark) 0.92f else 0.95f))
            .navigationBarsPadding()
            .padding(horizontal = 4.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        items.forEachIndexed { index, item ->
            val selected = selectedTab == index
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(16.dp))
                    .clickable(onClick = { onSelect(index) })
                    .padding(vertical = 3.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(
                            if (selected) colors.primaryContainer.copy(alpha = 0.9f) else Color.Transparent
                        )
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = item.icon,
                        contentDescription = null,
                        tint = if (selected) colors.onPrimaryContainer else colors.onSurfaceVariant,
                        modifier = Modifier.size(22.dp),
                    )
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    text = stringResource(item.labelRes),
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, letterSpacing = 0.sp),
                    color = if (selected) colors.onSurface else colors.onSurfaceVariant,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 1.dp),
                )
            }
        }
    }
}
