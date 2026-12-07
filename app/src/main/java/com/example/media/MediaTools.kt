package com.example.media

import android.content.ClipData
import android.content.ClipboardManager
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.provider.DocumentsContract
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.example.data.db.DownloadTaskEntity
import com.example.data.settings.UserSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.nio.ByteBuffer
import java.util.Locale

data class StorageVolumeInfo(
    val mobilePath: String,
    val mobileFreeBytes: Long,
    val mobileTotalBytes: Long,
    val sdCardAvailable: Boolean,
    val sdCardPath: String?,
    val sdCardFreeBytes: Long,
    val sdCardTotalBytes: Long,
    val appCacheBytes: Long
)

object MediaTools {

    fun inspectStorageVolumes(context: Context): StorageVolumeInfo {
        val dirs = context.getExternalFilesDirs(Environment.DIRECTORY_DOWNLOADS)
        val primary = dirs.firstOrNull() ?: context.filesDir
        val (mobFree, mobTotal) = readStatFs(primary)

        val sdDir = dirs.getOrNull(1)?.takeIf {
            Environment.getExternalStorageState(it) == Environment.MEDIA_MOUNTED
        }
        val (sdFree, sdTotal) = if (sdDir != null) readStatFs(sdDir) else (0L to 0L)
        val cacheBytes = dirSize(context.cacheDir)

        return StorageVolumeInfo(
            mobilePath = primary.absolutePath,
            mobileFreeBytes = mobFree,
            mobileTotalBytes = mobTotal,
            sdCardAvailable = sdDir != null,
            sdCardPath = sdDir?.absolutePath,
            sdCardFreeBytes = sdFree,
            sdCardTotalBytes = sdTotal,
            appCacheBytes = cacheBytes
        )
    }

    private fun readStatFs(dir: File): Pair<Long, Long> = runCatching {
        dir.mkdirs()
        val stat = StatFs(dir.absolutePath)
        stat.availableBytes to stat.totalBytes
    }.getOrDefault(0L to 0L)

    private fun dirSize(dir: File?): Long {
        if (dir == null || !dir.exists()) return 0L
        if (dir.isFile) return dir.length()
        return dir.listFiles()?.sumOf { dirSize(it) } ?: 0L
    }

    fun clearAppCache(context: Context): Long {
        val before = dirSize(context.cacheDir)
        context.cacheDir?.listFiles()?.forEach { it.deleteRecursively() }
        val after = dirSize(context.cacheDir)
        return (before - after).coerceAtLeast(0L)
    }

    suspend fun copyFileToSafTree(
        context: Context,
        sourceFile: File,
        treeUriString: String,
        mimeType: String
    ): Result<Uri> = withContext(Dispatchers.IO) {
        runCatching {
            require(sourceFile.exists()) { "Source file missing." }
            val treeUri = Uri.parse(treeUriString)
            val parentDocId = DocumentsContract.getTreeDocumentId(treeUri)
            val parentDocUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, parentDocId)
            val createdUri = DocumentsContract.createDocument(
                context.contentResolver,
                parentDocUri,
                mimeType.ifBlank { "application/octet-stream" },
                sourceFile.name
            ) ?: throw IllegalStateException("Could not create document in selected folder.")

            context.contentResolver.openOutputStream(createdUri)?.use { out ->
                sourceFile.inputStream().use { input -> input.copyTo(out) }
            } ?: throw IllegalStateException("Unable to write to selected folder.")

            createdUri
        }
    }

    fun extractReadableFolderLabel(treeUri: Uri): String {
        val docId = runCatching { DocumentsContract.getTreeDocumentId(treeUri) }.getOrNull()
        return docId ?: treeUri.lastPathSegment ?: treeUri.toString()
    }

    /**
     * Extracts the embedded audio track from a local MP4/M4V/MOV container into a standalone .m4a file
     * using Android's native MediaExtractor and MediaMuxer.
     */
    suspend fun extractAudioToM4a(inputVideoFile: File, outputAudioFile: File): Result<File> =
        withContext(Dispatchers.IO) {
            runCatching {
                require(inputVideoFile.exists()) { "Source file does not exist." }
                val extractor = MediaExtractor()
                var muxer: MediaMuxer? = null
                try {
                    extractor.setDataSource(inputVideoFile.absolutePath)
                    var audioTrackIndex = -1
                    var audioFormat: MediaFormat? = null
                    for (i in 0 until extractor.trackCount) {
                        val format = extractor.getTrackFormat(i)
                        val mime = format.getString(MediaFormat.KEY_MIME).orEmpty()
                        if (mime.startsWith("audio/")) {
                            audioTrackIndex = i
                            audioFormat = format
                            break
                        }
                    }
                    require(audioTrackIndex >= 0 && audioFormat != null) {
                        "No compatible audio track found in ${inputVideoFile.name}."
                    }

                    outputAudioFile.parentFile?.mkdirs()
                    muxer = MediaMuxer(
                        outputAudioFile.absolutePath,
                        MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4
                    )
                    val muxerTrackIndex = muxer.addTrack(audioFormat)
                    muxer.start()

                    extractor.selectTrack(audioTrackIndex)
                    val buffer = ByteBuffer.allocate(512 * 1024)
                    val bufferInfo = MediaCodec.BufferInfo()

                    while (true) {
                        val sampleSize = extractor.readSampleData(buffer, 0)
                        if (sampleSize < 0) break
                        bufferInfo.offset = 0
                        bufferInfo.size = sampleSize
                        bufferInfo.presentationTimeUs = extractor.sampleTime
                        bufferInfo.flags = extractor.sampleFlags
                        muxer.writeSampleData(muxerTrackIndex, buffer, bufferInfo)
                        extractor.advance()
                    }
                    outputAudioFile
                } finally {
                    runCatching { muxer?.stop() }
                    runCatching { muxer?.release() }
                    runCatching { extractor.release() }
                }
            }
        }

    fun shiftSubtitleTimestamps(content: String, offsetMs: Long): String {
        if (offsetMs == 0L) return content
        val timestampRegex = Regex("""(\d{2}):(\d{2}):(\d{2})([,.])(\d{3})""")
        return timestampRegex.replace(content) { match ->
            val h = match.groupValues[1].toLong()
            val m = match.groupValues[2].toLong()
            val s = match.groupValues[3].toLong()
            val sep = match.groupValues[4]
            val ms = match.groupValues[5].toLong()
            val totalMs = (((h * 3600 + m * 60 + s) * 1000) + ms + offsetMs).coerceAtLeast(0L)
            val newH = totalMs / 3_600_000
            val newM = (totalMs % 3_600_000) / 60_000
            val newS = (totalMs % 60_000) / 1000
            val newMs = totalMs % 1000
            String.format(Locale.US, "%02d:%02d:%02d%s%03d", newH, newM, newS, sep, newMs)
        }
    }

    fun convertSubtitleFormat(content: String, targetFormat: String): String {
        val cues = parseCues(content)
        if (cues.isEmpty()) return content
        return when (targetFormat.uppercase(Locale.US)) {
            "VTT" -> buildString {
                appendLine("WEBVTT")
                appendLine()
                cues.forEachIndexed { idx, cue ->
                    appendLine(idx + 1)
                    appendLine("${cue.start.replace(',', '.')} --> ${cue.end.replace(',', '.')}")
                    appendLine(cue.text)
                    appendLine()
                }
            }.trim()

            "ASS", "SSA" -> buildString {
                appendLine("[Script Info]")
                appendLine("ScriptType: v4.00+")
                appendLine("Title: Alfa UDM Export")
                appendLine()
                appendLine("[V4+ Styles]")
                appendLine("Format: Name, Fontname, Fontsize, PrimaryColour, BackColour, Bold, Italic, Alignment, MarginL, MarginR, MarginV, Encoding")
                appendLine("Style: Default,Arial,20,&H00FFFFFF,&H00000000,0,0,2,10,10,10,1")
                appendLine()
                appendLine("[Events]")
                appendLine("Format: Layer, Start, End, Style, Name, MarginL, MarginR, MarginV, Effect, Text")
                cues.forEach { cue ->
                    appendLine("Dialogue: 0,${toAssTime(cue.start)},${toAssTime(cue.end)},Default,,0,0,0,,${cue.text.replace("\n", "\\N")}")
                }
            }.trim()

            "TTML" -> buildString {
                appendLine("""<?xml version="1.0" encoding="UTF-8"?>""")
                appendLine("""<tt xmlns="http://www.w3.org/ns/ttml"><body><div>""")
                cues.forEach { cue ->
                    val escaped = cue.text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                    appendLine("""  <p begin="${cue.start.replace(',', '.')}" end="${cue.end.replace(',', '.')}">$escaped</p>""")
                }
                appendLine("""</div></body></tt>""")
            }.trim()

            "SUB" -> buildString {
                cues.forEach { cue ->
                    appendLine("${cue.start.replace(',', '.')},${cue.end.replace(',', '.')}")
                    appendLine(cue.text.replace("\n", "[br]"))
                    appendLine()
                }
            }.trim()

            else -> buildString {
                cues.forEachIndexed { idx, cue ->
                    appendLine(idx + 1)
                    appendLine("${cue.start.replace('.', ',')} --> ${cue.end.replace('.', ',')}")
                    appendLine(cue.text)
                    appendLine()
                }
            }.trim()
        }
    }

    private data class Cue(val start: String, val end: String, val text: String)

    private fun parseCues(raw: String): List<Cue> {
        val timeLineRegex = Regex("""(\d{2}:\d{2}:\d{2}[,.]\d{3})\s*-->\s*(\d{2}:\d{2}:\d{2}[,.]\d{3})""")
        val lines = raw.lines()
        val cues = mutableListOf<Cue>()
        var i = 0
        while (i < lines.size) {
            val match = timeLineRegex.find(lines[i])
            if (match != null) {
                val start = match.groupValues[1]
                val end = match.groupValues[2]
                i++
                val textLines = mutableListOf<String>()
                while (i < lines.size && lines[i].isNotBlank()) {
                    textLines += lines[i].trim()
                    i++
                }
                if (textLines.isNotEmpty()) {
                    cues += Cue(start, end, textLines.joinToString("\n"))
                }
            }
            i++
        }
        return cues
    }

    private fun toAssTime(srtTime: String): String {
        val normalized = srtTime.replace(',', '.')
        val parts = normalized.split(':')
        if (parts.size != 3) return "0:00:00.00"
        val h = parts[0].toIntOrNull() ?: 0
        val secParts = parts[2].split('.')
        val s = secParts.getOrNull(0) ?: "00"
        val cs = (secParts.getOrNull(1) ?: "000").take(2).padEnd(2, '0')
        return "$h:${parts[1]}:$s.$cs"
    }

    suspend fun exportToPublicDownloads(
        context: Context,
        sourceFile: File,
        mimeType: String
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            require(sourceFile.exists()) { "File not found on disk." }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, sourceFile.name)
                    put(MediaStore.Downloads.MIME_TYPE, mimeType)
                    put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/AlfaUDM")
                    put(MediaStore.Downloads.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                    ?: throw IllegalStateException("Failed to create MediaStore entry.")
                resolver.openOutputStream(uri)?.use { out ->
                    sourceFile.inputStream().use { input -> input.copyTo(out) }
                } ?: throw IllegalStateException("Unable to open destination stream.")
                values.clear()
                values.put(MediaStore.Downloads.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
                "Saved to Downloads/AlfaUDM/${sourceFile.name}"
            } else {
                "Stored at ${sourceFile.absolutePath}"
            }
        }
    }

    fun copyToClipboard(context: Context, label: String, text: String) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
        cm.setPrimaryClip(ClipData.newPlainText(label, text))
    }

    fun shareText(context: Context, subject: String, text: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, text)
        }
        context.startActivity(
            Intent.createChooser(intent, subject).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }

    fun shareFile(context: Context, file: File, mimeType: String) {
        if (!file.exists()) return
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType.ifBlank { "*/*" }
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(
            Intent.createChooser(intent, "Share ${file.name}").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }

    fun shareTransferBundleToWindowsPc(
        context: Context,
        task: DownloadTaskEntity?,
        url: String,
        title: String,
        settings: UserSettings
    ) {
        val disk = settings.windowsPcDisk.trimEnd('\\', '/')
        val folder = settings.windowsPcDownloadFolder.trim('\\', '/')
        val winPath = "$disk\\$folder"
        val json = JSONObject().apply {
            put("app", "Alfa UDM")
            put("targetPlatform", "Windows PC")
            put("windowsDisk", disk)
            put("windowsDownloadFolder", winPath)
            put("title", title)
            put("url", url)
            put("fileName", task?.fileName ?: "")
            put("connections", settings.connectionsPerDownload)
            put("sha256", task?.sha256 ?: "")
        }.toString(2)

        val outFile = File(context.cacheDir, "alfa_udm_pc_transfer.json")
        outFile.writeText(json)
        shareFile(context, outFile, "application/json")
    }

    fun exportAndShareWindowsPcProfile(context: Context, settings: UserSettings) {
        val disk = settings.windowsPcDisk.trimEnd('\\', '/')
        val folder = settings.windowsPcDownloadFolder.trim('\\', '/')
        val json = JSONObject().apply {
            put("profile", "Alfa UDM Windows PC Sync")
            put("windowsDisk", disk)
            put("windowsDownloadFolder", folder)
            put("fullWindowsPath", "$disk\\$folder")
            put("maxSimultaneousDownloads", settings.maxSimultaneousDownloads)
            put("connectionsPerDownload", settings.connectionsPerDownload)
            put("bandwidthLimitKbps", settings.bandwidthLimitKbps)
            put("defaultVideoQuality", settings.defaultVideoQuality)
            put("defaultAudioFormat", settings.defaultAudioFormat)
            put("defaultSubtitleLanguage", settings.defaultSubtitleLanguage)
            put("autoCategorize", settings.autoCategorizeEnabled)
        }.toString(2)

        val outFile = File(context.cacheDir, "alfa_udm_windows_profile.json")
        outFile.writeText(json)
        shareFile(context, outFile, "application/json")
    }

    fun openFileWithExternalApp(context: Context, file: File, mimeType: String) {
        if (!file.exists()) return
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, mimeType)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }
}
