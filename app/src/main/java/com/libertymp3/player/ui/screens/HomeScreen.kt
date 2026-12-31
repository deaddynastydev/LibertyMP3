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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import com.libertymp3.player.data.CustomSource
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
    customSources: List<CustomSource>,
    onOpenExternalSource: (ExternalSource) -> Unit,
    onOpenCustomSource: (CustomSource) -> Unit,
    onAddCustomSource: (String, String) -> Boolean,
    onDeleteCustomSource: (String) -> Unit,
    onOpenRadio: () -> Unit,
    onOpenStreaming: () -> Unit,
    onRetry: () -> Unit,
    onLoadMore: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val category = FeedCatalog.categories.firstOrNull { it.id == home.categoryId }
        ?: FeedCatalog.defaultCategory
    val gridState = rememberLazyGridState()
    var showAddSourceDialog by remember { mutableStateOf(false) }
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
            RadioBannerCard(onOpenRadio = onOpenRadio)
        }
        item(span = { GridItemSpan(maxLineSpan) }) {
            StreamingBannerCard(onOpenStreaming = onOpenStreaming)
        }
        item(span = { GridItemSpan(maxLineSpan) }) {
            ExternalSourcesCard(
                onOpen = onOpenExternalSource,
                customSources = customSources,
                onOpenCustom = onOpenCustomSource,
                onAddCustom = { showAddSourceDialog = true },
            )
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

    if (showAddSourceDialog) {
        AddCustomSourceDialog(
            existing = customSources,
            onAdd = onAddCustomSource,
            onDelete = onDeleteCustomSource,
            onDismiss = { showAddSourceDialog = false },
        )
    }
}

@Composable
private fun AddCustomSourceDialog(
    existing: List<CustomSource>,
    onAdd: (String, String) -> Boolean,
    onDelete: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    var name by remember { mutableStateOf("") }
    var url by remember { mutableStateOf("") }
    var showError by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.custom_source_add_title)) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text(stringResource(R.string.custom_source_name_hint)) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = url,
                    onValueChange = {
                        url = it
                        showError = false
                    },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text(stringResource(R.string.custom_source_url_hint)) },
                    singleLine = true,
                    isError = showError,
                    shape = RoundedCornerShape(14.dp),
                )
                if (showError) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.custom_source_invalid),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.error,
                    )
                }
                if (existing.isNotEmpty()) {
                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = stringResource(R.string.custom_source_existing),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(Modifier.height(4.dp))
                    existing.forEach { source ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    text = source.name,
                                    style = MaterialTheme.typography.bodyMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = source.url,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            IconButton(onClick = { onDelete(source.id) }) {
                                Icon(
                                    imageVector = Icons.Rounded.Delete,
                                    contentDescription = stringResource(R.string.custom_source_delete),
                                    tint = colors.error,
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (onAdd(name, url)) {
                        onDismiss()
                    } else {
                        showError = true
                    }
                },
            ) {
                Text(stringResource(R.string.custom_source_add))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.warning_decline))
            }
        },
    )
}

@Composable
private fun RadioBannerCard(onOpenRadio: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val style = LocalHarmoniaStyle.current
    val dark = style.isDark
    val start = if (dark) colors.secondaryContainer else colors.secondary
    val end = if (dark) colors.tertiaryContainer else colors.tertiary
    val onCard = if (dark) colors.onSecondaryContainer else Color.White
    Surface(
        onClick = onOpenRadio,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = Color.Transparent,
        contentColor = onCard,
        tonalElevation = 0.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Brush.linearGradient(listOf(start, end)))
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                shape = CircleShape,
                color = onCard.copy(alpha = 0.18f),
                modifier = Modifier.size(42.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Radio,
                        contentDescription = null,
                        tint = onCard,
                        modifier = Modifier.size(24.dp),
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.radio_card_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = stringResource(R.string.radio_card_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = onCard.copy(alpha = 0.9f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(8.dp))
            Text(
                text = stringResource(R.string.radio_open),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
            )
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun StreamingBannerCard(onOpenStreaming: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val style = LocalHarmoniaStyle.current
    Surface(
        onClick = onOpenStreaming,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = colors.surfaceContainer.copy(alpha = style.cardAlpha),
        contentColor = colors.onSurface,
        border = BorderStroke(1.dp, style.cardBorder ?: colors.outlineVariant),
        tonalElevation = 0.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = colors.primary,
                contentColor = colors.onPrimary,
                modifier = Modifier.size(46.dp),
                tonalElevation = 0.dp,
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Headphones,
                        contentDescription = null,
                        modifier = Modifier.size(25.dp),
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.streaming_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = stringResource(R.string.streaming_home_card_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(8.dp))
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = colors.primary,
                modifier = Modifier.size(22.dp),
            )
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
private fun ExternalSourcesCard(
    onOpen: (ExternalSource) -> Unit,
    customSources: List<CustomSource>,
    onOpenCustom: (CustomSource) -> Unit,
    onAddCustom: () -> Unit,
) {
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
        Column(Modifier.padding(vertical = 14.dp)) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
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
            // Horizontally scrollable: built-in sources, then user-added sites, then "Add site".
            LazyRow(
                contentPadding = PaddingValues(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                items(items = ExternalSource.entries, key = { "builtin_${it.key}" }) { source ->
                    Surface(
                        onClick = { onOpen(source) },
                        shape = RoundedCornerShape(14.dp),
                        color = colors.primaryContainer.copy(alpha = 0.55f),
                        contentColor = colors.onPrimaryContainer,
                        tonalElevation = 0.dp,
                    ) {
                        Text(
                            text = stringResource(source.labelRes),
                            modifier = Modifier.padding(vertical = 9.dp, horizontal = 10.dp),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                items(items = customSources, key = { "custom_${it.id}" }) { source ->
                    Surface(
                        onClick = { onOpenCustom(source) },
                        shape = RoundedCornerShape(14.dp),
                        color = colors.secondaryContainer.copy(alpha = 0.65f),
                        contentColor = colors.onSecondaryContainer,
                        tonalElevation = 0.dp,
                    ) {
                        Text(
                            text = source.name,
                            modifier = Modifier.padding(vertical = 9.dp, horizontal = 10.dp),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                item(key = "add_custom") {
                    Surface(
                        onClick = onAddCustom,
                        shape = RoundedCornerShape(14.dp),
                        color = Color.Transparent,
                        contentColor = colors.primary,
                        border = BorderStroke(1.dp, colors.primary.copy(alpha = 0.55f)),
                        tonalElevation = 0.dp,
                    ) {
                        Row(
                            modifier = Modifier.padding(vertical = 9.dp, horizontal = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(Modifier.width(2.dp))
                            Text(
                                text = stringResource(R.string.custom_source_add),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                            )
                        }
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
