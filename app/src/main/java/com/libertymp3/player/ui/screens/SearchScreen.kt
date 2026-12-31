package com.libertymp3.player.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.libertymp3.player.R
import com.libertymp3.player.data.DownloadState
import com.libertymp3.player.data.Track
import com.libertymp3.player.ui.PlayerUiState
import com.libertymp3.player.ui.SearchUiState
import com.libertymp3.player.ui.components.EmptyState
import com.libertymp3.player.ui.components.ErrorState
import com.libertymp3.player.ui.components.HarmoniaChip
import com.libertymp3.player.ui.components.LoadingState
import com.libertymp3.player.ui.components.TrackCard
import com.libertymp3.player.ui.theme.LocalHarmoniaStyle

private val searchSuggestions = listOf(
    "jazz", "electronic", "classical", "ambient", "rock", "blues", "folk", "piano", "hip-hop", "live",
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SearchScreen(
    search: SearchUiState,
    favoriteIds: Set<String>,
    downloadedIds: Set<String>,
    downloadStates: Map<String, DownloadState>,
    player: PlayerUiState,
    onQueryChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onSuggestion: (String) -> Unit,
    onPlay: (List<Track>, Int) -> Unit,
    onToggleFavorite: (Track) -> Unit,
    onDownloadClick: (Track) -> Unit,
    modifier: Modifier = Modifier,
) {
    val style = LocalHarmoniaStyle.current
    val colors = MaterialTheme.colorScheme
    val focusManager = LocalFocusManager.current

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        Spacer(Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.search_title),
            style = MaterialTheme.typography.headlineMedium,
            color = colors.onBackground,
        )
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = search.query,
            onValueChange = onQueryChange,
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text(stringResource(R.string.search_hint)) },
            leadingIcon = {
                Icon(Icons.Rounded.Search, contentDescription = null)
            },
            trailingIcon = {
                if (search.query.isNotEmpty()) {
                    IconButton(onClick = { onQueryChange("") }) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.clear_search),
                        )
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(20.dp),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(
                onSearch = {
                    focusManager.clearFocus()
                    onSubmit()
                }
            ),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = colors.surfaceContainer.copy(alpha = style.cardAlpha),
                unfocusedContainerColor = colors.surfaceContainer.copy(alpha = style.cardAlpha),
                focusedBorderColor = colors.primary,
                unfocusedBorderColor = style.cardBorder ?: colors.outlineVariant,
            ),
        )
        Spacer(Modifier.height(12.dp))

        when {
            !search.hasSearched && !search.isLoading && search.error == null -> {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Spacer(Modifier.height(20.dp))
                    EmptyState(
                        icon = Icons.Rounded.Search,
                        title = stringResource(R.string.search_prompt_title),
                        subtitle = stringResource(R.string.search_prompt_subtitle),
                    )
                    Text(
                        text = stringResource(R.string.search_suggestions_title),
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.onSurfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp, vertical = 4.dp),
                        textAlign = TextAlign.Start,
                    )
                    Spacer(Modifier.height(6.dp))
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        searchSuggestions.forEach { suggestion ->
                            HarmoniaChip(
                                label = suggestion,
                                selected = false,
                                onClick = {
                                    focusManager.clearFocus()
                                    onSuggestion(suggestion)
                                },
                            )
                        }
                    }
                }
            }

            search.isLoading -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center,
                ) {
                    LoadingState(text = stringResource(R.string.searching))
                }
            }

            search.error != null -> {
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
                        onRetry = onSubmit,
                    )
                }
            }

            search.hasSearched && search.tracks.isEmpty() -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center,
                ) {
                    EmptyState(
                        icon = Icons.Rounded.Search,
                        title = stringResource(R.string.search_empty_title),
                        subtitle = stringResource(R.string.search_empty_subtitle),
                    )
                }
            }

            else -> {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(top = 4.dp, bottom = 16.dp),
                ) {
                    item {
                        Text(
                            text = pluralStringResource(R.plurals.tracks_count, search.tracks.size, search.tracks.size),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                        )
                    }
                    itemsIndexed(
                        items = search.tracks,
                        key = { _, track -> track.id },
                    ) { index, track ->
                        TrackCard(
                            track = track,
                            isCurrent = player.currentTrack?.id == track.id,
                            isPlaying = player.isPlaying,
                            isFavorite = favoriteIds.contains(track.id),
                            downloadState = downloadStates[track.id],
                            isDownloaded = downloadedIds.contains(track.id),
                            onClick = { onPlay(search.tracks, index) },
                            onToggleFavorite = { onToggleFavorite(track) },
                            onDownloadClick = { onDownloadClick(track) },
                        )
                    }
                }
            }
        }
    }
}
