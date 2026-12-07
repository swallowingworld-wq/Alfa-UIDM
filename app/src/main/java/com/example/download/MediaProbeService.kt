package com.example.download

import android.net.Uri
import com.example.data.db.DownloadCategory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder
import java.util.Locale
import java.util.concurrent.TimeUnit

data class VideoStreamVariant(
    val id: String,
    val resolutionLabel: String, // e.g., 1080p, 720p, 480p
    val formatLabel: String, // e.g., MP4, WebM, HLS
    val bitrateLabel: String,
    val estimatedSizeBytes: Long,
    val url: String
)

data class AudioTrackOption(
    val id: String,
    val label: String,
    val languageCode: String,
    val format: String,
    val isOriginal: Boolean = false,
    val isAiAssisted: Boolean = false,
    val url: String
)

data class SubtitleTrackOption(
    val id: String,
    val label: String,
    val languageCode: String,
    val format: String,
    val url: String
)

data class MediaInspectionResult(
    val sourceUrl: String,
    val title: String,
    val channelName: String,
    val thumbnailUrl: String?,
    val durationSeconds: Int,
    val fileSizeBytes: Long,
    val mimeType: String,
    val supportsRangeRequests: Boolean,
    val isYouTubeOfficialOnly: Boolean = false,
    val policyNotice: String? = null,
    val videoVariants: List<VideoStreamVariant> = emptyList(),
    val audioTracks: List<AudioTrackOption> = emptyList(),
    val subtitleTracks: List<SubtitleTrackOption> = emptyList()
)

data class AuthorizedMediaPreset(
    val title: String,
    val channel: String,
    val description: String,
    val url: String,
    val thumbnailUrl: String,
    val durationSeconds: Int,
    val audioSampleUrl: String? = null,
    val subtitleSampleUrl: String? = null
)

class MediaProbeService(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()
) {
    val authorizedOpenPresets: List<AuthorizedMediaPreset> = listOf(
        AuthorizedMediaPreset(
            title = "Big Buck Bunny (Blender Open Movie)",
            channel = "Blender Foundation (CC-BY 3.0)",
            description = "Authorized open-source animation MP4 (1080p/720p compatible, Range enabled)",
            url = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/BigBuckBunny.mp4",
            thumbnailUrl = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/images/BigBuckBunny.jpg",
            durationSeconds = 596
        ),
        AuthorizedMediaPreset(
            title = "Sintel (Blender Open Movie)",
            channel = "Blender Foundation (CC-BY 3.0)",
            description = "Authorized Creative Commons short film MP4 for multi-connection testing",
            url = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/Sintel.mp4",
            thumbnailUrl = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/images/Sintel.jpg",
            durationSeconds = 888
        ),
        AuthorizedMediaPreset(
            title = "Tears of Steel (Blender Open Movie)",
            channel = "Blender Foundation (CC-BY 3.0)",
            description = "Open Sci-Fi VFX showcase MP4 with high-bitrate audio/video",
            url = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/TearsOfSteel.mp4",
            thumbnailUrl = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/images/TearsOfSteel.jpg",
            durationSeconds = 734
        ),
        AuthorizedMediaPreset(
            title = "BipBop Adaptive HLS Stream",
            channel = "Apple Open Test Media",
            description = "Multi-resolution HLS (.m3u8) manifest with selectable resolutions & audio tracks",
            url = "https://devstreaming-cdn.apple.com/videos/streaming/examples/img_bipbop_adv_example_fmp4/master.m3u8",
            thumbnailUrl = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/images/ElephantsDream.jpg",
            durationSeconds = 600
        ),
        AuthorizedMediaPreset(
            title = "SoundHelix Electronic Track #1 (MP3)",
            channel = "SoundHelix Open Audio",
            description = "Royalty-free full-length MP3 audio file for Audio Downloader & Equalizer",
            url = "https://www.soundhelix.com/examples/mp3/SoundHelix-Song-1.mp3",
            thumbnailUrl = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/images/ForBiggerBlazes.jpg",
            durationSeconds = 372
        )
    )

    suspend fun inspectUrl(rawUrl: String): Result<MediaInspectionResult> = withContext(Dispatchers.IO) {
        val url = rawUrl.trim()
        if (!url.startsWith("http://", true) && !url.startsWith("https://", true)) {
            return@withContext Result.failure(IllegalArgumentException("Enter a valid HTTP or HTTPS URL."))
        }

        runCatching {
            if (isYouTubeUrl(url)) {
                return@runCatching inspectYouTubeViaOfficialOEmbed(url)
            }

            if (url.substringBefore('?').endsWith(".m3u8", ignoreCase = true)) {
                return@runCatching inspectHlsManifest(url)
            }

            inspectDirectResource(url)
        }
    }

    private fun isYouTubeUrl(url: String): Boolean {
        val host = runCatching { Uri.parse(url).host?.lowercase(Locale.US) }.getOrNull().orEmpty()
        return host.contains("youtube.com") || host.contains("youtu.be")
    }

    private fun inspectYouTubeViaOfficialOEmbed(url: String): MediaInspectionResult {
        val encoded = URLEncoder.encode(url, "UTF-8")
        val oembedUrl = "https://www.youtube.com/oembed?url=$encoded&format=json"
        val request = Request.Builder().url(oembedUrl).get().build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IllegalStateException("YouTube oEmbed returned HTTP ${response.code}. Verify the video URL is public.")
            }
            val body = response.body?.string().orEmpty()
            val json = JSONObject(body)
            val title = json.optString("title", "YouTube Video")
            val author = json.optString("author_name", "YouTube Creator")
            val thumb = json.optString("thumbnail_url").takeIf { it.isNotBlank() }
            return MediaInspectionResult(
                sourceUrl = url,
                title = title,
                channelName = author,
                thumbnailUrl = thumb,
                durationSeconds = 0,
                fileSizeBytes = -1L,
                mimeType = "text/html",
                supportsRangeRequests = false,
                isYouTubeOfficialOnly = true,
                policyNotice = "YouTube Terms of Service compliance: official metadata and authorized player launch are enabled. Unauthorized stream extraction is disabled; direct downloads are available for your own licensed media or open direct/HLS URLs."
            )
        }
    }

    private fun inspectHlsManifest(masterUrl: String): MediaInspectionResult {
        val request = Request.Builder().url(masterUrl).get().build()
        val body = client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IllegalStateException("HLS manifest request failed (HTTP ${response.code})")
            }
            response.body?.string().orEmpty()
        }

        val lines = body.lines()
        val variants = mutableListOf<VideoStreamVariant>()
        val audioTracks = mutableListOf<AudioTrackOption>()
        val subtitleTracks = mutableListOf<SubtitleTrackOption>()

        for (i in lines.indices) {
            val line = lines[i].trim()
            if (line.startsWith("#EXT-X-MEDIA:")) {
                val attrs = parseHlsAttributes(line.removePrefix("#EXT-X-MEDIA:"))
                val type = attrs["TYPE"] ?: continue
                val name = attrs["NAME"] ?: attrs["LANGUAGE"] ?: "Track"
                val lang = attrs["LANGUAGE"] ?: "und"
                val uri = attrs["URI"]?.let { resolveRelativeUrl(masterUrl, it) }
                if (type == "AUDIO" && uri != null) {
                    audioTracks += AudioTrackOption(
                        id = "aud_${audioTracks.size}",
                        label = "$name (${lang.uppercase(Locale.US)})",
                        languageCode = lang,
                        format = "HLS AAC/M4A",
                        isOriginal = attrs["DEFAULT"] == "YES",
                        url = uri
                    )
                } else if (type == "SUBTITLES" && uri != null) {
                    subtitleTracks += SubtitleTrackOption(
                        id = "sub_${subtitleTracks.size}",
                        label = "$name (${lang.uppercase(Locale.US)})",
                        languageCode = lang,
                        format = "VTT",
                        url = uri
                    )
                }
            } else if (line.startsWith("#EXT-X-STREAM-INF:")) {
                val attrs = parseHlsAttributes(line.removePrefix("#EXT-X-STREAM-INF:"))
                val nextUri = lines.getOrNull(i + 1)?.trim()?.takeIf { it.isNotEmpty() && !it.startsWith("#") }
                if (nextUri != null) {
                    val resolution = attrs["RESOLUTION"] ?: ""
                    val height = resolution.substringAfter('x', "").toIntOrNull()
                    val resLabel = if (height != null) "${height}p" else "Adaptive"
                    val bw = attrs["BANDWIDTH"]?.toLongOrNull() ?: 0L
                    val mbps = if (bw > 0) String.format(Locale.US, "%.2f Mbps", bw / 1_000_000.0) else "Adaptive"
                    variants += VideoStreamVariant(
                        id = "vid_${variants.size}",
                        resolutionLabel = resLabel,
                        formatLabel = "HLS",
                        bitrateLabel = mbps,
                        estimatedSizeBytes = -1L,
                        url = resolveRelativeUrl(masterUrl, nextUri)
                    )
                }
            }
        }

        val sortedVariants = variants.distinctBy { "${it.resolutionLabel}_${it.bitrateLabel}" }
            .sortedByDescending { it.resolutionLabel.removeSuffix("p").toIntOrNull() ?: 0 }

        val title = FileCategorizer.inferFileName(masterUrl, mimeType = "application/x-mpegurl")
            .substringBeforeLast('.')

        return MediaInspectionResult(
            sourceUrl = masterUrl,
            title = title,
            channelName = Uri.parse(masterUrl).host ?: "HLS Stream",
            thumbnailUrl = null,
            durationSeconds = 0,
            fileSizeBytes = -1L,
            mimeType = "application/x-mpegurl",
            supportsRangeRequests = false,
            videoVariants = sortedVariants,
            audioTracks = audioTracks,
            subtitleTracks = subtitleTracks
        )
    }

    private fun inspectDirectResource(url: String): MediaInspectionResult {
        var contentLength = -1L
        var mimeType = "application/octet-stream"
        var contentDisposition: String? = null
        var acceptRanges = false

        val headReq = Request.Builder().url(url).head().build()
        runCatching {
            client.newCall(headReq).execute().use { resp ->
                if (resp.isSuccessful) {
                    contentLength = resp.header("Content-Length")?.toLongOrNull() ?: -1L
                    mimeType = resp.header("Content-Type")?.substringBefore(';')?.trim() ?: mimeType
                    contentDisposition = resp.header("Content-Disposition")
                    acceptRanges = resp.header("Accept-Ranges")?.equals("bytes", ignoreCase = true) == true
                }
            }
        }

        if (contentLength <= 0L) {
            val rangeReq = Request.Builder().url(url).header("Range", "bytes=0-0").get().build()
            client.newCall(rangeReq).execute().use { resp ->
                if (resp.isSuccessful || resp.code == 206) {
                    val contentRange = resp.header("Content-Range")
                    val totalFromRange = contentRange?.substringAfterLast('/')?.toLongOrNull()
                    if (totalFromRange != null && totalFromRange > 0) {
                        contentLength = totalFromRange
                        acceptRanges = true
                    } else {
                        contentLength = resp.header("Content-Length")?.toLongOrNull() ?: -1L
                    }
                    mimeType = resp.header("Content-Type")?.substringBefore(';')?.trim() ?: mimeType
                    contentDisposition = resp.header("Content-Disposition") ?: contentDisposition
                } else {
                    throw IllegalStateException("Server responded with HTTP ${resp.code}")
                }
            }
        }

        val fileName = FileCategorizer.inferFileName(url, contentDisposition, mimeType)
        val ext = fileName.substringAfterLast('.', "").uppercase(Locale.US).ifBlank { "BIN" }
        val category = FileCategorizer.categorize(fileName, mimeType)

        val videoVariants = if (category == DownloadCategory.VIDEO) {
            listOf(
                VideoStreamVariant(
                    id = "direct_source",
                    resolutionLabel = "Original",
                    formatLabel = ext,
                    bitrateLabel = if (acceptRanges) "Multi-Connection Ready" else "Single Stream",
                    estimatedSizeBytes = contentLength,
                    url = url
                )
            )
        } else emptyList()

        val audioTracks = if (category == DownloadCategory.AUDIO || category == DownloadCategory.VIDEO) {
            listOf(
                AudioTrackOption(
                    id = "orig_audio",
                    label = if (category == DownloadCategory.AUDIO) "Original Audio ($ext)" else "Embedded Audio Track",
                    languageCode = "und",
                    format = ext,
                    isOriginal = true,
                    url = url
                )
            )
        } else emptyList()

        return MediaInspectionResult(
            sourceUrl = url,
            title = fileName.substringBeforeLast('.'),
            channelName = Uri.parse(url).host ?: "Direct Server",
            thumbnailUrl = null,
            durationSeconds = 0,
            fileSizeBytes = contentLength,
            mimeType = mimeType,
            supportsRangeRequests = acceptRanges,
            videoVariants = videoVariants,
            audioTracks = audioTracks
        )
    }

    private fun parseHlsAttributes(raw: String): Map<String, String> {
        val result = mutableMapOf<String, String>()
        val regex = Regex("""([A-Z0-9-]+)=("([^"]*)"|[^,]*)""")
        regex.findAll(raw).forEach { match ->
            val key = match.groupValues[1]
            val quoted = match.groupValues[3]
            val unquoted = match.groupValues[2]
            result[key] = if (quoted.isNotEmpty()) quoted else unquoted.trim('"')
        }
        return result
    }

    private fun resolveRelativeUrl(baseUrl: String, relative: String): String {
        if (relative.startsWith("http://", true) || relative.startsWith("https://", true)) return relative
        return runCatching {
            java.net.URI(baseUrl).resolve(relative).toString()
        }.getOrDefault(relative)
    }
}
