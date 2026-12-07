package com.example.download

import android.net.Uri
import android.webkit.MimeTypeMap
import com.example.data.db.DownloadCategory
import java.util.Locale
import kotlin.math.log10
import kotlin.math.pow

object FileCategorizer {
    val videoExtensions = setOf("mp4", "mkv", "avi", "mov", "webm", "flv", "wmv", "mpeg", "mpg", "3gp", "m4v", "ts", "m3u8")
    val audioExtensions = setOf("mp3", "m4a", "wav", "aac", "flac", "ogg", "opus", "wma", "aiff", "aif")
    val documentExtensions = setOf("pdf", "docx", "doc", "xlsx", "xls", "pptx", "ppt", "txt", "srt", "vtt", "ass", "ssa", "sub", "ttml")
    val archiveExtensions = setOf("zip", "rar", "7z", "tar", "gz", "bz2")
    val otherSupportedExtensions = setOf("iso", "exe", "msi", "apk")

    fun categorize(fileName: String, mimeType: String?): DownloadCategory {
        val ext = fileName.substringAfterLast('.', "").lowercase(Locale.US)
        val mime = mimeType?.lowercase(Locale.US).orEmpty()
        return when {
            ext in videoExtensions || mime.startsWith("video/") -> DownloadCategory.VIDEO
            ext in audioExtensions || mime.startsWith("audio/") -> DownloadCategory.AUDIO
            ext in documentExtensions || mime.startsWith("text/") || mime.contains("pdf") ||
                mime.contains("document") || mime.contains("spreadsheet") || mime.contains("presentation") -> DownloadCategory.DOCUMENT
            ext in archiveExtensions || mime.contains("zip") || mime.contains("rar") || mime.contains("7z") -> DownloadCategory.ARCHIVE
            else -> DownloadCategory.OTHER
        }
    }

    fun inferFileName(
        url: String,
        contentDisposition: String? = null,
        mimeType: String? = null
    ): String {
        if (!contentDisposition.isNullOrBlank()) {
            val utf8Match = Regex("""filename\*=UTF-8''([^;]+)""", RegexOption.IGNORE_CASE)
                .find(contentDisposition)?.groupValues?.getOrNull(1)
            if (!utf8Match.isNullOrBlank()) {
                return sanitizeFileName(Uri.decode(utf8Match))
            }
            val plainMatch = Regex("""filename="?([^";]+)"?""", RegexOption.IGNORE_CASE)
                .find(contentDisposition)?.groupValues?.getOrNull(1)
            if (!plainMatch.isNullOrBlank()) {
                return sanitizeFileName(plainMatch)
            }
        }

        val parsed = runCatching { Uri.parse(url) }.getOrNull()
        val lastSegment = parsed?.lastPathSegment?.substringBefore('?')?.substringBefore('#')
        if (!lastSegment.isNullOrBlank() && lastSegment != "/") {
            val sanitized = sanitizeFileName(lastSegment)
            if (sanitized.contains('.')) return sanitized
            val extFromMime = extensionFromMime(mimeType)
            return if (extFromMime != null) "$sanitized.$extFromMime" else sanitized
        }

        val ext = extensionFromMime(mimeType) ?: "bin"
        return "alfa_download_${System.currentTimeMillis()}.$ext"
    }

    fun sanitizeFileName(raw: String): String {
        val cleaned = raw.trim().replace(Regex("""[\\/:*?"<>|]"""), "_")
        return cleaned.ifBlank { "download_${System.currentTimeMillis()}" }
    }

    fun extensionFromMime(mimeType: String?): String? {
        if (mimeType.isNullOrBlank()) return null
        val cleanMime = mimeType.substringBefore(';').trim().lowercase(Locale.US)
        return when (cleanMime) {
            "video/mp4" -> "mp4"
            "video/x-matroska" -> "mkv"
            "video/webm" -> "webm"
            "video/quicktime" -> "mov"
            "audio/mpeg" -> "mp3"
            "audio/mp4", "audio/x-m4a" -> "m4a"
            "audio/flac" -> "flac"
            "audio/ogg" -> "ogg"
            "audio/opus" -> "opus"
            "audio/wav", "audio/x-wav" -> "wav"
            "application/pdf" -> "pdf"
            "application/zip" -> "zip"
            "application/vnd.android.package-archive" -> "apk"
            "application/x-mpegurl", "application/vnd.apple.mpegurl" -> "m3u8"
            "text/vtt" -> "vtt"
            "application/x-subrip" -> "srt"
            else -> MimeTypeMap.getSingleton().getExtensionFromMimeType(cleanMime)
        }
    }

    fun formatBytes(bytes: Long): String {
        if (bytes < 0) return "Unknown"
        if (bytes == 0L) return "0 B"
        val units = arrayOf("B", "KB", "MB", "GB", "TB")
        val digitGroups = (log10(bytes.toDouble()) / log10(1024.0)).toInt().coerceIn(0, units.lastIndex)
        val value = bytes / 1024.0.pow(digitGroups.toDouble())
        return String.format(Locale.US, if (digitGroups == 0) "%.0f %s" else "%.2f %s", value, units[digitGroups])
    }

    fun formatSpeed(bytesPerSec: Long): String {
        if (bytesPerSec <= 0L) return "0 B/s"
        return "${formatBytes(bytesPerSec)}/s"
    }

    fun formatEta(remainingBytes: Long, speedBytesPerSec: Long): String {
        if (remainingBytes <= 0L || speedBytesPerSec <= 0L) return "--:--"
        val secs = remainingBytes / speedBytesPerSec
        val hours = secs / 3600
        val mins = (secs % 3600) / 60
        val remSecs = secs % 60
        return if (hours > 0) {
            String.format(Locale.US, "%dh %02dm", hours, mins)
        } else {
            String.format(Locale.US, "%02d:%02d", mins, remSecs)
        }
    }

    fun formatDuration(seconds: Int): String {
        if (seconds <= 0) return "Live / Variable"
        val h = seconds / 3600
        val m = (seconds % 3600) / 60
        val s = seconds % 60
        return if (h > 0) String.format(Locale.US, "%d:%02d:%02d", h, m, s)
        else String.format(Locale.US, "%02d:%02d", m, s)
    }

    fun extractFirstHttpUrl(text: String?): String? {
        if (text.isNullOrBlank()) return null
        val match = Regex("""https?://[^\s<>"']+""", RegexOption.IGNORE_CASE).find(text)
        return match?.value
    }

    fun extractAllHttpUrls(text: String): List<String> {
        return text.lines()
            .map { it.trim() }
            .filter { it.startsWith("http://", ignoreCase = true) || it.startsWith("https://", ignoreCase = true) }
            .distinct()
    }
}
