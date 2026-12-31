package com.libertymp3.player.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.libertymp3.player.R
import com.libertymp3.player.data.DownloadState
import com.libertymp3.player.data.ExternalCard
import com.libertymp3.player.data.ExternalPanel
import com.libertymp3.player.data.Track
import com.libertymp3.player.ui.ExternalUiState
import com.libertymp3.player.ui.PlayerUiState
import com.libertymp3.player.ui.components.EmptyState
import com.libertymp3.player.ui.components.ErrorState
import com.libertymp3.player.ui.components.HarmoniaChip
import com.libertymp3.player.ui.components.LoadingState
import com.libertymp3.player.ui.components.TrackCard
import com.libertymp3.player.ui.theme.LocalHarmoniaStyle
import kotlin.math.abs

@Composable
fun ExternalSourceScreen(
    state: ExternalUiState,
    favoriteIds: Set<String>,
    downloadedIds: Set<String>,
    downloadStates: Map<String, DownloadState>,
    player: PlayerUiState,
    onBack: () -> Unit,
    onSelectPanel: (ExternalPanel) -> Unit,
    onOpenCard: (ExternalCard) -> Unit,
    onBackToPanel: () -> Unit,
    onQueryChange: (String) -> Unit,
    onSubmitSearch: () -> Unit,
    onRefresh: () -> Unit,
    onLoadMore: () -> Unit,
    onPlay: (List<Track>, Int) -> Unit,
    onToggleFavorite: (Track) -> Unit,
    onDownloadClick: (Track) -> Unit,
    onShowDisclaimer: () -> Unit,
    modifier: Modifier = Modifier,
    onDeleteCustom: (() -> Unit)? = null,
) {
    val source = state.source
    val custom = state.customSource
    if (source == null && custom == null) return
    val colors = MaterialTheme.colorScheme
    val style = LocalHarmoniaStyle.current
    val focusManager = LocalFocusManager.current
    val panel = state.panel ?: source?.defaultPanel ?: ExternalPanel.TOP_CHARTS
    val sourceName = custom?.name ?: source!!.displayName
    var confirmDelete by remember { mutableStateOf(false) }

    val listState = rememberLazyListState()
    val gridState = rememberLazyGridState()

    LaunchedEffect(state.panel, state.detailRef, state.activeQuery, state.source, state.customSource) {
        runCatching { listState.scrollToItem(0) }
        runCatching { gridState.scrollToItem(0) }
    }

    val shouldLoadMoreTracks by remember(state.tracks) {
        derivedStateOf {
            val total = state.tracks.size
            val last = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1
            total > 0 && last >= total - 4
        }
    }
    val shouldLoadMoreCards by remember(state.cards) {
        derivedStateOf {
            val total = state.cards.size
            val last = gridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1
            total > 0 && last >= total - 5
        }
    }
    LaunchedEffect(shouldLoadMoreTracks, shouldLoadMoreCards, state.hasMore, state.isLoading, state.isLoadingMore) {
        if ((shouldLoadMoreTracks || shouldLoadMoreCards) && state.hasMore && !state.isLoading && !state.isLoadingMore) {
            onLoadMore()
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        Spacer(Modifier.height(4.dp))
        // Top bar
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = stringResource(R.string.back),
                    modifier = Modifier.size(24.dp),
                )
            }
            Spacer(Modifier.width(4.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = custom?.name ?: stringResource(source!!.labelRes),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = custom?.url ?: stringResource(source!!.descriptionRes),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            IconButton(onClick = onRefresh, enabled = !state.isLoading) {
                if (state.isLoading && (state.tracks.isNotEmpty() || state.cards.isNotEmpty())) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.5.dp)
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = stringResource(R.string.external_refresh),
                    )
                }
            }
            if (custom != null && onDeleteCustom != null) {
                IconButton(onClick = { confirmDelete = true }) {
                    Icon(
                        imageVector = Icons.Rounded.Delete,
                        contentDescription = stringResource(R.string.custom_source_delete),
                        tint = colors.error,
                    )
                }
            }
        }
        Spacer(Modifier.height(2.dp))
        Surface(
            onClick = onShowDisclaimer,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = colors.tertiaryContainer.copy(alpha = if (style.isDark) 0.75f else 0.85f),
            contentColor = colors.onTertiaryContainer,
            tonalElevation = 0.dp,
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Rounded.WarningAmber,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.warning_banner),
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.weight(1f),
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(
            value = state.query,
            onValueChange = onQueryChange,
            modifier = Modifier.fillMaxWidth(),
            placeholder = {
                Text(
                    if (custom != null) {
                        stringResource(R.string.custom_search_hint, custom.name)
                    } else {
                        stringResource(R.string.external_search_hint, sourceName)
                    }
                )
            },
            leadingIcon = {
                Icon(Icons.Rounded.Search, contentDescription = null)
            },
            trailingIcon = {
                if (state.query.isNotEmpty()) {
                    IconButton(onClick = { onQueryChange("") }) {
                        Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.clear_search))
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(20.dp),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(
                onSearch = {
                    focusManager.clearFocus()
                    onSubmitSearch()
                }
            ),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = colors.surfaceContainer.copy(alpha = style.cardAlpha),
                unfocusedContainerColor = colors.surfaceContainer.copy(alpha = style.cardAlpha),
                focusedBorderColor = colors.primary,
                unfocusedBorderColor = style.cardBorder ?: colors.outlineVariant,
            ),
        )
        Spacer(Modifier.height(8.dp))
        // Panel selector: Genres / Top charts / Rated / Collections / Albums / Artists / New
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(vertical = 2.dp),
        ) {
            items(items = ExternalPanel.entries, key = { it.key }) { item ->
                HarmoniaChip(
                    label = stringResource(item.labelRes),
                    selected = state.activeQuery == null && state.detailRef == null && state.panel == item,
                    onClick = { onSelectPanel(item) },
                )
            }
        }
        Spacer(Modifier.height(6.dp))

        // Section / detail / search header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (state.detailRef != null || state.activeQuery != null || state.query.isNotBlank()) {
                TextButton(
                    onClick = onBackToPanel,
                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = stringResource(panel.labelRes),
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
                Spacer(Modifier.width(6.dp))
            }
            val title = when {
                state.activeQuery != null -> stringResource(R.string.external_search_results_title, sourceName)
                state.detailTitle != null -> state.detailTitle
                else -> stringResource(R.string.external_panel_title, stringResource(panel.labelRes), sourceName)
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            val count = if (state.cards.isNotEmpty()) state.cards.size else state.tracks.size
            if (count > 0) {
                Text(
                    text = if (state.cards.isNotEmpty()) {
                        pluralStringResource(R.plurals.items_count, count, count)
                    } else {
                        pluralStringResource(R.plurals.tracks_count, count, count)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                )
            }
        }

        when {
            state.isLoading && state.tracks.isEmpty() && state.cards.isEmpty() -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center,
                ) {
                    LoadingState(
                        text = stringResource(
                            if (custom != null) R.string.custom_site_analyzing else R.string.external_loading
                        )
                    )
                }
            }

            state.error != null && state.tracks.isEmpty() && state.cards.isEmpty() -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center,
                ) {
                    ErrorState(
                        title = stringResource(R.string.error_title),
                        subtitle = stringResource(R.string.error_subtitle),
                        retryLabel = stringResource(R.string.retry),
                        onRetry = onRefresh,
                    )
                }
            }

            state.tracks.isEmpty() && state.cards.isEmpty() && !state.isLoading -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center,
                ) {
                    EmptyState(
                        icon = Icons.Rounded.Search,
                        title = stringResource(R.string.external_empty_title),
                        subtitle = stringResource(R.string.external_empty_subtitle),
                    )
                }
            }

            state.cards.isNotEmpty() -> {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 140.dp),
                    state = gridState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(top = 4.dp, bottom = 16.dp),
                ) {
                    items(items = state.cards, key = { it.id }) { card ->
                        ExternalCardTile(card = card, onClick = { onOpenCard(card) })
                    }
                    if (state.hasMore || state.isLoadingMore) {
                        item(span = { androidx.compose.foundation.lazy.grid.GridItemSpan(maxLineSpan) }) {
                            LoadMoreFooter(isLoading = state.isLoadingMore, hasMore = state.hasMore, onLoadMore = onLoadMore)
                        }
                    }
                }
            }

            else -> {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(top = 4.dp, bottom = 16.dp),
                ) {
                    itemsIndexed(
                        items = state.tracks,
                        key = { _, track -> "${track.id}_${track.streamUrl.hashCode()}" },
                    ) { index, track ->
                        TrackCard(
                            track = track,
                            isCurrent = player.currentTrack?.id == track.id,
                            isPlaying = player.isPlaying,
                            isFavorite = favoriteIds.contains(track.id),
                            downloadState = downloadStates[track.id],
                            isDownloaded = downloadedIds.contains(track.id),
                            onClick = { onPlay(state.tracks, index) },
                            onToggleFavorite = { onToggleFavorite(track) },
                            onDownloadClick = { onDownloadClick(track) },
                        )
                    }
                    if (state.hasMore || state.isLoadingMore) {
                        item {
                            LoadMoreFooter(
                                isLoading = state.isLoadingMore,
                                hasMore = state.hasMore,
                                onLoadMore = onLoadMore,
                            )
                        }
                    }
                }
            }
        }
    }

    if (confirmDelete && custom != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(stringResource(R.string.custom_source_delete_title)) },
            text = { Text(stringResource(R.string.custom_source_delete_text, custom.name)) },
            confirmButton = {
                Button(
                    onClick = {
                        confirmDelete = false
                        onDeleteCustom?.invoke()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = colors.error, contentColor = colors.onError),
                ) {
                    Text(stringResource(R.string.custom_source_delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) {
                    Text(stringResource(R.string.warning_decline))
                }
            },
        )
    }
}

@Composable
private fun LoadMoreFooter(
    isLoading: Boolean,
    hasMore: Boolean,
    onLoadMore: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (isLoading) {
            CircularProgressIndicator(modifier = Modifier.size(26.dp), strokeWidth = 2.5.dp)
        } else if (hasMore) {
            TextButton(onClick = onLoadMore) {
                Text(stringResource(R.string.load_more))
            }
        }
    }
}

private val cardPalettes = listOf(
    listOf(Color(0xFF6366F1), Color(0xFF22D3EE)),
    listOf(Color(0xFFF97316), Color(0xFFEC4899)),
    listOf(Color(0xFF10B981), Color(0xFF0EA5E9)),
    listOf(Color(0xFF8B5CF6), Color(0xFFEC4899)),
    listOf(Color(0xFF0EA5E9), Color(0xFF1D4ED8)),
    listOf(Color(0xFFF59E0B), Color(0xFFEA580C)),
)

@Composable
private fun ExternalCardTile(
    card: ExternalCard,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val style = LocalHarmoniaStyle.current
    val palette = remember(card.id) { cardPalettes[abs(card.id.hashCode()) % cardPalettes.size] }
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = colors.surfaceContainer.copy(alpha = style.cardAlpha),
        contentColor = colors.onSurface,
        border = BorderStroke(1.dp, style.cardBorder ?: colors.outlineVariant),
        tonalElevation = 0.dp,
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .clip(RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp))
                    .background(Brush.linearGradient(palette)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.LibraryMusic,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.85f),
                    modifier = Modifier.size(34.dp),
                )
                if (!card.imageUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = ImageRequest.Builder(LocalContext.current)
                            .data(card.imageUrl)
                            .crossfade(true)
                            .build(),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
            val displayTitle = if (card.targetRef == "filter:all") {
                stringResource(R.string.custom_all_tracks)
            } else {
                card.title
            }
            val countLabel = card.count?.let { pluralStringResource(R.plurals.tracks_count, it, it) }
            val subtitleLine = listOfNotNull(
                card.subtitle?.takeIf { it.isNotBlank() },
                countLabel,
            ).joinToString(" · ").takeIf { it.isNotBlank() }
            Column(Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                Text(
                    text = displayTitle,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    minLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (subtitleLine != null) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = subtitleLine,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}
