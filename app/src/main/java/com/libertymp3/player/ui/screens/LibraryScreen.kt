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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.libertymp3.player.R
import com.libertymp3.player.data.DownloadState
import com.libertymp3.player.data.DownloadedTrack
import com.libertymp3.player.data.Track
import com.libertymp3.player.ui.PlayerUiState
import com.libertymp3.player.ui.components.EmptyState
import com.libertymp3.player.ui.components.HarmoniaChip
import com.libertymp3.player.ui.components.TrackCard

@Composable
fun LibraryScreen(
    favorites: List<Track>,
    downloads: List<DownloadedTrack>,
    downloadStates: Map<String, DownloadState>,
    player: PlayerUiState,
    onPlay: (List<Track>, Int) -> Unit,
    onToggleFavorite: (Track) -> Unit,
    onDownloadClick: (Track) -> Unit,
    onDeleteDownload: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val favoriteIds = remember(favorites) { favorites.map { it.id }.toSet() }
    val downloadedIds = remember(downloads) { downloads.map { it.track.id }.toSet() }
    val downloadTracks = remember(downloads) { downloads.map { it.track } }
    var tab by rememberSaveable { mutableIntStateOf(0) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        Spacer(Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.library_title),
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            HarmoniaChip(
                label = "${stringResource(R.string.library_favorites)} · ${favorites.size}",
                selected = tab == 0,
                onClick = { tab = 0 },
            )
            HarmoniaChip(
                label = "${stringResource(R.string.library_downloads)} · ${downloads.size}",
                selected = tab == 1,
                onClick = { tab = 1 },
            )
        }
        Spacer(Modifier.height(10.dp))

        if (tab == 0) {
            if (favorites.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center,
                ) {
                    EmptyState(
                        icon = Icons.Rounded.FavoriteBorder,
                        title = stringResource(R.string.favorites_empty_title),
                        subtitle = stringResource(R.string.favorites_empty_subtitle),
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(top = 4.dp, bottom = 16.dp),
                ) {
                    itemsIndexed(
                        items = favorites,
                        key = { _, track -> track.id },
                    ) { index, track ->
                        TrackCard(
                            track = track,
                            isCurrent = player.currentTrack?.id == track.id,
                            isPlaying = player.isPlaying,
                            isFavorite = true,
                            downloadState = downloadStates[track.id],
                            isDownloaded = downloadedIds.contains(track.id),
                            onClick = { onPlay(favorites, index) },
                            onToggleFavorite = { onToggleFavorite(track) },
                            onDownloadClick = { onDownloadClick(track) },
                        )
                    }
                }
            }
        } else {
            if (downloads.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center,
                ) {
                    EmptyState(
                        icon = Icons.Rounded.Download,
                        title = stringResource(R.string.downloads_empty_title),
                        subtitle = stringResource(R.string.downloads_empty_subtitle),
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(top = 4.dp, bottom = 16.dp),
                ) {
                    itemsIndexed(
                        items = downloads,
                        key = { _, item -> item.track.id },
                    ) { index, item ->
                        TrackCard(
                            track = item.track,
                            isCurrent = player.currentTrack?.id == item.track.id,
                            isPlaying = player.isPlaying,
                            isFavorite = favoriteIds.contains(item.track.id),
                            isDownloaded = true,
                            onClick = { onPlay(downloadTracks, index) },
                            onToggleFavorite = { onToggleFavorite(item.track) },
                            onDeleteDownload = { onDeleteDownload(item.track.id) },
                        )
                    }
                }
            }
        }
    }
}
