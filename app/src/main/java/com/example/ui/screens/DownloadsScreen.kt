package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DownloadDone
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SaveAlt
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.db.DownloadCategory
import com.example.data.db.DownloadSegmentEntity
import com.example.data.db.DownloadStatus
import com.example.data.db.DownloadTaskEntity
import com.example.download.FileCategorizer
import com.example.localization.LocalAppStrings
import com.example.ui.components.ShareOptionsSheet
import com.example.ui.components.ShareTargetPayload
import com.example.ui.theme.AmberQueue
import com.example.ui.theme.CoralError
import com.example.ui.theme.EmeraldSpeed
import kotlinx.coroutines.flow.Flow
import java.text.DateFormat
import java.util.Date

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DownloadsScreen(
    allDownloads: List<DownloadTaskEntity>,
    queueDownloads: List<DownloadTaskEntity>,
    completedDownloads: List<DownloadTaskEntity>,
    observeSegments: (Long) -> Flow<List<DownloadSegmentEntity>>,
    onPause: (Long) -> Unit,
    onResume: (Long) -> Unit,
    onRetry: (Long) -> Unit,
    onDelete: (Long) -> Unit,
    onBoostPriority: (Long) -> Unit,
    onPlay: (DownloadTaskEntity) -> Unit,
    onExport: (DownloadTaskEntity) -> Unit,
    onShare: (DownloadTaskEntity) -> Unit,
    onShareUrl: (DownloadTaskEntity) -> Unit,
    onShareDetails: (DownloadTaskEntity) -> Unit,
    onCopyUrl: (DownloadTaskEntity) -> Unit,
    onSendToWindowsPc: (DownloadTaskEntity) -> Unit,
    windowsTargetPath: String,
    onOpenExternal: (DownloadTaskEntity) -> Unit,
    onClearHistory: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    var selectedTab by remember { mutableIntStateOf(0) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf<DownloadCategory?>(null) }
    var shareSheetTask by remember { mutableStateOf<DownloadTaskEntity?>(null) }

    val baseList = when (selectedTab) {
        1 -> queueDownloads
        2 -> completedDownloads
        else -> allDownloads
    }

    val filtered = remember(baseList, searchQuery, selectedCategory) {
        baseList.filter { task ->
            val matchesCat = selectedCategory == null || task.category == selectedCategory
            val q = searchQuery.trim().lowercase()
            val matchesSearch = q.isEmpty() ||
                task.fileName.lowercase().contains(q) ||
                task.title.lowercase().contains(q) ||
                task.url.lowercase().contains(q)
            matchesCat && matchesSearch
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        SecondaryTabRow(selectedTabIndex = selectedTab) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                text = { Text("${strings.allDownloads} (${allDownloads.size})") }
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                text = { Text("${strings.queueTab} (${queueDownloads.size})") }
            )
            Tab(
                selected = selectedTab == 2,
                onClick = { selectedTab = 2 },
                text = { Text("${strings.historyTab} (${completedDownloads.size})") }
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text(strings.searchHint) },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("downloads_search_input")
            )

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = selectedCategory == null,
                        onClick = { selectedCategory = null },
                        label = { Text("All Types") }
                    )
                }
                items(DownloadCategory.entries) { cat ->
                    FilterChip(
                        selected = selectedCategory == cat,
                        onClick = { selectedCategory = if (selectedCategory == cat) null else cat },
                        label = { Text(cat.name.lowercase().replaceFirstChar { it.uppercase() }) }
                    )
                }
            }

            if (selectedTab == 2 && completedDownloads.isNotEmpty()) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onClearHistory) {
                        Text("Clear History")
                    }
                }
            }
        }

        if (filtered.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    Icons.Filled.DownloadDone,
                    contentDescription = null,
                    modifier = Modifier.size(56.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(12.dp))
                Text("No downloads match this view", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Add links from Home or the Media Downloader tab.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(filtered, key = { it.id }) { task ->
                    DownloadItemCard(
                        task = task,
                        isQueueTab = selectedTab == 1,
                        observeSegments = observeSegments,
                        onPause = { onPause(task.id) },
                        onResume = { onResume(task.id) },
                        onRetry = { onRetry(task.id) },
                        onDelete = { onDelete(task.id) },
                        onBoostPriority = { onBoostPriority(task.id) },
                        onPlay = { onPlay(task) },
                        onExport = { onExport(task) },
                        onShareOptions = { shareSheetTask = task },
                        onOpenExternal = { onOpenExternal(task) }
                    )
                }
            }
        }
    }

    shareSheetTask?.let { task ->
        ShareOptionsSheet(
            payload = ShareTargetPayload(
                title = task.fileName,
                url = task.url,
                subtitle = "${FileCategorizer.formatBytes(task.totalBytes)} • ${task.status.name}",
                hasLocalFile = task.status == DownloadStatus.COMPLETED,
                windowsTargetPath = windowsTargetPath
            ),
            onDismiss = { shareSheetTask = null },
            onShareFile = { onShare(task) },
            onShareUrl = { onShareUrl(task) },
            onShareMetadata = { onShareDetails(task) },
            onCopyUrl = { onCopyUrl(task) },
            onExportDownloads = { onExport(task) },
            onOpenExternal = { onOpenExternal(task) },
            onSendToWindowsPc = { onSendToWindowsPc(task) }
        )
    }
}

@Composable
private fun DownloadItemCard(
    task: DownloadTaskEntity,
    isQueueTab: Boolean,
    observeSegments: (Long) -> Flow<List<DownloadSegmentEntity>>,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onRetry: () -> Unit,
    onDelete: () -> Unit,
    onBoostPriority: () -> Unit,
    onPlay: () -> Unit,
    onExport: () -> Unit,
    onShareOptions: () -> Unit,
    onOpenExternal: () -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val segments by observeSegments(task.id).collectAsStateWithLifecycle(initialValue = emptyList())

    val statusColor = when (task.status) {
        DownloadStatus.DOWNLOADING -> EmeraldSpeed
        DownloadStatus.COMPLETED -> MaterialTheme.colorScheme.primary
        DownloadStatus.FAILED -> CoralError
        DownloadStatus.PAUSED, DownloadStatus.SCHEDULED -> AmberQueue
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    val progress = if (task.totalBytes > 0) {
        (task.downloadedBytes.toFloat() / task.totalBytes.toFloat()).coerceIn(0f, 1f)
    } else if (task.status == DownloadStatus.COMPLETED) 1f else 0f

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("download_item_${task.id}"),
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
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = task.fileName,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${task.category.name} • ${task.connections}x connections" +
                            (task.resolution?.let { " • $it" } ?: ""),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = statusColor.copy(alpha = 0.16f)
                ) {
                    Text(
                        text = task.status.name,
                        style = MaterialTheme.typography.labelSmall,
                        color = statusColor,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            if (task.status != DownloadStatus.COMPLETED) {
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp))
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "${FileCategorizer.formatBytes(task.downloadedBytes)} / ${FileCategorizer.formatBytes(task.totalBytes)}",
                    style = MaterialTheme.typography.labelSmall
                )
                if (task.status == DownloadStatus.DOWNLOADING) {
                    Text(
                        text = "${FileCategorizer.formatSpeed(task.speedBytesPerSec)} • ETA ${
                            FileCategorizer.formatEta(
                                (task.totalBytes - task.downloadedBytes).coerceAtLeast(0L),
                                task.speedBytesPerSec
                            )
                        }",
                        style = MaterialTheme.typography.labelSmall,
                        color = EmeraldSpeed
                    )
                } else if (task.status == DownloadStatus.SCHEDULED && task.scheduledAt != null) {
                    Text(
                        text = "Starts ${DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(task.scheduledAt))}",
                        style = MaterialTheme.typography.labelSmall,
                        color = AmberQueue
                    )
                } else if (!task.sha256.isNullOrBlank()) {
                    Text(
                        text = "SHA256: ${task.sha256}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (!task.errorMessage.isNullOrBlank()) {
                Text(
                    text = task.errorMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = CoralError
                )
            }

            // Action Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    when (task.status) {
                        DownloadStatus.DOWNLOADING, DownloadStatus.PROBING, DownloadStatus.QUEUED -> {
                            TextButton(onClick = onPause) {
                                Icon(Icons.Filled.Pause, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Pause")
                            }
                        }
                        DownloadStatus.PAUSED, DownloadStatus.SCHEDULED -> {
                            TextButton(onClick = onResume) {
                                Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Resume")
                            }
                        }
                        DownloadStatus.FAILED -> {
                            TextButton(onClick = onRetry) {
                                Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Retry")
                            }
                        }
                        DownloadStatus.COMPLETED -> {
                            if (task.category == DownloadCategory.VIDEO || task.category == DownloadCategory.AUDIO) {
                                TextButton(onClick = onPlay) {
                                    Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Play")
                                }
                            } else {
                                TextButton(onClick = onOpenExternal) {
                                    Icon(Icons.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Open")
                                }
                            }
                            IconButton(onClick = onExport) {
                                Icon(Icons.Filled.SaveAlt, contentDescription = "Save to Downloads")
                            }
                        }
                    }

                    if (isQueueTab && task.status != DownloadStatus.COMPLETED) {
                        IconButton(onClick = onBoostPriority) {
                            Icon(Icons.Filled.ArrowUpward, contentDescription = "Boost Queue Priority")
                        }
                    }
                }

                Row {
                    IconButton(
                        onClick = onShareOptions,
                        modifier = Modifier.testTag("download_share_button_${task.id}")
                    ) {
                        Icon(Icons.Filled.Share, contentDescription = "Share Options")
                    }
                    IconButton(onClick = { expanded = !expanded }) {
                        Icon(
                            if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                            contentDescription = "Details"
                        )
                    }
                    IconButton(
                        onClick = onDelete,
                        colors = ButtonDefaults.textButtonColors(contentColor = CoralError).let {
                            androidx.compose.material3.IconButtonDefaults.iconButtonColors(contentColor = CoralError)
                        }
                    ) {
                        Icon(Icons.Filled.Delete, contentDescription = "Delete")
                    }
                }
            }

            AnimatedVisibility(visible = expanded) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "URL: ${task.url}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (segments.isNotEmpty()) {
                        Text(
                            text = "Segments (${segments.size})",
                            style = MaterialTheme.typography.labelMedium
                        )
                        segments.forEach { seg ->
                            val segTotal = (seg.endByte - seg.startByte + 1).coerceAtLeast(1L)
                            val segFrac = (seg.downloadedBytes.toFloat() / segTotal.toFloat()).coerceIn(0f, 1f)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text("#${seg.segmentIndex + 1}", style = MaterialTheme.typography.labelSmall)
                                LinearProgressIndicator(
                                    progress = { segFrac },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(4.dp)
                                )
                                Text(
                                    text = "${(segFrac * 100).toInt()}%",
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
