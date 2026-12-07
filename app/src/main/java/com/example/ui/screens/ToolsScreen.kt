package com.example.ui.screens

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
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Transform
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.db.DownloadCategory
import com.example.data.db.DownloadStatus
import com.example.data.db.DownloadTaskEntity
import com.example.data.db.SubtitleFileEntity
import com.example.localization.LocalizationCatalog
import com.example.media.MediaTools
import com.example.ui.AiTaskUiState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ToolsScreen(
    initialMediaTitle: String,
    aiState: AiTaskUiState,
    savedSubtitles: List<SubtitleFileEntity>,
    completedDownloads: List<DownloadTaskEntity>,
    isExtractingAudio: Boolean,
    onGenerateAiSubtitles: (title: String, language: String, format: String, notes: String) -> Unit,
    onTranslateAiSubtitles: (content: String, targetLanguage: String, format: String) -> Unit,
    onGenerateAiAudioScript: (title: String, targetLanguage: String, notes: String) -> Unit,
    onSaveSubtitle: (title: String, languageCode: String, format: String, content: String, offsetMs: Long, isAi: Boolean) -> Unit,
    onDeleteSubtitle: (Long) -> Unit,
    onShareSubtitle: (title: String, format: String, content: String) -> Unit,
    onExtractAudio: (DownloadTaskEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val subtitleFormats = listOf("SRT", "VTT", "ASS", "SSA", "SUB", "TTML")
    var mediaTitle by remember(initialMediaTitle) { mutableStateOf(initialMediaTitle.ifBlank { "Sample Documentary" }) }
    var notesInput by remember {
        mutableStateOf("Welcome to Alfa UDM. High-speed segmented downloads, multi-track media playback, and subtitle localization.")
    }
    var selectedFormat by remember { mutableStateOf("SRT") }
    var targetLanguage by remember { mutableStateOf(LocalizationCatalog.supportedLanguages.first()) }
    var subtitleEditorText by remember {
        mutableStateOf(
            """
            1
            00:00:01,000 --> 00:00:04,500
            Welcome to Alfa Ultimate Download Manager.

            2
            00:00:05,000 --> 00:00:09,000
            Multi-connection engine and integrated Media3 player active.
            """.trimIndent()
        )
    }
    var syncOffsetMs by remember { mutableLongStateOf(0L) }

    LaunchedEffect(aiState) {
        when (aiState) {
            is AiTaskUiState.Streaming -> subtitleEditorText = aiState.text
            is AiTaskUiState.Success -> subtitleEditorText = aiState.text
            else -> Unit
        }
    }

    val videoTasks = remember(completedDownloads) {
        completedDownloads.filter { it.status == DownloadStatus.COMPLETED && it.category == DownloadCategory.VIDEO }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // AI Subtitle & Audio Track Studio
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("AI Subtitle & Audio Track Studio", style = MaterialTheme.typography.titleLarge)
                    }
                    Text(
                        "Generate timestamped subtitles, translate cues, or prepare AI dubbing scripts powered by Gemini via Firebase AI Logic.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    OutlinedTextField(
                        value = mediaTitle,
                        onValueChange = { mediaTitle = it },
                        label = { Text("Media Title") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = notesInput,
                        onValueChange = { notesInput = it },
                        label = { Text("Transcript / Scene Dialogue Notes") },
                        minLines = 3,
                        maxLines = 5,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ai_subtitle_notes_input")
                    )

                    Text("Subtitle Format", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        subtitleFormats.forEach { fmt ->
                            FilterChip(
                                selected = selectedFormat == fmt,
                                onClick = {
                                    selectedFormat = fmt
                                    subtitleEditorText = MediaTools.convertSubtitleFormat(subtitleEditorText, fmt)
                                },
                                label = { Text(fmt) }
                            )
                        }
                    }

                    Text("Target Language", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        LocalizationCatalog.supportedLanguages.take(12).forEach { lang ->
                            FilterChip(
                                selected = targetLanguage.code == lang.code,
                                onClick = { targetLanguage = lang },
                                label = { Text(lang.englishName) }
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                onGenerateAiSubtitles(mediaTitle, targetLanguage.englishName, selectedFormat, notesInput)
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("ai_generate_subtitles_button")
                        ) {
                            Icon(Icons.Filled.Subtitles, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Generate")
                        }
                        FilledTonalButton(
                            onClick = {
                                onTranslateAiSubtitles(subtitleEditorText, targetLanguage.englishName, selectedFormat)
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("ai_translate_subtitles_button")
                        ) {
                            Icon(Icons.Filled.Language, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Translate")
                        }
                    }

                    OutlinedButton(
                        onClick = {
                            onGenerateAiAudioScript(mediaTitle, targetLanguage.englishName, notesInput)
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Filled.MusicNote, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Generate AI Audio Track Dubbing Script")
                    }

                    if (aiState is AiTaskUiState.Loading) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp))
                            Text("Generating with Gemini...", style = MaterialTheme.typography.bodySmall)
                        }
                    } else if (aiState is AiTaskUiState.Error) {
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
                            Text(
                                text = aiState.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                }
            }
        }

        // Subtitle Preview, Sync & Converter Editor
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Subtitle Preview, Sync & Format Converter", style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(
                        value = subtitleEditorText,
                        onValueChange = { subtitleEditorText = it },
                        minLines = 6,
                        maxLines = 12,
                        modifier = Modifier.fillMaxWidth(),
                        textStyle = MaterialTheme.typography.labelSmall
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = {
                                syncOffsetMs -= 500L
                                subtitleEditorText = MediaTools.shiftSubtitleTimestamps(subtitleEditorText, -500L)
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("-0.5s")
                        }
                        OutlinedButton(
                            onClick = {
                                syncOffsetMs += 500L
                                subtitleEditorText = MediaTools.shiftSubtitleTimestamps(subtitleEditorText, 500L)
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("+0.5s")
                        }
                        Button(
                            onClick = {
                                onSaveSubtitle(
                                    mediaTitle,
                                    targetLanguage.code,
                                    selectedFormat,
                                    subtitleEditorText,
                                    syncOffsetMs,
                                    aiState is AiTaskUiState.Success
                                )
                            },
                            modifier = Modifier
                                .weight(1.2f)
                                .testTag("save_subtitle_button")
                        ) {
                            Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Save")
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Cumulative sync shift: ${syncOffsetMs} ms",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedButton(
                            onClick = { onShareSubtitle(mediaTitle, selectedFormat, subtitleEditorText) },
                            modifier = Modifier.testTag("share_subtitle_button")
                        ) {
                            Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Share Subtitle")
                        }
                    }
                }
            }
        }

        // On-Device Video -> M4A Audio Extractor (File Converter)
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.Transform, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("File Converter (MP4 to M4A Audio)", style = MaterialTheme.typography.titleMedium)
                    }
                    Text(
                        "Uses Android MediaExtractor & MediaMuxer to remux embedded audio from downloaded MP4/MOV videos into standalone M4A audio files.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (isExtractingAudio) {
                        CircularProgressIndicator(modifier = Modifier.size(24.dp))
                    } else if (videoTasks.isEmpty()) {
                        Text(
                            "Download a video file first to extract its audio track.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        videoTasks.forEach { video ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = video.fileName,
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.weight(1f)
                                )
                                FilledTonalButton(onClick = { onExtractAudio(video) }) {
                                    Text("Extract M4A")
                                }
                            }
                        }
                    }
                }
            }
        }

        // Browser Integration & Link Grabbing Guide
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text("Browser Integration (Chrome, Firefox, Edge)", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Alfa UDM is registered as an Android Share Target and Media Link Handler. In Chrome, Firefox, or Microsoft Edge, tap Share -> Alfa UDM to grab links directly into the multi-connection queue or Media Inspector.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Saved Subtitles Library
        if (savedSubtitles.isNotEmpty()) {
            item {
                Text("Saved Subtitles (${savedSubtitles.size})", style = MaterialTheme.typography.titleMedium)
            }
            items(savedSubtitles, key = { it.id }) { sub ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${sub.title}.${sub.format.lowercase()}", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = "Lang: ${sub.languageCode.uppercase()} • Offset: ${sub.offsetMs}ms" +
                                    if (sub.isAiGenerated) " • AI" else "",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Row {
                            FilledTonalButton(onClick = {
                                subtitleEditorText = sub.content
                                selectedFormat = sub.format
                                mediaTitle = sub.title
                            }) {
                                Text("Load")
                            }
                            IconButton(onClick = { onDeleteSubtitle(sub.id) }) {
                                Icon(Icons.Filled.Delete, contentDescription = "Delete Subtitle")
                            }
                        }
                    }
                }
            }
        }
    }
}
