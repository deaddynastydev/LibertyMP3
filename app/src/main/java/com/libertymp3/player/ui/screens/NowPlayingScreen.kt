package com.libertymp3.player.ui.screens

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.Player
import com.libertymp3.player.BuildConfig
import com.libertymp3.player.R
import com.libertymp3.player.data.DownloadState
import com.libertymp3.player.data.ShareLinks
import com.libertymp3.player.data.Track
import com.libertymp3.player.ui.PlayerUiState
import com.libertymp3.player.ui.components.TrackArtwork
import com.libertymp3.player.ui.formatDuration
import com.libertymp3.player.ui.theme.LocalHarmoniaStyle

@Composable
fun NowPlayingScreen(
    state: PlayerUiState,
    isFavorite: Boolean,
    downloadState: DownloadState?,
    isDownloaded: Boolean,
    onClose: () -> Unit,
    onToggleFavorite: () -> Unit,
    onDownloadClick: () -> Unit,
    onTogglePlay: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onSeek: (Long) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onQueueItemClick: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val track = state.currentTrack ?: return
    val colors = MaterialTheme.colorScheme
    val uriHandler = LocalUriHandler.current
    val context = LocalContext.current

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val containerWidth = maxWidth
        val containerHeight = maxHeight
        val wide = containerWidth >= 640.dp
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 20.dp),
        ) {
            // Top bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onClose) {
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowDown,
                        contentDescription = stringResource(R.string.close_player),
                        modifier = Modifier.size(30.dp),
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = stringResource(R.string.now_playing).uppercase(),
                        style = MaterialTheme.typography.labelMedium,
                        letterSpacing = 1.4.sp,
                        color = colors.onSurfaceVariant,
                    )
                    Text(
                        text = if (state.isBuffering) stringResource(R.string.buffering) else track.source,
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.primary,
                    )
                }
                IconButton(
                    onClick = { runCatching { uriHandler.openUri(track.pageUrl) } },
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                        contentDescription = stringResource(R.string.open_source_page),
                        modifier = Modifier.size(22.dp),
                    )
                }
            }

            if (wide) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(top = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(28.dp),
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        val compact = containerHeight < 540.dp
                        val artSize = if (compact) {
                            minOf(containerHeight * 0.33f, 200.dp)
                        } else {
                            minOf(containerHeight * 0.45f, 330.dp)
                        }
                        Artwork(track = track, size = artSize)
                        Spacer(Modifier.height(if (compact) 8.dp else 18.dp))
                        TrackInfo(
                            track = track,
                            isFavorite = isFavorite,
                            downloadState = downloadState,
                            isDownloaded = isDownloaded,
                            onToggleFavorite = onToggleFavorite,
                            onDownloadClick = onDownloadClick,
                            onShareClick = { shareTrack(context, track) },
                            centered = true,
                            compact = compact,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Spacer(Modifier.height(if (compact) 2.dp else 6.dp))
                        SeekBar(state = state, onSeek = onSeek)
                        Spacer(Modifier.height(if (compact) 0.dp else 2.dp))
                        TransportControls(
                            state = state,
                            onTogglePlay = onTogglePlay,
                            onNext = onNext,
                            onPrevious = onPrevious,
                            onToggleShuffle = onToggleShuffle,
                            onCycleRepeat = onCycleRepeat,
                            compact = compact,
                        )
                        if (state.errorMessage != null) {
                            Spacer(Modifier.height(6.dp))
                            PlaybackErrorText()
                        }
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                    ) {
                        Spacer(Modifier.height(6.dp))
                        QueueHeader(state.queue.size)
                        Spacer(Modifier.height(8.dp))
                        QueueList(
                            state = state,
                            onQueueItemClick = onQueueItemClick,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            } else {
                val artSize = minOf(containerWidth - 40.dp, containerHeight * 0.37f, 340.dp).coerceAtLeast(150.dp)
                Spacer(Modifier.height(4.dp))
                Artwork(
                    track = track,
                    size = artSize,
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                )
                Spacer(Modifier.height(16.dp))
                TrackInfo(
                    track = track,
                    isFavorite = isFavorite,
                    downloadState = downloadState,
                    isDownloaded = isDownloaded,
                    onToggleFavorite = onToggleFavorite,
                    onDownloadClick = onDownloadClick,
                    onShareClick = { shareTrack(context, track) },
                    centered = false,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(4.dp))
                SeekBar(state = state, onSeek = onSeek)
                TransportControls(
                    state = state,
                    onTogglePlay = onTogglePlay,
                    onNext = onNext,
                    onPrevious = onPrevious,
                    onToggleShuffle = onToggleShuffle,
                    onCycleRepeat = onCycleRepeat,
                )
                if (state.errorMessage != null) {
                    PlaybackErrorText()
                }
                Spacer(Modifier.height(10.dp))
                QueueHeader(state.queue.size)
                Spacer(Modifier.height(6.dp))
                QueueList(
                    state = state,
                    onQueueItemClick = onQueueItemClick,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun Artwork(
    track: Track,
    size: Dp,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = modifier.size(size),
        shape = RoundedCornerShape(32.dp),
        color = colors.surfaceVariant,
        shadowElevation = 16.dp,
    ) {
        TrackArtwork(
            track = track,
            modifier = Modifier.fillMaxSize(),
            cornerRadius = 32.dp,
            iconSize = size * 0.28f,
        )
    }
}

@Composable
private fun TrackInfo(
    track: Track,
    isFavorite: Boolean,
    downloadState: DownloadState?,
    isDownloaded: Boolean,
    onToggleFavorite: () -> Unit,
    onDownloadClick: () -> Unit,
    onShareClick: () -> Unit,
    centered: Boolean,
    compact: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val actionSize = if (compact) 38.dp else 42.dp
    val iconSize = if (compact) 20.dp else 23.dp
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier.weight(1f),
            horizontalAlignment = if (centered) Alignment.CenterHorizontally else Alignment.Start,
        ) {
            Text(
                text = track.title,
                style = if (compact) MaterialTheme.typography.titleLarge else MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                textAlign = if (centered) TextAlign.Center else TextAlign.Start,
                maxLines = if (compact) 1 else 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(if (compact) 2.dp else 4.dp))
            Text(
                text = track.artist,
                style = if (compact) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.bodyLarge,
                color = colors.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!compact) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = track.album,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant.copy(alpha = 0.75f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        IconButton(
            onClick = onToggleFavorite,
            modifier = Modifier.size(actionSize),
        ) {
            Icon(
                imageVector = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                contentDescription = stringResource(
                    if (isFavorite) R.string.favorite_remove else R.string.favorite_add
                ),
                tint = if (isFavorite) colors.primary else colors.onSurfaceVariant,
                modifier = Modifier.size(iconSize),
            )
        }
        IconButton(
            onClick = onDownloadClick,
            modifier = Modifier.size(actionSize),
        ) {
            when {
                downloadState is DownloadState.Downloading -> {
                    Box(contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(
                            progress = { downloadState.progress },
                            modifier = Modifier.size(iconSize),
                            strokeWidth = 2.5.dp,
                            color = colors.primary,
                        )
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.cancel_download),
                            tint = colors.primary,
                            modifier = Modifier.size(9.dp),
                        )
                    }
                }

                isDownloaded -> Icon(
                    imageVector = Icons.Rounded.DownloadDone,
                    contentDescription = stringResource(R.string.downloaded),
                    tint = colors.primary,
                    modifier = Modifier.size(iconSize),
                )

                downloadState is DownloadState.Failed -> Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = stringResource(R.string.download_retry),
                    tint = colors.error,
                    modifier = Modifier.size(iconSize),
                )

                else -> Icon(
                    imageVector = Icons.Rounded.Download,
                    contentDescription = stringResource(R.string.download_track),
                    tint = colors.onSurfaceVariant,
                    modifier = Modifier.size(iconSize),
                )
            }
        }
        IconButton(
            onClick = onShareClick,
            modifier = Modifier.size(actionSize),
        ) {
            Icon(
                imageVector = Icons.Rounded.Share,
                contentDescription = stringResource(R.string.share_track),
                tint = colors.onSurfaceVariant,
                modifier = Modifier.size(iconSize),
            )
        }
    }
}

private fun shareTrack(context: Context, track: Track) {
    val link = ShareLinks.buildShareUrl(track, BuildConfig.SHARE_BASE_URL)
    val message = context.getString(R.string.share_message, track.title, track.artist, link)
    val sendIntent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, context.getString(R.string.share_subject, track.title))
        putExtra(Intent.EXTRA_TEXT, message)
    }
    runCatching {
        context.startActivity(Intent.createChooser(sendIntent, context.getString(R.string.share_chooser_title)))
    }
}

@Composable
private fun SeekBar(
    state: PlayerUiState,
    onSeek: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val duration = state.durationMs
    var dragFraction by remember(state.currentTrack?.id) { mutableStateOf<Float?>(null) }
    val fraction = dragFraction ?: if (duration > 0L) {
        (state.positionMs.toFloat() / duration.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }
    val shownPosition = if (dragFraction != null && duration > 0L) {
        (dragFraction!! * duration).toLong()
    } else {
        state.positionMs
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Slider(
            value = fraction,
            onValueChange = { value ->
                if (duration > 0L) dragFraction = value
            },
            onValueChangeFinished = {
                val value = dragFraction
                if (value != null && duration > 0L) {
                    onSeek((value * duration).toLong())
                }
                dragFraction = null
            },
            enabled = duration > 0L,
            modifier = Modifier.fillMaxWidth(),
            colors = SliderDefaults.colors(
                thumbColor = colors.primary,
                activeTrackColor = colors.primary,
                inactiveTrackColor = colors.surfaceVariant,
            ),
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = formatDuration(shownPosition),
                style = MaterialTheme.typography.labelSmall,
                color = colors.onSurfaceVariant,
            )
            Text(
                text = if (duration > 0L) formatDuration(duration) else "--:--",
                style = MaterialTheme.typography.labelSmall,
                color = colors.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun TransportControls(
    state: PlayerUiState,
    onTogglePlay: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    compact: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val sideButtonSize = if (compact) 46.dp else 56.dp
    val sideIconSize = if (compact) 30.dp else 38.dp
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(
            onClick = onToggleShuffle,
            modifier = Modifier.size(sideButtonSize),
        ) {
            Icon(
                imageVector = Icons.Rounded.Shuffle,
                contentDescription = stringResource(R.string.shuffle),
                tint = if (state.shuffle) colors.primary else colors.onSurfaceVariant,
                modifier = Modifier.size(if (compact) 22.dp else 24.dp),
            )
        }
        IconButton(
            onClick = onPrevious,
            modifier = Modifier.size(sideButtonSize),
        ) {
            Icon(
                imageVector = Icons.Rounded.SkipPrevious,
                contentDescription = stringResource(R.string.previous),
                tint = colors.onSurface,
                modifier = Modifier.size(sideIconSize),
            )
        }
        Surface(
            onClick = onTogglePlay,
            modifier = Modifier.size(if (compact) 58.dp else 74.dp),
            shape = CircleShape,
            color = colors.primary,
            contentColor = colors.onPrimary,
            shadowElevation = 8.dp,
        ) {
            Box(contentAlignment = Alignment.Center) {
                if (state.isBuffering) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(if (compact) 24.dp else 30.dp),
                        color = colors.onPrimary,
                        strokeWidth = 3.dp,
                    )
                } else {
                    Icon(
                        imageVector = if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = stringResource(if (state.isPlaying) R.string.pause else R.string.play),
                        modifier = Modifier.size(if (compact) 32.dp else 40.dp),
                    )
                }
            }
        }
        IconButton(
            onClick = onNext,
            modifier = Modifier.size(sideButtonSize),
        ) {
            Icon(
                imageVector = Icons.Rounded.SkipNext,
                contentDescription = stringResource(R.string.next),
                tint = colors.onSurface,
                modifier = Modifier.size(sideIconSize),
            )
        }
        IconButton(
            onClick = onCycleRepeat,
            modifier = Modifier.size(sideButtonSize),
        ) {
            Icon(
                imageVector = if (state.repeatMode == Player.REPEAT_MODE_ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                contentDescription = stringResource(R.string.repeat),
                tint = if (state.repeatMode != Player.REPEAT_MODE_OFF) colors.primary else colors.onSurfaceVariant,
                modifier = Modifier.size(if (compact) 22.dp else 24.dp),
            )
        }
    }
}

@Composable
private fun PlaybackErrorText() {
    Text(
        text = stringResource(R.string.playback_error),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.error,
        textAlign = TextAlign.Center,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp),
    )
}

@Composable
private fun QueueHeader(count: Int) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.queue_title),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.weight(1f),
        )
        if (count > 0) {
            Text(
                text = pluralStringResource(R.plurals.tracks_count, count, count),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun QueueList(
    state: PlayerUiState,
    onQueueItemClick: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val style = LocalHarmoniaStyle.current
    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        contentPadding = PaddingValues(bottom = 12.dp),
    ) {
        if (state.queue.isEmpty()) {
            item {
                Text(
                    text = stringResource(R.string.queue_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 16.dp),
                )
            }
        }
        itemsIndexed(
            items = state.queue,
            key = { index, item -> "${item.id}#$index" },
        ) { index, item ->
            val current = index == state.currentIndex
            Surface(
                onClick = { onQueueItemClick(index) },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = if (current) {
                    colors.primaryContainer.copy(alpha = 0.6f)
                } else {
                    colors.surfaceContainer.copy(alpha = style.cardAlpha * 0.65f)
                },
                contentColor = if (current) colors.onPrimaryContainer else colors.onSurface,
                border = if (current) BorderStroke(1.dp, colors.primary.copy(alpha = 0.4f)) else null,
                tonalElevation = 0.dp,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        TrackArtwork(
                            track = item,
                            modifier = Modifier.size(40.dp),
                            cornerRadius = 10.dp,
                            iconSize = 16.dp,
                        )
                        if (current) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color.Black.copy(alpha = 0.38f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.GraphicEq,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = item.title,
                            style = MaterialTheme.typography.titleSmall,
                            color = if (current) colors.primary else colors.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = item.artist,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    val duration = item.durationMs
                    if (duration != null && duration > 0L) {
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = formatDuration(duration),
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}
