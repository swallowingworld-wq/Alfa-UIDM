package com.example.ui

import android.app.Application
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.AiStreamEvent
import com.example.ai.AiSubtitleRepository
import com.example.data.db.AppDatabase
import com.example.data.db.DownloadCategory
import com.example.data.db.DownloadSegmentEntity
import com.example.data.db.DownloadStatus
import com.example.data.db.DownloadTaskEntity
import com.example.data.db.SubtitleFileEntity
import com.example.data.settings.SettingsRepository
import com.example.data.settings.StorageLocationType
import com.example.data.settings.UserSettings
import com.example.download.AudioTrackOption
import com.example.download.AuthorizedMediaPreset
import com.example.download.DownloadEngine
import com.example.download.FileCategorizer
import com.example.download.MediaInspectionResult
import com.example.download.MediaProbeService
import com.example.download.SubtitleTrackOption
import com.example.download.VideoStreamVariant
import com.example.media.MediaTools
import com.example.media.StorageVolumeInfo
import com.example.player.PlayerController
import com.example.player.PlayerUiState
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

sealed interface ProbeUiState {
    data object Idle : ProbeUiState
    data object Loading : ProbeUiState
    data class Success(val result: MediaInspectionResult) : ProbeUiState
    data class Error(val message: String) : ProbeUiState
}

sealed interface AiTaskUiState {
    data object Idle : AiTaskUiState
    data object Loading : AiTaskUiState
    data class Streaming(val text: String) : AiTaskUiState
    data class Success(val text: String) : AiTaskUiState
    data class Error(val message: String) : AiTaskUiState
}

class AlfaUdmViewModel(application: Application) : AndroidViewModel(application) {
    private val db = AppDatabase.getInstance(application)
    private val dao = db.downloadDao()
    val settingsRepo = SettingsRepository(application)
    private val downloadEngine = DownloadEngine(application, dao, settingsRepo)
    private val mediaProbe = MediaProbeService()
    private val aiRepo = AiSubtitleRepository()
    val playerController = PlayerController(application, dao)

    val settings: StateFlow<UserSettings> = settingsRepo.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UserSettings())

    val allDownloads: StateFlow<List<DownloadTaskEntity>> = dao.observeAllTasks()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val queueDownloads: StateFlow<List<DownloadTaskEntity>> = dao.observeQueueTasks()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val completedDownloads: StateFlow<List<DownloadTaskEntity>> = dao.observeCompletedTasks()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val savedSubtitles: StateFlow<List<SubtitleFileEntity>> = dao.observeAllSubtitles()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val totalSpeedBps: StateFlow<Long> = downloadEngine.totalSpeedBps
    val playerState: StateFlow<PlayerUiState> = playerController.state

    private val _urlInput = MutableStateFlow("")
    val urlInput: StateFlow<String> = _urlInput.asStateFlow()

    private val _probeState = MutableStateFlow<ProbeUiState>(ProbeUiState.Idle)
    val probeState: StateFlow<ProbeUiState> = _probeState.asStateFlow()

    private val _aiState = MutableStateFlow<AiTaskUiState>(AiTaskUiState.Idle)
    val aiState: StateFlow<AiTaskUiState> = _aiState.asStateFlow()

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    private val _clipboardDetectedUrl = MutableStateFlow<String?>(null)
    val clipboardDetectedUrl: StateFlow<String?> = _clipboardDetectedUrl.asStateFlow()

    private val _isExtractingAudio = MutableStateFlow(false)
    val isExtractingAudio: StateFlow<Boolean> = _isExtractingAudio.asStateFlow()

    private val _storageVolumes = MutableStateFlow(MediaTools.inspectStorageVolumes(application))
    val storageVolumes: StateFlow<StorageVolumeInfo> = _storageVolumes.asStateFlow()

    private var aiJob: Job? = null

    val authorizedPresets: List<AuthorizedMediaPreset> = mediaProbe.authorizedOpenPresets

    init {
        viewModelScope.launch {
            downloadEngine.statusBanner.collect { msg ->
                if (!msg.isNullOrBlank()) {
                    _snackbarMessage.value = msg
                    downloadEngine.clearBanner()
                }
            }
        }
    }

    fun consumeSnackbar() {
        _snackbarMessage.value = null
    }

    fun updateUrlInput(url: String) {
        _urlInput.value = url
    }

    fun handleIncomingSharedText(text: String?) {
        val found = FileCategorizer.extractFirstHttpUrl(text) ?: return
        _urlInput.value = found
        _snackbarMessage.value = "Captured shared link: ${found.take(48)}..."
        inspectMediaUrl(found)
    }

    fun checkClipboardForUrl(forcePopulate: Boolean = false) {
        viewModelScope.launch {
            val enabled = settings.value.clipboardMonitorEnabled
            if (!enabled && !forcePopulate) return@launch
            val cm = getApplication<Application>().getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            val clipText = cm?.primaryClip?.getItemAt(0)?.coerceToText(getApplication())?.toString()
            val url = FileCategorizer.extractFirstHttpUrl(clipText)
            if (url != null) {
                _clipboardDetectedUrl.value = url
                if (forcePopulate) {
                    _urlInput.value = url
                    _snackbarMessage.value = "Grabbed URL from clipboard"
                }
            } else if (forcePopulate) {
                _snackbarMessage.value = "No HTTP/HTTPS link found in clipboard"
            }
        }
    }

    fun dismissClipboardSuggestion() {
        _clipboardDetectedUrl.value = null
    }

    fun startDirectDownload(
        url: String = _urlInput.value,
        title: String? = null,
        fileName: String? = null,
        thumbnailUrl: String? = null,
        channelName: String? = null,
        durationSeconds: Int = 0,
        resolution: String? = null,
        audioTrackLabel: String? = null,
        subtitleLabel: String? = null,
        delayMinutes: Int = 0,
        allowDuplicate: Boolean = false
    ) {
        if (url.isBlank()) {
            _snackbarMessage.value = "Please enter a download URL first."
            return
        }
        viewModelScope.launch {
            val scheduledAt = if (delayMinutes > 0) {
                System.currentTimeMillis() + delayMinutes * 60_000L
            } else null

            val result = downloadEngine.enqueueDownload(
                rawUrl = url,
                preferredTitle = title,
                preferredFileName = fileName,
                thumbnailUrl = thumbnailUrl,
                channelName = channelName,
                durationSeconds = durationSeconds,
                resolution = resolution,
                audioTrackLabel = audioTrackLabel,
                subtitleLabel = subtitleLabel,
                scheduledAt = scheduledAt,
                allowDuplicate = allowDuplicate
            )
            result.onFailure { err ->
                _snackbarMessage.value = err.message ?: "Unable to start download."
            }
        }
    }

    fun enqueueBatchUrls(rawMultilineUrls: String, delayMinutes: Int = 0) {
        val urls = FileCategorizer.extractAllHttpUrls(rawMultilineUrls)
        if (urls.isEmpty()) {
            _snackbarMessage.value = "No valid HTTP/HTTPS URLs found in batch input."
            return
        }
        viewModelScope.launch {
            var added = 0
            val scheduledAt = if (delayMinutes > 0) {
                System.currentTimeMillis() + delayMinutes * 60_000L
            } else null
            for (u in urls) {
                val res = downloadEngine.enqueueDownload(rawUrl = u, scheduledAt = scheduledAt)
                if (res.isSuccess) added++
            }
            _snackbarMessage.value = "Added $added of ${urls.size} batch downloads to queue."
        }
    }

    fun inspectMediaUrl(rawUrl: String = _urlInput.value) {
        val url = rawUrl.trim()
        if (url.isBlank()) {
            _probeState.value = ProbeUiState.Error("Enter a media URL to inspect.")
            return
        }
        _urlInput.value = url
        viewModelScope.launch {
            _probeState.value = ProbeUiState.Loading
            val res = mediaProbe.inspectUrl(url)
            _probeState.value = res.fold(
                onSuccess = { ProbeUiState.Success(it) },
                onFailure = { ProbeUiState.Error(it.localizedMessage ?: "Inspection failed.") }
            )
        }
    }

    fun loadAuthorizedPreset(preset: AuthorizedMediaPreset) {
        _urlInput.value = preset.url
        viewModelScope.launch {
            _probeState.value = ProbeUiState.Loading
            val res = mediaProbe.inspectUrl(preset.url)
            _probeState.value = res.fold(
                onSuccess = { inspected ->
                    ProbeUiState.Success(
                        inspected.copy(
                            title = preset.title,
                            channelName = preset.channel,
                            thumbnailUrl = preset.thumbnailUrl,
                            durationSeconds = preset.durationSeconds
                        )
                    )
                },
                onFailure = { ProbeUiState.Error(it.localizedMessage ?: "Failed to probe preset.") }
            )
        }
    }

    fun downloadVideoVariant(info: MediaInspectionResult, variant: VideoStreamVariant, formatOverride: String) {
        val ext = if (variant.formatLabel.equals("HLS", true)) "m3u8" else formatOverride.lowercase()
        val safeTitle = FileCategorizer.sanitizeFileName(info.title)
        val fileName = "${safeTitle}_${variant.resolutionLabel}.$ext"
        startDirectDownload(
            url = variant.url,
            title = "${info.title} (${variant.resolutionLabel})",
            fileName = fileName,
            thumbnailUrl = info.thumbnailUrl,
            channelName = info.channelName,
            durationSeconds = info.durationSeconds,
            resolution = variant.resolutionLabel
        )
    }

    fun downloadAudioTrack(info: MediaInspectionResult, track: AudioTrackOption, targetFormat: String) {
        val safeTitle = FileCategorizer.sanitizeFileName(info.title)
        val ext = if (track.url.endsWith(".m3u8", true)) "m3u8" else targetFormat.lowercase()
        val fileName = "${safeTitle}_audio_${track.languageCode}.$ext"
        startDirectDownload(
            url = track.url,
            title = "${info.title} - ${track.label}",
            fileName = fileName,
            thumbnailUrl = info.thumbnailUrl,
            channelName = info.channelName,
            durationSeconds = info.durationSeconds,
            audioTrackLabel = track.label
        )
    }

    fun downloadSubtitleTrack(info: MediaInspectionResult, sub: SubtitleTrackOption) {
        val safeTitle = FileCategorizer.sanitizeFileName(info.title)
        val fileName = "${safeTitle}_${sub.languageCode}.${sub.format.lowercase()}"
        startDirectDownload(
            url = sub.url,
            title = "${info.title} (${sub.label})",
            fileName = fileName,
            channelName = info.channelName,
            subtitleLabel = sub.label
        )
    }

    fun pauseDownload(taskId: Long) = viewModelScope.launch { downloadEngine.pauseDownload(taskId) }
    fun resumeDownload(taskId: Long) = viewModelScope.launch { downloadEngine.resumeDownload(taskId) }
    fun retryDownload(taskId: Long) = viewModelScope.launch { downloadEngine.retryDownload(taskId) }
    fun deleteDownload(taskId: Long) = viewModelScope.launch { downloadEngine.deleteDownload(taskId, true) }
    fun boostPriority(taskId: Long) = viewModelScope.launch { downloadEngine.boostPriority(taskId) }
    fun pauseAll() = viewModelScope.launch { downloadEngine.pauseAll() }
    fun resumeAll() = viewModelScope.launch { downloadEngine.resumeAll() }
    fun clearCompletedHistory() = viewModelScope.launch { dao.clearCompletedHistory() }

    fun observeSegments(taskId: Long): Flow<List<DownloadSegmentEntity>> = dao.observeSegmentsForTask(taskId)

    fun exportToPublicDownloads(task: DownloadTaskEntity) {
        viewModelScope.launch {
            val file = File(task.localPath)
            val res = MediaTools.exportToPublicDownloads(getApplication(), file, task.mimeType)
            _snackbarMessage.value = res.getOrElse { it.message ?: "Export failed." }
        }
    }

    fun openExternal(task: DownloadTaskEntity) {
        MediaTools.openFileWithExternalApp(getApplication(), File(task.localPath), task.mimeType)
    }

    fun shareTask(task: DownloadTaskEntity) {
        MediaTools.shareFile(getApplication(), File(task.localPath), task.mimeType)
    }

    fun shareLinkUrl(title: String, url: String) {
        MediaTools.shareText(getApplication(), title, url)
    }

    fun copyLinkToClipboard(url: String) {
        MediaTools.copyToClipboard(getApplication(), "Alfa UDM Link", url)
        _snackbarMessage.value = "Copied link to clipboard"
    }

    fun shareTaskDetails(task: DownloadTaskEntity) {
        val details = buildString {
            appendLine("File: ${task.fileName}")
            appendLine("Size: ${FileCategorizer.formatBytes(task.totalBytes)}")
            appendLine("Category: ${task.category.name}")
            appendLine("URL: ${task.url}")
            if (!task.sha256.isNullOrBlank()) {
                appendLine("SHA-256: ${task.sha256}")
            }
        }.trim()
        MediaTools.shareText(getApplication(), task.title, details)
    }

    fun shareTransferToWindowsPc(task: DownloadTaskEntity?, url: String, title: String) {
        MediaTools.shareTransferBundleToWindowsPc(
            context = getApplication(),
            task = task,
            url = url,
            title = title,
            settings = settings.value
        )
    }

    fun shareSubtitleContent(title: String, format: String, content: String) {
        val cacheFile = File(getApplication<Application>().cacheDir, "${FileCategorizer.sanitizeFileName(title)}.${format.lowercase()}")
        runCatching { cacheFile.writeText(content) }
        MediaTools.shareFile(getApplication(), cacheFile, "text/plain")
    }

    fun playTaskInIntegratedPlayer(task: DownloadTaskEntity) {
        val mediaPlaylist = allDownloads.value.filter {
            it.status == DownloadStatus.COMPLETED &&
                (it.category == DownloadCategory.VIDEO || it.category == DownloadCategory.AUDIO)
        }
        playerController.playTask(task, mediaPlaylist)
    }

    fun extractAudioFromVideoTask(task: DownloadTaskEntity) {
        viewModelScope.launch {
            _isExtractingAudio.value = true
            val input = File(task.localPath)
            val outputDir = input.parentFile ?: getApplication<Application>().filesDir
            val outName = "${input.nameWithoutExtension}_extracted.m4a"
            val outputFile = File(outputDir, outName)
            val result = MediaTools.extractAudioToM4a(input, outputFile)
            result.onSuccess { file ->
                dao.insertTask(
                    DownloadTaskEntity(
                        url = task.url,
                        title = "${task.title} (Extracted Audio)",
                        fileName = file.name,
                        localPath = file.absolutePath,
                        mimeType = "audio/mp4",
                        category = DownloadCategory.AUDIO,
                        totalBytes = file.length(),
                        downloadedBytes = file.length(),
                        status = DownloadStatus.COMPLETED,
                        connections = 1,
                        channelName = task.channelName
                    )
                )
                _snackbarMessage.value = "Audio extracted to ${file.name}"
            }.onFailure { err ->
                _snackbarMessage.value = err.message ?: "Audio extraction failed"
            }
            _isExtractingAudio.value = false
        }
    }

    // --- Firebase AI Logic Subtitles & Audio Scripts ---
    fun generateAiSubtitles(mediaTitle: String, languageName: String, format: String, notes: String) {
        aiJob?.cancel()
        aiJob = viewModelScope.launch {
            aiRepo.generateSubtitlesStream(mediaTitle, languageName, format, notes).collect { event ->
                when (event) {
                    AiStreamEvent.Loading -> _aiState.value = AiTaskUiState.Loading
                    is AiStreamEvent.Chunk -> _aiState.value = AiTaskUiState.Streaming(event.accumulatedText)
                    is AiStreamEvent.Completed -> _aiState.value = AiTaskUiState.Success(event.finalText)
                    is AiStreamEvent.Error -> _aiState.value = AiTaskUiState.Error(event.message)
                }
            }
        }
    }

    fun translateAiSubtitles(content: String, targetLanguage: String, format: String) {
        aiJob?.cancel()
        aiJob = viewModelScope.launch {
            aiRepo.translateSubtitlesStream(content, targetLanguage, format).collect { event ->
                when (event) {
                    AiStreamEvent.Loading -> _aiState.value = AiTaskUiState.Loading
                    is AiStreamEvent.Chunk -> _aiState.value = AiTaskUiState.Streaming(event.accumulatedText)
                    is AiStreamEvent.Completed -> _aiState.value = AiTaskUiState.Success(event.finalText)
                    is AiStreamEvent.Error -> _aiState.value = AiTaskUiState.Error(event.message)
                }
            }
        }
    }

    fun generateAiAudioScript(mediaTitle: String, targetLanguage: String, contextNotes: String) {
        aiJob?.cancel()
        aiJob = viewModelScope.launch {
            aiRepo.generateAudioTrackScriptStream(mediaTitle, targetLanguage, contextNotes).collect { event ->
                when (event) {
                    AiStreamEvent.Loading -> _aiState.value = AiTaskUiState.Loading
                    is AiStreamEvent.Chunk -> _aiState.value = AiTaskUiState.Streaming(event.accumulatedText)
                    is AiStreamEvent.Completed -> _aiState.value = AiTaskUiState.Success(event.finalText)
                    is AiStreamEvent.Error -> _aiState.value = AiTaskUiState.Error(event.message)
                }
            }
        }
    }

    fun saveSubtitleToLibrary(title: String, languageCode: String, format: String, content: String, offsetMs: Long, isAi: Boolean) {
        viewModelScope.launch {
            dao.insertSubtitle(
                SubtitleFileEntity(
                    title = title.ifBlank { "Subtitle_${System.currentTimeMillis()}" },
                    languageCode = languageCode,
                    format = format,
                    content = content,
                    offsetMs = offsetMs,
                    isAiGenerated = isAi
                )
            )
            // Also write file to local storage so user can export/share
            val dir = File(getApplication<Application>().getExternalFilesDir(null), "Subtitles").apply { mkdirs() }
            val safe = FileCategorizer.sanitizeFileName(title.ifBlank { "subtitle" })
            val file = File(dir, "$safe.${format.lowercase()}")
            runCatching { file.writeText(content) }
            _snackbarMessage.value = "Saved subtitle '${file.name}'"
        }
    }

    fun deleteSubtitle(id: Long) {
        viewModelScope.launch { dao.deleteSubtitleById(id) }
    }

    // --- Settings mutators ---
    fun setThemeMode(mode: ThemeMode) = viewModelScope.launch { settingsRepo.updateThemeMode(mode) }
    fun setCountry(code: String) = viewModelScope.launch { settingsRepo.updateCountry(code) }
    fun setLanguage(code: String) = viewModelScope.launch { settingsRepo.updateLanguage(code) }
    fun setAutoDetectLanguage(enabled: Boolean) = viewModelScope.launch { settingsRepo.setAutoDetectLanguage(enabled) }
    fun setLayoutDirectionMode(mode: String) = viewModelScope.launch { settingsRepo.setLayoutDirectionOverride(mode) }
    fun setDownloadDir(dir: String) = viewModelScope.launch { settingsRepo.updateDownloadDirectory(dir) }

    fun refreshStorageVolumes() {
        _storageVolumes.value = MediaTools.inspectStorageVolumes(getApplication())
    }

    fun setStorageLocationType(type: StorageLocationType) = viewModelScope.launch {
        settingsRepo.updateStorageLocationType(type)
        refreshStorageVolumes()
    }

    fun setCustomDownloadFolder(treeUri: Uri) = viewModelScope.launch {
        val app = getApplication<Application>()
        runCatching {
            val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            app.contentResolver.takePersistableUriPermission(treeUri, flags)
        }
        val label = MediaTools.extractReadableFolderLabel(treeUri)
        settingsRepo.updateCustomDownloadFolder(treeUri.toString(), label)
        _snackbarMessage.value = "Download folder updated: $label"
    }

    fun resetCustomDownloadFolder() = viewModelScope.launch {
        settingsRepo.clearCustomDownloadFolder()
        _snackbarMessage.value = "Reset to default Mobile Storage folder"
    }

    fun clearAppCache() = viewModelScope.launch {
        val freed = MediaTools.clearAppCache(getApplication())
        refreshStorageVolumes()
        _snackbarMessage.value = "Cleared ${FileCategorizer.formatBytes(freed)} cache"
    }

    fun setWindowsPcDisk(disk: String) = viewModelScope.launch {
        settingsRepo.updateWindowsPcDisk(disk)
        _snackbarMessage.value = "Windows PC disk set to $disk"
    }

    fun setWindowsPcDownloadFolder(folder: String) = viewModelScope.launch {
        settingsRepo.updateWindowsPcDownloadFolder(folder)
        _snackbarMessage.value = "Windows PC download folder updated"
    }

    fun exportAndShareWindowsPcProfile() {
        MediaTools.exportAndShareWindowsPcProfile(getApplication(), settings.value)
    }

    fun setDefaultVideoQuality(q: String) = viewModelScope.launch { settingsRepo.updateDefaultVideoQuality(q) }
    fun setDefaultAudioFormat(fmt: String) = viewModelScope.launch { settingsRepo.updateDefaultAudioFormat(fmt) }
    fun setDefaultSubtitleLang(lang: String) = viewModelScope.launch { settingsRepo.updateDefaultSubtitleLanguage(lang) }
    fun setMaxSimultaneous(count: Int) = viewModelScope.launch { settingsRepo.updateMaxSimultaneous(count) }
    fun setConnectionsPerDownload(count: Int) = viewModelScope.launch { settingsRepo.updateConnectionsPerDownload(count) }
    fun setBandwidthLimitKbps(kbps: Int) = viewModelScope.launch { settingsRepo.updateBandwidthLimitKbps(kbps) }
    fun setClipboardMonitor(enabled: Boolean) = viewModelScope.launch { settingsRepo.setClipboardMonitor(enabled) }
    fun setBrowserIntegration(enabled: Boolean) = viewModelScope.launch { settingsRepo.setBrowserIntegration(enabled) }
    fun setNotifications(enabled: Boolean) = viewModelScope.launch { settingsRepo.setNotifications(enabled) }
    fun setAutoCategorize(enabled: Boolean) = viewModelScope.launch { settingsRepo.setAutoCategorize(enabled) }
    fun setDuplicateDetection(enabled: Boolean) = viewModelScope.launch { settingsRepo.setDuplicateDetection(enabled) }
    fun setAutoRetry(enabled: Boolean) = viewModelScope.launch { settingsRepo.setAutoRetry(enabled) }
    fun setHttpsOnly(enabled: Boolean) = viewModelScope.launch { settingsRepo.setHttpsOnly(enabled) }
    fun setAutoUpdates(enabled: Boolean) = viewModelScope.launch { settingsRepo.setAutoUpdates(enabled) }
    fun setPrivacyRedact(enabled: Boolean) = viewModelScope.launch { settingsRepo.setPrivacyRedact(enabled) }

    override fun onCleared() {
        super.onCleared()
        playerController.release()
    }
}
