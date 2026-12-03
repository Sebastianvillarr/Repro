package com.example.audio

import android.content.Context
import android.net.Uri
import android.os.Handler
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.pow

enum class LoopMode {
    OFF,
    ALL,
    ONE
}

data class AudioTrackItem(
    val id: Long,
    val title: String,
    val artist: String,
    val uriString: String,
    val durationMs: Long,
    val isBuiltIn: Boolean
)

data class PlaybackSnapshot(
    val isPlaying: Boolean = false,
    val currentIndex: Int = 0,
    val currentTrack: AudioTrackItem? = null,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val loopMode: LoopMode = LoopMode.ALL,
    val shuffleEnabled: Boolean = false,
    val speed: Float = 1.0f,
    val pitchSemitones: Float = 0.0f
)

@UnstableApi
class LifeBeatAudioEngine(
    context: Context,
    private val scope: CoroutineScope
) {
    val equalizerProcessor = EqualizerAudioProcessor()
    val analyzerProcessor = AudioAnalyzerProcessor()

    private val _playbackState = MutableStateFlow(PlaybackSnapshot())
    val playbackState: StateFlow<PlaybackSnapshot> = _playbackState.asStateFlow()

    val spectrumFlow: StateFlow<AudioSpectrumFrame> = analyzerProcessor.spectrumFlow

    private var queue: List<AudioTrackItem> = emptyList()
    private var positionJob: Job? = null

    private val renderersFactory = object : DefaultRenderersFactory(context) {
        override fun buildAudioSink(
            context: Context,
            enableFloatOutput: Boolean,
            enableAudioTrackPlaybackParams: Boolean
        ): AudioSink {
            return DefaultAudioSink.Builder(context)
                .setAudioProcessors(arrayOf(equalizerProcessor, analyzerProcessor))
                .setEnableFloatOutput(enableFloatOutput)
                .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
                .build()
        }
    }

    private val player: ExoPlayer = ExoPlayer.Builder(context, renderersFactory)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(C.USAGE_MEDIA)
                .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                .build(),
            true
        )
        .setHandleAudioBecomingNoisy(true)
        .build()

    init {
        player.repeatMode = Player.REPEAT_MODE_ALL
        player.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                _playbackState.update { it.copy(isPlaying = isPlaying) }
                if (!isPlaying) {
                    analyzerProcessor.resetVisuals()
                }
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                syncCurrentTrackFromPlayer()
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_READY) {
                    val dur = player.duration.takeIf { it > 0L }
                        ?: _playbackState.value.currentTrack?.durationMs
                        ?: 0L
                    _playbackState.update { it.copy(durationMs = dur) }
                } else if (playbackState == Player.STATE_ENDED) {
                    analyzerProcessor.resetVisuals()
                }
            }

            override fun onRepeatModeChanged(repeatMode: Int) {
                val mode = when (repeatMode) {
                    Player.REPEAT_MODE_ONE -> LoopMode.ONE
                    Player.REPEAT_MODE_ALL -> LoopMode.ALL
                    else -> LoopMode.OFF
                }
                _playbackState.update { it.copy(loopMode = mode) }
            }

            override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
                _playbackState.update { it.copy(shuffleEnabled = shuffleModeEnabled) }
            }
        })

        startPositionPolling()
    }

    private fun startPositionPolling() {
        positionJob?.cancel()
        positionJob = scope.launch(Dispatchers.Main) {
            while (isActive) {
                if (player.isPlaying || player.playbackState == Player.STATE_READY) {
                    val pos = player.currentPosition.coerceAtLeast(0L)
                    val dur = player.duration.takeIf { it > 0L }
                        ?: _playbackState.value.currentTrack?.durationMs
                        ?: 0L
                    _playbackState.update {
                        it.copy(
                            positionMs = pos,
                            durationMs = dur
                        )
                    }
                }
                delay(100L)
            }
        }
    }

    private fun syncCurrentTrackFromPlayer() {
        val index = player.currentMediaItemIndex
        val track = queue.getOrNull(index)
        val dur = player.duration.takeIf { it > 0L } ?: track?.durationMs ?: 0L
        _playbackState.update {
            it.copy(
                currentIndex = index,
                currentTrack = track,
                durationMs = dur,
                positionMs = player.currentPosition.coerceAtLeast(0L)
            )
        }
    }

    fun setQueue(tracks: List<AudioTrackItem>, startIndex: Int = 0, playImmediately: Boolean = true) {
        if (tracks.isEmpty()) return
        queue = tracks
        val safeIndex = startIndex.coerceIn(0, tracks.lastIndex)
        val mediaItems = tracks.map { track ->
            MediaItem.Builder()
                .setMediaId(track.id.toString())
                .setUri(Uri.parse(track.uriString))
                .setMediaMetadata(
                    MediaMetadata.Builder()
                        .setTitle(track.title)
                        .setArtist(track.artist)
                        .build()
                )
                .build()
        }
        player.setMediaItems(mediaItems, safeIndex, 0L)
        player.prepare()
        if (playImmediately) {
            player.play()
        }
        _playbackState.update {
            it.copy(
                currentIndex = safeIndex,
                currentTrack = tracks[safeIndex],
                durationMs = tracks[safeIndex].durationMs,
                positionMs = 0L
            )
        }
    }

    fun togglePlayPause() {
        if (queue.isEmpty()) return
        if (player.playbackState == Player.STATE_ENDED) {
            player.seekTo(0L)
            player.play()
        } else if (player.isPlaying) {
            player.pause()
        } else {
            player.play()
        }
    }

    fun seekTo(positionMs: Long) {
        val clamped = positionMs.coerceIn(0L, _playbackState.value.durationMs.coerceAtLeast(0L))
        player.seekTo(clamped)
        _playbackState.update { it.copy(positionMs = clamped) }
    }

    fun skipToNext() {
        if (queue.isEmpty()) return
        if (player.hasNextMediaItem()) {
            player.seekToNextMediaItem()
            if (!player.isPlaying) player.play()
        } else {
            player.seekTo(0, 0L)
            player.play()
        }
    }

    fun skipToPrevious() {
        if (queue.isEmpty()) return
        if (player.currentPosition > 3000L) {
            player.seekTo(0L)
        } else if (player.hasPreviousMediaItem()) {
            player.seekToPreviousMediaItem()
            if (!player.isPlaying) player.play()
        } else {
            player.seekTo(queue.lastIndex, 0L)
            player.play()
        }
    }

    fun cycleLoopMode() {
        val nextMode = when (_playbackState.value.loopMode) {
            LoopMode.OFF -> LoopMode.ALL
            LoopMode.ALL -> LoopMode.ONE
            LoopMode.ONE -> LoopMode.OFF
        }
        player.repeatMode = when (nextMode) {
            LoopMode.OFF -> Player.REPEAT_MODE_OFF
            LoopMode.ALL -> Player.REPEAT_MODE_ALL
            LoopMode.ONE -> Player.REPEAT_MODE_ONE
        }
        _playbackState.update { it.copy(loopMode = nextMode) }
    }

    fun toggleShuffle() {
        val next = !player.shuffleModeEnabled
        player.shuffleModeEnabled = next
        _playbackState.update { it.copy(shuffleEnabled = next) }
    }

    fun setSpeed(speed: Float) {
        val clampedSpeed = speed.coerceIn(0.25f, 2.50f)
        val pitchMultiplier = semitonesToMultiplier(_playbackState.value.pitchSemitones)
        player.playbackParameters = PlaybackParameters(clampedSpeed, pitchMultiplier)
        _playbackState.update { it.copy(speed = clampedSpeed) }
    }

    fun setPitchSemitones(semitones: Float) {
        val clampedSt = semitones.coerceIn(-12.0f, 12.0f)
        val pitchMultiplier = semitonesToMultiplier(clampedSt)
        val currentSpeed = _playbackState.value.speed
        player.playbackParameters = PlaybackParameters(currentSpeed, pitchMultiplier)
        _playbackState.update { it.copy(pitchSemitones = clampedSt) }
    }

    fun updateEqualizer(params: EqualizerAudioProcessor.EqParams) {
        equalizerProcessor.updateParams(params)
    }

    fun release() {
        positionJob?.cancel()
        player.release()
    }

    companion object {
        fun semitonesToMultiplier(semitones: Float): Float {
            return 2.0.pow(semitones.toDouble() / 12.0).toFloat().coerceIn(0.5f, 2.0f)
        }
    }
}
