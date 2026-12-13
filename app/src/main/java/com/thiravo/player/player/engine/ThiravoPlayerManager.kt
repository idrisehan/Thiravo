package com.thiravo.player.player.engine

import android.content.Context
import android.media.audiofx.LoudnessEnhancer
import android.net.Uri
import android.os.Handler
import android.os.Looper
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.Tracks
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.Renderer
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.exoplayer.text.SubtitleDecoderFactory
import androidx.media3.exoplayer.text.TextOutput
import androidx.media3.exoplayer.text.TextRenderer
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.extractor.text.SubtitleDecoder
import androidx.media3.extractor.text.SubtitleInputBuffer
import androidx.media3.extractor.text.SubtitleOutputBuffer
import androidx.media3.ui.AspectRatioFrameLayout
import com.thiravo.player.data.model.VideoItem
import com.thiravo.player.data.repository.PlaybackProgressStore
import com.thiravo.player.data.repository.PlayerPreferencesStore
import io.github.anilbeesetti.nextlib.media3ext.ffdecoder.NextRenderersFactory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

@OptIn(UnstableApi::class)
enum class VideoResizeMode(
    val label: String,
    val resizeMode: Int
) {
    FIT("Fit", AspectRatioFrameLayout.RESIZE_MODE_FIT),
    ZOOM("Zoom", AspectRatioFrameLayout.RESIZE_MODE_ZOOM),
    FILL("Stretch", AspectRatioFrameLayout.RESIZE_MODE_FILL);

    fun next(): VideoResizeMode {
        val all = entries
        return all[(ordinal + 1) % all.size]
    }
}

enum class SleepTimerOption(
    val label: String,
    val durationMinutes: Int
) {
    OFF("Off", 0),
    MIN_15("15 min", 15),
    MIN_30("30 min", 30),
    MIN_45("45 min", 45),
    MIN_60("60 min", 60),
    END_OF_VIDEO("End of video", -1)
}

data class PlayerUiState(
    val currentVideo: VideoItem? = null,
    val playlist: List<VideoItem> = emptyList(),
    val currentIndex: Int = 0,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = true,
    val currentPositionMs: Long = 0L,
    val durationMs: Long = 0L,
    val bufferedPositionMs: Long = 0L,
    val playbackSpeed: Float = 1.0f,
    val isSpeedBoostActive: Boolean = false,
    val activeBoostSpeed: Float = 2.0f,
    val resizeMode: VideoResizeMode = VideoResizeMode.FIT,
    val zoomScale: Float = 1.0f,
    val panOffsetX: Float = 0f,
    val panOffsetY: Float = 0f,
    val volumeBoostPercent: Int = 100,
    val subtitleOffsetMs: Long = 0L,
    val sleepTimerOption: SleepTimerOption = SleepTimerOption.OFF,
    val sleepRemainingMs: Long = 0L,
    val loopStartMs: Long? = null,
    val loopEndMs: Long? = null,
    val repeatOneEnabled: Boolean = false,
    val isBackgroundAudioEnabled: Boolean = false,
    val preferSoftwareDecoder: Boolean = false,
    val videoWidth: Int = 0,
    val videoHeight: Int = 0,
    val codecBadge: String = "",
    val tracks: Tracks = Tracks.EMPTY,
    val errorMessage: String? = null
) {
    val hasNext: Boolean get() = currentIndex < playlist.lastIndex
    val hasPrevious: Boolean get() = currentIndex > 0
    val isAbLoopActive: Boolean get() = loopStartMs != null && loopEndMs != null
}

@OptIn(UnstableApi::class)
class ThiravoPlayerManager(
    context: Context,
    private val progressStore: PlaybackProgressStore,
    val preferencesStore: PlayerPreferencesStore = PlayerPreferencesStore(context)
) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var progressJob: Job? = null
    private var sleepTimerJob: Job? = null

    private var basePlaybackSpeed: Float = 1.0f
    private var loudnessEnhancer: LoudnessEnhancer? = null
    private var currentAudioSessionId: Int = C.AUDIO_SESSION_ID_UNSET

    private val _uiState = MutableStateFlow(
        PlayerUiState(
            isBackgroundAudioEnabled = preferencesStore.preferences.value.backgroundAudioEnabled,
            preferSoftwareDecoder = preferencesStore.preferences.value.preferSoftwareDecoder
        )
    )
    val uiState: StateFlow<PlayerUiState> = _uiState.asStateFlow()

    val trackSelector = DefaultTrackSelector(appContext).apply {
        setParameters(
            buildUponParameters()
                .setPreferredTextLanguage("en")
        )
    }

    private val offsetAwareSubtitleFactory = object : SubtitleDecoderFactory {
        private val delegate = SubtitleDecoderFactory.DEFAULT

        override fun supportsFormat(format: Format): Boolean = delegate.supportsFormat(format)

        override fun createDecoder(format: Format): SubtitleDecoder {
            val inner = delegate.createDecoder(format)
            return OffsetSubtitleDecoder(inner) { _uiState.value.subtitleOffsetMs * 1000L }
        }
    }

    private val renderersFactory = object : NextRenderersFactory(appContext) {
        override fun buildTextRenderers(
            context: Context,
            output: TextOutput,
            outputLooper: Looper,
            extensionRendererMode: Int,
            out: ArrayList<Renderer>
        ) {
            out.add(TextRenderer(output, outputLooper, offsetAwareSubtitleFactory))
        }
    }.apply {
        val initialMode = if (preferencesStore.preferences.value.preferSoftwareDecoder) {
            DefaultRenderersFactory.EXTENSION_RENDERER_MODE_PREFER
        } else {
            DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON
        }
        setExtensionRendererMode(initialMode)
        setEnableDecoderFallback(true)
    }

    val exoPlayer: ExoPlayer = ExoPlayer.Builder(appContext)
        .setRenderersFactory(renderersFactory)
        .setTrackSelector(trackSelector)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(C.USAGE_MEDIA)
                .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                .build(),
            true
        )
        .setHandleAudioBecomingNoisy(true)
        .build()

    private val analyticsListener = object : AnalyticsListener {
        override fun onAudioSessionIdChanged(
            eventTime: AnalyticsListener.EventTime,
            audioSessionId: Int
        ) {
            attachLoudnessEnhancer(audioSessionId)
        }
    }

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _uiState.update { it.copy(isPlaying = isPlaying) }
            if (isPlaying) {
                startProgressLoop()
            } else {
                saveCurrentProgress()
            }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            val buffering = playbackState == Player.STATE_BUFFERING
            val duration = exoPlayer.duration.coerceAtLeast(0L)
            _uiState.update {
                it.copy(
                    isBuffering = buffering,
                    durationMs = if (duration > 0L) duration else it.durationMs
                )
            }
            if (playbackState == Player.STATE_ENDED) {
                saveCurrentProgress()
                if (_uiState.value.sleepTimerOption == SleepTimerOption.END_OF_VIDEO) {
                    exoPlayer.pause()
                    setSleepTimer(SleepTimerOption.OFF)
                }
            }
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            saveCurrentProgress()
            if (_uiState.value.sleepTimerOption == SleepTimerOption.END_OF_VIDEO &&
                reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO
            ) {
                exoPlayer.pause()
                setSleepTimer(SleepTimerOption.OFF)
                return
            }

            val index = exoPlayer.currentMediaItemIndex
            val list = _uiState.value.playlist
            val nextVideo = list.getOrNull(index)
            _uiState.update {
                it.copy(
                    currentIndex = index,
                    currentVideo = nextVideo ?: it.currentVideo,
                    currentPositionMs = 0L,
                    durationMs = nextVideo?.durationMs ?: 0L,
                    loopStartMs = null,
                    loopEndMs = null,
                    zoomScale = 1.0f,
                    panOffsetX = 0f,
                    panOffsetY = 0f,
                    errorMessage = null
                )
            }
        }

        override fun onVideoSizeChanged(videoSize: VideoSize) {
            if (videoSize.width > 0 && videoSize.height > 0) {
                _uiState.update {
                    it.copy(
                        videoWidth = videoSize.width,
                        videoHeight = videoSize.height
                    )
                }
            }
        }

        override fun onTracksChanged(tracks: Tracks) {
            val badge = buildCodecBadge(tracks)
            _uiState.update {
                it.copy(
                    tracks = tracks,
                    codecBadge = badge
                )
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            _uiState.update {
                it.copy(
                    isBuffering = false,
                    errorMessage = error.localizedMessage ?: "Playback error (${error.errorCodeName})"
                )
            }
        }
    }

    init {
        exoPlayer.addListener(playerListener)
        exoPlayer.addAnalyticsListener(analyticsListener)
        attachLoudnessEnhancer(exoPlayer.audioSessionId)
    }

    fun playPlaylist(startVideo: VideoItem, playlist: List<VideoItem>) {
        val effectivePlaylist = if (playlist.isEmpty()) listOf(startVideo) else playlist
        val startIndex = effectivePlaylist.indexOfFirst { it.uri == startVideo.uri }.coerceAtLeast(0)
        val savedPosition = progressStore.getPosition(startVideo.uri.toString())

        val mediaItems = effectivePlaylist.map { item ->
            MediaItem.Builder()
                .setMediaId(item.id.toString())
                .setUri(item.uri)
                .build()
        }

        _uiState.update {
            it.copy(
                currentVideo = startVideo,
                playlist = effectivePlaylist,
                currentIndex = startIndex,
                currentPositionMs = savedPosition,
                durationMs = startVideo.durationMs,
                zoomScale = 1.0f,
                loopStartMs = null,
                loopEndMs = null,
                subtitleOffsetMs = 0L,
                isSpeedBoostActive = false,
                errorMessage = null,
                isBuffering = true
            )
        }

        exoPlayer.setMediaItems(mediaItems, startIndex, savedPosition)
        exoPlayer.prepare()
        exoPlayer.playWhenReady = true
        startProgressLoop()
    }

    fun togglePlayPause() {
        if (exoPlayer.isPlaying) {
            exoPlayer.pause()
        } else {
            if (exoPlayer.playbackState == Player.STATE_ENDED) {
                exoPlayer.seekTo(0L)
            }
            exoPlayer.play()
        }
    }

    fun seekTo(positionMs: Long) {
        val duration = exoPlayer.duration.coerceAtLeast(_uiState.value.durationMs)
        val clamped = if (duration > 0L) positionMs.coerceIn(0L, duration) else positionMs.coerceAtLeast(0L)
        exoPlayer.seekTo(clamped)
        _uiState.update { it.copy(currentPositionMs = clamped) }
    }

    fun seekBy(deltaMs: Long) {
        seekTo(exoPlayer.currentPosition + deltaMs)
    }

    fun skipNext() {
        if (exoPlayer.hasNextMediaItem()) {
            saveCurrentProgress()
            exoPlayer.seekToNextMediaItem()
        }
    }

    fun skipPrevious() {
        if (exoPlayer.currentPosition > 4000L || !exoPlayer.hasPreviousMediaItem()) {
            seekTo(0L)
        } else {
            saveCurrentProgress()
            exoPlayer.seekToPreviousMediaItem()
        }
    }

    fun setPlaybackSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.25f, 3.0f)
        basePlaybackSpeed = clamped
        if (!_uiState.value.isSpeedBoostActive) {
            exoPlayer.playbackParameters = PlaybackParameters(clamped)
        }
        _uiState.update { it.copy(playbackSpeed = clamped) }
    }

    fun setSpeedBoostActive(active: Boolean, boostSpeed: Float = preferencesStore.preferences.value.longPressBoostSpeed) {
        if (active) {
            val targetBoost = boostSpeed.coerceIn(1.25f, 3.0f)
            exoPlayer.playbackParameters = PlaybackParameters(targetBoost)
            _uiState.update {
                it.copy(
                    isSpeedBoostActive = true,
                    activeBoostSpeed = targetBoost
                )
            }
        } else {
            exoPlayer.playbackParameters = PlaybackParameters(basePlaybackSpeed)
            _uiState.update { it.copy(isSpeedBoostActive = false) }
        }
    }

    fun cycleResizeMode() {
        _uiState.update {
            it.copy(
                resizeMode = it.resizeMode.next(),
                zoomScale = 1.0f,
                panOffsetX = 0f,
                panOffsetY = 0f
            )
        }
    }

    fun setZoomScale(scale: Float) {
        val clamped = scale.coerceIn(1.0f, 3.0f)
        _uiState.update {
            if (clamped <= 1.01f) {
                it.copy(zoomScale = 1.0f, panOffsetX = 0f, panOffsetY = 0f)
            } else {
                it.copy(zoomScale = clamped)
            }
        }
    }

    fun updatePanOffset(dx: Float, dy: Float) {
        _uiState.update { state ->
            if (state.zoomScale <= 1.01f) {
                state.copy(panOffsetX = 0f, panOffsetY = 0f)
            } else {
                val maxPan = 600f * (state.zoomScale - 1f)
                state.copy(
                    panOffsetX = (state.panOffsetX + dx).coerceIn(-maxPan, maxPan),
                    panOffsetY = (state.panOffsetY + dy).coerceIn(-maxPan, maxPan)
                )
            }
        }
    }

    fun resetZoom() {
        _uiState.update { it.copy(zoomScale = 1.0f, panOffsetX = 0f, panOffsetY = 0f) }
    }

    fun toggleRepeatOne() {
        val next = !_uiState.value.repeatOneEnabled
        exoPlayer.repeatMode = if (next) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
        _uiState.update { it.copy(repeatOneEnabled = next) }
    }

    fun playAtIndex(index: Int) {
        val list = _uiState.value.playlist
        if (index !in list.indices) return
        saveCurrentProgress()
        exoPlayer.seekTo(index, 0L)
        exoPlayer.playWhenReady = true
    }

    fun setVolumeBoost(percent: Int) {
        val clamped = percent.coerceIn(100, 200)
        _uiState.update { it.copy(volumeBoostPercent = clamped) }
        applyLoudnessGain(clamped)
    }

    fun adjustSubtitleOffset(deltaMs: Long) {
        setSubtitleOffset(_uiState.value.subtitleOffsetMs + deltaMs)
    }

    fun setSubtitleOffset(offsetMs: Long) {
        val clamped = offsetMs.coerceIn(-10_000L, 10_000L)
        _uiState.update { it.copy(subtitleOffsetMs = clamped) }
    }

    fun resetSubtitleOffset() {
        _uiState.update { it.copy(subtitleOffsetMs = 0L) }
    }

    fun setSleepTimer(option: SleepTimerOption) {
        sleepTimerJob?.cancel()
        if (option == SleepTimerOption.OFF) {
            _uiState.update {
                it.copy(
                    sleepTimerOption = SleepTimerOption.OFF,
                    sleepRemainingMs = 0L
                )
            }
            return
        }

        if (option == SleepTimerOption.END_OF_VIDEO) {
            _uiState.update {
                it.copy(
                    sleepTimerOption = SleepTimerOption.END_OF_VIDEO,
                    sleepRemainingMs = 0L
                )
            }
            return
        }

        val totalMs = option.durationMinutes * 60_000L
        _uiState.update {
            it.copy(
                sleepTimerOption = option,
                sleepRemainingMs = totalMs
            )
        }

        sleepTimerJob = scope.launch {
            var remaining = totalMs
            while (isActive && remaining > 0L) {
                delay(1000L)
                if (exoPlayer.isPlaying) {
                    remaining = (remaining - 1000L).coerceAtLeast(0L)
                    _uiState.update { it.copy(sleepRemainingMs = remaining) }
                }
            }
            if (isActive && remaining == 0L) {
                exoPlayer.pause()
                saveCurrentProgress()
                _uiState.update {
                    it.copy(
                        sleepTimerOption = SleepTimerOption.OFF,
                        sleepRemainingMs = 0L
                    )
                }
            }
        }
    }

    fun toggleAbLoop() {
        val state = _uiState.value
        val now = exoPlayer.currentPosition.coerceAtLeast(0L)
        when {
            state.loopStartMs == null -> {
                _uiState.update { it.copy(loopStartMs = now, loopEndMs = null) }
            }
            state.loopEndMs == null -> {
                val end = now.coerceAtLeast(state.loopStartMs + 500L)
                _uiState.update { it.copy(loopEndMs = end) }
                exoPlayer.seekTo(state.loopStartMs)
            }
            else -> {
                _uiState.update { it.copy(loopStartMs = null, loopEndMs = null) }
            }
        }
    }

    fun clearAbLoop() {
        _uiState.update { it.copy(loopStartMs = null, loopEndMs = null) }
    }

    fun toggleBackgroundAudio() {
        val next = !_uiState.value.isBackgroundAudioEnabled
        preferencesStore.setBackgroundAudioEnabled(next)
        _uiState.update { it.copy(isBackgroundAudioEnabled = next) }
    }

    fun toggleSoftwareDecoder() {
        val next = !_uiState.value.preferSoftwareDecoder
        preferencesStore.setPreferSoftwareDecoder(next)
        renderersFactory.setExtensionRendererMode(
            if (next) {
                DefaultRenderersFactory.EXTENSION_RENDERER_MODE_PREFER
            } else {
                DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON
            }
        )
        _uiState.update { it.copy(preferSoftwareDecoder = next) }

        if (exoPlayer.mediaItemCount > 0) {
            val pos = exoPlayer.currentPosition.coerceAtLeast(0L)
            val wasPlaying = exoPlayer.playWhenReady
            exoPlayer.stop()
            exoPlayer.prepare()
            exoPlayer.seekTo(pos)
            exoPlayer.playWhenReady = wasPlaying
        }
    }

    fun stepFrame(forward: Boolean) {
        exoPlayer.pause()
        val stepMs = if (forward) 42L else -42L
        seekBy(stepMs)
    }

    fun attachExternalSubtitle(subtitleUri: Uri, mimeType: String, label: String) {
        val currentMedia = exoPlayer.currentMediaItem ?: return
        val currentPos = exoPlayer.currentPosition
        val wasPlaying = exoPlayer.isPlaying

        val subtitleConfig = MediaItem.SubtitleConfiguration.Builder(subtitleUri)
            .setMimeType(mimeType)
            .setLabel(label)
            .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
            .build()

        val existingSubs = currentMedia.localConfiguration?.subtitleConfigurations.orEmpty()
        val updatedMedia = currentMedia.buildUpon()
            .setSubtitleConfigurations(existingSubs + subtitleConfig)
            .build()

        val index = exoPlayer.currentMediaItemIndex
        exoPlayer.replaceMediaItem(index, updatedMedia)
        exoPlayer.seekTo(index, currentPos)
        exoPlayer.playWhenReady = wasPlaying
    }

    fun saveCurrentProgress() {
        val video = _uiState.value.currentVideo ?: return
        val pos = exoPlayer.currentPosition
        val dur = exoPlayer.duration.coerceAtLeast(video.durationMs)
        progressStore.savePosition(video.uri.toString(), pos, dur)
    }

    private fun attachLoudnessEnhancer(audioSessionId: Int) {
        if (audioSessionId == C.AUDIO_SESSION_ID_UNSET || audioSessionId == 0) return
        if (audioSessionId == currentAudioSessionId && loudnessEnhancer != null) return
        currentAudioSessionId = audioSessionId
        runCatching { loudnessEnhancer?.release() }
        loudnessEnhancer = runCatching {
            LoudnessEnhancer(audioSessionId).apply {
                val boost = _uiState.value.volumeBoostPercent
                if (boost > 100) {
                    setTargetGain((boost - 100) * 15)
                    enabled = true
                } else {
                    enabled = false
                }
            }
        }.getOrNull()
    }

    private fun applyLoudnessGain(boostPercent: Int) {
        if (loudnessEnhancer == null) {
            attachLoudnessEnhancer(exoPlayer.audioSessionId)
        }
        runCatching {
            loudnessEnhancer?.let { enhancer ->
                if (boostPercent > 100) {
                    // Up to +1500 mB (+15 dB) boost at 200%
                    enhancer.setTargetGain((boostPercent - 100) * 15)
                    enhancer.enabled = true
                } else {
                    enhancer.setTargetGain(0)
                    enhancer.enabled = false
                }
            }
        }
    }

    private fun startProgressLoop() {
        progressJob?.cancel()
        progressJob = scope.launch {
            while (isActive) {
                val pos = exoPlayer.currentPosition.coerceAtLeast(0L)
                val dur = exoPlayer.duration.coerceAtLeast(0L)
                val buf = exoPlayer.bufferedPosition.coerceAtLeast(0L)

                val loopStart = _uiState.value.loopStartMs
                val loopEnd = _uiState.value.loopEndMs
                if (loopStart != null && loopEnd != null && pos >= loopEnd) {
                    exoPlayer.seekTo(loopStart)
                }

                _uiState.update { state ->
                    state.copy(
                        currentPositionMs = pos,
                        durationMs = if (dur > 0L) dur else state.durationMs,
                        bufferedPositionMs = buf
                    )
                }
                delay(150L)
            }
        }
    }

    private fun buildCodecBadge(tracks: Tracks): String {
        var videoCodec = ""
        var audioCodec = ""
        for (group in tracks.groups) {
            if (!group.isSelected) continue
            for (i in 0 until group.length) {
                if (group.isTrackSelected(i)) {
                    val format = group.getTrackFormat(i)
                    if (group.type == C.TRACK_TYPE_VIDEO && videoCodec.isEmpty()) {
                        videoCodec = formatCodecName(format)
                    } else if (group.type == C.TRACK_TYPE_AUDIO && audioCodec.isEmpty()) {
                        audioCodec = formatCodecName(format)
                    }
                }
            }
        }
        return listOf(videoCodec, audioCodec).filter { it.isNotBlank() }.joinToString(" • ")
    }

    private fun formatCodecName(format: Format): String {
        return when (format.sampleMimeType) {
            MimeTypes.VIDEO_H265 -> "HEVC"
            MimeTypes.VIDEO_H264 -> "AVC"
            MimeTypes.VIDEO_AV1 -> "AV1"
            MimeTypes.VIDEO_VP9 -> "VP9"
            MimeTypes.VIDEO_DOLBY_VISION -> "DV"
            MimeTypes.AUDIO_AC3 -> "AC3"
            MimeTypes.AUDIO_E_AC3, MimeTypes.AUDIO_E_AC3_JOC -> "E-AC3"
            MimeTypes.AUDIO_DTS, MimeTypes.AUDIO_DTS_HD, MimeTypes.AUDIO_DTS_X -> "DTS"
            MimeTypes.AUDIO_TRUEHD -> "TrueHD"
            MimeTypes.AUDIO_FLAC -> "FLAC"
            MimeTypes.AUDIO_ALAC -> "ALAC"
            MimeTypes.AUDIO_AAC -> "AAC"
            MimeTypes.AUDIO_OPUS -> "OPUS"
            else -> format.sampleMimeType
                ?.substringAfter('/')
                ?.uppercase()
                ?.removePrefix("X-")
                ?: ""
        }
    }

    fun release() {
        saveCurrentProgress()
        progressJob?.cancel()
        sleepTimerJob?.cancel()
        runCatching { loudnessEnhancer?.release() }
        loudnessEnhancer = null
        exoPlayer.removeAnalyticsListener(analyticsListener)
        exoPlayer.removeListener(playerListener)
        exoPlayer.release()
        scope.cancel()
    }
}

@OptIn(UnstableApi::class)
private class OffsetSubtitleDecoder(
    private val delegate: SubtitleDecoder,
    private val offsetUsProvider: () -> Long
) : SubtitleDecoder {

    override fun getName(): String = delegate.name

    override fun dequeueInputBuffer(): SubtitleInputBuffer? = delegate.dequeueInputBuffer()

    override fun queueInputBuffer(inputBuffer: SubtitleInputBuffer) {
        delegate.queueInputBuffer(inputBuffer)
    }

    override fun dequeueOutputBuffer(): SubtitleOutputBuffer? {
        val output = delegate.dequeueOutputBuffer() ?: return null
        val offsetUs = offsetUsProvider()
        return if (offsetUs != 0L) {
            OffsetSubtitleOutputBuffer(output, offsetUs)
        } else {
            output
        }
    }

    override fun flush() {
        delegate.flush()
    }

    override fun release() {
        delegate.release()
    }

    override fun setPositionUs(positionUs: Long) {
        delegate.setPositionUs(positionUs)
    }

    override fun setOutputStartTimeUs(outputStartTimeUs: Long) {
        delegate.setOutputStartTimeUs(outputStartTimeUs)
    }
}

@OptIn(UnstableApi::class)
private class OffsetSubtitleOutputBuffer(
    private val delegateBuffer: SubtitleOutputBuffer,
    offsetUs: Long
) : SubtitleOutputBuffer() {

    init {
        if (delegateBuffer.isEndOfStream) {
            addFlag(C.BUFFER_FLAG_END_OF_STREAM)
        }
        val shiftedTimeUs = (delegateBuffer.timeUs + offsetUs).coerceAtLeast(0L)
        setContent(shiftedTimeUs, delegateBuffer, offsetUs)
    }

    override fun release() {
        clear()
        delegateBuffer.release()
    }
}