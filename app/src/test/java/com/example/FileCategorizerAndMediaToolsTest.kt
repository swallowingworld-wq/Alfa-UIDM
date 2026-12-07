package com.example

import com.example.data.db.DownloadCategory
import com.example.download.FileCategorizer
import com.example.media.MediaTools
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FileCategorizerAndMediaToolsTest {

    @Test
    fun categorizesRequestedMediaAndDocumentFormats() {
        assertEquals(DownloadCategory.VIDEO, FileCategorizer.categorize("movie.mkv", null))
        assertEquals(DownloadCategory.VIDEO, FileCategorizer.categorize("clip.webm", null))
        assertEquals(DownloadCategory.AUDIO, FileCategorizer.categorize("track.flac", null))
        assertEquals(DownloadCategory.AUDIO, FileCategorizer.categorize("voice.opus", null))
        assertEquals(DownloadCategory.DOCUMENT, FileCategorizer.categorize("report.pdf", null))
        assertEquals(DownloadCategory.ARCHIVE, FileCategorizer.categorize("bundle.7z", null))
        assertEquals(DownloadCategory.OTHER, FileCategorizer.categorize("app.apk", null))
    }

    @Test
    fun extractsUrlsFromSharedAndBatchText() {
        val url = FileCategorizer.extractFirstHttpUrl("Check out https://example.com/video.mp4?hd=1 now")
        assertEquals("https://example.com/video.mp4?hd=1", url)

        val batch = FileCategorizer.extractAllHttpUrls(
            """
            https://example.com/a.mp4
            not a url
            http://example.com/b.mp3
            https://example.com/a.mp4
            """.trimIndent()
        )
        assertEquals(2, batch.size)
    }

    @Test
    fun shiftsAndConvertsSubtitlesAccurately() {
        val srt = """
            1
            00:00:01,000 --> 00:00:03,000
            Hello Alfa UDM
        """.trimIndent()

        val shifted = MediaTools.shiftSubtitleTimestamps(srt, 1500L)
        assertTrue(shifted.contains("00:00:02,500 --> 00:00:04,500"))

        val vtt = MediaTools.convertSubtitleFormat(shifted, "VTT")
        assertTrue(vtt.startsWith("WEBVTT"))
        assertTrue(vtt.contains("00:00:02.500 --> 00:00:04.500"))

        val ttml = MediaTools.convertSubtitleFormat(shifted, "TTML")
        assertTrue(ttml.contains("<tt xmlns=\"http://www.w3.org/ns/ttml\">"))
    }
}
