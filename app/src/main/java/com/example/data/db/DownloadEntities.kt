package com.example.data.db

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

enum class DownloadCategory {
    VIDEO,
    AUDIO,
    DOCUMENT,
    ARCHIVE,
    OTHER
}

enum class DownloadStatus {
    QUEUED,
    PROBING,
    DOWNLOADING,
    PAUSED,
    COMPLETED,
    FAILED,
    SCHEDULED
}

enum class SegmentStatus {
    PENDING,
    DOWNLOADING,
    PAUSED,
    COMPLETED,
    FAILED
}

@Entity(tableName = "download_tasks")
data class DownloadTaskEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val url: String,
    val title: String,
    val fileName: String,
    val localPath: String = "",
    val mimeType: String = "application/octet-stream",
    val category: DownloadCategory = DownloadCategory.OTHER,
    val totalBytes: Long = -1L,
    val downloadedBytes: Long = 0L,
    val status: DownloadStatus = DownloadStatus.QUEUED,
    val speedBytesPerSec: Long = 0L,
    val connections: Int = 4,
    val supportsRanges: Boolean = false,
    val errorMessage: String? = null,
    val retryCount: Int = 0,
    val sha256: String? = null,
    val thumbnailUrl: String? = null,
    val channelName: String? = null,
    val durationSeconds: Int = 0,
    val resolution: String? = null,
    val audioTrackLabel: String? = null,
    val subtitleLabel: String? = null,
    val scheduledAt: Long? = null,
    val priority: Int = 0,
    val lastPlaybackPositionMs: Long = 0L,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "download_segments",
    foreignKeys = [
        ForeignKey(
            entity = DownloadTaskEntity::class,
            parentColumns = ["id"],
            childColumns = ["taskId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("taskId")]
)
data class DownloadSegmentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val taskId: Long,
    val segmentIndex: Int,
    val startByte: Long,
    val endByte: Long,
    val downloadedBytes: Long = 0L,
    val status: SegmentStatus = SegmentStatus.PENDING
)

@Entity(tableName = "subtitle_files")
data class SubtitleFileEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val languageCode: String,
    val format: String,
    val content: String,
    val offsetMs: Long = 0L,
    val isAiGenerated: Boolean = false,
    val linkedDownloadId: Long? = null,
    val createdAt: Long = System.currentTimeMillis()
)
