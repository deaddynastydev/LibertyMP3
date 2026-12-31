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
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.libertymp3.player.R
import com.libertymp3.player.ui.components.MiniPlayer
import com.libertymp3.player.ui.components.ThemedBackground
import com.libertymp3.player.ui.screens.ExternalDisclaimerScreen
import com.libertymp3.player.ui.screens.ExternalSourceScreen
import com.libertymp3.player.ui.screens.ForYouScreen
import com.libertymp3.player.ui.screens.HomeScreen
import com.libertymp3.player.ui.screens.LibraryScreen
import com.libertymp3.player.ui.screens.NowPlayingScreen
import com.libertymp3.player.ui.screens.SearchScreen
import com.libertymp3.player.ui.screens.SettingsScreen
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

    val favoriteIds = remember(favorites) { favorites.map { it.id }.toSet() }
    val downloadedIds = remember(downloads) { downloads.map { it.track.id }.toSet() }

    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var showNowPlaying by rememberSaveable { mutableStateOf(false) }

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
        if (selectedTab == 1) {
            viewModel.openForYou()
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

    BackHandler(enabled = !showNowPlaying && externalState.source != null) {
        viewModel.closeExternalSource()
    }
    BackHandler(enabled = showNowPlaying) { showNowPlaying = false }
    BackHandler(enabled = !showNowPlaying && externalState.source == null && selectedTab != 0) {
        selectedTab = 0
    }
    BackHandler(enabled = warningState.visible) { viewModel.dismissExternalDisclaimer() }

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
                            onOpenExternalSource = viewModel::requestExternalSource,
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

                        else -> SettingsScreen(
                            currentTheme = themeMode,
                            currentLanguage = language,
                            onThemeSelected = viewModel::setTheme,
                            onLanguageSelected = viewModel::setLanguage,
                            onShowDisclaimer = viewModel::showExternalDisclaimer,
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
                visible = externalState.source != null,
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
                            ExternalSourceScreen(
                                state = externalState,
                                favoriteIds = favoriteIds,
                                downloadedIds = downloadedIds,
                                downloadStates = downloadStates,
                                player = player,
                                onBack = viewModel::closeExternalSource,
                                onQueryChange = viewModel::onExternalQueryChange,
                                onSubmitSearch = viewModel::submitExternalSearch,
                                onRefresh = viewModel::refreshExternal,
                                onPlay = viewModel::playTracks,
                                onToggleFavorite = viewModel::toggleFavorite,
                                onDownloadClick = viewModel::toggleDownload,
                                onShowDisclaimer = viewModel::showExternalDisclaimer,
                            )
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
                        sourceName = warningState.pendingSource?.displayName,
                        onAccept = viewModel::acceptExternalDisclaimer,
                        onDismiss = viewModel::dismissExternalDisclaimer,
                    )
                }
            }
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
        NavItem(R.string.nav_settings, Icons.Rounded.Settings),
    )
    NavigationBar(
        modifier = modifier
            .background(colors.surfaceContainer.copy(alpha = if (style.isDark) 0.92f else 0.95f))
            .navigationBarsPadding(),
        containerColor = Color.Transparent,
        contentColor = colors.onSurface,
        tonalElevation = 0.dp,
        windowInsets = WindowInsets(0, 0, 0, 0),
    ) {
        items.forEachIndexed { index, item ->
            NavigationBarItem(
                selected = selectedTab == index,
                onClick = { onSelect(index) },
                icon = {
                    Icon(
                        imageVector = item.icon,
                        contentDescription = null,
                        modifier = Modifier.size(23.dp),
                    )
                },
                label = {
                    Text(
                        text = stringResource(item.labelRes),
                        maxLines = 1,
                    )
                },
                alwaysShowLabel = true,
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = colors.onPrimaryContainer,
                    selectedTextColor = colors.onSurface,
                    indicatorColor = colors.primaryContainer.copy(alpha = 0.9f),
                    unselectedIconColor = colors.onSurfaceVariant,
                    unselectedTextColor = colors.onSurfaceVariant,
                ),
            )
        }
    }
}
