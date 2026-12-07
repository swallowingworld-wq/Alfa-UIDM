package com.example.download

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Environment
import android.util.Log
import com.example.data.db.DownloadCategory
import com.example.data.db.DownloadDao
import com.example.data.db.DownloadSegmentEntity
import com.example.data.db.DownloadStatus
import com.example.data.db.DownloadTaskEntity
import com.example.data.db.SegmentStatus
import com.example.data.settings.SettingsRepository
import com.example.data.settings.StorageLocationType
import com.example.data.settings.UserSettings
import com.example.media.MediaTools
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.RandomAccessFile
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong

private const val TAG = "DownloadEngine"

class DownloadEngine(
    private val context: Context,
    private val dao: DownloadDao,
    private val settingsRepo: SettingsRepository
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private val activeJobs = ConcurrentHashMap<Long, Job>()
    private val activeSpeeds = ConcurrentHashMap<Long, Long>()

    private val _totalSpeedBps = MutableStateFlow(0L)
    val totalSpeedBps: StateFlow<Long> = _totalSpeedBps.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    init {
        startSchedulerLoop()
    }

    fun clearBanner() {
        _statusBanner.value = null
    }

    private fun startSchedulerLoop() {
        scope.launch {
            while (isActive) {
                runCatching {
                    val settings = settingsRepo.settingsFlow.first()
                    val now = System.currentTimeMillis()
                    val pending = dao.getPendingAndScheduledTasks()
                    val currentActive = activeJobs.keys.toList()

                    // Promote scheduled tasks whose time has arrived
                    for (task in pending) {
                        if (task.status == DownloadStatus.SCHEDULED &&
                            task.scheduledAt != null &&
                            task.scheduledAt <= now
                        ) {
                            dao.updateTask(
                                task.copy(
                                    status = DownloadStatus.QUEUED,
                                    scheduledAt = null,
                                    updatedAt = now
                                )
                            )
                        }
                    }

                    val availableSlots = (settings.maxSimultaneousDownloads - currentActive.size).coerceAtLeast(0)
                    if (availableSlots > 0) {
                        val queued = dao.getPendingAndScheduledTasks()
                            .filter { it.status == DownloadStatus.QUEUED && !activeJobs.containsKey(it.id) }
                            .sortedWith(compareByDescending<DownloadTaskEntity> { it.priority }.thenBy { it.createdAt })
                            .take(availableSlots)

                        for (task in queued) {
                            launchDownloadJob(task.id, settings)
                        }
                    }

                    // Aggregate speed
                    val sumSpeed = activeSpeeds.values.sum()
                    _totalSpeedBps.value = sumSpeed

                    if (activeJobs.isEmpty() && settings.notificationsEnabled) {
                        stopForegroundService()
                    }
                }.onFailure {
                    Log.e(TAG, "Scheduler tick error", it)
                }
                delay(1000L)
            }
        }
    }

    suspend fun enqueueDownload(
        rawUrl: String,
        preferredTitle: String? = null,
        preferredFileName: String? = null,
        thumbnailUrl: String? = null,
        channelName: String? = null,
        durationSeconds: Int = 0,
        resolution: String? = null,
        audioTrackLabel: String? = null,
        subtitleLabel: String? = null,
        scheduledAt: Long? = null,
        priority: Int = 0,
        allowDuplicate: Boolean = false
    ): Result<Long> = withContext(Dispatchers.IO) {
        val url = rawUrl.trim()
        val settings = settingsRepo.settingsFlow.first()

        if (!url.startsWith("http://", true) && !url.startsWith("https://", true)) {
            return@withContext Result.failure(IllegalArgumentException("Only HTTP and HTTPS URLs are supported."))
        }
        if (settings.httpsOnlyEnabled && !url.startsWith("https://", true)) {
            return@withContext Result.failure(IllegalStateException("HTTPS-Only security mode is enabled in Settings."))
        }

        if (settings.duplicateDetectionEnabled && !allowDuplicate) {
            val existing = dao.findByUrl(url)
            if (existing != null) {
                return@withContext Result.failure(
                    IllegalStateException("Duplicate detected: '${existing.fileName}' is already in ${existing.status.name.lowercase()}.")
                )
            }
        }

        val inferredName = preferredFileName?.takeIf { it.isNotBlank() }
            ?: FileCategorizer.inferFileName(url)
        val cleanName = ensureUniqueFileName(
            FileCategorizer.sanitizeFileName(inferredName),
            settings,
            FileCategorizer.categorize(inferredName, null)
        )
        val category = FileCategorizer.categorize(cleanName, null)
        val targetFile = resolveTargetFile(cleanName, category, settings)

        val task = DownloadTaskEntity(
            url = url,
            title = preferredTitle?.takeIf { it.isNotBlank() } ?: cleanName.substringBeforeLast('.'),
            fileName = cleanName,
            localPath = targetFile.absolutePath,
            category = category,
            status = if (scheduledAt != null && scheduledAt > System.currentTimeMillis()) {
                DownloadStatus.SCHEDULED
            } else {
                DownloadStatus.QUEUED
            },
            connections = settings.connectionsPerDownload,
            thumbnailUrl = thumbnailUrl,
            channelName = channelName,
            durationSeconds = durationSeconds,
            resolution = resolution,
            audioTrackLabel = audioTrackLabel,
            subtitleLabel = subtitleLabel,
            scheduledAt = scheduledAt,
            priority = priority
        )

        val id = dao.insertTask(task)
        _statusBanner.value = if (task.status == DownloadStatus.SCHEDULED) {
            "Scheduled: ${task.fileName}"
        } else {
            "Queued (${settings.connectionsPerDownload}x connections): ${task.fileName}"
        }
        Result.success(id)
    }

    suspend fun pauseDownload(taskId: Long) = withContext(Dispatchers.IO) {
        activeJobs[taskId]?.cancel()
        activeJobs.remove(taskId)
        activeSpeeds.remove(taskId)
        val task = dao.getTaskById(taskId) ?: return@withContext
        if (task.status == DownloadStatus.DOWNLOADING || task.status == DownloadStatus.PROBING || task.status == DownloadStatus.QUEUED) {
            dao.updateTask(
                task.copy(
                    status = DownloadStatus.PAUSED,
                    speedBytesPerSec = 0L,
                    updatedAt = System.currentTimeMillis()
                )
            )
        }
    }

    suspend fun resumeDownload(taskId: Long) = withContext(Dispatchers.IO) {
        val task = dao.getTaskById(taskId) ?: return@withContext
        dao.updateTask(
            task.copy(
                status = DownloadStatus.QUEUED,
                errorMessage = null,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun retryDownload(taskId: Long) = withContext(Dispatchers.IO) {
        val task = dao.getTaskById(taskId) ?: return@withContext
        dao.updateTask(
            task.copy(
                status = DownloadStatus.QUEUED,
                errorMessage = null,
                retryCount = 0,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun deleteDownload(taskId: Long, deleteLocalFile: Boolean = true) = withContext(Dispatchers.IO) {
        activeJobs[taskId]?.cancel()
        activeJobs.remove(taskId)
        activeSpeeds.remove(taskId)
        val task = dao.getTaskById(taskId)
        if (deleteLocalFile && task != null && task.localPath.isNotBlank()) {
            runCatching { File(task.localPath).delete() }
        }
        dao.deleteTaskById(taskId)
    }

    suspend fun pauseAll() = withContext(Dispatchers.IO) {
        activeJobs.keys.toList().forEach { pauseDownload(it) }
    }

    suspend fun resumeAll() = withContext(Dispatchers.IO) {
        val all = dao.observeAllTasks().first()
        all.filter { it.status == DownloadStatus.PAUSED || it.status == DownloadStatus.FAILED }
            .forEach { resumeDownload(it.id) }
    }

    suspend fun boostPriority(taskId: Long) = withContext(Dispatchers.IO) {
        val task = dao.getTaskById(taskId) ?: return@withContext
        dao.updateTask(task.copy(priority = task.priority + 1, updatedAt = System.currentTimeMillis()))
    }

    private fun launchDownloadJob(taskId: Long, settings: UserSettings) {
        val job = scope.launch {
            try {
                executeDownload(taskId, settings)
            } catch (ce: CancellationException) {
                Log.d(TAG, "Download $taskId cancelled/paused")
            } catch (e: Exception) {
                Log.e(TAG, "Download $taskId failed", e)
                val task = dao.getTaskById(taskId)
                if (task != null) {
                    val shouldRetry = settings.autoRetryEnabled && task.retryCount < 3
                    dao.updateTask(
                        task.copy(
                            status = if (shouldRetry) DownloadStatus.QUEUED else DownloadStatus.FAILED,
                            retryCount = task.retryCount + 1,
                            speedBytesPerSec = 0L,
                            errorMessage = e.localizedMessage ?: "Network transfer error",
                            updatedAt = System.currentTimeMillis()
                        )
                    )
                    if (shouldRetry) {
                        delay(1500L * (task.retryCount + 1))
                    }
                }
            } finally {
                activeJobs.remove(taskId)
                activeSpeeds.remove(taskId)
            }
        }
        activeJobs[taskId] = job
    }

    private suspend fun executeDownload(taskId: Long, settings: UserSettings) {
        var task = dao.getTaskById(taskId) ?: return
        dao.updateTask(task.copy(status = DownloadStatus.PROBING, errorMessage = null, updatedAt = System.currentTimeMillis()))

        val probeInfo = probeRemoteFile(task.url)
        val totalBytes = probeInfo.contentLength
        val supportsRange = probeInfo.supportsRange && totalBytes > 512 * 1024L // segment files > 512KB
        val connCount = if (supportsRange) settings.connectionsPerDownload.coerceIn(1, 16) else 1

        val refinedName = if (probeInfo.suggestedFileName != null && task.downloadedBytes == 0L) {
            ensureUniqueFileName(
                FileCategorizer.sanitizeFileName(probeInfo.suggestedFileName),
                settings,
                FileCategorizer.categorize(probeInfo.suggestedFileName, probeInfo.mimeType)
            )
        } else task.fileName

        val category = FileCategorizer.categorize(refinedName, probeInfo.mimeType)
        val targetFile = if (task.localPath.isNotBlank() && task.downloadedBytes > 0L) {
            File(task.localPath)
        } else {
            resolveTargetFile(refinedName, category, settings)
        }
        targetFile.parentFile?.mkdirs()

        task = task.copy(
            fileName = refinedName,
            title = if (task.title == task.fileName.substringBeforeLast('.')) refinedName.substringBeforeLast('.') else task.title,
            localPath = targetFile.absolutePath,
            mimeType = probeInfo.mimeType,
            category = category,
            totalBytes = totalBytes,
            supportsRanges = supportsRange,
            connections = connCount,
            status = DownloadStatus.DOWNLOADING,
            updatedAt = System.currentTimeMillis()
        )
        dao.updateTask(task)

        if (totalBytes > 0L) {
            RandomAccessFile(targetFile, "rw").use { raf ->
                if (raf.length() != totalBytes) {
                    raf.setLength(totalBytes)
                }
            }
        }

        // Prepare or resume segments
        var segments = dao.getSegmentsForTask(taskId)
        if (segments.isEmpty() || !supportsRange) {
            dao.deleteSegmentsForTask(taskId)
            segments = if (supportsRange && totalBytes > 0L) {
                buildSegments(taskId, totalBytes, connCount)
            } else {
                listOf(
                    DownloadSegmentEntity(
                        taskId = taskId,
                        segmentIndex = 0,
                        startByte = task.downloadedBytes.coerceAtLeast(0L),
                        endByte = if (totalBytes > 0L) totalBytes - 1 else -1L,
                        downloadedBytes = task.downloadedBytes.coerceAtLeast(0L),
                        status = SegmentStatus.PENDING
                    )
                )
            }
            dao.insertSegments(segments)
            segments = dao.getSegmentsForTask(taskId)
        }

        val totalDownloadedCounter = AtomicLong(segments.sumOf { it.downloadedBytes })
        val windowBytes = AtomicLong(0L)

        // Speed & DB progress reporter coroutine
        val progressJob = coroutineScope {
            val monitor = launch {
                var lastReportTime = System.currentTimeMillis()
                while (isActive) {
                    delay(600L)
                    val now = System.currentTimeMillis()
                    val elapsedMs = (now - lastReportTime).coerceAtLeast(1L)
                    val bytesDelta = windowBytes.getAndSet(0L)
                    val speed = (bytesDelta * 1000L) / elapsedMs
                    val currentTotal = totalDownloadedCounter.get()

                    activeSpeeds[taskId] = speed
                    val currentTask = dao.getTaskById(taskId)
                    if (currentTask != null && currentTask.status == DownloadStatus.DOWNLOADING) {
                        dao.updateTask(
                            currentTask.copy(
                                downloadedBytes = currentTotal,
                                speedBytesPerSec = speed,
                                updatedAt = now
                            )
                        )
                    }
                    if (settings.notificationsEnabled) {
                        val pct = if (totalBytes > 0) ((currentTotal * 100) / totalBytes).toInt().coerceIn(0, 100) else -1
                        updateForegroundService(task.fileName, activeJobs.size.coerceAtLeast(1), pct)
                    }
                    lastReportTime = now
                }
            }

            try {
                if (supportsRange && totalBytes > 0L) {
                    segments.filter { it.status != SegmentStatus.COMPLETED }.map { segment ->
                        async(Dispatchers.IO) {
                            downloadSegment(
                                url = task.url,
                                targetFile = targetFile,
                                segment = segment,
                                bandwidthLimitKbps = settings.bandwidthLimitKbps,
                                activeSegmentCount = connCount,
                                totalCounter = totalDownloadedCounter,
                                windowCounter = windowBytes
                            )
                        }
                    }.awaitAll()
                } else {
                    downloadSingleStream(
                        url = task.url,
                        targetFile = targetFile,
                        segment = segments.first(),
                        totalBytes = totalBytes,
                        bandwidthLimitKbps = settings.bandwidthLimitKbps,
                        totalCounter = totalDownloadedCounter,
                        windowCounter = windowBytes
                    )
                }
            } finally {
                monitor.cancel()
            }
        }

        val finalSize = targetFile.length()
        val sha256 = computeSha256(targetFile)
        if (settings.storageLocationType == StorageLocationType.CUSTOM_FOLDER &&
            settings.customDownloadTreeUri.isNotBlank()
        ) {
            MediaTools.copyFileToSafTree(
                context = context,
                sourceFile = targetFile,
                treeUriString = settings.customDownloadTreeUri,
                mimeType = probeInfo.mimeType
            )
        }
        val latest = dao.getTaskById(taskId) ?: return
        dao.updateTask(
            latest.copy(
                downloadedBytes = finalSize,
                totalBytes = if (latest.totalBytes <= 0L) finalSize else latest.totalBytes,
                status = DownloadStatus.COMPLETED,
                speedBytesPerSec = 0L,
                sha256 = sha256,
                errorMessage = null,
                updatedAt = System.currentTimeMillis()
            )
        )
        _statusBanner.value = "Completed: ${latest.fileName}"
    }

    private suspend fun downloadSegment(
        url: String,
        targetFile: File,
        segment: DownloadSegmentEntity,
        bandwidthLimitKbps: Int,
        activeSegmentCount: Int,
        totalCounter: AtomicLong,
        windowCounter: AtomicLong
    ) {
        val currentStart = segment.startByte + segment.downloadedBytes
        if (currentStart > segment.endByte) {
            dao.updateSegment(segment.copy(status = SegmentStatus.COMPLETED))
            return
        }

        dao.updateSegment(segment.copy(status = SegmentStatus.DOWNLOADING))
        val request = Request.Builder()
            .url(url)
            .header("Range", "bytes=$currentStart-${segment.endByte}")
            .build()

        var segDownloaded = segment.downloadedBytes
        val perSegmentBpsLimit = if (bandwidthLimitKbps > 0) {
            (bandwidthLimitKbps * 1024L) / activeSegmentCount.coerceAtLeast(1)
        } else 0L

        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful && response.code != 206) {
                throw IllegalStateException("Segment HTTP ${response.code}")
            }
            val body = response.body ?: throw IllegalStateException("Empty body")
            val buffer = ByteArray(16 * 1024)
            var writePos = currentStart
            var lastThrottleMark = System.currentTimeMillis()
            var bytesSinceMark = 0L
            var lastSegmentFlush = System.currentTimeMillis()

            RandomAccessFile(targetFile, "rw").use { raf ->
                raf.seek(writePos)
                body.byteStream().use { input ->
                    while (true) {
                        val read = input.read(buffer)
                        if (read == -1) break
                        raf.write(buffer, 0, read)
                        writePos += read
                        segDownloaded += read
                        totalCounter.addAndGet(read.toLong())
                        windowCounter.addAndGet(read.toLong())
                        bytesSinceMark += read

                        val now = System.currentTimeMillis()
                        if (now - lastSegmentFlush >= 800L) {
                            dao.updateSegment(
                                segment.copy(
                                    downloadedBytes = segDownloaded,
                                    status = SegmentStatus.DOWNLOADING
                                )
                            )
                            lastSegmentFlush = now
                        }

                        if (perSegmentBpsLimit > 0L) {
                            val expectedMs = (bytesSinceMark * 1000L) / perSegmentBpsLimit
                            val actualMs = now - lastThrottleMark
                            if (expectedMs > actualMs) {
                                delay((expectedMs - actualMs).coerceAtMost(500L))
                            }
                            if (now - lastThrottleMark >= 1000L) {
                                lastThrottleMark = System.currentTimeMillis()
                                bytesSinceMark = 0L
                            }
                        }
                    }
                }
            }
        }

        dao.updateSegment(
            segment.copy(
                downloadedBytes = segDownloaded,
                status = SegmentStatus.COMPLETED
            )
        )
    }

    private suspend fun downloadSingleStream(
        url: String,
        targetFile: File,
        segment: DownloadSegmentEntity,
        totalBytes: Long,
        bandwidthLimitKbps: Int,
        totalCounter: AtomicLong,
        windowCounter: AtomicLong
    ) {
        val resumeFrom = if (targetFile.exists() && segment.downloadedBytes > 0L) segment.downloadedBytes else 0L
        val reqBuilder = Request.Builder().url(url)
        if (resumeFrom > 0L && totalBytes > 0L) {
            reqBuilder.header("Range", "bytes=$resumeFrom-")
        }

        val bpsLimit = if (bandwidthLimitKbps > 0) bandwidthLimitKbps * 1024L else 0L

        client.newCall(reqBuilder.build()).execute().use { response ->
            if (!response.isSuccessful && response.code != 206) {
                throw IllegalStateException("HTTP ${response.code}")
            }
            val appendMode = response.code == 206 && resumeFrom > 0L
            if (!appendMode) {
                totalCounter.set(0L)
            }
            val body = response.body ?: throw IllegalStateException("Empty response body")
            val buffer = ByteArray(16 * 1024)
            var downloaded = if (appendMode) resumeFrom else 0L
            var lastThrottleMark = System.currentTimeMillis()
            var bytesSinceMark = 0L

            RandomAccessFile(targetFile, "rw").use { raf ->
                if (!appendMode) raf.setLength(0L)
                raf.seek(downloaded)
                body.byteStream().use { input ->
                    while (true) {
                        val read = input.read(buffer)
                        if (read == -1) break
                        raf.write(buffer, 0, read)
                        downloaded += read
                        totalCounter.addAndGet(read.toLong())
                        windowCounter.addAndGet(read.toLong())
                        bytesSinceMark += read

                        if (bpsLimit > 0L) {
                            val now = System.currentTimeMillis()
                            val expectedMs = (bytesSinceMark * 1000L) / bpsLimit
                            val actualMs = now - lastThrottleMark
                            if (expectedMs > actualMs) {
                                delay((expectedMs - actualMs).coerceAtMost(500L))
                            }
                            if (now - lastThrottleMark >= 1000L) {
                                lastThrottleMark = System.currentTimeMillis()
                                bytesSinceMark = 0L
                            }
                        }
                    }
                }
            }
            dao.updateSegment(
                segment.copy(
                    downloadedBytes = downloaded,
                    status = SegmentStatus.COMPLETED
                )
            )
        }
    }

    private data class ProbeInfo(
        val contentLength: Long,
        val mimeType: String,
        val supportsRange: Boolean,
        val suggestedFileName: String?
    )

    private fun probeRemoteFile(url: String): ProbeInfo {
        var contentLength = -1L
        var mimeType = "application/octet-stream"
        var supportsRange = false
        var disposition: String? = null

        val headReq = Request.Builder().url(url).head().build()
        runCatching {
            client.newCall(headReq).execute().use { resp ->
                if (resp.isSuccessful) {
                    contentLength = resp.header("Content-Length")?.toLongOrNull() ?: -1L
                    mimeType = resp.header("Content-Type")?.substringBefore(';')?.trim() ?: mimeType
                    supportsRange = resp.header("Accept-Ranges")?.equals("bytes", ignoreCase = true) == true
                    disposition = resp.header("Content-Disposition")
                }
            }
        }

        if (contentLength <= 0L) {
            val rangeReq = Request.Builder().url(url).header("Range", "bytes=0-0").get().build()
            runCatching {
                client.newCall(rangeReq).execute().use { resp ->
                    if (resp.code == 206) {
                        supportsRange = true
                        contentLength = resp.header("Content-Range")
                            ?.substringAfterLast('/')
                            ?.toLongOrNull() ?: -1L
                    } else if (resp.isSuccessful) {
                        contentLength = resp.header("Content-Length")?.toLongOrNull() ?: -1L
                    }
                    mimeType = resp.header("Content-Type")?.substringBefore(';')?.trim() ?: mimeType
                    disposition = resp.header("Content-Disposition") ?: disposition
                }
            }
        }

        val suggested = if (!disposition.isNullOrBlank()) {
            FileCategorizer.inferFileName(url, disposition, mimeType)
        } else null

        return ProbeInfo(contentLength, mimeType, supportsRange, suggested)
    }

    private fun buildSegments(taskId: Long, totalBytes: Long, count: Int): List<DownloadSegmentEntity> {
        val chunkSize = totalBytes / count
        return (0 until count).map { idx ->
            val start = idx * chunkSize
            val end = if (idx == count - 1) totalBytes - 1 else ((idx + 1) * chunkSize) - 1
            DownloadSegmentEntity(
                taskId = taskId,
                segmentIndex = idx,
                startByte = start,
                endByte = end,
                downloadedBytes = 0L,
                status = SegmentStatus.PENDING
            )
        }
    }

    private fun resolveStorageRoot(settings: UserSettings): File {
        val dirs = context.getExternalFilesDirs(Environment.DIRECTORY_DOWNLOADS)
        return when (settings.storageLocationType) {
            StorageLocationType.SD_CARD -> {
                dirs.getOrNull(1)?.takeIf {
                    Environment.getExternalStorageState(it) == Environment.MEDIA_MOUNTED
                } ?: dirs.firstOrNull() ?: context.filesDir
            }
            else -> dirs.firstOrNull() ?: context.filesDir
        }
    }

    private fun resolveTargetFile(
        fileName: String,
        category: DownloadCategory,
        settings: UserSettings
    ): File {
        val root = resolveStorageRoot(settings)
        val baseDir = File(root, settings.downloadSubdirectory)
        val catDir = if (settings.autoCategorizeEnabled) {
            File(baseDir, category.name.lowercase().replaceFirstChar { it.uppercase() })
        } else {
            baseDir
        }
        catDir.mkdirs()
        return File(catDir, fileName)
    }

    private fun ensureUniqueFileName(
        baseName: String,
        settings: UserSettings,
        category: DownloadCategory
    ): String {
        val root = resolveStorageRoot(settings)
        val baseDir = File(root, settings.downloadSubdirectory)
        val dir = if (settings.autoCategorizeEnabled) File(baseDir, category.name.lowercase().replaceFirstChar { it.uppercase() }) else baseDir
        var candidate = baseName
        var index = 1
        val stem = baseName.substringBeforeLast('.', baseName)
        val ext = baseName.substringAfterLast('.', "")
        while (File(dir, candidate).exists()) {
            candidate = if (ext.isNotBlank() && stem != baseName) {
                "${stem}_($index).$ext"
            } else {
                "${baseName}_($index)"
            }
            index++
        }
        return candidate
    }

    private fun computeSha256(file: File): String? {
        if (!file.exists() || file.length() > 250 * 1024 * 1024L) return null // fast skip >250MB hash on mobile UI thread
        return runCatching {
            val digest = MessageDigest.getInstance("SHA-256")
            file.inputStream().use { input ->
                val buffer = ByteArray(16 * 1024)
                while (true) {
                    val read = input.read(buffer)
                    if (read == -1) break
                    digest.update(buffer, 0, read)
                }
            }
            digest.digest().joinToString("") { "%02x".format(it) }.take(16)
        }.getOrNull()
    }

    private fun updateForegroundService(title: String, activeCount: Int, progress: Int) {
        val intent = Intent(context, DownloadForegroundService::class.java).apply {
            action = DownloadForegroundService.ACTION_UPDATE
            putExtra(DownloadForegroundService.EXTRA_TITLE, title)
            putExtra(DownloadForegroundService.EXTRA_ACTIVE_COUNT, activeCount)
            putExtra(DownloadForegroundService.EXTRA_SPEED_TEXT, FileCategorizer.formatSpeed(_totalSpeedBps.value))
            putExtra(DownloadForegroundService.EXTRA_PROGRESS, progress)
        }
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }
    }

    private fun stopForegroundService() {
        val intent = Intent(context, DownloadForegroundService::class.java).apply {
            action = DownloadForegroundService.ACTION_STOP
        }
        runCatching { context.stopService(intent) }
    }
}
