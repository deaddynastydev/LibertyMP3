package com.libertymp3.player.ui.screens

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.libertymp3.player.R
import com.libertymp3.player.data.DownloadState
import com.libertymp3.player.data.Track
import com.libertymp3.player.ui.ExternalUiState
import com.libertymp3.player.ui.PlayerUiState
import com.libertymp3.player.ui.components.EmptyState
import com.libertymp3.player.ui.components.ErrorState
import com.libertymp3.player.ui.components.LoadingState
import com.libertymp3.player.ui.components.TrackCard
import com.libertymp3.player.ui.theme.LocalHarmoniaStyle

@Composable
fun ExternalSourceScreen(
    state: ExternalUiState,
    favoriteIds: Set<String>,
    downloadedIds: Set<String>,
    downloadStates: Map<String, DownloadState>,
    player: PlayerUiState,
    onBack: () -> Unit,
    onQueryChange: (String) -> Unit,
    onSubmitSearch: () -> Unit,
    onRefresh: () -> Unit,
    onPlay: (List<Track>, Int) -> Unit,
    onToggleFavorite: (Track) -> Unit,
    onDownloadClick: (Track) -> Unit,
    onShowDisclaimer: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val source = state.source ?: return
    val colors = MaterialTheme.colorScheme
    val style = LocalHarmoniaStyle.current
    val focusManager = LocalFocusManager.current

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        Spacer(Modifier.height(4.dp))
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
                    text = stringResource(source.labelRes),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = stringResource(source.descriptionRes),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            IconButton(onClick = onRefresh, enabled = !state.isLoading) {
                if (state.isLoading && state.tracks.isNotEmpty()) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.5.dp)
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = stringResource(R.string.external_refresh),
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
            placeholder = { Text(stringResource(R.string.external_search_hint, source.displayName)) },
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
        Spacer(Modifier.height(10.dp))

        when {
            state.isLoading && state.tracks.isEmpty() -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center,
                ) {
                    LoadingState(text = stringResource(R.string.external_loading))
                }
            }

            state.error != null && state.tracks.isEmpty() -> {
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

            state.tracks.isEmpty() && !state.isLoading -> {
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

            else -> {
                if (state.isLoading) {
                    LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 6.dp),
                    )
                }
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(top = 2.dp, bottom = 16.dp),
                ) {
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            val titleRes = if (state.activeQuery != null) {
                                R.string.external_search_results_title
                            } else {
                                R.string.external_top_title
                            }
                            Text(
                                text = stringResource(titleRes, source.displayName),
                                style = MaterialTheme.typography.titleMedium,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = pluralStringResource(
                                    R.plurals.tracks_count,
                                    state.tracks.size,
                                    state.tracks.size,
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceVariant,
                            )
                        }
                    }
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
                }
            }
        }
    }
}
