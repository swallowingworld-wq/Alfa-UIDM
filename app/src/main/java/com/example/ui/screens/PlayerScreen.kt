package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Audiotrack
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PictureInPictureAlt
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.ui.PlayerView
import com.example.data.db.DownloadCategory
import com.example.data.db.DownloadStatus
import com.example.data.db.DownloadTaskEntity
import com.example.download.FileCategorizer
import com.example.player.PlayerController
import com.example.player.PlayerUiState
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PlayerScreen(
    playerController: PlayerController,
    playerState: PlayerUiState,
    completedDownloads: List<DownloadTaskEntity>,
    onEnterPipMode: () -> Unit,
    modifier: Modifier = Modifier
) {
    var isFullscreen by remember { mutableStateOf(false) }

    val playableMedia = remember(completedDownloads) {
        completedDownloads.filter {
            it.status == DownloadStatus.COMPLETED &&
                (it.category == DownloadCategory.VIDEO || it.category == DownloadCategory.AUDIO)
        }
    }

    if (isFullscreen) {
        Box(modifier = Modifier.fillMaxSize()) {
            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        player = playerController.exoPlayer
                        useController = true
                    }
                },
                update = { view ->
                    view.player = playerController.exoPlayer
                },
                modifier = Modifier.fillMaxSize()
            )
            IconButton(
                onClick = { isFullscreen = false },
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(16.dp)
            ) {
                Icon(Icons.Filled.FullscreenExit, contentDescription = "Exit Fullscreen")
            }
        }
        return
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Video / Media3 Player Surface
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 9f)
                            .clip(MaterialTheme.shapes.medium)
                    ) {
                        AndroidView(
                            factory = { ctx ->
                                PlayerView(ctx).apply {
                                    player = playerController.exoPlayer
                                    useController = true
                                }
                            },
                            update = { view ->
                                view.player = playerController.exoPlayer
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = playerState.currentTitle,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = playerState.currentSubtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Row {
                            IconButton(
                                onClick = onEnterPipMode,
                                modifier = Modifier.testTag("pip_button")
                            ) {
                                Icon(Icons.Filled.PictureInPictureAlt, contentDescription = "Picture in Picture")
                            }
                            IconButton(
                                onClick = { isFullscreen = true },
                                modifier = Modifier.testTag("fullscreen_button")
                            ) {
                                Icon(Icons.Filled.Fullscreen, contentDescription = "Fullscreen")
                            }
                        }
                    }

                    // Seek slider
                    val duration = playerState.durationMs.coerceAtLeast(1L)
                    Slider(
                        value = (playerState.currentPositionMs.toFloat() / duration.toFloat()).coerceIn(0f, 1f),
                        onValueChange = { frac ->
                            playerController.seekTo((frac * duration).toLong())
                        }
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(formatMs(playerState.currentPositionMs), style = MaterialTheme.typography.labelSmall)
                        Text(formatMs(playerState.durationMs), style = MaterialTheme.typography.labelSmall)
                    }

                    // Transport Controls
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { playerController.toggleShuffle() }) {
                            Icon(
                                Icons.Filled.Shuffle,
                                contentDescription = "Shuffle",
                                tint = if (playerState.shuffleEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = { playerController.playPreviousInPlaylist() }) {
                            Icon(Icons.Filled.SkipPrevious, contentDescription = "Previous")
                        }
                        IconButton(
                            onClick = { playerController.togglePlayPause() },
                            modifier = Modifier.testTag("player_play_pause_button")
                        ) {
                            Icon(
                                if (playerState.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                contentDescription = "Play or Pause",
                                modifier = Modifier.size(34.dp),
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        IconButton(onClick = { playerController.playNextInPlaylist() }) {
                            Icon(Icons.Filled.SkipNext, contentDescription = "Next")
                        }
                        IconButton(onClick = { playerController.cycleRepeatMode() }) {
                            Icon(
                                if (playerState.repeatMode == Player.REPEAT_MODE_ONE) Icons.Filled.RepeatOne else Icons.Filled.Repeat,
                                contentDescription = "Repeat Mode",
                                tint = if (playerState.repeatMode != Player.REPEAT_MODE_OFF) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    // Speed Chips
                    Text("Playback Speed", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f).forEach { speed ->
                            FilterChip(
                                selected = playerState.playbackSpeed == speed,
                                onClick = { playerController.setPlaybackSpeed(speed) },
                                label = { Text("${speed}x") }
                            )
                        }
                    }
                }
            }
        }

        // Video Quality, Audio Track & Subtitle Track Selection
        if (playerState.videoTracks.isNotEmpty() || playerState.audioTracks.isNotEmpty() || playerState.subtitleTracks.isNotEmpty()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("Stream Tracks & Subtitles", style = MaterialTheme.typography.titleMedium)

                        if (playerState.videoTracks.isNotEmpty()) {
                            Text("Resolution", style = MaterialTheme.typography.labelLarge)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                playerState.videoTracks.forEach { track ->
                                    FilterChip(
                                        selected = track.isSelected,
                                        onClick = { playerController.selectTrack(C.TRACK_TYPE_VIDEO, track) },
                                        label = { Text(track.label) }
                                    )
                                }
                            }
                        }

                        if (playerState.audioTracks.isNotEmpty()) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Filled.Audiotrack, contentDescription = null, modifier = Modifier.size(16.dp))
                                Text("Audio Tracks", style = MaterialTheme.typography.labelLarge)
                            }
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                playerState.audioTracks.forEach { track ->
                                    FilterChip(
                                        selected = track.isSelected,
                                        onClick = { playerController.selectTrack(C.TRACK_TYPE_AUDIO, track) },
                                        label = { Text(track.label) }
                                    )
                                }
                            }
                        }

                        if (playerState.subtitleTracks.isNotEmpty()) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Filled.Subtitles, contentDescription = null, modifier = Modifier.size(16.dp))
                                Text("Subtitle Tracks", style = MaterialTheme.typography.labelLarge)
                            }
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                FilterChip(
                                    selected = playerState.subtitleTracks.none { it.isSelected },
                                    onClick = { playerController.disableSubtitles() },
                                    label = { Text("Off") }
                                )
                                playerState.subtitleTracks.forEach { track ->
                                    FilterChip(
                                        selected = track.isSelected,
                                        onClick = { playerController.selectTrack(C.TRACK_TYPE_TEXT, track) },
                                        label = { Text(track.label) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Real Hardware Equalizer
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Filled.GraphicEq, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text("Audio Equalizer", style = MaterialTheme.typography.titleMedium)
                        }
                        Switch(
                            checked = playerState.equalizerEnabled,
                            onCheckedChange = { playerController.setEqualizerEnabled(it) }
                        )
                    }

                    if (playerState.equalizerBands.isEmpty()) {
                        Text(
                            "Start playing a video or audio track to bind the live Equalizer bands.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        if (playerState.equalizerPresets.isNotEmpty()) {
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                playerState.equalizerPresets.forEachIndexed { idx, presetName ->
                                    FilterChip(
                                        selected = playerState.selectedPresetIndex == idx,
                                        onClick = { playerController.selectEqualizerPreset(idx) },
                                        label = { Text(presetName) }
                                    )
                                }
                            }
                        }
                        playerState.equalizerBands.forEach { band ->
                            val min = playerState.equalizerMinLevel.toFloat()
                            val max = playerState.equalizerMaxLevel.toFloat()
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "${band.centerFreqHz} Hz",
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.width(64.dp)
                                )
                                Slider(
                                    value = band.levelMillibels.toFloat(),
                                    onValueChange = { newVal ->
                                        playerController.setEqualizerBandLevel(band.index, newVal.toInt().toShort())
                                    },
                                    valueRange = min..max,
                                    enabled = playerState.equalizerEnabled,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = "${band.levelMillibels / 100} dB",
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.width(44.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Local Playlist
        item {
            Text("Downloaded Media Playlist (${playableMedia.size})", style = MaterialTheme.typography.titleMedium)
        }
        if (playableMedia.isEmpty()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Filled.VideoLibrary, contentDescription = null)
                        Text(
                            "Completed Video and Audio downloads appear here automatically with resume-playback checkpoints.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(playableMedia, key = { it.id }) { item ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { playerController.playTask(item, playableMedia) },
                    colors = CardDefaults.cardColors(
                        containerColor = if (playerState.currentTaskId == item.id) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                        } else {
                            MaterialTheme.colorScheme.surfaceContainer
                        }
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(item.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                text = "${item.category.name} • ${FileCategorizer.formatBytes(item.totalBytes)}" +
                                    if (item.lastPlaybackPositionMs > 3000L) " • Resume ${formatMs(item.lastPlaybackPositionMs)}" else "",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(Icons.Filled.PlayArrow, contentDescription = "Play")
                    }
                }
            }
        }
    }
}

private fun formatMs(ms: Long): String {
    if (ms <= 0L) return "00:00"
    val totalSec = ms / 1000
    val h = totalSec / 3600
    val m = (totalSec % 3600) / 60
    val s = totalSec % 60
    return if (h > 0) String.format(Locale.US, "%d:%02d:%02d", h, m, s)
    else String.format(Locale.US, "%02d:%02d", m, s)
}
