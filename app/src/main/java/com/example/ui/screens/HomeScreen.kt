package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlaylistAdd
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.VideoFile
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.InsertDriveFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.db.DownloadCategory
import com.example.data.db.DownloadStatus
import com.example.data.db.DownloadTaskEntity
import com.example.data.settings.UserSettings
import com.example.download.AuthorizedMediaPreset
import com.example.download.FileCategorizer
import com.example.localization.LocalAppStrings
import com.example.ui.theme.EmeraldSpeed

@Composable
fun HomeScreen(
    urlInput: String,
    onUrlChange: (String) -> Unit,
    clipboardSuggestion: String?,
    onDismissClipboard: () -> Unit,
    onGrabClipboard: () -> Unit,
    onStartDownload: (url: String, delayMinutes: Int) -> Unit,
    onBatchEnqueue: (multilineUrls: String, delayMinutes: Int) -> Unit,
    onInspectUrl: (String) -> Unit,
    onSelectPreset: (AuthorizedMediaPreset) -> Unit,
    presets: List<AuthorizedMediaPreset>,
    allDownloads: List<DownloadTaskEntity>,
    totalSpeedBps: Long,
    settings: UserSettings,
    onPauseTask: (Long) -> Unit,
    onResumeTask: (Long) -> Unit,
    onPauseAll: () -> Unit,
    onResumeAll: () -> Unit,
    onOpenDownloadsTab: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    var showBatchDialog by remember { mutableStateOf(false) }
    var showScheduleDialog by remember { mutableStateOf(false) }

    val activeTasks = remember(allDownloads) {
        allDownloads.filter { it.status == DownloadStatus.DOWNLOADING || it.status == DownloadStatus.PROBING }
    }
    val queuedCount = remember(allDownloads) {
        allDownloads.count { it.status == DownloadStatus.QUEUED || it.status == DownloadStatus.SCHEDULED }
    }
    val completedCount = remember(allDownloads) {
        allDownloads.count { it.status == DownloadStatus.COMPLETED }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Hero Telemetry Banner
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
            ) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    Image(
                        painter = painterResource(id = R.drawable.img_hero_banner),
                        contentDescription = "Alfa UDM Telemetry Header",
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(188.dp),
                        contentScale = ContentScale.Crop,
                        alpha = 0.38f
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(188.dp)
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        Color.Transparent,
                                        MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.94f)
                                    )
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "ALFA UDM ENGINE",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = FileCategorizer.formatSpeed(totalSpeedBps),
                                    style = MaterialTheme.typography.displaySmall,
                                    color = if (totalSpeedBps > 0) EmeraldSpeed else MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        Icons.Filled.Bolt,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = "${settings.connectionsPerDownload}x Threads",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            TelemetryStatPill(
                                label = strings.activeTransfers,
                                value = activeTasks.size.toString(),
                                modifier = Modifier.weight(1f)
                            )
                            TelemetryStatPill(
                                label = strings.queuedItems,
                                value = queuedCount.toString(),
                                modifier = Modifier.weight(1f)
                            )
                            TelemetryStatPill(
                                label = strings.completedItems,
                                value = completedCount.toString(),
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilledTonalButton(
                                onClick = onPauseAll,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("pause_all_button")
                            ) {
                                Icon(Icons.Filled.Pause, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Pause All")
                            }
                            FilledTonalButton(
                                onClick = onResumeAll,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("resume_all_button")
                            ) {
                                Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Resume All")
                            }
                        }
                    }
                }
            }
        }

        // Clipboard Detected Banner
        item {
            AnimatedVisibility(visible = clipboardSuggestion != null) {
                clipboardSuggestion?.let { detected ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Link detected in clipboard",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                                Text(
                                    text = detected,
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Row {
                                TextButton(onClick = onDismissClipboard) { Text("Ignore") }
                                Button(onClick = {
                                    onUrlChange(detected)
                                    onInspectUrl(detected)
                                    onDismissClipboard()
                                }) {
                                    Text("Grab")
                                }
                            }
                        }
                    }
                }
            }
        }

        // Quick Download & Link Grabber Card
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Quick Link Grabber & Multi-Connection Transfer",
                        style = MaterialTheme.typography.titleMedium
                    )
                    OutlinedTextField(
                        value = urlInput,
                        onValueChange = onUrlChange,
                        placeholder = { Text(strings.pasteUrlHint) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("home_url_input"),
                        trailingIcon = {
                            IconButton(
                                onClick = onGrabClipboard,
                                modifier = Modifier.testTag("clipboard_grab_button")
                            ) {
                                Icon(Icons.Filled.ContentPaste, contentDescription = strings.grabClipboard)
                            }
                        }
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { onStartDownload(urlInput, 0) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("home_download_button")
                        ) {
                            Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(strings.startDownload)
                        }
                        FilledTonalButton(
                            onClick = { onInspectUrl(urlInput) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("home_inspect_button")
                        ) {
                            Icon(Icons.Filled.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(strings.inspectUrl)
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { showBatchDialog = true },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("batch_download_button")
                        ) {
                            Icon(Icons.Filled.PlaylistAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(strings.batchAdd)
                        }
                        OutlinedButton(
                            onClick = { showScheduleDialog = true },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("schedule_download_button")
                        ) {
                            Icon(Icons.Filled.Schedule, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Schedule")
                        }
                    }
                }
            }
        }

        // Active Transfers
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Live Transfers", style = MaterialTheme.typography.titleLarge)
                TextButton(onClick = onOpenDownloadsTab) { Text("View All") }
            }
        }

        if (activeTasks.isEmpty()) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.size(44.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.Filled.Speed,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        Column {
                            Text("No active downloads running", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Paste a direct link or tap an authorized open-media sample below to test segmented speeds.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        } else {
            items(activeTasks, key = { it.id }) { task ->
                val progress = if (task.totalBytes > 0) {
                    (task.downloadedBytes.toFloat() / task.totalBytes.toFloat()).coerceIn(0f, 1f)
                } else 0f
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = task.fileName,
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = {
                                    if (task.status == DownloadStatus.DOWNLOADING) onPauseTask(task.id)
                                    else onResumeTask(task.id)
                                }
                            ) {
                                Icon(
                                    if (task.status == DownloadStatus.DOWNLOADING) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                    contentDescription = "Toggle Pause/Resume"
                                )
                            }
                        }
                        if (task.totalBytes > 0) {
                            LinearProgressIndicator(
                                progress = { progress },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(7.dp)
                                    .clip(RoundedCornerShape(4.dp))
                            )
                        } else {
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "${FileCategorizer.formatBytes(task.downloadedBytes)} / ${FileCategorizer.formatBytes(task.totalBytes)}",
                                style = MaterialTheme.typography.labelSmall
                            )
                            Text(
                                text = "${FileCategorizer.formatSpeed(task.speedBytesPerSec)} • ${task.connections}x • ETA ${
                                    FileCategorizer.formatEta(
                                        (task.totalBytes - task.downloadedBytes).coerceAtLeast(0L),
                                        task.speedBytesPerSec
                                    )
                                }",
                                style = MaterialTheme.typography.labelSmall,
                                color = EmeraldSpeed
                            )
                        }
                    }
                }
            }
        }

        // Category Summary Grid
        item {
            Text("Library Categories", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(DownloadCategory.entries) { category ->
                    val count = allDownloads.count { it.category == category }
                    val size = allDownloads.filter { it.category == category }.sumOf { it.downloadedBytes.coerceAtLeast(0L) }
                    CategorySummaryCard(category = category, count = count, totalBytes = size, onClick = onOpenDownloadsTab)
                }
            }
        }

        // Authorized Open Media Quick Presets
        item {
            Text("Authorized Open Media (1-Tap Test)", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(4.dp))
            Text(
                "Creative Commons & open test streams ready for multi-connection download & Media3 playback.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                items(presets) { preset ->
                    Card(
                        modifier = Modifier
                            .width(240.dp)
                            .clickable { onSelectPreset(preset) }
                            .testTag("preset_card_${preset.title.take(10)}"),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
                    ) {
                        Column {
                            AsyncImage(
                                model = preset.thumbnailUrl,
                                contentDescription = preset.title,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(118.dp),
                                contentScale = ContentScale.Crop
                            )
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = preset.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${preset.channel} • ${FileCategorizer.formatDuration(preset.durationSeconds)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showBatchDialog) {
        var batchText by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showBatchDialog = false },
            title = { Text("Batch Download URLs") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Paste multiple HTTP/HTTPS URLs (one per line) to add them to the managed queue.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = batchText,
                        onValueChange = { batchText = it },
                        minLines = 5,
                        maxLines = 8,
                        placeholder = { Text("https://example.com/file1.mp4\nhttps://example.com/file2.mp3") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    onBatchEnqueue(batchText, 0)
                    showBatchDialog = false
                }) {
                    Text("Enqueue All")
                }
            },
            dismissButton = {
                TextButton(onClick = { showBatchDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showScheduleDialog) {
        var selectedMinutes by remember { mutableIntStateOf(5) }
        AlertDialog(
            onDismissRequest = { showScheduleDialog = false },
            title = { Text("Schedule Download") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Delay starting '${urlInput.ifBlank { "current URL" }}' by:")
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(1, 5, 15, 60).forEach { mins ->
                            AssistChip(
                                onClick = { selectedMinutes = mins },
                                label = { Text("${mins}m") }
                            )
                        }
                    }
                    Text("Selected delay: $selectedMinutes minute(s)", style = MaterialTheme.typography.labelMedium)
                }
            },
            confirmButton = {
                Button(onClick = {
                    onStartDownload(urlInput, selectedMinutes)
                    showScheduleDialog = false
                }) {
                    Text("Schedule")
                }
            },
            dismissButton = {
                TextButton(onClick = { showScheduleDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun TelemetryStatPill(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f)
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
            Text(text = label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(text = value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun CategorySummaryCard(
    category: DownloadCategory,
    count: Int,
    totalBytes: Long,
    onClick: () -> Unit
) {
    val icon = when (category) {
        DownloadCategory.VIDEO -> Icons.Filled.VideoFile
        DownloadCategory.AUDIO -> Icons.Filled.LibraryMusic
        DownloadCategory.DOCUMENT -> Icons.Outlined.Description
        DownloadCategory.ARCHIVE -> Icons.Filled.FolderZip
        DownloadCategory.OTHER -> Icons.Outlined.InsertDriveFile
    }
    Card(
        modifier = Modifier
            .width(136.dp)
            .clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(icon, contentDescription = category.name, tint = MaterialTheme.colorScheme.primary)
            Text(
                text = category.name.lowercase().replaceFirstChar { it.uppercase() },
                style = MaterialTheme.typography.titleSmall
            )
            Text(
                text = "$count files • ${FileCategorizer.formatBytes(totalBytes)}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
