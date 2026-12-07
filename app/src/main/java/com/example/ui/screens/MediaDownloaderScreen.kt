package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.HighQuality
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.VideoFile
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.download.AudioTrackOption
import com.example.download.AuthorizedMediaPreset
import com.example.download.FileCategorizer
import com.example.download.MediaInspectionResult
import com.example.download.SubtitleTrackOption
import com.example.download.VideoStreamVariant
import com.example.localization.LocalAppStrings
import com.example.ui.ProbeUiState
import com.example.ui.components.ShareOptionsSheet
import com.example.ui.components.ShareTargetPayload

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MediaDownloaderScreen(
    urlInput: String,
    onUrlChange: (String) -> Unit,
    probeState: ProbeUiState,
    presets: List<AuthorizedMediaPreset>,
    defaultVideoQuality: String,
    defaultAudioFormat: String,
    onInspectUrl: (String) -> Unit,
    onSelectPreset: (AuthorizedMediaPreset) -> Unit,
    onDownloadVideo: (MediaInspectionResult, VideoStreamVariant, String) -> Unit,
    onDownloadAudio: (MediaInspectionResult, AudioTrackOption, String) -> Unit,
    onDownloadSubtitle: (MediaInspectionResult, SubtitleTrackOption) -> Unit,
    onPlayStream: (url: String, title: String, subtitle: String, isVideo: Boolean) -> Unit,
    onOpenAiSubtitleGenerator: (title: String) -> Unit,
    onShareUrl: (title: String, url: String) -> Unit,
    onCopyUrl: (url: String) -> Unit,
    onSendToWindowsPc: (url: String, title: String) -> Unit,
    windowsTargetPath: String,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    var shareMediaInfo by remember { mutableStateOf<MediaInspectionResult?>(null) }

    val supportedAudioFormats = listOf("MP3", "M4A", "AAC", "WAV", "FLAC", "OGG", "OPUS", "WMA", "AIFF")
    val supportedVideoContainers = listOf("MP4", "MKV", "WebM", "MOV", "AVI", "TS")
    val resolutionTiers = listOf("144p", "240p", "360p", "480p", "540p", "720p", "1080p", "1440p", "2160p", "4320p")

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Video & Audio Downloader", style = MaterialTheme.typography.titleLarge)
                    Text(
                        "Inspect direct media, adaptive HLS (.m3u8) streams, or authorized YouTube metadata.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = urlInput,
                        onValueChange = onUrlChange,
                        placeholder = { Text(strings.pasteUrlHint) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("media_url_input")
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { onInspectUrl(urlInput) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("inspect_media_button")
                        ) {
                            Icon(Icons.Filled.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(strings.inspectUrl)
                        }
                    }
                }
            }
        }

        // Open Authorized Samples Strip
        item {
            Text("Authorized Open Media Sources", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(presets) { preset ->
                    FilterChip(
                        selected = urlInput == preset.url,
                        onClick = { onSelectPreset(preset) },
                        label = { Text(preset.title.substringBefore(" (")) }
                    )
                }
            }
        }

        when (probeState) {
            ProbeUiState.Idle -> {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text("Ready to Inspect Media", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Paste a direct video/audio URL, an HLS .m3u8 playlist, or tap an open-media source above to view available resolutions (144p–4320p), audio tracks, and subtitles.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            ProbeUiState.Loading -> {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(28.dp))
                            Text("Inspecting streams, audio tracks, and metadata...", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }

            is ProbeUiState.Error -> {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text("Inspection Error", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onErrorContainer)
                            Text(probeState.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onErrorContainer)
                        }
                    }
                }
            }

            is ProbeUiState.Success -> {
                val info = probeState.result
                item {
                    InspectedMediaCard(
                        info = info,
                        defaultVideoQuality = defaultVideoQuality,
                        defaultAudioFormat = defaultAudioFormat,
                        supportedAudioFormats = supportedAudioFormats,
                        supportedVideoContainers = supportedVideoContainers,
                        resolutionTiers = resolutionTiers,
                        strings = strings,
                        onDownloadVideo = onDownloadVideo,
                        onDownloadAudio = onDownloadAudio,
                        onDownloadSubtitle = onDownloadSubtitle,
                        onPlayStream = onPlayStream,
                        onOpenYouTubeOfficial = {
                            runCatching {
                                context.startActivity(
                                    Intent(Intent.ACTION_VIEW, Uri.parse(info.sourceUrl))
                                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                )
                            }
                        },
                        onOpenAiSubtitleGenerator = { onOpenAiSubtitleGenerator(info.title) },
                        onOpenShareSheet = { shareMediaInfo = info }
                    )
                }
            }
        }
    }

    shareMediaInfo?.let { info ->
        ShareOptionsSheet(
            payload = ShareTargetPayload(
                title = info.title,
                url = info.sourceUrl,
                subtitle = info.channelName,
                hasLocalFile = false,
                windowsTargetPath = windowsTargetPath
            ),
            onDismiss = { shareMediaInfo = null },
            onShareUrl = { onShareUrl(info.title, info.sourceUrl) },
            onCopyUrl = { onCopyUrl(info.sourceUrl) },
            onSendToWindowsPc = { onSendToWindowsPc(info.sourceUrl, info.title) }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun InspectedMediaCard(
    info: MediaInspectionResult,
    defaultVideoQuality: String,
    defaultAudioFormat: String,
    supportedAudioFormats: List<String>,
    supportedVideoContainers: List<String>,
    resolutionTiers: List<String>,
    strings: com.example.localization.AppStrings,
    onDownloadVideo: (MediaInspectionResult, VideoStreamVariant, String) -> Unit,
    onDownloadAudio: (MediaInspectionResult, AudioTrackOption, String) -> Unit,
    onDownloadSubtitle: (MediaInspectionResult, SubtitleTrackOption) -> Unit,
    onPlayStream: (String, String, String, Boolean) -> Unit,
    onOpenYouTubeOfficial: () -> Unit,
    onOpenAiSubtitleGenerator: () -> Unit,
    onOpenShareSheet: () -> Unit
) {
    var selectedVideoVariant by remember(info) {
        mutableStateOf(
            info.videoVariants.firstOrNull { it.resolutionLabel == defaultVideoQuality }
                ?: info.videoVariants.firstOrNull()
        )
    }
    var selectedVideoFormat by remember(info) {
        mutableStateOf(
            selectedVideoVariant?.formatLabel?.takeIf { it in supportedVideoContainers } ?: "MP4"
        )
    }
    var selectedAudioTrack by remember(info) {
        mutableStateOf(info.audioTracks.firstOrNull())
    }
    var selectedAudioFormat by remember { mutableStateOf(defaultAudioFormat) }
    var selectedSubtitleTrack by remember(info) {
        mutableStateOf(info.subtitleTracks.firstOrNull())
    }

    LaunchedEffect(info) {
        selectedVideoVariant = info.videoVariants.firstOrNull { it.resolutionLabel == defaultVideoQuality }
            ?: info.videoVariants.firstOrNull()
        selectedAudioTrack = info.audioTracks.firstOrNull()
        selectedSubtitleTrack = info.subtitleTracks.firstOrNull()
    }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // Metadata Card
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
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (!info.thumbnailUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = info.thumbnailUrl,
                            contentDescription = info.title,
                            modifier = Modifier
                                .size(96.dp, 68.dp)
                                .clip(MaterialTheme.shapes.small),
                            contentScale = ContentScale.Crop
                        )
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = info.title,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = info.channelName,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = buildString {
                                if (info.durationSeconds > 0) append("${FileCategorizer.formatDuration(info.durationSeconds)} • ")
                                if (info.fileSizeBytes > 0) append("${FileCategorizer.formatBytes(info.fileSizeBytes)} • ")
                                append(if (info.supportsRangeRequests) "Multi-Connection Ready" else info.mimeType)
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (!info.policyNotice.isNullOrBlank()) {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = MaterialTheme.shapes.small
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(Icons.Filled.Info, contentDescription = null, modifier = Modifier.size(18.dp))
                            Text(
                                text = info.policyNotice,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }
                }

                if (info.isYouTubeOfficialOnly) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onOpenYouTubeOfficial,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("open_youtube_official_button")
                        ) {
                            Icon(Icons.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Official Player")
                        }
                        OutlinedButton(
                            onClick = onOpenShareSheet,
                            modifier = Modifier.testTag("media_share_button")
                        ) {
                            Icon(Icons.Filled.Share, contentDescription = "Share Options")
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilledTonalButton(
                            onClick = {
                                val playUrl = selectedVideoVariant?.url ?: info.sourceUrl
                                onPlayStream(playUrl, info.title, info.channelName, info.videoVariants.isNotEmpty())
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("preview_stream_button")
                        ) {
                            Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Preview in Player")
                        }
                        OutlinedButton(
                            onClick = onOpenShareSheet,
                            modifier = Modifier.testTag("media_share_button")
                        ) {
                            Icon(Icons.Filled.Share, contentDescription = "Share Options")
                        }
                    }
                }
            }
        }

        if (!info.isYouTubeOfficialOnly) {
            // Video Resolution & Format Selection
            if (info.videoVariants.isNotEmpty()) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Filled.HighQuality, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text("Available Source Resolutions", style = MaterialTheme.typography.titleMedium)
                        }
                        Text(
                            text = "Only streams advertised by the authorized source are selectable (144p–4320p supported).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            info.videoVariants.forEach { variant ->
                                FilterChip(
                                    selected = selectedVideoVariant?.id == variant.id,
                                    onClick = { selectedVideoVariant = variant },
                                    label = {
                                        Text("${variant.resolutionLabel} (${variant.formatLabel} • ${variant.bitrateLabel})")
                                    }
                                )
                            }
                        }

                        val availableResSet = info.videoVariants.map { it.resolutionLabel }.toSet()
                        val unavailableSample = resolutionTiers.filter { it !in availableResSet }.take(5)
                        if (unavailableSample.isNotEmpty()) {
                            Text(
                                text = "Not offered by this source: ${unavailableSample.joinToString(", ")}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Text("Container Format", style = MaterialTheme.typography.labelLarge)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            supportedVideoContainers.forEach { fmt ->
                                FilterChip(
                                    selected = selectedVideoFormat == fmt,
                                    onClick = { selectedVideoFormat = fmt },
                                    label = { Text(fmt) }
                                )
                            }
                        }

                        Button(
                            onClick = {
                                selectedVideoVariant?.let { onDownloadVideo(info, it, selectedVideoFormat) }
                            },
                            enabled = selectedVideoVariant != null,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("download_video_button")
                        ) {
                            Icon(Icons.Filled.VideoFile, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("${strings.downloadVideo} (${selectedVideoVariant?.resolutionLabel ?: ""})")
                        }
                    }
                }
            }

            // Audio Track & Format Selection
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.GraphicEq, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("Audio Track & Audio Downloader", style = MaterialTheme.typography.titleMedium)
                    }

                    if (info.audioTracks.isNotEmpty()) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            info.audioTracks.forEach { track ->
                                FilterChip(
                                    selected = selectedAudioTrack?.id == track.id,
                                    onClick = { selectedAudioTrack = track },
                                    label = { Text(track.label) }
                                )
                            }
                        }
                    }

                    Text("Audio Format", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        supportedAudioFormats.forEach { fmt ->
                            FilterChip(
                                selected = selectedAudioFormat == fmt,
                                onClick = { selectedAudioFormat = fmt },
                                label = { Text(fmt) }
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                val track = selectedAudioTrack ?: AudioTrackOption(
                                    id = "fallback_audio",
                                    label = "Original Audio",
                                    languageCode = "und",
                                    format = selectedAudioFormat,
                                    isOriginal = true,
                                    url = info.sourceUrl
                                )
                                onDownloadAudio(info, track, selectedAudioFormat)
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("download_audio_button")
                        ) {
                            Icon(Icons.Filled.AudioFile, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(strings.downloadAudio)
                        }
                        FilledTonalButton(
                            onClick = {
                                selectedAudioTrack?.let { onDownloadAudio(info, it, selectedAudioFormat) }
                            },
                            enabled = selectedAudioTrack != null,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("download_selected_track_button")
                        ) {
                            Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(strings.downloadTrack)
                        }
                    }
                }
            }

            // Subtitle Tracks & AI Generator Bridge
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.Subtitles, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("Subtitles", style = MaterialTheme.typography.titleMedium)
                    }

                    if (info.subtitleTracks.isEmpty()) {
                        Text(
                            "No external subtitle tracks advertised in this stream. You can generate or translate SRT/VTT/ASS subtitles with AI in the Tools tab.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            info.subtitleTracks.forEach { sub ->
                                FilterChip(
                                    selected = selectedSubtitleTrack?.id == sub.id,
                                    onClick = { selectedSubtitleTrack = sub },
                                    label = { Text("${sub.label} (${sub.format})") }
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                selectedSubtitleTrack?.let { onDownloadSubtitle(info, it) }
                            },
                            enabled = selectedSubtitleTrack != null,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("download_subtitles_button")
                        ) {
                            Text(strings.downloadSubtitles)
                        }
                        OutlinedButton(
                            onClick = onOpenAiSubtitleGenerator,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("AI Subtitles")
                        }
                    }
                }
            }
        }
    }
}
