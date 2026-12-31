package com.libertymp3.player.ui.screens

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

/**
 * "Sound Wave" — the personal continuous recommendation stream. It combines the Internet
 * Archive pool with tracks from the built-in third-party catalogues (Zaycev.net, Hitmo.net,
 * Hitmos.fm) and user-added sites, and visualises the wave with an animated header.
 */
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
            SoundWaveHeroCard(
                state = state,
                onPlayAll = {
                    if (state.tracks.isNotEmpty()) onPlay(state.tracks, 0)
                },
            )
        }

        if (state.sources.isNotEmpty()) {
            item {
                WaveSourcesSection(state = state)
            }
        }

        item {
            WaveTasteCard(state = state)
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
private fun SoundWaveHeroCard(
    state: ForYouUiState,
    onPlayAll: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val style = LocalHarmoniaStyle.current
    val dark = style.isDark
    val shape = RoundedCornerShape(28.dp)
    val start = if (dark) colors.primaryContainer else colors.primary
    val end = if (dark) colors.tertiaryContainer else colors.tertiary
    val onWave = if (dark) colors.onPrimaryContainer else Color.White
    val buttonContainer = if (dark) colors.primary else Color.White
    val buttonContent = if (dark) colors.onPrimary else colors.primary
    val phase by rememberInfiniteTransition(label = "sound_wave").animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "sound_wave_phase",
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Brush.linearGradient(listOf(start, end))),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(50),
                color = onWave.copy(alpha = 0.18f),
                contentColor = onWave,
                tonalElevation = 0.dp,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = stringResource(
                            if (state.personalized) R.string.for_you_wave_badge_personal
                            else R.string.for_you_wave_badge_cold
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = stringResource(
                    if (state.personalized) R.string.for_you_wave_hero_personal
                    else R.string.for_you_wave_hero_cold
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = onWave.copy(alpha = 0.92f),
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(12.dp))
            SoundWaveBars(
                phase = phase,
                color = onWave,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(58.dp),
            )
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Button(
                    onClick = onPlayAll,
                    enabled = state.tracks.isNotEmpty() && !state.isLoading,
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
                        text = stringResource(R.string.for_you_play_all),
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                Spacer(Modifier.weight(1f))
                if (state.tracks.isNotEmpty()) {
                    Text(
                        text = pluralStringResource(
                            R.plurals.tracks_count,
                            state.tracks.size,
                            state.tracks.size,
                        ),
                        style = MaterialTheme.typography.labelMedium,
                        color = onWave.copy(alpha = 0.9f),
                    )
                }
            }
        }
    }
}

/** Animated equalizer-style waveform: bars breathe independently around the horizontal axis. */
@Composable
private fun SoundWaveBars(
    phase: Float,
    color: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val barCount = 44
        val gap = size.width / (barCount * 2.4f)
        val barWidth = (size.width - gap * (barCount - 1)) / barCount
        if (barWidth <= 0f) return@Canvas
        val radius = CornerRadius(barWidth / 2f, barWidth / 2f)
        for (i in 0 until barCount) {
            val position = i.toFloat() / (barCount - 1).coerceAtLeast(1)
            val envelope = (0.5f + 0.5f * sin(position * PI).toFloat()).coerceIn(0.35f, 1f)
            val waveA = sin(i * 0.52f + phase).toFloat()
            val waveB = sin(i * 0.23f - phase * 1.55f + 1.1f).toFloat()
            val waveC = sin(i * 0.11f + phase * 0.6f + 0.4f).toFloat()
            val amplitude = (0.18f + 0.82f * abs(waveA * 0.55f + waveB * 0.3f + waveC * 0.15f))
                .coerceIn(0.08f, 1f) * envelope
            val barHeight = (size.height * amplitude).coerceAtLeast(barWidth)
            val x = i * (barWidth + gap)
            val y = (size.height - barHeight) / 2f
            drawRoundRect(
                color = color.copy(alpha = 0.36f + 0.58f * amplitude),
                topLeft = Offset(x, y),
                size = Size(barWidth, barHeight),
                cornerRadius = radius,
            )
        }
    }
}

@Composable
private fun WaveSourcesSection(state: ForYouUiState) {
    val colors = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth()) {
        Text(
            text = stringResource(R.string.for_you_sources_title).uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = colors.primary,
            fontWeight = FontWeight.SemiBold,
        )
        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            state.sources.forEach { source ->
                Surface(
                    shape = RoundedCornerShape(50),
                    color = colors.secondaryContainer.copy(alpha = 0.65f),
                    contentColor = colors.onSecondaryContainer,
                    tonalElevation = 0.dp,
                ) {
                    Text(
                        text = source,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                    )
                }
            }
        }
        if (state.externalCount > 0 && state.tracks.isNotEmpty()) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = stringResource(
                    R.string.for_you_external_note,
                    state.externalCount,
                    state.tracks.size,
                ),
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun WaveTasteCard(state: ForYouUiState) {
    val colors = MaterialTheme.colorScheme
    val style = LocalHarmoniaStyle.current
    val genreLabels = state.topGenres.mapNotNull { id ->
        FeedCatalog.categoryById(id)?.let { stringResource(it.labelRes) }
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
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
                    modifier = Modifier.size(42.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = colors.onPrimaryContainer,
                            modifier = Modifier.size(21.dp),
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
        }
    }
}
