package com.libertymp3.player.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.libertymp3.player.R
import com.libertymp3.player.data.DownloadState
import com.libertymp3.player.data.FeedCatalog
import com.libertymp3.player.data.Track
import com.libertymp3.player.ui.ForYouUiState
import com.libertymp3.player.ui.PlayerUiState
import com.libertymp3.player.ui.components.EmptyState
import com.libertymp3.player.ui.components.ErrorState
import com.libertymp3.player.ui.components.LoadingState
import com.libertymp3.player.ui.components.TrackCard
import com.libertymp3.player.ui.theme.LocalHarmoniaStyle

@Composable
fun ForYouScreen(
    state: ForYouUiState,
    favoriteIds: Set<String>,
    downloadedIds: Set<String>,
    downloadStates: Map<String, DownloadState>,
    player: PlayerUiState,
    onPlay: (List<Track>, Int) -> Unit,
    onToggleFavorite: (Track) -> Unit,
    onDownloadClick: (Track) -> Unit,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.for_you_title),
                        style = MaterialTheme.typography.headlineMedium,
                        color = colors.onBackground,
                    )
                    Text(
                        text = stringResource(R.string.for_you_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                    )
                }
                IconButton(
                    onClick = onRefresh,
                    enabled = !state.isLoading && !state.isRefreshing,
                ) {
                    if (state.isRefreshing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            strokeWidth = 2.5.dp,
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = stringResource(R.string.for_you_refresh),
                        )
                    }
                }
            }
        }

        item {
            TasteProfileCard(
                state = state,
                onPlayAll = {
                    if (state.tracks.isNotEmpty()) onPlay(state.tracks, 0)
                },
            )
        }

        when {
            state.isLoading && state.tracks.isEmpty() -> {
                item {
                    LoadingState(text = stringResource(R.string.for_you_loading))
                }
            }

            state.error != null && state.tracks.isEmpty() -> {
                item {
                    ErrorState(
                        title = stringResource(R.string.error_title),
                        subtitle = stringResource(R.string.error_subtitle),
                        retryLabel = stringResource(R.string.retry),
                        onRetry = onRefresh,
                    )
                }
            }

            state.tracks.isEmpty() && state.hasLoaded -> {
                item {
                    EmptyState(
                        icon = Icons.Rounded.AutoAwesome,
                        title = stringResource(R.string.for_you_empty_title),
                        subtitle = stringResource(R.string.for_you_empty_subtitle),
                    )
                }
            }

            else -> {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(
                                if (state.personalized) R.string.for_you_mix_personal
                                else R.string.for_you_mix_cold
                            ),
                            style = MaterialTheme.typography.titleLarge,
                            modifier = Modifier.weight(1f),
                        )
                        if (state.tracks.isNotEmpty()) {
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
                }
                itemsIndexed(
                    items = state.tracks,
                    key = { _, track -> "foryou_${track.id}" },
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

@Composable
private fun TasteProfileCard(
    state: ForYouUiState,
    onPlayAll: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val style = LocalHarmoniaStyle.current
    val genreLabels = state.topGenres.mapNotNull { id ->
        FeedCatalog.categoryById(id)?.let { stringResource(it.labelRes) }
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(26.dp),
        color = colors.surfaceContainer.copy(alpha = style.cardAlpha),
        contentColor = colors.onSurface,
        border = BorderStroke(1.dp, style.cardBorder ?: colors.outlineVariant),
        tonalElevation = 0.dp,
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = CircleShape,
                    color = colors.primaryContainer,
                    modifier = Modifier.size(44.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = colors.onPrimaryContainer,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.for_you_profile_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = pluralStringResource(
                            R.plurals.favorites_count,
                            state.favoriteCount,
                            state.favoriteCount,
                        ) + " · " + pluralStringResource(
                            R.plurals.downloads_count,
                            state.downloadCount,
                            state.downloadCount,
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = if (state.personalized) {
                    stringResource(R.string.for_you_profile_text)
                } else {
                    stringResource(R.string.for_you_cold_text)
                },
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant,
            )
            if (state.topArtists.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                Text(
                    text = stringResource(R.string.for_you_top_artists).uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.primary,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = state.topArtists.joinToString(" · "),
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (genreLabels.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.for_you_top_genres).uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.primary,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = genreLabels.joinToString(" · "),
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (state.tracks.isNotEmpty() && !state.isLoading) {
                Spacer(Modifier.height(14.dp))
                Button(
                    onClick = onPlayAll,
                    shape = RoundedCornerShape(50),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.for_you_play_all),
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
    }
}
