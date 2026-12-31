package com.libertymp3.player.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.libertymp3.player.R
import com.libertymp3.player.data.DownloadState
import com.libertymp3.player.data.ExternalSource
import com.libertymp3.player.data.FeedCatalog
import com.libertymp3.player.data.FeedCategory
import com.libertymp3.player.data.Track
import com.libertymp3.player.ui.HomeUiState
import com.libertymp3.player.ui.PlayerUiState
import com.libertymp3.player.ui.components.EmptyState
import com.libertymp3.player.ui.components.ErrorState
import com.libertymp3.player.ui.components.HarmoniaChip
import com.libertymp3.player.ui.components.LoadingState
import com.libertymp3.player.ui.components.TrackCard
import com.libertymp3.player.ui.theme.LocalHarmoniaStyle

@Composable
fun HomeScreen(
    home: HomeUiState,
    favoriteIds: Set<String>,
    downloadedIds: Set<String>,
    downloadStates: Map<String, DownloadState>,
    player: PlayerUiState,
    onSelectCategory: (FeedCategory) -> Unit,
    onPlay: (List<Track>, Int) -> Unit,
    onToggleFavorite: (Track) -> Unit,
    onDownloadClick: (Track) -> Unit,
    onOpenExternalSource: (ExternalSource) -> Unit,
    onRetry: () -> Unit,
    onLoadMore: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val category = FeedCatalog.categories.firstOrNull { it.id == home.categoryId }
        ?: FeedCatalog.defaultCategory
    val gridState = rememberLazyGridState()
    LaunchedEffect(home.categoryId) {
        gridState.scrollToItem(0)
    }

    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 340.dp),
        state = gridState,
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            HomeBrandHeader()
        }
        item(span = { GridItemSpan(maxLineSpan) }) {
            HeroCard(
                hasTracks = home.tracks.isNotEmpty() && !home.isLoading,
                onPlay = {
                    if (home.tracks.isNotEmpty()) onPlay(home.tracks, 0)
                },
            )
        }
        item(span = { GridItemSpan(maxLineSpan) }) {
            ExternalSourcesCard(onOpen = onOpenExternalSource)
        }
        item(span = { GridItemSpan(maxLineSpan) }) {
            CategoryRow(
                selectedId = home.categoryId,
                onSelect = onSelectCategory,
            )
        }
        item(span = { GridItemSpan(maxLineSpan) }) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp, bottom = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(category.labelRes),
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.weight(1f),
                )
                if (home.tracks.isNotEmpty()) {
                    Text(
                        text = pluralStringResource(R.plurals.tracks_count, home.tracks.size, home.tracks.size),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        when {
            home.isLoading -> {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    LoadingState(text = stringResource(R.string.loading_music))
                }
            }

            home.error != null -> {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    ErrorState(
                        title = stringResource(R.string.error_title),
                        subtitle = stringResource(R.string.error_subtitle),
                        retryLabel = stringResource(R.string.retry),
                        onRetry = onRetry,
                    )
                }
            }

            home.tracks.isEmpty() -> {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    EmptyState(
                        icon = Icons.Rounded.LibraryMusic,
                        title = stringResource(R.string.feed_empty_title),
                        subtitle = stringResource(R.string.feed_empty_subtitle),
                    )
                }
            }

            else -> {
                itemsIndexed(
                    items = home.tracks,
                    key = { _, track -> track.id },
                    span = { _, _ -> GridItemSpan(1) },
                ) { index, track ->
                    TrackCard(
                        track = track,
                        isCurrent = player.currentTrack?.id == track.id,
                        isPlaying = player.isPlaying,
                        isFavorite = favoriteIds.contains(track.id),
                        downloadState = downloadStates[track.id],
                        isDownloaded = downloadedIds.contains(track.id),
                        onClick = { onPlay(home.tracks, index) },
                        onToggleFavorite = { onToggleFavorite(track) },
                        onDownloadClick = { onDownloadClick(track) },
                    )
                }
            }
        }

        if (home.tracks.isNotEmpty() && !home.endReached && !home.isLoading) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    if (home.isLoadingMore) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(26.dp),
                            strokeWidth = 2.5.dp,
                        )
                    } else {
                        TextButton(onClick = onLoadMore) {
                            Text(stringResource(R.string.load_more))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeBrandHeader() {
    val style = LocalHarmoniaStyle.current
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(46.dp)
                .background(
                    brush = Brush.linearGradient(listOf(colors.primary, colors.secondary)),
                    shape = RoundedCornerShape(16.dp),
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.GraphicEq,
                contentDescription = null,
                tint = colors.onPrimary,
                modifier = Modifier.size(26.dp),
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.ExtraBold,
                color = colors.onBackground,
            )
            Text(
                text = stringResource(R.string.tagline),
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
            )
        }
        Surface(
            shape = RoundedCornerShape(50),
            color = colors.surfaceContainer.copy(alpha = style.cardAlpha),
            border = BorderStroke(1.dp, style.cardBorder ?: colors.outlineVariant),
            tonalElevation = 0.dp,
        ) {
            Text(
                text = stringResource(R.string.free_badge),
                style = MaterialTheme.typography.labelSmall,
                color = colors.primary,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            )
        }
    }
}

@Composable
private fun HeroCard(
    hasTracks: Boolean,
    onPlay: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val style = LocalHarmoniaStyle.current
    val dark = style.isDark
    val shape = RoundedCornerShape(30.dp)
    val heroStart = if (dark) colors.primaryContainer else colors.primary
    val heroEnd = if (dark) lerp(colors.primaryContainer, colors.secondaryContainer, 0.65f) else colors.secondary
    val onHero = if (dark) colors.onPrimaryContainer else Color.White
    val decoration = onHero
    val buttonContainer = if (dark) colors.primary else Color.White
    val buttonContent = if (dark) colors.onPrimary else colors.primary

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                brush = Brush.linearGradient(listOf(heroStart, heroEnd)),
                shape = shape,
            )
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(176.dp)
        ) {
            val w = size.width
            val h = size.height
            val base = Offset(w * 0.9f, h * 0.45f)
            drawCircle(decoration.copy(alpha = 0.10f), radius = w * 0.24f, center = base)
            drawCircle(decoration.copy(alpha = 0.12f), radius = w * 0.17f, center = base)
            drawCircle(decoration.copy(alpha = 0.16f), radius = w * 0.06f, center = base)
            drawCircle(decoration.copy(alpha = 0.07f), radius = w * 0.36f, center = Offset(w * 0.98f, h * 0.9f))
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
        ) {
            Text(
                text = stringResource(R.string.home_hero_title),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.ExtraBold,
                color = onHero,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth(0.72f),
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.home_hero_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = onHero.copy(alpha = 0.88f),
                maxLines = 4,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth(0.74f),
            )
            Spacer(Modifier.height(14.dp))
            Button(
                onClick = onPlay,
                enabled = hasTracks,
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(
                    containerColor = buttonContainer,
                    contentColor = buttonContent,
                    disabledContainerColor = buttonContainer.copy(alpha = 0.5f),
                    disabledContentColor = buttonContent.copy(alpha = 0.6f),
                ),
                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.home_play_featured),
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}

@Composable
private fun ExternalSourcesCard(onOpen: (ExternalSource) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val style = LocalHarmoniaStyle.current
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = colors.surfaceContainer.copy(alpha = style.cardAlpha),
        contentColor = colors.onSurface,
        border = BorderStroke(1.dp, style.cardBorder ?: colors.outlineVariant),
        tonalElevation = 0.dp,
    ) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = CircleShape,
                    color = colors.tertiaryContainer,
                    modifier = Modifier.size(36.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Public,
                            contentDescription = null,
                            tint = colors.onTertiaryContainer,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.external_sources_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = stringResource(R.string.external_sources_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ExternalSource.entries.forEach { source ->
                    Surface(
                        onClick = { onOpen(source) },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp),
                        color = colors.primaryContainer.copy(alpha = 0.55f),
                        contentColor = colors.onPrimaryContainer,
                        tonalElevation = 0.dp,
                    ) {
                        Text(
                            text = stringResource(source.labelRes),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 10.dp, horizontal = 4.dp),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CategoryRow(
    selectedId: String,
    onSelect: (FeedCategory) -> Unit,
) {
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(vertical = 4.dp),
    ) {
        items(items = FeedCatalog.categories, key = { it.id }) { category ->
            HarmoniaChip(
                label = stringResource(category.labelRes),
                selected = category.id == selectedId,
                onClick = { onSelect(category) },
            )
        }
    }
}
