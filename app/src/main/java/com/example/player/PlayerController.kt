package com.example.player

import android.content.Context
import android.media.audiofx.Equalizer
import android.net.Uri
import android.util.Log
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import com.example.data.db.DownloadCategory
import com.example.data.db.DownloadDao
import com.example.data.db.DownloadTaskEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File

data class SelectableMediaTrack(
    val groupIndex: Int,
    val trackIndex: Int,
    val label: String,
    val language: String?,
    val isSelected: Boolean
)

data class EqualizerBandState(
    val index: Short,
    val centerFreqHz: Int,
    val levelMillibels: Short
)

data class PlayerUiState(
    val currentTitle: String = "No Media Loaded",
    val currentSubtitle: String = "Select a downloaded file or stream",
    val currentTaskId: Long? = null,
    val isVideo: Boolean = true,
    val isPlaying: Boolean = false,
    val currentPositionMs: Long = 0L,
    val durationMs: Long = 0L,
    val playbackSpeed: Float = 1.0f,
    val repeatMode: Int = Player.REPEAT_MODE_OFF,
    val shuffleEnabled: Boolean = false,
    val audioTracks: List<SelectableMediaTrack> = emptyList(),
    val subtitleTracks: List<SelectableMediaTrack> = emptyList(),
    val videoTracks: List<SelectableMediaTrack> = emptyList(),
    val equalizerEnabled: Boolean = false,
    val equalizerMinLevel: Short = -1500,
    val equalizerMaxLevel: Short = 1500,
    val equalizerBands: List<EqualizerBandState> = emptyList(),
    val equalizerPresets: List<String> = emptyList(),
    val selectedPresetIndex: Int = 0,
    val playlist: List<DownloadTaskEntity> = emptyList()
)

class PlayerController(
    private val context: Context,
    private val dao: DownloadDao
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    val exoPlayer: ExoPlayer = ExoPlayer.Builder(context).build()
    private var equalizer: Equalizer? = null

    private val _state = MutableStateFlow(PlayerUiState())
    val state: StateFlow<PlayerUiState> = _state.asStateFlow()

    init {
        exoPlayer.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                _state.update { it.copy(isPlaying = isPlaying) }
            }

            override fun onTracksChanged(tracks: Tracks) {
                refreshTracks(tracks)
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_READY) {
                    _state.update { it.copy(durationMs = exoPlayer.duration.coerceAtLeast(0L)) }
                    initEqualizerIfNeeded()
                }
            }

            override fun onAudioSessionIdChanged(audioSessionId: Int) {
                initEqualizerIfNeeded()
            }
        })

        // Position ticker + resume playback checkpoint
        scope.launch {
            var tickCount = 0
            while (isActive) {
                if (exoPlayer.playbackState != Player.STATE_IDLE) {
                    val pos = exoPlayer.currentPosition.coerceAtLeast(0L)
                    val dur = exoPlayer.duration.coerceAtLeast(0L)
                    _state.update {
                        it.copy(
                            currentPositionMs = pos,
                            durationMs = dur,
                            isPlaying = exoPlayer.isPlaying
                        )
                    }
                    tickCount++
                    val taskId = _state.value.currentTaskId
                    if (taskId != null && tickCount % 5 == 0 && pos > 0L) {
                        scope.launch(Dispatchers.IO) {
                            dao.updatePlaybackPosition(taskId, pos)
                        }
                    }
                }
                delay(500L)
            }
        }
    }

    fun playTask(task: DownloadTaskEntity, playlist: List<DownloadTaskEntity> = emptyList()) {
        val localFile = task.localPath.takeIf { it.isNotBlank() }?.let { File(it) }
        val uri = if (localFile != null && localFile.exists()) {
            Uri.fromFile(localFile)
        } else {
            Uri.parse(task.url)
        }

        val item = MediaItem.Builder()
            .setUri(uri)
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(task.title)
                    .setArtist(task.channelName ?: "Alfa UDM")
                    .build()
            )
            .build()

        exoPlayer.setMediaItem(item)
        exoPlayer.prepare()
        if (task.lastPlaybackPositionMs > 3000L) {
            exoPlayer.seekTo(task.lastPlaybackPositionMs)
        }
        exoPlayer.playWhenReady = true

        _state.update {
            it.copy(
                currentTitle = task.title,
                currentSubtitle = task.channelName ?: task.fileName,
                currentTaskId = task.id,
                isVideo = task.category != DownloadCategory.AUDIO,
                playlist = if (playlist.isNotEmpty()) playlist else it.playlist
            )
        }
    }

    fun playStreamUrl(url: String, title: String, subtitle: String, isVideo: Boolean = true) {
        val item = MediaItem.Builder()
            .setUri(url)
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(title)
                    .setArtist(subtitle)
                    .build()
            )
            .build()
        exoPlayer.setMediaItem(item)
        exoPlayer.prepare()
        exoPlayer.playWhenReady = true
        _state.update {
            it.copy(
                currentTitle = title,
                currentSubtitle = subtitle,
                currentTaskId = null,
                isVideo = isVideo
            )
        }
    }

    fun togglePlayPause() {
        if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
    }

    fun seekTo(positionMs: Long) {
        exoPlayer.seekTo(positionMs.coerceAtLeast(0L))
    }

    fun setPlaybackSpeed(speed: Float) {
        exoPlayer.setPlaybackSpeed(speed)
        _state.update { it.copy(playbackSpeed = speed) }
    }

    fun cycleRepeatMode() {
        val next = when (exoPlayer.repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
        exoPlayer.repeatMode = next
        _state.update { it.copy(repeatMode = next) }
    }

    fun toggleShuffle() {
        val next = !exoPlayer.shuffleModeEnabled
        exoPlayer.shuffleModeEnabled = next
        _state.update { it.copy(shuffleEnabled = next) }
    }

    fun playNextInPlaylist() {
        val list = _state.value.playlist
        if (list.isEmpty()) return
        val currentIdx = list.indexOfFirst { it.id == _state.value.currentTaskId }
        val nextIdx = if (_state.value.shuffleEnabled && list.size > 1) {
            list.indices.filter { it != currentIdx }.random()
        } else {
            (currentIdx + 1) % list.size
        }
        playTask(list[nextIdx], list)
    }

    fun playPreviousInPlaylist() {
        val list = _state.value.playlist
        if (list.isEmpty()) return
        val currentIdx = list.indexOfFirst { it.id == _state.value.currentTaskId }
        val prevIdx = if (currentIdx <= 0) list.lastIndex else currentIdx - 1
        playTask(list[prevIdx], list)
    }

    @OptIn(UnstableApi::class)
    fun selectTrack(trackType: Int, track: SelectableMediaTrack) {
        val groups = exoPlayer.currentTracks.groups.filter { it.type == trackType }
        val group = groups.getOrNull(track.groupIndex) ?: return
        val params = exoPlayer.trackSelectionParameters
            .buildUpon()
            .setTrackTypeDisabled(trackType, false)
            .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, track.trackIndex))
            .build()
        exoPlayer.trackSelectionParameters = params
    }

    @OptIn(UnstableApi::class)
    fun disableSubtitles() {
        val params = exoPlayer.trackSelectionParameters
            .buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
            .build()
        exoPlayer.trackSelectionParameters = params
    }

    @OptIn(UnstableApi::class)
    private fun refreshTracks(tracks: Tracks) {
        val audioList = mutableListOf<SelectableMediaTrack>()
        val subList = mutableListOf<SelectableMediaTrack>()
        val videoList = mutableListOf<SelectableMediaTrack>()

        var aGroupIdx = 0
        var sGroupIdx = 0
        var vGroupIdx = 0

        for (group in tracks.groups) {
            when (group.type) {
                C.TRACK_TYPE_AUDIO -> {
                    for (i in 0 until group.length) {
                        val fmt = group.getTrackFormat(i)
                        val lang = fmt.language ?: "und"
                        val label = fmt.label ?: "Audio ${audioList.size + 1} (${lang.uppercase()})"
                        audioList += SelectableMediaTrack(aGroupIdx, i, label, lang, group.isTrackSelected(i))
                    }
                    aGroupIdx++
                }
                C.TRACK_TYPE_TEXT -> {
                    for (i in 0 until group.length) {
                        val fmt = group.getTrackFormat(i)
                        val lang = fmt.language ?: "und"
                        val label = fmt.label ?: "Subtitle ${subList.size + 1} (${lang.uppercase()})"
                        subList += SelectableMediaTrack(sGroupIdx, i, label, lang, group.isTrackSelected(i))
                    }
                    sGroupIdx++
                }
                C.TRACK_TYPE_VIDEO -> {
                    for (i in 0 until group.length) {
                        val fmt = group.getTrackFormat(i)
                        val label = if (fmt.height > 0) "${fmt.height}p" else "Video ${videoList.size + 1}"
                        videoList += SelectableMediaTrack(vGroupIdx, i, label, fmt.language, group.isTrackSelected(i))
                    }
                    vGroupIdx++
                }
            }
        }

        _state.update {
            it.copy(
                audioTracks = audioList,
                subtitleTracks = subList,
                videoTracks = videoList
            )
        }
    }

    @OptIn(UnstableApi::class)
    private fun initEqualizerIfNeeded() {
        val sessionId = exoPlayer.audioSessionId
        if (sessionId == C.AUDIO_SESSION_ID_UNSET || sessionId == 0) return
        if (equalizer != null) return
        runCatching {
            val eq = Equalizer(0, sessionId).apply { enabled = _state.value.equalizerEnabled }
            equalizer = eq
            val range = eq.bandLevelRange
            val bands = (0 until eq.numberOfBands).map { idx ->
                val band = idx.toShort()
                EqualizerBandState(
                    index = band,
                    centerFreqHz = eq.getCenterFreq(band) / 1000,
                    levelMillibels = eq.getBandLevel(band)
                )
            }
            val presets = (0 until eq.numberOfPresets).map { eq.getPresetName(it.toShort()) }
            _state.update {
                it.copy(
                    equalizerMinLevel = range[0],
                    equalizerMaxLevel = range[1],
                    equalizerBands = bands,
                    equalizerPresets = presets
                )
            }
        }.onFailure {
            Log.w("PlayerController", "Equalizer unavailable on device", it)
        }
    }

    fun setEqualizerEnabled(enabled: Boolean) {
        equalizer?.enabled = enabled
        _state.update { it.copy(equalizerEnabled = enabled) }
    }

    fun setEqualizerBandLevel(bandIndex: Short, levelMillibels: Short) {
        runCatching {
            equalizer?.setBandLevel(bandIndex, levelMillibels)
            _state.update { state ->
                state.copy(
                    equalizerBands = state.equalizerBands.map {
                        if (it.index == bandIndex) it.copy(levelMillibels = levelMillibels) else it
                    }
                )
            }
        }
    }

    fun selectEqualizerPreset(presetIndex: Int) {
        val eq = equalizer ?: return
        runCatching {
            eq.usePreset(presetIndex.toShort())
            val updatedBands = (0 until eq.numberOfBands).map { idx ->
                val band = idx.toShort()
                EqualizerBandState(band, eq.getCenterFreq(band) / 1000, eq.getBandLevel(band))
            }
            _state.update {
                it.copy(selectedPresetIndex = presetIndex, equalizerBands = updatedBands)
            }
        }
    }

    fun release() {
        runCatching { equalizer?.release() }
        equalizer = null
        exoPlayer.release()
    }
}
